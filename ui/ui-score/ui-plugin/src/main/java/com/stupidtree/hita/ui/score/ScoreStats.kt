package com.stupidtree.hita.ui.score

import com.stupidtree.hita.api.ScoreEntry
import com.stupidtree.hita.api.ScoreReport
import com.stupidtree.hitax.data.model.eas.TermItem
import java.util.Locale

internal enum class ScoreTier(val label: String) {
    EXCELLENT("优秀"),
    GOOD("良好"),
    FAIR("中等"),
    PASS("及格"),
    FAIL("未通过"),
}

internal data class ScoreOverviewMetrics(
    val officialGpa: String,
    val officialRank: String,
    val weightedAverage: String,
    val totalCredits: Int,
    val passedCredits: Int,
    val courseCount: Int,
    val passedCount: Int,
    val failedCount: Int,
) {
    val hasOfficialSummary: Boolean
        get() = officialGpa != "-" || officialRank != "-"

    val passSummary: String
        get() = if (courseCount > 0) "$passedCount / $courseCount 门" else "-"
}

internal fun classifyScoreTier(score: Int): ScoreTier = when {
    score >= 90 -> ScoreTier.EXCELLENT
    score >= 80 -> ScoreTier.GOOD
    score >= 70 -> ScoreTier.FAIR
    score >= 60 -> ScoreTier.PASS
    else -> ScoreTier.FAIL
}

internal fun formatOfficialGpa(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed == "-") return "-"
    val numeric = trimmed.toDoubleOrNull()
    return if (numeric != null && numeric.isFinite()) {
        String.format(Locale.US, "%.2f", numeric)
    } else {
        trimmed
    }
}

internal fun formatOfficialRank(rankRaw: String?, totalRaw: String?): String {
    val rank = rankRaw?.trim().orEmpty()
    val total = totalRaw?.trim().orEmpty()
    if (rank.isEmpty() || rank == "-") return "-"
    return if (total.isNotEmpty() && total != "-") "$rank / $total" else rank
}

internal fun computeScoreOverview(report: ScoreReport?): ScoreOverviewMetrics {
    val entries = report?.entries.orEmpty()
    val officialGpa = formatOfficialGpa(report?.gpa)
    val officialRank = formatOfficialRank(report?.rank, report?.total)

    if (entries.isEmpty()) {
        return ScoreOverviewMetrics(
            officialGpa = officialGpa,
            officialRank = officialRank,
            weightedAverage = "-",
            totalCredits = 0,
            passedCredits = 0,
            courseCount = 0,
            passedCount = 0,
            failedCount = 0,
        )
    }

    var totalCredits = 0
    var passedCredits = 0
    var passedCount = 0
    var weightedScoreSum = 0.0
    var positiveCreditSum = 0L
    var simpleScoreSum = 0.0

    for (entry in entries) {
        val safeCredits = entry.credits.coerceAtLeast(0)
        totalCredits += safeCredits
        simpleScoreSum += entry.score.toDouble()
        if (safeCredits > 0) {
            positiveCreditSum += safeCredits.toLong()
            weightedScoreSum += entry.score.toDouble() * safeCredits.toDouble()
        }
        if (entry.score >= 60) {
            passedCount += 1
            passedCredits += safeCredits
        }
    }

    val averageValue = if (positiveCreditSum > 0L) {
        weightedScoreSum / positiveCreditSum.toDouble()
    } else {
        simpleScoreSum / entries.size.toDouble()
    }
    val weightedAverage = if (averageValue.isFinite()) {
        String.format(Locale.US, "%.1f", averageValue)
    } else {
        "-"
    }

    return ScoreOverviewMetrics(
        officialGpa = officialGpa,
        officialRank = officialRank,
        weightedAverage = weightedAverage,
        totalCredits = totalCredits,
        passedCredits = passedCredits,
        courseCount = entries.size,
        passedCount = passedCount,
        failedCount = entries.size - passedCount,
    )
}

internal fun formatTermDisplayName(term: TermItem): String {
    val explicitName = term.name.trim()
    if (explicitName.isNotEmpty()) return explicitName
    val combined = "${term.yearName}${term.termName}".trim()
    if (combined.isNotEmpty()) return combined
    return term.getCode().trim().ifEmpty { "未知学期" }
}

internal fun resolveTargetTerm(terms: List<TermItem>, selected: TermItem?): TermItem? {
    if (terms.isEmpty()) return null
    if (selected != null) {
        terms.firstOrNull { it == selected }?.let { return it }
    }
    return terms.firstOrNull { it.isCurrent } ?: terms.first()
}

internal fun entryDisplayName(entry: ScoreEntry): String =
    entry.courseName.trim().ifEmpty { "未命名课程" }
