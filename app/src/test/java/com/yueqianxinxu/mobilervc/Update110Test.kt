package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.data.PreModelKind
import com.yueqianxinxu.mobilervc.data.classifyPreModel
import com.yueqianxinxu.mobilervc.data.deleteModelFiles
import com.yueqianxinxu.mobilervc.data.hasEnoughSpaceFor
import com.yueqianxinxu.mobilervc.data.hasOnnxHeader
import com.yueqianxinxu.mobilervc.domain.DISCLAIMER_TEXT
import com.yueqianxinxu.mobilervc.domain.DISCLAIMER_VERSION
import com.yueqianxinxu.mobilervc.domain.fractionToSeekPosition
import com.yueqianxinxu.mobilervc.domain.shouldShowDisclaimer
import com.yueqianxinxu.mobilervc.logging.AppLogEntry
import com.yueqianxinxu.mobilervc.logging.AppLogLevel
import com.yueqianxinxu.mobilervc.logging.LogFilter
import com.yueqianxinxu.mobilervc.logging.filterEntries
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Update110Test {
    private val mb = 1024L * 1024L

    @Test
    fun disclaimer_showsForFreshInstall() {
        assertTrue(shouldShowDisclaimer(0))
    }

    @Test
    fun disclaimer_hidesAfterAcceptingCurrentVersion() {
        assertFalse(shouldShowDisclaimer(DISCLAIMER_VERSION))
    }

    @Test
    fun disclaimer_showsAgainWhenVersionAdvances() {
        assertTrue(shouldShowDisclaimer(DISCLAIMER_VERSION - 1))
    }

    @Test
    fun disclaimer_coversRequiredClauses() {
        listOf("仅供个人学习", "商业", "声音", "离线", "隐私").forEach { clause ->
            assertTrue("missing clause: $clause", DISCLAIMER_TEXT.contains(clause))
        }
    }

    @Test
    fun preModel_classifiesHubertAndRmvpeCaseInsensitively() {
        assertEquals(PreModelKind.HUBERT, classifyPreModel("hubert_base.onnx"))
        assertEquals(PreModelKind.HUBERT, classifyPreModel("HuBERT模型.onnx"))
        assertEquals(PreModelKind.RMVPE, classifyPreModel("rmvpe.onnx"))
        assertEquals(PreModelKind.RMVPE, classifyPreModel("RMVPE_fp16.ONNX"))
    }

    @Test
    fun preModel_rejectsUnknownFileName() {
        assertNull(classifyPreModel("model.onnx"))
        assertNull(classifyPreModel("hubert_base.index"))
    }

    @Test
    fun onnxHeader_acceptsValidModelAndSize() {
        assertTrue(hasOnnxHeader(0x08, 60L * mb))
    }

    @Test
    fun onnxHeader_rejectsWrongMagicOrTinyFile() {
        assertFalse(hasOnnxHeader(0x00, 60L * mb))
        assertFalse(hasOnnxHeader(0x08, 10L * mb))
    }

    @Test
    fun space_requiresSourcePlusMargin() {
        assertFalse(hasEnoughSpaceFor(availableBytes = 100L * mb, sourceBytes = 100L * mb))
        assertTrue(hasEnoughSpaceFor(availableBytes = 200L * mb, sourceBytes = 100L * mb))
    }

    @Test
    fun space_handlesOneGigabyteIndex() {
        assertFalse(hasEnoughSpaceFor(availableBytes = 900L * mb, sourceBytes = 1024L * mb))
        assertTrue(hasEnoughSpaceFor(availableBytes = 1200L * mb, sourceBytes = 1024L * mb))
    }

    @Test
    fun deleteModelFiles_removesBothFiles() {
        val onnx = File.createTempFile("mobilervc-model-", ".onnx")
        val index = File.createTempFile("mobilervc-index-", ".index")
        try {
            assertEquals(2, deleteModelFiles(onnx.absolutePath, index.absolutePath))
            assertFalse(onnx.exists())
            assertFalse(index.exists())
        } finally {
            onnx.delete()
            index.delete()
        }
    }

    @Test
    fun deleteModelFiles_ignoresNullAndMissingPaths() {
        assertEquals(0, deleteModelFiles(null, null))
        assertEquals(0, deleteModelFiles("/definitely/not/here.onnx", null))
    }

    @Test
    fun seek_mapsFractionToDurationAndClamps() {
        assertEquals(90_000, fractionToSeekPosition(durationMs = 180_000, fraction = 0.5f))
        assertEquals(0, fractionToSeekPosition(durationMs = 180_000, fraction = -1f))
        assertEquals(180_000, fractionToSeekPosition(durationMs = 180_000, fraction = 2f))
        assertEquals(0, fractionToSeekPosition(durationMs = 0, fraction = 0.5f))
    }

    @Test
    fun staleIndexPath_isCleared() {
        val stored = com.yueqianxinxu.mobilervc.domain.RvcModel(
            id = "m1",
            name = "模型",
            version = "v2",
            sampleRate = "48k",
            algorithm = "rmvpe",
            source = com.yueqianxinxu.mobilervc.domain.RvcModelSource.IMPORTED,
            onnxUri = "/models/a.onnx",
            indexUri = "/models/missing.index",
        )
        val cleaned = com.yueqianxinxu.mobilervc.domain.ModelSanitizer.sanitizeIndexes(
            listOf(stored),
        ) { false }
        assertNull(cleaned.single().indexUri)
    }

    @Test
    fun existingIndexPath_isKept() {
        val stored = com.yueqianxinxu.mobilervc.domain.RvcModel(
            id = "m1",
            name = "模型",
            version = "v2",
            sampleRate = "48k",
            algorithm = "rmvpe",
            source = com.yueqianxinxu.mobilervc.domain.RvcModelSource.IMPORTED,
            onnxUri = "/models/a.onnx",
            indexUri = "/models/a.index",
        )
        val cleaned = com.yueqianxinxu.mobilervc.domain.ModelSanitizer.sanitizeIndexes(
            listOf(stored),
        ) { true }
        assertEquals("/models/a.index", cleaned.single().indexUri)
    }

    @Test
    fun logFilter_separatesDiagnosticsFromIssues() {
        val entries = listOf(
            AppLogEntry(1, 0, AppLogLevel.ERROR, "boom"),
            AppLogEntry(2, 0, AppLogLevel.WARNING, "degraded"),
            AppLogEntry(3, 0, AppLogLevel.INFO, "diagnostic"),
        )
        assertEquals(2, filterEntries(entries, LogFilter.ISSUES).size)
        assertEquals(1, filterEntries(entries, LogFilter.DIAGNOSTICS).size)
        assertEquals(3, filterEntries(entries, LogFilter.ALL).size)
    }
}