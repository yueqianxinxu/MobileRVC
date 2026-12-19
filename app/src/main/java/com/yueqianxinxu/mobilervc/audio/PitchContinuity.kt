package com.yueqianxinxu.mobilervc.audio

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Cross-chunk F0 continuity guard.
 *
 * RMVPE runs per 2-second chunk, so a whole chunk can be pushed one octave (or
 * a couple of semitones) by a harmonic/pitch-detection error. This pass uses
 * neighbouring chunk medians to pull back only clear outliers while leaving real
 * pitch progressions and vibrato untouched.
 */
object PitchContinuity {
    private const val MIN_VOICED_RATIO = 0.25
    private const val STABLE_STD_SEMITONES = 0.75
    private const val DRIFT_MIN_SEMITONES = 0.45
    private const val DRIFT_MAX_SEMITONES = 2.5
    private const val NEIGHBOUR_AGREEMENT_SEMITONES = 0.75

    fun smoothChunks(chunks: List<RmvpePitchData>): List<RmvpePitchData> =
        smoothChunksWithSilence(chunks).map { requireNotNull(it) }

    /**
     * Same correction as [smoothChunks], but silent chunks are represented by
     * null placeholders. Silent gaps are skipped when looking for neighbours so
     * a bypassed chunk does not disable correction of the chunks around it.
     */
    fun smoothChunksWithSilence(
        chunks: List<RmvpePitchData?>,
    ): List<RmvpePitchData?> {
        if (chunks.size < 2) return chunks
        val result = chunks.map { data ->
            data?.copy(
                pitch = data.pitch.copyOf(),
                pitchf = data.pitchf.copyOf(),
                f0 = data.f0.copyOf(),
            )
        }.toMutableList()
        val medians = result.map { data -> data?.let { voicedMedian(it.f0) } }.toMutableList()
        val stabilities = FloatArray(result.size) { index ->
            result[index]?.let { stabilitySemitones(it.f0) } ?: Float.MAX_VALUE
        }

        for (index in result.indices) {
            val data = result[index] ?: continue
            val currentMedian = medians[index] ?: continue
            if (voicedRatio(data.f0) < MIN_VOICED_RATIO) continue

            val previousIndex = (index - 1 downTo 0).firstOrNull { result[it] != null }
                ?: continue
            val nextIndex = (index + 1 until result.size).firstOrNull { result[it] != null }
                ?: continue
            val previousMedian = medians[previousIndex] ?: continue
            val nextMedian = medians[nextIndex] ?: continue

            if (abs(semitones(nextMedian, previousMedian)) > NEIGHBOUR_AGREEMENT_SEMITONES) {
                // Neighbours disagree: a real pitch movement, not a detection glitch.
                continue
            }
            if (stabilities[index] > STABLE_STD_SEMITONES) continue
            if (stabilities[previousIndex] > STABLE_STD_SEMITONES) continue
            if (stabilities[nextIndex] > STABLE_STD_SEMITONES) continue

            val reference = previousMedian
            val semitonesFromReference = semitones(currentMedian, reference)
            val factor = when {
                abs(semitonesFromReference) in 10.5..13.5 -> reference / currentMedian
                abs(semitonesFromReference) < DRIFT_MIN_SEMITONES -> 1f
                abs(semitonesFromReference) > DRIFT_MAX_SEMITONES -> 1f
                else -> reference / currentMedian
            }

            if (abs(factor - 1f) < 0.01f) continue
            applyFactor(data, factor)
            medians[index] = currentMedian * factor
        }
        return result
    }

    /** Crops or pads instead of time-stretching F0, which would bend pitch. */
    fun alignFrames(f0: FloatArray, targetFrames: Int): FloatArray {
        if (targetFrames <= 0) return FloatArray(0)
        if (f0.size == targetFrames) return f0.copyOf()
        val output = FloatArray(targetFrames)
        if (f0.isEmpty()) return output
        if (f0.size > targetFrames) {
            f0.copyInto(output, 0, 0, targetFrames)
        } else {
            f0.copyInto(output)
            val last = f0.last()
            for (index in f0.size until targetFrames) output[index] = last
        }
        return output
    }

    fun voicedMedian(f0: FloatArray): Float? {
        val voiced = f0.filter { it > 0f }.sorted()
        if (voiced.isEmpty()) return null
        return voiced[voiced.size / 2]
    }

    private fun voicedRatio(f0: FloatArray): Float {
        if (f0.isEmpty()) return 0f
        return f0.count { it > 0f }.toFloat() / f0.size
    }

    private fun stabilitySemitones(f0: FloatArray): Float {
        val median = voicedMedian(f0) ?: return Float.MAX_VALUE
        val deviations = f0.filter { it > 0f }.map { abs(semitones(it, median)) }
        if (deviations.isEmpty()) return Float.MAX_VALUE
        val mean = deviations.average()
        var variance = 0.0
        for (value in deviations) {
            val diff = value - mean
            variance += diff * diff
        }
        return sqrt(variance / deviations.size).toFloat()
    }

    private fun semitones(value: Float, reference: Float): Float {
        if (value <= 0f || reference <= 0f) return 0f
        return (12.0 * ln(value.toDouble() / reference.toDouble()) / ln(2.0)).toFloat()
    }

    private fun applyFactor(data: RmvpePitchData, factor: Float) {
        for (index in data.pitchf.indices) {
            if (data.pitchf[index] > 0f) {
                data.pitchf[index] *= factor
                data.f0[index] = data.pitchf[index]
            }
        }
        val quantized = RmvpePitch.quantizePitch(data.pitchf)
        quantized.copyInto(data.pitch)
    }

    /** Convenience for callers that only have Hz values. */
    fun rescale(f0: FloatArray, factor: Float): FloatArray =
        FloatArray(f0.size) { if (f0[it] > 0f) f0[it] * factor else 0f }
}