package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.engine.ChunkAssembler
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChunkAssemblerTest {
    private fun rms(samples: FloatArray, from: Int, to: Int): Float {
        var sum = 0.0
        for (index in from until to) sum += samples[index].toDouble() * samples[index]
        return sqrt(sum / (to - from)).toFloat()
    }

    @Test
    fun singleChunk_isUnchanged() {
        val chunk = floatArrayOf(1f, 2f, 3f, 4f)
        val result = ChunkAssembler.assemble(listOf(chunk), expectedLength = 4, fadeSamples = 2)
        assertEquals(4, result.size)
        assertEquals(1f, result[0], 0.0001f)
        assertEquals(4f, result[3], 0.0001f)
    }

    @Test
    fun overlapAdd_placesBothChunksAtTheirAdvance() {
        val a = FloatArray(64) { 1f }
        val b = FloatArray(64) { 1f }
        b[63] = 2f // marker so placement is observable
        val result = ChunkAssembler.assemble(
            chunks = listOf(a, b),
            expectedLength = 50 + 64,
            fadeSamples = 10,
            advanceSamples = 50,
        )
        assertEquals(114, result.size)
        assertEquals(1f, result[0], 0.0001f)
        assertEquals(1f, result[49], 0.0001f)
        // marker lands at advance + chunkLen - 1
        assertEquals(2f, result[50 + 63], 0.0001f)
    }

    @Test
    fun identicalSignals_neverDipAtTheSeam() {
        val a = FloatArray(64) { 1f }
        val b = FloatArray(64) { 1f }
        val result = ChunkAssembler.assemble(
            chunks = listOf(a, b),
            expectedLength = 50 + 64,
            fadeSamples = 10,
            advanceSamples = 50,
        )
        // Equal-power weights can overshoot by up to +3 dB for perfectly
        // correlated content, but the seam must never collapse.
        for (index in 0 until 114) {
            assertTrue("index=$index value=${result[index]}", result[index] >= 0.999f)
        }
        assertTrue(result[55] < 1.45f)
    }

    @Test
    fun quieterIncomingChunk_isLiftedDuringTheFadeOnly() {
        val loud = FloatArray(400) { if (it % 2 == 0) 0.5f else -0.5f }
        val quiet = FloatArray(400) { if (it % 2 == 0) 0.25f else -0.25f }
        val advance = 300
        val fade = 40
        val result = ChunkAssembler.assemble(
            chunks = listOf(loud, quiet),
            expectedLength = advance + 400,
            fadeSamples = fade,
            advanceSamples = advance,
        )
        val before = rms(result, advance - fade, advance)
        val fadeRms = rms(result, advance, advance + fade)
        // Must not collapse into a hole (the old behaviour lost ~8 dB here).
        assertTrue("fade=$fadeRms before=$before", fadeRms > before * 0.9f)
        // ...and the correction must not permanently change the new chunk.
        val settled = rms(result, advance + 3 * fade, advance + 5 * fade)
        assertTrue("settled=$settled", abs(settled - 0.25f) < 0.02f)
    }

    @Test
    fun longTrack_keepsExactLengthWithoutDrift() {
        val chunks = List(100) { FloatArray(1000) { 0.1f } }
        val result = ChunkAssembler.assemble(
            chunks = chunks,
            expectedLength = 100_000,
            fadeSamples = 10,
            advanceSamples = 990,
        )
        assertEquals(100_000, result.size)
    }

    @Test
    fun seamStep_staysCloseToNaturalWaveformStep() {
        val rate = 48_000
        val len = 96_000
        val fade = 480
        fun tone(phase: Double) = FloatArray(len) { index ->
            (0.5 * sin(2.0 * Math.PI * 220.0 * index / rate + phase)).toFloat()
        }
        val result = ChunkAssembler.assemble(
            chunks = listOf(tone(0.0), tone(Math.PI / 2)),
            expectedLength = len + len - fade,
            fadeSamples = fade,
            advanceSamples = len - fade,
        )
        val seam = len - fade
        val step = abs(result[seam] - result[seam - 1])
        assertTrue("seam step too large: $step", step < 0.05f)
    }

    @Test
    fun emptyChunks_areIgnored() {
        val result = ChunkAssembler.assemble(
            listOf(FloatArray(0), floatArrayOf(1f, 2f)),
            expectedLength = 2,
            fadeSamples = 2,
        )
        assertEquals(2, result.size)
    }

    @Test
    fun measureSeams_reportsSpikeAgainstTypicalStep() {
        val samples = FloatArray(1000) { 0.01f * it }
        samples[500] = samples[499] + 0.5f
        val report = ChunkAssembler.measureSeams(
            output = samples,
            advanceSamples = 500,
            windowSamples = 400,
        )
        assertEquals(2, report.chunkCount)
        assertTrue(report.maxStep >= 0.49f)
        assertTrue(report.typicalStep < 0.02f)
    }
}