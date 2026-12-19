package com.yueqianxinxu.mobilervc.domain

/**
 * Single source of truth for progress-stage wording. This app performs pure
 * RVC conversion and has no source-separation stage.
 */
object InferenceStageText {
    fun title(state: InferenceState): String = when (state) {
        InferenceState.Preparing -> "正在解码与重采样音频..."
        is InferenceState.Analyzing -> "正在分析模型特征..."
        is InferenceState.Extracting -> "正在提取 HuBERT 特征与 RMVPE 音高..."
        is InferenceState.Inferencing -> "主模型极速推理中..."
        is InferenceState.Encoding -> "正在编码与拼接音频文件..."
        is InferenceState.Success -> "转换完成"
        is InferenceState.Error -> "转换失败"
    }

    fun detail(state: InferenceState): String = when (state) {
        InferenceState.Preparing -> "解码源音频 · 16k / native 双重重采样"
        is InferenceState.Analyzing -> "首片探测主模型切片长度 · 结果将缓存复用"
        is InferenceState.Extracting -> "提取 HuBERT 内容特征 · RMVPE 音高"
        is InferenceState.Inferencing -> "已锁定切片长度 · 逐块生成音频"
        is InferenceState.Encoding -> "拼接 PCM · 写入 WAV / 编码输出"
        is InferenceState.Success -> state.message
        is InferenceState.Error -> state.message
    }

    fun historyStage(state: InferenceState): String = when (state) {
        is InferenceState.Success -> "已完成"
        is InferenceState.Error -> state.message
        else -> title(state)
    }
}