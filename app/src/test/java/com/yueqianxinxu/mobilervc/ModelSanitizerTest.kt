package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.ModelSanitizer
import com.yueqianxinxu.mobilervc.domain.RvcModel
import com.yueqianxinxu.mobilervc.domain.RvcModelSource
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSanitizerTest {
    private fun model(
        id: String,
        name: String,
        source: RvcModelSource,
        path: String?,
    ) = RvcModel(
        id = id,
        name = name,
        version = "v2",
        sampleRate = "48kHz",
        algorithm = "RMVPE",
        source = source,
        onnxUri = path,
    )

    @Test
    fun removesMockAndMissingModels_keepsOnlyExistingImportedModels() {
        val valid = File.createTempFile("mobilervc-valid-model-", ".onnx")
        try {
            val models = listOf(
                model("builtin_hoshi", "星野 Hoshi · 女声", RvcModelSource.BUILT_IN, null),
                model("builtin_chen", "沉川 Chen · 男声", RvcModelSource.BUILT_IN, null),
                model("imported_mock_name", "星野", RvcModelSource.IMPORTED, valid.absolutePath),
                model("imported_missing", "真实模型但文件丢失", RvcModelSource.IMPORTED, "/no/such/model.onnx"),
                model("imported_null", "没有路径", RvcModelSource.IMPORTED, null),
                model("imported_valid", "爱莉希雅", RvcModelSource.IMPORTED, valid.absolutePath),
            )

            val cleaned = ModelSanitizer.sanitize(models) { path -> File(path).isFile }

            assertEquals(listOf("imported_valid"), cleaned.map { it.id })
        } finally {
            valid.delete()
        }
    }

    @Test
    fun allMockModels_sanitizeToEmptyList() {
        val cleaned = ModelSanitizer.sanitize(
            listOf(
                model("builtin_hoshi", "星野 Hoshi · 女声", RvcModelSource.BUILT_IN, null),
                model("builtin_chen", "沉川 Chen · 男声", RvcModelSource.BUILT_IN, null),
            ),
        ) { false }

        assertTrue(cleaned.isEmpty())
    }
}