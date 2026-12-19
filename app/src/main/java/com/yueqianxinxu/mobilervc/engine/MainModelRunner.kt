package com.yueqianxinxu.mobilervc.engine

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.yueqianxinxu.mobilervc.domain.ModelSignature
import com.yueqianxinxu.mobilervc.domain.ModelTensorSignature
import com.yueqianxinxu.mobilervc.logging.AppLogger
import java.nio.ByteBuffer
import java.nio.DoubleBuffer
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.nio.LongBuffer
import java.util.Random

class MainModelRunner(
    private val env: OrtEnvironment,
    private val session: OrtSession,
) {
    private val noiseRandom = Random()

    fun run(
        signature: ModelSignature,
        phone: FloatArray,
        phoneFrames: Int,
        pitch: IntArray,
        pitchf: FloatArray,
        phoneLengthFrames: Int = phoneFrames,
    ): FloatArray {
        require(phoneFrames > 0) { "phone 帧数为空" }
        require(phoneLengthFrames in 1..phoneFrames) {
            "phone_lengths 超出范围: $phoneLengthFrames/$phoneFrames"
        }
        require(phone.size == phoneFrames * 768) {
            "phone 特征维度不是 768: ${phone.size}/$phoneFrames"
        }
        require(pitch.size == phoneFrames) { "pitch 长度不匹配" }
        require(pitchf.size == phoneFrames) { "pitchf 长度不匹配" }
        require(signature.version == "v2") { "仅支持 v2 模型" }

        val inputs = linkedMapOf<String, OnnxTensor>()
        val assigned = linkedSetOf<ModelInputRole>()
        var result: OrtSession.Result? = null
        try {
            for (input in signature.inputs) {
                val match = AliasPool.matchByName(input.name)
                val role = match?.role ?: AliasPool.guessByShape(
                    signature = input,
                    phoneFrames = phoneFrames,
                    assignedRoles = assigned,
                )

                if (role == null) {
                    AppLogger.warning(
                        "OnnxEngine",
                        "发现未知节点 ${input.name}，已用全0兜底",
                    )
                    inputs[input.name] = zeroTensor(input)
                    continue
                }

                val tensor = when (role) {
                    ModelInputRole.PHONE -> phoneTensor(input, phone, phoneFrames)
                    ModelInputRole.PITCH -> pitchTensor(input, pitch, phoneFrames)
                    ModelInputRole.PITCHF -> pitchfTensor(input, pitchf, phoneFrames)
                    ModelInputRole.RND -> rndTensor(input, phoneFrames)
                    ModelInputRole.PHONE_LENGTHS -> phoneLengthsTensor(
                        input,
                        phoneLengthFrames,
                    )
                    ModelInputRole.DS -> zeroTensor(input)
                }
                inputs[input.name] = tensor
                assigned.add(role)
            }

            val missing = listOf(
                ModelInputRole.PHONE,
                ModelInputRole.PITCH,
                ModelInputRole.PITCHF,
            ).filterNot { it in assigned }
            if (missing.isNotEmpty()) {
                throw IllegalStateException(
                    "核心输入节点未匹配: ${missing.joinToString { it.name }}",
                )
            }

            result = session.run(inputs)
            val output = result.get(0) as? OnnxTensor
                ?: throw IllegalStateException("主模型输出不是张量")
            val buffer = output.floatBuffer
            val audio = FloatArray(buffer.remaining())
            buffer.get(audio)
            require(audio.isNotEmpty()) { "主模型输出为空" }
            return audio
        } finally {
            runCatching { result?.close() }
            inputs.values.forEach { tensor -> runCatching { tensor.close() } }
        }
    }

    private fun phoneTensor(
        signature: ModelTensorSignature,
        phone: FloatArray,
        frames: Int,
    ): OnnxTensor {
        require(signature.type.uppercase() == "FLOAT") {
            "phone 节点类型必须为 FLOAT，实际 ${signature.type}"
        }
        val shape = phoneShape(signature, frames)
        return OnnxTensor.createTensor(env, FloatBuffer.wrap(phone), shape)
    }

    private fun pitchTensor(
        signature: ModelTensorSignature,
        pitch: IntArray,
        frames: Int,
    ): OnnxTensor {
        val shape = sequenceShape(signature, frames)
        return when (signature.type.uppercase()) {
            "INT64" -> OnnxTensor.createTensor(
                env,
                LongBuffer.wrap(LongArray(frames) { pitch[it].toLong() }),
                shape,
            )

            "INT32" -> OnnxTensor.createTensor(
                env,
                IntBuffer.wrap(pitch.copyOf()),
                shape,
            )

            "FLOAT" -> OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(FloatArray(frames) { pitch[it].toFloat() }),
                shape,
            )

            else -> throw IllegalStateException(
                "pitch 节点类型不支持: ${signature.type}",
            )
        }
    }

    private fun pitchfTensor(
        signature: ModelTensorSignature,
        pitchf: FloatArray,
        frames: Int,
    ): OnnxTensor {
        require(signature.type.uppercase() == "FLOAT") {
            "pitchf 节点类型必须为 FLOAT，实际 ${signature.type}"
        }
        val shape = sequenceShape(signature, frames)
        return OnnxTensor.createTensor(env, FloatBuffer.wrap(pitchf), shape)
    }

    private fun rndTensor(
        signature: ModelTensorSignature,
        frames: Int,
    ): OnnxTensor {
        val shape = timeDimensionShape(signature, frames)
        val count = elementCount(shape)
        if (signature.type.uppercase() != "FLOAT") {
            return zeroTensor(signature)
        }
        val noise = FloatArray(count) { noiseRandom.nextGaussian().toFloat() }
        return OnnxTensor.createTensor(env, FloatBuffer.wrap(noise), shape)
    }

    /**
     * rnd is [1, 192, T] (or [1, 1, T]); T is the last dimension, not the
     * total element count. Do not use sequenceShape here.
     */
    private fun timeDimensionShape(
        signature: ModelTensorSignature,
        frames: Int,
    ): LongArray {
        val declared = signature.shape
        require(declared.isNotEmpty()) { "节点 ${signature.name} shape 为空" }
        return declared.mapIndexed { index, dimension ->
            when {
                index == declared.lastIndex && dimension <= 0L -> frames.toLong()
                dimension <= 0L -> 1L
                else -> dimension
            }
        }.toLongArray()
    }

    private fun phoneLengthsTensor(
        signature: ModelTensorSignature,
        lengthFrames: Int,
    ): OnnxTensor {
        val shape = zeroShape(signature.shape)
        val count = elementCount(shape)
        return when (signature.type.uppercase()) {
            "INT64" -> {
                val data = LongArray(count)
                data[0] = lengthFrames.toLong()
                OnnxTensor.createTensor(env, LongBuffer.wrap(data), shape)
            }

            "INT32" -> {
                val data = IntArray(count)
                data[0] = lengthFrames
                OnnxTensor.createTensor(env, IntBuffer.wrap(data), shape)
            }

            "FLOAT" -> {
                val data = FloatArray(count)
                data[0] = lengthFrames.toFloat()
                OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape)
            }

            else -> zeroTensor(signature)
        }
    }

    private fun zeroTensor(signature: ModelTensorSignature): OnnxTensor {
        val shape = zeroShape(signature.shape)
        val count = elementCount(shape)
        return when (signature.type.uppercase()) {
            "FLOAT" -> OnnxTensor.createTensor(env, FloatBuffer.wrap(FloatArray(count)), shape)
            "INT64" -> OnnxTensor.createTensor(env, LongBuffer.wrap(LongArray(count)), shape)
            "INT32" -> OnnxTensor.createTensor(env, IntBuffer.wrap(IntArray(count)), shape)
            "DOUBLE" -> OnnxTensor.createTensor(env, DoubleBuffer.wrap(DoubleArray(count)), shape)
            "BOOL" -> OnnxTensor.createTensor(
                env,
                ByteBuffer.allocate(count),
                shape,
                OnnxJavaType.BOOL,
            )

            else -> throw IllegalStateException(
                "未知节点 ${signature.name} 的类型 ${signature.type} 暂不支持",
            )
        }
    }

    private fun phoneShape(signature: ModelTensorSignature, frames: Int): LongArray {
        val shape = signature.shape
        require(shape.lastOrNull() == 768L) {
            "phone 节点末维不是 768: ${shape.toString()}"
        }
        return when (shape.size) {
            2 -> {
                require(shape[0] <= 0L || shape[0] == frames.toLong()) {
                    "phone 形状不匹配: ${shape.toString()}, frames=$frames"
                }
                longArrayOf(frames.toLong(), 768L)
            }

            3 -> {
                require(shape[0] <= 0L || shape[0] == 1L) {
                    "phone batch 必须为 1: ${shape.toString()}"
                }
                require(shape[1] <= 0L || shape[1] == frames.toLong()) {
                    "phone 帧数不匹配: ${shape.toString()}, frames=$frames"
                }
                longArrayOf(1L, frames.toLong(), 768L)
            }

            else -> throw IllegalStateException(
                "phone 形状不支持: ${shape.toString()}",
            )
        }
    }

    private fun sequenceShape(signature: ModelTensorSignature, frames: Int): LongArray {
        val declared = signature.shape
        require(declared.isNotEmpty()) { "节点 ${signature.name} shape 为空" }
        val base = declared.map { if (it > 0L) it else 1L }.toMutableList()
        if (elementCount(base.toLongArray()) == frames) {
            return base.toLongArray()
        }
        for (index in declared.indices.reversed()) {
            if (declared[index] <= 0L || declared[index] == 1L) {
                val candidate = base.toMutableList()
                candidate[index] = frames.toLong()
                if (elementCount(candidate.toLongArray()) == frames) {
                    return candidate.toLongArray()
                }
            }
        }
        throw IllegalStateException(
            "节点 ${signature.name} 形状与帧数不匹配: ${declared.toString()}, frames=$frames",
        )
    }

    private fun zeroShape(declared: List<Long>): LongArray {
        if (declared.isEmpty()) return longArrayOf(1L)
        return declared.map { if (it > 0L) it else 1L }.toLongArray()
    }

    private fun elementCount(shape: LongArray): Int {
        var count = 1L
        shape.forEach { dimension ->
            count *= dimension.coerceAtLeast(1L)
            require(count in 1..Int.MAX_VALUE.toLong()) {
                "张量元素数量过大: ${shape.contentToString()}"
            }
        }
        return count.toInt()
    }
}