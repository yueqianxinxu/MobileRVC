package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.engine.HubertFeatureUpsampler
import com.yueqianxinxu.mobilervc.engine.HubertFeatures
import org.junit.Assert.assertEquals
import org.junit.Test

class HubertFeatureUpsamplerTest {
    @Test
    fun repeatFrames_duplicatesEachFrameFor100FpsMainModel() {
        val frames = 3
        val values = FloatArray(frames * 768)
        for (frame in 0 until frames) {
            for (dim in 0 until 768) {
                values[frame * 768 + dim] = frame.toFloat()
            }
        }

        val upsampled = HubertFeatureUpsampler.repeatFrames(
            HubertFeatures(values = values, frames = frames),
        )

        assertEquals(6, upsampled.frames)
        assertEquals(6 * 768, upsampled.values.size)
        for (frame in 0 until upsampled.frames) {
            assertEquals(
                (frame / 2).toFloat(),
                upsampled.values[frame * 768],
                0.0001f,
            )
        }
    }
}