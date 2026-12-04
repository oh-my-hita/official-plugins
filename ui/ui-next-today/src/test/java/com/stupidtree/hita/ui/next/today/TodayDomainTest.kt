package com.stupidtree.hita.ui.next.today

import com.stupidtree.hita.api.TodoItem
import com.stupidtree.hita.api.TodoSource
import com.stupidtree.hita.ui.next.design.NextUrgencyLevel
import com.stupidtree.hitax.data.model.eas.ExamItem
import com.stupidtree.hitax.data.model.timetable.EventItem
import com.stupidtree.hitax.data.model.timetable.TimeInDay
import com.stupidtree.hitax.data.model.timetable.TimePeriodInDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.Timestamp
import java.util.Calendar
import java.util.TimeZone

class TodayDomainTest {

    private val tz: TimeZone = TimeZone.getTimeZone("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(tz).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun sampleEvent(
        id: String,
        name: String,
        fromMs: Long,
        toMs: Long,
        fromNumber: Int = 1,
        lastNumber: Int = 2,
        place: String = "正心楼 304",
        teacher: String = "李教授",
        subjectId: String = "sub-$id",
        type: EventItem.TYPE = EventItem.TYPE.CLASS,
    ): EventItem = EventItem().apply {
        this.id = id
        this.name = name
        this.from = Timestamp(fromMs)
        this.to = Timestamp(toMs)
        this.fromNumber = fromNumber
        this.lastNumber = lastNumber
        this.place = place
        this.teacher = teacher
        this.subjectId = subjectId
        this.type = type
    }

    @Test
    fun `course status and progress boundaries are accurate`() {
        val start = millis(2026, 12, 4, 8, 0)
        val end = millis(2026, 12, 4, 9, 40) // 100 minutes

        assertEquals(TodayCourseStatus.UPCOMING, TodayDomain.computeCourseStatus(start, end, start - 60_000L))
        assertEquals(0f, TodayDomain.computeCourseProgress(start, end, start - 60_000L), 0.0001f)

        assertEquals(TodayCourseStatus.ONGOING, TodayDomain.computeCourseStatus(start, end, start))
        assertEquals(0f, TodayDomain.computeCourseProgress(start, end, start), 0.0001f)

        val mid = start + 50 * 60_000L
        assertEquals(TodayCourseStatus.ONGOING, TodayDomain.computeCourseStatus(start, end, mid))
        assertEquals(0.5f, TodayDomain.computeCourseProgress(start, end, mid), 0.0001f)

        assertEquals(TodayCourseStatus.FINISHED, TodayDomain.computeCourseStatus(start, end, end))
        assertEquals(1f, TodayDomain.computeCourseProgress(start, end, end), 0.0001f)

        assertEquals(TodayCourseStatus.FINISHED, TodayDomain.computeCourseStatus(start, end, end + 120_000L))
        assertEquals(1f, TodayDomain.computeCourseProgress(start, end, end + 120_000L), 0.0001f)
    }

    @Test
    fun `lastNumber is treated as period span length and ICS falls back to scheduleStructure`() {
        val start = millis(2026, 12, 4, 10, 0)
        val end = millis(2026, 12, 4, 11, 45)

        val twoPeriodEvent = sampleEvent("e1", "操作系统", start, end, fromNumber = 3, lastNumber = 2)
        val twoRange = TodayDomain.resolvePeriodRange(twoPeriodEvent)
        assertEquals(PeriodRange(3, 4), twoRange)
        assertEquals("第 3–4 节", TodayDomain.formatPeriodRange(twoRange))
        assertEquals("3–4节", TodayDomain.formatCompactPeriodRange(twoRange))

        val singlePeriodEvent = sampleEvent("e2", "形势与政策", start, end, fromNumber = 5, lastNumber = 1)
        val singleRange = TodayDomain.resolvePeriodRange(singlePeriodEvent)
        assertEquals(PeriodRange(5, 5), singleRange)
        assertEquals("第 5 节", TodayDomain.formatPeriodRange(singleRange))

        val threePeriodEvent = sampleEvent("e3", "数字电路实验", start, end, fromNumber = 6, lastNumber = 3)
        assertEquals(PeriodRange(6, 8), TodayDomain.resolvePeriodRange(threePeriodEvent))

        // ICS 导入事件常见 fromNumber == 0 || lastNumber == 0，应回退至 scheduleStructure 匹配
        val schedule = listOf(
            TimePeriodInDay(TimeInDay(8, 0), TimeInDay(8, 45)),
            TimePeriodInDay(TimeInDay(8, 55), TimeInDay(9, 40)),
            TimePeriodInDay(TimeInDay(10, 0), TimeInDay(10, 45)),
            TimePeriodInDay(TimeInDay(10, 55), TimeInDay(11, 45)),
        )
        val icsEvent = sampleEvent("ics", "计算机网络", start, end, fromNumber = 0, lastNumber = 0)
        val fallbackRange = TodayDomain.resolvePeriodRange(icsEvent, schedule, tz)
        assertEquals(PeriodRange(3, 4), fallbackRange)
        assertEquals("第 3–4 节", TodayDomain.formatPeriodRange(fallbackRange))
    }

