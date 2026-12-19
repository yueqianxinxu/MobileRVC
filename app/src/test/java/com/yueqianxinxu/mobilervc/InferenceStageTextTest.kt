package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.InferenceStageText
import com.yueqianxinxu.mobilervc.domain.InferenceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class InferenceStageTextTest {
    @Test
    fun stagesUseOnlyRealRvcSteps() {
        assertEquals(
            "正在解码与重采样音频...",
            InferenceStageText.title(InferenceState.Preparing),
        )
        assertEquals(
            "正在分析模型特征...",
            InferenceStageText.title(InferenceState.Analyzing(0.5f)),
        )
        assertEquals(
            "正在提取 HuBERT 特征与 RMVPE 音高...",
            InferenceStageText.title(InferenceState.Extracting(0.5f)),
        )
        assertEquals(
            "主模型极速推理中...",
            InferenceStageText.title(InferenceState.Inferencing(0.5f)),
        )
        assertEquals(
            "正在编码与拼接音频文件...",
            InferenceStageText.title(InferenceState.Encoding(0.5f)),
        )
        assertEquals(
            "转换完成",
            InferenceStageText.title(InferenceState.Success("/tmp/out.wav")),
        )
        assertEquals(
            "转换失败",
            InferenceStageText.title(InferenceState.Error("boom")),
        )
    }

    @Test
    fun noFakeUvrOrVocalSeparationWordingRemains() {
        val texts = listOf(
            InferenceStageText.title(InferenceState.Preparing),
            InferenceStageText.title(InferenceState.Analyzing(0.2f)),
            InferenceStageText.title(InferenceState.Extracting(0.2f)),
            InferenceStageText.title(InferenceState.Inferencing(0.2f)),
            InferenceStageText.title(InferenceState.Encoding(0.2f)),
            InferenceStageText.detail(InferenceState.Preparing),
            InferenceStageText.detail(InferenceState.Analyzing(0.2f)),
            InferenceStageText.detail(InferenceState.Extracting(0.2f)),
            InferenceStageText.detail(InferenceState.Inferencing(0.2f)),
            InferenceStageText.detail(InferenceState.Encoding(0.2f)),
        )
        texts.forEach { text ->
            assertFalse(text.contains("分离人声"))
            assertFalse(text.contains("UVR", ignoreCase = true))
        }
    }

    @Test
    fun historyStageUsesTheSameRealTitles() {
        assertEquals(
            "正在分析模型特征...",
            InferenceStageText.historyStage(InferenceState.Analyzing(0.2f)),
        )
        assertEquals(
            "正在提取 HuBERT 特征与 RMVPE 音高...",
            InferenceStageText.historyStage(InferenceState.Extracting(0.2f)),
        )
        assertEquals(
            "主模型极速推理中...",
            InferenceStageText.historyStage(InferenceState.Inferencing(0.2f)),
        )
        assertEquals(
            "正在编码与拼接音频文件...",
            InferenceStageText.historyStage(InferenceState.Encoding(0.2f)),
        )
        assertEquals(
            "已完成",
            InferenceStageText.historyStage(InferenceState.Success("/tmp/out.wav")),
        )
    }

    @Test
    fun inferenceStageMentionsLockedFastPath() {
        assertEquals(
            "已锁定切片长度 · 逐块生成音频",
            InferenceStageText.detail(InferenceState.Inferencing(0.5f)),
        )
    }
}