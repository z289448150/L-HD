package com.github.avbox.osc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.svg.SvgDecoder
import com.github.avbox.osc.util.KV
import com.github.avbox.osc.util.KVKeys
import com.github.avbox.osc.util.net.Http
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class MediaBadgeRule(
    val label: String,
    val pattern: BadgePattern,
    val image: String? = null,
    val group: String = label,
    val id: String = label,
    val aliases: List<String> = emptyList(),
    val ids: List<String> = emptyList(),
    val networks: List<String> = emptyList(),
    val movies: List<String> = emptyList(),
    val groupName:String="",
    val enabledByDefault:Boolean=true,
    val alternateLogo:String?=null,
)

internal fun hiddenMediaBadgeGroup(group: String): Boolean = group.startsWith("jp-") || group in setOf("release-group", "cn-brand", "us-brand")

internal object MediaBadges {
    data class Display(val enabled: Boolean, val player: Boolean, val followControls: Boolean, val cards: Boolean, val hidePartial: Boolean = true)

    var display by mutableStateOf(if(KV.initialized) readDisplay() else Display(true,true,true,true))
        private set
    private data class Library(val urls: List<String>, val selected: String)

    private const val libraryKey = KVKeys.MEDIA_BADGES + "_library"
    private const val legacyUrlKey = KVKeys.MEDIA_BADGES + "_url"
    private const val legacyPackKey = KVKeys.MEDIA_BADGES + "_pack"

    private var library by mutableStateOf(readLibrary())
    val packUrls: List<String> get() = library.urls
    val packUrl: String get() = library.selected

    var revision by mutableStateOf(0)
        private set
    private var imported = emptyList<MediaBadgeRule>()
    private fun packKey(url: String) = KVKeys.MEDIA_BADGES + "_saved:" + url

    internal fun readPack(url: String): String = if(url.isEmpty()) "" else KV.get<String>(packKey(url))
        ?: KV.get(legacyPackKey, "").takeIf { url == KV.get(legacyUrlKey, "") }
        ?: ""

    private fun readLibrary(): Library = runCatching { readSavedLibrary() }.getOrElse { Library(emptyList(), "") }

    private fun readSavedLibrary(): Library {
        val saved = KV.get<String>(libraryKey)
        if (saved != null) {
            val json = JSONObject(saved)
            val urls = json.getJSONArray("urls")
            val entries = List(urls.length()) { urls.getString(it) }
            return Library(entries, json.optString("selected").takeIf { it.isEmpty() || it in entries }.orEmpty())
        }
        val legacy = KV.get(legacyUrlKey, "")
        return Library(listOf(legacy).filter(String::isNotEmpty), legacy)
    }

    private fun saveLibrary(value: Library, rules: List<MediaBadgeRule>) {
        val json = JSONObject().put("urls", JSONArray(value.urls)).put("selected", value.selected)
        check(KV.put(libraryKey, json.toString()))
        imported = rules
        library = value
        revision++
    }

    private val builtIn = listOf(
        "8K" to "\\b(?:8k|4320p?)\\b", "4K" to "\\b(?:4k|uhd|2160p?)\\b",
        "1080p" to "\\b(?:1080[pi]?|fhd)\\b", "720p" to "\\b720p?\\b",
        "WEB-DL" to "\\bweb[ ._-]?dl\\b", "BluRay" to "\\bblu[ ._-]?ray\\b",
        "REMUX" to "\\bremux\\b", "Dolby Vision" to "\\b(?:dolby[ ._-]?vision|dovi|dv)\\b",
        "HDR10+" to "\\bhdr10\\+", "HDR10" to "\\bhdr10\\b", "HDR" to "\\bhdr\\b",
        "H.265" to "\\b(?:hevc|[hx][ ._-]?265)\\b", "H.264" to "\\b(?:avc|[hx][ ._-]?264)\\b",
        "AAC" to "\\baac\\b", "AV1" to "\\bav1\\b", "Atmos" to "\\batmos\\b", "Dolby Digital Plus" to "\\b(?:eac3|ddp)\\b",
        "DTS" to "\\bdts\\b", "10-bit" to "\\b10[ ._-]?bit\\b",
        "SDR" to "\\bsdr\\b", "8-bit" to "\\b8[ ._-]?bit\\b",
        "TrueHD" to "\\btrue[ ._-]?hd\\b", "FLAC" to "\\bflac\\b",
        "Dolby Digital" to "\\b(?:ac[ ._-]?3|dd)(?![p+])\\b",
        "DTS-HD MA" to "\\bdts[ ._-]?hd[ ._-]?(?:ma|master)\\b",
        "7.1" to "(?<![0-9])7[.]1(?![0-9])", "5.1" to "(?<![0-9])5[.]1(?![0-9])",
        "2.0" to "(?<![0-9])2[.]0(?![0-9])", "MKV" to "\\bmkv\\b", "MP4" to "\\bmp4\\b",
    ).map { (label, pattern) -> MediaBadgeRule(label, BadgePattern.compile(pattern), group = if (label.startsWith("HDR")) "HDR" else label) }

