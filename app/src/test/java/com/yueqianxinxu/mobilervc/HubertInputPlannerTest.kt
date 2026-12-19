package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.engine.HubertInputPlanner
import org.junit.Assert.assertEquals
import org.junit.Test

class HubertInputPlannerTest {
    @Test
    fun tenSecondChunk_isPaddedToEvenFeatureFrames() {
        assertEquals(499, HubertInputPlanner.featureFrames(160_000))
        assertEquals(160_320, HubertInputPlanner.paddedSampleCount(160_000))
        assertEquals(500, HubertInputPlanner.featureFrames(160_320))
        assertEquals(0, HubertInputPlanner.featureFrames(160_320) % 2)
    }

    @Test
    fun alreadyEvenInput_isNotChanged() {
        assertEquals(160_320, HubertInputPlanner.paddedSampleCount(160_320))
        assertEquals(500, HubertInputPlanner.featureFrames(160_320))
    }

    @Test
    fun targetFramePlanner_matchesMainModelSliceLengths() {
        val twoSecond = HubertInputPlanner.sampleCountForFeatureFrames(
            baseSamples = 32_000,
            targetFrames = 100,
        )
        assertEquals(32_320, twoSecond)
        assertEquals(100, HubertInputPlanner.featureFrames(twoSecond))

        val fiveSecond = HubertInputPlanner.sampleCountForFeatureFrames(
            baseSamples = 80_000,
            targetFrames = 250,
        )
        assertEquals(80_320, fiveSecond)
        assertEquals(250, HubertInputPlanner.featureFrames(fiveSecond))

        val tenSecond = HubertInputPlanner.sampleCountForFeatureFrames(
            baseSamples = 160_000,
            targetFrames = 500,
        )
        assertEquals(160_320, tenSecond)
        assertEquals(500, HubertInputPlanner.featureFrames(tenSecond))
    }
}