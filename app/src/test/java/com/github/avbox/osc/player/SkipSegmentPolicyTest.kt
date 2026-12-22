package com.github.avbox.osc.player

import org.junit.Assert.*
import org.junit.Test

class SkipSegmentPolicyTest {
    @Test fun rejectsInvalidAndOutOfBoundsSegments() {
        val input = listOf(SkipSegment(SkipSegmentKind.INTRO, -1, 10), SkipSegment(SkipSegmentKind.INTRO, 20, 10), SkipSegment(SkipSegmentKind.OUTRO, 900, 1100), SkipSegment(SkipSegmentKind.INTRO, 0, 900))
        assertTrue(SkipSegmentPolicy.validated(input, 1000).isEmpty())
        assertTrue(SkipSegmentPolicy.validated(input, 0).isEmpty())
    }
    @Test fun mismatchedCutIsNotSkipped() {
        val intro = SkipSegment(SkipSegmentKind.INTRO, 0, 60_000)
        assertTrue(SkipSegmentPolicy.validated(listOf(intro), 2_700_000, 3_000_000).isEmpty())
        assertEquals(listOf(intro), SkipSegmentPolicy.validated(listOf(intro), 2_700_000, 2_700_100))
    }
    @Test fun rejectsAmbiguousOverlapsAndRemovesDuplicates() {
        val intro = SkipSegment(SkipSegmentKind.INTRO, 0, 100)
        val outro = SkipSegment(SkipSegmentKind.OUTRO, 90, 150)
        assertTrue(SkipSegmentPolicy.validated(listOf(intro, outro), 1000).isEmpty())
        assertEquals(listOf(intro), SkipSegmentPolicy.validated(listOf(intro, intro), 1000))
    }
    @Test fun skipPromptUsesExclusiveEndBoundary() {
        val intro = SkipSegment(SkipSegmentKind.INTRO, 10, 100)
        assertNull(SkipSegmentPolicy.active(listOf(intro), 9))
        assertEquals(intro, SkipSegmentPolicy.active(listOf(intro), 10))
        assertNull(SkipSegmentPolicy.active(listOf(intro), 100))
    }
}
