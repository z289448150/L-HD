package com.github.avbox.osc.ui

import com.github.avbox.osc.ui.page.DOCK_LIVE_SLOT
import com.github.avbox.osc.ui.page.DockStyle
import com.github.avbox.osc.ui.page.encodeDockOrder
import com.github.avbox.osc.ui.page.migrateDockOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class DockOrderMigrationTest {
    @Test fun legacyOrderMigratesLiveSlotAndInsertsWebBeforeMine() {
        assertEquals(listOf(0, 1, 5, 2, 4, 3), migrateDockOrder(listOf(0, 1, 4, 2, 3)))
        // 自定义过的旧顺序：4 仍是直播，网页插到「我的」之前
        assertEquals(listOf(1, 5, 0, 2, 4, 3), migrateDockOrder(listOf(1, 4, 0, 2, 3)))
    }

    @Test fun currentOrderIsPreserved() {
        val custom = listOf(3, 4, 2, 5, 1, 0)
        assertEquals(custom, migrateDockOrder(custom))
        assertEquals(listOf(0, 1, 5, 2, 4, 3), migrateDockOrder(listOf(0, 1, 5, 2, 4, 3)))
    }

    @Test fun invalidOrDuplicateOrderFallsBackToDefault() {
        val defaults = listOf(0, 1, DOCK_LIVE_SLOT, 2, 4, 3)
        assertEquals(defaults, migrateDockOrder(emptyList()))
        assertEquals(defaults, migrateDockOrder(listOf(0, 0, 1, 2, 3, 4)))
        assertEquals(defaults, migrateDockOrder(listOf(9, 8, 7)))
    }

    @Test fun encodedOrderRoundTrips() {
        val order = listOf(0, 1, 5, 2, 4, 3)
        val encoded = encodeDockOrder(order)
        assertEquals(9015243, encoded)
        val decoded = encoded.toString().removePrefix("9").mapNotNull { it.digitToIntOrNull() }
        assertEquals(order, decoded)
        // 与 DockStyle 默认一致，且旧编码 901423 可被正确解码迁移
        assertEquals(order, migrateDockOrder(901423.toString().removePrefix("9").mapNotNull { it.digitToIntOrNull() }))
        assertEquals(DockStyle.order.size, 6)
    }
}
