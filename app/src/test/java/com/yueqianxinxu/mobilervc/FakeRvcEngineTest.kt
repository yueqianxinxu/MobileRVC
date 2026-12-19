package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.InferenceState
import com.yueqianxinxu.mobilervc.domain.ModelSignature
import com.yueqianxinxu.mobilervc.domain.ModelTensorSignature
import com.yueqianxinxu.mobilervc.domain.RvcInferenceParams
import com.yueqianxinxu.mobilervc.engine.FakeRvcEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeRvcEngineTest {
    private fun params(modelPath: String = "content://models/voice.onnx") = RvcInferenceParams(
        modelPath = modelPath,
        audioPath = "content://audio/demo.wav",
        pitchShift = 3,
        pitchAlgorithm = "rmvpe",
        indexRate = 0.75f,
        protect = 0.33f,
        outputFormat = "m4a",
        nativeSampleRate = 48_000,
        modelSignature = ModelSignature(
            version = "v2",
            inputs = listOf(
                ModelTensorSignature("phone", listOf(1, 100, 768), "FLOAT"),
            ),
        ),
        hubertPath = "/tmp/hubert.onnx",
        rmvpePath = "/tmp/rmvpe.onnx",
        medianFilterRadius = 3,
        envelopeRatio = 0.25f,
        postResampleRate = 0,
    )

    @Test
    fun normalFlow_emitsLifecycleAndFakeOutput() = runBlocking {
        val states = mutableListOf<InferenceState>()

        FakeRvcEngine().convert(params(), states::add)

        assertTrue(states.first() is InferenceState.Preparing)
        assertTrue(states.any { it is InferenceState.Extracting })
        assertTrue(states.any { it is InferenceState.Inferencing })
        assertTrue(states.last() is InferenceState.Success)
        assertEquals("fake://MobileRVC/output.m4a", (states.last() as InferenceState.Success).outputPath)
    }

    @Test
    fun modelPathContainingError_emitsExactErrorWithoutProgressStages() = runBlocking {
        val states = mutableListOf<InferenceState>()

        FakeRvcEngine().convert(params("content://models/my-error.onnx"), states::add)

        assertTrue(states.first() is InferenceState.Preparing)
        assertEquals(
            "模型不兼容，缺少必需的张量节点",
            (states.last() as InferenceState.Error).message,
        )
        assertTrue(states.none { it is InferenceState.Extracting })
        assertTrue(states.none { it is InferenceState.Inferencing })
        assertTrue(states.none { it is InferenceState.Success })
    }
}