package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.LICENSE_NOTICE
import com.yueqianxinxu.mobilervc.domain.REPO_URL
import com.yueqianxinxu.mobilervc.domain.versionLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCopyTest {
    @Test
    fun versionLabel_usesInstalledVersion() {
        assertEquals("v1.2.3 · Release", versionLabel("1.2.3"))
    }

    @Test
    fun repoUrlPointsToThePublicRepository() {
        assertEquals("https://github.com/yueqianxinxu/MobileRVC", REPO_URL)
    }

    @Test
    fun licenseNoticeMentionsApacheAndKeepsRvcCredit() {
        assertTrue(LICENSE_NOTICE.contains("Apache-2.0"))
        assertTrue(LICENSE_NOTICE.contains("RVC"))
        assertTrue(LICENSE_NOTICE.contains("ONNX Runtime"))
    }

    @Test
    fun versionLabel_fallsBackGracefully() {
        assertEquals("Release", versionLabel(null))
        assertEquals("Release", versionLabel("  "))
    }
}