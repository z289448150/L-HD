package com.github.avbox.osc.bean

import android.app.Application
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class DanmuJsonReaderTest {
    @Test fun dandanColorDoesNotBecomeAnEnormousFontSize() {
        val data = Danmu.fromXml("""{"comments":[{"p":"12.5,1,16711680,1234","m":"original & text"}]}""").getData().single()
        assertEquals("12.5,1,25.0,16711680", data.getParam())
        assertEquals("original & text", data.getText())
    }
    @Test fun bilibiliJsonPreservesFontAndColor() {
        val data = DanmuJsonReader.read("""[{"p":"1.5,5,36,16777215,0,0,user,0","m":"top"}]""").single()
        assertEquals("1.5,5,36.0,16777215", data.getParam())
    }
    @Test fun nestedAndExplicitTimeFieldsAreRecognized() {
        val data = DanmuJsonReader.read("""{"data":{"list":[{"progress":1250,"mode":4,"color":"#00ff00","content":"bottom"}]}}""").single()
        assertEquals("1.25,4,25.0,65280", data.getParam())
    }
    @Test fun invalidRecordsDoNotDiscardOtherComments() {
        val data = DanmuJsonReader.read("""{"data":[null,{"p":"NaN,1,16777215,u","m":"bad"},{"p":"-1,1,16777215,u","m":"bad"},{"p":"2,1,255,u","m":"valid"}]}""")
        assertEquals(1, data.size)
        assertEquals("valid", data.single().getText())
    }
    @Test fun nestedAddressesAndInlineCommentsAreAccepted() {
        assertEquals("https://example.test/d.xml?token=original", DanmuSearchResponse.resolve("""{"data":{"url":"https://example.test/d.xml?token=original"}}"""))
        val comments = """{"data":{"comments":[{"p":"1,1,16777215,u","m":"inline"}]}}"""
        assertEquals(comments, DanmuSearchResponse.resolve(comments))
        assertEquals("", DanmuSearchResponse.resolve("""{"code":0,"data":[]}"""))
    }
    @Test fun existingXmlKeepsItsParameters() {
        val data = Danmu.fromXml("""<i><d p="1,1,36,16777215,0,0,u,0">original</d></i>""").getData().single()
        assertEquals("1,1,36,16777215,0,0,u,0", data.getParam())
    }
    @Test fun relativeCommentAddressUsesTheSearchEndpointOrigin() {
        assertEquals("https://example.test/comments/a.xml?token=original", DanmuSearchResponse.resolve(
            """{"data":{"url":"/comments/a.xml?token=original"}}""", "https://example.test/api/search"))
        assertEquals("https://cdn.example.test/a.xml", DanmuSearchResponse.resolve(
            """{"url":"//cdn.example.test/a.xml"}""", "https://example.test/api/search"))
        assertEquals("", DanmuSearchResponse.resolve("""{"url":"javascript:alert(1)"}""", "https://example.test/api/search"))
    }
}
