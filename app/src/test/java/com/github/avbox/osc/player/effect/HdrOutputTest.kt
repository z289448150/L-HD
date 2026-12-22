package com.github.avbox.osc.player.effect

import androidx.media3.common.C
import org.junit.Assert.*
import org.junit.Test

class HdrOutputTest {
    @Test fun preserveNative() {
        assertFalse(HdrOutput.requestSdr(C.COLOR_TRANSFER_ST2084, intArrayOf(2), 0))
        assertFalse(HdrOutput.requestSdr(C.COLOR_TRANSFER_ST2084, intArrayOf(4), 0))
        assertFalse(HdrOutput.requestSdr(C.COLOR_TRANSFER_HLG, intArrayOf(3), 0))
        assertFalse(HdrOutput.requestSdr(C.COLOR_TRANSFER_SDR, intArrayOf(), 2))
        assertFalse(HdrOutput.requestSdr(C.COLOR_TRANSFER_ST2084, null, 0))
    }
    @Test fun unsupportedOrForced() {
        assertTrue(HdrOutput.requestSdr(C.COLOR_TRANSFER_HLG, intArrayOf(2), 0))
        assertTrue(HdrOutput.requestSdr(C.COLOR_TRANSFER_ST2084, intArrayOf(), 0))
        assertTrue(HdrOutput.requestSdr(C.COLOR_TRANSFER_ST2084, intArrayOf(2), 2))
        assertFalse(HdrOutput.requestSdr(C.COLOR_TRANSFER_ST2084, intArrayOf(), 1))
    }
}
