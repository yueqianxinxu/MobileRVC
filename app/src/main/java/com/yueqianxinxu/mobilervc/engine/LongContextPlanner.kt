package com.yueqianxinxu.mobilervc.engine

/**
 * "8 s window, middle 4 s, two 2 s blocks" plan (T fixed at 200).
 *
 * The main model stays at T=200; this class only decides where each extraction
 * window sits and which two blocks it contains. Blocks advance by
 * [BLOCK_STEP], so neighbours overlap by exactly [FADE] 16 kHz samples; the
 * assembler's fade must cover that whole overlap.
 */
data class LongContextWindow(
    val windowStartSample: Int,
    val sliceStartSample: Int,
    val hubOffsetFrames: Int,
    val f0OffsetFrames: Int,
    val blockStarts: IntArray,
    val blockValidSamples: IntArray,
)

data class LongContextPlan(
    val windows: List<LongContextWindow>,
)

object LongContextPlanner {
    const val BLOCKS = 2
    const val BLOCK_SAMPLES = 32_000
    /** 100 ms at 16 kHz: the exact overlap between neighbouring blocks. */
    const val FADE = 1_600
    const val BLOCK_STEP = BLOCK_SAMPLES - FADE
    const val WINDOW = 128_320
    const val LEAD = 32_000
    const val STRIDE = BLOCKS * BLOCK_STEP

    /**
     * Fade length in the *output* sample rate. The assembler works on native
     * samples, so passing the 16 kHz constant directly would fade only 33 ms of
     * a 100 ms overlap and leave a hard splice at the fade's end.
     */
    fun fadeSamplesAt(nativeSampleRate: Int): Int {
        require(nativeSampleRate > 0) { "采样率必须为正: $nativeSampleRate" }
        return (FADE.toLong() * nativeSampleRate / SAMPLE_RATE).toInt().coerceAtLeast(1)
    }

    fun plan(samples: Int): LongContextPlan {
        require(samples >= 0) { "样本数不能为负: $samples" }
        if (samples == 0) return LongContextPlan(emptyList())
        val windows = ArrayList<LongContextWindow>((samples + STRIDE - 1) / STRIDE)
        var start = 0
        while (start < samples) {
            val sliceStart = (start - LEAD).coerceAtLeast(0)
            val blockStarts = IntArray(BLOCKS) { block -> start + block * BLOCK_STEP }
            val blockValid = IntArray(BLOCKS) { block ->
                (samples - blockStarts[block]).coerceIn(0, BLOCK_SAMPLES)
            }
            windows += LongContextWindow(
                windowStartSample = start,
                sliceStartSample = sliceStart,
                hubOffsetFrames = (start - sliceStart) / 320,
                f0OffsetFrames = (start - sliceStart) / 160,
                blockStarts = blockStarts,
                blockValidSamples = blockValid,
            )
            start += STRIDE
        }
        return LongContextPlan(windows)
    }

    private const val SAMPLE_RATE = 16_000L
}