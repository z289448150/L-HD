package com.github.avbox.osc.runtime.node

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

internal object NodeResponseUrls {
    private const val PREFIX = "js2p://_WEB_"

    fun resolve(body: String, origin: String): String {
        if (!body.contains("js2p")) return body
        val root = JSONTokener(body).nextValue()
        rewrite(root, origin.trimEnd('/'), 0)
        return root.toString()
    }

    private fun rewrite(value: Any?, origin: String, depth: Int) {
        require(depth <= 32) { "Cat response nesting exceeds limit" }
        when (value) {
            is JSONObject -> {
                val keys = value.keys().asSequence().toList()
                for (key in keys) {
                    val item = value.opt(key)
                    if (item is String) value.put(key, item.replace(PREFIX, origin)) else rewrite(item, origin, depth + 1)
                }
            }
            is JSONArray -> for (index in 0 until value.length()) {
                val item = value.opt(index)
                if (item is String) value.put(index, item.replace(PREFIX, origin)) else rewrite(item, origin, depth + 1)
            }
        }
    }
}
