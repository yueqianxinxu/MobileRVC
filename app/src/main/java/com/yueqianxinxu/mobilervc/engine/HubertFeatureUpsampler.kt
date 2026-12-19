package com.yueqianxinxu.mobilervc.engine

/**
 * RVC's 48 kHz / 100 fps main models (upsample_rates product 480) expect
 * phone features at 100 fps. HuBERT produces 50 fps, and RVC's own inference
 * path repeats each HuBERT frame twice (`np.repeat(phone, 2, axis=0)`).
 */
object HubertFeatureUpsampler {
    private const val FEATURE_DIM = 768

    fun repeatFrames(features: HubertFeatures): HubertFeatures {
        require(features.frames > 0) { "HuBERT 特征帧为空" }
        require(features.values.size == features.frames * FEATURE_DIM) {
            "HuBERT 特征维度不是 768: ${features.values.size}/${features.frames}"
        }
        val output = FloatArray(features.frames * 2 * FEATURE_DIM)
        for (frame in 0 until features.frames) {
            val sourceOffset = frame * FEATURE_DIM
            val targetOffset = frame * 2 * FEATURE_DIM
            features.values.copyInto(
                destination = output,
                destinationOffset = targetOffset,
                startIndex = sourceOffset,
                endIndex = sourceOffset + FEATURE_DIM,
            )
            features.values.copyInto(
                destination = output,
                destinationOffset = targetOffset + FEATURE_DIM,
                startIndex = sourceOffset,
                endIndex = sourceOffset + FEATURE_DIM,
            )
        }
        return HubertFeatures(values = output, frames = features.frames * 2)
    }
}