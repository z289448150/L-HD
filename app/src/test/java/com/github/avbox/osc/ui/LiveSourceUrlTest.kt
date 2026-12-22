package com.github.avbox.osc.ui

import android.app.Application
import android.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class LiveSourceUrlTest {
    private val localBase = "http://127.0.0.1:9978/"

    @Test fun directRemoteScriptsDoNotRequireAnEncodedExtParameter() {
        for (url in listOf("https://example.test/Dream.js", "https://example.test/live.py?token=one", "https://example.test/live.m3u")) {
            assertEquals(url, LiveProxyLoader.resolveSourceUrl(url, localBase))
        }
    }

    @Test fun encodedProxyAndLocalScriptsStillResolve() {
        val original = "https://example.test/Dream.js"
        val encoded = Base64.encodeToString(original.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
        assertEquals(original, LiveProxyLoader.resolveSourceUrl("${localBase}proxy?ext=$encoded", localBase))
        assertEquals("${localBase}file/source/Dream.js", LiveProxyLoader.resolveSourceUrl("clan://localhost/source/Dream.js", localBase))
        assertEquals("${localBase}file/sdcard/live.py", LiveProxyLoader.resolveSourceUrl("file:///sdcard/live.py", localBase))
    }
}
