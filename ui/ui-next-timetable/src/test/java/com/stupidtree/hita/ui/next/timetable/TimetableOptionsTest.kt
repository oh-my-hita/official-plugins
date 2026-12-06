package com.stupidtree.hita.ui.next.timetable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableOptionsTest {
    @Test fun densityUsesStableValuesAndReloadsAfterRecreation() {
        var value: String? = null
        fun reopen() = TimetableDensityPreference({ value }, { value = it })
        assertEquals(TimetableDensity.COMFORTABLE, reopen().read())
        reopen().write(TimetableDensity.COMPACT)
        assertEquals("compact", value)
        assertEquals(TimetableDensity.COMPACT, reopen().read())
        assertTrue(TimetableDensity.COMPACT.rowHeightDp < TimetableDensity.COMFORTABLE.rowHeightDp)
        reopen().write(TimetableDensity.COMFORTABLE)
        assertEquals(TimetableDensity.COMFORTABLE, reopen().read())
        value = "unknown"
        assertEquals(TimetableDensity.COMFORTABLE, reopen().read())
    }

    @Test fun gapsSkipBusyAndSinglePeriodRunsWithClippedOverlaps() {
        assertEquals(listOf(5..7, 10..12), findFreePeriodRanges(12, listOf(-2..2, 2..3, 3..4, 8..8, 9..9, 13..15)))
        assertEquals(listOf(1..12), findFreePeriodRanges(12, emptyList()))
        assertEquals(emptyList<IntRange>(), findFreePeriodRanges(4, listOf(2..2, 4..4)))
        assertEquals(emptyList<IntRange>(), findFreePeriodRanges(1, emptyList()))
    }
}
