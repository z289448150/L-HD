package com.github.avbox.osc.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object RatingDisplaySettings {
    val platforms = listOf("imdb", "tmdb", "douban", "trakt", "tomatoes", "popcorn", "metacritic")
    private var hidden by mutableStateOf(KV.get("rating_display_hidden", "").split(',').filter { it in platforms }.toSet())
    private var savedOrder by mutableStateOf(KV.get("rating_display_order", "").split(',').filter { it in platforms }.distinct())
    val order: List<String> get() = savedOrder + platforms.filter { it !in savedOrder }
    fun visible(platform: String): Boolean = platform !in hidden
    fun setVisible(platform: String, visible: Boolean) {
        if (platform !in platforms) return
        val next = if (visible) hidden - platform else hidden + platform
        if (KV.put("rating_display_hidden", next.joinToString(","))) hidden = next
    }
    var percent by mutableStateOf(KV.get("rating_icon_percent", 100).coerceIn(80, 140))
        private set

    fun setSize(value: Int) {
        val next = value.coerceIn(80, 140)
        if (next != percent && KV.put("rating_icon_percent", next)) percent = next
    }

    fun move(platform: String, target: Int) {
        val next = order.toMutableList()
        if (target !in next.indices || next[target] == platform || !next.remove(platform)) return
        next.add(target, platform)
        if (KV.put("rating_display_order", next.joinToString(","))) savedOrder = next
    }
}
