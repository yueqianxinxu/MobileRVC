package com.yueqianxinxu.mobilervc.engine

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import com.yueqianxinxu.mobilervc.domain.ModelSignature
import com.yueqianxinxu.mobilervc.domain.ModelTensorSignature

/**
 * Reads the real input signature of an imported RVC model and locks the
 * supported version at import time.
 */
class OnnxModelInspector {
    fun inspect(modelPath: String): ModelSignature {
        var session: OrtSession? = null
        var options: OrtSession.SessionOptions? = null
        try {
            val env = OrtEnvironment.getEnvironment()
            options = OrtSession.SessionOptions()
            session = env.createSession(modelPath, options)

            val inputs = session.inputNames.mapNotNull { nodeName ->
                val info = session.inputInfo[nodeName]?.info as? TensorInfo
                    ?: return@mapNotNull null
                ModelTensorSignature(
                    name = nodeName,
                    shape = info.shape.toList(),
                    type = info.type.name,
                )
            }

            val phone = inputs.firstOrNull {
                AliasPool.matchByName(it.name)?.role == ModelInputRole.PHONE
            } ?: throw IllegalArgumentException("模型缺少 phone 节点，已拒绝导入")

            when (val dimension = phone.shape.lastOrNull()?.toInt()) {
                256 -> throw IllegalArgumentException("暂不支持 v1")
                768 -> Unit
                else -> throw IllegalArgumentException(
                    "不支持的 phone 维度: $dimension，仅支持 v2 (768)",
                )
            }

            return ModelSignature(
                version = "v2",
                inputs = inputs,
            )
        } finally {
            runCatching { session?.close() }
            runCatching { options?.close() }
        }
    }
}