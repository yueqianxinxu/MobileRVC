package com.yueqianxinxu.mobilervc.domain

sealed class InferenceState {
    data object Preparing : InferenceState()
    data class Analyzing(val progress: Float) : InferenceState()
    data class Extracting(val progress: Float) : InferenceState()
    data class Inferencing(val progress: Float) : InferenceState()
    data class Encoding(val progress: Float) : InferenceState()
    data class Success(
        val outputPath: String,
        val message: String = outputPath,
    ) : InferenceState()
    data class Error(val message: String) : InferenceState()
}

val InferenceState.isRunning: Boolean
    get() = this is InferenceState.Preparing ||
        this is InferenceState.Analyzing ||
        this is InferenceState.Extracting ||
        this is InferenceState.Inferencing ||
        this is InferenceState.Encoding

val InferenceState.overallProgress: Float?
    get() = when (this) {
        InferenceState.Preparing -> 0f
        is InferenceState.Analyzing -> 0.02f + progress.coerceIn(0f, 1f) * 0.18f
        is InferenceState.Extracting -> 0.20f + progress.coerceIn(0f, 1f) * 0.30f
        is InferenceState.Inferencing -> 0.50f + progress.coerceIn(0f, 1f) * 0.40f
        is InferenceState.Encoding -> 0.90f + progress.coerceIn(0f, 1f) * 0.10f
        is InferenceState.Success -> 1f
        is InferenceState.Error -> null
    }