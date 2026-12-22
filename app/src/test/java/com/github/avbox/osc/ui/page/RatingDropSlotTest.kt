package com.github.avbox.osc.ui.page

import org.junit.Assert.assertEquals
import org.junit.Test

class RatingDropSlotTest {
    @Test fun sameRow() {
        assertEquals(3, ratingDropSlot(1, 4, 6, 2f, 0f))
        assertEquals(2, ratingDropSlot(2, 4, 6, .1f, -.1f))
    }
    @Test fun crossRow() {
        assertEquals(5, ratingDropSlot(2, 4, 6, -1f, 1f))
        assertEquals(1, ratingDropSlot(6, 4, 6, -1f, -1f))
    }
    @Test fun edgesAndIncompleteRow() {
        assertEquals(6, ratingDropSlot(3, 4, 6, 1f, 2f))
        assertEquals(0, ratingDropSlot(1, 7, 6, -3f, -2f))
    }
}
