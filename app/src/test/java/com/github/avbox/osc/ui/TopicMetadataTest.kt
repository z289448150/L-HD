package com.github.avbox.osc.ui

import com.github.avbox.osc.bean.AbsSortJson
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class TopicMetadataTest {
    @Test fun optionalImages() {
        val data = Gson().fromJson("""{"class":[
            {"type_id":"1","type_name":"A","type_logo":"https://example.test/logo.png","cover":"https://example.test/bg.jpg"},
            {"id":"2","name":"B","logo":{},"type_pic":"file:///invalid"}
        ]}""", AbsSortJson::class.java)
        val items = requireNotNull(data.toAbsSortXml().classes?.sortList)
        assertEquals("https://example.test/logo.png", items[0]?.topicLogo)
        assertEquals("https://example.test/bg.jpg", items[0]?.topicCover)
        assertNull(items[1]?.topicLogo)
        assertNull(items[1]?.topicCover)
    }
}
