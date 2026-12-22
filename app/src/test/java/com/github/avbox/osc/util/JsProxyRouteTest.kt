package com.github.avbox.osc.util

import org.junit.Assert.assertEquals
import org.junit.Test

class JsProxyRouteTest {
    @Test fun scriptFallbackNameDoesNotOverrideTheLoadedSpiderKey() {
        assertEquals("actual-md5-key", JsProxyRoute.siteKey("actual-md5-key", "script-default-name"))
        assertEquals("actual-md5-key", JsProxyRoute.siteKey("actual-md5-key", null))
    }

    @Test fun preservesMatchingKeysAndStandaloneFallback() {
        assertEquals("same", JsProxyRoute.siteKey("same", "same"))
        assertEquals("provided", JsProxyRoute.siteKey("", "provided"))
    }
}
