package com.stupidtree.hita.ui.next.study

import com.stupidtree.hita.api.ClassroomRoom
import com.stupidtree.hita.api.ScoreEntry
import com.stupidtree.hita.api.ScoreReport
import com.stupidtree.hita.ui.next.design.NextScoreTier
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanCategory
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanCourse
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanDetail
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanGroup
import com.stupidtree.hitax.data.model.eas.TermItem
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 成绩单聚合统计指标（纯 JVM 可测）。
 */
internal data class StudyScoreSummary(
    val officialGpa: String,
    val calculatedGpa: String,
    val displayGpa: String,
    val isOfficialGpa: Boolean,
    val officialRank: String,
    val weightedAverage: String,
    val weightedAverageValue: Double?,
    val totalCredits: Int,
    val passedCredits: Int,
    val courseCount: Int,
    val passedCount: Int,
    val failedCount: Int,
    val tierCounts: Map<NextScoreTier, Int>,
) {
    val hasOfficialSummary: Boolean
        get() = officialGpa != "-" || officialRank != "-"

    val passSummary: String
        get() = if (courseCount > 0) "$passedCount / $courseCount" else "-"
}

internal data class ScoreTierGroup(
    val tier: NextScoreTier,
    val entries: List<ScoreEntry>,
)

/**
 * 培养方案课程分类筛选枚举。
 */
internal enum class TrainingCategoryKind(val label: String) {
    ALL("全部"),
    REQUIRED("必修"),
    ELECTIVE("选修"),
    GENERAL("通识"),
    OTHER("其他"),
}

internal data class TrainingCategorySummary(
    val id: String,
    val name: String,
    val kind: TrainingCategoryKind,
    val earnedCredits: Double,
    val requiredCredits: Double,
    val plannedCredits: Double,
    val completionRatio: Float,
    val completionPercent: Int,
    val completedCourseCount: Int,
    val totalCourseCount: Int,
    val courses: List<ShenzhenTrainingPlanCourse>,
)

internal data class TrainingPlanSummary(
    val planName: String,
    val subtitle: String,
    val earnedCredits: Double,
    val requiredCredits: Double,
    val completionRatio: Float,
    val completionPercent: Int,
    val completedCourseCount: Int,
    val totalCourseCount: Int,
    val categories: List<TrainingCategorySummary>,
)

/**
 * 空教室节次预设筛选。
 */
internal enum class ClassroomPeriodPreset(
    val label: String,
    val periods: Set<Int>,
) {
    ALL_DAY_FREE("全天无课", (1..12).toSet()),
    P1_2("1–2节", setOf(1, 2)),
    P3_4("3–4节", setOf(3, 4)),
    P5_6("5–6节", setOf(5, 6)),
    P7_8("7–8节", setOf(7, 8)),
    P9_10("9–10节", setOf(9, 10)),
    P11_12("11–12节", setOf(11, 12)),
    MORNING("上午 1–4", setOf(1, 2, 3, 4)),
    AFTERNOON("下午 5–8", setOf(5, 6, 7, 8)),
    EVENING("晚上 9–12", setOf(9, 10, 11, 12)),
}

internal enum class ClassroomCapacityFilter(
    val label: String,
    val minCapacity: Int,
) {
    ANY("全部容量", 0),
    MEDIUM("≥50 座", 50),
    LARGE("≥100 座", 100),
}

internal data class AvailableClassroom(
    val room: ClassroomRoom,
    val buildingName: String,
    val occupiedPeriodsToday: Set<Int>,
    val freePeriodsToday: List<Int>,
) {
    val freeSummary: String
        get() = formatPeriodRanges(freePeriodsToday)
}

/**
 * 标准 4.0 绩点换算（当教务未直接返回官方学期 GPA 时作为本地参考值）。
 */
