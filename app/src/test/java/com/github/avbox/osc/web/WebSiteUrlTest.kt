package com.github.avbox.osc.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebSiteUrlTest {
    @Test fun addsHttpsWhenSchemeMissing() {
        assertEquals("https://example.com", normalizeWebUrl("example.com"))
        assertEquals("https://sub.example.com/path?q=1", normalizeWebUrl("  sub.example.com/path?q=1  "))
    }

    @Test fun keepsHttpAndHttps() {
        assertEquals("http://example.com", normalizeWebUrl("http://example.com"))
        assertEquals("https://example.com/a/b", normalizeWebUrl("https://example.com/a/b"))
    }

    @Test fun rejectsUnsupportedOrMalformedUrls() {
        assertNull(normalizeWebUrl(""))
        assertNull(normalizeWebUrl("   "))
        assertNull(normalizeWebUrl("not a url"))
        assertNull(normalizeWebUrl("javascript:alert(1)"))
        assertNull(normalizeWebUrl("file:///sdcard/a.html"))
        assertNull(normalizeWebUrl("content://x/y"))
        assertNull(normalizeWebUrl("https://"))
        assertNull(normalizeWebUrl("https://nodot"))
        assertNull(normalizeWebUrl("https://exa mple.com"))
    }

    @Test fun extractsHostWithoutWww() {
        assertEquals("example.com", webSiteHost("https://www.example.com/a?b=1"))
        assertEquals("coastline.example", webSiteHost("https://coastline.example"))
    }

    @Test fun matchesUrlToSiteHostIncludingSubdomains() {
        val site = WebSite(id = "1", title = "百度", url = "https://www.baidu.com")
        org.junit.Assert.assertTrue(isWebUrlForSite("https://baidu.com/s?wd=1", site))
        org.junit.Assert.assertTrue(isWebUrlForSite("https://m.baidu.com/", site))
        org.junit.Assert.assertTrue(isWebUrlForSite("https://www.baidu.com/s", site))
        org.junit.Assert.assertFalse(isWebUrlForSite("https://www.sogou.com/", site))
        org.junit.Assert.assertFalse(isWebUrlForSite("https://notbaidu.com/", site))
        org.junit.Assert.assertFalse(isWebUrlForSite(null, site))
        org.junit.Assert.assertFalse(isWebUrlForSite("about:blank", site))
    }

    @Test fun siteDerivesTitleMarkAndHost() {
        val site = WebSite(id = "1", title = "海岸线", url = "https://www.coastline.example/path")
        assertEquals("海岸线", site.displayTitle)
        assertEquals("海", site.mark)
        assertEquals("coastline.example", site.host)

        val untitled = WebSite(id = "2", title = " ", url = "https://read.example")
        assertEquals("read.example", untitled.displayTitle)
        assertEquals("r", untitled.mark)
    }
}