    @Test
    fun `schedule summary resolves ongoing upcoming finished and no-classes hero states`() {
        val c1 = sampleEvent(
            id = "c1",
            name = "高等数学",
            fromMs = millis(2026, 12, 4, 8, 0),
            toMs = millis(2026, 12, 4, 9, 45),
            fromNumber = 1,
            lastNumber = 2,
        )
        val c2 = sampleEvent(
            id = "c2",
            name = "数据结构与算法",
            fromMs = millis(2026, 12, 4, 10, 15),
            toMs = millis(2026, 12, 4, 12, 0),
            fromNumber = 3,
            lastNumber = 2,
        )
        val tag = sampleEvent(
            id = "tag",
            name = "辅助标记",
            fromMs = millis(2026, 12, 4, 9, 0),
            toMs = millis(2026, 12, 4, 9, 10),
            type = EventItem.TYPE.TAG,
        )

        // 07:30 -> 下节课为 c1，且 TAG 被忽略
        val beforeFirst = TodayDomain.buildTodayScheduleSummary(
            events = listOf(c2, tag, c1),
            nowMillis = millis(2026, 12, 4, 7, 30),
            timeZone = tz,
        )
        assertEquals(2, beforeFirst.courses.size)
        assertEquals("高等数学", beforeFirst.courses.first().event.name)
        assertTrue(beforeFirst.hero is TodayHeroState.Upcoming)
        val upcomingHero = beforeFirst.hero as TodayHeroState.Upcoming
        assertEquals("高等数学", upcomingHero.course.event.name)
        assertEquals(30, upcomingHero.minutesUntilStart)
        assertEquals(2, upcomingHero.remainingCount)

        // 09:00 -> 正在上 c1，下节预告为 c2
        val duringFirst = TodayDomain.buildTodayScheduleSummary(
            events = listOf(c2, c1),
            nowMillis = millis(2026, 12, 4, 9, 0),
            timeZone = tz,
        )
        assertTrue(duringFirst.hero is TodayHeroState.Ongoing)
        val ongoingHero = duringFirst.hero as TodayHeroState.Ongoing
        assertEquals("高等数学", ongoingHero.course.event.name)
        assertEquals(45, ongoingHero.remainingMinutes)
        assertEquals("数据结构与算法", ongoingHero.nextAfter?.event?.name)
        assertEquals(1, duringFirst.ongoingCount)
        assertEquals(1, duringFirst.upcomingCount)
        assertEquals(0, duringFirst.finishedCount)

        // 13:00 -> 今日全部结束
        val afterAll = TodayDomain.buildTodayScheduleSummary(
            events = listOf(c1, c2),
            nowMillis = millis(2026, 12, 4, 13, 0),
            timeZone = tz,
        )
        assertTrue(afterAll.hero is TodayHeroState.AllFinished)
        val finishedHero = afterAll.hero as TodayHeroState.AllFinished
        assertEquals(2, finishedHero.totalCount)
        assertEquals("数据结构与算法", finishedHero.lastCourse.event.name)

        // 无课日
        val emptyDay = TodayDomain.buildTodayScheduleSummary(
            events = emptyList(),
            nowMillis = millis(2026, 12, 4, 10, 0),
            timeZone = tz,
        )
        assertEquals(TodayHeroState.NoClassesToday, emptyDay.hero)
    }

