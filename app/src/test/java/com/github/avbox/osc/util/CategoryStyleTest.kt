package com.github.avbox.osc.util

class CategoryStyleTest {
    @org.junit.Test fun legacyAndExplicitVisibility() {
        check(CategoryStyle.decode("") == CategoryStyle.Auto)
        check(CategoryStyle.decode("unknown") == CategoryStyle.Auto)
        check(!CategoryStyle.Auto.visible(true) && CategoryStyle.Auto.visible(false))
        for (style in CategoryStyle.entries) {
            check(CategoryStyle.decode(style.name) == style)
            if (style == CategoryStyle.Auto) continue
            for (navigation in listOf(true, false)) check(style.visible(navigation) == (style != CategoryStyle.Hidden))
        }
    }
}
