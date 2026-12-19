package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.ModelTensorSignature
import com.yueqianxinxu.mobilervc.engine.AliasPool
import com.yueqianxinxu.mobilervc.engine.ModelInputRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AliasPoolTest {
    @Test
    fun aliasMatching_prefersMostSpecificAlias() {
        assertEquals(ModelInputRole.PHONE, AliasPool.matchByName("phone")?.role)
        assertEquals(ModelInputRole.PHONE_LENGTHS, AliasPool.matchByName("phone_lengths")?.role)
        assertEquals(ModelInputRole.PITCH, AliasPool.matchByName("pitch_coarse")?.role)
        assertEquals(ModelInputRole.PITCHF, AliasPool.matchByName("pitchf")?.role)
        assertEquals(ModelInputRole.PITCHF, AliasPool.matchByName("f0_continuous")?.role)
        assertEquals(ModelInputRole.DS, AliasPool.matchByName("speaker_id")?.role)
        assertEquals(ModelInputRole.RND, AliasPool.matchByName("noise_input")?.role)
        assertNull(AliasPool.matchByName("mystery_tensor"))
    }

    @Test
    fun shapeGuess_recognizesPhoneAndPitch() {
        val phone = ModelTensorSignature("mystery", listOf(1, 100, 768), "FLOAT")
        assertEquals(
            ModelInputRole.PHONE,
            AliasPool.guessByShape(phone, phoneFrames = 100, assignedRoles = emptySet()),
        )

        val pitch = ModelTensorSignature("ids", listOf(1, 100), "INT64")
        assertEquals(
            ModelInputRole.PITCH,
            AliasPool.guessByShape(pitch, phoneFrames = 100, assignedRoles = emptySet()),
        )

        val unknown = ModelTensorSignature("mystery", listOf(1, 5), "FLOAT")
        assertNull(
            AliasPool.guessByShape(unknown, phoneFrames = 100, assignedRoles = emptySet()),
        )
    }
}