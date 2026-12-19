package com.yueqianxinxu.mobilervc.engine

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import java.nio.ByteBuffer
import java.nio.FloatBuffer

data class HubertFeatures(
    val values: FloatArray,
    val frames: Int,
    /** Pre-index/pre-protect features used by RVC's protect mask. */
    val originalValues: FloatArray? = null,
)

class HubertExtractor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
) {
    private val sourceName: String
    private val maskName: String?

    init {
        val inputInfo = session.inputInfo
        sourceName = session.inputNames.firstOrNull { name ->
            name.equals("source", ignoreCase = true) ||
                ((inputInfo[name]?.info as? TensorInfo)?.type == OnnxJavaType.FLOAT)
        } ?: throw IllegalStateException("HuBERT 缺少 source 输入")

        maskName = session.inputNames.firstOrNull { name ->
            name.contains("mask", ignoreCase = true) ||
                ((inputInfo[name]?.info as? TensorInfo)?.type == OnnxJavaType.BOOL)
        }
    }

    fun extract(chunk16k: FloatArray): HubertFeatures {
        var result: OrtSession.Result? = null
        val inputs = linkedMapOf<String, OnnxTensor>()
        try {
            val shape = longArrayOf(1L, chunk16k.size.toLong())
            inputs[sourceName] = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(chunk16k),
                shape,
            )
            if (maskName != null) {
                val maskBytes = ByteBuffer.allocate(chunk16k.size)
                inputs[maskName] = OnnxTensor.createTensor(
                    env,
                    maskBytes,
                    shape,
                    OnnxJavaType.BOOL,
                )
            }

            result = session.run(inputs)
            val output = result.get(0) as? OnnxTensor
                ?: throw IllegalStateException("HuBERT 输出不是张量")
            val outputInfo = output.info as? TensorInfo
                ?: throw IllegalStateException("HuBERT 输出缺少 TensorInfo")
            val featureDim = outputInfo.shape.lastOrNull()?.toInt()
                ?.takeIf { it > 0 }
                ?: 768
            val buffer = output.floatBuffer
            val values = FloatArray(buffer.remaining())
            buffer.get(values)
            require(values.isNotEmpty()) { "HuBERT 输出为空" }
            require(values.size % featureDim == 0) {
                "HuBERT 输出维度不匹配: ${values.size} / $featureDim"
            }
            return HubertFeatures(
                values = values,
                frames = values.size / featureDim,
            )
        } finally {
            runCatching { result?.close() }
            inputs.values.forEach { tensor -> runCatching { tensor.close() } }
        }
    }
}