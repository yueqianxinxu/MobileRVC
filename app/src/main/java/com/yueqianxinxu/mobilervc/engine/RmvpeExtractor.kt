package com.yueqianxinxu.mobilervc.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import com.yueqianxinxu.mobilervc.audio.RmvpeMelSpectrogram
import java.nio.FloatBuffer

data class RmvpeSalience(
    val values: FloatArray,
    val frames: Int,
)

class RmvpeExtractor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
) {
    private val melExtractor = RmvpeMelSpectrogram()
    private val inputName = session.inputNames.firstOrNull()
        ?: throw IllegalStateException("RMVPE 缺少输入节点")

    fun extract(chunk16k: FloatArray): RmvpeSalience {
        var result: OrtSession.Result? = null
        var inputTensor: OnnxTensor? = null
        try {
            val mel = melExtractor.compute(chunk16k)
            require(mel.frames > 0) { "RMVPE 输入帧为空" }
            val paddedFrames = ((mel.frames - 1) / 32 + 1) * 32
            val paddedMel = FloatArray(mel.melBins * paddedFrames)
            for (bin in 0 until mel.melBins) {
                mel.values.copyInto(
                    destination = paddedMel,
                    destinationOffset = bin * paddedFrames,
                    startIndex = bin * mel.frames,
                    endIndex = bin * mel.frames + mel.frames,
                )
            }

            inputTensor = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(paddedMel),
                longArrayOf(1L, mel.melBins.toLong(), paddedFrames.toLong()),
            )
            result = session.run(mapOf(inputName to inputTensor))
            val output = result.get(0) as? OnnxTensor
                ?: throw IllegalStateException("RMVPE 输出不是张量")
            val info = output.info as? TensorInfo
                ?: throw IllegalStateException("RMVPE 输出缺少 TensorInfo")
            val shape = info.shape
            val flat = output.floatBuffer
            val outputValues = FloatArray(flat.remaining())
            flat.get(outputValues)

            val salience = when {
                shape.lastOrNull() == 360L -> {
                    require(outputValues.size >= mel.frames * 360) {
                        "RMVPE 输出帧不足: shape=${shape.contentToString()}"
                    }
                    outputValues.copyOfRange(0, mel.frames * 360)
                }

                shape.size == 3 && shape[1] == 360L -> {
                    val time = shape[2].toInt()
                    require(time >= mel.frames) {
                        "RMVPE 输出帧不足: shape=${shape.contentToString()}"
                    }
                    FloatArray(mel.frames * 360) { index ->
                        val frame = index / 360
                        val bin = index % 360
                        outputValues[bin * time + frame]
                    }
                }

                else -> throw IllegalStateException(
                    "RMVPE 输出形状不支持: ${shape.contentToString()}",
                )
            }

            return RmvpeSalience(values = salience, frames = mel.frames)
        } finally {
            runCatching { result?.close() }
            runCatching { inputTensor?.close() }
        }
    }
}