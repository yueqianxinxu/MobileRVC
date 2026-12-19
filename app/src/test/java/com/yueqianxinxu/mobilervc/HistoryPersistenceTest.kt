package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.data.HistoryCodec
import com.yueqianxinxu.mobilervc.domain.ConversionStatus
import com.yueqianxinxu.mobilervc.domain.HistoryItem
import com.yueqianxinxu.mobilervc.domain.HistoryRestorer
import com.yueqianxinxu.mobilervc.domain.OutputFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryPersistenceTest {
    private fun item(
        id: String = "h1",
        status: ConversionStatus = ConversionStatus.COMPLETED,
        outputPath: String? = "/out/a.wav",
        saved: Boolean = false,
    ) = HistoryItem(
        id = id,
        fileName = "a_rvc.wav",
        modelName = "模型",
        format = OutputFormat.WAV,
        createdAtLabel = "12:00",
        status = status,
        progress = 1f,
        stage = "已完成",
        isPlaying = true,
        playbackProgress = 0.6f,
        isSaved = saved,
        outputPath = outputPath,
    )

    @Test
    fun encodeDecode_roundTripsFields() {
        val original = item(saved = true)
        val decoded = HistoryCodec.decode(HistoryCodec.encode(listOf(original)))
        assertEquals(1, decoded.size)
        assertEquals(original, decoded.single())
    }

    @Test
    fun decode_malformedReturnsEmpty() {
        assertTrue(HistoryCodec.decode("not-json").isEmpty())
        assertTrue(HistoryCodec.decode(null).isEmpty())
    }

    @Test
    fun restore_marksInterruptedConversionCancelledAndResetsPlayback() {
        val restored = HistoryRestorer.restore(
            listOf(
                item(
                    id = "running",
                    status = ConversionStatus.CONVERTING,
                    outputPath = null,
                ),
            ),
        ) { true }
        assertEquals(1, restored.size)
        assertEquals(ConversionStatus.CANCELLED, restored.single().status)
        assertEquals("已中断", restored.single().stage)
        assertFalse(restored.single().isPlaying)
        assertEquals(0f, restored.single().playbackProgress, 0.0001f)
    }

    @Test
    fun restore_dropsCompletedItemsWhoseFileIsGone() {
        val restored = HistoryRestorer.restore(
            listOf(
                item(id = "missing", outputPath = "/missing.wav"),
                item(id = "present", outputPath = "/present.wav"),
            ),
        ) { path -> path == "/present.wav" }
        assertEquals(listOf("present"), restored.map { it.id })
    }

    @Test
    fun restore_keepsFailedItemsWithoutOutputFile() {
        val restored = HistoryRestorer.restore(
            listOf(
                item(
                    id = "failed",
                    status = ConversionStatus.FAILED,
                    outputPath = null,
                ),
            ),
        ) { false }
        assertEquals(1, restored.size)
        assertEquals(ConversionStatus.FAILED, restored.single().status)
    }

    @Test
    fun restore_capsHistoryLength() {
        val items = (0 until 150).map { index ->
            item(id = "h$index", outputPath = "/out/$index.wav")
        }
        val restored = HistoryRestorer.restore(items) { true }
        assertEquals(100, restored.size)
    }
}