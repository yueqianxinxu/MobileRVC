package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.DISCLAIMER_TEXT
import com.yueqianxinxu.mobilervc.domain.DISCLAIMER_VERSION
import com.yueqianxinxu.mobilervc.domain.DisclaimerScrollPolicy
import com.yueqianxinxu.mobilervc.domain.normalizeAcceptedDisclaimer
import com.yueqianxinxu.mobilervc.domain.shouldShowDisclaimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisclaimerComplianceTest {
    @Test
    fun versionBumpedSoExistingUsersSeeTheNewAgreement() {
        assertTrue(DISCLAIMER_VERSION >= 2)
        assertTrue(shouldShowDisclaimer(1))
        assertFalse(shouldShowDisclaimer(DISCLAIMER_VERSION))
    }

    @Test
    fun newerAcceptanceSurvivesRollbackButIsClampedForFutureReleases() {
        // Device accepted v3; this build ships v2: no dialog, but stored value
        // is clamped so a future release of v3 asks again.
        assertFalse(shouldShowDisclaimer(normalizeAcceptedDisclaimer(3)))
        assertEquals(DISCLAIMER_VERSION, normalizeAcceptedDisclaimer(3))
        assertEquals(DISCLAIMER_VERSION, normalizeAcceptedDisclaimer(DISCLAIMER_VERSION))
        assertEquals(0, normalizeAcceptedDisclaimer(0))
        assertEquals(1, normalizeAcceptedDisclaimer(1))
    }

    @Test
    fun textCoversEveryRequiredClause() {
        val required = listOf(
            "纯本地离线",
            "不以任何形式盈利",
            "不承担任何连带责任",
            ".onnx",
            ".index",
            "合法权利或已取得权利人明确授权",
            "深度合成管理规定",
            "AI 生成",
            "按“现状”",
            "设备损坏、数据丢失",
            "声音权",
            "卸载本软件",
        )
        required.forEach { phrase ->
            assertTrue("missing: $phrase", DISCLAIMER_TEXT.contains(phrase))
        }
    }

    @Test
    fun scrollGateRequiresCheckboxOnlyAfterReachingBottom() {
        assertFalse(
            DisclaimerScrollPolicy.canAgree(
                needsScroll = false,
                scrollValue = 0,
                scrollMax = 0,
                checked = false,
            ),
        )
        assertTrue(
            DisclaimerScrollPolicy.canAgree(
                needsScroll = false,
                scrollValue = 0,
                scrollMax = 0,
                checked = true,
            ),
        )
        assertFalse(
            DisclaimerScrollPolicy.canAgree(
                needsScroll = true,
                scrollValue = 100,
                scrollMax = 1000,
                checked = true,
            ),
        )
        assertTrue(
            DisclaimerScrollPolicy.canAgree(
                needsScroll = true,
                scrollValue = 1000,
                scrollMax = 1000,
                checked = true,
            ),
        )
    }
}