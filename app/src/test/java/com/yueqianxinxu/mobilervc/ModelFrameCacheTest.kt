package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.data.ModelFrameCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelFrameCacheTest {
    @Test
    fun entry_roundTripsForSameModelFile() {
        val raw = ModelFrameCache.encodeEntry(frames = 200, fileLength = 115_647_410L)

        assertEquals(200, ModelFrameCache.decodeEntry(raw, 115_647_410L))
    }

    @Test
    fun entry_isRejectedWhenModelFileChanged() {
        val raw = ModelFrameCache.encodeEntry(frames = 200, fileLength = 115_647_410L)

        assertNull(ModelFrameCache.decodeEntry(raw, 115_647_999L))
    }

    @Test
    fun malformedOrInvalidEntries_areRejected() {
        assertNull(ModelFrameCache.decodeEntry("garbage", 1L))
        assertNull(ModelFrameCache.decodeEntry("200", 1L))
        assertNull(ModelFrameCache.decodeEntry("0:100", 100L))
        assertNull(ModelFrameCache.decodeEntry("201:100", 100L))
        assertNull(ModelFrameCache.decodeEntry("-200:100", 100L))
    }

    @Test
    fun key_isScopedToModelPath() {
        assertEquals(
            "frame:/data/user/0/app/files/models/a.onnx",
            ModelFrameCache.keyFor("/data/user/0/app/files/models/a.onnx"),
        )
    }
}