package com.github.avbox.osc.ui.navbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavMetricsTest {

    @Test
    fun actionSlotFor_isSymmetricAroundTheCentre() {
        assertEquals(2, NavMetrics.actionSlotFor(4))
        assertEquals(2, NavMetrics.actionSlotFor(5))
    }

    @Test
    fun slotIndexOfTab_skipsTheActionSlot() {
        val action = NavMetrics.actionSlotFor(4)
        assertEquals(0, NavMetrics.slotIndexOfTab(0, action))
        assertEquals(1, NavMetrics.slotIndexOfTab(1, action))
        assertEquals(3, NavMetrics.slotIndexOfTab(2, action))
        assertEquals(4, NavMetrics.slotIndexOfTab(3, action))
    }

    @Test
    fun slotIndexOfTab_roundTripsBackToTheSamePage() {
        val action = NavMetrics.actionSlotFor(4)
        for (page in 0..3) {
            assertEquals(
                "页面 $page 的往返必须闭合",
                page,
                NavMetrics.tabIndexOfSlot(NavMetrics.slotIndexOfTab(page, action), action),
            )
        }
    }

    @Test
    fun slotIndexOfTab_withoutActionSlot_isIdentity() {
        for (tab in 0..3) {
            assertEquals(tab, NavMetrics.slotIndexOfTab(tab, null))
        }
    }

    @Test
    fun tabIndexOfSlot_withoutActionSlot_isIdentity() {
        for (slot in 0..3) {
            assertEquals(slot, NavMetrics.tabIndexOfSlot(slot, null))
        }
    }

    @Test
    fun actionSlotIsTheOnlySlotWithoutAPage() {
        val action = NavMetrics.actionSlotFor(4)
        val pages = (0..4).filter { it != action }.map { NavMetrics.tabIndexOfSlot(it, action) }
        assertEquals(listOf(0, 1, 2, 3), pages.sorted())
        assertEquals(4, pages.size)
    }

    @Test
    fun bandExtent_leavesRoomBeyondTheNavItself() {
        assertTrue(NavMetrics.BAND_EXTENT_DP > NavMetrics.FLOATING_OVERLAY_DP)
    }

    @Test
    fun overlayReserve_isBarPlusMargin() {
        assertEquals(
            NavMetrics.BAR_CROSS_DP + NavMetrics.MARGIN_DP,
            NavMetrics.FLOATING_OVERLAY_DP,
        )
    }
}
