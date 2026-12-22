package com.github.avbox.osc.util
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, manifest = Config.NONE, sdk = [35])
class AgeCertificationTest {
    @Test fun prefersOriginalRegionAndRetainsGlobalLabels() {
        val data = AgeCertification.parse("""{"origin_country":["JP"],"content_ratings":{"results":[{"iso_3166_1":"US","rating":"TV-14"},{"iso_3166_1":"JP","rating":"R15+"},{"iso_3166_1":"DE","rating":"16"}]}}""")
        assertEquals("JP", data.keys.first())
        assertEquals("16", data["DE"])
        assertEquals("R15+", data["JP"])
    }
    @Test fun keepsRegionsSeparate() {
        val data = AgeCertification.parse("""{"release_dates":{"results":[{"iso_3166_1":"US","release_dates":[{"certification":""},{"certification":"PG-13"}]},{"iso_3166_1":"TW","release_dates":[{"certification":"12+"}]}]}}""")
        assertEquals("PG-13", data["US"])
        assertEquals("12+", data["TW"])
    }
    @Test fun readsTelevisionWithoutInventingMissingRegions() {
        val data = AgeCertification.parse("""{"content_ratings":{"results":[{"iso_3166_1":"US","rating":"TV-14"}]}}""")
        assertEquals(mapOf("US" to "TV-14"), data)
        assertTrue(AgeCertification.parse("{}").isEmpty())
    }
    @Test fun ageHintsRequireRecognizedMetadata() {
        assertEquals(-1, AgeCert.infer(false, null))
        assertEquals(-1, AgeCert.infer(false, intArrayOf(99999)))
        assertEquals(1, AgeCert.infer(false, intArrayOf(10764)))
        assertEquals(3, AgeCert.infer(false, intArrayOf(10764, 27)))
        assertEquals(4, AgeCert.infer(true, null))
    }
}
