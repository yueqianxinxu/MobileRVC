package com.yueqianxinxu.mobilervc.engine

import android.util.Log
import com.yueqianxinxu.mobilervc.domain.InferenceState
import com.yueqianxinxu.mobilervc.domain.RvcEngine
import com.yueqianxinxu.mobilervc.domain.RvcInferenceParams
import kotlinx.coroutines.delay

/**
 * Black-box stand-in for the future ONNX-backed RVC engine.
 *
 * This class intentionally contains no tensor, audio, model or inference logic.
 * It only emits the same lifecycle contract the real engine will implement.
 */
class FakeRvcEngine : RvcEngine {
    override suspend fun convert(
        params: RvcInferenceParams,
        onState: (InferenceState) -> Unit,
    ) {
        onState(InferenceState.Preparing)

        Log.i(TAG, "正在读取模型签名")
        delay(220L)

        Log.i(TAG, "触发防御性适配")
        delay(220L)

        if (params.modelPath.contains("error", ignoreCase = true)) {
            onState(InferenceState.Error("模型不兼容，缺少必需的张量节点"))
            return
        }

        onState(InferenceState.Extracting(0f))
        for (step in 1..20) {
            delay(70L)
            onState(InferenceState.Extracting(step / 20f))
        }

        onState(InferenceState.Inferencing(0f))
        for (step in 1..20) {
            delay(90L)
            onState(InferenceState.Inferencing(step / 20f))
        }

        val extension = params.outputFormat.ifBlank { "m4a" }
        onState(InferenceState.Success("fake://MobileRVC/output.$extension"))
    }

    private companion object {
        const val TAG = "FakeRvcEngine"
    }
}