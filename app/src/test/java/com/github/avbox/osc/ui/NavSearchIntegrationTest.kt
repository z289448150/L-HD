package com.github.avbox.osc.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.avbox.osc.R
import com.github.avbox.osc.testing.TestApplication
import com.github.avbox.osc.ui.components.SearchFieldContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = TestApplication::class)
class NavSearchIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<ComposeTestActivity>()

    @Test fun posterCountsFitInsideMargins() {
        for (count in 2..6) {
            val width = homePosterWidth(360f, 16f, 12f, count)
            assertEquals(328f, width * count + 12f * (count - 1), .001f)
        }
    }

    @Test fun narrowSearchFieldMagnifierFocusesThenSubmitsOnce() {
        val query = mutableStateOf("")
        var clicks = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                SearchFieldContent(
                    query = query.value,
                    onQueryChange = { query.value = it },
                    onSearch = { clicks++ },
                    modifier = Modifier.width(140.dp),
                    hint = androidx.compose.ui.res.stringResource(R.string.search_field_hint),
                    surface = Modifier,
                ) {
                    Box(Modifier.width(30.dp))
                }
            }
        }
        val search = compose.onNodeWithContentDescription(compose.activity.getString(R.string.common_search))
        search.assertIsDisplayed().performTouchInput { click() }
        compose.onNode(hasSetTextAction()).assertIsFocused().performTextInput("Movie")
        search.performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, clicks) }
    }
}
