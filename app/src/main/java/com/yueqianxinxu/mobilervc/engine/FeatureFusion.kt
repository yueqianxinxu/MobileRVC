package com.yueqianxinxu.mobilervc.engine

import com.yueqianxinxu.mobilervc.data.FaissIvfIndex
import kotlin.math.abs

/**
 * Feature post-processing that mirrors RVC's `pipeline.py`:
 *  - index retrieval weighted by (1/distance)^2 over top-k neighbours
 *  - `feats = retrieved * indexRate + original * (1 - indexRate)`
 *  - protect: `feats * mask + feats0 * (1 - mask)` where mask is 1 for voiced
 *    frames and `protect` for unvoiced frames.
 */
object FeatureFusion {
    const val DEFAULT_TOP_K = 8
    const val DEFAULT_NPROBE = 10

    data class RetrievalReport(
        val matchedFrames: Int,
        val meanRetrievalCosine: Float,
        val meanChange: Float,
    )

    fun retrieveAndBlend(
        values: FloatArray,
        frames: Int,
        dimension: Int,
        index: FaissIvfIndex?,
        indexRate: Float,
        topK: Int = DEFAULT_TOP_K,
        nprobe: Int = DEFAULT_NPROBE,
        fastPath: Boolean = false,
        report: ((RetrievalReport) -> Unit)? = null,
    ): FloatArray {
        if (index == null || indexRate <= 0f || frames <= 0) return values.copyOf()
        require(values.size >= frames * dimension) {
            "特征维度不足: ${values.size} < ${frames * dimension}"
        }
        if (fastPath) {
            return retrieveAndBlendFast(
                values = values,
                frames = frames,
                dimension = dimension,
                index = index,
                rate = indexRate.coerceIn(0f, 1f),
                topK = topK,
                nprobe = nprobe,
                report = report,
            )
        }
        val rate = indexRate.coerceIn(0f, 1f)
        val output = values.copyOf()
        val query = FloatArray(dimension)
        val retrieved = FloatArray(dimension)
        var matched = 0
        var retrievalCosineSum = 0.0
        var changeSum = 0.0

        for (frame in 0 until frames) {
            val offset = frame * dimension
            values.copyInto(query, 0, offset, offset + dimension)
            val neighbours = runCatching {
                index.search(query, topK, nprobe)
            }.getOrDefault(emptyList())
            if (neighbours.isEmpty()) continue

            retrieved.fill(0f)
            var weightSum = 0.0
            val weights = DoubleArray(neighbours.size)
            for (i in neighbours.indices) {
                val distance = abs(neighbours[i].distance).coerceAtLeast(1e-6f)
                val weight = 1.0 / (distance.toDouble() * distance.toDouble())
                weights[i] = weight
                weightSum += weight
            }
            if (weightSum <= 0.0) continue
            for (i in neighbours.indices) {
                val weight = (weights[i] / weightSum).toFloat()
                val vector = neighbours[i].vector
                for (j in 0 until dimension) {
                    retrieved[j] += weight * vector[j]
                }
            }
            for (j in 0 until dimension) {
                output[offset + j] = rate * retrieved[j] + (1f - rate) * values[offset + j]
            }
            matched++
            retrievalCosineSum += cosine(values, offset, retrieved, 0, dimension)
            changeSum += 1.0 - cosine(values, offset, output, offset, dimension)
        }

        if (matched > 0) {
            report?.invoke(
                RetrievalReport(
                    matchedFrames = matched,
                    meanRetrievalCosine = (retrievalCosineSum / matched).toFloat(),
                    meanChange = (changeSum / matched).toFloat(),
                ),
            )
        }
        return output
    }

    private fun retrieveAndBlendFast(
        values: FloatArray,
        frames: Int,
        dimension: Int,
        index: FaissIvfIndex,
        rate: Float,
        topK: Int,
        nprobe: Int,
        report: ((RetrievalReport) -> Unit)?,
    ): FloatArray {
        val output = values.copyOf()
        val buffers = index.newSearchBuffers(topK)
        val query = FloatArray(dimension)
        val retrieved = FloatArray(dimension)
        val weights = DoubleArray(topK)
        var matched = 0
        var retrievalCosineSum = 0.0
        var changeSum = 0.0

        for (frame in 0 until frames) {
            val offset = frame * dimension
            values.copyInto(query, 0, offset, offset + dimension)
            index.searchInto(query, topK, nprobe, buffers)
            if (buffers.count <= 0) continue
            var weightSum = 0.0
            for (slot in 0 until buffers.count) {
                val distance = abs(buffers.distances[slot]).coerceAtLeast(1e-6f)
                val weight = 1.0 / (distance.toDouble() * distance.toDouble())
                weights[slot] = weight
                weightSum += weight
            }
            if (weightSum <= 0.0) continue
            retrieved.fill(0f)
            for (slot in 0 until buffers.count) {
                val weight = (weights[slot] / weightSum).toFloat()
                val vectorOffset = slot * dimension
                for (dim in 0 until dimension) {
                    retrieved[dim] += weight * buffers.vectors[vectorOffset + dim]
                }
            }
            for (dim in 0 until dimension) {
                output[offset + dim] = rate * retrieved[dim] + (1f - rate) * values[offset + dim]
            }
            matched++
            retrievalCosineSum += cosine(values, offset, retrieved, 0, dimension)
            changeSum += 1.0 - cosine(values, offset, output, offset, dimension)
        }

        if (matched > 0) {
            report?.invoke(
                RetrievalReport(
                    matchedFrames = matched,
                    meanRetrievalCosine = (retrievalCosineSum / matched).toFloat(),
                    meanChange = (changeSum / matched).toFloat(),
                ),
            )
        }
        return output
    }

    private fun cosine(
        a: FloatArray,
        aOffset: Int,
        b: FloatArray,
        bOffset: Int,
        dimension: Int,
    ): Double {
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (index in 0 until dimension) {
            val x = a[aOffset + index].toDouble()
            val y = b[bOffset + index].toDouble()
            dot += x * y
            normA += x * x
            normB += y * y
        }
        val denominator = kotlin.math.sqrt(normA) * kotlin.math.sqrt(normB)
        return if (denominator <= 1e-12) 0.0 else dot / denominator
    }

    fun protectBlend(
        phone: FloatArray,
        original: FloatArray,
        pitchf: FloatArray,
        frames: Int,
        dimension: Int,
        protect: Float,
    ): FloatArray {
        if (protect >= 0.5f || frames <= 0) return phone
        val mask = protect.coerceIn(0f, 0.5f)
        val output = FloatArray(frames * dimension)
        for (frame in 0 until frames) {
            val weight = if (frame < pitchf.size && pitchf[frame] > 0f) 1f else mask
            val offset = frame * dimension
            for (j in 0 until dimension) {
                output[offset + j] = phone[offset + j] * weight +
                    original[offset + j] * (1f - weight)
            }
        }
        return output
    }
}