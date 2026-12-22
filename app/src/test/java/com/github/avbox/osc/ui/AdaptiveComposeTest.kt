package com.github.avbox.osc.ui

import android.content.res.Configuration
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.avbox.osc.testing.TestApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = TestApplication::class)
class AdaptiveComposeTest {
    @get:Rule val compose = createAndroidComposeRule<ComposeTestActivity>()

    @Test fun windowChangesKeepState() {
        val size = mutableStateOf(390 to 850)
        val selection = mutableStateOf(1)
        var observed = ""
        compose.setContent {
            val config = Configuration(LocalConfiguration.current).apply {
                screenWidthDp = size.value.first
                screenHeightDp = size.value.second
            }
            CompositionLocalProvider(LocalConfiguration provides config) {
                val remembered = remember { selection.value }
                val layout = adaptive()
                SideEffect { observed = "${layout.tablet}/${layout.split}/$remembered" }
            }
        }
        compose.runOnIdle { assertEquals("false/false/1", observed) }
        selection.value = 2
        for ((window, expected) in listOf(
            (1280 to 800) to "true/true/1", (800 to 1280) to "true/false/1",
            (480 to 800) to "false/false/1", (820 to 390) to "false/false/1",
        )) {
            compose.runOnIdle { size.value = window }
            compose.runOnIdle { assertEquals(expected, observed) }
        }
    }
}
