package com.github.avbox.osc.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.avbox.osc.testing.TestApplication
import com.github.avbox.osc.ui.page.ContactPage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = TestApplication::class, qualifiers = "zh-rCN-w390dp-h820dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ContactPageTest {
    @get:Rule val compose = createAndroidComposeRule<ComposeTestActivity>()
    @Test fun phone() = checkCards(false)
    @Test @Config(qualifiers = "zh-rCN-w1080dp-h720dp-land-mdpi")
    fun tablet() = checkCards(true)

    private fun checkCards(wide: Boolean) {
        compose.setContent {
            MaterialTheme(colorScheme = if(wide) darkColorScheme() else lightColorScheme()) {
                Column(Modifier.verticalScroll(rememberScrollState())) { ContactPage() }
            }
        }
        val buttons = compose.onAllNodesWithText("查看二维码")
        buttons.assertCountEquals(2)
        val a = buttons[0].fetchSemanticsNode().boundsInRoot
        val b = buttons[1].fetchSemanticsNode().boundsInRoot
        check(if(wide) a.right <= b.left else a.bottom <= b.top)
        listOf("1065447318","cattv202699").forEachIndexed { i, number ->
            compose.onNodeWithText(number,substring=true).assertExists()
            buttons[i].performScrollTo().performClick()
            compose.onNodeWithText("保存二维码").assertIsDisplayed()
            compose.onNodeWithText("关闭").performClick()
            compose.onNodeWithText("保存二维码").assertDoesNotExist()
        }
    }
}
