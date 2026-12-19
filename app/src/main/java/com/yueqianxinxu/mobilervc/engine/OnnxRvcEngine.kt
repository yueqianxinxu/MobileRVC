package com.yueqianxinxu.mobilervc.engine

import android.content.Context
import android.media.MediaCodecList
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.yueqianxinxu.mobilervc.audio.AacTranscoder
import com.yueqianxinxu.mobilervc.audio.AudioDecoder
import com.yueqianxinxu.mobilervc.audio.AudioResampler
import com.yueqianxinxu.mobilervc.audio.RmvpePitch
import com.yueqianxinxu.mobilervc.audio.RmvpePitchData
import com.yueqianxinxu.mobilervc.audio.PitchContinuity
import com.yueqianxinxu.mobilervc.audio.RmsEnvelope
import com.yueqianxinxu.mobilervc.audio.WavWriter
import com.yueqianxinxu.mobilervc.data.FaissIvfIndex
import com.yueqianxinxu.mobilervc.data.ModelFrameCache
import com.yueqianxinxu.mobilervc.domain.CpuBackend
import com.yueqianxinxu.mobilervc.domain.InferenceState
import com.yueqianxinxu.mobilervc.domain.RvcEngine
import com.yueqianxinxu.mobilervc.domain.RvcInferenceParams
import com.yueqianxinxu.mobilervc.logging.AppLogger
import java.io.File
import java.util.Locale
import kotlin.math.ln
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class OnnxRvcEngine(
    context: Context,
) : RvcEngine {
    private val appContext = context.applicationContext
    private companion object {
        const val TAG = "OnnxEngine"
        const val SAMPLE_RATE_16K = 16_000

        /**
         * Process-wide frame cache: once a model's slice length is resolved, it
         * is never probed again in this process. Persistence covers restarts.
         */
        val resolvedFrames = ConcurrentHashMap<String, Int>()

        fun memoryKey(modelPath: String, fileLength: Long): String = "$modelPath:$fileLength"
    }

    private val framePlanner = MainModelFramePlanner
    private val frameCache = ModelFrameCache(appContext)
    private var cachedMainSession: SessionHandle? = null
    private var cachedMainKey: String? = null
    private var mainSessionInUse = false
    private var closeMainSessionPending = false

    override fun forgetModel(modelPath: String) {
        synchronized(this) {
            val key = cachedMainKey
            if (key != null && key.startsWith("$modelPath:")) {
                cachedMainKey = null
                if (mainSessionInUse) {
                    closeMainSessionPending = true
                } else {
                    cachedMainSession?.close()
                    cachedMainSession = null
                }
            }
        }
        val prefix = "$modelPath:"
        resolvedFrames.keys
            .filter { it.startsWith(prefix) }
            .forEach { resolvedFrames.remove(it) }
        frameCache.remove(modelPath)
    }

    override fun close() {
        synchronized(this) {
            cachedMainKey = null
            if (mainSessionInUse) {
                closeMainSessionPending = true
            } else {
                cachedMainSession?.close()
                cachedMainSession = null
            }
        }
    }

    private fun <T> withMainSession(
        params: RvcInferenceParams,
        block: (OrtSession) -> T,
    ): T {
        if (!params.cacheMainSession) {
            return withSession(params.modelPath, params, block)
        }
        val key = "${params.modelPath}:${modelLength(params.modelPath)}:" +
            "${params.cpuBackend.name}:${params.intraOpThreads}"
        val handle = synchronized(this) {
            if (closeMainSessionPending && !mainSessionInUse) {
                cachedMainSession?.close()
                cachedMainSession = null
                cachedMainKey = null
                closeMainSessionPending = false
            }
            if (cachedMainKey != key || cachedMainSession == null) {
                cachedMainSession?.close()
                cachedMainSession = null
                cachedMainKey = null
                cachedMainSession = openSession(params.modelPath, params)
                cachedMainKey = key
            }
            mainSessionInUse = true
            cachedMainSession ?: error("主模型 Session 缓存不可用")
        }
        return try {
            block(handle.session)
        } finally {
            synchronized(this) {
                mainSessionInUse = false
                if (closeMainSessionPending) {
                    cachedMainSession?.close()
                    cachedMainSession = null
                    cachedMainKey = null
                    closeMainSessionPending = false
                }
            }
        }
    }

    override suspend fun convert(
        params: RvcInferenceParams,
        onState: (InferenceState) -> Unit,
    ) = withContext(Dispatchers.Default) {
        val activeContext = coroutineContext
        val startedAt = System.currentTimeMillis()
        try {
            onState(InferenceState.Preparing)
            validateParams(params)

            val decoder = AudioDecoder(appContext)
            val decoded = decoder.decode(params.audioPath)
            val durationSeconds = decoded.durationSeconds
            require(durationSeconds > 0.0) { "音频时长为 0" }
            activeContext.ensureActive()

            val audio16k = AudioResampler.resample(
                decoded.samples,
                decoded.sampleRate,
                SAMPLE_RATE_16K,
            )
            val audioNative = AudioResampler.resample(
                decoded.samples,
                decoded.sampleRate,
                params.nativeSampleRate,
            )
            require(audio16k.isNotEmpty() && audioNative.isNotEmpty()) { "音频解码结果为空" }
            activeContext.ensureActive()

            val plan = framePlanner.infer(params.modelSignature)
            var frames = resolveFrames(params, plan, audio16k, onState)
            activeContext.ensureActive()

            try {
                runFullPipeline(
                    params = params,
                    frames = frames,
                    audio16k = audio16k,
                    audioNative = audioNative,
                    durationSeconds = durationSeconds,
                    startedAt = startedAt,
                    onState = onState,
                    checkActive = { activeContext.ensureActive() },
                )
            } catch (shapeError: MainModelShapeException) {
                // A stale cache (e.g. the model file was replaced) is the only
                // reason a previously verified T can fail. Re-probe exactly once.
                if (plan.fixed) throw shapeError
                AppLogger.warning(TAG, "已缓存的切片长度失效，清除缓存并重新探测")
                invalidateFrames(params)
                frames = probeFrames(params, plan, audio16k, onState)
                rememberFrames(params, frames)
                params.onInferredTResolved?.invoke(frames)
                runFullPipeline(
                    params = params,
                    frames = frames,
                    audio16k = audio16k,
                    audioNative = audioNative,
                    durationSeconds = durationSeconds,
                    startedAt = startedAt,
                    onState = onState,
                    checkActive = { activeContext.ensureActive() },
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (shapeError: MainModelShapeException) {
            AppLogger.error(TAG, shapeError)
            onState(InferenceState.Error("该模型切片长度未知，不兼容"))
        } catch (throwable: Throwable) {
            AppLogger.error(TAG, throwable)
            onState(
                InferenceState.Error(
                    throwable.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: throwable.message
                        ?: "ONNX 推理失败",
                ),
            )
        }
    }

    private fun validateParams(params: RvcInferenceParams) {
        require(File(params.modelPath).isFile) { "主模型文件不存在: ${params.modelPath}" }
        require(File(params.hubertPath).isFile) { "HuBERT 模型不存在，请先下载或导入" }
        require(File(params.rmvpePath).isFile) { "RMVPE 模型不存在，请先下载或导入" }
        require(params.nativeSampleRate > 0) { "模型采样率无效" }
        require(
            params.postResampleRate == 0 ||
                params.postResampleRate in 8_000..192_000,
        ) { "后处理重采样率必须为 0 或 8000–192000 Hz" }
        require(params.modelSignature.inputs.isNotEmpty()) { "模型签名缺失，请重新导入模型" }
        require(params.modelSignature.version == "v2") { "暂不支持 v1" }
        require(params.modelSignature.inputs.any { input ->
            AliasPool.matchByName(input.name)?.role == ModelInputRole.PHONE
        }) { "模型签名缺少 phone 输入" }
    }

    // ---------------------------------------------------------------- frames

    private fun resolveFrames(
        params: RvcInferenceParams,
        plan: MainModelFramePlanner.Plan,
        audio16k: FloatArray,
        onState: (InferenceState) -> Unit,
    ): Int {
        // 1. Persisted per-model value: no probing at all.
        params.inferredT?.let { persisted ->
            if (persisted > 0 && persisted % 2 == 0) {
                AppLogger.warning(TAG, "直接使用模型配置的切片长度 T=$persisted")
                return persisted
            }
        }

        // 2. Static signature: bind it once and persist, still no probing.
        if (plan.fixed) {
            AppLogger.warning(TAG, "模型签名声明固定切片长度 T=${plan.frames}")
            params.onInferredTResolved?.invoke(plan.frames)
            return plan.frames
        }

        // 3. Process-wide / on-disk cache from earlier builds.
        val fileLength = modelLength(params.modelPath)
        resolvedFrames[memoryKey(params.modelPath, fileLength)]?.let { cached ->
            AppLogger.warning(TAG, "命中内存切片缓存 T=$cached，跳过探测")
            params.onInferredTResolved?.invoke(cached)
            return cached
        }
        frameCache.get(params.modelPath, fileLength)?.let { cached ->
            resolvedFrames[memoryKey(params.modelPath, fileLength)] = cached
            AppLogger.warning(TAG, "命中持久化切片缓存 T=$cached，跳过探测")
            params.onInferredTResolved?.invoke(cached)
            return cached
        }

        // 4. Dynamic signature, first conversion only: one zero-tensor probe.
        val frames = probeFrames(params, plan, audio16k, onState)
        rememberFrames(params, frames)
        params.onInferredTResolved?.invoke(frames)
        return frames
    }

    private fun probeFrames(
        params: RvcInferenceParams,
        plan: MainModelFramePlanner.Plan,
        audio16k: FloatArray,
        onState: (InferenceState) -> Unit,
    ): Int {
        onState(InferenceState.Analyzing(0f))
        val candidates = ArrayDeque(framePlanner.frameCandidates(plan))
        val tried = linkedSetOf<Int>()
        var lastShapeError: MainModelShapeException? = null
        var useRealAudio = false

        while (candidates.isNotEmpty()) {
            val frames = candidates.removeFirst()
            if (!tried.add(frames)) continue
            try {
                if (useRealAudio) {
                    probeWithRealFirstChunk(params, frames, audio16k)
                } else {
                    try {
                        probeWithZeroInput(params, frames)
                    } catch (shapeError: MainModelShapeException) {
                        throw shapeError
                    } catch (unexpected: Throwable) {
                        // Data-dependent models are rare; fall back to a real
                        // first-chunk probe instead of failing the conversion.
                        AppLogger.warning(
                            TAG,
                            "零张量探测失败（${unexpected.message}），改用首片真实特征",
                        )
                        useRealAudio = true
                        probeWithRealFirstChunk(params, frames, audio16k)
                    }
                }
                onState(InferenceState.Analyzing(1f))
                AppLogger.warning(TAG, "主模型切片长度锁定 T=$frames")
                return frames
            } catch (shapeError: MainModelShapeException) {
                lastShapeError = shapeError
                AppLogger.error(TAG, shapeError)
                val suggested = framePlanner.suggestFromReshapeError(
                    message = shapeError.message.orEmpty(),
                    currentFrames = frames,
                )
                if (suggested != null && suggested !in tried) {
                    AppLogger.warning(TAG, "由 Reshape 错误推断 T=$suggested，直接锁定")
                    candidates.addFirst(suggested)
                }
            }
        }
        throw lastShapeError ?: IllegalStateException("该模型切片长度未知，不兼容")
    }

    /**
     * Shape-only probe: run the main model once with correctly shaped zero
     * tensors. Reshape/broadcast errors are shape-determined, so this resolves
     * T in milliseconds without paying for HuBERT/RMVPE on the full audio.
     */
    private fun probeWithZeroInput(
        params: RvcInferenceParams,
        frames: Int,
    ) {
        withMainSession(params) { session ->
            val runner = MainModelRunner(OrtEnvironment.getEnvironment(), session)
            try {
                runner.run(
                    signature = params.modelSignature,
                    phone = FloatArray(frames * 768),
                    phoneFrames = frames,
                    pitch = IntArray(frames) { 1 },
                    pitchf = FloatArray(frames) { 100f },
                    phoneLengthFrames = frames,
                )
            } catch (throwable: Throwable) {
                if (isShapeOrReshapeError(throwable)) {
                    throw MainModelShapeException(throwable)
                }
                throw throwable
            }
        }
    }

    /** Fallback for models whose shapes depend on real data. */
    private fun probeWithRealFirstChunk(
        params: RvcInferenceParams,
        frames: Int,
        audio16k: FloatArray,
    ) {
        val chunkSamples = framePlanner.audioSamples16k(frames)
        val hubertInputSamples = HubertInputPlanner.sampleCountForFeatureFrames(
            baseSamples = chunkSamples,
            targetFrames = framePlanner.hubertRawFrames(frames),
        )

        val chunk = FloatArray(chunkSamples)
        val available = chunkSamples.coerceAtMost(audio16k.size)
        audio16k.copyInto(chunk, destinationOffset = 0, startIndex = 0, endIndex = available)

        val input = FloatArray(hubertInputSamples)
        chunk.copyInto(input, destinationOffset = 0, startIndex = 0, endIndex = chunk.size)
        val extra = hubertInputSamples - chunkSamples
        if (extra > 0 && audio16k.size > chunkSamples) {
            val borrow = extra.coerceAtMost(audio16k.size - chunkSamples)
            audio16k.copyInto(
                destination = input,
                destinationOffset = chunkSamples,
                startIndex = chunkSamples,
                endIndex = chunkSamples + borrow,
            )
        }

        val feature = withSession(params.hubertPath, params) { session ->
            HubertFeatureUpsampler.repeatFrames(
                HubertExtractor(OrtEnvironment.getEnvironment(), session).extract(input),
            )
        }
        require(feature.frames == frames) {
            "HuBERT 帧数不匹配: ${feature.frames}/$frames"
        }

        val pitch = withSession(params.rmvpePath, params) { session ->
            val salience = RmvpeExtractor(OrtEnvironment.getEnvironment(), session).extract(chunk)
            RmvpePitch.decode(
                salience = salience.values,
                frames = salience.frames,
                pitchShift = params.pitchShift,
                medianFilterRadius = params.medianFilterRadius,
                targetFrames = frames,
            )
        }

        val actualFrames = (available.toLong() * framePlanner.FRAME_RATE / SAMPLE_RATE_16K)
            .toInt()
            .coerceIn(1, frames)

        withMainSession(params) { session ->
            val runner = MainModelRunner(OrtEnvironment.getEnvironment(), session)
            try {
                runner.run(
                    signature = params.modelSignature,
                    phone = feature.values,
                    phoneFrames = frames,
                    pitch = pitch.pitch,
                    pitchf = pitch.pitchf,
                    phoneLengthFrames = actualFrames,
                )
            } catch (throwable: Throwable) {
                if (isShapeOrReshapeError(throwable)) {
                    throw MainModelShapeException(throwable)
                }
                throw throwable
            }
        }
    }

    private fun rememberFrames(params: RvcInferenceParams, frames: Int) {
        val fileLength = modelLength(params.modelPath)
        resolvedFrames[memoryKey(params.modelPath, fileLength)] = frames
        frameCache.put(params.modelPath, fileLength, frames)
    }

    private fun invalidateFrames(params: RvcInferenceParams) {
        val fileLength = modelLength(params.modelPath)
        resolvedFrames.remove(memoryKey(params.modelPath, fileLength))
        frameCache.remove(params.modelPath)
    }

    private fun modelLength(path: String): Long =
        runCatching { File(path).length() }.getOrDefault(0L)

    // ------------------------------------------------------------- pipeline

    private fun runFullPipeline(
        params: RvcInferenceParams,
        frames: Int,
        audio16k: FloatArray,
        audioNative: FloatArray,
        durationSeconds: Double,
        startedAt: Long,
        onState: (InferenceState) -> Unit,
        checkActive: () -> Unit,
    ) {
        require(frames > 0 && frames % 2 == 0) {
            "主模型切片帧数必须为正偶数: $frames"
        }
        AppLogger.info(TAG, "[透传验证] 读取到 UI 的 Index Rate: ${params.indexRate}")
        AppLogger.info(
            TAG,
            "[透传验证] Protect=${params.protect} · Median=${params.medianFilterRadius} · " +
                "Envelope=${params.envelopeRatio} · PitchShift=${params.pitchShift}",
        )
        val chunkSamples16k = framePlanner.audioSamples16k(frames)
        val hubertInputSamples = HubertInputPlanner.sampleCountForFeatureFrames(
            baseSamples = chunkSamples16k,
            targetFrames = framePlanner.hubertRawFrames(frames),
        )

        onState(InferenceState.Extracting(0f))
        val fade16k = SeamConfig.fadeSamples(SAMPLE_RATE_16K)
        val advance16k = (chunkSamples16k - fade16k).coerceAtLeast(1)
        // Long-context mode builds its own windows and its own sub-frame VAD;
        // allocating the fixed 2 s chunk arrays there would just waste ~14 MB.
        val chunks: List<FloatArray>
        val validChunkSamples: IntArray
        val silent: BooleanArray
        var silentCount = 0
        var totalChunks = 0
        if (params.longContext) {
            chunks = emptyList()
            validChunkSamples = IntArray(0)
            silent = BooleanArray(0)
        } else {
            chunks = buildChunks(audio16k, chunkSamples16k, advance16k)
            validChunkSamples = IntArray(chunks.size) { index ->
                (audio16k.size - index * advance16k).coerceIn(0, chunkSamples16k)
            }
            val silenceThresholds = SilenceGate.thresholdsFor(params.silenceThresholdDb)
            silent = BooleanArray(chunks.size) { index ->
                SilenceGate.isSilent(
                    chunks[index],
                    validChunkSamples[index],
                    peakThreshold = silenceThresholds.peak,
                    rmsThreshold = silenceThresholds.rms,
                )
            }
            silentCount = silent.count { it }
            if (silentCount > 0) {
                AppLogger.info(
                    TAG,
                    "[静音] 跳过 $silentCount/${chunks.size} 块，旁路原始音频",
                )
            }
            totalChunks = chunks.size
        }
        val index = if (!params.longContext && silent.all { it }) null else loadIndex(params)
        try {
        val chunkNativeLengths = IntArray(chunks.size) { index ->
            val samples16k = validChunkSamples[index].coerceAtLeast(1)
            (samples16k.toLong() * params.nativeSampleRate / SAMPLE_RATE_16K)
                .toInt().coerceAtLeast(1).let {
                    // Overlapping chunks are generated for the full slice; the
                    // assembler trims the tail that runs past the input.
                    if (index < chunks.size - 1) {
                        (chunkSamples16k.toLong() * params.nativeSampleRate / SAMPLE_RATE_16K).toInt()
                    } else {
                        it
                    }
                }
        }
        val actualChunkFrames = IntArray(chunks.size) { index ->
            val actualSamples = validChunkSamples[index].coerceAtLeast(1)
            (actualSamples.toLong() * framePlanner.FRAME_RATE / SAMPLE_RATE_16K)
                .toInt().coerceIn(1, frames)
        }
        val advanceNative = (advance16k.toLong() * params.nativeSampleRate / SAMPLE_RATE_16K).toInt()

        var hubertMs = 0.0
        var pitchMs = 0.0
        var mainMs = 0.0
        val outputAudio: FloatArray
        if (params.longContext) {
            val longStarted = System.nanoTime()
            outputAudio = runLongContext(
                audio16k = audio16k,
                nativeLength = audioNative.size,
                params = params,
                index = index,
                checkActive = checkActive,
                onState = onState,
            )
            mainMs = (System.nanoTime() - longStarted) / 1_000_000.0
        } else {
        val hubertStarted = System.nanoTime()
        val features = extractHubertFeatures(
            params = params,
            audio16k = audio16k,
            advance16k = advance16k,
            chunks = chunks,
            hubertInputSamples = hubertInputSamples,
            mainModelFrames = frames,
            index = index,
            indexRate = params.indexRate,
            silent = silent,
            checkActive = checkActive,
            onState = onState,
        )
        hubertMs = (System.nanoTime() - hubertStarted) / 1_000_000.0
        val pitchStarted = System.nanoTime()
        val pitchChunks = PitchContinuity.smoothChunksWithSilence(
            extractPitch(
                params = params,
                chunks = chunks,
                features = features,
                silent = silent,
                checkActive = checkActive,
                onState = onState,
            ),
        )
        pitchMs = (System.nanoTime() - pitchStarted) / 1_000_000.0
        logPitchDiagnostics(pitchChunks)
        val mainStarted = System.nanoTime()
        outputAudio = runMainModel(
            params = params,
            features = features,
            pitches = pitchChunks,
            silent = silent,
            chunkNativeLengths = chunkNativeLengths,
            actualChunkFrames = actualChunkFrames,
            advanceNativeSamples = advanceNative,
            expectedNativeSamples = audioNative.size,
            checkActive = checkActive,
            onState = onState,
        )

        mainMs = (System.nanoTime() - mainStarted) / 1_000_000.0
        }

        onState(InferenceState.Encoding(0f))
        val encodeStarted = System.nanoTime()
        val finalRate = if (params.postResampleRate > 0) {
            params.postResampleRate
        } else {
            params.nativeSampleRate
        }
        val finalAudio = if (finalRate == params.nativeSampleRate) {
            outputAudio
        } else {
            AudioResampler.resample(outputAudio, params.nativeSampleRate, finalRate)
        }
        // RVC change_rms: blend the input 16k envelope into the generated audio.
        val enveloped = if (params.envelopeRatio >= 1f) {
            finalAudio
        } else {
            RmsEnvelope.changeRms(
                input = audio16k,
                inputSampleRate = SAMPLE_RATE_16K,
                output = finalAudio,
                outputSampleRate = finalRate,
                rate = params.envelopeRatio,
            )
        }

        onState(InferenceState.Encoding(0.2f))
        val inputSeconds = audioNative.size.toDouble() / params.nativeSampleRate
        val outputSeconds = enveloped.size.toDouble() / finalRate
        AppLogger.info(
            TAG,
            "[时长] 输入=${"%.3f".format(Locale.US, inputSeconds)}s " +
                "输出=${"%.3f".format(Locale.US, outputSeconds)}s " +
                "差=${"%+.3f".format(Locale.US, outputSeconds - inputSeconds)}s " +
                "分块=${chunks.size}",
        )
        val outputFile = writeOutputFile(
            pcm = enveloped,
            sampleRate = finalRate,
            requestedFormat = params.outputFormat,
            startedAt = startedAt,
            onFallback = { requested, actual ->
                AppLogger.warning(
                    TAG,
                    "MediaCodec 无法生成 $requested，已强制回退 $actual",
                )
                toastOnMain("转码失败，已输出 WAV")
            },
        )
        onState(InferenceState.Encoding(1f))
        val encodeMs = (System.nanoTime() - encodeStarted) / 1_000_000.0
        AppLogger.info(
            TAG,
            "[性能] HuBERT=${"%.0f".format(Locale.US, hubertMs)}ms " +
                "RMVPE=${"%.0f".format(Locale.US, pitchMs)}ms " +
                "主模型=${"%.0f".format(Locale.US, mainMs)}ms " +
                "编码=${"%.0f".format(Locale.US, encodeMs)}ms " +
                "静音块=$silentCount/$totalChunks",
        )

        val totalSeconds = (System.currentTimeMillis() - startedAt) / 1000.0
        val rtf = if (durationSeconds > 0.0) totalSeconds / durationSeconds else 0.0
        val metrics = buildString {
            appendLine("输出文件: ${outputFile.absolutePath}")
            appendLine(
                "音频时长: ${"%.2f".format(Locale.US, enveloped.size.toDouble() / finalRate)} 秒",
            )
            appendLine("总耗时: ${"%.2f".format(Locale.US, totalSeconds)} 秒")
            appendLine(
                "实时率(RTF): ${"%.3f".format(Locale.US, rtf)}" +
                    "（小于1代表比实时快，大于1代表比实时慢）",
            )
            appendLine(
                "模型版本: ${params.modelSignature.version} · " +
                    "${params.modelSignature.nodeCount} 输入节点 · " +
                    "切片 $frames 帧",
            )
            append("采样率: $finalRate Hz")
        }
        AppLogger.logPerformance(metrics)
        onState(
            InferenceState.Success(
                outputPath = outputFile.absolutePath,
                message = metrics,
            ),
        )
        } finally {
            index?.close()
        }
    }

    private fun runLongContext(
        audio16k: FloatArray,
        nativeLength: Int,
        params: RvcInferenceParams,
        index: FaissIvfIndex?,
        checkActive: () -> Unit,
        onState: (InferenceState) -> Unit,
    ): FloatArray = withSession(params.hubertPath, params) { hubertSession ->
        withSession(params.rmvpePath, params) { rmvpeSession ->
            withMainSession(params) { mainSession ->
                LongContextConverter(
                    params = params,
                    hubert = HubertExtractor(OrtEnvironment.getEnvironment(), hubertSession),
                    rmvpe = RmvpeExtractor(OrtEnvironment.getEnvironment(), rmvpeSession),
                    main = MainModelRunner(OrtEnvironment.getEnvironment(), mainSession),
                    index = index,
                    checkActive = checkActive,
                    onState = onState,
                ).convert(audio16k, nativeLength)
            }
        }
    }

    private fun buildChunks(
        audio16k: FloatArray,
        chunkSamples16k: Int,
        advance16k: Int,
    ): List<FloatArray> {
        val chunks = ArrayList<FloatArray>()
        var offset = 0
        while (offset < audio16k.size) {
            val chunk = FloatArray(chunkSamples16k)
            val end = (offset + chunkSamples16k).coerceAtMost(audio16k.size)
            audio16k.copyInto(chunk, destinationOffset = 0, startIndex = offset, endIndex = end)
            chunks += chunk
            offset += advance16k
        }
        return chunks
    }

    /**
     * Pad the logical 16k slice up to the sample count that makes HuBERT
     * produce exactly mainModelFrames/2 raw frames. The padding is taken from
     * the original timeline (never re-reading earlier samples), so the slice
     * stays continuous.
     */
    private fun buildHubertInput(
        audio16k: FloatArray,
        startSample: Int,
        targetSize: Int,
    ): FloatArray {
        require(startSample >= 0) { "HuBERT 起点非法: $startSample" }
        val input = FloatArray(targetSize)
        val end = (startSample + targetSize).coerceAtMost(audio16k.size)
        if (end > startSample) {
            audio16k.copyInto(input, destinationOffset = 0, startIndex = startSample, endIndex = end)
        }
        return input
    }

    private fun loadIndex(params: RvcInferenceParams): FaissIvfIndex? {
        if (params.indexRate <= 0f) {
            AppLogger.warning(TAG, "Index Rate = 0，跳过特征检索")
            return null
        }
        val path = params.indexPath
        if (path.isNullOrBlank()) {
            AppLogger.warning(TAG, "未绑定 .index，跳过特征检索")
            return null
        }
        if (!File(path).isFile) {
            AppLogger.warning(TAG, "索引文件不存在，降级为无索引: $path")
            return null
        }
        val expectedDimension = if (params.modelSignature.version == "v1") 256 else 768
        return try {
            FaissIvfIndex.open(path, expectedDimension).also { opened ->
                AppLogger.info(
                    TAG,
                    "[透传验证] 索引已加载 dim=${opened.dimension} nlist=${opened.nlist} " +
                        "vectors=${opened.totalVectors} path=$path",
                )
            }
        } catch (throwable: Throwable) {
            // Module 4: never crash the conversion because of a bad index.
            AppLogger.error("Index", throwable)
            null
        }
    }

    private fun extractHubertFeatures(
        params: RvcInferenceParams,
        audio16k: FloatArray,
        advance16k: Int,
        chunks: List<FloatArray>,
        hubertInputSamples: Int,
        mainModelFrames: Int,
        index: FaissIvfIndex?,
        indexRate: Float,
        silent: BooleanArray,
        checkActive: () -> Unit,
        onState: (InferenceState) -> Unit,
    ): List<HubertFeatures?> {
        val fastIndexRetrieval = params.fastIndexRetrieval
        val features = ArrayList<HubertFeatures?>(chunks.size)
        var loggedMix = false
        var indexNanos = 0L
        if (silent.all { it }) {
            repeat(chunks.size) { features += null }
            return features
        }
        withSession(params.hubertPath, params) { session ->
            val extractor = HubertExtractor(OrtEnvironment.getEnvironment(), session)
            chunks.indices.forEach { chunkIndex ->
                checkActive()
                onState(InferenceState.Extracting(0.5f * (chunkIndex + 1) / chunks.size))
                if (silent[chunkIndex]) {
                    features += null
                    return@forEach
                }
                val raw = extractor.extract(
                    buildHubertInput(audio16k, chunkIndex * advance16k, hubertInputSamples),
                )
                val original = HubertFeatureUpsampler.repeatFrames(raw)
                require(original.frames == mainModelFrames) {
                    "HuBERT 帧数不匹配: ${original.frames}/$mainModelFrames"
                }
                val phone = if (index != null && indexRate > 0f) {
                    val indexStarted = System.nanoTime()
                    val blended = FeatureFusion.retrieveAndBlend(
                        values = raw.values,
                        frames = raw.frames,
                        dimension = index.dimension,
                        index = index,
                        indexRate = indexRate,
                        fastPath = fastIndexRetrieval,
                        report = { report ->
                            AppLogger.info(
                                TAG,
                                "[检索] 分块 ${chunkIndex + 1}/${chunks.size} " +
                                    "命中=${report.matchedFrames}/${raw.frames} " +
                                    "cos(原,检索)=${"%.3f".format(Locale.US, report.meanRetrievalCosine)} " +
                                    "混合改变=${"%.3f".format(Locale.US, report.meanChange)}",
                            )
                            if (!loggedMix && report.matchedFrames > 0) {
                                loggedMix = true
                                AppLogger.info(
                                    TAG,
                                    "[透传验证] 检索命中，是否进行了加权混合: true",
                                )
                            }
                        },
                    )
                    indexNanos += System.nanoTime() - indexStarted
                    HubertFeatureUpsampler.repeatFrames(
                        HubertFeatures(values = blended, frames = raw.frames),
                    )
                } else {
                    original
                }
                features += HubertFeatures(
                    values = phone.values,
                    frames = phone.frames,
                    originalValues = original.values,
                )
            }
        }
        if (index != null && indexRate > 0f && !loggedMix) {
            AppLogger.info(TAG, "[透传验证] 检索命中，是否进行了加权混合: false")
        }
        if (index != null && indexRate > 0f) {
            AppLogger.info(
                TAG,
                "[性能] 索引检索累计 " +
                    "${"%.0f".format(Locale.US, indexNanos / 1_000_000.0)}ms",
            )
        }
        return features
    }

    private fun logPitchDiagnostics(pitches: List<RmvpePitchData?>) {
        var previous: Float? = null
        pitches.forEachIndexed { index, data ->
            if (data == null) {
                AppLogger.info(TAG, "[音高] 分块 ${index + 1}/${pitches.size} 静音跳过")
                return@forEachIndexed
            }
            val median = PitchContinuity.voicedMedian(data.f0)
            val delta = if (previous != null && median != null) {
                (12.0 * ln(median.toDouble() / previous!!.toDouble()) / ln(2.0)).toFloat()
            } else {
                null
            }
            val voiced = data.f0.count { it > 0f }
            AppLogger.info(
                TAG,
                "[音高] 分块 ${index + 1}/${pitches.size} " +
                    "voiced=$voiced/${data.f0.size} " +
                    "中位数=${median?.let { "%.1f".format(Locale.US, it) } ?: "--"}Hz " +
                    "与前块差=${delta?.let { "%+.2f".format(Locale.US, it) } ?: "--"}半音",
            )
            if (median != null) previous = median
        }
    }

    private fun extractPitch(
        params: RvcInferenceParams,
        chunks: List<FloatArray>,
        features: List<HubertFeatures?>,
        silent: BooleanArray,
        checkActive: () -> Unit,
        onState: (InferenceState) -> Unit,
    ): List<RmvpePitchData?> {
        val pitch = ArrayList<RmvpePitchData?>(chunks.size)
        if (silent.all { it }) {
            repeat(chunks.size) { pitch += null }
            return pitch
        }
        withSession(params.rmvpePath, params) { session ->
            val extractor = RmvpeExtractor(OrtEnvironment.getEnvironment(), session)
            chunks.forEachIndexed { index, chunk ->
                checkActive()
                onState(InferenceState.Extracting(0.5f + 0.5f * (index + 1) / chunks.size))
                if (silent[index]) {
                    pitch += null
                    return@forEachIndexed
                }
                val feature = features[index]
                if (feature == null) {
                    pitch += null
                    return@forEachIndexed
                }
                val salience = extractor.extract(chunk)
                pitch += RmvpePitch.decode(
                    salience = salience.values,
                    frames = salience.frames,
                    pitchShift = params.pitchShift,
                    medianFilterRadius = params.medianFilterRadius,
                    targetFrames = feature.frames,
                )
            }
        }
        return pitch
    }

    private fun runMainModel(
        params: RvcInferenceParams,
        features: List<HubertFeatures?>,
        pitches: List<RmvpePitchData?>,
        silent: BooleanArray,
        chunkNativeLengths: IntArray,
        actualChunkFrames: IntArray,
        advanceNativeSamples: Int,
        expectedNativeSamples: Int,
        checkActive: () -> Unit,
        onState: (InferenceState) -> Unit,
    ): FloatArray {
        val chunksAudio = ArrayList<FloatArray>(features.size)
        var nativeOffset = 0
        if (silent.all { it }) {
            return FloatArray(expectedNativeSamples)
        }
        withMainSession(params) { session ->
            val runner = MainModelRunner(OrtEnvironment.getEnvironment(), session)
            features.indices.forEach { index ->
                checkActive()
                onState(InferenceState.Inferencing((index + 1).toFloat() / features.size))
                val expected = chunkNativeLengths[index].coerceAtLeast(0)
                if (silent[index]) {
                    // Skipped chunks are rendered as digital silence; the
                    // crossfade below prevents a hard edge at both boundaries.
                    val segment = FloatArray(expected)
                    nativeOffset += expected
                    chunksAudio += segment
                    return@forEach
                }
                val feature = features[index]
                val pitch = pitches[index]
                if (expected <= 0 || feature == null || pitch == null) {
                    nativeOffset += expected
                    chunksAudio += FloatArray(expected)
                    return@forEach
                }
                val phone = feature.originalValues?.let { original ->
                    FeatureFusion.protectBlend(
                        phone = feature.values,
                        original = original,
                        pitchf = pitch.pitchf,
                        frames = feature.frames,
                        dimension = 768,
                        protect = params.protect,
                    )
                } ?: feature.values
                val generated = try {
                    runner.run(
                        signature = params.modelSignature,
                        phone = phone,
                        phoneFrames = feature.frames,
                        pitch = pitch.pitch,
                        pitchf = pitch.pitchf,
                        phoneLengthFrames = actualChunkFrames[index],
                    )
                } catch (throwable: Throwable) {
                    if (isShapeOrReshapeError(throwable)) {
                        throw MainModelShapeException(throwable)
                    }
                    throw throwable
                }
                val segment = FloatArray(expected)
                val count = generated.size.coerceAtMost(expected).coerceAtLeast(0)
                if (count > 0) {
                    generated.copyInto(segment, 0, 0, count)
                }
                chunksAudio += segment
                nativeOffset += expected
            }
        }
        val fadeSamples = SeamConfig.fadeSamples(params.nativeSampleRate)
        AppLogger.info(
            TAG,
            "[接缝] 交叉淡化 ${fadeSamples} samples (~${SeamConfig.FADE_MILLIS}ms) 等功率",
        )
        val assembled = ChunkAssembler.assemble(
            chunks = chunksAudio,
            expectedLength = expectedNativeSamples,
            fadeSamples = fadeSamples,
            advanceSamples = advanceNativeSamples,
        )
        val report = ChunkAssembler.measureSeams(
            output = assembled,
            advanceSamples = advanceNativeSamples,
            windowSamples = fadeSamples * 10,
        )
        AppLogger.info(
            TAG,
            "[接缝] 块数=${report.chunkCount} " +
                "最大跳变=${"%.4f".format(Locale.US, report.maxStep)} " +
                "平均跳变=${"%.4f".format(Locale.US, report.meanStep)} " +
                "本底=${"%.4f".format(Locale.US, report.typicalStep)}",
        )
        return assembled
    }

    private fun isShapeOrReshapeError(throwable: Throwable): Boolean {
        val messages = generateSequence(throwable) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" ")
        return messages.contains("Reshape", ignoreCase = true) ||
            messages.contains("input_shape_size", ignoreCase = true) ||
            messages.contains("cannot be reshaped", ignoreCase = true) ||
            messages.contains("Shape", ignoreCase = true) ||
            messages.contains("Where", ignoreCase = true)
    }

    private fun writeOutputFile(
        pcm: FloatArray,
        sampleRate: Int,
        requestedFormat: String,
        startedAt: Long,
        onFallback: (requested: String, actual: String) -> Unit,
    ): File {
        val requested = requestedFormat.lowercase(Locale.US).ifBlank { "wav" }
        val baseDir = File(
            appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: appContext.filesDir,
            "MobileRVC",
        ).apply { mkdirs() }
        val baseName = "MobileRVC_$startedAt"
        val wavFile = File(baseDir, "$baseName.wav")
        WavWriter.write(wavFile, pcm, sampleRate)

        if (requested == "wav") return wavFile

        val target = File(baseDir, "$baseName.$requested")
        val encoded = when (requested) {
            "m4a" -> AacTranscoder.encodeToM4a(pcm, sampleRate, target)
            "mp3" -> {
                if (!hasEncoder("audio/mpeg")) {
                    AppLogger.warning(TAG, "设备没有 MP3 编码器")
                } else {
                    AppLogger.warning(TAG, "MP3 编码器存在，但当前未实现 MP3 封装")
                }
                false
            }

            "flac" -> {
                if (!hasEncoder("audio/flac")) {
                    AppLogger.warning(TAG, "设备没有 FLAC 编码器")
                } else {
                    AppLogger.warning(TAG, "FLAC 编码器存在，但当前未实现 FLAC 封装")
                }
                false
            }

            else -> false
        }

        if (encoded && target.isFile && target.length() > 0L) {
            wavFile.delete()
            return target
        }

        onFallback(requested, "wav")
        return wavFile
    }

    private fun hasEncoder(mime: String): Boolean {
        return runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
            }
        }.getOrDefault(false)
    }

    private fun openSession(path: String, params: RvcInferenceParams): SessionHandle {
        return try {
            createSession(path, params.cpuBackend, params.intraOpThreads)
        } catch (throwable: Throwable) {
            if (params.cpuBackend == CpuBackend.DEFAULT) throw throwable
            AppLogger.error("OnnxEngineXnnpack", throwable)
            AppLogger.warning(TAG, "XNNPACK 初始化失败，回退默认 CPU")
            createSession(path, CpuBackend.DEFAULT, params.intraOpThreads)
        }
    }

    private fun createSession(
        path: String,
        backend: CpuBackend,
        threads: Int,
    ): SessionHandle {
        val options = OrtSession.SessionOptions()
        try {
            if (threads > 0) {
                options.setIntraOpNumThreads(threads)
                options.setInterOpNumThreads(1)
            }
            if (backend == CpuBackend.XNNPACK) {
                options.addXnnpack(emptyMap())
            }
            val started = System.nanoTime()
            val session = OrtEnvironment.getEnvironment().createSession(path, options)
            val elapsedMs = (System.nanoTime() - started) / 1_000_000.0
            AppLogger.info(
                TAG,
                "[性能] Session ${File(path).name} 创建 " +
                    "${"%.0f".format(Locale.US, elapsedMs)}ms " +
                    "backend=${backend.name} threads=${if (threads == 0) "auto" else threads}",
            )
            return SessionHandle(session = session, options = options)
        } catch (throwable: Throwable) {
            runCatching { options.close() }
            throw throwable
        }
    }

    private fun <T> withSession(
        path: String,
        params: RvcInferenceParams,
        block: (OrtSession) -> T,
    ): T {
        val handle = openSession(path, params)
        return try {
            block(handle.session)
        } finally {
            handle.close()
        }
    }

    private fun toastOnMain(message: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
        }
    }

    private data class SessionHandle(
        val session: OrtSession,
        val options: OrtSession.SessionOptions,
    ) {
        fun close() {
            runCatching { session.close() }
            runCatching { options.close() }
        }
    }

    private class MainModelShapeException(
        cause: Throwable,
    ) : Exception(cause.message, cause)
}