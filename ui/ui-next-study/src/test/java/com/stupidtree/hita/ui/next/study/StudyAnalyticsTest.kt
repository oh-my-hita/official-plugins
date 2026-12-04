package com.stupidtree.hita.ui.next.study

import com.stupidtree.hita.api.ClassroomRoom
import com.stupidtree.hita.api.ClassroomSlot
import com.stupidtree.hita.api.ScoreEntry
import com.stupidtree.hita.api.ScoreReport
import com.stupidtree.hita.ui.next.design.NextScoreTier
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlan
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanCategory
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanCourse
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanDetail
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanGroup
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanLevel
import com.stupidtree.hitax.data.model.eas.TermItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class StudyAnalyticsTest {

    private fun sampleTerm(
        code: String = "2025-1",
        name: String = "2025秋",
        isCurrent: Boolean = false,
    ): TermItem = TermItem(
        yearCode = "2025",
        yearName = "2025",
        termCode = code,
        termName = "秋",
    ).apply {
        this.name = name
        this.isCurrent = isCurrent
    }

    @Test
    fun computeStudyScoreSummary_handlesNullAndEmptyEntries() {
        val nullSummary = computeStudyScoreSummary(null)
        assertEquals("-", nullSummary.officialGpa)
        assertEquals("-", nullSummary.calculatedGpa)
        assertEquals("-", nullSummary.displayGpa)
        assertEquals("-", nullSummary.weightedAverage)
        assertEquals(0, nullSummary.totalCredits)
        assertEquals(0, nullSummary.courseCount)
        assertEquals("-", nullSummary.passSummary)
        assertNull(nullSummary.weightedAverageValue)

        val emptyWithOfficial = computeStudyScoreSummary(
            ScoreReport(
                term = sampleTerm(),
                gpa = "3.854",
                rank = "5",
                total = "120",
                entries = emptyList(),
            ),
        )
        assertEquals("3.85", emptyWithOfficial.officialGpa)
        assertEquals("3.85", emptyWithOfficial.displayGpa)
        assertTrue(emptyWithOfficial.isOfficialGpa)
        assertEquals("5 / 120", emptyWithOfficial.officialRank)
        assertEquals("-", emptyWithOfficial.weightedAverage)
        assertEquals(0, emptyWithOfficial.courseCount)
    }

    @Test
    fun computeStudyScoreSummary_weightedAverageGpaAndZeroCreditEdgeCases() {
        val entries = listOf(
            ScoreEntry(courseName = "高等数学", credits = 4, score = 95, termName = "2025秋"), // 4.0
            ScoreEntry(courseName = "数据结构", credits = 3, score = 85, termName = "2025秋"), // 3.7
            ScoreEntry(courseName = "大学体育", credits = 0, score = 70, termName = "2025秋"), // ignored in weighted denom
            ScoreEntry(courseName = "离散数学", credits = 2, score = 55, termName = "2025秋"), // 0.0 fail
        )
        val report = ScoreReport(
            term = sampleTerm(),
            gpa = "",
            rank = "-",
            total = "-",
            entries = entries,
        )
        val summary = computeStudyScoreSummary(report)

        // Weighted avg: (95*4 + 85*3 + 55*2) / (4+3+2) = (380 + 255 + 110) / 9 = 745 / 9 = 82.777... -> 82.8
        assertEquals("82.8", summary.weightedAverage)
        // Weighted GPA: (4.0*4 + 3.7*3 + 0.0*2) / 9 = 27.1 / 9 = 3.0111... -> 3.01
        assertEquals("3.01", summary.calculatedGpa)
        assertEquals("3.01", summary.displayGpa)
        assertFalse(summary.isOfficialGpa)
        assertEquals(9, summary.totalCredits)
        assertEquals(7, summary.passedCredits)
        assertEquals(4, summary.courseCount)
        assertEquals(3, summary.passedCount)
        assertEquals(1, summary.failedCount)
        assertEquals("3 / 4", summary.passSummary)
        assertEquals(1, summary.tierCounts[NextScoreTier.EXCELLENT])
        assertEquals(1, summary.tierCounts[NextScoreTier.GOOD])
        assertEquals(1, summary.tierCounts[NextScoreTier.PASS])
        assertEquals(1, summary.tierCounts[NextScoreTier.FAIL])
    }

    @Test
    fun computeStudyScoreSummary_allZeroOrNegativeCreditsFallsBackToSimpleAverage() {
        val entries = listOf(
            ScoreEntry(courseName = "新生研讨课", credits = 0, score = 90, termName = null),
            ScoreEntry(courseName = "形势与政策", credits = -1, score = 80, termName = null),
        )
        val summary = computeStudyScoreSummary(
            ScoreReport(term = sampleTerm(), gpa = "-", rank = "", total = "", entries = entries),
        )
        assertEquals("85.0", summary.weightedAverage)
        assertEquals(0, summary.totalCredits)
        assertEquals(2, summary.passedCount)
        // Simple GPA mean: (4.0 + 3.0) / 2 = 3.50
        assertEquals("3.50", summary.calculatedGpa)
    }

    @Test
    fun scoreTierMappingAndGrouping_boundariesAndOrder() {
        assertEquals(NextScoreTier.EXCELLENT, NextScoreTier.fromScore(100))
        assertEquals(NextScoreTier.EXCELLENT, NextScoreTier.fromScore(90))
        assertEquals(NextScoreTier.GOOD, NextScoreTier.fromScore(89))
        assertEquals(NextScoreTier.GOOD, NextScoreTier.fromScore(80))
        assertEquals(NextScoreTier.PASS, NextScoreTier.fromScore(79))
        assertEquals(NextScoreTier.PASS, NextScoreTier.fromScore(60))
        assertEquals(NextScoreTier.FAIL, NextScoreTier.fromScore(59))
        assertEquals(NextScoreTier.FAIL, NextScoreTier.fromScore(0))

        val entries = listOf(
            ScoreEntry("课程A", 2, 65, null),
            ScoreEntry("课程B", 3, 92, null),
            ScoreEntry("课程C", 2, 98, null),
            ScoreEntry("课程D", 2, 50, null),
        )
        val groups = groupScoresByTier(entries)
        assertEquals(listOf(NextScoreTier.EXCELLENT, NextScoreTier.PASS, NextScoreTier.FAIL), groups.map { it.tier })
        assertEquals(listOf("课程C", "课程B"), groups.first().entries.map { it.courseName })
        assertEquals(1, filterScoresByTier(entries, NextScoreTier.FAIL).size)
        assertEquals(4, filterScoresByTier(entries, null).size)
    }

    @Test
    fun resolveTargetTerm_prefersSelectedThenCurrentThenFirst() {
        val t1 = sampleTerm(code = "2024-1", name = "2024秋", isCurrent = false)
        val t2 = sampleTerm(code = "2025-1", name = "2025秋", isCurrent = true)
        val t3 = sampleTerm(code = "2025-2", name = "2026春", isCurrent = false)

        assertNull(resolveTargetTerm(emptyList(), null))
        assertEquals(t2, resolveTargetTerm(listOf(t1, t2, t3), null))
        assertEquals(t3, resolveTargetTerm(listOf(t1, t2, t3), t3))
        assertEquals(t1, resolveTargetTerm(listOf(t1, t3), null))
    }

    @Test
    fun aggregateTrainingPlan_computesOverallAndCategoryCreditsAndFilters() {
        val plan = ShenzhenTrainingPlan(
            id = "plan-cs",
            name = "计算机科学与技术培养方案",
            majorName = "计算机科学与技术",
            grade = "2024",
            degreeName = "工学学士",
            level = ShenzhenTrainingPlanLevel.UNDERGRADUATE,
        )
        val reqGroup = ShenzhenTrainingPlanGroup(
            id = "g-req",
            name = "专业必修模块",
            required = true,
            minimumCredits = 10.0,
        )
        val genGroup = ShenzhenTrainingPlanGroup(
            id = "g-gen",
            name = "通识教育模块",
            required = false,
            minimumCredits = 4.0,
        )
        val c1 = ShenzhenTrainingPlanCourse(
            id = "c1",
            courseCode = "CS101",
            courseName = "计算机导论",
            credits = 3.0,
            required = true,
            completed = true,
        )
        val c2 = ShenzhenTrainingPlanCourse(
            id = "c2",
            courseCode = "CS201",
            courseName = "操作系统",
            credits = 4.0,
            required = true,
            completed = true,
        )
        val c3 = ShenzhenTrainingPlanCourse(
            id = "c3",
            courseCode = "CS301",
            courseName = "编译原理",
            credits = 3.0,
            required = true,
            completed = false,
        )
        val c4 = ShenzhenTrainingPlanCourse(
            id = "c4",
            courseCode = "GE101",
            courseName = "科技伦理",
            credits = 2.0,
            required = false,
            completed = true,
        )
        val c5 = ShenzhenTrainingPlanCourse(
            id = "c5",
            courseCode = "GE102",
            courseName = "艺术鉴赏",
            credits = 2.0,
            required = false,
            completed = true,
        )

        val detail = ShenzhenTrainingPlanDetail(
            plan = plan,
            groups = listOf(reqGroup, genGroup),
            courses = listOf(c1, c2, c3, c4, c5),
            categories = listOf(
                ShenzhenTrainingPlanCategory(
                    id = "cat-req",
                    name = "专业必修",
                    group = reqGroup,
                    courses = listOf(c1, c2, c3),
                ),
                ShenzhenTrainingPlanCategory(
                    id = "cat-gen",
                    name = "通识素质",
                    group = genGroup,
                    courses = listOf(c4, c5),
                ),
            ),
        )

        val summary = aggregateTrainingPlan(detail)
        // Total courses credits = 3+4+3+2+2 = 14.0, earned = 3+4+2+2 = 11.0
        assertEquals(11.0, summary.earnedCredits, 0.001)
        assertEquals(14.0, summary.requiredCredits, 0.001)
        assertEquals(79, summary.completionPercent)
        assertEquals(4, summary.completedCourseCount)
        assertEquals(5, summary.totalCourseCount)

        val requiredCats = filterTrainingCategories(summary.categories, TrainingCategoryKind.REQUIRED)
        assertEquals(1, requiredCats.size)
        assertEquals(7.0, requiredCats.first().earnedCredits, 0.001)
        assertEquals(10.0, requiredCats.first().requiredCredits, 0.001)
        assertEquals(70, requiredCats.first().completionPercent)

        val generalCats = filterTrainingCategories(summary.categories, TrainingCategoryKind.GENERAL)
        assertEquals(1, generalCats.size)
        assertEquals(100, generalCats.first().completionPercent)
        assertTrue(filterTrainingCategories(summary.categories, TrainingCategoryKind.ELECTIVE).isEmpty())
    }

    @Test
    fun aggregateTrainingPlan_fallsBackToCourseGroupingWhenCategoriesEmpty() {
        val plan = ShenzhenTrainingPlan(
            id = "p2",
            name = "测试方案",
            level = ShenzhenTrainingPlanLevel.UNDERGRADUATE,
        )
        val courses = listOf(
            ShenzhenTrainingPlanCourse(
                id = "1",
                courseCode = "EE101",
                courseName = "电路基础",
                courseCategory = "学科基础必修",
                credits = 4.0,
                required = true,
                completed = true,
            ),
            ShenzhenTrainingPlanCourse(
                id = "2",
                courseCode = "CS402",
                courseName = "机器学习选修",
                courseCategory = "专业选修课",
                credits = 2.0,
                required = false,
                completed = false,
            ),
        )
        val detail = ShenzhenTrainingPlanDetail(
            plan = plan,
            groups = emptyList(),
            courses = courses,
            categories = emptyList(),
        )
        val summary = aggregateTrainingPlan(detail)
        assertEquals(2, summary.categories.size)
        assertEquals(4.0, summary.earnedCredits, 0.001)
        assertEquals(6.0, summary.requiredCredits, 0.001)
        assertEquals(1, filterTrainingCategories(summary.categories, TrainingCategoryKind.ELECTIVE).size)
    }

    @Test
    fun filterAvailableClassrooms_respectsDayPeriodCapacityAndNaturalSort() {
        val rooms = listOf(
            ClassroomRoom(
                id = "r10",
                name = "T210",
                capacity = 120,
                occupied = listOf(
                    ClassroomSlot(dayOfWeek = 1, period = 3),
                    ClassroomSlot(dayOfWeek = 1, period = 4),
                ),
            ),
            ClassroomRoom(
                id = "r2",
                name = "T202",
                capacity = 45,
                occupied = listOf(
                    ClassroomSlot(dayOfWeek = 2, period = 3), // different day!
                ),
            ),
            ClassroomRoom(
                id = "r1",
                name = "T201",
                capacity = 80,
                occupied = emptyList(),
            ),
        )

        // Day 1, periods 3-4: T210 is occupied, T201 and T202 are free
        val day1P34 = filterAvailableClassrooms(
            rooms = rooms,
            buildingName = "正心楼",
            dayOfWeek = 1,
            requiredFreePeriods = ClassroomPeriodPreset.P3_4.periods,
            minCapacity = 0,
        )
        assertEquals(listOf("T201", "T202"), day1P34.map { it.room.name })

        // Day 1, periods 1-2, minCapacity 50: T201 (80) and T210 (120) match; T202 (45) filtered out
        val day1P12Cap50 = filterAvailableClassrooms(
            rooms = rooms,
            buildingName = "正心楼",
            dayOfWeek = 1,
            requiredFreePeriods = ClassroomPeriodPreset.P1_2.periods,
            minCapacity = 50,
        )
        assertEquals(listOf("T201", "T210"), day1P12Cap50.map { it.room.name })
        assertEquals("1–2、5–12 节空闲", day1P12Cap50[1].freeSummary)

        // Day 1, ALL_DAY_FREE: T201 & T202 are completely free on day 1
        val day1AllFree = filterAvailableClassrooms(
            rooms = rooms,
            buildingName = "正心楼",
            dayOfWeek = 1,
            requiredFreePeriods = ClassroomPeriodPreset.ALL_DAY_FREE.periods,
        )
        assertEquals(listOf("T201", "T202"), day1AllFree.map { it.room.name })
        assertEquals("全天 1–12 节空闲", day1AllFree.first().freeSummary)
    }

    @Test
    fun periodRangeAndDayHelpers_formatCleanly() {
        assertEquals("当日已满", formatPeriodRanges(emptyList()))
        assertEquals("全天 1–12 节空闲", formatPeriodRanges((1..12).toList()))
        assertEquals("1–2、5–7、9 节空闲", formatPeriodRanges(listOf(9, 1, 2, 6, 5, 7)))
        assertEquals(1, currentDayOfWeek1To7(Calendar.MONDAY))
        assertEquals(7, currentDayOfWeek1To7(Calendar.SUNDAY))
        assertEquals("周日", formatDayOfWeekLabel(7))
        assertEquals("计算机学院 · 软件工程 · 2024级", formatSafeAccountSubtitle("软件工程", "2024", "计算机学院", "99999999"))
        assertEquals("教务系统已连接", formatSafeAccountSubtitle(null, null, null, ""))
    }
}
