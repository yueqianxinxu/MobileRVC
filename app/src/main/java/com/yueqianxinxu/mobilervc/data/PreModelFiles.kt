package com.yueqianxinxu.mobilervc.data

import java.util.Locale

enum class PreModelKind {
    HUBERT,
    RMVPE,
}

const val MIN_PRE_MODEL_BYTES = 50L * 1024L * 1024L

fun classifyPreModel(fileName: String): PreModelKind? {
    val lower = fileName.lowercase(Locale.ROOT)
    if (!lower.endsWith(".onnx")) return null
    return when {
        lower.contains("hubert") -> PreModelKind.HUBERT
        lower.contains("rmvpe") -> PreModelKind.RMVPE
        else -> null
    }
}

/** ONNX ModelProto starts with field 1 (ir_version, varint): first byte 0x08. */
fun hasOnnxHeader(firstByte: Int, sizeBytes: Long): Boolean =
    firstByte == 0x08 && sizeBytes >= MIN_PRE_MODEL_BYTES

data class PreModelImportReport(
    val imported: List<PreModelKind>,
    val skipped: List<String>,
    val failed: List<String>,
)