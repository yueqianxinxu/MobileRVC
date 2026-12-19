package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.engine.SilenceGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SilenceGateTest {
    @Test
    fun digitalZero_isSilent() {
        assertTrue(SilenceGate.isSilent(FloatArray(1600)))
    }

    @Test
    fun nearZeroNoise_isSilent() {
        val samples = FloatArray(1600) { if (it % 2 == 0) 1e-6f else -1e-6f }
        assertTrue(SilenceGate.isSilent(samples))
    }

    @Test
    fun quietButAudibleTone_isNotSilent() {
        val samples = FloatArray(1600) { 1e-3f }
        assertFalse(SilenceGate.isSilent(samples))
    }

    @Test
    fun minusFiftyDbfsTone_isNotSilent() {
        val samples = FloatArray(1600) { 0.00316f }
        assertFalse(SilenceGate.isSilent(samples))
    }

    @Test
    fun minusSeventyDbfsTone_isSilent() {
        val samples = FloatArray(1600) { 0.000316f }
        assertTrue(SilenceGate.isSilent(samples))
    }

    @Test
    fun zeroPaddingOfShortLastChunk_doesNotCreateFalseSilence() {
        val samples = FloatArray(32_000)
        for (index in 0 until 16_000) samples[index] = 0.01f
        assertFalse(SilenceGate.isSilent(samples, validSamples = 16_000))
        assertTrue(SilenceGate.isSilent(samples, validSamples = 0))
    }

    @Test
    fun lowPeakButHighRms_isNotSilent() {
        val samples = FloatArray(1600) { 1e-3f }
        assertFalse(SilenceGate.isSilent(samples))
    }

    @Test
    fun thresholdsFollowUserSensitivity() {
        val low = SilenceGate.thresholdsFor(-80)
        assertEquals(1e-4f, low.rms, 1e-8f)
        assertEquals(1e-3f, low.peak, 1e-7f)

        val medium = SilenceGate.thresholdsFor(-65)
        assertEquals(5.623e-4f, medium.rms, 1e-7f)
        assertEquals(5.623e-3f, medium.peak, 1e-6f)

        val high = SilenceGate.thresholdsFor(-30)
        assertEquals(0.03162f, high.rms, 1e-5f)
        assertEquals(0.3162f, high.peak, 1e-4f)
    }

    @Test
    fun thresholdsClampToSupportedRange() {
        assertEquals(SilenceGate.thresholdsFor(-80).rms, SilenceGate.thresholdsFor(-200).rms, 1e-9f)
        assertEquals(SilenceGate.thresholdsFor(-30).rms, SilenceGate.thresholdsFor(0).rms, 1e-9f)
    }

    @Test
    fun emptyChunk_isSilent() {
        assertTrue(SilenceGate.isSilent(FloatArray(0)))
    }
}