package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.InferenceState
import com.yueqianxinxu.mobilervc.domain.isRunning
import com.yueqianxinxu.mobilervc.domain.overallProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InferenceStateTest {
    @Test
    fun runningStates_onlyCoverLifecycleBeforeTerminalState() {
        assertTrue(InferenceState.Preparing.isRunning)
        assertTrue(InferenceState.Analyzing(0.5f).isRunning)
        assertTrue(InferenceState.Extracting(0.2f).isRunning)
        assertTrue(InferenceState.Inferencing(0.8f).isRunning)
        assertTrue(InferenceState.Encoding(0.5f).isRunning)
        assertFalse(InferenceState.Success("fake://out.m4a").isRunning)
        assertFalse(InferenceState.Error("boom").isRunning)
    }

    @Test
    fun overallProgress_isDerivedFromEngineState() {
        assertEquals(0f, InferenceState.Preparing.overallProgress!!, 0.0001f)
        assertEquals(0.11f, InferenceState.Analyzing(0.5f).overallProgress!!, 0.0001f)
        assertEquals(0.20f, InferenceState.Analyzing(1f).overallProgress!!, 0.0001f)
        assertEquals(0.35f, InferenceState.Extracting(0.5f).overallProgress!!, 0.0001f)
        assertEquals(0.70f, InferenceState.Inferencing(0.5f).overallProgress!!, 0.0001f)
        assertEquals(0.95f, InferenceState.Encoding(0.5f).overallProgress!!, 0.0001f)
        assertEquals(1f, InferenceState.Success("fake://out.m4a").overallProgress!!, 0.0001f)
        assertNull(InferenceState.Error("boom").overallProgress)
    }

    @Test
    fun success_carriesRealPathAndDisplayMessageSeparately() {
        val success = InferenceState.Success(
            outputPath = "/data/user/0/app/files/outputs/real.wav",
            message = "输出文件: /data/user/0/app/files/outputs/real.wav\nRTF: 0.5",
        )

        assertEquals("/data/user/0/app/files/outputs/real.wav", success.outputPath)
        assertTrue(success.message.contains("RTF"))
    }
}