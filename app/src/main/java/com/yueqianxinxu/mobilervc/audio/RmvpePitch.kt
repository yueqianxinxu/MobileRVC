package com.yueqianxinxu.mobilervc.audio

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

data class RmvpePitchData(
    val pitch: IntArray,
    val pitchf: FloatArray,
    val f0: FloatArray,
)

object RmvpePitch {
    private const val BINS = 360
    private const val CENTS_OFFSET = 1997.3794084376191
    private const val VOICING_THRESHOLD = 0.03f
    private const val F0_MIN = 50.0
    private const val F0_MAX = 1100.0

    fun decode(
        salience: FloatArray,
        frames: Int,
        pitchShift: Int,
        medianFilterRadius: Int,
        targetFrames: Int = frames,
    ): RmvpePitchData {
        require(frames >= 0 && salience.size >= frames * BINS) {
            "RMVPE salience shape mismatch: frames=$frames, values=${salience.size}"
        }
        val f0 = FloatArray(frames)
        for (frame in 0 until frames) {
            val offset = frame * BINS
            var maxBin = 0
            var confidence = salience[offset]
            for (bin in 1 until BINS) {
                val value = salience[offset + bin]
                if (value > confidence) {
                    confidence = value
                    maxBin = bin
                }
            }
            if (confidence < VOICING_THRESHOLD) {
                f0[frame] = 0f
                continue
            }
            var weightSum = 0.0
            var centsSum = 0.0
            for (bin in (maxBin - 4)..(maxBin + 4)) {
                if (bin !in 0 until BINS) continue
                val weight = salience[offset + bin].toDouble()
                if (weight <= 0.0) continue
                val cents = 20.0 * bin + CENTS_OFFSET
                weightSum += weight
                centsSum += weight * cents
            }
            val cents = if (weightSum > 0.0) centsSum / weightSum else 20.0 * maxBin + CENTS_OFFSET
            f0[frame] = (10.0 * 2.0.pow(cents / 1200.0)).toFloat()
        }

        val shifted = if (pitchShift == 0) {
            f0
        } else {
            val factor = 2.0.pow(pitchShift / 12.0).toFloat()
            FloatArray(frames) { if (f0[it] > 0f) f0[it] * factor else 0f }
        }

        val filtered = medianFilter(shifted, medianFilterRadius)
        val alignedF0 = PitchContinuity.alignFrames(filtered, targetFrames)
        val pitchf = alignedF0.copyOf()
        val pitch = quantizePitch(pitchf)
        return RmvpePitchData(pitch = pitch, pitchf = pitchf, f0 = alignedF0)
    }

    private fun mel(frequency: Double): Double = 1127.0 * ln(1.0 + frequency / 700.0)

    /** Quantizes already pitch-shifted Hz values to RVC's 1..255 coarse bins. */
    fun quantizePitch(pitchf: FloatArray): IntArray {
        val melMin = mel(F0_MIN)
        val melMax = mel(F0_MAX)
        return IntArray(pitchf.size) { index ->
            val value = pitchf[index]
            if (value <= 0f) {
                1
            } else {
                val melValue = mel(value.toDouble())
                ((melValue - melMin) / (melMax - melMin) * 254.0 + 1.0)
                    .roundToInt()
                    .coerceIn(1, 255)
            }
        }
    }

    private fun medianFilter(input: FloatArray, radius: Int): FloatArray {
        if (radius <= 0 || input.isEmpty()) return input.copyOf()
        val output = FloatArray(input.size)
        for (index in input.indices) {
            val start = (index - radius).coerceAtLeast(0)
            val end = (index + radius).coerceAtMost(input.lastIndex)
            val window = FloatArray(end - start + 1) { input[start + it] }
            window.sort()
            output[index] = window[window.size / 2]
        }
        return output
    }
}