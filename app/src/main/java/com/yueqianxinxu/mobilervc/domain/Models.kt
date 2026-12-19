package com.yueqianxinxu.mobilervc.domain

enum class Screen {
    HOME,
    HISTORY,
    SETTINGS,
    LOGS,
}

enum class OutputFormat(
    val extension: String,
    val label: String,
    val hint: String,
) {
    M4A("m4a", "M4A", "AAC · 便携与音质平衡"),
    MP3("mp3", "MP3", "兼容性最好 · 体积小"),
    WAV("wav", "WAV", "无损 · 体积最大"),
    FLAC("flac", "FLAC", "无损压缩 · 体积适中"),
}

enum class RvcModelSource {
    BUILT_IN,
    IMPORTED,
}

data class RvcModel(
    val id: String,
    val name: String,
    val version: String,
    val sampleRate: String,
    val algorithm: String,
    val source: RvcModelSource,
    val onnxUri: String? = null,
    val indexUri: String? = null,
    val modelSignature: ModelSignature? = null,
    /**
     * Resolved main-model slice length in 100 fps frames. Filled at import time
     * when the phone shape is static, or once by the zero-tensor probe on the
     * first conversion of a dynamic-shape model.
     */
    val inferredT: Int? = null,
    /** Last time the user selected this model (epoch millis); 0 = never recorded. */
    val lastUsedAt: Long = 0L,
) {
    val shortName: String
        get() = name.trim().take(1).ifBlank { "M" }

    val sourceLabel: String
        get() = if (source == RvcModelSource.BUILT_IN) "内置" else "本地导入"
}

enum class ConversionStatus {
    CONVERTING,
    COMPLETED,
    FAILED,
    CANCELLED,
}

data class HistoryItem(
    val id: String,
    val fileName: String,
    val modelName: String,
    val format: OutputFormat,
    val createdAtLabel: String,
    val status: ConversionStatus,
    val progress: Float,
    val stage: String,
    val isPlaying: Boolean = false,
    val playbackProgress: Float = 0f,
    val isSaved: Boolean = false,
    val outputPath: String? = null,
)

const val DEFAULT_INDEX_RATE = 0.75f
const val DEFAULT_PROTECT = 0.33f
const val DEFAULT_MEDIAN_FILTER_RADIUS = 3
const val DEFAULT_ENVELOPE_RATIO = 0.25f
const val DEFAULT_POST_RESAMPLE_RATE = 0
const val DEFAULT_SILENCE_THRESHOLD_DB = -65
const val MIN_SILENCE_THRESHOLD_DB = -80
const val MAX_SILENCE_THRESHOLD_DB = -30
const val DEFAULT_INTRA_OP_THREADS = 0

enum class CpuBackend {
    DEFAULT,
    XNNPACK,
}

data class AdvancedSettings(
    val pitchAlgorithm: String = "rmvpe",
    val indexRate: Float = DEFAULT_INDEX_RATE,
    val protect: Float = DEFAULT_PROTECT,
    val medianFilterRadius: Int = DEFAULT_MEDIAN_FILTER_RADIUS,
    val envelopeRatio: Float = DEFAULT_ENVELOPE_RATIO,
    val postResampleRate: Int = DEFAULT_POST_RESAMPLE_RATE,
    val silenceThresholdDb: Int = DEFAULT_SILENCE_THRESHOLD_DB,
    val cpuBackend: CpuBackend = CpuBackend.DEFAULT,
    val intraOpThreads: Int = DEFAULT_INTRA_OP_THREADS,
    val fastIndexRetrieval: Boolean = false,
    val cacheMainSession: Boolean = false,
    val longContext: Boolean = false,
) {
    val algorithmLabel: String
        get() = when (pitchAlgorithm) {
            "harvest" -> "Harvest"
            "pm" -> "PM"
            "crepe" -> "CREPE"
            else -> "RMVPE"
        }

    /** Restores the tuned defaults while keeping unrelated preferences. */
    fun resetToDefaults(): AdvancedSettings = copy(
        indexRate = DEFAULT_INDEX_RATE,
        protect = DEFAULT_PROTECT,
        medianFilterRadius = DEFAULT_MEDIAN_FILTER_RADIUS,
        envelopeRatio = DEFAULT_ENVELOPE_RATIO,
        postResampleRate = DEFAULT_POST_RESAMPLE_RATE,
        silenceThresholdDb = DEFAULT_SILENCE_THRESHOLD_DB,
        cpuBackend = CpuBackend.DEFAULT,
        intraOpThreads = DEFAULT_INTRA_OP_THREADS,
        fastIndexRetrieval = false,
        cacheMainSession = false,
        longContext = false,
    )

    companion object {
        val PITCH_ALGORITHMS = listOf("rmvpe", "harvest", "pm", "crepe")
    }
}

