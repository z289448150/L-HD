package com.github.avbox.osc.bean

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

internal object DanmuSearchResponse {
    fun resolve(body: String?, responseUrl: String? = null): String {
        val text = body?.trimStart('\ufeff', ' ', '\n', '\r', '\t').orEmpty().trimEnd()
        if (text.startsWith("<") || text.startsWith("http://") || text.startsWith("https://") || text.startsWith("file://")) return text
        if (text.firstOrNull() !in listOf('{', '[')) return ""
        val value = JSONTokener(text).nextValue()
        val url = findUrl(value, 0, responseUrl)
        if (url != null) return url
        return if (DanmuJsonReader.read(text).isNotEmpty()) text else ""
    }

    private fun findUrl(value: Any?, depth: Int, responseUrl: String?): String? {
        if (depth > 4) return null
        if (value is String) {
            val path = value.trim()
            if (path.startsWith("https://") || path.startsWith("http://") || path.startsWith("file://")) return path
            if (responseUrl != null && (path.startsWith("/") || path.startsWith("./") || path.startsWith("../"))) {
                return runCatching { java.net.URI(responseUrl).resolve(path).takeIf { it.scheme in listOf("http", "https") }?.toASCIIString() }.getOrNull()
            }
            return null
        }
        if (value is JSONObject) {
            for (key in listOf("url", "danmaku", "data", "list", "results")) findUrl(value.opt(key), depth + 1, responseUrl)?.let { return it }
        } else if (value is JSONArray) {
            for (index in 0 until value.length()) findUrl(value.opt(index), depth + 1, responseUrl)?.let { return it }
        }
        return null
    }
}
