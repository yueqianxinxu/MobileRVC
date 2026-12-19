package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.engine.ChunkAssembler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChunkAssemblerPositionTest {
    @Test
    fun uniformStarts_matchLegacyAssemble() {
        val a = FloatArray(64) { 1f }
        val b = FloatArray(64) { 2f }
        val legacy = ChunkAssembler.assemble(
            chunks = listOf(a, b),
            expectedLength = 50 + 64,
            fadeSamples = 10,
            advanceSamples = 50,
        )
        val explicit = ChunkAssembler.assembleAt(
            chunks = listOf(a, b),
            expectedLength = 50 + 64,
            fadeSamples = 10,
            starts = intArrayOf(0, 50),
        )
        assertEquals(legacy.size, explicit.size)
        for (index in legacy.indices) {
            assertEquals("index=$index", legacy[index], explicit[index], 0.000001f)
        }
    }

    @Test
    fun gapBetweenChunks_staysSilent() {
        val a = FloatArray(32) { 1f }
        val b = FloatArray(32) { 1f }
        val result = ChunkAssembler.assembleAt(
            chunks = listOf(a, b),
            expectedLength = 128,
            fadeSamples = 8,
            starts = intArrayOf(0, 64),
        )
        assertEquals(1f, result[31], 0.0001f)
        for (index in 32 until 64) {
            assertEquals("index=$index", 0f, result[index], 0.000001f)
        }
        // The chunk fades in from the silent gap (equal-power), then reaches
        // full level after the fade region.
        assertTrue(result[64] < 0.2f)
        assertEquals(1f, result[64 + 8], 0.0001f)
    }
}