package com.github.avbox.osc.util

internal object JsProxyRoute {
    fun siteKey(hostKey: String, requestedKey: String?): String = hostKey.ifEmpty { requestedKey.orEmpty() }
}
