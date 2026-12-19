package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.OutputFormat
import com.yueqianxinxu.mobilervc.domain.clampPitch
import com.yueqianxinxu.mobilervc.domain.modelExtension
import com.yueqianxinxu.mobilervc.domain.modelNameFromFile
import com.yueqianxinxu.mobilervc.domain.outputFileName
import com.yueqianxinxu.mobilervc.domain.parseSampleRate
import com.yueqianxinxu.mobilervc.domain.pitchFromSliderFraction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatUtilsTest {
    @Test
    fun clampPitch_limitsToMinusTwentyFourAndPlusTwentyFour() {
        assertEquals(-24, clampPitch(-99))
        assertEquals(24, clampPitch(99))
        assertEquals(-24, clampPitch(-24))
        assertEquals(24, clampPitch(24))
        assertEquals(3, clampPitch(3))
    }

    @Test
    fun sliderFraction_mapsFullTrackToMinusTwentyFourAndPlusTwentyFour() {
        assertEquals(-24, pitchFromSliderFraction(0f))
        assertEquals(-12, pitchFromSliderFraction(0.25f))
        assertEquals(0, pitchFromSliderFraction(0.5f))
        assertEquals(12, pitchFromSliderFraction(0.75f))
        assertEquals(24, pitchFromSliderFraction(1f))
        assertEquals(-24, pitchFromSliderFraction(-0.5f))
        assertEquals(24, pitchFromSliderFraction(1.5f))
    }

    @Test
    fun sampleRateLabels_parseToHz() {
        assertEquals(48_000, parseSampleRate("48kHz"))
        assertEquals(40_000, parseSampleRate("40kHz"))
        assertEquals(44_100, parseSampleRate("44100Hz"))
        assertEquals(48_000, parseSampleRate("not-a-rate"))
    }

    @Test
    fun outputFileName_replacesExtensionAndUsesSelectedFormat() {
        assertEquals("demo_rvc.m4a", outputFileName("demo.wav", OutputFormat.M4A))
        assertEquals("no_ext_rvc.flac", outputFileName("no_ext", OutputFormat.FLAC))
    }

    @Test
    fun modelNameFromFile_stripsExtensionAndFallsBack() {
        assertEquals("布洛妮娅", modelNameFromFile("布洛妮娅.onnx"))
        assertEquals("未命名模型", modelNameFromFile(" .onnx "))
    }

    @Test
    fun modelExtension_isCaseInsensitive() {
        assertEquals("onnx", modelExtension("Voice.ONNX"))
        assertEquals("index", modelExtension("Voice.index"))
        assertNull(modelExtension("cover.png"))
    }
}