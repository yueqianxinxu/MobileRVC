package com.yueqianxinxu.mobilervc.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max

/**
 * Decodes arbitrary SAF/local audio to mono float PCM.
 * WAV is parsed directly; compressed formats go through MediaExtractor/MediaCodec.
 */
class AudioDecoder(context: Context) {
    private val appContext = context.applicationContext
    fun decode(path: String): DecodedAudio {
        if (isWav(path)) {
            return decodeWav(path)
        }
        return decodeWithMediaCodec(path)
    }

    private fun isWav(path: String): Boolean {
        return runCatching {
            openInput(path).use { input ->
                val header = ByteArray(12)
                val read = input.read(header)
                read == 12 &&
                    String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                    String(header, 8, 4, Charsets.US_ASCII) == "WAVE"
            }
        }.getOrDefault(false)
    }

    private fun decodeWav(path: String): DecodedAudio {
        openInput(path).use { raw ->
            DataInputStream(BufferedInputStream(raw)).use { input ->
                val header = ByteArray(12)
                input.readFully(header)
                require(String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                    String(header, 8, 4, Charsets.US_ASCII) == "WAVE") {
                    "不是有效的 WAV 文件"
                }

                var formatTag = 0
                var channels = 0
                var sampleRate = 0
                var bitsPerSample = 0
                var pcmData: ByteArray? = null

                while (true) {
                    val idBytes = ByteArray(4)
                    val read = input.read(idBytes)
                    if (read < 4) break
                    val id = String(idBytes, Charsets.US_ASCII)
                    val chunkSize = readLittleEndianInt(input)
                    if (chunkSize < 0) break

                    when (id) {
                        "fmt " -> {
                            val fmt = ByteArray(chunkSize)
                            input.readFully(fmt)
                            val buffer = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN)
                            formatTag = buffer.short.toInt() and 0xFFFF
                            channels = buffer.short.toInt() and 0xFFFF
                            sampleRate = buffer.int
                            buffer.int
                            buffer.short
                            bitsPerSample = buffer.short.toInt() and 0xFFFF
                            if (formatTag == 0xFFFE && fmt.size >= 40) {
                                buffer.position(24)
                                formatTag = buffer.short.toInt() and 0xFFFF
                            }
                            if (chunkSize % 2 != 0) skipFully(input, 1)
                        }

                        "data" -> {
                            pcmData = ByteArray(chunkSize)
                            input.readFully(pcmData)
                            if (chunkSize % 2 != 0) skipFully(input, 1)
                        }

                        else -> {
                            skipFully(input, chunkSize + if (chunkSize % 2 != 0) 1 else 0)
                        }
                    }
                    if (pcmData != null && formatTag != 0 && sampleRate > 0) break
                }

                val data = pcmData ?: error("WAV 缺少 data chunk")
                require(formatTag == 1 || formatTag == 3) { "不支持的 WAV 编码格式: $formatTag" }
                require(channels > 0 && sampleRate > 0 && bitsPerSample > 0) { "WAV 格式信息无效" }

                val samples = wavToMonoFloat(data, formatTag, channels, bitsPerSample)
                return DecodedAudio(
                    samples = samples,
                    sampleRate = sampleRate,
                    durationSeconds = samples.size.toDouble() / sampleRate.toDouble(),
                )
            }
        }
    }

    private fun wavToMonoFloat(
        data: ByteArray,
        formatTag: Int,
        channels: Int,
        bitsPerSample: Int,
    ): FloatArray {
        val builder = FloatArrayBuilder(max(16_384, data.size / 4))
        val buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)

        when {
            formatTag == 3 && bitsPerSample == 32 -> {
                val floats = buffer.asFloatBuffer()
                val totalSamples = floats.remaining()
                var index = 0
                while (index + channels <= totalSamples) {
                    var sum = 0f
                    repeat(channels) { sum += floats.get(index + it) }
                    builder.add(sum / channels)
                    index += channels
                }
            }

            formatTag == 1 && bitsPerSample == 16 -> {
                val shorts = buffer.asShortBuffer()
                val totalSamples = shorts.remaining()
                var index = 0
                while (index + channels <= totalSamples) {
                    var sum = 0f
                    repeat(channels) { sum += shorts.get(index + it) / 32768f }
                    builder.add(sum / channels)
                    index += channels
                }
            }

            formatTag == 1 && bitsPerSample == 24 -> {
                val bytesPerSample = 3
                val frameBytes = channels * bytesPerSample
                var offset = 0
                while (offset + frameBytes <= data.size) {
                    var sum = 0f
                    repeat(channels) { channel ->
                        val p = offset + channel * bytesPerSample
                        var value = (data[p].toInt() and 0xFF) or
                            ((data[p + 1].toInt() and 0xFF) shl 8) or
                            ((data[p + 2].toInt() and 0xFF) shl 16)
                        if (value and 0x800000 != 0) value = value or -0x1000000
                        sum += value / 8388608f
                    }
                    builder.add(sum / channels)
                    offset += frameBytes
                }
            }

            formatTag == 1 && bitsPerSample == 32 -> {
                val totalSamples = buffer.remaining() / 4
                var index = 0
                while (index + channels <= totalSamples) {
                    var sum = 0f
                    repeat(channels) { channel ->
                        val p = (index + channel) * 4
                        val value = buffer.getInt(p)
                        sum += value / 2147483648f
                    }
                    builder.add(sum / channels)
                    index += channels
                }
            }

            formatTag == 1 && bitsPerSample == 8 -> {
                val totalSamples = buffer.remaining()
                var index = 0
                while (index + channels <= totalSamples) {
                    var sum = 0f
                    repeat(channels) { channel ->
                        val value = (buffer.get(index + channel).toInt() and 0xFF) - 128
                        sum += value / 128f
                    }
                    builder.add(sum / channels)
                    index += channels
                }
            }

            else -> error("暂不支持的 WAV 位深: $bitsPerSample")
        }

        return builder.toFloatArray()
    }

    private fun decodeWithMediaCodec(path: String): DecodedAudio {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            if (path.startsWith("content://")) {
                extractor.setDataSource(appContext, Uri.parse(path), null)
            } else {
                extractor.setDataSource(path)
            }

            var trackIndex = -1
            var format: MediaFormat? = null
            for (index in 0 until extractor.trackCount) {
                val candidate = extractor.getTrackFormat(index)
                val mime = candidate.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = index
                    format = candidate
                    break
                }
            }
            require(trackIndex >= 0 && format != null) { "文件中没有可解码的音轨" }
            extractor.selectTrack(trackIndex)

            val mime = format.getString(MediaFormat.KEY_MIME)
                ?: error("音轨缺少 MIME")
            val inputSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val inputChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(format, null, null, 0)
            decoder.start()

            var sampleRate = inputSampleRate
            var channels = inputChannels
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
            val builder = FloatArrayBuilder()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inputIndex = decoder.dequeueInputBuffer(10_000L)
                    if (inputIndex >= 0) {
                        val inputBuffer = decoder.getInputBuffer(inputIndex)
                            ?: error("MediaCodec input buffer is null")
                        inputBuffer.clear()
                        val size = extractor.readSampleData(inputBuffer, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(
                                inputIndex,
                                0,
                                size,
                                extractor.sampleTime,
                                0,
                            )
                            extractor.advance()
                        }
                    }
                }

                when (val outputIndex = decoder.dequeueOutputBuffer(info, 10_000L)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outputFormat = decoder.outputFormat
                        sampleRate = outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }

                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit

                    else -> {
                        if (outputIndex >= 0) {
                            if (info.size > 0) {
                                val outputBuffer = decoder.getOutputBuffer(outputIndex)
                                if (outputBuffer != null) {
                                    outputBuffer.position(info.offset)
                                    outputBuffer.limit(info.offset + info.size)
                                    appendDecodedPcm(
                                        outputBuffer,
                                        pcmEncoding,
                                        channels,
                                        builder,
                                    )
                                }
                            }
                            decoder.releaseOutputBuffer(outputIndex, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }

            val samples = builder.toFloatArray()
            require(samples.isNotEmpty()) { "音频解码结果为空" }
            return DecodedAudio(
                samples = samples,
                sampleRate = sampleRate,
                durationSeconds = samples.size.toDouble() / sampleRate.toDouble(),
            )
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun appendDecodedPcm(
        buffer: ByteBuffer,
        encoding: Int,
        channels: Int,
        output: FloatArrayBuilder,
    ) {
        val safeChannels = channels.coerceAtLeast(1)
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
            val floats = buffer.asFloatBuffer()
            val total = floats.remaining()
            var index = 0
            while (index + safeChannels <= total) {
                var sum = 0f
                repeat(safeChannels) { sum += floats.get(index + it) }
                output.add(sum / safeChannels)
                index += safeChannels
            }
        } else {
            val shorts = buffer.asShortBuffer()
            val total = shorts.remaining()
            var index = 0
            while (index + safeChannels <= total) {
                var sum = 0f
                repeat(safeChannels) { sum += shorts.get(index + it) / 32768f }
                output.add(sum / safeChannels)
                index += safeChannels
            }
        }
    }

    private fun openInput(path: String): InputStream {
        return if (path.startsWith("content://")) {
            appContext.contentResolver.openInputStream(Uri.parse(path))
                ?: error("无法打开音频 URI")
        } else {
            FileInputStream(File(path))
        }
    }

    private fun readLittleEndianInt(input: DataInputStream): Int {
        val b0 = input.read()
        val b1 = input.read()
        val b2 = input.read()
        val b3 = input.read()
        if (b0 < 0 || b1 < 0 || b2 < 0 || b3 < 0) return -1
        return (b0 and 0xFF) or ((b1 and 0xFF) shl 8) or
            ((b2 and 0xFF) shl 16) or ((b3 and 0xFF) shl 24)
    }

    private fun skipFully(input: InputStream, count: Int) {
        var remaining = count.toLong()
        val buffer = ByteArray(8192)
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) return
            remaining -= read
        }
    }
}