    private fun readDisplay() = Display(
        KV.get(KVKeys.MEDIA_BADGES + "_enabled", true),
        KV.get(KVKeys.MEDIA_BADGES + "_player", true),
        KV.get(KVKeys.MEDIA_BADGES + "_controls", true),
        KV.get(KVKeys.MEDIA_BADGES + "_cards", true),
        KV.get(KVKeys.MEDIA_BADGES + "_hide_partial", true),
    )

    fun update(value: Display) {
        check(KV.put(KVKeys.MEDIA_BADGES + "_enabled", value.enabled))
        check(KV.put(KVKeys.MEDIA_BADGES + "_player", value.player))
        check(KV.put(KVKeys.MEDIA_BADGES + "_controls", value.followControls))
        check(KV.put(KVKeys.MEDIA_BADGES + "_cards", value.cards))
        check(KV.put(KVKeys.MEDIA_BADGES + "_hide_partial", value.hidePartial))
        display = value
    }

    suspend fun importPack(input: String) {
        val url = requireNotNull(input.trim().lineSequence().joinToString("") { it.trim() }.toHttpUrlOrNull())
        require(url.isHttps)
        val key = url.toString()
        val rules = downloadPack(key)
        saveLibrary(Library((packUrls + key).distinct(), key), rules)
    }

    suspend fun refreshPack(key: String): Boolean {
        require(key in packUrls && key.toHttpUrlOrNull()?.isHttps == true)
        val old = readPack(key)
        val rules = downloadPack(key, refresh = true)
        if (old == readPack(key)) return false
        if (key == packUrl) {
            imported = rules
        }
        revision++
        return true
    }

    private suspend fun downloadPack(key: String, refresh: Boolean = false): List<MediaBadgeRule> {
        val json = BadgeShelf.index(key, refresh)
        val rules = withContext(Dispatchers.Default) { MediaBadgePackParser.parse(json,key) }
        require(rules.isNotEmpty())
        if (refresh) require(key in packUrls)
        if (!refresh || readPack(key) != json) check(KV.put(packKey(key), json))
        return rules
    }

    suspend fun selectPack(url: String) {
        if (url == packUrl) return
        val rules = if (url.isEmpty()) emptyList() else withContext(Dispatchers.Default) {
            MediaBadgePackParser.parse(readPack(url),url).also { require(it.isNotEmpty()) }
        }
        if (url.isEmpty() || url in packUrls) saveLibrary(library.copy(selected = url), rules)
    }

    fun deletePack(url: String) {
        val selected = url == packUrl
        saveLibrary(
            Library(packUrls - url, if (selected) "" else packUrl),
            if (selected) emptyList() else imported,
        )
        KV.delete(packKey(url))
        if (url == KV.get(legacyUrlKey, "")) {
            KV.delete(legacyPackKey)
            KV.delete(legacyUrlKey)
        }
    }

    internal fun parsePack(json: String): List<MediaBadgeRule> = MediaBadgePackParser.parse(json)

    private val referenceBuiltIn by lazy {
        val context = com.github.avbox.osc.util.AppContextHolder.context()
        if (context == null) emptyList() else runCatching {
            context.assets.open("media_badges_reference.json").bufferedReader().use { MediaBadgePackParser.parse(it.readText(),includeDisabled=true) }
        }.getOrElse {
            com.github.avbox.osc.util.AppLog.e("MediaBadges", it)
            emptyList()
        }
    }

    fun localRules(url:String):List<MediaBadgeRule> =
        if (url.isEmpty()) referenceBuiltIn.ifEmpty { builtIn }
        else if(url==packUrl && imported.isNotEmpty()) imported else MediaBadgePackParser.parse(readPack(url),url)
}
