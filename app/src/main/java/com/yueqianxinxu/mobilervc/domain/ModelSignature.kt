package com.yueqianxinxu.mobilervc.domain

data class ModelTensorSignature(
    val name: String,
    val shape: List<Long>,
    val type: String,
)

data class ModelSignature(
    val version: String,
    val inputs: List<ModelTensorSignature>,
) {
    val nodeCount: Int
        get() = inputs.size

    fun input(name: String): ModelTensorSignature? =
        inputs.firstOrNull { it.name.equals(name, ignoreCase = true) }
}

data class PreModelState(
    val hubertReady: Boolean = false,
    val rmvpeReady: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val message: String? = null,
) {
    val ready: Boolean
        get() = hubertReady && rmvpeReady
}