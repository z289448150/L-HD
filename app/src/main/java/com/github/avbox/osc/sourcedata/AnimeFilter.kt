package com.github.avbox.osc.sourcedata

import com.github.avbox.osc.bean.AbsXml
import com.github.avbox.osc.bean.Movie
import com.github.avbox.osc.bean.MovieSort
import com.github.avbox.osc.util.ShelfPlacement
import com.github.avbox.osc.util.net.Http
import com.google.gson.JsonParser
import kotlinx.coroutines.withTimeoutOrNull

internal const val ANIME_ID = "@cattv:anime-filter"
private const val PAGE_SIZE = 20
private val animeRegions = listOf("中国大陆", "日本", "韩国", "美国", "英国", "法国", "中国香港", "中国台湾", "加拿大", "德国")
private val animeName = Regex("(动漫|动画|番剧).*筛选")

internal fun animeSorts(sorts: List<MovieSort.SortData>): List<MovieSort.SortData> {
    val hasContent = sorts.any { it.id != "my0" }
    if (!hasContent) return sorts
    fun isAnimeFilter(sort: MovieSort.SortData) =
        sort.id == ANIME_ID || animeName.containsMatchIn(sort.name.orEmpty())
    val configured = sorts.firstOrNull { it.id != "my0" && isAnimeFilter(it) }
    // 显隐与电视筛选/电影筛选一致：只认源配置里的筛选分区，不无条件写死
    val hasOtherFilter = sorts.any { it.id != "my0" && !isAnimeFilter(it) && it.name.orEmpty().contains("筛选") }
    if (configured == null && !hasOtherFilter) return sorts
    fun option(id: String, label: String, choices: LinkedHashMap<String,String>) =
        MovieSort.SortFilter().apply { key = id; name = label; values = choices }
    val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    val years = linkedMapOf("" to "全部年份")
    for (y in year downTo 1980) years[y.toString()] = y.toString()
    fun buildAnime(): MovieSort.SortData = MovieSort.SortData(ANIME_ID, "动漫筛选").apply {
        configured?.let {
            sort = it.sort
            topicCover = it.topicCover
            topicLogo = it.topicLogo
            flag = it.flag
        }
        filters.add(option("order", "排序", linkedMapOf("hot" to "热度", "new" to "最新", "score" to "评分")))
        filters.add(option("format", "形式", linkedMapOf("tv" to "剧集", "movie" to "电影")))
        filters.add(option("region", "地区", linkedMapOf("" to "全部地区").apply {
            animeRegions.forEach { put(it, it) }
        }))
        filters.add(option("year", "年份", years))
    }
    val result = ArrayList<MovieSort.SortData>(sorts.size + 1)
    var replaced = false
    for (sort in sorts) {
        if (sort.id == "my0") {
            result.add(sort)
        } else if (isAnimeFilter(sort)) {
            // 源自带动漫筛选：原位替换成内置实现，保留它原本的显隐与排序位置
            if (!replaced) {
                result.add(buildAnime())
                replaced = true
            }
        } else {
            result.add(sort)
        }
    }
    if (replaced) return result
    // 源没有动漫筛选但有电视筛选/电影筛选：插在最后一个筛选分区之后
    val position = result.indexOfLast { it.id != "my0" && it.name.orEmpty().contains("筛选") } + 1
    result.add(position.coerceAtLeast(0), buildAnime())
    return result
}

internal fun placeAnimeFilter(sorts: List<MovieSort.SortData>, placement: ShelfPlacement): List<MovieSort.SortData> {
    val anime = sorts.firstOrNull { it.id == ANIME_ID } ?: return sorts
    if (placement.visible && placement.after == null) return sorts
    val remaining = sorts.filterNot { it.id == ANIME_ID }.toMutableList()
    if (placement.visible) {
        val at = placement.after?.takeIf { it >= 0 }?.coerceAtMost(remaining.size) ?: remaining.size
        remaining.add(at, anime)
    }
    return remaining
}

internal fun animeParams(selection: Map<String, String>, page: Int): Map<String,String> {
    val year = selection["year"]?.toIntOrNull()?.takeIf { it in 1980..2100 }
    val order = when (selection["order"]) {
        "score" -> "S"
        "new" -> "R"
        else -> "U"
    }
    return mapOf("start" to ((page - 1).coerceAtLeast(0) * PAGE_SIZE).toString(),
        "count" to PAGE_SIZE.toString(), "sort" to order,
        "tags" to listOfNotNull("动画", selection["region"]?.takeIf { it in animeRegions }, year).joinToString(","))
}

private val animeCache by lazy { android.util.LruCache<String, String>(18) }

internal suspend fun animePage(selection: Map<String,String>, page: Int): AbsXml {
    val type = if (selection["format"] == "movie") "movie" else "tv"
    return doubanPage(type, animeParams(selection, page), page)
}

internal suspend fun doubanPage(type: String, query: Map<String, String>, page: Int, refresh: Boolean = false): AbsXml {
    val key = "$type/$query"
    val raw = animeCache.get(key)?.takeUnless { refresh } ?: withTimeoutOrNull(6000) {
        Http.once("https://m.douban.com/rexxar/api/v2/$type/recommend") {
            headers("Referer", "https://m.douban.com/")
            params(query)
        }
    }
        ?: error("Douban timeout")
    val result = parseAnimePage(raw, page)
    if (!result.movie?.videoList.isNullOrEmpty()) animeCache.put(key, raw)
    return result
}

internal fun parseAnimePage(raw: String, page: Int): AbsXml {
    val response = JsonParser.parseString(raw).asJsonObject
    val rows = response.getAsJsonArray("items")
    val result = Movie().apply {
        this.page = page
        pagesize = PAGE_SIZE
        recordcount = response.get("total")?.asInt ?: rows.size()
        pagecount = (recordcount + PAGE_SIZE - 1) / PAGE_SIZE
        videoList = rows.mapNotNull { item ->
            val row = item.asJsonObject
            val subject = row.get("id")?.takeIf { it.isJsonPrimitive }?.asString
                ?.takeIf { it.toLongOrNull() != null } ?: return@mapNotNull null
            val title = row.get("title")?.takeIf { it.isJsonPrimitive }?.asString
                ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Movie.Video().apply {
                id = "msearch:douban:$subject"
                doubanId = subject
                name = title
                year = row.get("year")?.takeIf { it.isJsonPrimitive }?.asString?.toIntOrNull() ?: 0
                val pictures = row.get("pic")?.takeIf { it.isJsonObject }?.asJsonObject
                pic = listOf(pictures?.get("normal"), pictures?.get("small"), pictures?.get("large"), row.get("cover_url"))
                    .firstNotNullOfOrNull { it?.takeIf { value -> value.isJsonPrimitive }?.asString?.takeIf(String::isNotBlank) }
                doubanScore = row.get("rating")?.takeIf { it.isJsonObject }?.asJsonObject?.get("value")?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()
            }
        }.distinctBy { it.id }.toMutableList()
    }
    return AbsXml().apply { movie = result }
}
