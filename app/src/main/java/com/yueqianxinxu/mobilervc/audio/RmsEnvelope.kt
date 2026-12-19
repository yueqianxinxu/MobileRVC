package com.yueqianxinxu.mobilervc.audio

import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Port of RVC's `change_rms` (pipeline.py):
 *
 *   rms1 = RMS envelope of the 16 kHz input  (1 s window, 0.5 s hop)
 *   rms2 = RMS envelope of the output
 *   data2 *= rms1^(1 - rate) * rms2^(rate - 1)
 *
 * rate = 1 keeps the generated envelope, rate = 0 forces the input envelope.
 */
object RmsEnvelope {
    private const val EPSILON = 1e-6f

    fun changeRms(
        input: FloatArray,
        inputSampleRate: Int,
        output: FloatArray,
        outputSampleRate: Int,
        rate: Float,
    ): FloatArray {
        if (output.isEmpty()) return output.copyOf()
        if (rate >= 1f) return output.copyOf()
        val clamped = rate.coerceIn(0f, 1f)
        val inputEnvelope = interpolate(rmsEnvelope(input, inputSampleRate), output.size)
        val outputEnvelope = interpolate(rmsEnvelope(output, outputSampleRate), output.size)
        val result = FloatArray(output.size)
        for (index in output.indices) {
            val target = inputEnvelope[index].coerceAtLeast(EPSILON)
            val source = outputEnvelope[index].coerceAtLeast(EPSILON)
            val gain = target.toDouble().pow((1.0 - clamped).toDouble()) *
                source.toDouble().pow((clamped - 1.0).toDouble())
            result[index] = (output[index] * gain).toFloat()
        }
        return result
    }

    /** Frame RMS with a 1 s window and 0.5 s hop, matching librosa's shape. */
    fun rmsEnvelope(samples: FloatArray, sampleRate: Int): FloatArray {
        if (samples.isEmpty()) return FloatArray(0)
        val frame = sampleRate.coerceAtLeast(1)
        val hop = (sampleRate / 2).coerceAtLeast(1)
        val count = if (samples.size <= frame) 1 else (samples.size - frame) / hop + 1
        return FloatArray(count) { index ->
            val start = index * hop
            val end = (start + frame).coerceAtMost(samples.size)
            if (end <= start) {
                0f
            } else {
                var sum = 0.0
                for (position in start until end) {
                    val value = samples[position].toDouble()
                    sum += value * value
                }
                sqrt(sum / (end - start)).toFloat()
            }
        }
    }

    private fun interpolate(envelope: FloatArray, targetSize: Int): FloatArray {
        if (envelope.isEmpty()) return FloatArray(targetSize)
        if (targetSize <= 1) return FloatArray(targetSize) { envelope.first() }
        if (envelope.size == 1) return FloatArray(targetSize) { envelope[0] }
        val output = FloatArray(targetSize)
        val step = (envelope.size - 1).toDouble() / (targetSize - 1).toDouble()
        for (index in output.indices) {
            val source = index * step
            val left = source.toInt().coerceIn(0, envelope.lastIndex)
            val right = (left + 1).coerceAtMost(envelope.lastIndex)
            val fraction = (source - left).toFloat()
            output[index] = envelope[left] * (1f - fraction) + envelope[right] * fraction
        }
        return output
    }
}