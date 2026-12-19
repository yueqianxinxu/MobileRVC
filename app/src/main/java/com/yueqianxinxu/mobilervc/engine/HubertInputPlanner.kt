package com.yueqianxinxu.mobilervc.engine

/**
 * The supplied HuBERT ONNX export pads its hidden sequence to an even length
 * before attention, but does not pad `padding_mask` the same way. For an odd
 * feature-frame count this produces a `Where` broadcast such as 499 vs 500.
 *
 * 160000 samples produce 499 frames on this 7-layer conv stack. Feeding the
 * model 160320 samples produces 500 frames, so its internal pad is 0 and the
 * mask/attention lengths agree.
 */
object HubertInputPlanner {
    private data class ConvSpec(val kernel: Int, val stride: Int)

    private val convLayers = listOf(
        ConvSpec(kernel = 10, stride = 5),
        ConvSpec(kernel = 3, stride = 2),
        ConvSpec(kernel = 3, stride = 2),
        ConvSpec(kernel = 3, stride = 2),
        ConvSpec(kernel = 3, stride = 2),
        ConvSpec(kernel = 2, stride = 2),
        ConvSpec(kernel = 2, stride = 2),
    )

    const val FRAME_STRIDE_16K = 320

    fun featureFrames(sampleCount: Int): Int {
        var length = sampleCount
        for (layer in convLayers) {
            length = (length - layer.kernel) / layer.stride + 1
        }
        return length
    }

    fun paddedSampleCount(sampleCount: Int): Int {
        require(sampleCount > 0) { "HuBERT 输入样本数必须大于 0" }
        var padded = sampleCount
        var guard = 0
        while (featureFrames(padded) % 2 != 0) {
            padded += FRAME_STRIDE_16K
            guard++
            require(guard <= 4) {
                "无法为 HuBERT 找到偶数特征帧: samples=$sampleCount"
            }
        }
        return padded
    }

    /**
     * Find the shortest input (starting at baseSamples, in 320-sample steps)
     * whose 7-layer conv stack produces exactly targetFrames frames.
     *
     * A 2 s slice of 32000 samples produces 99 raw HuBERT frames; 32320 samples
     * produce the 100 frames needed for 200 main-model frames after 2x repeat.
     * 5 s / 500 frames works the same way: 80000 -> 249, 80320 -> 250.
     */
    fun sampleCountForFeatureFrames(baseSamples: Int, targetFrames: Int): Int {
        require(baseSamples > 0) { "HuBERT 输入样本数必须大于 0" }
        require(targetFrames > 0) { "HuBERT 目标帧数必须大于 0" }
        var padded = baseSamples
        var guard = 0
        while (featureFrames(padded) < targetFrames) {
            padded += FRAME_STRIDE_16K
            guard++
            require(guard <= 8) {
                "无法达到 HuBERT 目标帧数: base=$baseSamples target=$targetFrames"
            }
        }
        require(featureFrames(padded) == targetFrames) {
            "HuBERT 帧数无法精确匹配: samples=$padded " +
                "frames=${featureFrames(padded)} target=$targetFrames"
        }
        return padded
    }
}