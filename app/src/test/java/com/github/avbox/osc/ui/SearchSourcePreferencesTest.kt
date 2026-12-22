package com.github.avbox.osc.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.avbox.osc.api.SearchSourcesState
import com.github.avbox.osc.bean.SourceBean
import com.github.avbox.osc.testing.TestApplication
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "zh-rCN-w420dp-h933dp-xxhdpi", application = TestApplication::class)
class SearchSourcePreferencesTest {
    @get:Rule val compose = createAndroidComposeRule<ComposeTestActivity>()
    private val sources = listOf("音乐一", "音乐二", "电影", "短视频").mapIndexed { i, label ->
        SourceBean().apply { key = i.toString(); name = label }
    }
    private val state = SearchSourcesState.Ui(sources, setOf("0","1","2","3"))
    private var saved: Set<String>? = null
    private var dismissed = false

    private fun open() {
        compose.setContent {
            MaterialTheme { SearchSourcePreferences(state, { dismissed = true }) { saved = it } }
        }
    }

    @Test fun filterThenExclude() {
        open()
        compose.onNodeWithText("短视频").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("音乐")
        compose.onNodeWithText("取消匹配项").performClick()
        compose.onNodeWithText("应用 · 已选 1 / 4").performClick()
        compose.runOnIdle { assertEquals(setOf("2"), saved) }
    }

    @Test fun cancelKeepsOriginalSelection() {
        open()
        compose.onNodeWithText("音乐一").performClick()
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle {
            assertTrue(dismissed)
            assertNull(saved)
            assertEquals(4, state.pickedKeys.size)
        }
    }
}
