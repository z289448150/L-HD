package com.github.avbox.osc.api

import org.junit.Test
import org.junit.Assert.assertEquals

class DoubanSuggestionTest {
    @Test fun similarWhenRecommendationEmpty() {
        val raw="""{"id":1,"recommendations":{"results":[]},"similar":{"results":[{"id":1,"title":"当前","poster_path":"/a"},{"id":2,"title":"其他","poster_path":"/b"},{"id":2,"title":"其他","poster_path":"/b"}]}}"""
        assertEquals(2,TmdbApi.parseDetail(raw)!!.suggestions!!.single().id)
    }
    @Test fun sitePosterPreservesHeadersAndYear() {
        val hit=DoubanSuggestion("tmdb-1","示例","old",year=2023)
        fun row(y:Int)=com.github.avbox.osc.bean.Movie.Video().apply {
            name="示例"; year=y; pic="https://example.org/$y.jpg@Referer=https://example.org/"
        }
        assertEquals(row(2023).pic,stationPoster(hit,listOf(row(2024),row(2023))))
        assertEquals(null,stationPoster(hit,listOf(row(2024))))
    }

    @Test fun fallbackRequiresUnambiguousMatch() {
        val row="""{"title":"示例","type":"movie","id":"123","year":"2023","img":"https://img3.doubanio.com/a.jpg"}"""
        val hit=DoubanSuggestion("tmdb-1","示例","old",year=2023)
        assertEquals("https://img3.doubanio.com/a.jpg",selectCover("[$row]",hit))
        assertEquals(null,selectCover("[$row]",hit.copy(year=2024)))
        assertEquals(null,selectCover("[$row,$row]",hit))
        assertEquals(null,selectCover("[$row]",hit.copy(id="124")))
    }

    @Test fun smallPosterAndBackup() {
        val raw="""[{"id":"1292720","title":"阿甘正传","pic":{"large":"https://example.org/l","normal":"https://example.org/s"}}]"""
        val hit=parseDoubanRecommendations(raw,"1").single()
        assertEquals("https://example.org/s",hit.posterPath)
        assertEquals("https://example.org/l",hit.backup)
    }
    @Test fun rolesAndRecommendations(){
        val raw="""{"id":1,"credits":{"cast":[{"name":"张三","character":"小明","profile_path":"/a.jpg"}]},"recommendations":{"results":[{"id":2,"title":"示例","poster_path":"/p.jpg"}]}}"""
        val detail=TmdbApi.parseDetail(raw)!!
        assertEquals("小明",detail.cast.single().character)
        assertEquals("示例",detail.suggestions!!.single().title)
    }
    @Test fun filtersAndDeduplicates() {
        val row="""{"id":"1292720","title":"阿甘正传","pic":{"large":"https://example.org/poster.jpg"}}"""
        val raw="""[$row,$row,{},{"id":"1292052","title":"当前","cover_url":"https://example.org/p"}]"""
        assertEquals("阿甘正传",parseDoubanRecommendations(raw,"1292052").single().title)
        assertEquals(0,parseDoubanRecommendations(raw,"1292052").count { it.id=="1292052" })
    }
}
