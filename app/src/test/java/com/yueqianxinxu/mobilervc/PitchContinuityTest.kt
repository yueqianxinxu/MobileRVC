package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.audio.PitchContinuity
import com.yueqianxinxu.mobilervc.audio.RmvpePitch
import com.yueqianxinxu.mobilervc.audio.RmvpePitchData
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PitchContinuityTest {
    private fun chunk(f0: Float, frames: Int = 20): RmvpePitchData =
        RmvpePitchData(
            pitch = RmvpePitch.quantizePitch(FloatArray(frames) { f0 }),
            pitchf = FloatArray(frames) { f0 },
            f0 = FloatArray(frames) { f0 },
        )

    private fun median(data: RmvpePitchData): Float {
        val voiced = data.f0.filter { it > 0f }.sorted()
        return if (voiced.isEmpty()) 0f else voiced[voiced.size / 2]
    }

    @Test
    fun quantize_matchesRvcMelBins() {
        val pitch = RmvpePitch.quantizePitch(
            floatArrayOf(0f, 60f, 200f, 220f, 440f, 441f, 880f, 1100f),
        )
        assertArrayEquals(intArrayOf(1, 5, 54, 60, 122, 123, 217, 255), pitch)
    }

    @Test
    fun octaveUpChunk_isPulledBackToNeighbours() {
        val chunks = listOf(chunk(200f), chunk(400f), chunk(200f))
        val smoothed = PitchContinuity.smoothChunks(chunks)
        assertEquals(200f, median(smoothed[1]), 1f)
        assertEquals(RmvpePitch.quantizePitch(FloatArray(1) { 200f })[0], smoothed[1].pitch[0])
    }

    @Test
    fun octaveDownChunk_isPulledBackToNeighbours() {
        val chunks = listOf(chunk(400f), chunk(200f), chunk(400f))
        val smoothed = PitchContinuity.smoothChunks(chunks)
        assertEquals(400f, median(smoothed[1]), 1f)
    }

    @Test
    fun twoSemitoneDriftChunk_isAlignedWhenNeighboursAgree() {
        val chunks = listOf(chunk(200f), chunk(230f), chunk(200f))
        val smoothed = PitchContinuity.smoothChunks(chunks)
        assertEquals(200f, median(smoothed[1]), 1f)
    }

    @Test
    fun genuinePitchProgression_isNotFlattened() {
        val chunks = listOf(chunk(200f), chunk(240f), chunk(280f))
        val smoothed = PitchContinuity.smoothChunks(chunks)
        assertEquals(240f, median(smoothed[1]), 0.5f)
    }

    @Test
    fun gradualMotion_isNotFlattened() {
        val chunks = listOf(chunk(200f), chunk(210f), chunk(220f))
        val smoothed = PitchContinuity.smoothChunks(chunks)
        assertEquals(210f, median(smoothed[1]), 0.5f)
    }

    @Test
    fun tinyDrift_isLeftUntouched() {
        val chunks = listOf(chunk(200f), chunk(202f), chunk(200f))
        val smoothed = PitchContinuity.smoothChunks(chunks)
        assertEquals(202f, median(smoothed[1]), 0.2f)
    }

    @Test
    fun unvoicedChunk_isLeftUntouched() {
        val chunks = listOf(chunk(200f), chunk(0f), chunk(200f))
        val smoothed = PitchContinuity.smoothChunks(chunks)
        assertEquals(0f, median(smoothed[1]), 0.001f)
    }

    @Test
    fun alignFrames_cropsInsteadOfStretching() {
        val f0 = FloatArray(201) { if (it < 100) 200f else 400f }
        val aligned = PitchContinuity.alignFrames(f0, 200)
        assertEquals(200, aligned.size)
        assertEquals(400f, aligned[199], 0.001f)
    }

    @Test
    fun alignFrames_padsWithLastValue() {
        val f0 = FloatArray(199) { 220f }
        val aligned = PitchContinuity.alignFrames(f0, 200)
        assertEquals(200, aligned.size)
        assertEquals(220f, aligned[199], 0.001f)
    }

    @Test
    fun smoothingKeepsChunkCountAndPitchPairsConsistent() {
        val chunks = listOf(chunk(200f), chunk(400f), chunk(200f))
        val smoothed = PitchContinuity.smoothChunks(chunks)
        assertEquals(3, smoothed.size)
        smoothed.forEach { data ->
            assertEquals(data.pitchf.size, data.pitch.size)
            for (index in data.pitchf.indices) {
                val expected = if (data.pitchf[index] <= 0f) 1 else
                    RmvpePitch.quantizePitch(floatArrayOf(data.pitchf[index]))[0]
                assertEquals(expected, data.pitch[index])
            }
        }
    }

    @Test
    fun decode_alignmentCropsInsteadOfStretching() {
        val frames = 201
        val salience = FloatArray(frames * 360)
        val highBin = 219
        val lowBin = 159
        for (frame in 0 until frames) {
            salience[frame * 360 + if (frame < 200) highBin else lowBin] = 1f
        }
        val data = RmvpePitch.decode(
            salience = salience,
            frames = frames,
            pitchShift = 0,
            medianFilterRadius = 0,
            targetFrames = 200,
        )
        assertEquals(200, data.pitchf.size)
        assertTrue(
            "crop should keep the 400 Hz tail, got ${data.pitchf[199]}",
            data.pitchf[199] > 300f,
        )
    }

    @Test
    fun silentGap_stillAllowsCorrectionAcrossIt() {
        val chunks = listOf<RmvpePitchData?>(chunk(200f), null, chunk(400f), chunk(200f))
        val smoothed = PitchContinuity.smoothChunksWithSilence(chunks)
        assertNull(smoothed[1])
        assertEquals(200f, median(smoothed[2]!!), 1f)
    }

    @Test
    fun silentChunks_arePreservedInPlace() {
        val chunks = listOf<RmvpePitchData?>(chunk(0f), null, chunk(0f))
        val smoothed = PitchContinuity.smoothChunksWithSilence(chunks)
        assertEquals(3, smoothed.size)
        assertNull(smoothed[1])
        assertEquals(0f, median(smoothed[0]!!), 0.001f)
    }

    @Test
    fun allSilence_isUnchanged() {
        val chunks = listOf(chunk(0f), chunk(0f))
        val smoothed = PitchContinuity.smoothChunks(chunks)
        assertTrue(smoothed.all { it.f0.all { value -> value == 0f } })
    }
}