package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.AdvancedSettings
import com.yueqianxinxu.mobilervc.domain.CpuBackend
import com.yueqianxinxu.mobilervc.domain.DEFAULT_ENVELOPE_RATIO
import com.yueqianxinxu.mobilervc.domain.DEFAULT_INDEX_RATE
import com.yueqianxinxu.mobilervc.domain.DEFAULT_MEDIAN_FILTER_RADIUS
import com.yueqianxinxu.mobilervc.domain.DEFAULT_POST_RESAMPLE_RATE
import com.yueqianxinxu.mobilervc.domain.DEFAULT_PROTECT
import com.yueqianxinxu.mobilervc.domain.DEFAULT_SILENCE_THRESHOLD_DB
import org.junit.Assert.assertEquals
import org.junit.Test

class AdvancedSettingsTest {
    @Test
    fun pitchAlgorithms_includeAllFourUiOptions() {
        assertEquals(
            listOf("rmvpe", "harvest", "pm", "crepe"),
            AdvancedSettings.PITCH_ALGORITHMS,
        )
    }

    @Test
    fun algorithmLabel_mapsNewOptionsForSettingsUi() {
        assertEquals("RMVPE", AdvancedSettings(pitchAlgorithm = "rmvpe").algorithmLabel)
        assertEquals("Harvest", AdvancedSettings(pitchAlgorithm = "harvest").algorithmLabel)
        assertEquals("PM", AdvancedSettings(pitchAlgorithm = "pm").algorithmLabel)
        assertEquals("CREPE", AdvancedSettings(pitchAlgorithm = "crepe").algorithmLabel)
    }

    @Test
    fun advancedSettings_haveRequestedDefaults() {
        val settings = AdvancedSettings()
        assertEquals("rmvpe", settings.pitchAlgorithm)
        assertEquals(0.75f, settings.indexRate, 0.0001f)
        assertEquals(0.33f, settings.protect, 0.0001f)
        assertEquals(3, settings.medianFilterRadius)
        assertEquals(0.25f, settings.envelopeRatio, 0.0001f)
        assertEquals(0, settings.postResampleRate)
        assertEquals(DEFAULT_SILENCE_THRESHOLD_DB, settings.silenceThresholdDb)
        assertEquals(CpuBackend.DEFAULT, settings.cpuBackend)
        assertEquals(0, settings.intraOpThreads)
        assertEquals(false, settings.fastIndexRetrieval)
        assertEquals(false, settings.cacheMainSession)
        assertEquals(false, settings.longContext)
    }

    @Test
    fun resetToDefaults_restoresEveryAdvancedParameter() {
        val tweaked = AdvancedSettings(
            indexRate = 1f,
            protect = 0.5f,
            medianFilterRadius = 7,
            envelopeRatio = 1f,
            postResampleRate = 48_000,
        )

        val reset = tweaked.resetToDefaults()

        assertEquals(0.75f, reset.indexRate, 0.0001f)
        assertEquals(0.33f, reset.protect, 0.0001f)
        assertEquals(3, reset.medianFilterRadius)
        assertEquals(0.25f, reset.envelopeRatio, 0.0001f)
        assertEquals(0, reset.postResampleRate)
        assertEquals(DEFAULT_SILENCE_THRESHOLD_DB, reset.silenceThresholdDb)
        assertEquals(CpuBackend.DEFAULT, reset.cpuBackend)
        assertEquals(0, reset.intraOpThreads)
        assertEquals(false, reset.fastIndexRetrieval)
        assertEquals(false, reset.cacheMainSession)
        assertEquals(false, reset.longContext)
        // Unrelated preferences are preserved.
        assertEquals("rmvpe", reset.pitchAlgorithm)
    }

    @Test
    fun defaultConstants_matchResetValues() {
        assertEquals(0.75f, DEFAULT_INDEX_RATE, 0.0001f)
        assertEquals(0.33f, DEFAULT_PROTECT, 0.0001f)
        assertEquals(3, DEFAULT_MEDIAN_FILTER_RADIUS)
        assertEquals(0.25f, DEFAULT_ENVELOPE_RATIO, 0.0001f)
        assertEquals(0, DEFAULT_POST_RESAMPLE_RATE)
    }
}