data class PickedAudio(
    val uri: String,
    val displayName: String,
    val sizeLabel: String? = null,
)

data class UiState(
    val screen: Screen = Screen.HOME,
    val models: List<RvcModel> = emptyList(),
    val selectedModelId: String = "",
    val pickedAudio: PickedAudio? = null,
    val pitchSemitones: Int = 0,
    val outputFormat: OutputFormat = OutputFormat.M4A,
    val history: List<HistoryItem> = emptyList(),
    val settings: AdvancedSettings = AdvancedSettings(),
    val backgroundImageUri: String? = null,
    val inferenceState: InferenceState? = null,
    val preModelState: PreModelState = PreModelState(),
    val disclaimerAccepted: Boolean = true,
) {
    val selectedModel: RvcModel?
        get() = models.firstOrNull { it.id == selectedModelId } ?: models.firstOrNull()

    val completedCount: Int
        get() = history.count { it.status == ConversionStatus.COMPLETED }

    val isInferencing: Boolean
        get() = inferenceState?.isRunning == true

    val canStartConversion: Boolean
        get() = pickedAudio != null && selectedModel != null && !isInferencing
}

sealed interface UiAction {
    data class Navigate(val screen: Screen) : UiAction
    data class SelectModel(val modelId: String) : UiAction
    data class SetPitch(val value: Int) : UiAction
    data object IncrementPitch : UiAction
    data object DecrementPitch : UiAction
    data class SetFormat(val format: OutputFormat) : UiAction
    data object StartConversion : UiAction
    data class DeleteHistory(val id: String) : UiAction
    data class TogglePlay(val id: String) : UiAction
    data class SeekPlayback(val id: String, val fraction: Float) : UiAction
    data class SaveHistory(val id: String) : UiAction
    data class RenameModel(val id: String, val name: String) : UiAction
    data class DeleteModel(val id: String) : UiAction
    data class SetIndexRate(val value: Float) : UiAction
    data class SetProtect(val value: Float) : UiAction
    data class SetMedianFilterRadius(val value: Int) : UiAction
    data class SetEnvelopeRatio(val value: Float) : UiAction
    data class SetPostResampleRate(val value: Int) : UiAction
    data class SetSilenceThreshold(val db: Int) : UiAction
    data class SetCpuBackend(val backend: CpuBackend) : UiAction
    data class SetIntraOpThreads(val threads: Int) : UiAction
    data class SetFastIndexRetrieval(val enabled: Boolean) : UiAction
    data class SetCacheMainSession(val enabled: Boolean) : UiAction
    data class SetLongContext(val enabled: Boolean) : UiAction
    data object ResetAdvancedSettings : UiAction
    data object DownloadPreModels : UiAction
    data object ClearBackground : UiAction
}

sealed interface UiEvent {
    data class Snackbar(val message: String) : UiEvent
    data class Toast(val message: String) : UiEvent
    data class RequestStoragePermission(val historyId: String) : UiEvent
}