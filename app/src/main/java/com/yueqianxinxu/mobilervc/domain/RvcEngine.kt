package com.yueqianxinxu.mobilervc.domain

interface RvcEngine {
    suspend fun convert(
        params: RvcInferenceParams,
        onState: (InferenceState) -> Unit,
    )

    /** Drops process-wide caches associated with a deleted model file. */
    fun forgetModel(modelPath: String) = Unit

    /** Releases persistent sessions/caches when the ViewModel is destroyed. */
    fun close() = Unit
}