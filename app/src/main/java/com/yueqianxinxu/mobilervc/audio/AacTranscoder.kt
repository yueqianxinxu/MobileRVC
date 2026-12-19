package com.yueqianxinxu.mobilervc.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.yueqianxinxu.mobilervc.logging.AppLogger
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.roundToInt

object AacTranscoder {
    /**
     * Attempts to encode mono float PCM to an M4A/AAC file using MediaCodec.
     * Returns false on any device/codec/container failure so the caller can
     * fall back to WAV.
     */
    fun encodeToM4a(
        pcm: FloatArray,
        sampleRate: Int,
        outputFile: File,
        bitRate: Int = 192_000,
    ): Boolean {
        if (pcm.isEmpty() || sampleRate <= 0) return false
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var trackIndex = -1
        var muxerStarted = false
        var outputDone = false
        var inputDone = false
        var inputOffset = 0

        return try {
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                sampleRate,
                1,
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val bufferInfo = MediaCodec.BufferInfo()
            while (!outputDone) {
                if (!inputDone) {
                    val inputIndex = encoder.dequeueInputBuffer(10_000L)
                    if (inputIndex >= 0) {
                        val inputBuffer = encoder.getInputBuffer(inputIndex)
                            ?: error("encoder input buffer is null")
                        inputBuffer.clear()
                        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
                        if (inputOffset >= pcm.size) {
                            encoder.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                inputOffset * 1_000_000L / sampleRate,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            val capacitySamples = inputBuffer.remaining() / 2
                            val count = min(capacitySamples, pcm.size - inputOffset)
                            val shorts = inputBuffer.asShortBuffer()
                            for (index in 0 until count) {
                                shorts.put(
                                    (pcm[inputOffset + index].coerceIn(-1f, 1f) * 32767f)
                                        .roundToInt()
                                        .toShort(),
                                )
                            }
                            inputBuffer.position(0)
                            inputBuffer.limit(count * 2)
                            encoder.queueInputBuffer(
                                inputIndex,
                                0,
                                count * 2,
                                inputOffset * 1_000_000L / sampleRate,
                                0,
                            )
                            inputOffset += count
                        }
                    }
                }

                when (val outputIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }

                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit

                    else -> {
                        if (outputIndex >= 0) {
                            val outputBuffer = encoder.getOutputBuffer(outputIndex)
                            if (outputBuffer != null && bufferInfo.size > 0) {
                                outputBuffer.position(bufferInfo.offset)
                                outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                                if (!muxerStarted) {
                                    trackIndex = muxer.addTrack(encoder.outputFormat)
                                    muxer.start()
                                    muxerStarted = true
                                }
                                muxer.writeSampleData(trackIndex, outputBuffer, bufferInfo)
                            }
                            encoder.releaseOutputBuffer(outputIndex, false)
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }
            true
        } catch (throwable: Throwable) {
            AppLogger.error("AacTranscoder", throwable)
            false
        } finally {
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching {
                if (muxerStarted) muxer?.stop()
            }
            runCatching { muxer?.release() }
        }
    }
}