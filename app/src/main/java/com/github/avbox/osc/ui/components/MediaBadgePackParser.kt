package com.github.avbox.osc.ui.components

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import org.json.JSONArray

internal object MediaBadgePackParser {
    fun parse(json: String, base:String?=null,includeDisabled:Boolean=false): List<MediaBadgeRule> {
        require(json.length <= 2_000_000)
        val source = json.trim().removePrefix("\uFEFF")
        val names=mutableMapOf<String,String>()
        val filters = if (source.startsWith("[")) JSONArray(source) else {
            val root = JSONObject(source)
            val groups=root.optJSONArray("groups") ?: root.optJSONObject("data")?.optJSONArray("groups")
            if(groups!=null) for(i in 0 until groups.length()){
                val group=groups.optJSONObject(i) ?: continue
                names[group.optString("id")]=group.optString("name")
            }
            root.optJSONArray("filters") ?: root.optJSONArray("rules")
                ?: root.optJSONArray("badges") ?: root.optJSONObject("data")?.optJSONArray("filters")
                ?: throw IllegalArgumentException("Unsupported badge pack structure")
        }
        return (0 until minOf(filters.length(), 3_000)).mapNotNull { index ->
            val item = filters.optJSONObject(index) ?: return@mapNotNull null
            if (!includeDisabled && !item.optBoolean("isEnabled", true)) return@mapNotNull null
            val label = item.optString("name").ifBlank { item.optString("label") }.trim().take(40)
            val raw = item.optString("pattern").ifBlank { item.optString("regex") }
            fun list(field:String):List<String> {
                val arr = item.optJSONArray(field) ?: return emptyList()
                return List(minOf(100,arr.length())) { arr.optString(it) }.filter { it.isNotBlank() }
            }
            val aliases = list("aliases")
            val ids = list("tmdbIds") + list("companyIds") + list("networkIds")
            if (label.isEmpty() || raw.length > 2000 || (raw.isEmpty() && aliases.isEmpty() && ids.isEmpty())) return@mapNotNull null
            val pattern = runCatching { BadgePattern.compile(raw.ifBlank { "(?!)" }) }.getOrNull() ?: return@mapNotNull null
            val rawImage = item.optString("imageURL").ifBlank { item.optString("imageUrl") }
                .ifBlank { item.optString("image") }.trim()
            val image = (rawImage.toHttpUrlOrNull() ?: rawImage.takeIf { it.isNotBlank() }?.let { base?.toHttpUrlOrNull()?.resolve(it) })?.takeIf { it.isHttps }?.toString()
            MediaBadgeRule(label, pattern, image, item.optString("groupId").ifBlank { item.optString("category").ifBlank { label } },
                item.optString("id").ifBlank { label },aliases,list("companyIds"),list("networkIds"),list("tmdbIds"),names[item.optString("groupId")].orEmpty(),item.optBoolean("isEnabled",true))
        }
    }

}
