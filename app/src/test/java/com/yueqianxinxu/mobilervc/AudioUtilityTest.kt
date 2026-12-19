package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.audio.AudioResampler
import com.yueqianxinxu.mobilervc.audio.RmvpePitch
import com.yueqianxinxu.mobilervc.audio.WavWriter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioUtilityTest {
    @Test
    fun resampler_48kTo16k_preservesConstantSignalAndLength() {
        val input = FloatArray(48_000) { 0.25f }
        val output = AudioResampler.resample(input, sourceRate = 48_000, targetRate = 16_000)
        assertEquals(16_000, output.size)
        assertTrue(output.all { kotlin.math.abs(it - 0.25f) < 0.0001f })
    }

    @Test
    fun resampleToLength_returnsRequestedFrameCount() {
        val output = AudioResampler.resampleToLength(floatArrayOf(0f, 1f, 0f), 10)
        assertEquals(10, output.size)
        assertEquals(0f, output.first(), 0.0001f)
        assertEquals(0f, output.last(), 0.0001f)
    }

    @Test
    fun rmvpePitch_producesBinnedPitchAndHzPitchf() {
        val frames = 4
        val salience = FloatArray(frames * 360)
        for (frame in 0 until frames) {
            salience[frame * 360 + 240] = 1f
        }

        val result = RmvpePitch.decode(
            salience = salience,
            frames = frames,
            pitchShift = 0,
            medianFilterRadius = 0,
            targetFrames = frames,
        )

        assertTrue(result.pitch.all { it in 1..255 })
        assertTrue(result.pitchf.all { it > 0f })
        assertTrue(result.f0.all { it > 0f })
    }

    @Test
    fun rmvpePitch_lowConfidenceBecomesUnvoiced() {
        val result = RmvpePitch.decode(
            salience = FloatArray(360),
            frames = 1,
            pitchShift = 0,
            medianFilterRadius = 0,
            targetFrames = 1,
        )
        assertEquals(1, result.pitch[0])
        assertEquals(0f, result.pitchf[0], 0.0001f)
    }

    @Test
    fun wavWriter_writesValidHeader() {
        val file = File.createTempFile("mobilervc-test-", ".wav")
        try {
            val samples = FloatArray(100) { sin(2.0 * PI * it / 20.0).toFloat() }
            WavWriter.write(file, samples, sampleRate = 16_000)
            val bytes = file.readBytes()
            assertEquals(44 + samples.size * 2, bytes.size)
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
            val rate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
            assertEquals(16_000, rate)
        } finally {
            file.delete()
        }
    }
}