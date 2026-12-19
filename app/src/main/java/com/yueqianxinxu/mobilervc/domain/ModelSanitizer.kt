package com.yueqianxinxu.mobilervc.domain

import java.io.File

/**
 * Drops backup-restored demo entries and imported models whose private file
 * disappeared. The app no longer falls back to MockData, so an all-invalid
 * list becomes empty and the user must import a real model.
 */
object ModelSanitizer {
    private val mockNameFragments = listOf("星野", "沉川", "白榆")

    fun sanitize(
        models: List<RvcModel>,
        fileExists: (String) -> Boolean = { File(it).isFile },
    ): List<RvcModel> {
        return models.filter { model ->
            if (model.source == RvcModelSource.BUILT_IN) return@filter false
            if (model.id.startsWith("builtin_")) return@filter false
            if (mockNameFragments.any { fragment -> model.name.contains(fragment) }) {
                return@filter false
            }
            val path = model.onnxUri
            !path.isNullOrBlank() && fileExists(path)
        }
    }

    /** Clears index paths whose file was deleted or belongs to an old SAF URI. */
    fun sanitizeIndexes(
        models: List<RvcModel>,
        fileExists: (String) -> Boolean = { File(it).isFile },
    ): List<RvcModel> = models.map { model ->
        val path = model.indexUri
        if (!path.isNullOrBlank() && !fileExists(path)) {
            model.copy(indexUri = null)
        } else {
            model
        }
    }
}