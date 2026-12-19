package com.yueqianxinxu.mobilervc.engine

import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Conservative whole-chunk silence gate.
 *
 * Only near-digital-silence is skipped: both the peak and the RMS must be below
 * the thresholds. This avoids dropping whispers, breaths or weak consonants.
 */
object SilenceGate {
    /** ~-45 dBFS. */
    const val PEAK_THRESHOLD = 0.0056f

    /** ~-65 dBFS. */
    const val RMS_THRESHOLD = 0.00056f

    /** 100 ms at 16 kHz. */
    const val SUBFRAME_SAMPLES = 1_600

    data class Stats(
        val peak: Float,
        val rms: Float,
        val silent: Boolean,
    )

    fun analyze(
        samples: FloatArray,
        validSamples: Int = samples.size,
        peakThreshold: Float = PEAK_THRESHOLD,
        rmsThreshold: Float = RMS_THRESHOLD,
    ): Stats {
        val count = validSamples.coerceIn(0, samples.size)
        if (count == 0) return Stats(0f, 0f, true)
        var peak = 0f
        var sumSquares = 0.0
        for (index in 0 until count) {
            val value = samples[index]
            if (!value.isFinite()) {
                // Never bypass corrupt audio; let the normal pipeline surface it.
                return Stats(Float.NaN, Float.NaN, false)
            }
            val absolute = kotlin.math.abs(value)
            if (absolute > peak) peak = absolute
            sumSquares += value.toDouble() * value.toDouble()
        }
        val rms = sqrt(sumSquares / count).toFloat()
        val silent = peak <= peakThreshold && rms <= rmsThreshold
        return Stats(peak = peak, rms = rms, silent = silent)
    }

    fun isSilent(
        samples: FloatArray,
        validSamples: Int = samples.size,
        peakThreshold: Float = PEAK_THRESHOLD,
        rmsThreshold: Float = RMS_THRESHOLD,
    ): Boolean = analyze(samples, validSamples, peakThreshold, rmsThreshold).silent

    /**
     * Sub-frame gate used by the long-context mode: the 2 s window is split into
     * 100 ms slices and the window is silent only if **every** slice is silent.
     * A single quiet onset sub-frame is therefore enough to keep the window,
     * which the whole-window average would otherwise swallow.
     */
    fun isSilentBySubframes(
        samples: FloatArray,
        validSamples: Int = samples.size,
        peakThreshold: Float = PEAK_THRESHOLD,
        rmsThreshold: Float = RMS_THRESHOLD,
        subframeSamples: Int = SUBFRAME_SAMPLES,
    ): Boolean {
        val count = validSamples.coerceIn(0, samples.size)
        if (count == 0) return true
        val step = subframeSamples.coerceAtLeast(1)
        var start = 0
        while (start < count) {
            val end = minOf(start + step, count)
            var peak = 0f
            var sumSquares = 0.0
            for (index in start until end) {
                val value = samples[index]
                if (!value.isFinite()) return false
                val absolute = kotlin.math.abs(value)
                if (absolute > peak) peak = absolute
                sumSquares += value.toDouble() * value.toDouble()
            }
            val rms = sqrt(sumSquares / (end - start)).toFloat()
            if (peak > peakThreshold || rms > rmsThreshold) return false
            start = end
        }
        return true
    }

    data class Thresholds(
        val peak: Float,
        val rms: Float,
    )

    /**
     * Maps the user-facing sensitivity (-80..-30 dBFS) to RMS + peak guards.
     * The peak guard is 20 dB above RMS so isolated clicks are less likely to
     * make an otherwise silent chunk look active.
     */
    fun thresholdsFor(db: Int): Thresholds {
        val clamped = db.coerceIn(-80, -30)
        val rms = 10.0.pow(clamped / 20.0).toFloat()
        val peak = 10.0.pow((clamped + 20) / 20.0).toFloat()
        return Thresholds(peak = peak, rms = rms)
    }
}