package com.yueqianxinxu.mobilervc.domain

import java.util.Locale
import kotlin.math.roundToInt

fun clampPitch(value: Int): Int = value.coerceIn(-24, 24)

fun pitchFromSliderFraction(fraction: Float): Int =
    (fraction.coerceIn(0f, 1f) * 48f).roundToInt() - 24

fun outputFileName(inputName: String, format: OutputFormat): String {
    val base = inputName.substringBeforeLast('.', inputName).trim().ifBlank { "rvc_output" }
    return "${base}_rvc.${format.extension}"
}

fun modelNameFromFile(fileName: String): String =
    fileName.substringBeforeLast('.', fileName).trim().ifBlank { "未命名模型" }.take(64)

fun modelExtension(fileName: String): String? =
    fileName.substringAfterLast('.', "")
        .lowercase(Locale.ROOT)
        .takeIf { it == "onnx" || it == "index" }

fun parseSampleRate(label: String): Int {
    val normalized = label.trim().lowercase(Locale.ROOT)
    val value = normalized.substringBefore("khz").substringBefore("hz").trim().toDoubleOrNull()
        ?: return 48_000
    val hz = if (normalized.endsWith("khz")) value * 1000.0 else value
    return hz.roundToInt().takeIf { it in 8_000..192_000 } ?: 48_000
}

fun formatFileSize(bytes: Long?): String? {
    if (bytes == null || bytes <= 0L) return null
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}