package com.stupidtree.hita.ui.score

import com.stupidtree.hita.api.ScoreEntry
import com.stupidtree.hita.api.ScoreReport
import com.stupidtree.hitax.data.model.eas.TermItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreStatsTest {

    @Test
    fun classifyScoreTier_coversAllGradeBoundaries() {
        assertEquals(ScoreTier.EXCELLENT, classifyScoreTier(100))
        assertEquals(ScoreTier.EXCELLENT, classifyScoreTier(90))
        assertEquals(ScoreTier.GOOD, classifyScoreTier(89))
        assertEquals(ScoreTier.GOOD, classifyScoreTier(80))
        assertEquals(ScoreTier.FAIR, classifyScoreTier(79))
        assertEquals(ScoreTier.FAIR, classifyScoreTier(70))
        assertEquals(ScoreTier.PASS, classifyScoreTier(69))
        assertEquals(ScoreTier.PASS, classifyScoreTier(60))
        assertEquals(ScoreTier.FAIL, classifyScoreTier(59))
        assertEquals(ScoreTier.FAIL, classifyScoreTier(0))
    }

    @Test
    fun computeScoreOverview_calculatesWeightedAverageCreditsAndPassCounts() {
        val term = TermItem("2025-2026", "2025-2026学年", "1", "秋季")
        val report = ScoreReport(
            term = term,
            gpa = "3.856",
            rank = "5",
            total = "120",
            entries = listOf(
                ScoreEntry(courseName = "数据结构", credits = 4, score = 95, termName = term.name),
                ScoreEntry(courseName = "大学物理", credits = 2, score = 80, termName = term.name),
                ScoreEntry(courseName = "形势与政策", credits = 1, score = 55, termName = term.name),
            ),
        )

        val metrics = computeScoreOverview(report)

        assertEquals("3.86", metrics.officialGpa)
        assertEquals("5 / 120", metrics.officialRank)
        // (95*4 + 80*2 + 55*1) / 7 = 595 / 7 = 85.0
        assertEquals("85.0", metrics.weightedAverage)
        assertEquals(7, metrics.totalCredits)
        assertEquals(6, metrics.passedCredits)
        assertEquals(3, metrics.courseCount)
        assertEquals(2, metrics.passedCount)
        assertEquals(1, metrics.failedCount)
        assertEquals("2 / 3 门", metrics.passSummary)
        assertTrue(metrics.hasOfficialSummary)
    }

    @Test
    fun computeScoreOverview_handlesEmptyAndZeroCreditInputsWithoutDivByZero() {
        val term = TermItem("2025-2026", "2025-2026学年", "2", "春季")

        val emptyMetrics = computeScoreOverview(
            ScoreReport(term = term, gpa = "", rank = "", total = "", entries = emptyList()),
        )
        assertEquals("-", emptyMetrics.officialGpa)
        assertEquals("-", emptyMetrics.officialRank)
        assertEquals("-", emptyMetrics.weightedAverage)
        assertEquals(0, emptyMetrics.totalCredits)
        assertEquals("-", emptyMetrics.passSummary)
        assertFalse(emptyMetrics.hasOfficialSummary)

        val zeroCreditMetrics = computeScoreOverview(
            ScoreReport(
                term = term,
                gpa = "N/A",
                rank = "12",
                total = "",
                entries = listOf(
                    ScoreEntry(courseName = "通识讲座", credits = 0, score = 90),
                    ScoreEntry(courseName = "劳动教育", credits = -1, score = 70),
                ),
            ),
        )
        assertEquals("N/A", zeroCreditMetrics.officialGpa)
        assertEquals("12", zeroCreditMetrics.officialRank)
        assertEquals("80.0", zeroCreditMetrics.weightedAverage)
        assertEquals(0, zeroCreditMetrics.totalCredits)
        assertEquals(2, zeroCreditMetrics.passedCount)
        assertTrue(zeroCreditMetrics.hasOfficialSummary)
    }

    @Test
    fun resolveTargetTerm_prefersSelectedThenCurrentThenFirst() {
        val t1 = TermItem("2024-2025", "2024-2025学年", "1", "秋季")
        val t2 = TermItem("2024-2025", "2024-2025学年", "2", "春季").apply { isCurrent = true }
        val t3 = TermItem("2025-2026", "2025-2026学年", "1", "秋季")
        val terms = listOf(t1, t2, t3)

        assertNull(resolveTargetTerm(emptyList(), t1))
        assertEquals(t2, resolveTargetTerm(terms, null))
        assertEquals(t3, resolveTargetTerm(terms, t3))
        assertEquals(t2, resolveTargetTerm(terms, TermItem("2020-2021", "2020", "1", "秋")))
        assertEquals(t1, resolveTargetTerm(listOf(t1, t3), null))
    }

    @Test
    fun formatTermDisplayName_handlesBlankNameFallbacks() {
        val normal = TermItem("2025-2026", "2025-2026学年", "1", "秋季")
        assertEquals("2025-2026学年秋季", formatTermDisplayName(normal))

        val codeOnly = TermItem("2025", "", "01", "").apply { name = "  " }
        assertEquals("202501", formatTermDisplayName(codeOnly))
    }
}
