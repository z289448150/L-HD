package com.github.avbox.osc.ui.player

class PlayerTopAlignmentTest {
    @org.junit.Test fun alignsWithFirstBadgeCenter() {
        for (height in 16..34) {
            check(firstBadgeOffset(height, 48f) + 24f == 7f + height / 2f)
        }
        check(firstBadgeOffset(36, 48f) == 0f)
        check(firstBadgeOffset(16, 64f) == -12f)
    }
}
