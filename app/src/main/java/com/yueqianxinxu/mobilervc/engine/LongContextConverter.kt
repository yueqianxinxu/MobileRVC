package com.yueqianxinxu.mobilervc.engine

import com.yueqianxinxu.mobilervc.audio.RmvpePitch
import com.yueqianxinxu.mobilervc.data.FaissIvfIndex
import com.yueqianxinxu.mobilervc.domain.InferenceState
import com.yueqianxinxu.mobilervc.domain.RvcInferenceParams
import com.yueqianxinxu.mobilervc.logging.AppLogger

/**
 * "8 s window, middle 4 s, two 2 s blocks". T is fixed at 200 for this mode.
 * One HuBERT/RMVPE extraction feeds both blocks, so feature context and F0 are
 * continuous across the internal 2 s boundary; the two blocks still run the
 * main model separately and meet with the 200 ms equal-power OLA.
 */
class LongContextConverter(
    private val params: RvcInferenceParams,
    private val hubert: HubertExtractor,
    private val rmvpe: RmvpeExtractor,
    private val main: MainModelRunner,
    private val index: FaissIvfIndex?,
    private val checkActive: () -> Unit,
    private val onState: (InferenceState) -> Unit,
) {
    private val sliceBuffer = FloatArray(LongContextPlanner.WINDOW)
    private val blockBuffer = FloatArray(LongContextPlanner.BLOCK_SAMPLES)

    fun convert(audio16k: FloatArray, nativeLength: Int): FloatArray {
        val plan = LongContextPlanner.plan(audio16k.size)
        if (plan.windows.isEmpty()) return FloatArray(nativeLength)
        val thresholds = SilenceGate.thresholdsFor(params.silenceThresholdDb)
        val chunks = ArrayList<FloatArray>(plan.windows.size * LongContextPlanner.BLOCKS)
        val starts = ArrayList<Int>(plan.windows.size * LongContextPlanner.BLOCKS)
        var skippedBlocks = 0

        plan.windows.forEachIndexed { i, w ->
            checkActive()
            onState(InferenceState.Inferencing((i + 1).toFloat() / plan.windows.size))
            val silent = BooleanArray(LongContextPlanner.BLOCKS) { block ->
                val valid = w.blockValidSamples[block]
                if (valid <= 0) {
                    true
                } else {
                    blockBuffer.fill(0f)
                    audio16k.copyInto(
                        blockBuffer,
                        destinationOffset = 0,
                        startIndex = w.blockStarts[block],
                        endIndex = w.blockStarts[block] + valid,
                    )
                    SilenceGate.isSilentBySubframes(
                        blockBuffer,
                        valid,
                        thresholds.peak,
                        thresholds.rms,
                    )
                }
            }

            if (silent.all { it }) {
                appendZeros(w, audio16k.size, chunks, starts)
                skippedBlocks += LongContextPlanner.BLOCKS
                return@forEachIndexed
            }

            sliceBuffer.fill(0f)
            val sliceEnd = minOf(w.sliceStartSample + LongContextPlanner.WINDOW, audio16k.size)
            if (sliceEnd > w.sliceStartSample) {
                audio16k.copyInto(
                    sliceBuffer,
                    destinationOffset = 0,
                    startIndex = w.sliceStartSample,
                    endIndex = sliceEnd,
                )
            }
            val raw = hubert.extract(sliceBuffer)
            val salience = rmvpe.extract(sliceBuffer)
            val decoded = RmvpePitch.decode(
                salience = salience.values,
                frames = salience.frames,
                pitchShift = params.pitchShift,
                medianFilterRadius = params.medianFilterRadius,
                targetFrames = salience.frames,
            )

            for (block in 0 until LongContextPlanner.BLOCKS) {
                val blockStart = w.blockStarts[block]
                val valid = w.blockValidSamples[block]
                if (valid <= 0) continue
                val validNative = (valid.toLong() * params.nativeSampleRate / SAMPLE_RATE_16K)
                    .toInt().coerceAtLeast(1)
                val segment = FloatArray(validNative)
                starts += (blockStart.toLong() * params.nativeSampleRate / SAMPLE_RATE_16K).toInt()
                if (silent[block]) {
                    skippedBlocks++
                    chunks += segment
                    continue
                }

                val offset = blockStart - w.sliceStartSample
                val hubStart = offset / 320
                require(hubStart + HUBERT_FRAMES <= raw.frames) {
                    "长上下文 HuBERT 帧越界: ${hubStart + HUBERT_FRAMES}/${raw.frames}"
                }
                val windowFeatures = raw.values.copyOfRange(
                    hubStart * DIMENSION,
                    (hubStart + HUBERT_FRAMES) * DIMENSION,
                )
                val original = HubertFeatureUpsampler.repeatFrames(
                    HubertFeatures(values = windowFeatures, frames = HUBERT_FRAMES),
                )
                val phoneBase = if (index != null && params.indexRate > 0f) {
                    FeatureFusion.retrieveAndBlend(
                        values = windowFeatures,
                        frames = HUBERT_FRAMES,
                        dimension = index.dimension,
                        index = index,
                        indexRate = params.indexRate,
                        fastPath = params.fastIndexRetrieval,
                    )
                } else {
                    windowFeatures
                }
                val phoneFrames = HubertFeatureUpsampler.repeatFrames(
                    HubertFeatures(values = phoneBase, frames = HUBERT_FRAMES),
                )

                val f0Start = offset / 160
                val pitchf = FloatArray(MAIN_FRAMES)
                var lastVoiced = 0f
                for (frame in 0 until MAIN_FRAMES) {
                    val source = f0Start + frame
                    if (source < decoded.pitchf.size) {
                        pitchf[frame] = decoded.pitchf[source]
                        if (pitchf[frame] > 0f) lastVoiced = pitchf[frame]
                    } else {
                        pitchf[frame] = lastVoiced
                    }
                }
                val pitch = RmvpePitch.quantizePitch(pitchf)
                val phone = FeatureFusion.protectBlend(
                    phone = phoneFrames.values,
                    original = original.values,
                    pitchf = pitchf,
                    frames = MAIN_FRAMES,
                    dimension = DIMENSION,
                    protect = params.protect,
                )
                val validFrames = (valid.toLong() * 100 / SAMPLE_RATE_16K)
                    .toInt().coerceIn(1, MAIN_FRAMES)
                val generated = main.run(
                    signature = params.modelSignature,
                    phone = phone,
                    phoneFrames = MAIN_FRAMES,
                    pitch = pitch,
                    pitchf = pitchf,
                    phoneLengthFrames = validFrames,
                )
                val copy = minOf(segment.size, generated.size)
                if (copy > 0) {
                    generated.copyInto(segment, destinationOffset = 0, startIndex = 0, endIndex = copy)
                }
                chunks += segment
            }
        }

        AppLogger.info(
            TAG,
            "[长上下文] 窗口=${plan.windows.size} 块=${chunks.size} " +
                "静音跳过=$skippedBlocks 步长=${LongContextPlanner.STRIDE}",
        )
        return ChunkAssembler.assembleAt(
            chunks = chunks,
            expectedLength = nativeLength,
            fadeSamples = LongContextPlanner.fadeSamplesAt(params.nativeSampleRate),
            starts = starts.toIntArray(),
        )
    }

    private fun appendZeros(
        window: LongContextWindow,
        totalSamples: Int,
        chunks: MutableList<FloatArray>,
        starts: MutableList<Int>,
    ) {
        for (block in 0 until LongContextPlanner.BLOCKS) {
            val valid = window.blockValidSamples[block]
            if (valid <= 0) continue
            val validNative = (valid.toLong() * params.nativeSampleRate / SAMPLE_RATE_16K)
                .toInt().coerceAtLeast(1)
            starts += (window.blockStarts[block].toLong() * params.nativeSampleRate / SAMPLE_RATE_16K).toInt()
            chunks += FloatArray(validNative)
        }
    }

    private companion object {
        const val TAG = "LongContext"
        const val SAMPLE_RATE_16K = 16_000L
        const val DIMENSION = 768
        const val MAIN_FRAMES = 200
        const val HUBERT_FRAMES = 100
    }
}