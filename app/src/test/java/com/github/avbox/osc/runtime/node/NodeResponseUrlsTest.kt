package com.github.avbox.osc.runtime.node

import android.app.Application
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class NodeResponseUrlsTest {
    private val origin = "http://127.0.0.1:22000"

    @Test fun resolvesPlaybackDanmakuAndSubtitleProxyUrls() {
        val body = """{"url":"js2p://_WEB_/video?id=original","danmaku":"js2p://_WEB_/comments","subs":[{"url":"js2p://_WEB_/subtitle"}]}"""
        val result = JSONObject(NodeResponseUrls.resolve(body, origin))
        assertEquals("$origin/video?id=original", result.getString("url"))
        assertEquals("$origin/comments", result.getString("danmaku"))
        assertEquals("$origin/subtitle", result.getJSONArray("subs").getJSONObject(0).getString("url"))
    }
    @Test fun preservesOriginalEpisodeNamesAndExternalUrls() {
        val original = "file S01E01 HDR" + '$' + "js2p://_WEB_/one#file S01E02" + '$' + "https://example.test/two"
        val body = JSONObject().put("vod_name", "Original title").put("vod_play_url", original).toString()
        val result = JSONObject(NodeResponseUrls.resolve(body, origin))
        assertEquals("Original title", result.getString("vod_name"))
        assertEquals("file S01E01 HDR\$$origin/one#file S01E02\$https://example.test/two", result.getString("vod_play_url"))
    }
    @Test fun ordinaryResponsesStayByteForByteUnchanged() {
        val body = """{ "url": "https://example.test/v.mp4", "parse": 0 }"""
        assertEquals(body, NodeResponseUrls.resolve(body, origin))
    }
}
