package com.stupidtree.hita.ui.next.study

import com.stupidtree.hita.api.ScoreEntry
import com.stupidtree.hita.api.ScoreReport
import com.stupidtree.hitax.data.model.eas.ExamItem
import com.stupidtree.hitax.data.model.eas.TermItem
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class StudyInsightsTest {
    private val now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai")).apply {
        clear(); set(2031, Calendar.JANUARY, 10, 11, 0)
    }.timeInMillis
    private fun exam(n: String, d: String, t: String = "", location: String = "") = ExamItem().apply {
        courseName = n; examDate = d; examTime = t; examLocation = location
    }
    private fun term(y: Int, c: Int) = TermItem(y.toString(), y.toString(), c.toString(), "学期 $c")

    @Test fun countdownWindowAndCampusTime() {
        val entries = listOf(
            exam("稍后", "2031-01-10", "14:30–16:30", "示例楼 A · 座位 03"),
            exam("已开考", "2031-01-10", "09:00"), exam("逾期", "2031-01-09"),
            exam("明天", "2031/01/11", "9:00"), exam("当天待定", "2031年1月10日"),
            exam("边界", "2031.01.24"), exam("超出", "2031-01-25"),
        )
        val points = upcomingStudyExams(entries, now)
        assertEquals(listOf("稍后", "当天待定", "明天", "边界"), points.map { it.exam.courseName })
        assertEquals(listOf("今天", "今天", "明天", "14 天后"), points.map { it.countdown })
        assertEquals("示例楼 A · 座位 03", points.first().exam.examLocation)
    }
    @Test fun emptyInvalidAndDuplicateExams() {
        val one = exam("样例", "2031-01-11")
        assertTrue(upcomingStudyExams(emptyList(), now).isEmpty())
        assertEquals(listOf(one), upcomingStudyExams(listOf(one, one, exam("无日期", "待定"),
            exam("无效", "2031-01-32")), now).map { it.exam })
    }
    @Test fun officialGpaAndCreditWeightedAverage() {
        val term = term(2030, 9)
        val point = studyTrendPoint(term, ScoreReport(term, "4.12", "", "", listOf(
            ScoreEntry("示例极高分", 3, 100, null), ScoreEntry("示例极低分", 1, 0, null),
            ScoreEntry("无学分", 0, 100, null), ScoreEntry("无效", 99, 101, null))))
        assertEquals(4.12, point.gpa!!, 1e-8); assertTrue(point.official)
        assertEquals(75.0, point.average!!, 1e-8); assertEquals(4L, point.credits)
    }
    @Test fun missingNotPlottedAndInvalidGpaFallsBack() {
        val term = term(2030, 1)
        val report = ScoreReport(term, "NaN", "", "", listOf(ScoreEntry("示例", 1, 0, null)))
        val point = studyTrendPoint(term, report)
        assertEquals(0.0, point.gpa!!, 1e-8); assertFalse(point.official)
        assertNull(studyTrendPoint(term, null).average)
        assertNull(studyTrendPoint(term, report.copy(entries = listOf(ScoreEntry("无学分", 0, 90, null)))).gpa)
        assertEquals(listOf(term), recentTrendTerms(listOf(term)))
    }
    @Test fun chronologicalDeduplicatedBoundedHistory() {
        val history = (1..10).reversed().map { term(2030, it) } + listOf(term(2030, 10), term(2031, 1))
        val codes = recentTrendTerms(history).map { it.yearCode to it.termCode }
        assertEquals(TREND_TERM_LIMIT, codes.size)
        assertEquals("2030" to "4", codes.first()); assertEquals("2031" to "1", codes.last())
    }
}
