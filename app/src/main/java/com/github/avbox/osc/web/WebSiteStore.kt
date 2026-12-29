package com.github.avbox.osc.web

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 站点库持久化：独立 SharedPreferences("lhd_web")，不读写宿主 KV。
 * JSON 结构：
 *   sites   -> [{"id","title","url","tint","default"}]
 *   state   -> {"selectedId":"...","lastUrls":{"<id>":"<url>"}}
 */
internal class WebSiteStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var sites by mutableStateOf(loadSites())
        private set

    var selectedId by mutableStateOf(loadSelectedId())
        private set

    private val lastUrls: MutableMap<String, String> = loadLastUrls()

    val selected: WebSite?
        get() = sites.firstOrNull { it.id == selectedId } ?: sites.firstOrNull()

    init {
        if (sites.isNotEmpty() && sites.none { it.id == selectedId }) {
            selectedId = (sites.firstOrNull { it.isDefault } ?: sites.first()).id
            persistState()
        }
    }

    fun select(id: String) {
        if (sites.any { it.id == id } && selectedId != id) {
            selectedId = id
            persistState()
        }
    }

    /** @throws IllegalArgumentException 当 URL 不合法 */
    fun add(title: String, url: String): WebSite {
        val normalized = normalizeWebUrl(url) ?: throw IllegalArgumentException("invalid url")
        val first = sites.isEmpty()
        val site = WebSite(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifBlank { webSiteHost(normalized) },
            url = normalized,
            tintIndex = sites.size % WebSiteTints.size,
            isDefault = first,
        )
        sites = sites + site
        if (selectedId == null) selectedId = site.id
        persistSites()
        persistState()
        return site
    }

    fun update(id: String, title: String, url: String) {
        val normalized = normalizeWebUrl(url) ?: throw IllegalArgumentException("invalid url")
        sites = sites.map { site ->
            if (site.id == id) {
                site.copy(
                    title = title.trim().ifBlank { webSiteHost(normalized) },
                    url = normalized,
                )
            } else site
        }
        persistSites()
        val current = selectedId
        if (current == null || sites.none { it.id == current }) {
            selectedId = sites.firstOrNull()?.id
            persistState()
        }
    }

    fun remove(id: String) {
        val removed = sites.firstOrNull { it.id == id } ?: return
        val remaining = sites.filterNot { it.id == id }
        sites = if (removed.isDefault && remaining.isNotEmpty()) {
            remaining.mapIndexed { index, site -> site.copy(isDefault = index == 0) }
        } else remaining
        lastUrls.remove(id)
        if (selectedId == id) {
            selectedId = (sites.firstOrNull { it.isDefault } ?: sites.firstOrNull())?.id
        }
        persistSites()
        persistState()
    }

    fun setDefault(id: String) {
        if (sites.none { it.id == id }) return
        sites = sites.map { it.copy(isDefault = it.id == id) }
        persistSites()
    }

    fun selectDefault(site: WebSite): WebSite {
        if (!site.isDefault && sites.any { it.id == site.id }) {
            sites = sites.map { it.copy(isDefault = it.id == site.id) }
            persistSites()
        }
        return site
    }

    fun lastUrlFor(id: String): String? = lastUrls[id]

    fun rememberUrl(id: String, url: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        if (lastUrls[id] == url) return
        lastUrls[id] = url
        persistState()
    }

    fun forgetUrl(id: String) {
        if (lastUrls.remove(id) != null) persistState()
    }

    // ---------------- persistence ----------------

    private fun loadSites(): List<WebSite> {
        val raw = prefs.getString(KEY_SITES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = ArrayList<WebSite>(array.length())
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val url = normalizeWebUrl(o.optString("url")) ?: continue
                val title = o.optString("title").ifBlank { webSiteHost(url) }
                list += WebSite(
                    id = id,
                    title = title,
                    url = url,
                    tintIndex = o.optInt("tint", 0).coerceAtLeast(0),
                    isDefault = o.optBoolean("default", false),
                )
            }
            if (list.isNotEmpty() && list.none { it.isDefault }) {
                list[0] = list[0].copy(isDefault = true)
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadSelectedId(): String? {
        val state = loadState() ?: return null
        return state.optString("selectedId").takeIf { it.isNotBlank() }
    }

    private fun loadLastUrls(): MutableMap<String, String> {
        val result = mutableMapOf<String, String>()
        val urls = loadState()?.optJSONObject("lastUrls") ?: return result
        urls.keys().forEach { key ->
            val value = urls.optString(key)
            if (value.startsWith("http://") || value.startsWith("https://")) result[key] = value
        }
        return result
    }

    private fun loadState(): JSONObject? = try {
        prefs.getString(KEY_STATE, null)?.let(::JSONObject)
    } catch (_: Exception) {
        null
    }

    private fun persistSites() {
        val array = JSONArray()
        sites.forEach { site ->
            array.put(
                JSONObject()
                    .put("id", site.id)
                    .put("title", site.title)
                    .put("url", site.url)
                    .put("tint", site.tintIndex)
                    .put("default", site.isDefault)
            )
        }
        prefs.edit().putString(KEY_SITES, array.toString()).apply()
    }

    private fun persistState() {
        val urls = JSONObject()
        lastUrls.forEach { (key, value) -> urls.put(key, value) }
        val state = JSONObject()
            .put("selectedId", selectedId ?: "")
            .put("lastUrls", urls)
        prefs.edit().putString(KEY_STATE, state.toString()).apply()
    }

    companion object {
        const val PREFS_NAME = "lhd_web"
        private const val KEY_SITES = "sites"
        private const val KEY_STATE = "state"
    }
}
