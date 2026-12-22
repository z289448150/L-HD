package com.github.avbox.osc.sourcedata

import com.github.avbox.osc.bean.MovieSort
import org.junit.Test
import com.github.avbox.osc.util.ShelfPlacement

class AnimeFilterTest {
    @Test fun singleEntryIndependentOfSource() {
        val old = MovieSort.SortData("a","动漫筛选")
        val list = animeSorts(listOf(old, MovieSort.SortData("tv","剧集筛选")))
        check(animeSorts(list).count { it.name == "动漫筛选" } == 1)
        // 源自带动漫筛选时原位替换，位置与源配置一致
        check(list.first().id == ANIME_ID)
        check(list.last().name == "剧集筛选")
        check(animeParams(mapOf("year" to "2024","order" to "score"),2)["tags"] == "动画,2024")
        check(animeParams(emptyMap(),2)["start"] == "20")
    }

    @Test fun visibilityFollowsSourceFilters() {
        // 源没有筛选分区：不写死注入动漫筛选
        val plain = animeSorts(listOf(MovieSort.SortData("mv","电影"), MovieSort.SortData("tv","电视")))
        check(plain.none { it.id == ANIME_ID })
        // 源有电视筛选/电影筛选：跟随它们出现，并排在最后一个筛选分区之后
        val withFilters = animeSorts(listOf(
            MovieSort.SortData("mvf","电影筛选"),
            MovieSort.SortData("tvf","电视筛选"),
            MovieSort.SortData("rank","电影榜单"),
        ))
        check(withFilters.map { it.id } == listOf("mvf", "tvf", ANIME_ID, "rank"))
    }

    @Test fun regionsAndPosterFallback() {
        val anime = animeSorts(listOf(MovieSort.SortData("tv","电视筛选"))).first { it.id == ANIME_ID }
        check(anime.filters.any { it.key == "region" })
        check(animeParams(mapOf("region" to "日本", "year" to "2025"), 1)["tags"] == "动画,日本,2025")
        check(animeParams(mapOf("region" to ""), 1)["tags"] == "动画")
        val raw = """{"items":[{"id":"1","title":"甲","pic":{"normal":"small","large":"big"}},{"id":"2","title":"乙","pic":{"normal":"","large":"fallback"}}]}"""
        check(parseAnimePage(raw,1).movie!!.videoList!!.map { it.pic } == listOf("small","fallback"))
    }

    @Test fun moviePageOmitsPromotions() {
        val page = parseAnimePage("""{"total":500,"items":[{"id":"film_genre_31"},{"id":"123","title":"动画","year":"2024","rating":{"value":8.1},"pic":{"normal":"poster"}}]}""",1)
        check(page.movie!!.pagecount == 25)
        val video = page.movie!!.videoList!!.single()
        check(video.doubanId == "123" && video.pic == "poster" && video.doubanScore == 8.1)
    }

    @Test fun hideAndRepositionOnlyTheInjectedFilter() {
        // L-HD：只有源提供筛选分区时才注入动漫筛选，这里用具名的电视筛选满足注入条件
        val source = listOf(MovieSort.SortData("tvf","电视筛选"), MovieSort.SortData("film","电影"))
        val all = animeSorts(source)
        check(placeAnimeFilter(all, ShelfPlacement(visible = false)) == source)
        check(placeAnimeFilter(all, ShelfPlacement(after = 0)).first().id == ANIME_ID)
        check(placeAnimeFilter(all, ShelfPlacement(after = 1))[1].id == ANIME_ID)
        check(placeAnimeFilter(all, ShelfPlacement(after = 50)).last().id == ANIME_ID)
    }
}
