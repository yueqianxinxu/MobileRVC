package com.yueqianxinxu.mobilervc

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yueqianxinxu.mobilervc.data.AppPreferences
import com.yueqianxinxu.mobilervc.data.AudioDownloadSaver
import com.yueqianxinxu.mobilervc.data.FaissIvfIndex
import com.yueqianxinxu.mobilervc.data.PreModelManager
import com.yueqianxinxu.mobilervc.data.deleteModelFiles
import com.yueqianxinxu.mobilervc.data.hasEnoughSpaceFor
import com.yueqianxinxu.mobilervc.domain.AdvancedSettings
import com.yueqianxinxu.mobilervc.domain.ConversionStatus
import com.yueqianxinxu.mobilervc.domain.DISCLAIMER_VERSION
import com.yueqianxinxu.mobilervc.domain.HistoryItem
import com.yueqianxinxu.mobilervc.domain.HistoryRestorer
import com.yueqianxinxu.mobilervc.domain.InferenceStageText
import com.yueqianxinxu.mobilervc.domain.InferenceState
import com.yueqianxinxu.mobilervc.domain.ModelSanitizer
import com.yueqianxinxu.mobilervc.domain.OutputFormat
import com.yueqianxinxu.mobilervc.domain.PickedAudio
import com.yueqianxinxu.mobilervc.domain.PreModelState
import com.yueqianxinxu.mobilervc.domain.RvcEngine
import com.yueqianxinxu.mobilervc.domain.RvcInferenceParams
import com.yueqianxinxu.mobilervc.domain.RvcModel
import com.yueqianxinxu.mobilervc.domain.RvcModelSource
import com.yueqianxinxu.mobilervc.domain.UiAction
import com.yueqianxinxu.mobilervc.domain.UiEvent
import com.yueqianxinxu.mobilervc.domain.UiState
import com.yueqianxinxu.mobilervc.domain.clampPitch
import com.yueqianxinxu.mobilervc.domain.formatFileSize
import com.yueqianxinxu.mobilervc.domain.fractionToSeekPosition
import com.yueqianxinxu.mobilervc.logging.AppLogger
import com.yueqianxinxu.mobilervc.domain.modelExtension
import com.yueqianxinxu.mobilervc.domain.modelNameFromFile
import com.yueqianxinxu.mobilervc.domain.outputFileName
import com.yueqianxinxu.mobilervc.domain.overallProgress
import com.yueqianxinxu.mobilervc.domain.parseSampleRate
import com.yueqianxinxu.mobilervc.domain.normalizeAcceptedDisclaimer
import com.yueqianxinxu.mobilervc.domain.shouldShowDisclaimer
import com.yueqianxinxu.mobilervc.engine.MainModelFramePlanner
import com.yueqianxinxu.mobilervc.engine.OnnxModelInspector
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(
    application: Application,
    private val engine: RvcEngine,
) : AndroidViewModel(application) {
    private val preferences = AppPreferences(application)
    private val preModelManager = PreModelManager(application)
    private val modelInspector = OnnxModelInspector()
    private var mediaPlayer: MediaPlayer? = null
    private var playbackHistoryId: String? = null
    private var playbackPreparing = false
    private var pendingSeekFraction: Float? = null
    private var playbackJob: Job? = null
    private var inferenceJob: Job? = null
    private var activeInferenceHistoryId: String? = null
    private var preModelDownloadJob: Job? = null
    private var pendingSaveHistoryId: String? = null

    private val _state = MutableStateFlow(createInitialState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 12)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private fun createInitialState(): UiState {
        val loadedModels = preferences.loadModels()
        val models = ModelSanitizer.sanitizeIndexes(
            ModelSanitizer.sanitize(loadedModels),
        )
        if (models != loadedModels) {
            preferences.saveModels(models)
            AppLogger.warning("ModelImport", "已清理失效的模型/索引路径")
        }

        val storedModelId = preferences.selectedModelId
        val selectedModelId = storedModelId
            .takeIf { id -> models.any { it.id == id } }
            ?: models.firstOrNull()?.id.orEmpty()
        if (selectedModelId != storedModelId) {
            preferences.selectedModelId = selectedModelId
        }

        val storedDisclaimer = preferences.disclaimerVersion
        val acceptedDisclaimerVersion = normalizeAcceptedDisclaimer(storedDisclaimer)
        if (acceptedDisclaimerVersion != storedDisclaimer) {
            preferences.disclaimerVersion = acceptedDisclaimerVersion
        }

        return UiState(
            models = models,
            selectedModelId = selectedModelId,
            pitchSemitones = preferences.pitch,
            outputFormat = preferences.outputFormat,
            history = HistoryRestorer.restore(preferences.loadHistory()),
            settings = preferences.loadSettings(),
            backgroundImageUri = preferences.backgroundUri,
            preModelState = preModelManager.currentState(),
            disclaimerAccepted = !shouldShowDisclaimer(acceptedDisclaimerVersion),
        )
    }

    fun acceptDisclaimer() {
        preferences.disclaimerVersion = DISCLAIMER_VERSION
        _state.update { it.copy(disclaimerAccepted = true) }
    }

    fun onAction(action: UiAction) {
        when (action) {
            is UiAction.Navigate -> _state.update { it.copy(screen = action.screen) }
            is UiAction.SelectModel -> selectModel(action.modelId)
            is UiAction.SetPitch -> setPitch(action.value)
            UiAction.IncrementPitch -> setPitch(_state.value.pitchSemitones + 1)
            UiAction.DecrementPitch -> setPitch(_state.value.pitchSemitones - 1)
            is UiAction.SetFormat -> setFormat(action.format)
            UiAction.StartConversion -> startConversion()
            is UiAction.DeleteHistory -> deleteHistory(action.id)
            is UiAction.TogglePlay -> togglePlayback(action.id)
            is UiAction.SeekPlayback -> seekPlayback(action.id, action.fraction)
            is UiAction.SaveHistory -> saveHistoryItem(action.id)
            is UiAction.RenameModel -> renameModel(action.id, action.name)
            is UiAction.DeleteModel -> deleteModel(action.id)
            is UiAction.SetIndexRate -> updateSettings { it.copy(indexRate = action.value.coerceIn(0f, 1f)) }
            is UiAction.SetProtect -> updateSettings { it.copy(protect = action.value.coerceIn(0f, 0.5f)) }
            is UiAction.SetMedianFilterRadius -> updateSettings {
                it.copy(medianFilterRadius = action.value.coerceIn(0, 7))
            }
            is UiAction.SetEnvelopeRatio -> updateSettings {
                it.copy(envelopeRatio = action.value.coerceIn(0f, 1f))
            }
            is UiAction.SetPostResampleRate -> updateSettings {
                it.copy(postResampleRate = action.value.coerceAtLeast(0))
            }
            is UiAction.SetSilenceThreshold -> updateSettings {
                it.copy(silenceThresholdDb = action.db.coerceIn(-80, -30))
            }
            is UiAction.SetCpuBackend -> updateSettings {
                it.copy(cpuBackend = action.backend)
            }
            is UiAction.SetIntraOpThreads -> updateSettings {
                it.copy(intraOpThreads = action.threads.coerceIn(0, 8))
            }
            is UiAction.SetFastIndexRetrieval -> updateSettings {
                it.copy(fastIndexRetrieval = action.enabled)
            }
            is UiAction.SetCacheMainSession -> updateSettings {
                it.copy(cacheMainSession = action.enabled)
            }
            is UiAction.SetLongContext -> updateSettings {
                it.copy(longContext = action.enabled)
            }
            UiAction.ResetAdvancedSettings -> resetAdvancedSettings()
            UiAction.DownloadPreModels -> downloadPreModels()
            UiAction.ClearBackground -> clearBackground()
        }
    }

    fun pickAudio(uri: Uri) {
        persistReadPermission(uri)
        val details = queryFileDetails(uri)
        val displayName = details?.first
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "已选择的音频"
        _state.update {
            it.copy(
                pickedAudio = PickedAudio(
                    uri = uri.toString(),
                    displayName = displayName,
                    sizeLabel = formatFileSize(details?.second),
                ),
            )
        }
        emit("已选择「$displayName」")
    }

    fun importModels(uris: List<Uri>) {
        if (uris.isEmpty()) return
        emit("正在导入模型…")

        data class PickedModelFile(
            val uri: Uri,
            val name: String,
            val extension: String,
        )

        viewModelScope.launch {
            val pickedFiles = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    persistReadPermission(uri)
                    val name = queryFileDetails(uri)?.first
                        ?: uri.lastPathSegment
                        ?: return@mapNotNull null
                    val extension = modelExtension(name) ?: return@mapNotNull null
                    PickedModelFile(uri, name, extension)
                }
            }

            if (pickedFiles.none { it.extension == "onnx" }) {
                emit("请选择 .onnx 模型文件，可同时选择 .index")
                return@launch
            }

            // ONNX Runtime's createSession(path) needs a real filesystem path,
            // so SAF payloads are copied into app-private storage at import time.
            val localFiles = withContext(Dispatchers.IO) {
                pickedFiles.mapNotNull { picked ->
                    copyModelFileToLocal(picked.uri, picked.extension)
                        ?.let { localFile -> picked to localFile.absolutePath }
                }
            }
            val onnxFiles = localFiles.filter { it.first.extension == "onnx" }
            if (onnxFiles.isEmpty()) {
                emit("模型文件读取失败，请重新导入")
                return@launch
            }
            val indexFiles = localFiles.filter { it.first.extension == "index" }

            val imported = try {
                withContext(Dispatchers.IO) {
                    onnxFiles.map { (onnx, localPath) ->
                        val signature = modelInspector.inspect(localPath)
                        val baseName = onnx.name.substringBeforeLast('.').lowercase(Locale.ROOT)
                        val matchingIndex = indexFiles.firstOrNull { (index, _) ->
                            index.name.substringBeforeLast('.').lowercase(Locale.ROOT) == baseName
                        } ?: indexFiles.singleOrNull().takeIf { onnxFiles.size == 1 }

                        RvcModel(
                            id = "imported_${UUID.randomUUID()}",
                            name = modelNameFromFile(onnx.name),
                            version = signature.version,
                            sampleRate = "48kHz",
                            algorithm = "RMVPE",
                            source = RvcModelSource.IMPORTED,
                            onnxUri = localPath,
                            indexUri = matchingIndex?.second,
                            modelSignature = signature,
                            // Static phone shape: bind T at import time, no probe.
                            inferredT = MainModelFramePlanner.declaredFramesOrNull(signature),
                        )
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppLogger.error("ModelImport", throwable)
                emit(throwable.localizedMessage ?: "模型签名读取失败")
                return@launch
            }

            val updatedModels = _state.value.models + imported
            preferences.saveModels(updatedModels)
            preferences.selectedModelId = imported.first().id
            _state.update {
                it.copy(
                    models = updatedModels,
                    selectedModelId = imported.first().id,
                    settings = it.settings,
                )
            }
            emit("已导入 ${imported.size} 个模型")
        }
    }

    fun importPreModels(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    preModelState = it.preModelState.copy(
                        message = "正在导入前置模型…",
                    ),
                )
            }
            try {
                val report = withContext(Dispatchers.IO) {
                    uris.forEach { uri -> persistReadPermission(uri) }
                    preModelManager.importManual(uris)
                }
                val state = preModelManager.currentState()
                val readiness = when {
                    state.hubertReady && state.rmvpeReady -> "前置模型已就绪"
                    state.hubertReady -> "HuBERT 已就绪 · RMVPE 仍缺失"
                    state.rmvpeReady -> "RMVPE 已就绪 · HuBERT 仍缺失"
                    else -> "前置模型未就绪"
                }
                val skipped = if (report.skipped.isNotEmpty()) {
                    "（已跳过：${report.skipped.joinToString("、")}）"
                } else {
                    ""
                }
                val failed = if (report.failed.isNotEmpty()) {
                    "（无效：${report.failed.joinToString("、")}）"
                } else {
                    ""
                }
                val message = readiness + skipped + failed
                _state.update {
                    it.copy(preModelState = state.copy(message = message))
                }
                emit(message)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppLogger.error("PreModelImport", throwable)
                _state.update {
                    it.copy(
                        preModelState = preModelManager.currentState(
                            message = throwable.localizedMessage ?: "前置模型导入失败",
                        ),
                    )
                }
                _events.tryEmit(
                    UiEvent.Toast(throwable.localizedMessage ?: "前置模型导入失败"),
                )
            }
        }
    }

    private fun downloadPreModels() {
        if (_state.value.preModelState.downloading) return
        if (preModelManager.existingPaths() != null) {
            _state.update {
                it.copy(preModelState = preModelManager.currentState(message = "前置模型已就绪"))
            }
            return
        }
        preModelDownloadJob?.cancel()
        preModelDownloadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    preModelState = preModelManager.currentState(
                        downloading = true,
                        progress = 0f,
                        message = "正在下载 HuBERT / RMVPE…",
                    ),
                )
            }
            try {
                withContext(Dispatchers.IO) {
                    preModelManager.downloadAll { progress ->
                        _state.update {
                            it.copy(
                                preModelState = preModelManager.currentState(
                                    downloading = true,
                                    progress = progress,
                                    message = "正在下载前置模型 ${"%.1f".format(Locale.US, progress * 100)}%",
                                ),
                            )
                        }
                    }
                }
                _state.update {
                    it.copy(
                        preModelState = preModelManager.currentState(
                            message = "前置模型已就绪",
                        ),
                    )
                }
                emit("前置模型下载完成")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppLogger.error("PreModelDownload", throwable)
                val message = throwable.localizedMessage ?: "前置模型下载失败"
                _state.update {
                    it.copy(
                        preModelState = preModelManager.currentState(message = message),
                    )
                }
                _events.tryEmit(UiEvent.Toast(message))
            }
        }
    }

    private fun queryFileSize(uri: Uri): Long? = runCatching {
        getApplication<Application>().contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else null
        }
    }.getOrNull()

    private fun copyModelFileToLocal(uri: Uri, extension: String): File? {
        var target: File? = null
        return runCatching {
            val modelDir = File(getApplication<Application>().filesDir, "models")
            if (!modelDir.exists() && !modelDir.mkdirs()) {
                error("无法创建模型目录")
            }
            target = File(modelDir, "${UUID.randomUUID()}.$extension")
            val input = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: error("无法读取模型文件")
            input.use { source ->
                target!!.outputStream().use { destination ->
                    source.copyTo(destination)
                }
            }
            target!!.takeIf { it.length() > 0L } ?: error("模型文件为空")
        }.getOrElse {
            runCatching { target?.delete() }
            null
        }
    }

    fun setBackgroundImage(uri: Uri) {
        val newUri = uri.toString()
        val previousUri = preferences.backgroundUri
        persistReadPermission(uri)
        preferences.backgroundUri = newUri
        if (previousUri != null && previousUri != newUri) {
            releaseReadPermission(previousUri)
        }
        _state.update { it.copy(backgroundImageUri = newUri) }
        emit("背景已更新")
    }

    private fun selectModel(modelId: String) {
        if (_state.value.models.none { it.id == modelId }) return
        markModelUsed(modelId)
        preferences.selectedModelId = modelId
        _state.update { it.copy(selectedModelId = modelId) }
    }

    /** Records "recently used" for the settings list ordering. */
    private fun markModelUsed(modelId: String) {
        val now = System.currentTimeMillis()
        val updated = _state.value.models.map { model ->
            if (model.id == modelId) model.copy(lastUsedAt = now) else model
        }
        if (updated == _state.value.models) return
        preferences.saveModels(updated)
        _state.update { it.copy(models = updated) }
    }

    private fun setPitch(value: Int) {
        val clamped = clampPitch(value)
        if (clamped == _state.value.pitchSemitones) return
        preferences.pitch = clamped
        _state.update { it.copy(pitchSemitones = clamped) }
    }

    private fun setFormat(format: OutputFormat) {
        preferences.outputFormat = format
        _state.update { it.copy(outputFormat = format) }
    }

    private fun startConversion() {
        val snapshot = _state.value
        val audio = snapshot.pickedAudio
        if (audio == null) {
            emit("请先选择音频文件")
            return
        }
        val model = snapshot.selectedModel
        if (model == null) {
            emit("请先选择声线模型")
            return
        }
        if (snapshot.isInferencing) {
            emit("已有转换任务正在进行")
            return
        }

        val localModelPath = model.onnxUri
        if (localModelPath.isNullOrBlank() || !File(localModelPath).isFile) {
            emit("该模型没有可读取的本地 ONNX 文件，请先在设置中导入真实模型")
            return
        }
        val signature = model.modelSignature
        if (signature == null) {
            emit("模型签名缺失，请重新导入模型")
            return
        }
        if (signature.version != "v2") {
            emit("暂不支持 v1")
            return
        }

        val preModelPaths = preModelManager.existingPaths()
        if (preModelPaths == null) {
            emit("前置模型未就绪，开始下载 HuBERT / RMVPE")
            downloadPreModels()
            return
        }

        if (model.indexUri.isNullOrBlank() || !File(model.indexUri).isFile) {
            _events.tryEmit(
                UiEvent.Toast("⚠️ 当前模型未加载特征索引，音色还原度可能降低"),
            )
        }

        markModelUsed(model.id)

        val item = HistoryItem(
            id = "conversion_${UUID.randomUUID()}",
            fileName = outputFileName(audio.displayName, snapshot.outputFormat),
            modelName = model.name,
            format = snapshot.outputFormat,
            createdAtLabel = "今天 ${LocalTime.now().format(TIME_FORMATTER)}",
            status = ConversionStatus.CONVERTING,
            progress = 0f,
            stage = InferenceStageText.historyStage(InferenceState.Preparing),
        )
        val params = RvcInferenceParams(
            modelPath = localModelPath,
            audioPath = audio.uri,
            pitchShift = snapshot.pitchSemitones,
            pitchAlgorithm = "rmvpe",
            indexRate = snapshot.settings.indexRate,
            protect = snapshot.settings.protect,
            outputFormat = snapshot.outputFormat.extension,
            nativeSampleRate = parseSampleRate(model.sampleRate),
            modelSignature = signature,
            hubertPath = preModelPaths.hubertPath,
            rmvpePath = preModelPaths.rmvpePath,
            medianFilterRadius = snapshot.settings.medianFilterRadius,
            envelopeRatio = snapshot.settings.envelopeRatio,
            postResampleRate = snapshot.settings.postResampleRate,
            silenceThresholdDb = snapshot.settings.silenceThresholdDb,
            cpuBackend = snapshot.settings.cpuBackend,
            intraOpThreads = snapshot.settings.intraOpThreads,
            fastIndexRetrieval = snapshot.settings.fastIndexRetrieval,
            cacheMainSession = snapshot.settings.cacheMainSession,
            longContext = snapshot.settings.longContext,
            indexPath = model.indexUri?.takeIf { File(it).isFile },
            inferredT = model.inferredT,
            onInferredTResolved = { resolved -> persistInferredT(model.id, resolved) },
        )

        activeInferenceHistoryId = item.id
        _state.update {
            it.copy(
                history = listOf(item) + it.history,
                inferenceState = InferenceState.Preparing,
            )
        }
        persistHistory()

        inferenceJob?.cancel()
        inferenceJob = viewModelScope.launch {
            try {
                engine.convert(params) { inferenceState ->
                    handleInferenceState(item.id, inferenceState)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                handleInferenceState(
                    historyId = item.id,
                    inferenceState = InferenceState.Error(
                        throwable.message?.takeIf { it.isNotBlank() } ?: "推理引擎异常",
                    ),
                )
            } finally {
                if (inferenceJob == coroutineContext[Job]) {
                    inferenceJob = null
                }
            }
        }
    }

    private fun handleInferenceState(
        historyId: String,
        inferenceState: InferenceState,
    ) {
        if (_state.value.history.none { it.id == historyId }) return

        when (inferenceState) {
            InferenceState.Preparing -> {
                _state.update { it.copy(inferenceState = inferenceState) }
                updateHistory(historyId) { item ->
                    item.copy(
                        status = ConversionStatus.CONVERTING,
                        progress = 0f,
                        stage = InferenceStageText.historyStage(inferenceState),
                    )
                }
            }

            is InferenceState.Analyzing -> {
                val progress = inferenceState.overallProgress ?: 0f
                _state.update { it.copy(inferenceState = inferenceState) }
                updateHistory(historyId) { item ->
                    item.copy(
                        status = ConversionStatus.CONVERTING,
                        progress = progress,
                        stage = InferenceStageText.historyStage(inferenceState),
                    )
                }
            }

            is InferenceState.Extracting -> {
                val progress = inferenceState.overallProgress ?: 0f
                _state.update { it.copy(inferenceState = inferenceState) }
                updateHistory(historyId) { item ->
                    item.copy(
                        status = ConversionStatus.CONVERTING,
                        progress = progress,
                        stage = InferenceStageText.historyStage(inferenceState),
                    )
                }
            }

            is InferenceState.Inferencing -> {
                val progress = inferenceState.overallProgress ?: 0f
                _state.update { it.copy(inferenceState = inferenceState) }
                updateHistory(historyId) { item ->
                    item.copy(
                        status = ConversionStatus.CONVERTING,
                        progress = progress,
                        stage = InferenceStageText.historyStage(inferenceState),
                    )
                }
            }

            is InferenceState.Encoding -> {
                val progress = inferenceState.overallProgress ?: 0f
                _state.update { it.copy(inferenceState = inferenceState) }
                updateHistory(historyId) { item ->
                    item.copy(
                        status = ConversionStatus.CONVERTING,
                        progress = progress,
                        stage = InferenceStageText.historyStage(inferenceState),
                    )
                }
            }

            is InferenceState.Success -> {
                _state.update { it.copy(inferenceState = inferenceState) }
                updateHistory(historyId) { item ->
                    item.copy(
                        status = ConversionStatus.COMPLETED,
                        progress = 1f,
                        stage = "已完成",
                        outputPath = inferenceState.outputPath,
                    )
                }
                activeInferenceHistoryId = null
                emit("转换完成")
                persistHistory()
            }

            is InferenceState.Error -> {
                _state.update { it.copy(inferenceState = inferenceState) }
                updateHistory(historyId) { item ->
                    item.copy(
                        status = ConversionStatus.FAILED,
                        stage = inferenceState.message,
                    )
                }
                activeInferenceHistoryId = null
                _events.tryEmit(UiEvent.Toast(inferenceState.message))
                persistHistory()
            }
        }
    }

    private fun deleteHistory(id: String) {
        val item = _state.value.history.firstOrNull { it.id == id } ?: return
        if (activeInferenceHistoryId == id) {
            inferenceJob?.cancel()
            inferenceJob = null
            activeInferenceHistoryId = null
            _state.update { it.copy(inferenceState = null) }
        }
        if (playbackHistoryId == id) stopPlayback()
        _state.update { current ->
            current.copy(history = current.history.filterNot { it.id == id })
        }
        persistHistory()
        emit("已删除「${item.fileName}」")
    }

    private fun togglePlayback(id: String) {
        val item = _state.value.history.firstOrNull { it.id == id } ?: return
        if (item.status != ConversionStatus.COMPLETED) return
        val sourcePath = item.outputPath
        if (sourcePath.isNullOrBlank() || !File(sourcePath).isFile) {
            pendingSeekFraction = null
            emit("输出音频文件不存在，无法播放")
            return
        }

        val current = mediaPlayer
        if (current != null && playbackHistoryId == id) {
            if (playbackPreparing) return
            if (current.isPlaying) {
                runCatching { current.pause() }
                updateHistory(id) { it.copy(isPlaying = false) }
                playbackJob?.cancel()
                playbackJob = null
            } else {
                runCatching { current.start() }
                updateHistory(id) { it.copy(isPlaying = true) }
                startPlaybackTicker(id)
            }
            return
        }

        stopPlayback()
        val player = MediaPlayer()
        mediaPlayer = player
        playbackHistoryId = id
        playbackPreparing = true
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            player.setDataSource(sourcePath)
            player.setOnPreparedListener { prepared ->
                if (mediaPlayer !== prepared) return@setOnPreparedListener
                playbackPreparing = false
                val requested = pendingSeekFraction
                pendingSeekFraction = null
                if (requested != null) {
                    val target = fractionToSeekPosition(prepared.duration, requested)
                    runCatching { prepared.seekTo(target) }
                    updateHistory(id) {
                        it.copy(isPlaying = true, playbackProgress = requested)
                    }
                } else {
                    updateHistory(id) {
                        it.copy(isPlaying = true, playbackProgress = 0f)
                    }
                }
                prepared.start()
                startPlaybackTicker(id)
            }
            player.setOnCompletionListener { completed ->
                if (mediaPlayer !== completed) return@setOnCompletionListener
                pendingSeekFraction = null
                stopPlayback()
                updateHistory(id) { it.copy(isPlaying = false, playbackProgress = 0f) }
            }
            player.setOnErrorListener { failed, what, extra ->
                AppLogger.error(
                    "Playback",
                    "MediaPlayer error what=$what extra=$extra",
                )
                pendingSeekFraction = null
                if (mediaPlayer === failed) stopPlayback()
                updateHistory(id) { it.copy(isPlaying = false) }
                emit("音频播放失败，请检查输出文件")
                true
            }
            player.prepareAsync()
        } catch (throwable: Throwable) {
            AppLogger.error("Playback", throwable)
            stopPlayback()
            updateHistory(id) { it.copy(isPlaying = false) }
            emit(throwable.localizedMessage ?: "音频播放失败")
        }
    }

    private fun seekPlayback(id: String, fraction: Float) {
        val item = _state.value.history.firstOrNull { it.id == id } ?: return
        if (item.status != ConversionStatus.COMPLETED) return
        val clamped = fraction.coerceIn(0f, 1f)

        val player = mediaPlayer
        if (player == null || playbackHistoryId != id) {
            pendingSeekFraction = clamped
            togglePlayback(id)
            return
        }
        if (playbackPreparing) {
            pendingSeekFraction = clamped
            return
        }
        val duration = runCatching { player.duration }.getOrDefault(0)
        if (duration <= 0) return
        runCatching { player.seekTo(fractionToSeekPosition(duration, clamped)) }
        updateHistory(id) { it.copy(playbackProgress = clamped) }
        startPlaybackTicker(id)
    }

    private fun startPlaybackTicker(id: String) {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player == null || playbackHistoryId != id) break
                val duration = runCatching { player.duration }.getOrDefault(0)
                val position = runCatching { player.currentPosition }.getOrDefault(0)
                if (duration > 0) {
                    val progress = (position.toFloat() / duration).coerceIn(0f, 1f)
                    updateHistory(id) {
                        it.copy(
                            playbackProgress = progress,
                            isPlaying = player.isPlaying,
                        )
                    }
                }
                delay(200L)
            }
        }
    }

    private fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        playbackPreparing = false
        val player = mediaPlayer
        mediaPlayer = null
        playbackHistoryId = null
        if (player != null) {
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.reset() }
            runCatching { player.release() }
        }
        _state.update { current ->
            current.copy(history = current.history.map { it.copy(isPlaying = false) })
        }
    }

    private fun saveHistoryItem(id: String) {
        val item = _state.value.history.firstOrNull { it.id == id } ?: return
        if (item.status != ConversionStatus.COMPLETED || item.isSaved) return
        val sourcePath = item.outputPath
        if (sourcePath.isNullOrBlank() || !File(sourcePath).isFile) {
            emit("输出音频文件不存在，无法保存")
            return
        }

        if (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingSaveHistoryId = id
            _events.tryEmit(UiEvent.RequestStoragePermission(id))
            return
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                AudioDownloadSaver.saveToDownloads(getApplication(), sourcePath)
            }
            when (result) {
                is AudioDownloadSaver.SaveResult.Success -> {
                    updateHistory(id) { it.copy(isSaved = true) }
                    persistHistory()
                    _events.tryEmit(
                        UiEvent.Toast(
                            "✅ 保存成功！文件已保存至 Download/MobileRVC 目录",
                        ),
                    )
                }

                AudioDownloadSaver.SaveResult.PermissionRequired -> {
                    pendingSaveHistoryId = id
                    _events.tryEmit(UiEvent.RequestStoragePermission(id))
                }

                is AudioDownloadSaver.SaveResult.Failure -> {
                    result.cause?.let { AppLogger.error("SaveAudio", it) }
                    _events.tryEmit(UiEvent.Toast(result.message))
                }
            }
        }
    }

    fun onStoragePermissionResult(granted: Boolean) {
        val id = pendingSaveHistoryId
        pendingSaveHistoryId = null
        if (granted && id != null) {
            saveHistoryItem(id)
        } else if (!granted) {
            emit("未授予存储权限，无法保存到 Download/MobileRVC")
        }
    }

    private fun persistInferredT(modelId: String, frames: Int) {
        if (frames <= 0 || frames % 2 != 0) return
        val current = _state.value.models
        val target = current.firstOrNull { it.id == modelId } ?: return
        if (target.inferredT == frames) return
        val updated = current.map {
            if (it.id == modelId) it.copy(inferredT = frames) else it
        }
        preferences.saveModels(updated)
        _state.update { it.copy(models = updated) }
        AppLogger.warning("ModelImport", "模型 $modelId 绑定切片长度 T=$frames 并已持久化")
    }

    fun bindIndex(modelId: String, uri: Uri) {
        val model = _state.value.models.firstOrNull { it.id == modelId } ?: return
        viewModelScope.launch {
            emit("正在校验特征索引…")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    persistReadPermission(uri)
                    val sourceSize = queryFileSize(uri)
                    if (sourceSize != null && sourceSize > 0L) {
                        val available = runCatching {
                            StatFs(getApplication<Application>().filesDir.absolutePath).availableBytes
                        }.getOrDefault(Long.MAX_VALUE)
                        if (!hasEnoughSpaceFor(available, sourceSize)) {
                            error(
                                "可用空间不足：索引约 ${sourceSize / 1024 / 1024} MB，" +
                                    "还需预留 64 MB 余量",
                            )
                        }
                    }
                    val copied = copyModelFileToLocal(uri, "index")
                        ?: error("索引文件读取失败，请检查文件权限或剩余空间")
                    val expected = if (model.version == "v1") 256 else 768
                    try {
                        val info = FaissIvfIndex.validate(copied.absolutePath, expected)
                        AppLogger.info(
                            "IndexBind",
                            "索引校验通过 dim=${info.dimension} nlist=${info.nlist}",
                        )
                    } catch (throwable: Throwable) {
                        copied.delete()
                        throw throwable
                    }
                    copied.absolutePath
                }
            }
            result.onSuccess { localPath ->
                val previous = model.indexUri
                val updated = _state.value.models.map {
                    if (it.id == modelId) it.copy(indexUri = localPath) else it
                }
                preferences.saveModels(updated)
                _state.update { it.copy(models = updated) }
                if (!previous.isNullOrBlank() && previous != localPath) {
                    runCatching { File(previous).delete() }
                }
                _events.tryEmit(UiEvent.Toast("✅ 特征索引已绑定"))
            }.onFailure { throwable ->
                AppLogger.error("IndexBind", throwable)
                _events.tryEmit(
                    UiEvent.Toast(
                        throwable.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "索引绑定失败",
                    ),
                )
            }
        }
    }

    fun unbindIndex(modelId: String) {
        val model = _state.value.models.firstOrNull { it.id == modelId } ?: return
        val previous = model.indexUri
        val updated = _state.value.models.map {
            if (it.id == modelId) it.copy(indexUri = null) else it
        }
        preferences.saveModels(updated)
        _state.update { it.copy(models = updated) }
        if (!previous.isNullOrBlank()) {
            runCatching { File(previous).delete() }
        }
        _events.tryEmit(UiEvent.Toast("已解绑特征索引"))
    }

    private fun renameModel(id: String, rawName: String) {
        val name = rawName.trim()
        if (name.isBlank()) {
            emit("模型名称不能为空")
            return
        }
        if (_state.value.models.none { it.id == id }) return

        val updated = _state.value.models.map {
            if (it.id == id) it.copy(name = name.take(64)) else it
        }
        preferences.saveModels(updated)
        _state.update { it.copy(models = updated) }
        emit("模型已重命名为「${name.take(64)}」")
    }

    private fun deleteModel(id: String) {
        val current = _state.value
        val target = current.models.firstOrNull { it.id == id } ?: return
        val activeHistory = current.history.firstOrNull { it.id == activeInferenceHistoryId }
        if (activeHistory?.modelName == target.name) {
            inferenceJob?.cancel()
            inferenceJob = null
            activeInferenceHistoryId = null
            _state.update { it.copy(inferenceState = null) }
        }
        target.onnxUri?.let { path -> engine.forgetModel(path) }
        val remaining = current.models.filterNot { it.id == id }
        val selectedId = if (current.selectedModelId == id) {
            remaining.firstOrNull()?.id.orEmpty()
        } else {
            current.selectedModelId
        }
        preferences.saveModels(remaining)
        preferences.selectedModelId = selectedId
        _state.update {
            it.copy(
                models = remaining,
                selectedModelId = selectedId,
            )
        }

        // Only delete files the app copied into its private model directory.
        val modelDir = File(getApplication<Application>().filesDir, "models")
            .absolutePath + File.separator
        val onnxPath = target.onnxUri?.takeIf { it.startsWith(modelDir) }
        val indexPath = target.indexUri?.takeIf { it.startsWith(modelDir) }
        if (onnxPath != null || indexPath != null) {
            viewModelScope.launch(Dispatchers.IO) {
                val removed = deleteModelFiles(onnxPath, indexPath)
                AppLogger.info("ModelDelete", "已删除模型文件 $removed 个: ${target.name}")
            }
        }
        emit("已删除模型「${target.name}」")
    }

    private fun persistHistory() {
        preferences.saveHistory(_state.value.history)
    }

    private fun updateSettings(transform: (AdvancedSettings) -> AdvancedSettings) {
        val updated = transform(_state.value.settings)
        preferences.saveSettings(updated)
        _state.update { it.copy(settings = updated) }
    }

    private fun resetAdvancedSettings() {
        val updated = _state.value.settings.resetToDefaults()
        preferences.saveSettings(updated)
        _state.update { it.copy(settings = updated) }
        _events.tryEmit(UiEvent.Toast("已恢复默认参数"))
    }

    private fun clearBackground() {
        releaseReadPermission(_state.value.backgroundImageUri)
        preferences.backgroundUri = null
        _state.update { it.copy(backgroundImageUri = null) }
        emit("已恢复默认背景")
    }

    private fun releaseReadPermission(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        runCatching {
            getApplication<Application>().contentResolver.releasePersistableUriPermission(
                Uri.parse(uriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    private fun updateHistory(id: String, transform: (HistoryItem) -> HistoryItem) {
        _state.update { current ->
            current.copy(
                history = current.history.map { item ->
                    if (item.id == id) transform(item) else item
                },
            )
        }
    }

    private fun emit(message: String) {
        _events.tryEmit(UiEvent.Snackbar(message))
    }

    private fun persistReadPermission(uri: Uri) {
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    private fun queryFileDetails(uri: Uri): Pair<String, Long?>? {
        val resolver = getApplication<Application>().contentResolver
        return runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    cursor.getLong(sizeIndex)
                } else {
                    null
                }
                name?.let { it to size }
            }
        }.getOrNull()
    }

    override fun onCleared() {
        inferenceJob?.cancel()
        stopPlayback()
        preModelDownloadJob?.cancel()
        persistHistory()
        engine.close()
        super.onCleared()
    }

    companion object {
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun factory(engine: RvcEngine): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    ?: error("Application is required")
                MainViewModel(application, engine)
            }
        }
    }
}