package com.github.avbox.osc.web

import androidx.compose.ui.graphics.Color
import java.net.URI

/**
 * 网页模块的站点数据模型与 URL 工具。
 * 此文件属于独立模块（com.github.avbox.osc.web），不依赖宿主业务代码，
 * 便于后续整体迁入模块化插件。
 */
internal data class WebSite(
    val id: String,
    val title: String,
    val url: String,
    val tintIndex: Int = 0,
    val isDefault: Boolean = false,
) {
    val displayTitle: String get() = title.ifBlank { webSiteHost(url) }
    val host: String get() = webSiteHost(url)
    val mark: String get() = displayTitle.trim().take(1).ifBlank { "网" }
}

private val schemePattern = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")

/**
 * 规范化并校验用户输入的网址；非法返回 null。
 * - 省略协议时自动补 https://
 * - 只接受 http / https
 * - 拒绝空白、无主机名、无点号的裸词（localhost 除外）
 */
internal fun normalizeWebUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.any { it.isWhitespace() }) return null
    val candidate = if (schemePattern.containsMatchIn(trimmed)) trimmed else "https://$trimmed"
    val uri = try {
        URI(candidate)
    } catch (_: Exception) {
        return null
    }
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null
    val host = uri.host?.lowercase() ?: return null
    if (host.isBlank()) return null
    if (!host.contains('.') && host != "localhost") return null
    if (!hostPattern.matches(host)) return null
    return candidate
}

private val hostPattern = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)*$")

internal fun webSiteHost(url: String): String {
    val host = try {
        URI(url).host
    } catch (_: Exception) {
        null
    }
    return (host ?: url
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/'))
        .removePrefix("www.")
        .ifBlank { url }
}

/** 判断 URL 是否属于该站点（含子域名，忽略 www 前缀）。 */
internal fun isWebUrlForSite(url: String?, site: WebSite): Boolean {
    if (url.isNullOrBlank() || !url.startsWith("http")) return false
    val host = webSiteHost(url).lowercase()
    val siteHost = site.host.lowercase()
    if (host.isBlank() || siteHost.isBlank()) return false
    return host == siteHost || host.endsWith(".$siteHost") || siteHost.endsWith(".$host")
}

internal val WebSiteTints: List<List<Color>> = listOf(
    listOf(Color(0xFF2A8AA0), Color(0xFF124B63)),
    listOf(Color(0xFF4C7BE8), Color(0xFF2A46B8)),
    listOf(Color(0xFFE39A62), Color(0xFFA85A2E)),
    listOf(Color(0xFF5BAA8B), Color(0xFF256652)),
    listOf(Color(0xFF8B6FD8), Color(0xFF4D3AA8)),
)

internal fun webSiteTint(index: Int): List<Color> = WebSiteTints[index.mod(WebSiteTints.size)]
