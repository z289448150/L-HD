package com.github.avbox.osc.api

import org.junit.Test
import org.junit.Assert.*
import com.github.avbox.osc.ui.player.remotePosition

class Player149Test {
    @Test fun parts() {
        assertTrue(VarietyDanmu.matches("第十一期（上）","第11期上"))
        assertFalse(VarietyDanmu.matches("第十一期（上）","第11期下"))
        assertTrue(VarietyDanmu.matches("2026-12-08加更","20261208 加更"))
        assertFalse(VarietyDanmu.matches("20261208","20261208加更"))
        assertFalse(VarietyDanmu.matches("第1期","第10期"))
    }
    @Test fun castingClock() {
        assertEquals(3723000L,remotePosition("01:02:03.5"))
        assertNull(remotePosition("NOT_IMPLEMENTED"))
        assertNull(remotePosition("01:65:02"))
    }
}
