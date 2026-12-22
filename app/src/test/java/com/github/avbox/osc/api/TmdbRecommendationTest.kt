package com.github.avbox.osc.api

import org.junit.Assert.*
import org.junit.Test

class TmdbRecommendationTest {
    @Test fun movieEndpointSuppliesItsMediaTypeAndDeduplicates() {
        val body = """{"results":[{"id":12,"title":"Movie","poster_path":"/a.jpg"},{"id":12,"title":"Movie","poster_path":"/a.jpg"},{"id":0,"title":"Invalid"}]}"""
        val hits = TmdbApi.parseRecommendationHits(body, "movie")
        assertEquals(1, hits.size)
        assertEquals("movie", hits.single().mediaType)
    }
    @Test fun tvMetadataIsNotTreatedAsMovieOrPlaybackUrl() {
        val body = """{"results":[{"id":20,"name":"Series","poster_path":"/b.jpg","first_air_date":"2020-01-01"}]}"""
        val hit = TmdbApi.parseRecommendationHits(body, "tv").single()
        assertEquals("Series", hit.title)
        assertEquals("tv", hit.mediaType)
        assertEquals(2020, hit.year)
        assertTrue(TmdbApi.parseRecommendationHits(body, "person").isEmpty())
    }
}
