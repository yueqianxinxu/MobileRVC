package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.engine.LongContextPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LongContextPlannerTest {
    @Test
    fun constantsMatchTheFixedCProfile() {
        assertEquals(2, LongContextPlanner.BLOCKS)
        assertEquals(32_000, LongContextPlanner.BLOCK_SAMPLES)
        assertEquals(30_400, LongContextPlanner.BLOCK_STEP)
        assertEquals(128_320, LongContextPlanner.WINDOW)
        assertEquals(32_000, LongContextPlanner.LEAD)
        assertEquals(60_800, LongContextPlanner.STRIDE)
        assertEquals(1_600, LongContextPlanner.FADE)
    }

    @Test
    fun fullContextWindow_picksTheMiddleFourSeconds() {
        val plan = LongContextPlanner.plan(200_000)
        val window = plan.windows.first { it.windowStartSample == 60_800 }
        assertEquals(28_800, window.sliceStartSample)
        assertEquals(100, window.hubOffsetFrames)
        assertEquals(200, window.f0OffsetFrames)
        assertEquals(listOf(60_800, 91_200), window.blockStarts.toList())
        assertEquals(listOf(32_000, 32_000), window.blockValidSamples.toList())
    }

    @Test
    fun headWindowIsClippedNotShifted() {
        val plan = LongContextPlanner.plan(200_000)
        val first = plan.windows.first()
        assertEquals(0, first.windowStartSample)
        assertEquals(0, first.sliceStartSample)
        assertEquals(0, first.hubOffsetFrames)
        assertEquals(listOf(0, 30_400), first.blockStarts.toList())
    }

    @Test
    fun realSongWindowCountAndTail() {
        val samples = 3_472_941
        val plan = LongContextPlanner.plan(samples)
        assertEquals(58, plan.windows.size)
        val last = plan.windows.last()
        assertEquals(3_465_600, last.windowStartSample)
        assertEquals(listOf(7_341, 0), last.blockValidSamples.toList())
    }

    @Test
    fun fadeScalesToTheNativeSampleRateAndCoversTheWholeOverlap() {
        assertEquals(1_600, LongContextPlanner.fadeSamplesAt(16_000))
        assertEquals(4_800, LongContextPlanner.fadeSamplesAt(48_000))
        assertEquals(4_410, LongContextPlanner.fadeSamplesAt(44_100))
        // The fade must equal the native overlap, otherwise the assembler
        // overwrites the rest of the overlap and splices hard at the fade end.
        listOf(44_100, 48_000).forEach { rate ->
            val nativeStep = (LongContextPlanner.BLOCK_STEP.toLong() * rate / 16_000).toInt()
            val nativeBlock = (LongContextPlanner.BLOCK_SAMPLES.toLong() * rate / 16_000).toInt()
            assertEquals(nativeBlock - nativeStep, LongContextPlanner.fadeSamplesAt(rate))
        }
    }

    @Test
    fun consecutiveBlocksAlwaysOverlapByTheFadeLength() {
        val starts = LongContextPlanner.plan(3_472_941).windows
            .flatMap { window -> window.blockStarts.toList() }
            .distinct()
            .sorted()
        for (index in 0 until starts.size - 1) {
            val overlap = starts[index] + LongContextPlanner.BLOCK_SAMPLES - starts[index + 1]
            assertTrue(
                "blocks ${starts[index]} -> ${starts[index + 1]} overlap=$overlap",
                overlap >= LongContextPlanner.FADE,
            )
        }
    }

    @Test
    fun everySampleIsCoveredWithoutGaps() {
        val total = 3_472_941
        val plan = LongContextPlanner.plan(total)
        val intervals = plan.windows
            .flatMap { window ->
                window.blockStarts.indices.mapNotNull { block ->
                    val valid = window.blockValidSamples[block]
                    if (valid > 0) window.blockStarts[block] to window.blockStarts[block] + valid else null
                }
            }
            .sortedBy { it.first }
        assertEquals(0, intervals.first().first)
        var coveredUntil = 0
        intervals.forEach { (start, end) ->
            assertTrue("gap at $start", start <= coveredUntil)
            if (end > coveredUntil) coveredUntil = end
        }
        assertTrue("tail uncovered: $coveredUntil", coveredUntil >= total)
    }

    @Test
    fun frameOffsetsAreIntegral() {
        LongContextPlanner.plan(3_472_941).windows.forEach { window ->
            assertTrue(window.windowStartSample % 320 == 0)
            assertTrue(
                window.windowStartSample - window.sliceStartSample == window.hubOffsetFrames * 320,
            )
            assertTrue(
                window.windowStartSample - window.sliceStartSample == window.f0OffsetFrames * 160,
            )
        }
    }

    @Test
    fun zeroLengthProducesNoWindows() {
        assertTrue(LongContextPlanner.plan(0).windows.isEmpty())
    }
}