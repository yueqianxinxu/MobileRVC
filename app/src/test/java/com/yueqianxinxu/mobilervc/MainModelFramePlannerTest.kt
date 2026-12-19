package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.ModelSignature
import com.yueqianxinxu.mobilervc.domain.ModelTensorSignature
import com.yueqianxinxu.mobilervc.engine.MainModelFramePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainModelFramePlannerTest {
    private fun signature(phoneShape: List<Long>) = ModelSignature(
        version = "v2",
        inputs = listOf(
            ModelTensorSignature("phone", phoneShape, "FLOAT"),
            ModelTensorSignature("pitch", listOf(1, -1), "INT64"),
            ModelTensorSignature("pitchf", listOf(1, -1), "FLOAT"),
        ),
    )

    @Test
    fun fixedPhoneFrames_areUsedDirectly() {
        val plan = MainModelFramePlanner.infer(signature(listOf(1, 200, 768)))
        assertTrue(plan.fixed)
        assertEquals(200, plan.frames)
    }

    @Test
    fun dynamicPhoneFrames_useSafeDefault() {
        val plan = MainModelFramePlanner.infer(signature(listOf(1, -1, 768)))
        assertFalse(plan.fixed)
        assertEquals(MainModelFramePlanner.DEFAULT_DYNAMIC_FRAMES, plan.frames)
    }

    @Test
    fun dynamicZeroDimension_usesSafeDefault() {
        val plan = MainModelFramePlanner.infer(signature(listOf(1, 0, 768)))
        assertFalse(plan.fixed)
        assertEquals(500, plan.frames)
    }

    @Test
    fun sliceLength_convertsToAudioAndHubertFrames() {
        assertEquals(32_000, MainModelFramePlanner.audioSamples16k(200))
        assertEquals(80_000, MainModelFramePlanner.audioSamples16k(500))
        assertEquals(100, MainModelFramePlanner.hubertRawFrames(200))
        assertEquals(250, MainModelFramePlanner.hubertRawFrames(500))
    }

    @Test
    fun frameCandidates_dynamicStartsAt500Then1000() {
        val plan = MainModelFramePlanner.infer(signature(listOf(1, -1, 768)))
        assertEquals(
            listOf(500, 1000),
            MainModelFramePlanner.frameCandidates(plan),
        )
    }

    @Test
    fun frameCandidates_fixedShapeDoesNotRetryWithOtherSizes() {
        val plan = MainModelFramePlanner.infer(signature(listOf(1, 200, 768)))
        assertEquals(listOf(200), MainModelFramePlanner.frameCandidates(plan))
    }

    @Test
    fun declaredFramesOrNull_onlyReturnsStaticShapes() {
        assertEquals(
            200,
            MainModelFramePlanner.declaredFramesOrNull(signature(listOf(1, 200, 768))),
        )
        assertEquals(
            null,
            MainModelFramePlanner.declaredFramesOrNull(signature(listOf(1, -1, 768))),
        )
    }

    @Test
    fun reshapeError_infersBakedTracedFrameCount() {
        val errorAt500 = "Input shape:{1,2,500199}, requested shape:{1,2,501,999}"
        assertEquals(200, MainModelFramePlanner.suggestFromReshapeError(errorAt500, 500))

        val errorAt1000 = "Input shape:{1,2,2000199}, requested shape:{1,2,1001,1999}"
        assertEquals(200, MainModelFramePlanner.suggestFromReshapeError(errorAt1000, 1000))
    }
}