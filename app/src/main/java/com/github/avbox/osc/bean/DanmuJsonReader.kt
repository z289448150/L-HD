package com.github.avbox.osc.bean

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

internal object DanmuJsonReader {
    fun read(source: String, dandanFormat: Boolean = false): List<Danmu.Data> =
        comments(JSONTokener(source).nextValue(), 0)?.let { array ->
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val text = listOf("m", "text", "content").firstNotNullOfOrNull { key ->
                        (item.opt(key) as? String)?.takeIf { it.isNotEmpty() }
                    } ?: continue
                    val p = item.optString("p", "").split(',')
                    val parameter = if (p.size >= 3) {
                        val dandan = p.size < 8 && (dandanFormat || item.has("m") || p.size == 3 || (p[2].toDoubleOrNull() ?: 0.0) > 200)
                        buildParameter(p[0].toDoubleOrNull(), p[1].toIntOrNull(),
                            if (dandan) 25.0 else p.getOrNull(2)?.toDoubleOrNull(),
                            if (dandan) p[2] else p.getOrNull(3))
                    } else {
                        val time = if (item.has("progress")) item.optDouble("progress", Double.NaN) / 1000 else item.optDouble("time", Double.NaN)
                        buildParameter(time, item.optInt("mode", item.optInt("type", 1)),
                            item.optDouble("fontsize", item.optDouble("size", 25.0)), item.opt("color")?.toString())
                    } ?: continue
                    add(Danmu.Data(parameter, text))
                }
            }
        }.orEmpty()

    private fun comments(value: Any?, depth: Int): JSONArray? {
        if (depth > 4) return null
        if (value is JSONArray) return value
        if (value is JSONObject) {
            for (key in listOf("comments", "data", "list", "danmaku", "danmukus")) {
                comments(value.opt(key), depth + 1)?.let { return it }
            }
        }
        if (value is String && value.trimStart().firstOrNull() in listOf('{', '[')) {
            return comments(JSONTokener(value).nextValue(), depth + 1)
        }
        return null
    }

    private fun buildParameter(time: Double?, mode: Int?, size: Double?, color: String?): String? {
        if (time == null || !time.isFinite() || time < 0 || mode == null || mode !in 1..8) return null
        val font = size?.takeIf { it.isFinite() && it > 0 }?.coerceIn(4.0, 200.0) ?: 25.0
        val rgb = color?.trim()?.let {
            when {
                it.startsWith('#') -> it.drop(1).toLongOrNull(16)
                it.startsWith("0x", true) -> it.drop(2).toLongOrNull(16)
                else -> it.toLongOrNull()
            }
        }?.and(0xffffff) ?: 0xffffff
        return "$time,$mode,$font,$rgb"
    }
}
