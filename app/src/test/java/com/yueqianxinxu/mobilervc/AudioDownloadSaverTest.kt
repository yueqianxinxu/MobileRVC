package com.yueqianxinxu.mobilervc

import com.yueqianxinxu.mobilervc.data.AudioDownloadSaver
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioDownloadSaverTest {
    @Test
    fun displayName_usesSourceFileName() {
        assertEquals("MobileRVC_123.wav", AudioDownloadSaver.displayNameFor("/tmp/a/MobileRVC_123.wav"))
        assertEquals("voice.m4a", AudioDownloadSaver.displayNameFor("/tmp/voice.m4a"))
    }

    @Test
    fun displayName_hasSafeFallback() {
        assertEquals("MobileRVC_audio.wav", AudioDownloadSaver.displayNameFor("/tmp/"))
    }

    @Test
    fun mimeType_matchesOutputFormats() {
        assertEquals("audio/wav", AudioDownloadSaver.mimeTypeFor("x.wav"))
        assertEquals("audio/mp4", AudioDownloadSaver.mimeTypeFor("x.m4a"))
        assertEquals("audio/mpeg", AudioDownloadSaver.mimeTypeFor("x.mp3"))
        assertEquals("audio/flac", AudioDownloadSaver.mimeTypeFor("x.flac"))
        assertEquals("audio/*", AudioDownloadSaver.mimeTypeFor("x.bin"))
    }

    @Test
    fun publicRelativeDirectory_isDownloadMobileRvc() {
        assertEquals("Download/MobileRVC", AudioDownloadSaver.PUBLIC_RELATIVE_DIRECTORY)
    }
}