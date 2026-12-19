package com.yueqianxinxu.mobilervc.data

import android.content.Context
import com.yueqianxinxu.mobilervc.domain.AdvancedSettings
import com.yueqianxinxu.mobilervc.domain.CpuBackend
import com.yueqianxinxu.mobilervc.domain.HistoryItem
import com.yueqianxinxu.mobilervc.domain.OutputFormat
import com.yueqianxinxu.mobilervc.domain.RvcModel
import com.yueqianxinxu.mobilervc.domain.clampPitch

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadModels(): List<RvcModel> {
        val raw = prefs.getString(KEY_MODELS, null) ?: return emptyList()
        return ModelCodec.decode(raw)
    }

    fun saveModels(models: List<RvcModel>) {
        prefs.edit().putString(KEY_MODELS, ModelCodec.encode(models)).apply()
    }

    fun loadHistory(): List<HistoryItem> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return HistoryCodec.decode(raw)
    }

    fun saveHistory(history: List<HistoryItem>) {
        prefs.edit().putString(KEY_HISTORY, HistoryCodec.encode(history)).apply()
    }

    fun loadSettings(): AdvancedSettings {
        return AdvancedSettings(
            pitchAlgorithm = "rmvpe",
            indexRate = prefs.getFloat(KEY_INDEX_RATE, 0.75f).coerceIn(0f, 1f),
            protect = prefs.getFloat(KEY_PROTECT, 0.33f).coerceIn(0f, 0.5f),
            medianFilterRadius = prefs.getInt(KEY_MEDIAN_FILTER_RADIUS, 3).coerceIn(0, 7),
            envelopeRatio = prefs.getFloat(KEY_ENVELOPE_RATIO, 0.25f).coerceIn(0f, 1f),
            postResampleRate = prefs.getInt(KEY_POST_RESAMPLE_RATE, 0).coerceAtLeast(0),
            silenceThresholdDb = prefs.getInt(KEY_SILENCE_THRESHOLD_DB, -65)
                .coerceIn(-80, -30),
            cpuBackend = runCatching {
                CpuBackend.valueOf(prefs.getString(KEY_CPU_BACKEND, CpuBackend.DEFAULT.name)!!)
            }.getOrDefault(CpuBackend.DEFAULT),
            intraOpThreads = prefs.getInt(KEY_INTRA_OP_THREADS, 0).coerceIn(0, 8),
            fastIndexRetrieval = prefs.getBoolean(KEY_FAST_INDEX_RETRIEVAL, false),
            cacheMainSession = prefs.getBoolean(KEY_CACHE_MAIN_SESSION, false),
            longContext = prefs.getBoolean(KEY_LONG_CONTEXT, false),
        )
    }

    fun saveSettings(settings: AdvancedSettings) {
        prefs.edit()
            .putString(KEY_ALGORITHM, "rmvpe")
            .putFloat(KEY_INDEX_RATE, settings.indexRate.coerceIn(0f, 1f))
            .putFloat(KEY_PROTECT, settings.protect.coerceIn(0f, 0.5f))
            .putInt(KEY_MEDIAN_FILTER_RADIUS, settings.medianFilterRadius.coerceIn(0, 7))
            .putFloat(KEY_ENVELOPE_RATIO, settings.envelopeRatio.coerceIn(0f, 1f))
            .putInt(KEY_POST_RESAMPLE_RATE, settings.postResampleRate.coerceAtLeast(0))
            .putInt(KEY_SILENCE_THRESHOLD_DB, settings.silenceThresholdDb.coerceIn(-80, -30))
            .putString(KEY_CPU_BACKEND, settings.cpuBackend.name)
            .putInt(KEY_INTRA_OP_THREADS, settings.intraOpThreads.coerceIn(0, 8))
            .putBoolean(KEY_FAST_INDEX_RETRIEVAL, settings.fastIndexRetrieval)
            .putBoolean(KEY_CACHE_MAIN_SESSION, settings.cacheMainSession)
            .putBoolean(KEY_LONG_CONTEXT, settings.longContext)
            .apply()
    }

    var selectedModelId: String
        get() = prefs.getString(KEY_SELECTED_MODEL, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_SELECTED_MODEL, value).apply()
        }

    var outputFormat: OutputFormat
        get() = runCatching {
            OutputFormat.valueOf(
                prefs.getString(KEY_OUTPUT_FORMAT, OutputFormat.M4A.name) ?: OutputFormat.M4A.name,
            )
        }.getOrDefault(OutputFormat.M4A)
        set(value) {
            prefs.edit().putString(KEY_OUTPUT_FORMAT, value.name).apply()
        }

    var pitch: Int
        get() = clampPitch(prefs.getInt(KEY_PITCH, 0))
        set(value) {
            prefs.edit().putInt(KEY_PITCH, clampPitch(value)).apply()
        }

    var backgroundUri: String?
        get() = prefs.getString(KEY_BACKGROUND_URI, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_BACKGROUND_URI) else putString(KEY_BACKGROUND_URI, value)
            }.apply()
        }

    var disclaimerVersion: Int
        get() = prefs.getInt(KEY_DISCLAIMER_VERSION, 0)
        set(value) {
            prefs.edit().putInt(KEY_DISCLAIMER_VERSION, value).apply()
        }

    companion object {
        const val PREFS_NAME = "mobilervc_prefs"

        private const val KEY_MODELS = "models_json"
        private const val KEY_HISTORY = "history_json"
        private const val KEY_SELECTED_MODEL = "selected_model_id"
        private const val KEY_OUTPUT_FORMAT = "output_format"
        private const val KEY_PITCH = "pitch_semitones"
        private const val KEY_ALGORITHM = "pitch_algorithm"
        private const val KEY_INDEX_RATE = "index_rate"
        private const val KEY_PROTECT = "protect"
        private const val KEY_MEDIAN_FILTER_RADIUS = "median_filter_radius"
        private const val KEY_ENVELOPE_RATIO = "envelope_ratio"
        private const val KEY_POST_RESAMPLE_RATE = "post_resample_rate"
        private const val KEY_SILENCE_THRESHOLD_DB = "silence_threshold_db"
        private const val KEY_CPU_BACKEND = "cpu_backend"
        private const val KEY_INTRA_OP_THREADS = "intra_op_threads"
        private const val KEY_FAST_INDEX_RETRIEVAL = "fast_index_retrieval"
        private const val KEY_CACHE_MAIN_SESSION = "cache_main_session"
        private const val KEY_LONG_CONTEXT = "long_context"
        private const val KEY_BACKGROUND_URI = "background_uri"
        private const val KEY_DISCLAIMER_VERSION = "disclaimer_version"
    }
}