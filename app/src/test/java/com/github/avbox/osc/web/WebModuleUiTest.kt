package com.github.avbox.osc.web

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.avbox.osc.R
import com.github.avbox.osc.testing.TestApplication
import com.github.avbox.osc.ui.ComposeTestActivity
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = TestApplication::class)
class WebModuleUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComposeTestActivity>()

    private val app get() = compose.activity.applicationContext

    @Before fun clearStore() {
        app.getSharedPreferences(WebSiteStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun emptyStateOpensAddDialogAndRejectsInvalidUrl() {
        compose.setContent { WebModule.Content() }
        compose.onNodeWithText(app.getString(R.string.web_empty_title)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.web_add_site)).performClick()
        compose.waitForIdle()
        // 弹窗标题
        compose.onAllNodesWithText(app.getString(R.string.web_add_site)).assertCountEquals(2)
        compose.onNodeWithText(app.getString(R.string.web_site_url)).assertIsDisplayed()
        // 第二个输入框为网址
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("not a url")
        compose.onNodeWithText(app.getString(R.string.web_save)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(app.getString(R.string.web_url_error)).assertIsDisplayed()
        // 非法网址不应写入站点库
        org.junit.Assert.assertTrue(WebSiteStore(compose.activity).sites.isEmpty())
    }

    @Test fun existingSiteShowsChromeAndOpensSiteSheet() {
        val store = WebSiteStore(app)
        store.add("海岸线", "https://coastline.example")
        compose.setContent { WebModule.Content() }
        compose.waitForIdle()
        compose.onAllNodesWithText("海岸线")[0].assertIsDisplayed()
        compose.onAllNodesWithText("coastline.example")[0].assertIsDisplayed()
        compose.onAllNodesWithText("海岸线")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText(app.getString(R.string.web_sites_title)).assertIsDisplayed()
        // 顶栏站点胶囊 + 站点面板行各一处
        compose.onAllNodesWithText("海岸线").assertCountEquals(2)
        // 编辑按钮存在且可点开编辑弹窗
        compose.onNodeWithContentDescription(app.getString(R.string.web_edit_site)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(app.getString(R.string.web_site_name)).assertIsDisplayed()
    }
}
