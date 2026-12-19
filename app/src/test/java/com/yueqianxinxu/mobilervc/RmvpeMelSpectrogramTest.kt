package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.audio.RmvpeMelSpectrogram
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RmvpeMelSpectrogramTest {
    @Test
    fun oneSecondSine_producesFinite128BinLogMel() {
        val samples = FloatArray(16_000) { index ->
            sin(2.0 * PI * 440.0 * index / 16_000.0).toFloat() * 0.5f
        }
        val mel = RmvpeMelSpectrogram().compute(samples)
        assertEquals(128, mel.melBins)
        assertTrue(mel.frames > 0)
        assertEquals(128 * mel.frames, mel.values.size)
        assertTrue(mel.values.all { it.isFinite() })
    }
}