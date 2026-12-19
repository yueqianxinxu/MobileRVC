package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.domain.versionLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCopyTest {
    @Test
    fun versionLabel_usesInstalledVersion() {
        assertEquals("v1.2.3 · Release", versionLabel("1.2.3"))
    }

    @Test
    fun versionLabel_fallsBackGracefully() {
        assertEquals("Release", versionLabel(null))
        assertEquals("Release", versionLabel("  "))
    }
}