package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.data.FaissIvfIndex
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FaissIvfIndexTest {
    private fun buildIndex(): Pair<File, FaissTestIndex.Spec> {
        val spec = FaissTestIndex.Spec(
            dimension = 4,
            centroids = listOf(
                floatArrayOf(0f, 0f, 0f, 0f),
                floatArrayOf(10f, 10f, 10f, 10f),
            ),
            lists = listOf(
                longArrayOf(5L, 7L) to listOf(
                    floatArrayOf(0.1f, 0f, 0f, 0f),
                    floatArrayOf(0.2f, 0f, 0f, 0f),
                ),
                longArrayOf(9L) to listOf(
                    floatArrayOf(10f, 10f, 10f, 10f),
                ),
            ),
        )
        val file = File.createTempFile("mobilervc-index-", ".index")
        FaissTestIndex.write(file, spec)
        return file to spec
    }

    @Test
    fun parsesHeaderAndDim() {
        val (file, spec) = buildIndex()
        try {
            FaissIvfIndex.open(file.absolutePath, expectedDimension = 4).use { index ->
                assertEquals(4, index.dimension)
                assertEquals(spec.centroids.size, index.nlist)
                assertEquals(3L, index.totalVectors)
                assertEquals(FaissIvfIndex.METRIC_L2, index.metric)
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun searchReturnsNearestVectorsFromProbedLists() {
        val (file, _) = buildIndex()
        try {
            FaissIvfIndex.open(file.absolutePath, 4).use { index ->
                val nearZero = index.search(floatArrayOf(0f, 0f, 0f, 0f), k = 2, nprobe = 2)
                assertEquals(listOf(5L, 7L), nearZero.map { it.id })
                assertTrue(nearZero[0].distance < nearZero[1].distance)

                val nearTen = index.search(floatArrayOf(10f, 10f, 10f, 10f), k = 1, nprobe = 2)
                assertEquals(9L, nearTen.single().id)
            }
        } finally {
            file.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun dimensionMismatch_isRejected() {
        val (file, _) = buildIndex()
        try {
            FaissIvfIndex.open(file.absolutePath, expectedDimension = 768)
        } finally {
            file.delete()
        }
    }

    @Test
    fun validate_readsHeaderWithoutMapping() {
        val (file, _) = buildIndex()
        try {
            val info = FaissIvfIndex.validate(file.absolutePath, expectedDimension = 4)
            assertEquals(4, info.dimension)
            assertEquals(2, info.nlist)
            assertEquals(3L, info.totalVectors)
        } finally {
            file.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun validate_rejectsDimensionMismatch() {
        val (file, _) = buildIndex()
        try {
            FaissIvfIndex.validate(file.absolutePath, expectedDimension = 768)
        } finally {
            file.delete()
        }
    }

    @Test
    fun close_isIdempotentAndSearchAfterCloseFails() {
        val (file, _) = buildIndex()
        try {
            val index = FaissIvfIndex.open(file.absolutePath, 4)
            index.close()
            index.close()
            var failed = false
            try {
                index.search(floatArrayOf(0f, 0f, 0f, 0f), 1, 1)
            } catch (expected: IllegalStateException) {
                failed = true
            }
            assertTrue("search after close should fail", failed)
        } finally {
            file.delete()
        }
    }

    @Test
    fun searchInto_matchesSearchResults() {
        val (file, _) = buildIndex()
        try {
            FaissIvfIndex.open(file.absolutePath, 4).use { index ->
                val query = floatArrayOf(0f, 0f, 0f, 0f)
                val expected = index.search(query, k = 2, nprobe = 2)
                val buffers = index.newSearchBuffers(2)
                index.searchInto(query, k = 2, nprobe = 2, buffers = buffers)
                assertEquals(2, buffers.count)
                assertEquals(expected.map { it.id }, buffers.ids.take(buffers.count))
                for (slot in 0 until buffers.count) {
                    assertEquals(expected[slot].distance, buffers.distances[slot], 0.0001f)
                    val offset = slot * 4
                    for (dim in 0 until 4) {
                        assertEquals(expected[slot].vector[dim], buffers.vectors[offset + dim], 0.0001f)
                    }
                }
            }
        } finally {
            file.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonIvfFile_isRejected() {
        val file = File.createTempFile("mobilervc-not-index-", ".index")
        try {
            file.writeBytes(ByteArray(128))
            FaissIvfIndex.open(file.absolutePath)
        } finally {
            file.delete()
        }
    }
}