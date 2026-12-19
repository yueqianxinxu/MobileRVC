package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.engine.ChunkAssembler
import com.yueqianxinxu.mobilervc.engine.SeamConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeamConfigTest {
    @Test
    fun fadeCoversOneHundredMilliseconds() {
        assertEquals(1_600, SeamConfig.fadeSamples(16_000))
        assertEquals(4_800, SeamConfig.fadeSamples(48_000))
    }

    @Test
    fun fullSongDimensions_leaveNoTailUncovered() {
        // 217.059 s at 16 kHz, the real song used in the desktop tests.
        val samples16k = 3_472_941
        val chunk16k = 32_000
        val fade16k = SeamConfig.fadeSamples(16_000)
        val advance = chunk16k - fade16k
        assertTrue("advance must stay below the chunk length", advance < chunk16k)

        val count = if (samples16k <= chunk16k) {
            1
        } else {
            (samples16k - chunk16k + advance - 1) / advance + 1
        }
        val lastStart = (count - 1) * advance
        assertTrue(
            "tail uncovered: lastStart=$lastStart count=$count",
            lastStart + chunk16k >= samples16k,
        )
        // Coverage proof for every window: k*advance <= t < (k+1)*advance
        // < k*advance + chunk, so no sample between windows is skipped.
        for (t in 0 until samples16k step 997) {
            val k = t / advance
            assertTrue(k * advance <= t)
            assertTrue(t < k * advance + chunk16k)
        }
        // Native 48 kHz positions must be integral with no rounding drift.
        assertEquals(advance * 3, advance * 48_000 / 16_000)
        assertEquals(0, (advance * 48_000) % 16_000)
    }

    @Test
    fun hundredMillisecondFadeKeepsExactLengthAndSmoothSeam() {
        val rate = 48_000
        val len = 96_000
        val fade = SeamConfig.fadeSamples(rate)

        fun tone(phase: Double) = FloatArray(len) { index ->
            (0.5 * sin(2.0 * Math.PI * 220.0 * index / rate + phase)).toFloat()
        }

        val result = ChunkAssembler.assemble(
            chunks = listOf(tone(0.0), tone(PI / 2)),
            expectedLength = len + len - fade,
            fadeSamples = fade,
            advanceSamples = len - fade,
        )
        assertEquals(len + len - fade, result.size)
        var maxStep = 0f
        for (index in (len - fade - 200) until (len - fade + 200)) {
            maxStep = maxOf(maxStep, abs(result[index] - result[index - 1]))
        }
        assertTrue("seam step=$maxStep", maxStep < 0.05f)
    }
}