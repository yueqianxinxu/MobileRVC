package com.yueqianxinxu.mobilervc.logging

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLogLevel {
    ERROR,
    WARNING,
    INFO,
}

data class AppLogEntry(
    val id: Long,
    val timestamp: Long,
    val level: AppLogLevel,
    val message: String,
    val stackTrace: String? = null,
) {
    fun formatForCopy(): String {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(timestamp))
        return buildString {
            append("[$time][${level.name}] $message")
            if (!stackTrace.isNullOrBlank()) {
                append('\n')
                append(stackTrace)
            }
        }
    }
}

/**
 * In-app logger with two channels:
 *  - errors/warnings feed the exception panel
 *  - [info] feeds the diagnostics tab (parameter passthrough, retrieval and
 *    per-chunk pitch metrics), so users can inspect behaviour on-device.
 */
object AppLogger {
    private const val TAG = "AppLogger"
    private const val PERF_TAG = "AppLogger.Perf"
    private const val MAX_ENTRIES = 1000
    private const val MAX_STACK_TRACE_CHARS = 8_000
    private val nextId = AtomicLong(1L)
    private val _entries = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val entries: StateFlow<List<AppLogEntry>> = _entries.asStateFlow()

    fun error(context: String, throwable: Throwable) {
        val detail = buildString {
            append('[')
            append(context)
            append("] ")
            append(throwable::class.java.simpleName)
            append(": ")
            append(throwable.localizedMessage ?: throwable.message ?: "未知异常")
        }
        Log.e(TAG, detail, throwable)
        append(
            AppLogLevel.ERROR,
            detail,
            throwable.stackTraceToString().take(MAX_STACK_TRACE_CHARS),
        )
    }

    fun error(context: String, message: String) {
        val detail = "[$context] $message"
        Log.e(TAG, detail)
        append(AppLogLevel.ERROR, detail, null)
    }

    fun warning(context: String, message: String) {
        val detail = "[$context] $message"
        Log.w(TAG, detail)
        append(AppLogLevel.WARNING, detail, null)
    }

    /** Diagnostics shown in the "诊断" tab; never treated as an error. */
    fun info(context: String, message: String) {
        val detail = "[$context] $message"
        Log.i(TAG, detail)
        append(AppLogLevel.INFO, detail, null)
    }

    /** Performance metrics go to Logcat only. */
    fun logPerformance(message: String) {
        Log.i(PERF_TAG, message)
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun formatForCopy(entries: List<AppLogEntry> = _entries.value): String =
        entries.joinToString(separator = "\n\n") { it.formatForCopy() }

    private fun append(level: AppLogLevel, message: String, stackTrace: String?) {
        val entry = AppLogEntry(
            id = nextId.getAndIncrement(),
            timestamp = System.currentTimeMillis(),
            level = level,
            message = message,
            stackTrace = stackTrace,
        )
        synchronized(this) {
            _entries.value = (_entries.value + entry).takeLast(MAX_ENTRIES)
        }
    }
}