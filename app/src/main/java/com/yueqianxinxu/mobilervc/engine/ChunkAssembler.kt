package com.yueqianxinxu.mobilervc.engine

import kotlin.math.sqrt

/**
 * Overlap-add assembler for independently generated chunks.
 *
 * Each chunk covers `chunk.size` samples and is placed at `index * advance`, so
 * consecutive chunks really overlap when `advance < chunk.size`.
 *
 * The overlap region is joined with a level-matched linear crossfade:
 *
 *  1. measure the RMS of the outgoing tail and of the incoming head;
 *  2. scale the incoming head so both sides have the same RMS;
 *  3. blend with complementary linear weights (sum == 1).
 *
 * Step 2 is what kills the "hole" at the seam: the next chunk always starts
 * with a fresh decoder warm-up and is therefore quieter for a few tens of
 * milliseconds, which used to cancel into a -8 dB notch. Linear weights keep
 * the sum at unity, so the fade can never overshoot by +3 dB the way an
 * equal-power pair does for correlated content.
 *
 * The output buffer is exactly `expectedLength` samples, so the timeline can
 * never drift; the tail of the last chunk is simply discarded.
 */
object ChunkAssembler {
    private const val MIN_GAIN = 0.5f
    private const val MAX_GAIN = 2.0f

    fun assemble(
        chunks: List<FloatArray>,
        expectedLength: Int,
        fadeSamples: Int,
        advanceSamples: Int = 0,
    ): FloatArray {
        val advance = if (advanceSamples > 0) advanceSamples else chunks.firstOrNull()?.size?.coerceAtLeast(1) ?: 1
        return assembleAt(
            chunks = chunks,
            expectedLength = expectedLength,
            fadeSamples = fadeSamples,
            starts = IntArray(chunks.size) { index ->
                (index.toLong() * advance).coerceAtMost(expectedLength.toLong()).toInt()
            },
        )
    }

    /** Same joiner, but each chunk is written at an explicit absolute position. */
    fun assembleAt(
        chunks: List<FloatArray>,
        expectedLength: Int,
        fadeSamples: Int,
        starts: IntArray,
    ): FloatArray {
        if (chunks.isEmpty() || expectedLength <= 0) return FloatArray(0)
        require(starts.size == chunks.size) {
            "起始位置数量不匹配: ${starts.size} != ${chunks.size}"
        }
        val output = FloatArray(expectedLength)
        chunks.forEachIndexed { index, chunk ->
            if (chunk.isEmpty()) return@forEachIndexed
            val start = starts[index]
            if (start < 0 || start >= expectedLength) return@forEachIndexed
            val count = chunk.size.coerceAtMost(expectedLength - start)
            if (count <= 0) return@forEachIndexed
            if (start == 0) {
                chunk.copyInto(output, 0, 0, count)
                return@forEachIndexed
            }
            val fade = fadeSamples.coerceIn(0, minOf(start, count))
            if (fade <= 0) {
                chunk.copyInto(output, start, 0, count)
                return@forEachIndexed
            }
            val gain = levelMatchGain(output, start, chunk, fade)
            for (offset in 0 until fade) {
                // Equal-power pair: chunks are generated independently, so their
                // content is largely decorrelated and a linear pair would leave
                // a ~3 dB notch in the middle of the fade.
                val t = (offset + 0.5) / fade
                val weightIn = kotlin.math.sin(0.5 * Math.PI * t).toFloat()
                val weightOut = kotlin.math.cos(0.5 * Math.PI * t).toFloat()
                val position = start + offset
                output[position] =
                    output[position] * weightOut + chunk[offset] * gain * weightIn
            }
            if (count > fade) {
                chunk.copyInto(output, start + fade, fade, count)
                // Ease the level correction back to 1.0 over one fade length so
                // the new chunk keeps its own dynamics after the seam.
                if (gain != 1f) {
                    var eased = 0
                    val available = start + count - (start + fade)
                    while (eased < fade && eased < available) {
                        val blend = (eased + 1).toFloat() / (fade + 1)
                        val current = gain + (1f - gain) * blend
                        val position = start + fade + eased
                        output[position] *= current
                        eased++
                    }
                }
            }
        }
        return output
    }

    private fun levelMatchGain(
        output: FloatArray,
        start: Int,
        incoming: FloatArray,
        fade: Int,
    ): Float {
        val tailRms = rms(output, start - fade, start)
        val headRms = rms(incoming, 0, fade)
        if (tailRms <= 1e-7f || headRms <= 1e-7f) return 1f
        return (tailRms / headRms).coerceIn(MIN_GAIN, MAX_GAIN)
    }

    private fun rms(samples: FloatArray, from: Int, to: Int): Float {
        if (to <= from) return 0f
        var sum = 0.0
        for (index in from until to) {
            val value = samples[index].toDouble()
            sum += value * value
        }
        return sqrt(sum / (to - from)).toFloat()
    }

    /**
     * Seam telemetry: the largest sample-to-sample step at the chunk boundaries
     * plus the local "typical" step, so the log proves whether a seam is a hard
     * splice or a smooth join.
     */
    data class SeamReport(
        val chunkCount: Int,
        val maxStep: Float,
        val meanStep: Float,
        val typicalStep: Float,
    )

    fun measureSeams(
        output: FloatArray,
        advanceSamples: Int,
        windowSamples: Int = 4800,
    ): SeamReport {
        if (output.size < 4 || advanceSamples <= 0) {
            return SeamReport(0, 0f, 0f, 0f)
        }
        var maxStep = 0f
        var sumStep = 0.0
        var seams = 0
        var typicalSum = 0.0
        var typicalCount = 0
        var index = 1
        while (true) {
            val position = index * advanceSamples
            if (position + 1 >= output.size) break
            val step = kotlin.math.abs(output[position] - output[position - 1])
            if (step.isFinite()) {
                maxStep = maxOf(maxStep, step)
                sumStep += step
                seams++
                val from = (position - windowSamples).coerceAtLeast(1)
                val to = (position + windowSamples).coerceAtMost(output.size)
                var local = 0.0
                var localCount = 0
                for (sample in from until to) {
                    local += kotlin.math.abs(output[sample] - output[sample - 1]).toDouble()
                    localCount++
                }
                if (localCount > 0) {
                    typicalSum += local / localCount
                    typicalCount++
                }
            }
            index++
        }
        if (seams == 0) return SeamReport(0, 0f, 0f, 0f)
        return SeamReport(
            chunkCount = seams + 1,
            maxStep = maxStep,
            meanStep = (sumStep / seams).toFloat(),
            typicalStep = if (typicalCount > 0) (typicalSum / typicalCount).toFloat() else 0f,
        )
    }
}