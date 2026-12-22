package com.github.avbox.osc.ui

import com.github.avbox.osc.net.sourceRequest
import org.junit.Assert.*
import org.junit.Test

class SourceRequestTest {
    @Test fun handlesBothRequests() {
        for (file in listOf("index.js.md5", "index.js")) {
            val request = sourceRequest("https://demo:p%40ss@example.test/$file?v=1")
            assertEquals("https://example.test/$file?v=1", request.url.toString())
            assertEquals(okhttp3.Credentials.basic("demo","p@ss"), request.header("Authorization"))
        }
    }
    @Test fun plainRequestHasNoCredentials() {
        assertNull(sourceRequest("http://example.test/tv").header("Authorization"))
        assertTrue(runCatching { sourceRequest("http://demo:pass@example.test/tv") }.isFailure)
    }
}
