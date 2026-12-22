package com.github.avbox.osc.player.core

import org.junit.Assert.*
import org.junit.Test

class NativeResourceCleanupTest {
    @Test fun observerAndSurfaceFailuresDoNotSkipNativeDestruction() {
        val steps = ArrayList<String>()
        val failures = NativeResourceCleanup.run(
            { steps.add("observer"); throw IllegalStateException("observer already removed") },
            { steps.add("surface"); throw UnsatisfiedLinkError("native handle unavailable") },
            { steps.add("destroy") },
        )
        assertEquals(listOf("observer", "surface", "destroy"), steps)
        assertEquals(2, failures.size)
        assertTrue(failures[0] is IllegalStateException)
        assertTrue(failures[1] is UnsatisfiedLinkError)
    }
    @Test fun successfulCleanupDoesNotReportErrors() {
        assertTrue(NativeResourceCleanup.run({}, {}, {}).isEmpty())
    }
}