internal fun scoreToGpaPoint(score: Int): Double = when {
    score >= 90 -> 4.0
    score >= 85 -> 3.7
    score >= 82 -> 3.3
    score >= 78 -> 3.0
    score >= 75 -> 2.7
    score >= 72 -> 2.3
    score >= 68 -> 2.0
    score >= 64 -> 1.5
    score >= 60 -> 1.0
    else -> 0.0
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

internal fun computeStudyScoreSummary(report: ScoreReport?): StudyScoreSummary {
    val entries = report?.entries.orEmpty()
    val officialGpa = formatOfficialGpa(report?.gpa)
    val officialRank = formatOfficialRank(report?.rank, report?.total)

    val emptyTierCounts = NextScoreTier.entries.associateWith { 0 }
    if (entries.isEmpty()) {
        return StudyScoreSummary(
            officialGpa = officialGpa,
            calculatedGpa = "-",
            displayGpa = officialGpa,
            isOfficialGpa = officialGpa != "-",
            officialRank = officialRank,
            weightedAverage = "-",
            weightedAverageValue = null,
            totalCredits = 0,
            passedCredits = 0,
            courseCount = 0,
            passedCount = 0,
            failedCount = 0,
            tierCounts = emptyTierCounts,
        )
    }

    var totalCredits = 0
    var passedCredits = 0
    var passedCount = 0
    var weightedScoreSum = 0.0
    var weightedGpaSum = 0.0
    var positiveCreditSum = 0L
    var simpleScoreSum = 0.0
    var simpleGpaSum = 0.0
    val counts = emptyTierCounts.toMutableMap()

    for (entry in entries) {
        val safeCredits = entry.credits.coerceAtLeast(0)
        val gpaPoint = scoreToGpaPoint(entry.score)
        val tier = NextScoreTier.fromScore(entry.score)
        counts[tier] = (counts[tier] ?: 0) + 1

        totalCredits += safeCredits
        simpleScoreSum += entry.score.toDouble()
        simpleGpaSum += gpaPoint
        if (safeCredits > 0) {
            positiveCreditSum += safeCredits.toLong()
            weightedScoreSum += entry.score.toDouble() * safeCredits.toDouble()
            weightedGpaSum += gpaPoint * safeCredits.toDouble()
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
    val gpaValue = if (positiveCreditSum > 0L) {
        weightedGpaSum / positiveCreditSum.toDouble()
    } else {
        simpleGpaSum / entries.size.toDouble()
    }

    val weightedAverage = if (averageValue.isFinite()) {
        String.format(Locale.US, "%.1f", averageValue)
    } else {
        "-"
    }
    val calculatedGpa = if (gpaValue.isFinite()) {
        String.format(Locale.US, "%.2f", gpaValue)
    } else {
        "-"
    }
    val hasOfficial = officialGpa != "-"
    val displayGpa = if (hasOfficial) officialGpa else calculatedGpa

    return StudyScoreSummary(
        officialGpa = officialGpa,
        calculatedGpa = calculatedGpa,
        displayGpa = displayGpa,
        isOfficialGpa = hasOfficial,
        officialRank = officialRank,
        weightedAverage = weightedAverage,
        weightedAverageValue = averageValue.takeIf { it.isFinite() },
        totalCredits = totalCredits,
        passedCredits = passedCredits,
        courseCount = entries.size,
        passedCount = passedCount,
        failedCount = entries.size - passedCount,
        tierCounts = counts.toMap(),
    )
}

internal fun filterScoresByTier(
    entries: List<ScoreEntry>,
    tier: NextScoreTier?,
): List<ScoreEntry> {
    if (tier == null) return entries
    return entries.filter { NextScoreTier.fromScore(it.score) == tier }
}

internal fun groupScoresByTier(entries: List<ScoreEntry>): List<ScoreTierGroup> {
    if (entries.isEmpty()) return emptyList()
    return NextScoreTier.entries.mapNotNull { tier ->
        val matched = entries
            .filter { NextScoreTier.fromScore(it.score) == tier }
            .sortedByDescending { it.score }
        if (matched.isEmpty()) null else ScoreTierGroup(tier = tier, entries = matched)
    }
}

internal fun resolveTargetTerm(
    terms: List<TermItem>,
    selected: TermItem?,
): TermItem? {
    if (terms.isEmpty()) return null
    if (selected != null) {
        terms.firstOrNull { it == selected || (it.getCode().isNotBlank() && it.getCode() == selected.getCode()) }
            ?.let { return it }
    }
    return terms.firstOrNull { it.isCurrent } ?: terms.first()
}

internal fun formatTermDisplayName(term: TermItem): String {
    val explicitName = term.name.trim()
    if (explicitName.isNotEmpty()) return explicitName
    val combined = "${term.yearName}${term.termName}".trim()
    if (combined.isNotEmpty()) return combined
    return term.getCode().trim().ifEmpty { "未知学期" }
}

internal fun safeCourseName(entry: ScoreEntry): String =
    entry.courseName.trim().ifEmpty { "未命名课程" }

internal fun classifyTrainingCategory(
    name: String,
    group: ShenzhenTrainingPlanGroup?,
    courses: List<ShenzhenTrainingPlanCourse>,
): TrainingCategoryKind {
    val combined = listOfNotNull(
        name.trim(),
        group?.name?.trim(),
        group?.type?.trim(),
    ).joinToString(" ")

    return when {
        combined.contains("通识") || combined.contains("素质") || combined.contains("人文") || combined.contains("社科") ->
            TrainingCategoryKind.GENERAL
        combined.contains("选修") || combined.contains("任选") || combined.contains("限选") ->
            TrainingCategoryKind.ELECTIVE
        combined.contains("必修") || combined.contains("核心") || combined.contains("基础") ->
            TrainingCategoryKind.REQUIRED
        group?.required == true -> TrainingCategoryKind.REQUIRED
        group?.required == false -> TrainingCategoryKind.ELECTIVE
        courses.isNotEmpty() -> {
            val requiredFlags = courses.mapNotNull { it.required }
            when {
                requiredFlags.isEmpty() -> TrainingCategoryKind.OTHER
                requiredFlags.count { it } >= requiredFlags.count { !it } -> TrainingCategoryKind.REQUIRED
                else -> TrainingCategoryKind.ELECTIVE
            }
        }
        else -> TrainingCategoryKind.OTHER
    }
}

internal fun aggregateTrainingPlan(detail: ShenzhenTrainingPlanDetail): TrainingPlanSummary {
    val rawCategories: List<ShenzhenTrainingPlanCategory> = if (detail.categories.isNotEmpty()) {
        detail.categories
    } else {
        detail.courses
            .groupBy { course ->
                course.courseCategory?.trim()?.takeIf { it.isNotEmpty() }
                    ?: course.groupName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "其他课程"
            }
            .entries
            .mapIndexed { idx, (catName, courses) ->
                ShenzhenTrainingPlanCategory(
                    id = "fallback_$idx",
                    name = catName,
                    group = null,
                    courses = courses,
                )
            }
    }

    val categorySummaries = rawCategories.mapIndexed { index, category ->
        val safeName = category.name.trim().ifEmpty { category.group?.name?.trim().orEmpty().ifEmpty { "课程组 ${index + 1}" } }
        val courses = category.courses
        val earned = courses
            .filter { it.completed == true }
            .sumOf { (it.credits ?: 0.0).coerceAtLeast(0.0) }
        val planned = courses.sumOf { (it.credits ?: 0.0).coerceAtLeast(0.0) }
        val required = category.group?.minimumCredits?.takeIf { it > 0.0 }
            ?: category.credits.takeIf { it > 0.0 }
            ?: planned
        val ratio = if (required > 0.0) {
            (earned / required).coerceIn(0.0, 1.0).toFloat()
        } else {
            0f
        }
        val completedCount = courses.count { it.completed == true }

        TrainingCategorySummary(
            id = category.id.ifBlank { "cat_${index}_$safeName" },
            name = safeName,
            kind = classifyTrainingCategory(safeName, category.group, courses),
            earnedCredits = earned,
            requiredCredits = required,
            plannedCredits = planned,
            completionRatio = ratio,
            completionPercent = (ratio * 100f).roundToInt().coerceIn(0, 100),
            completedCourseCount = completedCount,
            totalCourseCount = courses.size,
            courses = courses,
        )
    }

    val canonicalCourses = if (detail.courses.isNotEmpty()) {
        detail.courses
    } else {
        categorySummaries.flatMap { it.courses }
    }
    val totalEarned = canonicalCourses
        .filter { it.completed == true }
        .sumOf { (it.credits ?: 0.0).coerceAtLeast(0.0) }
    val totalRequired = detail.totalCredits.takeIf { it > 0.0 }
        ?: categorySummaries.sumOf { it.requiredCredits }
    val overallRatio = if (totalRequired > 0.0) {
        (totalEarned / totalRequired).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }

    val plan = detail.plan
    val planTitle = plan.name.trim().ifEmpty {
        listOfNotNull(plan.majorName.trim().ifEmpty { null }, "培养方案").joinToString(" ")
    }
    val subtitle = listOfNotNull(
        plan.majorName.trim().ifEmpty { null },
        plan.grade.trim().takeIf { it.isNotEmpty() }?.let { "${it}级" },
        plan.degreeName.trim().ifEmpty { null },
    ).joinToString(" · ")

    return TrainingPlanSummary(
        planName = planTitle,
        subtitle = subtitle,
        earnedCredits = totalEarned,
        requiredCredits = totalRequired,
        completionRatio = overallRatio,
        completionPercent = (overallRatio * 100f).roundToInt().coerceIn(0, 100),
        completedCourseCount = canonicalCourses.count { it.completed == true },
        totalCourseCount = canonicalCourses.size,
        categories = categorySummaries,
    )
}

internal fun filterTrainingCategories(
    categories: List<TrainingCategorySummary>,
    kind: TrainingCategoryKind,
): List<TrainingCategorySummary> {
    if (kind == TrainingCategoryKind.ALL) return categories
    return categories.filter { it.kind == kind }
}

internal fun formatCredits(value: Double): String {
    if (!value.isFinite() || value < 0.0) return "0.0"
    return String.format(Locale.US, "%.1f", value)
}

internal fun filterAvailableClassrooms(
    rooms: List<ClassroomRoom>,
    buildingName: String,
    dayOfWeek: Int,
    requiredFreePeriods: Set<Int>,
    minCapacity: Int = 0,
    maxPeriod: Int = 12,
): List<AvailableClassroom> {
    val safeMax = maxPeriod.coerceAtLeast(1)
    val allPeriods = (1..safeMax).toSet()
    val effectiveRequired = if (requiredFreePeriods.isEmpty()) allPeriods else requiredFreePeriods

    return rooms
        .asSequence()
        .filter { it.capacity >= minCapacity }
        .mapNotNull { room ->
            val occupiedToday = room.occupied
                .asSequence()
                .filter { it.dayOfWeek == dayOfWeek && it.period in 1..safeMax }
                .map { it.period }
                .toSet()
            if (effectiveRequired.any { it in occupiedToday }) {
                null
            } else {
                val freePeriods = (1..safeMax).filter { it !in occupiedToday }
                AvailableClassroom(
                    room = room,
                    buildingName = buildingName.trim(),
                    occupiedPeriodsToday = occupiedToday,
                    freePeriodsToday = freePeriods,
                )
            }
        }
        .sortedWith(compareBy<AvailableClassroom>({ naturalRoomSortKey(it.room.name) }, { it.room.name }))
        .toList()
}

private fun naturalRoomSortKey(name: String): String {
    val digits = Regex("\\d+").replace(name.trim()) { match ->
        match.value.padStart(6, '0')
    }
    return digits.lowercase(Locale.ROOT)
}

internal fun formatPeriodRanges(periods: List<Int>, maxPeriod: Int = 12): String {
    val sorted = periods.filter { it in 1..maxPeriod }.distinct().sorted()
    if (sorted.isEmpty()) return "当日已满"
    if (sorted.size == maxPeriod) return "全天 1–${maxPeriod} 节空闲"

    val ranges = mutableListOf<String>()
    var start = sorted.first()
    var prev = start
    for (i in 1 until sorted.size) {
        val current = sorted[i]
        if (current == prev + 1) {
            prev = current
        } else {
            ranges.add(if (start == prev) "$start" else "$start–$prev")
            start = current
            prev = current
        }
    }
    ranges.add(if (start == prev) "$start" else "$start–$prev")
    return "${ranges.joinToString("、")} 节空闲"
}

internal fun formatDayOfWeekLabel(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "周一"
    2 -> "周二"
    3 -> "周三"
    4 -> "周四"
    5 -> "周五"
    6 -> "周六"
    7 -> "周日"
    else -> "周一"
}

internal fun currentDayOfWeek1To7(calendarDayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)): Int =
    when (calendarDayOfWeek) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }

internal fun formatSafeAccountSubtitle(
    major: String?,
    grade: String?,
    school: String?,
    fallbackSubtitle: String?,
): String {
    val academic = listOfNotNull(
        school?.trim()?.takeIf { it.isNotEmpty() },
        major?.trim()?.takeIf { it.isNotEmpty() },
        grade?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it.endsWith("级")) it else "${it}级" },
    )
    if (academic.isNotEmpty()) return academic.joinToString(" · ")
    val raw = fallbackSubtitle?.trim().orEmpty()
    if (raw.isEmpty()) return "教务系统已连接"
    if (raw.length >= 7 && raw.all { it.isDigit() }) {
        return "${raw.take(3)}••••${raw.takeLast(2)}"
    }
    return raw
}
