package com.stupidtree.hita.ui.next.study

import com.stupidtree.hita.api.ScoreReport
import com.stupidtree.hitax.data.model.eas.ExamItem
import com.stupidtree.hitax.data.model.eas.TermItem
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private val campusZone = TimeZone.getTimeZone("Asia/Shanghai")
private val utc = TimeZone.getTimeZone("UTC")
private val datePattern = Regex("""^(\d{4})[-/.年](\d{1,2})[-/.月](\d{1,2})(?!\d)""")
private val startPattern = Regex("""^\s*(\d{1,2})[:：](\d{2})(?!\d)""")
internal const val EXAM_LOOKAHEAD_DAYS = 14
internal const val TREND_TERM_LIMIT = 8

internal data class StudyExamPreview(val exam: ExamItem, val days: Int, val start: Int?) {
    val countdown get() = when (days) {
        0 -> "今天"
        1 -> "明天"
        else -> "$days 天后"
    }
}

private fun dayIndex(year: Int, month: Int, day: Int): Long? = runCatching {
    Calendar.getInstance(utc, Locale.ROOT).apply {
        clear()
        isLenient = false
        set(year, month - 1, day)
    }.timeInMillis / 86_400_000L
}.getOrNull()

internal fun upcomingStudyExams(exams: List<ExamItem>, nowMillis: Long): List<StudyExamPreview> {
    val now = Calendar.getInstance(campusZone, Locale.ROOT).apply { timeInMillis = nowMillis }
    val today = dayIndex(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH))
        ?: return emptyList()
    val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    return exams.mapNotNull { exam ->
        val (year, month, day) = datePattern.find(exam.examDate.orEmpty().trim())?.destructured
            ?: return@mapNotNull null
        val days = (dayIndex(year.toInt(), month.toInt(), day.toInt()) ?: return@mapNotNull null) - today
        if (days !in 0L..EXAM_LOOKAHEAD_DAYS.toLong()) return@mapNotNull null
        val start = startPattern.find(exam.examTime.orEmpty())?.let {
            val (h, m) = it.destructured
            if (h.toInt() in 0..23 && m.toInt() in 0..59) h.toInt() * 60 + m.toInt() else null
        }
        if (days == 0L && start != null && start < minute) return@mapNotNull null
        StudyExamPreview(exam, days.toInt(), start)
    }.distinctBy {
        listOf(it.exam.courseName, it.days, it.exam.examTime, it.exam.examLocation)
    }.sortedWith(compareBy({ it.days }, { it.start ?: Int.MAX_VALUE }, { it.exam.courseName.orEmpty() }))
}

internal data class StudyTrendPoint(
    val label: String,
    val gpa: Double?,
    val official: Boolean,
    val average: Double?,
    val credits: Long?,
)

internal fun recentTrendTerms(terms: List<TermItem>) =
    terms.filter { it.yearCode.isNotBlank() && it.termCode.isNotBlank() }
        .distinctBy { it.yearCode to it.termCode }
        .sortedWith(compareBy<TermItem>(
            { Regex("""\d{4}""").find(it.yearCode)?.value?.toIntOrNull() ?: 0 },
            { it.yearCode },
            { it.termCode.toIntOrNull() ?: Int.MAX_VALUE },
            { it.termCode },
        )).takeLast(TREND_TERM_LIMIT)

internal fun studyTrendPoint(term: TermItem, report: ScoreReport?): StudyTrendPoint {
    val official = report?.gpa?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..5.0 }
    val valid = report?.entries.orEmpty().filter { it.score in 0..100 }
    val weighted = valid.filter { it.credits > 0 }
    val credits = weighted.sumOf { it.credits.toLong() }
    val average = if (credits > 0) weighted.sumOf { it.score.toDouble() * it.credits } / credits else null
    val estimate = if (credits > 0) weighted.sumOf { scoreToGpaPoint(it.score) * it.credits } / credits else null
    return StudyTrendPoint(formatTermDisplayName(term), official ?: estimate, official != null,
        average, credits.takeIf { valid.isNotEmpty() })
}
