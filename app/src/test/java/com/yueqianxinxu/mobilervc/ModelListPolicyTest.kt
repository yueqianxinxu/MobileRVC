package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.ModelListPolicy
import com.yueqianxinxu.mobilervc.domain.RvcModel
import com.yueqianxinxu.mobilervc.domain.RvcModelSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelListPolicyTest {
    private fun model(id: String, name: String, used: Long) = RvcModel(
        id = id,
        name = name,
        version = "v2",
        sampleRate = "48kHz",
        algorithm = "RMVPE",
        source = RvcModelSource.IMPORTED,
        lastUsedAt = used,
    )

    @Test
    fun orderedPutsMostRecentlyUsedFirstAndIsStable() {
        val list = listOf(model("a", "A", 0), model("b", "B", 300), model("c", "C", 100))
        assertEquals(listOf("b", "c", "a"), ModelListPolicy.ordered(list).map { it.id })

        val ties = listOf(model("x", "X", 0), model("y", "Y", 0))
        assertEquals(listOf("x", "y"), ModelListPolicy.ordered(ties).map { it.id })
    }

    @Test
    fun collapsedShowsThreeAndExpandedShowsAll() {
        val list = (1..5).map { model("$it", "M$it", it.toLong()) }
        assertEquals(3, ModelListPolicy.visible(list, expanded = false).size)
        assertEquals(5, ModelListPolicy.visible(list, expanded = true).size)
    }

    @Test
    fun filterIsCaseInsensitiveAndTrimmed() {
        val list = listOf(model("a", "银狼 Wolf", 0), model("b", "爱莉希雅", 0))
        assertEquals(listOf("a"), ModelListPolicy.filter(list, "  wolf ").map { it.id })
        assertEquals(listOf("b"), ModelListPolicy.filter(list, "爱莉").map { it.id })
        assertEquals(2, ModelListPolicy.filter(list, "   ").size)
        assertTrue(ModelListPolicy.filter(list, "不存在").isEmpty())
    }
}