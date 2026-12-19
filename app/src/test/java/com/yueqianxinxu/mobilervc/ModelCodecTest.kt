package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.data.ModelCodec
import com.yueqianxinxu.mobilervc.domain.ModelSignature
import com.yueqianxinxu.mobilervc.domain.ModelTensorSignature
import com.yueqianxinxu.mobilervc.domain.RvcModel
import com.yueqianxinxu.mobilervc.domain.RvcModelSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCodecTest {
    @Test
    fun rename_roundTripsAndKeepsUris() {
        val original = RvcModel(
            id = "m1",
            name = "很长的原始文件名",
            version = "v2",
            sampleRate = "48kHz",
            algorithm = "RMVPE",
            source = RvcModelSource.IMPORTED,
            onnxUri = "content://models/voice.onnx",
            indexUri = "content://models/voice.index",
            modelSignature = ModelSignature(
                version = "v2",
                inputs = listOf(
                    ModelTensorSignature("phone", listOf(1, 120, 768), "FLOAT"),
                    ModelTensorSignature("pitch", listOf(1, 120), "INT64"),
                    ModelTensorSignature("pitchf", listOf(1, 120), "FLOAT"),
                    ModelTensorSignature("ds", listOf(1, 256), "FLOAT"),
                ),
            ),
        )
        val renamed = original.copy(name = "布洛妮娅")

        val decoded = ModelCodec.decode(ModelCodec.encode(listOf(renamed)))

        assertEquals("布洛妮娅", decoded.single().name)
        assertEquals("v2", decoded.single().version)
        assertEquals("48kHz", decoded.single().sampleRate)
        assertEquals(original.id, decoded.single().id)
        assertEquals(original.onnxUri, decoded.single().onnxUri)
        assertEquals(original.indexUri, decoded.single().indexUri)
        assertEquals(RvcModelSource.IMPORTED, decoded.single().source)
        assertEquals(4, decoded.single().modelSignature?.nodeCount)
        assertEquals(768L, decoded.single().modelSignature?.inputs?.first()?.shape?.last())
        assertEquals("INT64", decoded.single().modelSignature?.inputs?.get(1)?.type)
    }

    @Test
    fun legacyJsonWithoutVersion_defaultsToV2() {
        val legacy = """
            [{
              "id": "legacy",
              "name": "旧版模型",
              "sampleRate": "40kHz",
              "algorithm": "Harvest",
              "source": "IMPORTED",
              "onnxUri": "/data/models/legacy.onnx"
            }]
        """.trimIndent()

        val decoded = ModelCodec.decode(legacy).single()

        assertEquals("v2", decoded.version)
        assertEquals("40kHz", decoded.sampleRate)
    }

    @Test
    fun inferredFrameLength_roundTrips() {
        val model = RvcModel(
            id = "m-inferred",
            name = "带切片长度的模型",
            version = "v2",
            sampleRate = "48kHz",
            algorithm = "RMVPE",
            source = RvcModelSource.IMPORTED,
            onnxUri = "/data/models/m-inferred.onnx",
            inferredT = 200,
        )

        val decoded = ModelCodec.decode(ModelCodec.encode(listOf(model))).single()

        assertEquals(200, decoded.inferredT)
    }

    @Test
    fun legacyJsonWithoutInferredFrameLength_keepsNull() {
        val legacy = """
            [{
              "id": "legacy-no-t",
              "name": "旧模型",
              "source": "IMPORTED",
              "onnxUri": "/data/models/legacy.onnx"
            }]
        """.trimIndent()

        assertNull(ModelCodec.decode(legacy).single().inferredT)
    }

    @Test
    fun malformedInferredFrameLength_isDropped() {
        val raw = """
            [{
              "id": "bad-t",
              "name": "坏切片长度",
              "source": "IMPORTED",
              "onnxUri": "/data/models/bad.onnx",
              "inferredT": 201
            }]
        """.trimIndent()

        assertNull(ModelCodec.decode(raw).single().inferredT)
    }

    @Test
    fun lastUsedAt_roundTripsAndDefaultsToZeroForLegacyJson() {
        val model = RvcModel(
            id = "m1",
            name = "a",
            version = "v2",
            sampleRate = "48kHz",
            algorithm = "RMVPE",
            source = RvcModelSource.IMPORTED,
            lastUsedAt = 1234L,
        )
        assertEquals(1234L, ModelCodec.decode(ModelCodec.encode(listOf(model))).single().lastUsedAt)

        val legacy = """[{"id":"m2","name":"b","version":"v2","sampleRate":"48kHz","algorithm":"RMVPE","source":"IMPORTED"}]"""
        assertEquals(0L, ModelCodec.decode(legacy).single().lastUsedAt)
    }

    @Test
    fun malformedJson_returnsEmptyList() {
        assertTrue(ModelCodec.decode("{not-json").isEmpty())
    }

    @Test
    fun emptyList_roundTripsAsEmpty() {
        assertTrue(ModelCodec.decode(ModelCodec.encode(emptyList())).isEmpty())
    }
}