package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.audio.RmsEnvelope
import org.junit.Assert.assertEquals
import org.junit.Test

class RmsEnvelopeTest {
    @Test
    fun rateOne_keepsGeneratedEnvelope() {
        val input = FloatArray(16_000) { 0.5f }
        val output = FloatArray(48_000) { 1f }

        val result = RmsEnvelope.changeRms(input, 16_000, output, 48_000, 1f)

        assertEquals(1f, result[0], 0.0001f)
        assertEquals(1f, result.last(), 0.0001f)
    }

    @Test
    fun rateZero_matchesInputEnvelope() {
        val input = FloatArray(16_000) { 0.5f }
        val output = FloatArray(48_000) { 1f }

        val result = RmsEnvelope.changeRms(input, 16_000, output, 48_000, 0f)

        assertEquals(0.5f, result[0], 0.0001f)
        assertEquals(0.5f, result.last(), 0.0001f)
    }

    @Test
    fun intermediateRate_movesTowardInputEnvelope() {
        val input = FloatArray(16_000) { 0.5f }
        val output = FloatArray(48_000) { 1f }

        val result = RmsEnvelope.changeRms(input, 16_000, output, 48_000, 0.5f)

        assertEquals(0.7071f, result[0], 0.002f)
    }

    @Test
    fun envelopeUsesHalfSecondHop() {
        val samples = FloatArray(16_000) { 0.5f }
        val envelope = RmsEnvelope.rmsEnvelope(samples, 16_000)

        assertEquals(0.5f, envelope[0], 0.0001f)
    }
}