package com.stupidtree.hita.ui.next.todo

import com.stupidtree.hita.api.TodoItem
import com.stupidtree.hita.api.TodoSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextTodoDomainTest {

    private val now = 1_760_000_000_000L

    private fun entry(
        id: String,
        origin: NextTodoOrigin = NextTodoOrigin.GRADER,
        title: String = "作业 $id",
        course: String = "操作系统原理",
        note: String = "",
        dueAt: Long = now + 2 * MILLIS_PER_HOUR,
        completed: Boolean = false,
    ): NextTodoEntry = NextTodoEntry(
        uid = "${origin.name}/$id",
        rawId = id,
        origin = origin,
        title = title,
        courseTitle = course,
        note = note,
        dueAt = dueAt,
        completed = completed,
    )

    @Test
    fun urgencyBucketingCoversAllFiveBucketsAndBoundaries() {
        assertEquals(
            NextTodoUrgencyBucket.OVERDUE,
            NextTodoUrgencyBucket.fromDueAt(dueAtMillis = now - 1L, nowMillis = now, completed = false),
        )
        assertEquals(
            NextTodoUrgencyBucket.CRITICAL,
            NextTodoUrgencyBucket.fromDueAt(dueAtMillis = now, nowMillis = now, completed = false),
        )
        assertEquals(
            NextTodoUrgencyBucket.CRITICAL,
            NextTodoUrgencyBucket.fromDueAt(dueAtMillis = now + MILLIS_PER_DAY, nowMillis = now, completed = false),
        )
        assertEquals(
            NextTodoUrgencyBucket.SOON,
            NextTodoUrgencyBucket.fromDueAt(dueAtMillis = now + MILLIS_PER_DAY + 1L, nowMillis = now, completed = false),
        )
        assertEquals(
            NextTodoUrgencyBucket.SOON,
            NextTodoUrgencyBucket.fromDueAt(dueAtMillis = now + 7 * MILLIS_PER_DAY, nowMillis = now, completed = false),
        )
        assertEquals(
            NextTodoUrgencyBucket.LATER,
            NextTodoUrgencyBucket.fromDueAt(dueAtMillis = now + 7 * MILLIS_PER_DAY + 1L, nowMillis = now, completed = false),
        )
        assertEquals(
            NextTodoUrgencyBucket.LATER,
            NextTodoUrgencyBucket.fromDueAt(dueAtMillis = 0L, nowMillis = now, completed = false),
        )
        assertEquals(
            NextTodoUrgencyBucket.DONE,
            NextTodoUrgencyBucket.fromDueAt(dueAtMillis = now - 5 * MILLIS_PER_DAY, nowMillis = now, completed = true),
        )
    }

    @Test
    fun countdownFormattingCoversOverdueUpcomingNoDeadlineAndDone() {
        assertEquals("已完成", NextTodoPlanner.formatCountdownLabel(now - MILLIS_PER_DAY, now, completed = true))
        assertEquals("无截止时间", NextTodoPlanner.formatCountdownLabel(0L, now, completed = false))
        assertEquals("已逾期 1 分钟", NextTodoPlanner.formatCountdownLabel(now - 10_000L, now, completed = false))
        assertEquals("已逾期 35 分钟", NextTodoPlanner.formatCountdownLabel(now - 35 * MILLIS_PER_MINUTE, now, completed = false))
        assertEquals("已逾期 5 小时", NextTodoPlanner.formatCountdownLabel(now - 5 * MILLIS_PER_HOUR, now, completed = false))
        assertEquals("已逾期 3 天", NextTodoPlanner.formatCountdownLabel(now - 3 * MILLIS_PER_DAY, now, completed = false))
        assertEquals("即将截止", NextTodoPlanner.formatCountdownLabel(now + 20_000L, now, completed = false))
        assertEquals("剩余 45 分钟", NextTodoPlanner.formatCountdownLabel(now + 45 * MILLIS_PER_MINUTE, now, completed = false))
        assertEquals("剩余 12 小时", NextTodoPlanner.formatCountdownLabel(now + 12 * MILLIS_PER_HOUR, now, completed = false))
        assertEquals("剩余 36 小时", NextTodoPlanner.formatCountdownLabel(now + 36 * MILLIS_PER_HOUR, now, completed = false))
        assertEquals("剩余 4 天", NextTodoPlanner.formatCountdownLabel(now + 4 * MILLIS_PER_DAY, now, completed = false))
    }

    @Test
    fun filteringBySourceAndStatusComputesExpectedSubsetsAndCounts() {
        val sample = listOf(
            entry("1", origin = NextTodoOrigin.GRADER, completed = false),
            entry("2", origin = NextTodoOrigin.GRADER, completed = true),
            entry("3", origin = NextTodoOrigin.GENIUS_TA, completed = false),
            entry("4", origin = NextTodoOrigin.LOCAL, completed = false),
            entry("5", origin = NextTodoOrigin.LOCAL, completed = true),
        )

        assertEquals(5, NextTodoPlanner.filter(sample, NextTodoSourceFilter.ALL, NextTodoStatusFilter.ALL).size)
        assertEquals(3, NextTodoPlanner.filter(sample, NextTodoSourceFilter.ALL, NextTodoStatusFilter.PENDING).size)
        assertEquals(2, NextTodoPlanner.filter(sample, NextTodoSourceFilter.ALL, NextTodoStatusFilter.COMPLETED).size)
        assertEquals(
            listOf("GRADER/1"),
            NextTodoPlanner.filter(sample, NextTodoSourceFilter.GRADER, NextTodoStatusFilter.PENDING).map { it.uid },
        )
        assertEquals(
            listOf("GENIUS_TA/3"),
            NextTodoPlanner.filter(sample, NextTodoSourceFilter.GENIUS_TA, NextTodoStatusFilter.ALL).map { it.uid },
        )
        assertEquals(
            listOf("LOCAL/5"),
            NextTodoPlanner.filter(sample, NextTodoSourceFilter.LOCAL, NextTodoStatusFilter.COMPLETED).map { it.uid },
        )

        val srcCounts = NextTodoPlanner.sourceCounts(sample)
        assertEquals(5, srcCounts[NextTodoSourceFilter.ALL])
        assertEquals(2, srcCounts[NextTodoSourceFilter.GRADER])
        assertEquals(1, srcCounts[NextTodoSourceFilter.GENIUS_TA])
        assertEquals(2, srcCounts[NextTodoSourceFilter.LOCAL])

        val localStatusCounts = NextTodoPlanner.statusCounts(sample, NextTodoSourceFilter.LOCAL)
        assertEquals(1, localStatusCounts[NextTodoStatusFilter.PENDING])
        assertEquals(1, localStatusCounts[NextTodoStatusFilter.COMPLETED])
        assertEquals(2, localStatusCounts[NextTodoStatusFilter.ALL])
    }

    @Test
    fun urgencyGroupingOrdersBucketsAndPlacesNoDeadlineAfterDatedItems() {
        assertTrue(NextTodoPlanner.groupByUrgency(emptyList(), now).isEmpty())

        val noDeadline = entry("no-due", origin = NextTodoOrigin.LOCAL, title = "整理复习提纲", dueAt = 0L)
        val laterDated = entry("later", dueAt = now + 10 * MILLIS_PER_DAY)
        val soonItem = entry("soon", dueAt = now + 3 * MILLIS_PER_DAY)
        val criticalItem = entry("critical", dueAt = now + 4 * MILLIS_PER_HOUR)
        val overdueItem = entry("overdue", dueAt = now - 2 * MILLIS_PER_HOUR)
        val doneItem = entry("done", dueAt = now + MILLIS_PER_HOUR, completed = true)

        val sections = NextTodoPlanner.groupByUrgency(
            listOf(doneItem, noDeadline, laterDated, soonItem, criticalItem, overdueItem),
            now,
        )

        assertEquals(
            listOf("urgency_OVERDUE", "urgency_CRITICAL", "urgency_SOON", "urgency_LATER", "urgency_DONE"),
            sections.map { it.key },
        )
        assertEquals(listOf("later", "no-due"), sections[3].items.map { it.rawId })
        assertTrue(sections[4].collapsible)
        assertFalse(sections[0].collapsible)
    }

    @Test
    fun courseGroupingOrdersCoursesByUrgencyAndHandlesBlankCourse() {
        val doneCourseItem = entry("done-c", course = "数据结构", dueAt = now + MILLIS_PER_DAY, completed = true)
        val laterCourseItem = entry("later-c", course = "计算机网络", dueAt = now + 10 * MILLIS_PER_DAY)
        val overdueCourseItem = entry("overdue-c", course = "操作系统", dueAt = now - MILLIS_PER_HOUR)
        val blankCourseItem = entry("blank-c", origin = NextTodoOrigin.LOCAL, course = "   ", dueAt = now + 5 * MILLIS_PER_HOUR)

        val sections = NextTodoPlanner.groupByCourse(
            listOf(doneCourseItem, laterCourseItem, overdueCourseItem, blankCourseItem),
            now,
        )

        assertEquals(
            listOf("操作系统", UNCLASSIFIED_COURSE_TITLE, "计算机网络", "数据结构"),
            sections.map { it.title },
        )
        assertEquals("全部 1 项已完成", sections.last().subtitle)
    }

    @Test
    fun summaryCalculatesPendingUrgent48hOverdueCompletedAndNextDue() {
        val entries = listOf(
            entry("overdue", dueAt = now - MILLIS_PER_HOUR),
            entry("in-12h", dueAt = now + 12 * MILLIS_PER_HOUR),
            entry("in-40h", dueAt = now + 40 * MILLIS_PER_HOUR),
            entry("in-5d", dueAt = now + 5 * MILLIS_PER_DAY),
            entry("no-due", origin = NextTodoOrigin.LOCAL, dueAt = 0L),
            entry("done", dueAt = now + 2 * MILLIS_PER_HOUR, completed = true),
        )

        val summary = NextTodoPlanner.summarize(entries, now)
        assertEquals(6, summary.totalCount)
        assertEquals(5, summary.pendingCount)
        assertEquals(2, summary.urgent48hCount)
        assertEquals(1, summary.overdueCount)
        assertEquals(1, summary.completedCount)
        assertEquals("overdue", summary.nextDueEntry?.rawId)
    }

    @Test
    fun todoItemMappingAndCourseQuerySanitizationWorkCleanly() {
        val sdkItem = TodoItem(
            source = TodoSource.GENIUS_TA,
            id = "lab-01",
            title = "  实验一：进程调度  ",
            courseTitle = "  [2026秋] 操作系统原理  ",
            dueAt = now + MILLIS_PER_DAY,
            completed = false,
        )
        val mapped = sdkItem.toNextTodoEntry()
        assertEquals("GENIUS_TA/lab-01", mapped.uid)
        assertEquals(NextTodoOrigin.GENIUS_TA, mapped.origin)
        assertEquals("实验一：进程调度", mapped.title)
        assertEquals("[2026秋] 操作系统原理", mapped.courseTitle)
        assertEquals("操作系统原理", NextTodoPlanner.buildCourseResourceQuery(mapped.courseTitle))
        assertEquals("计算机网络", NextTodoPlanner.buildCourseResourceQuery("【实验】计算机网络"))
        assertEquals("期末复习", NextTodoPlanner.buildCourseResourceQuery("", fallbackTitle = "期末复习"))
    }

    @Test
    fun graderCookieValidationAndSessionDetectionWork() {
        assertNotNull(NextTodoPlanner.validateGraderCookie(""))
        assertNotNull(NextTodoPlanner.validateGraderCookie("other=test_val"))
        assertNotNull(NextTodoPlanner.validateGraderCookie("sessionid="))
        assertNotNull(NextTodoPlanner.validateGraderCookie("sessionid=test_one; sessionid=test_two"))
        assertNotNull(NextTodoPlanner.validateGraderCookie("sessionid=bad value"))
        assertNull(NextTodoPlanner.validateGraderCookie("sessionid=test_dummy_abc; csrftoken=test_csrf"))

        assertTrue(NextTodoPlanner.hasGraderSession("csrftoken=test_a; sessionid=test_dummy_abc"))
        assertFalse(NextTodoPlanner.hasGraderSession("csrftoken=test_a; sessionid="))
        assertFalse(NextTodoPlanner.hasGraderSession("csrftoken=test_a"))
    }

    @Test
    fun localTodoCodecRoundTripsSpecialCharactersAndFlags() {
        val original = listOf(
            entry(
                id = "loc-1",
                origin = NextTodoOrigin.LOCAL,
                title = "撰写实验报告\t第二版",
                course = "编译原理",
                note = "第一行说明\n包含反斜杠 \\ 和制表符\t结束",
                dueAt = now + 3 * MILLIS_PER_DAY,
                completed = false,
            ),
            entry(
                id = "loc-2",
                origin = NextTodoOrigin.LOCAL,
                title = "无截止长期事项",
                course = "",
                note = "",
                dueAt = 0L,
                completed = true,
            ),
        )

        val encoded = LocalTodoCodec.encode(original)
        val decoded = LocalTodoCodec.decode(encoded)
        assertEquals(original, decoded)
    }
}