    @Test
    fun `urgent deadlines exclude completed sort overdue first and push no-deadline last`() {
        val now = millis(2026, 12, 4, 12, 0)
        val items = listOf(
            TodoItem(TodoSource.GRADER, "done", "已完成实验", "编译原理", now + 3_600_000L, completed = true),
            TodoItem(TodoSource.GENIUS_TA, "none", "阅读拓展材料", "软件工程", 0L, completed = false),
            TodoItem(TodoSource.GRADER, "week", "期中报告", "计算机网络", now + 3 * 24 * 3_600_000L, completed = false),
            TodoItem(TodoSource.GENIUS_TA, "urgent", "Lab 4 内存管理", "操作系统", now + 6 * 3_600_000L, completed = false),
            TodoItem(TodoSource.GRADER, "overdue", "习题集 5", "离散数学", now - 2 * 3_600_000L, completed = false),
            TodoItem(TodoSource.GRADER, "later", "课程大作业", "数据库系统", now + 12 * 24 * 3_600_000L, completed = false),
        )

        val summary = TodayDomain.buildUrgentDeadlines(items, nowMillis = now, limit = 3, timeZone = tz)

        assertEquals(5, summary.totalUnfinishedCount)
        assertEquals(2, summary.urgentOrOverdueCount)
        assertEquals(3, summary.previewItems.size)

        assertEquals("overdue", summary.previewItems[0].item.id)
        assertEquals(NextUrgencyLevel.OVERDUE, summary.previewItems[0].urgency)
        assertEquals("已逾期 2 小时", summary.previewItems[0].relativeDueLabel)

        assertEquals("urgent", summary.previewItems[1].item.id)
        assertEquals(NextUrgencyLevel.URGENT_24H, summary.previewItems[1].urgency)
        assertEquals("剩余 6 小时", summary.previewItems[1].relativeDueLabel)

        assertEquals("week", summary.previewItems[2].item.id)
        assertEquals(NextUrgencyLevel.THIS_WEEK, summary.previewItems[2].urgency)

        // 放宽 limit=10 时，无截止日期项排在最后
        val full = TodayDomain.buildUrgentDeadlines(items, nowMillis = now, limit = 10, timeZone = tz)
        assertEquals("none", full.previewItems.last().item.id)
        assertEquals(NextUrgencyLevel.NO_DEADLINE, full.previewItems.last().urgency)
        assertEquals("无截止日期", full.previewItems.last().formattedDueLabel)
    }

    @Test
    fun `upcoming exams filter past dates and sort ascending`() {
        val now = millis(2026, 12, 4, 9, 0)
        val pastExam = ExamItem().apply {
            memoId = "ex-past"
            courseName = "大学英语"
            examDate = "2026-12-03"
            examTime = "09:00-11:00"
        }
        val todayExam = ExamItem().apply {
            memoId = "ex-today"
            courseName = "数据结构"
            examDate = "2026/12/04"
            examTime = "14:00-16:00"
        }
        val futureExam = ExamItem().apply {
            memoId = "ex-future"
            courseName = "操作系统"
            examDate = "2026年12月08日"
            examTime = "08:30-10:30"
        }

        val result = TodayDomain.buildUpcomingExams(
            exams = listOf(futureExam, pastExam, todayExam),
            nowMillis = now,
            limit = 2,
            timeZone = tz,
        )

        assertEquals(2, result.size)
        assertEquals("数据结构", result[0].exam.courseName)
        assertEquals("今天", result[0].countdownLabel)
        assertEquals("操作系统", result[1].exam.courseName)
        assertEquals("4 天后", result[1].countdownLabel)
    }

    @Test
    fun `capability route prefers next plugin and falls back cleanly`() {
        assertEquals(
            TodayDomain.CAP_NEXT_TODO,
            TodayDomain.resolveTargetCapability(TodayDomain.ROUTE_TODO) { it == TodayDomain.CAP_NEXT_TODO || it == TodayDomain.CAP_LEGACY_TODO },
        )
        assertEquals(
            TodayDomain.CAP_LEGACY_TODO,
            TodayDomain.resolveTargetCapability(TodayDomain.ROUTE_TODO) { it == TodayDomain.CAP_LEGACY_TODO },
        )
        assertNull(
            TodayDomain.resolveTargetCapability(TodayDomain.ROUTE_TODO) { false },
        )
    }

    @Test
    fun `editorial date eyebrow and plugin metadata match API 15 contract`() {
        val ts = millis(2026, 12, 4, 8, 30)
        assertEquals("12月4日 · 周五 · 第 14 周", TodayDomain.formatEditorialDateEyebrow(ts, 14, tz))
        assertEquals("12月4日 · 周五", TodayDomain.formatEditorialDateEyebrow(ts, null, tz))
        assertEquals("早安", TodayDomain.timeGreeting(ts, tz))

        val plugin = NextTodayUiPlugin()
        assertEquals("com.stupidtree.hita.ui.next.today", plugin.id)
        assertEquals(15, plugin.requiresApi)
    }
}
