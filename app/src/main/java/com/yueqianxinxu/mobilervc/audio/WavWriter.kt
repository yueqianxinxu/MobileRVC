package com.yueqianxinxu.mobilervc.audio

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

object WavWriter {
    fun write(file: File, samples: FloatArray, sampleRate: Int): File {
        require(sampleRate > 0) { "invalid sample rate" }
        file.parentFile?.mkdirs()
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }

        BufferedOutputStream(FileOutputStream(file)).use { output ->
            output.write(header.array())
            val chunk = ByteBuffer.allocate(8192 * 2).order(ByteOrder.LITTLE_ENDIAN)
            var index = 0
            while (index < samples.size) {
                chunk.clear()
                var written = 0
                while (written < 8192 && index < samples.size) {
                    val value = (samples[index].coerceIn(-1f, 1f) * 32767f).roundToInt()
                    chunk.putShort(value.toShort())
                    written++
                    index++
                }
                output.write(chunk.array(), 0, written * 2)
            }
        }
        return file
    }
}