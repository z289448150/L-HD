package com.github.avbox.osc.ui

import androidx.compose.ui.geometry.Size
import com.github.avbox.osc.ui.components.TabletHeroScale
import org.junit.Assert.*
import org.junit.Test

class TabletHeroScaleTest {
    @Test fun portraitAndWideFillWithoutStretching() {
        for (dst in listOf(Size(1920f,820f), Size(1821f,819f), Size(800f,510f), Size(1280f,480f))) {
            for (src in listOf(Size(600f,900f), Size(1920f,1080f))) {
                val scale = TabletHeroScale.computeScaleFactor(src,dst)
                assertEquals(scale.scaleX,scale.scaleY,.001f)
                assertTrue(src.height * scale.scaleY >= dst.height - .01f)
                assertTrue(src.width * scale.scaleX >= dst.width - .01f)
            }
        }
    }
}
