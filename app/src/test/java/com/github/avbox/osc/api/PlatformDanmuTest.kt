package com.github.avbox.osc.api

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, manifest = Config.NONE, sdk = [35])
class PlatformDanmuTest {
    @Test fun canonicalPagesOnly() {
        assertEquals("https://www.iqiyi.com/v_abc.html", PlatformPage.parse("http://m.iqiyi.com/v_abc.html?share=1")?.url)
        assertEquals("优酷", PlatformPage.parse("https://v.youku.com/v_show/id_Xabc==.html")?.label)
        assertNull(PlatformPage.parse("https://example.org/stream.m3u8"))
        assertNull(PlatformPage.parse("https://v.qq.com.invalid/x/page/foo.html"))
        assertNull(PlatformPage.parse("https://v.qq.com/x/page/123.m3u8"))
    }
    @Test fun bilibiliChoosesExactPart() = runBlocking {
        val page = PlatformPage.parse("https://www.bilibili.com/video/BV1xx411c7mD?p=2&share=private")!!
        assertFalse(page.url.contains("private"))
        val data = PlatformDanmu.direct(page) { url ->
            if (url.contains("web-interface")) """{"code":0,"data":{"pages":[{"cid":1},{"cid":2}]}}"""
            else {
                assertEquals("https://comment.bilibili.com/2.xml",url)
                """<i><d p="1,1,25,0">测试</d></i>"""
            }
        }
        assertTrue(data!!.contains("测试"))
    }
    @Test fun tencentTimestampAndDuplicates() = runBlocking {
        val page = PlatformPage.parse("https://v.qq.com/x/cover/abc/def.html")!!
        val data = PlatformDanmu.direct(page) { url ->
            if (url.contains("/base/")) """{"segment_index":{"0":{"segment_name":"t/v1/0/30000"}}}"""
            else """{"barrage_list":[{"time_offset":"1250","content":"A&B"},{"time_offset":"1250","content":"A&B"}]}"""
        }
        assertEquals("""<i><d p="1.25,1,25,16777215,0,0,0,0">A&amp;B</d></i>""", data)
    }
}
