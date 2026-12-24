package com.github.avbox.osc.ui

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.avbox.osc.testing.TestApplication
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "zh-rCN-w420dp-h933dp-xxhdpi", application = TestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SupportPresentationTest {
    @get:Rule val compose = createAndroidComposeRule<ComposeTestActivity>()

    private fun capture(name: String) {
        val file = File("build/cattv-preview/$name.png")
        file.parentFile.mkdirs()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun comments() {
        for (kind in listOf("reviews", "interests")) {
            val sample = File("build/review-samples/$kind.json")
            if (sample.exists()) {
                val parsed = com.github.avbox.osc.api.parseReviews(sample.readText(), kind == "reviews")
                assertEquals(10, parsed.size)
                check(parsed.all { it.author.isNotBlank() && it.date.isNotBlank() })
            }
        }
        val rows = com.github.avbox.osc.api.parseReviews("""
            {"interests":[{"user":{"name":"小林"},"rating":{"value":4,"max":5},"create_time":"2026-12-15","comment":"示例短评","vote_count":23},{"comment":null}]}""", false)
        assertEquals(4, rows.single().stars)
        assertEquals("23", rows.single().votes)
        assertEquals("小林", rows.single().author)
        assertEquals(0, com.github.avbox.osc.api.parseReviews("{}", true).size)
        val reviews = com.github.avbox.osc.api.parseReviews("""
            {"reviews":[{"user":{"name":"南风"},"rating":{"value":5,"max":5},"create_time":"2026-12-15","title":"光影里的日常","id":"123","useful_count":39,"abstract":"示例影评 · 最喜欢片尾的长镜头。雨刚停，站台上的人都走了，只剩下屋檐滴水的声音。"}]}""", true)
        assertEquals("光影里的日常", reviews.single().title)
        assertEquals("https://movie.douban.com/review/123/", reviews.single().link)
        compose.setContent { MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
            androidx.compose.material3.Surface { ReviewCards(reviews + rows) {} }
        } }
        capture("reviews")
    }

    @Test fun statement() {
        var accepted = false
        compose.setContent { MaterialTheme {
            com.github.avbox.osc.ui.page.DisclaimerDialog(required = true) { accepted = true }
        } }
        compose.onNodeWithText("6. 使用责任").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("确定").performClick()
        assertEquals(true, accepted)
    }
}
