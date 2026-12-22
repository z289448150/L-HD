package com.github.avbox.osc.player.engine

import org.junit.Assert.*
import org.junit.Test

class DolbyVisionAccessUnitTest {
    @org.junit.Test fun retainsBaseAndRemovesRpuAndEnhancement() {
        val base=byteArrayOf(0,0,0,1,38,1,43)
        val dual=base+byteArrayOf(0,0,1,124,1,6,0,0,1,126,1,5)
        org.junit.Assert.assertArrayEquals(base,DolbyVisionAccessUnit.hdr10Base(dual))
    }

    private fun nal(type: Int, payload: Int, prefix: Int = 4): ByteArray =
        (if (prefix == 4) byteArrayOf(0, 0, 0, 1) else byteArrayOf(0, 0, 1)) +
            byteArrayOf((type shl 1).toByte(), 1, payload.toByte())

    @Test fun preservesBaseLayerAndConvertsOnlyRpu() {
        val base = nal(1, 22)
        val rpu = nal(62, 33, 3)
        val el = nal(63, 44)
        var calls = 0
        val result = DolbyVisionAccessUnit.convertProfile7(base + rpu + el) {
            calls++
            assertArrayEquals(byteArrayOf(124, 1, 33), it)
            byteArrayOf(124, 1, 55)
        }
        assertEquals(1, calls)
        assertArrayEquals(base + nal(62, 55, 3), result)
    }

    @Test fun failedConversionDoesNotReturnPartiallyModifiedSample() {
        assertNull(DolbyVisionAccessUnit.convertProfile7(nal(1, 2) + nal(62, 3)) { null })
        assertNull(DolbyVisionAccessUnit.convertProfile7(nal(62, 3)) { byteArrayOf(2, 1) })
    }

    @Test fun rejectsLengthPrefixedAndTruncatedInput() {
        assertNull(DolbyVisionAccessUnit.convertProfile7(byteArrayOf(0, 0, 0, 3, 124, 1, 5)) { it })
        assertNull(DolbyVisionAccessUnit.convertProfile7(nal(1, 2) + byteArrayOf(0, 0, 1, 124)) { it })
    }

    @Test fun ordinaryHevcBytesStayIdentical() {
        val input = nal(32, 4) + nal(33, 5, 3) + nal(1, 6)
        assertArrayEquals(input, DolbyVisionAccessUnit.convertProfile7(input) { error("Unexpected RPU") })
    }
}
