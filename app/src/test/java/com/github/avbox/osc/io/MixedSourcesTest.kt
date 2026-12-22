package com.github.avbox.osc.io
import org.junit.Test
import org.junit.Assert.assertEquals
import com.google.gson.JsonParser
class MixedSourcesTest {
    @Test fun mixedConfig() {
        val entries=listOf(MixedSite("py_a","甲","py"),MixedSite("js_b","乙","js"),MixedSite("py_c","丙","py",false))
        val json=JsonParser.parseString(MixedSources.compose(entries,"clan://localhost/mixed")).asJsonObject
        val sites=json.getAsJsonArray("sites")
        assertEquals(2,sites.size())
        assertEquals(3,json.getAsJsonArray("localOrder").size())
        assertEquals("./py_a.py",sites[0].asJsonObject.get("api").asString)
        assertEquals("clan://localhost/mixed/js_b.js",sites[1].asJsonObject.get("api").asString)
        sites.forEach { assertEquals(1,it.asJsonObject.get("searchable").asInt) }
    }
}
