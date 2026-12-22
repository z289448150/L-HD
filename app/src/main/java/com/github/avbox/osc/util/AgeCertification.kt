package com.github.avbox.osc.util

import org.json.JSONObject

internal object AgeCertification {
    fun parse(json: String): Map<String, String> = runCatching {
        val root = JSONObject(json)
        val result = mutableMapOf<String, String>()
        for (field in listOf("release_dates", "content_ratings")) {
            val entries = root.optJSONObject(field)?.optJSONArray("results") ?: continue
            for (i in 0 until entries.length()) {
                val item = entries.optJSONObject(i) ?: continue
                val region = item.optString("iso_3166_1")
                if (!region.matches(Regex("[A-Z]{2}")) || result.containsKey(region)) continue
                val dates = item.optJSONArray("release_dates")
                val values = if (dates == null) listOf(item.optString("rating")) else
                    (0 until dates.length()).map { dates.optJSONObject(it)?.optString("certification").orEmpty() }
                values.firstOrNull { it.isNotBlank() && it !in listOf("NR", "UR", "Unrated") }?.let { result[region] = it }
            }
        }
        val origin = mutableListOf<String>()
        root.optJSONArray("origin_country")?.let { list ->
            for (i in 0 until list.length()) origin += list.optString(i)
        }
        root.optJSONArray("production_countries")?.let { list ->
            for (i in 0 until list.length()) origin += list.optJSONObject(i)?.optString("iso_3166_1").orEmpty()
        }
        val ordered = linkedMapOf<String, String>()
        (origin + listOf("US", "TW") + result.keys).distinct().forEach { key ->
            result[key]?.let { ordered[key] = it }
        }
        ordered
    }.getOrDefault(emptyMap())
}
