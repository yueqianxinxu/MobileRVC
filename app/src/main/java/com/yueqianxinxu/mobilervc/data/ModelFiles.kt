package com.yueqianxinxu.mobilervc.data

import java.io.File

/** Deletes a model's private ONNX and index copies; returns how many were removed. */
fun deleteModelFiles(onnxPath: String?, indexPath: String?): Int {
    var deleted = 0
    listOf(onnxPath, indexPath).forEach { path ->
        if (path.isNullOrBlank()) return@forEach
        val file = File(path)
        if (file.isFile && runCatching { file.delete() }.getOrDefault(false)) {
            deleted++
        }
    }
    return deleted
}