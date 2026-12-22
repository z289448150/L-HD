package com.github.avbox.osc.api
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, manifest = Config.NONE, sdk = [35])
class TmdbLegacyCacheTest {
    @Test fun cachedDetailWithoutCertificationsCanBeCopied() {
        val old = """{"overview":"legacy","rating":8.0,"genres":[],"cast":[],"seasons":[]}"""
        val value = requireNotNull(TmdbPoster.decodeDetailValue(old)).copy(tmdbId = 42, mediaType = "movie")
        assertEquals(42, value.tmdbId)
        assertTrue(value.certifications.orEmpty().isEmpty())
    }
}
