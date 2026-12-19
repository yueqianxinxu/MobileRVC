package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.data.FaissIvfIndex
import com.yueqianxinxu.mobilervc.engine.FeatureFusion
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class FeatureFusionTest {
    private fun withIndex(block: (FaissIvfIndex) -> Unit) {
        val spec = FaissTestIndex.Spec(
            dimension = 4,
            centroids = listOf(floatArrayOf(0f, 0f, 0f, 0f)),
            lists = listOf(
                longArrayOf(1L) to listOf(floatArrayOf(1f, 0f, 0f, 0f)),
            ),
        )
        val file = File.createTempFile("mobilervc-fusion-", ".index")
        FaissTestIndex.write(file, spec)
        try {
            FaissIvfIndex.open(file.absolutePath, 4).use(block)
        } finally {
            file.delete()
        }
    }

    @Test
    fun searchReturnsBoundVector() {
        withIndex { index ->
            val neighbours = index.search(floatArrayOf(0f, 0f, 0f, 0f), k = 1, nprobe = 1)
            assertEquals(1, neighbours.size)
            assertEquals(1L, neighbours[0].id)
            assertEquals(1f, neighbours[0].vector[0], 0.0001f)
        }
    }

    @Test
    fun indexRateZero_keepsOriginalFeatures() {
        withIndex { index ->
            val original = floatArrayOf(0f, 0f, 0f, 0f)
            val blended = FeatureFusion.retrieveAndBlend(original, 1, 4, index, indexRate = 0f)
            assertEquals(0f, blended[0], 0.0001f)
        }
    }

    @Test
    fun indexRateOne_usesRetrievedFeature() {
        withIndex { index ->
            val original = floatArrayOf(0f, 0f, 0f, 0f)
            val blended = FeatureFusion.retrieveAndBlend(original, 1, 4, index, indexRate = 1f)
            assertEquals(1f, blended[0], 0.0001f)
        }
    }

    @Test
    fun indexRateHalf_isTrueWeightedAverage() {
        withIndex { index ->
            val original = floatArrayOf(0f, 0f, 0f, 0f)
            val blended = FeatureFusion.retrieveAndBlend(original, 1, 4, index, indexRate = 0.5f)
            assertEquals(0.5f, blended[0], 0.0001f)
        }
    }

    @Test
    fun fastIndexPath_matchesSlowPath() {
        withIndex { index ->
            val original = floatArrayOf(0f, 0f, 0f, 0f)
            val slow = FeatureFusion.retrieveAndBlend(
                values = original,
                frames = 1,
                dimension = 4,
                index = index,
                indexRate = 0.5f,
                fastPath = false,
            )
            val fast = FeatureFusion.retrieveAndBlend(
                values = original,
                frames = 1,
                dimension = 4,
                index = index,
                indexRate = 0.5f,
                fastPath = true,
            )
            assertEquals(slow[0], fast[0], 0.0001f)
        }
    }

    @Test
    fun retrievalReport_measuresCosineAndChange() {
        withIndex { index ->
            var report: FeatureFusion.RetrievalReport? = null
            val original = floatArrayOf(0f, 1f, 0f, 0f)
            FeatureFusion.retrieveAndBlend(
                values = original,
                frames = 1,
                dimension = 4,
                index = index,
                indexRate = 1f,
                report = { report = it },
            )
            val captured = requireNotNull(report)
            assertEquals(1, captured.matchedFrames)
            assertEquals(0f, captured.meanRetrievalCosine, 0.001f)
            assertEquals(1f, captured.meanChange, 0.001f)
        }
    }

    @Test
    fun protectMask_usesProtectForUnvoicedAndOneForVoiced() {
        val frames = 2
        val phone = FloatArray(frames * 4) { 1f }
        val original = FloatArray(frames * 4) { 0f }
        val pitchf = floatArrayOf(0f, 220f)

        val blended = FeatureFusion.protectBlend(
            phone = phone,
            original = original,
            pitchf = pitchf,
            frames = frames,
            dimension = 4,
            protect = 0.4f,
        )

        assertEquals(0.4f, blended[0], 0.0001f)
        assertEquals(1f, blended[4], 0.0001f)
    }

    @Test
    fun protectAtOrAboveHalf_isDisabledLikeRvc() {
        val phone = FloatArray(4) { 1f }
        val original = FloatArray(4) { 0f }
        val blended = FeatureFusion.protectBlend(
            phone = phone,
            original = original,
            pitchf = floatArrayOf(0f),
            frames = 1,
            dimension = 4,
            protect = 0.5f,
        )
        assertEquals(1f, blended[0], 0.0001f)
    }
}