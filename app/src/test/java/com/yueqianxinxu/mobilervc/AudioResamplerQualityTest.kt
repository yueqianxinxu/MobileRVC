package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.audio.AudioResampler
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Quality contract for the model-input resampler. The previous implementation
 * was linear interpolation, which folds everything above the target Nyquist
 * back into the audible band: a 10 kHz tone came out at ~6 kHz with roughly
 * half amplitude.
 */
class AudioResamplerQualityTest {
    private fun sine(freq: Double, rate: Int, seconds: Double): FloatArray {
        val n = (rate * seconds).toInt()
        return FloatArray(n) { (sin(2.0 * PI * freq * it / rate)).toFloat() }
    }

    private fun rms(samples: FloatArray, from: Int = 0, to: Int = samples.size): Double {
        var sum = 0.0
        for (index in from until to) sum += samples[index].toDouble() * samples[index]
        return sqrt(sum / (to - from).coerceAtLeast(1))
    }

    @Test
    fun passesOneKilohertzFrom44kTo16k() {
        val input = sine(1_000.0, 44_100, 0.5)
        val output = AudioResampler.resample(input, sourceRate = 44_100, targetRate = 16_000)
        assertEquals(8_000, output.size)
        val edge = 400 // 25 ms
        val inRms = rms(input, edge, input.size - edge)
        val outRms = rms(output, edge, output.size - edge)
        assertEquals(inRms, outRms, inRms * 0.02)
    }

    @Test
    fun rejectsTenKilohertzAboveTheNewNyquist() {
        val input = sine(10_000.0, 44_100, 0.5)
        val output = AudioResampler.resample(input, sourceRate = 44_100, targetRate = 16_000)
        val edge = 400
        val inRms = rms(input, edge, input.size - edge)
        val outRms = rms(output, edge, output.size - edge)
        assertTrue(
            "10 kHz leaked through: in=$inRms out=$outRms",
            outRms < inRms * 0.02,
        )
    }

    @Test
    fun upsamplingPreservesOneKilohertz() {
        val input = sine(1_000.0, 16_000, 0.5)
        val output = AudioResampler.resample(input, sourceRate = 16_000, targetRate = 48_000)
        assertEquals(24_000, output.size)
        val edge = 400
        val inRms = rms(input, edge, input.size - edge)
        val outRms = rms(output, edge, output.size - edge)
        assertEquals(inRms, outRms, inRms * 0.02)
    }

    @Test
    fun constantSignalStaysFlatIncludingEdges() {
        val input = FloatArray(44_100) { 0.25f }
        val output = AudioResampler.resample(input, sourceRate = 44_100, targetRate = 16_000)
        val worst = output.maxOf { abs(it - 0.25f) }
        assertTrue("edge droop: worst=$worst", worst < 0.002f)
    }
}