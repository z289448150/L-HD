package com.github.avbox.osc.api

import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Only forward canonical public episode pages, never CDN URLs or playback credentials. */
internal data class PlatformPage(val label: String, val url: String, val video: String = "", val part: Int = 1) {
    companion object {
        fun parse(raw: String?): PlatformPage? {
            val uri = runCatching { URI(raw?.trim().orEmpty()) }.getOrNull() ?: return null
            if (uri.scheme !in listOf("http", "https") || uri.userInfo != null || uri.port != -1) return null
            val path = uri.rawPath?.trimEnd('/') ?: return null
            return when (uri.host?.lowercase()) {
                "www.bilibili.com", "m.bilibili.com", "bilibili.com" -> {
                    val id = path.substringAfterLast('/')
                    if (path.matches(Regex("/bangumi/play/ep[0-9]+"))) return PlatformPage("哔哩哔哩", "https://www.bilibili.com$path")
                    if (!path.matches(Regex("/video/(BV[A-Za-z0-9]{10}|av[0-9]+)"))) return null
                    val page = uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("p=") }
                    val part = if (page == null) 1 else page.drop(2).toIntOrNull()?.takeIf { it > 0 } ?: return null
                    PlatformPage("哔哩哔哩", "https://www.bilibili.com$path?p=$part", id, part)
                }
                "v.qq.com" -> {
                    if (!path.matches(Regex("/x/(cover/[A-Za-z0-9]+|page)/[A-Za-z0-9]+[.]html"))) return null
                    PlatformPage("腾讯视频", "https://v.qq.com$path", path.substringAfterLast('/').removeSuffix(".html"))
                }
                "www.mgtv.com","m.mgtv.com" -> if(path.matches(Regex("/b/[0-9]+/[0-9]+[.]html")))
                    PlatformPage("芒果TV","https://www.mgtv.com$path") else null
                "www.iqiyi.com", "m.iqiyi.com" -> if (path.matches(Regex("/v_[A-Za-z0-9]+[.]html")))
                    PlatformPage("爱奇艺", "https://www.iqiyi.com$path") else null
                "v.youku.com" -> if (path.matches(Regex("/v_show/id_[A-Za-z0-9=_-]+[.]html")))
                    PlatformPage("优酷", "https://v.youku.com$path") else null
                else -> null
            }
        }
    }
}

internal object PlatformDanmu {
    suspend fun direct(page: PlatformPage, get: suspend (String) -> String): String? {
        if (page.video.isEmpty()) return null
        if (page.label == "哔哩哔哩") {
            val query = if (page.video.startsWith("BV")) "bvid=" + page.video else "aid=" + page.video.drop(2)
            val body = JSONObject(get("https://api.bilibili.com/x/web-interface/view?$query"))
            if (body.optInt("code", -1) != 0) return null
            val cid = body.optJSONObject("data")?.optJSONArray("pages")?.optJSONObject(page.part - 1)
                ?.optLong("cid")?.takeIf { it > 0 } ?: return null
            return get("https://comment.bilibili.com/$cid.xml").let { it.substringAfter("<i>", "").substringBefore("</i>") }
                .takeIf { it.contains("<d p=") }?.let { "<i>$it</i>" }
        }
        if (page.label != "腾讯视频") return null
        val base = "https://dm.video.qq.com/barrage"
        val index = JSONObject(get("$base/base/${page.video}")).optJSONObject("segment_index") ?: return null
        val names = index.keys().asSequence().sortedBy { it.toLongOrNull() ?: Long.MAX_VALUE }
            .mapNotNull { index.optJSONObject(it)?.optString("segment_name") }
            .filter { it.matches(Regex("[a-zA-Z0-9_-]+(/[a-zA-Z0-9_-]+)*")) }.distinct().take(240).toList()
        val lines = linkedSetOf<String>()
        withTimeoutOrNull(9000L) {
            var misses = 0
            for (name in names) {
                if (lines.size >= 15000 || misses >= 3) break
                try {
                    val items = JSONObject(get("$base/segment/${page.video}/$name")).optJSONArray("barrage_list") ?: continue
                    misses = 0
                    for (i in 0 until items.length()) {
                        val item = items.optJSONObject(i) ?: continue
                        val time = item.optLong("time_offset", -1)
                        val text = item.optString("content").trim().take(500)
                        if (time < 0 || text.isBlank()) continue
                        val safe = text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
                        lines.add("""<d p="${time / 1000.0},1,25,16777215,0,0,0,0">$safe</d>""")
                        if (lines.size >= 15000) break
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { misses++ }
            }
        }
        return if (lines.isEmpty()) null else lines.joinToString("", "<i>", "</i>")
    }
}
