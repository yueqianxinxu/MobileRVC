package com.yueqianxinxu.mobilervc.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Band-limited resampler.
 *
 * The model input must be 16 kHz, and the source is usually 44.1/48 kHz. A
 * linear interpolator folds everything above the target Nyquist back into the
 * audible band (a 10 kHz tone reappears at ~6 kHz with half amplitude), which
 * measurably brightens the generated voice. This implementation uses a
 * Kaiser-windowed sinc kernel whose cutoff follows the lower of the two rates,
 * so downsampling is properly low-passed first.
 *
 * Edges are clamped to the first/last sample and the kernel weights are
 * normalised, so a constant signal stays exactly constant (no edge droop).
 */
object AudioResampler {
    private const val ZERO_CROSSINGS = 14
    private const val KAISER_BETA = 8.0
    private val i0Beta = besselI0(KAISER_BETA)

    fun resample(input: FloatArray, sourceRate: Int, targetRate: Int): FloatArray {
        if (input.isEmpty()) return FloatArray(0)
        require(sourceRate > 0 && targetRate > 0) { "采样率必须大于 0" }
        if (sourceRate == targetRate) return input.copyOf()

        val ratio = targetRate.toDouble() / sourceRate
        val cutoff = min(1.0, ratio)
        val halfWidth = ceil(ZERO_CROSSINGS / cutoff).toInt().coerceAtLeast(2)
        val outputSize = (input.size * ratio).roundToInt().coerceAtLeast(1)
        val step = 1.0 / ratio
        val output = FloatArray(outputSize)
        val last = input.lastIndex

        for (index in 0 until outputSize) {
            val center = index * step
            val from = floor(center).toInt() - halfWidth
            val to = ceil(center).toInt() + halfWidth
            var sum = 0.0
            var weightSum = 0.0
            for (tap in from..to) {
                val offset = center - tap
                if (abs(offset) > halfWidth) continue
                val weight = kernel(offset, cutoff, halfWidth)
                if (weight == 0.0) continue
                sum += input[tap.coerceIn(0, last)] * weight
                weightSum += weight
            }
            output[index] = if (abs(weightSum) > 1e-12) (sum / weightSum).toFloat() else 0f
        }
        return output
    }

    /** Resamples to an exact frame count (used for frame-aligned utilities). */
    fun resampleToLength(input: FloatArray, targetLength: Int): FloatArray {
        if (input.isEmpty() || targetLength <= 0) return FloatArray(targetLength.coerceAtLeast(0))
        if (input.size == targetLength) return input.copyOf()
        if (input.size == 1) return FloatArray(targetLength) { input[0] }
        val output = FloatArray(targetLength)
        val step = (input.size - 1).toDouble() / (targetLength - 1).coerceAtLeast(1)
        for (index in output.indices) {
            val sourcePosition = index * step
            val left = floor(sourcePosition).toInt().coerceIn(0, input.lastIndex)
            val right = (left + 1).coerceAtMost(input.lastIndex)
            val fraction = (sourcePosition - left).toFloat()
            output[index] = input[left] * (1f - fraction) + input[right] * fraction
        }
        return output
    }

    private fun kernel(offset: Double, cutoff: Double, halfWidth: Int): Double {
        val ratio = offset / halfWidth
        if (ratio <= -1.0 || ratio >= 1.0) return 0.0
        val window = besselI0(KAISER_BETA * sqrt(max(0.0, 1.0 - ratio * ratio))) / i0Beta
        val arg = PI * cutoff * offset
        val sinc = if (abs(arg) < 1e-9) 1.0 else sin(arg) / arg
        return cutoff * sinc * window
    }

    private fun besselI0(value: Double): Double {
        var sum = 1.0
        var term = 1.0
        val y = value * value / 4.0
        var order = 1
        while (order < 60) {
            term *= y / (order * order)
            sum += term
            if (term < sum * 1e-14) break
            order++
        }
        return sum
    }
}