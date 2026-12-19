package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.engine.SilenceGate
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The whole-window gate averages a quiet onset away; the sub-frame gate must
 * keep it. This is the "never swallow a soft first syllable" contract.
 */
class SubframeSilenceGateTest {
    private val rate = 16_000
    private val window = 32_000
    private val subframe = 1_600

    private fun sine(seconds: Double, rmsDb: Double): FloatArray {
        val n = (seconds * rate).toInt()
        val amplitude = sqrt(2.0) * Math.pow(10.0, rmsDb / 20.0)
        return FloatArray(n) { (amplitude * sin(2.0 * PI * 440.0 * it / rate)).toFloat() }
    }

    private fun thresholds(db: Int) = SilenceGate.thresholdsFor(db)

    @Test
    fun quietOnsetIsKeptBySubframesButLostByWholeWindow() {
        val win = FloatArray(window)
        val onset = sine(0.25, -28.0)
        onset.copyInto(win, destinationOffset = (1.6 * rate).toInt())
        val t = thresholds(-30)
        // whole-window RMS = -28 + 10*log10(0.125) = -37 dB -> silently skipped
        assertTrue(
            SilenceGate.isSilent(win, window, t.peak, t.rms),
        )
        // one 100 ms sub-frame is above -30 dB -> must be processed
        assertFalse(
            SilenceGate.isSilentBySubframes(win, window, t.peak, t.rms, subframe),
        )
    }

    @Test
    fun digitalSilenceIsSkipped() {
        val t = thresholds(-65)
        assertTrue(
            SilenceGate.isSilentBySubframes(FloatArray(window), window, t.peak, t.rms, subframe),
        )
    }

    @Test
    fun continuousToneIsProcessed() {
        val t = thresholds(-65)
        val win = sine(2.0, -12.0)
        assertFalse(
            SilenceGate.isSilentBySubframes(win, window, t.peak, t.rms, subframe),
        )
    }

    @Test
    fun partialValidWindowOnlyChecksRealSamples() {
        val t = thresholds(-65)
        val win = FloatArray(window)
        sine(0.3, -20.0).copyInto(win)
        assertFalse(
            SilenceGate.isSilentBySubframes(win, validSamples = 4_800, peakThreshold = t.peak, rmsThreshold = t.rms, subframeSamples = subframe),
        )
        assertTrue(
            SilenceGate.isSilentBySubframes(win, validSamples = 0, peakThreshold = t.peak, rmsThreshold = t.rms, subframeSamples = subframe),
        )
    }
}