package com.stupidtree.hita.ui.next.timetable

import com.stupidtree.hita.ui.next.design.NextCoursePalette
import com.stupidtree.hitax.data.model.timetable.EventItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.Timestamp
import java.util.Calendar
import java.util.TimeZone

class TimetableGridEngineTest {

    private val tz: TimeZone = TimeZone.getTimeZone("Asia/Shanghai")

    private fun epochMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 0,
        minute: Int = 0,
    ): Long = Calendar.getInstance(tz).apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun sampleEvent(
        id: String = "e1",
        name: String = "操作系统",
        subjectId: String = "sub-os",
        timetableId: String = "tt-1",
        place: String? = "正心楼 304",
        teacher: String? = "李老师",
        type: EventItem.TYPE = EventItem.TYPE.CLASS,
        fromMillis: Long,
        toMillis: Long,
        fromNumber: Int,
        lastNumber: Int,
    ): EventItem = EventItem().apply {
        this.id = id
        this.name = name
        this.subjectId = subjectId
        this.timetableId = timetableId
        this.place = place
        this.teacher = teacher
        this.type = type
        this.from = Timestamp(fromMillis)
        this.to = Timestamp(toMillis)
        this.fromNumber = fromNumber
        this.lastNumber = lastNumber
    }

    @Test
    fun computeWeekWindow_normalizesMidWeekStartAndHighlightsToday() {
        // 2026-03-04 is Wednesday; week 1 Monday should normalize to 2026-03-02 00:00
        val midWeekStart = epochMillis(2026, 3, 4, 14, 30)
        val nowWedWeek2 = epochMillis(2026, 3, 11, 10, 0)

        val week1 = TimetableGridEngine.computeWeekWindow(
            timetableStartMillis = midWeekStart,
            week = 1,
            nowMillis = nowWedWeek2,
            timeZone = tz,
        )
        assertEquals(epochMillis(2026, 3, 2, 0, 0), week1.startMillis)
        assertEquals(epochMillis(2026, 3, 9, 0, 0), week1.endMillisExclusive)
        assertEquals("3月2日 – 3月8日", week1.dateRangeLabel)
        assertEquals("3月", week1.monthLabel)
        assertNull(week1.todayDayOfWeek)

        val week2 = TimetableGridEngine.computeWeekWindow(
            timetableStartMillis = midWeekStart,
            week = 2,
            nowMillis = nowWedWeek2,
            timeZone = tz,
        )
        assertEquals("3月9日 – 3月15日", week2.dateRangeLabel)
        assertEquals(3, week2.todayDayOfWeek)
        assertTrue(week2.days[2].isToday)
        assertFalse(week2.days[0].isToday)
    }

    @Test
    fun clampWeekAndTotalWeeks_handleOutOfBoundsGracefully() {
        val termStart = epochMillis(2026, 3, 2, 0, 0)
        val termEnd18Weeks = epochMillis(2026, 7, 5, 23, 59)

        val totalDefault = TimetableGridEngine.computeTotalWeeks(termStart, termEnd18Weeks, currentWeek = 5, timeZone = tz)
        assertEquals(TimetableGridEngine.DEFAULT_MAX_WEEK, totalDefault)

        // Before term start -> raw <= 0, clamped to 1
        val beforeTerm = epochMillis(2026, 2, 16, 12, 0)
        assertTrue(TimetableGridEngine.computeRawWeekNumber(termStart, beforeTerm, tz) <= 0)
        assertEquals(1, TimetableGridEngine.computeCurrentWeek(termStart, beforeTerm, totalDefault, tz))

        // Clamp upper & lower bounds
        assertEquals(1, TimetableGridEngine.clampWeek(-5, totalDefault))
        assertEquals(1, TimetableGridEngine.clampWeek(0, totalDefault))
        assertEquals(25, TimetableGridEngine.clampWeek(99, totalDefault))

        // Long term expands up to HARD_MAX_WEEK (30)
        val totalLong = TimetableGridEngine.computeTotalWeeks(termStart, termEnd18Weeks, currentWeek = 28, timeZone = tz)
        assertEquals(28, totalLong)
        assertEquals(30, TimetableGridEngine.computeTotalWeeks(termStart, termEnd18Weeks, currentWeek = 40, timeZone = tz))
    }

    @Test
    fun resolvePeriodSpan_usesLastNumberAsSpanLengthNotEndPeriod() {
        val slots = TimetableGridEngine.DEFAULT_PERIOD_SLOTS
        // Periods 3-4 => fromNumber=3, lastNumber=2 (span length!)
        val event = sampleEvent(
            fromMillis = epochMillis(2026, 3, 2, 10, 25),
            toMillis = epochMillis(2026, 3, 2, 12, 0),
            fromNumber = 3,
            lastNumber = 2,
        )

        val span = TimetableGridEngine.resolvePeriodSpan(event, slots, tz)
        assertEquals(3, span.startPeriod)
        assertEquals(2, span.spanLength)
        assertEquals(4, span.endPeriod)
        assertFalse(span.resolvedFromTimestamps)
        assertEquals("第 3–4 节", TimetableGridEngine.formatPeriodRange(span))
    }

    @Test
    fun resolvePeriodSpan_clampsSpanExceedingScheduleStructure() {
        val slots = TimetableGridEngine.DEFAULT_PERIOD_SLOTS // 12 periods
        val event = sampleEvent(
            fromMillis = epochMillis(2026, 3, 2, 20, 30),
            toMillis = epochMillis(2026, 3, 2, 23, 0),
            fromNumber = 11,
            lastNumber = 5,
        )

        val span = TimetableGridEngine.resolvePeriodSpan(event, slots, tz)
        assertEquals(11, span.startPeriod)
        assertEquals(12, span.endPeriod)
        assertEquals(2, span.spanLength)
    }

    @Test
    fun resolvePeriodSpan_fallsBackToTimestampsForIcsEvents() {
        val slots = TimetableGridEngine.DEFAULT_PERIOD_SLOTS
        // ICS event: fromNumber=0, lastNumber=0, 14:00 - 15:35 => periods 5-6
        val icsEvent = sampleEvent(
            name = "计算机网络（ICS）",
            fromMillis = epochMillis(2026, 3, 3, 14, 0),
            toMillis = epochMillis(2026, 3, 3, 15, 35),
            fromNumber = 0,
            lastNumber = 0,
            type = EventItem.TYPE.OTHER,
        )

        val span = TimetableGridEngine.resolvePeriodSpan(icsEvent, slots, tz)
        assertTrue(span.resolvedFromTimestamps)
        assertEquals(5, span.startPeriod)
        assertEquals(6, span.endPeriod)
        assertEquals(2, span.spanLength)

        // Lunch-hour ICS event outside periods (12:20 - 13:05) falls back cleanly to nearest period
        val lunchEvent = sampleEvent(
            name = "午间学术沙龙",
            fromMillis = epochMillis(2026, 3, 3, 12, 20),
            toMillis = epochMillis(2026, 3, 3, 13, 5),
            fromNumber = 0,
            lastNumber = 0,
            type = EventItem.TYPE.OTHER,
        )
        val lunchSpan = TimetableGridEngine.resolvePeriodSpan(lunchEvent, slots, tz)
        assertTrue(lunchSpan.resolvedFromTimestamps)
        assertTrue(lunchSpan.startPeriod in 1..slots.size)
        assertTrue(lunchSpan.spanLength >= 1)
    }

    @Test
    fun buildWeekGrid_clustersOverlappingConflictsAndKeepsAdjacentSlotsSeparate() {
        val termStart = epochMillis(2026, 3, 2, 0, 0)
        val window = TimetableGridEngine.computeWeekWindow(termStart, week = 1, nowMillis = termStart, timeZone = tz)

        val mon12A = sampleEvent(
            id = "a",
            name = "编译原理",
            subjectId = "sub-compiler",
            fromMillis = epochMillis(2026, 3, 2, 8, 30),
            toMillis = epochMillis(2026, 3, 2, 10, 5),
            fromNumber = 1,
            lastNumber = 2,
        )
        // Partial transitive overlap: periods 2-3 overlaps 1-2
        val mon23B = sampleEvent(
            id = "b",
            name = "选修研讨课",
            subjectId = "sub-seminar",
            fromMillis = epochMillis(2026, 3, 2, 9, 20),
            toMillis = epochMillis(2026, 3, 2, 11, 10),
            fromNumber = 2,
            lastNumber = 2,
        )
        // Non-overlapping adjacent slot: periods 5-6 on Monday
        val mon56C = sampleEvent(
            id = "c",
            name = "离散数学",
            subjectId = "sub-discrete",
            fromMillis = epochMillis(2026, 3, 2, 14, 0),
            toMillis = epochMillis(2026, 3, 2, 15, 35),
            fromNumber = 5,
            lastNumber = 2,
        )
        // Duplicate CLASS import of mon12A should be deduped, NOT treated as conflict
        val mon12ADupe = sampleEvent(
            id = "a-dup",
            name = "编译原理",
            subjectId = "sub-compiler",
            fromMillis = epochMillis(2026, 3, 2, 8, 30),
            toMillis = epochMillis(2026, 3, 2, 10, 5),
            fromNumber = 1,
            lastNumber = 2,
        )
        // Event from another timetable should be filtered out
        val otherTableEvent = sampleEvent(
            id = "other-tt",
            name = "旧学期课程",
            timetableId = "tt-old",
            fromMillis = epochMillis(2026, 3, 2, 8, 30),
            toMillis = epochMillis(2026, 3, 2, 10, 5),
            fromNumber = 1,
            lastNumber = 2,
        )

        val grid = TimetableGridEngine.buildWeekGrid(
            events = listOf(mon12A, mon23B, mon56C, mon12ADupe, otherTableEvent),
            activeTimetableId = "tt-1",
            window = window,
            periodSlots = TimetableGridEngine.DEFAULT_PERIOD_SLOTS,
            timeZone = tz,
        )

        assertEquals(3, grid.totalEventCount)
        assertFalse(grid.hasWeekendEvents)

        val mondayBlocks = grid.blocksByDay[1].orEmpty()
        assertEquals(2, mondayBlocks.size)

        val conflictBlock = mondayBlocks[0]
        assertEquals(1, conflictBlock.startPeriod)
        assertEquals(3, conflictBlock.endPeriod)
        assertEquals(3, conflictBlock.spanLength)
        assertTrue(conflictBlock.hasConflict)
        assertEquals(1, conflictBlock.conflictCount)
        assertEquals(2, conflictBlock.events.size)

        val afternoonBlock = mondayBlocks[1]
        assertEquals(5, afternoonBlock.startPeriod)
        assertEquals(6, afternoonBlock.endPeriod)
        assertFalse(afternoonBlock.hasConflict)
        assertEquals(0, afternoonBlock.conflictCount)

        // Deterministic course swatch index across light & dark
        val lightSwatch = NextCoursePalette.swatchFor(afternoonBlock.primaryEvent.swatchKey, darkTheme = false)
        val darkSwatch = NextCoursePalette.swatchFor(afternoonBlock.primaryEvent.swatchKey, darkTheme = true)
        assertEquals(lightSwatch.index, darkSwatch.index)
    }

    @Test
    fun shouldShowWeekend_andTodayIndicator_behaveAccurately() {
        val termStart = epochMillis(2026, 3, 2, 0, 0)
        // Wednesday 08:52 (midway through period 1: 08:30-09:15)
        val wedMidPeriod1 = epochMillis(2026, 3, 4, 8, 52)
        val window = TimetableGridEngine.computeWeekWindow(termStart, week = 1, nowMillis = wedMidPeriod1, timeZone = tz)

        // No weekend events on Wednesday => auto-compact 5 days unless overridden
        assertFalse(TimetableGridEngine.shouldShowWeekend(false, window, null))
        assertTrue(TimetableGridEngine.shouldShowWeekend(false, window, true))
        assertTrue(TimetableGridEngine.shouldShowWeekend(true, window, false))

        val indicator = TimetableGridEngine.computeTodayIndicator(
            window = window,
            periodSlots = TimetableGridEngine.DEFAULT_PERIOD_SLOTS,
            nowMillis = wedMidPeriod1,
            timeZone = tz,
        )
        assertNotNull(indicator)
        assertEquals(3, indicator!!.dayOfWeek)
        assertEquals("08:52", indicator.timeLabel)
        assertTrue(indicator.rowFraction in 0.45f..0.55f)

        // Midnight is outside schedule window => null
        val midnight = epochMillis(2026, 3, 4, 2, 0)
        assertNull(
            TimetableGridEngine.computeTodayIndicator(
                window = window,
                periodSlots = TimetableGridEngine.DEFAULT_PERIOD_SLOTS,
                nowMillis = midnight,
                timeZone = tz,
            ),
        )

        // Saturday today => auto-show 7 days even if no weekend events
        val satMorning = epochMillis(2026, 3, 7, 10, 0)
        val satWindow = TimetableGridEngine.computeWeekWindow(termStart, week = 1, nowMillis = satMorning, timeZone = tz)
        assertTrue(TimetableGridEngine.shouldShowWeekend(false, satWindow, null))
    }

    @Test
    fun formatWeekRanges_producesCompactAcademicNotation() {
        assertEquals("", TimetableGridEngine.formatWeekRanges(emptyList()))
        assertEquals("第 5 周", TimetableGridEngine.formatWeekRanges(listOf(5, 5)))
        assertEquals("第 1–16 周", TimetableGridEngine.formatWeekRanges((1..16).toList()))
        assertEquals("第 1–15 周（单周）", TimetableGridEngine.formatWeekRanges(listOf(1, 3, 5, 7, 9, 11, 13, 15)))
        assertEquals("第 2–12 周（双周）", TimetableGridEngine.formatWeekRanges(listOf(2, 4, 6, 8, 10, 12)))
        assertEquals("第 1–4、6–8、12 周", TimetableGridEngine.formatWeekRanges(listOf(1, 2, 3, 4, 6, 7, 8, 12)))
    }
}
