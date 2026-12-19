package com.yueqianxinxu.mobilervc.engine

import com.yueqianxinxu.mobilervc.domain.ModelSignature

/**
 * The main model works at 100 fps. Its phone input's fixed sequence dimension
 * is the intended slice length. Dynamic exports fall back to a bounded default.
 */
object MainModelFramePlanner {
    const val DEFAULT_DYNAMIC_FRAMES = 500
    const val FRAME_RATE = 100
    const val SAMPLES_16K_PER_FRAME = 160

    private val reshapeShapePattern = Regex(
        """Input shape:\{1,2,(\d+)\},\s*requested shape:\{1,2,(\d+),(\d+)\}""",
    )

    data class Plan(
        val frames: Int,
        val fixed: Boolean,
    )

    fun infer(signature: ModelSignature): Plan {
        val phone = signature.inputs.firstOrNull { input ->
            AliasPool.matchByName(input.name)?.role == ModelInputRole.PHONE
        } ?: throw IllegalStateException("模型签名中未找到 phone 输入")

        val shape = phone.shape
        val dimension = when (shape.size) {
            3 -> shape[1]
            2 -> shape[0]
            else -> throw IllegalStateException(
                "phone 形状不支持: ${shape.toString()}",
            )
        }

        if (dimension > 0L) {
            val frames = dimension.toInt()
            require(frames in 2..8192) { "phone 固定帧数不合理: $frames" }
            return Plan(frames = frames, fixed = true)
        }
        return Plan(frames = DEFAULT_DYNAMIC_FRAMES, fixed = false)
    }

    fun audioSamples16k(frames: Int): Int {
        require(frames > 0) { "切片帧数必须大于 0" }
        return frames * SAMPLES_16K_PER_FRAME
    }

    /**
     * Import-time fast path: returns T only when the phone shape declares a
     * concrete length, so the value can be persisted without any inference.
     */
    fun declaredFramesOrNull(signature: ModelSignature): Int? {
        return runCatching { infer(signature) }.getOrNull()
            ?.takeIf { it.fixed }
            ?.frames
    }

    fun hubertRawFrames(mainFrames: Int): Int {
        require(mainFrames > 0 && mainFrames % 2 == 0) {
            "主模型帧数必须为正偶数: $mainFrames"
        }
        return mainFrames / 2
    }

    /**
     * Fixed-shape models are only valid at their declared T. Dynamic-shape
     * models start at 500 frames and may fall back to 1000. If the model's
     * export has a baked relative-position pad, [suggestFromReshapeError]
     * derives its actual traced T from the error's flattened tensor length.
     */
    fun frameCandidates(plan: Plan): List<Int> {
        if (plan.fixed) return listOf(plan.frames)
        return listOf(plan.frames, 1000)
            .filter { it > 0 && it % 2 == 0 }
            .distinct()
    }

    /**
     * The RVC relative-position encoder pads a flattened T*2T tensor to
     * (T+1)*(2T-1), i.e. by T-1. Some exports bake that pad from their traced
     * dummy T, so the runtime Reshape error contains:
     *
     * Input shape:{1,2,500199}, requested shape:{1,2,501,999}
     *
     * current T=500 -> base 2*T*T=500000 -> pad 199 -> traced T=200.
     */
    fun suggestFromReshapeError(message: String, currentFrames: Int): Int? {
        val match = reshapeShapePattern.find(message) ?: return null
        val flattened = match.groupValues[1].toLongOrNull() ?: return null
        if (currentFrames <= 0) return null
        val base = currentFrames.toLong() * currentFrames * 2L
        val pad = flattened - base
        if (pad !in 0L..4096L) return null
        val suggested = (pad + 1).toInt()
        if (suggested <= 0 || suggested % 2 != 0 || suggested == currentFrames) {
            return null
        }
        return suggested
    }
}