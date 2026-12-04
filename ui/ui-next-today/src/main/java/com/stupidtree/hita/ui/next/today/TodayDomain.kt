package com.stupidtree.hita.ui.next.today

import com.stupidtree.hita.api.TodoItem
import com.stupidtree.hita.api.TodoSource
import com.stupidtree.hita.ui.next.design.NextUrgencyLevel
import com.stupidtree.hitax.data.model.eas.ExamItem
import com.stupidtree.hitax.data.model.timetable.EventItem
import com.stupidtree.hitax.data.model.timetable.TimePeriodInDay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

/**
 * 课程在当日时间线中的实时状态。
 */
enum class TodayCourseStatus {
    ONGOING,
    UPCOMING,
    FINISHED,
}

/**
 * 节次起止范围（1-based，闭区间）。
 */
data class PeriodRange(
    val startPeriod: Int,
    val endPeriod: Int,
) {
    val spanCount: Int
        get() = (endPeriod - startPeriod + 1).coerceAtLeast(1)
}

/**
 * 今日时间线中的单条课程/日程视图模型。
 */
data class TodayCourseItem(
    val event: EventItem,
    val status: TodayCourseStatus,
    val progress: Float,
    val periodRange: PeriodRange?,
    val periodLabel: String?,
    val startTimeLabel: String,
    val endTimeLabel: String,
    val timeRangeLabel: String,
    val durationMinutes: Int,
    val colorKey: String,
)

/**
 * 顶部焦点 Hero 卡片的聚合状态。
 */
sealed class TodayHeroState {
    data class Ongoing(
        val course: TodayCourseItem,
        val remainingMinutes: Int,
        val nextAfter: TodayCourseItem?,
        val totalCount: Int,
        val finishedCount: Int,
    ) : TodayHeroState()

    data class Upcoming(
        val course: TodayCourseItem,
        val minutesUntilStart: Int,
        val remainingCount: Int,
        val totalCount: Int,
    ) : TodayHeroState()

    data class AllFinished(
        val totalCount: Int,
        val lastCourse: TodayCourseItem,
    ) : TodayHeroState()

    data object NoClassesToday : TodayHeroState()
}

/**
 * 今日课程时间线完整聚合结果。
 */
data class TodayScheduleSummary(
    val courses: List<TodayCourseItem>,
    val hero: TodayHeroState,
    val ongoingCount: Int,
    val upcomingCount: Int,
    val finishedCount: Int,
)

/**
 * 临近 DDL 单条预览模型。
 */
data class TodayDeadlineItem(
    val item: TodoItem,
    val urgency: NextUrgencyLevel,
    val relativeDueLabel: String,
    val formattedDueLabel: String,
)

/**
 * 临近 DDL 聚合结果。
 */
data class TodayDeadlineSummary(
    val previewItems: List<TodayDeadlineItem>,
    val totalUnfinishedCount: Int,
    val urgentOrOverdueCount: Int,
)

/**
 * 近期考试速览模型。
 */
data class TodayExamPreview(
    val exam: ExamItem,
    val daysUntil: Int?,
    val countdownLabel: String,
    val sortKey: Long,
)

/**
 * 跨插件能力路由定义：优先尝试新整合包插件，不可用时回退至既有官方插件。
 */
data class CapabilityRoute(
    val primary: String,
    val fallback: String? = null,
)

/**
 * 「今日融合首页」纯 JVM 业务逻辑与格式化工具集。
 */
object TodayDomain {
    const val CAP_NEXT_TIMETABLE = "hita.ui.next.timetable"
    const val CAP_LEGACY_TIMETABLE = "hita.ui.timetable"
    const val CAP_NEXT_TODO = "hita.ui.next.todo"
    const val CAP_LEGACY_TODO = "hita.ui.todo"
    const val CAP_NEXT_STUDY = "hita.ui.next.study"
    const val CAP_LEGACY_EAS = "hita.ui.eas"
    const val CAP_AI = "hita.ui.ai"

    val ROUTE_TIMETABLE = CapabilityRoute(CAP_NEXT_TIMETABLE, CAP_LEGACY_TIMETABLE)
    val ROUTE_TODO = CapabilityRoute(CAP_NEXT_TODO, CAP_LEGACY_TODO)
    val ROUTE_STUDY = CapabilityRoute(CAP_NEXT_STUDY, CAP_LEGACY_EAS)
    val ROUTE_AI = CapabilityRoute(CAP_AI, null)

    val AI_PRESET_PROMPTS: List<String> = listOf(
        "今天还有什么课",
        "最近有哪些 DDL",
        "帮我规划本周复习",
    )

    private const val MILLIS_PER_MINUTE = 60_000L
    private const val MILLIS_PER_DAY = 24L * 60L * MILLIS_PER_MINUTE
    private val EXAM_DATE_REGEX = Regex("""(\d{4})\D+(\d{1,2})\D+(\d{1,2})""")

    fun resolveTargetCapability(
        route: CapabilityRoute,
        isAvailable: (String) -> Boolean,
    ): String? {
        if (isAvailable(route.primary)) return route.primary
        val fallback = route.fallback
        if (fallback != null && isAvailable(fallback)) return fallback
        return null
    }

    /**
     * 计算 [nowMillis] 所在自然日的 `[00:00:00.000, 次日 00:00:00.000)` 时间窗。
     */
    fun todayDayWindow(
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Pair<Long, Long> {
        val start = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMillis = start.timeInMillis
        start.add(Calendar.DAY_OF_YEAR, 1)
        val endMillis = start.timeInMillis
        return startMillis to endMillis
    }

    /**
     * 生成期刊风格日期眉题，例如 `12月4日 · 周五 · 第 14 周`。
     */
    fun formatEditorialDateEyebrow(
        nowMillis: Long,
        weekNumber: Int? = null,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val weekday = weekdayLabel(cal.get(Calendar.DAY_OF_WEEK))
        return buildString {
            append("${month}月${day}日 · $weekday")
            if (weekNumber != null && weekNumber > 0) {
                append(" · 第 $weekNumber 周")
            }
        }
    }

    /**
     * 根据当前小时返回克制的时段问候语。
     */
    fun timeGreeting(
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val hour = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
            .get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 0..4 -> "夜深了"
            in 5..8 -> "早安"
            in 9..11 -> "上午好"
            in 12..13 -> "午安"
            in 14..17 -> "下午好"
            else -> "晚上好"
        }
    }

    fun weekdayLabel(calendarDayOfWeek: Int): String = when (calendarDayOfWeek) {
        Calendar.MONDAY -> "周一"
        Calendar.TUESDAY -> "周二"
        Calendar.WEDNESDAY -> "周三"
        Calendar.THURSDAY -> "周四"
        Calendar.FRIDAY -> "周五"
        Calendar.SATURDAY -> "周六"
        Calendar.SUNDAY -> "周日"
        else -> ""
    }

    /**
     * 解析课程节次范围。
     *
     * 重要契约：`EventItem.lastNumber` 表示**持续节数（span length）**而非结束节次，
     * 因此 `endPeriod = fromNumber + lastNumber - 1`（例如第 3-4 节对应 `fromNumber=3, lastNumber=2`）。
     * 当 ICS 导入事件缺少节次信息（`fromNumber <= 0 || lastNumber <= 0`）时，回退至与课表作息结构时间区间匹配。
     */
    fun resolvePeriodRange(
        event: EventItem,
        scheduleStructure: List<TimePeriodInDay> = emptyList(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): PeriodRange? {
        if (event.fromNumber > 0 && event.lastNumber > 0) {
            val start = event.fromNumber
            val end = start + event.lastNumber - 1
            return PeriodRange(startPeriod = start, endPeriod = end.coerceAtLeast(start))
        }

        if (scheduleStructure.isNotEmpty()) {
            val fromMin = minuteOfDay(event.from.time, timeZone)
            val toMin = minuteOfDay(event.to.time, timeZone)
            if (toMin > fromMin) {
                val matchedIndices = scheduleStructure.mapIndexedNotNull { index, period ->
                    val pStart = period.from.hour * 60 + period.from.minute
                    val pEnd = period.to.hour * 60 + period.to.minute
                    if (pEnd > fromMin && pStart < toMin) index else null
                }
                if (matchedIndices.isNotEmpty()) {
                    return PeriodRange(
                        startPeriod = matchedIndices.first() + 1,
                        endPeriod = matchedIndices.last() + 1,
                    )
                }
            }
        }

        if (event.fromNumber > 0) {
            return PeriodRange(startPeriod = event.fromNumber, endPeriod = event.fromNumber)
        }
        return null
    }

    fun formatPeriodRange(range: PeriodRange?): String? {
        if (range == null) return null
        return if (range.startPeriod == range.endPeriod) {
            "第 ${range.startPeriod} 节"
        } else {
            "第 ${range.startPeriod}–${range.endPeriod} 节"
        }
    }

    fun formatCompactPeriodRange(range: PeriodRange?): String? {
        if (range == null) return null
        return if (range.startPeriod == range.endPeriod) {
            "${range.startPeriod}节"
        } else {
            "${range.startPeriod}–${range.endPeriod}节"
        }
    }

    fun formatHourMinute(
        millis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val formatter = SimpleDateFormat("HH:mm", Locale.US).apply {
            this.timeZone = timeZone
        }
        return formatter.format(Date(millis))
    }

    fun formatTimeRange(
        fromMillis: Long,
        toMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String = "${formatHourMinute(fromMillis, timeZone)}–${formatHourMinute(toMillis, timeZone)}"

    fun computeCourseStatus(
        fromMillis: Long,
        toMillis: Long,
        nowMillis: Long,
    ): TodayCourseStatus = when {
        nowMillis < fromMillis -> TodayCourseStatus.UPCOMING
        toMillis > fromMillis && nowMillis < toMillis -> TodayCourseStatus.ONGOING
        else -> TodayCourseStatus.FINISHED
    }

    fun computeCourseProgress(
        fromMillis: Long,
        toMillis: Long,
        nowMillis: Long,
    ): Float {
        if (toMillis <= fromMillis) {
            return if (nowMillis >= toMillis) 1f else 0f
        }
        val ratio = (nowMillis - fromMillis).toDouble() / (toMillis - fromMillis).toDouble()
        return ratio.toFloat().coerceIn(0f, 1f)
    }

    fun computeRemainingMinutes(targetMillis: Long, nowMillis: Long): Int {
        val diff = targetMillis - nowMillis
        if (diff <= 0L) return 0
        return ceil(diff.toDouble() / MILLIS_PER_MINUTE.toDouble()).toInt()
    }

    fun formatRemainingInClass(minutes: Int): String = when {
        minutes <= 1 -> "即将下课"
        minutes < 60 -> "剩余 $minutes 分钟"
        else -> {
            val hours = minutes / 60
            val rem = minutes % 60
            if (rem == 0) "剩余 $hours 小时" else "剩余 $hours 小时 $rem 分钟"
        }
    }

    fun formatCountdownUntilStart(minutes: Int): String = when {
        minutes <= 0 -> "即将开始"
        minutes < 60 -> "$minutes 分钟后开始"
        else -> {
            val hours = minutes / 60
            val rem = minutes % 60
            if (rem == 0) "$hours 小时后开始" else "$hours 小时 $rem 分钟后开始"
        }
    }

    fun eventTypeLabel(type: EventItem.TYPE?): String = when (type) {
        EventItem.TYPE.CLASS -> "课程"
        EventItem.TYPE.EXAM -> "考试"
        EventItem.TYPE.OTHER -> "日程"
        EventItem.TYPE.TAG -> "标记"
        null -> "日程"
    }

    /**
     * 聚合今日全部日程：按开始时间排序、判定实时状态与进度，并推导出顶部 Hero 卡焦点态。
     */
    fun buildTodayScheduleSummary(
        events: List<EventItem>,
        nowMillis: Long,
        scheduleStructure: List<TimePeriodInDay> = emptyList(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): TodayScheduleSummary {
        val filtered = events
            .filter { it.type != EventItem.TYPE.TAG }
            .sortedWith(
                compareBy<EventItem>(
                    { it.from.time },
                    { it.to.time },
                    { if (it.fromNumber > 0) it.fromNumber else Int.MAX_VALUE },
                    { it.name },
                )
            )

        val courses = filtered.map { event ->
            val fromMs = event.from.time
            val toMs = event.to.time
            val status = computeCourseStatus(fromMs, toMs, nowMillis)
            val progress = computeCourseProgress(fromMs, toMs, nowMillis)
            val periodRange = resolvePeriodRange(event, scheduleStructure, timeZone)
            val startLabel = formatHourMinute(fromMs, timeZone)
            val endLabel = formatHourMinute(toMs, timeZone)
            val durationMin = ((toMs - fromMs) / MILLIS_PER_MINUTE).toInt().coerceAtLeast(0)
            val key = event.subjectId.takeIf { it.isNotBlank() } ?: event.name
            TodayCourseItem(
                event = event,
                status = status,
                progress = progress,
                periodRange = periodRange,
                periodLabel = formatPeriodRange(periodRange),
                startTimeLabel = startLabel,
                endTimeLabel = endLabel,
                timeRangeLabel = "$startLabel–$endLabel",
                durationMinutes = durationMin,
                colorKey = key,
            )
        }

        val ongoingList = courses.filter { it.status == TodayCourseStatus.ONGOING }
        val upcomingList = courses.filter { it.status == TodayCourseStatus.UPCOMING }
        val finishedList = courses.filter { it.status == TodayCourseStatus.FINISHED }

        val hero: TodayHeroState = when {
            ongoingList.isNotEmpty() -> {
                val active = ongoingList.first()
                TodayHeroState.Ongoing(
                    course = active,
                    remainingMinutes = computeRemainingMinutes(active.event.to.time, nowMillis),
                    nextAfter = upcomingList.firstOrNull(),
                    totalCount = courses.size,
                    finishedCount = finishedList.size,
                )
            }
            upcomingList.isNotEmpty() -> {
                val next = upcomingList.first()
                TodayHeroState.Upcoming(
                    course = next,
                    minutesUntilStart = computeRemainingMinutes(next.event.from.time, nowMillis),
                    remainingCount = upcomingList.size,
                    totalCount = courses.size,
                )
            }
            courses.isNotEmpty() -> {
                TodayHeroState.AllFinished(
                    totalCount = courses.size,
                    lastCourse = courses.last(),
                )
            }
            else -> TodayHeroState.NoClassesToday
        }

        return TodayScheduleSummary(
            courses = courses,
            hero = hero,
            ongoingCount = ongoingList.size,
            upcomingCount = upcomingList.size,
            finishedCount = finishedList.size,
        )
    }

    /**
     * 筛选并排序临近未完成 DDL：有截止时间者优先按截止时刻升序（已逾期排最前），无截止时间排最后。
     */
    fun buildUrgentDeadlines(
        items: List<TodoItem>,
        nowMillis: Long,
        limit: Int = 3,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): TodayDeadlineSummary {
        val unfinished = items
            .filter { !it.completed }
            .sortedWith(
                compareBy<TodoItem>(
                    { it.dueAt <= 0L },
                    { if (it.dueAt > 0L) it.dueAt else Long.MAX_VALUE },
                    { it.title },
                )
            )

        val dateFormatter = SimpleDateFormat("MM-dd HH:mm", Locale.US).apply {
            this.timeZone = timeZone
        }

        var urgentCount = 0
        val mapped = unfinished.map { item ->
            val urgency = NextUrgencyLevel.fromDueAt(
                dueAtMillis = item.dueAt,
                nowMillis = nowMillis,
                completed = item.completed,
            )
            if (urgency == NextUrgencyLevel.OVERDUE || urgency == NextUrgencyLevel.URGENT_24H) {
                urgentCount++
            }
            TodayDeadlineItem(
                item = item,
                urgency = urgency,
                relativeDueLabel = formatRelativeDeadline(item.dueAt, nowMillis),
                formattedDueLabel = if (item.dueAt > 0L) {
                    dateFormatter.format(Date(item.dueAt))
                } else {
                    "无截止日期"
                },
            )
        }

        return TodayDeadlineSummary(
            previewItems = mapped.take(limit.coerceAtLeast(0)),
            totalUnfinishedCount = unfinished.size,
            urgentOrOverdueCount = urgentCount,
        )
    }

    fun formatRelativeDeadline(dueAtMillis: Long, nowMillis: Long): String {
        if (dueAtMillis <= 0L) return "无截止时间"
        val diff = dueAtMillis - nowMillis
        if (diff < 0L) {
            val elapsedMin = ((-diff) / MILLIS_PER_MINUTE).coerceAtLeast(1L)
            return when {
                elapsedMin < 60L -> "已逾期 $elapsedMin 分钟"
                elapsedMin < 24L * 60L -> "已逾期 ${elapsedMin / 60L} 小时"
                else -> "已逾期 ${elapsedMin / (24L * 60L)} 天"
            }
        }
        val remMin = ((diff + MILLIS_PER_MINUTE - 1L) / MILLIS_PER_MINUTE).coerceAtLeast(1L)
        return when {
            remMin < 60L -> "剩余 $remMin 分钟"
            remMin < 24L * 60L -> "剩余 ${remMin / 60L} 小时"
            else -> "剩余 ${remMin / (24L * 60L)} 天"
        }
    }

    fun todoSourceLabel(source: TodoSource): String = when (source) {
        TodoSource.GRADER -> "Grader"
        TodoSource.GENIUS_TA -> "GeniusTA"
    }

    /**
     * 解析并筛选近期未过期考试安排（仅在已登录教务且存在考表时展示）。
     */
    fun buildUpcomingExams(
        exams: List<ExamItem>,
        nowMillis: Long,
        limit: Int = 2,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<TodayExamPreview> {
        val (todayStart, _) = todayDayWindow(nowMillis, timeZone)
        return exams.mapNotNull { exam ->
            val parsedDayStart = parseExamDateStartMillis(exam.examDate, timeZone)
            if (parsedDayStart != null && parsedDayStart < todayStart) {
                return@mapNotNull null
            }
            val daysUntil = parsedDayStart?.let {
                ((it - todayStart) / MILLIS_PER_DAY).toInt().coerceAtLeast(0)
            }
            val countdown = when (daysUntil) {
                0 -> "今天"
                1 -> "明天"
                null -> exam.examDate?.takeIf { it.isNotBlank() } ?: "待定"
                else -> "$daysUntil 天后"
            }
            TodayExamPreview(
                exam = exam,
                daysUntil = daysUntil,
                countdownLabel = countdown,
                sortKey = parsedDayStart ?: Long.MAX_VALUE,
            )
        }.sortedWith(
            compareBy<TodayExamPreview>(
                { it.sortKey },
                { it.exam.examTime.orEmpty() },
                { it.exam.courseName.orEmpty() },
            )
        ).take(limit.coerceAtLeast(0))
    }

    internal fun parseExamDateStartMillis(
        rawDate: String?,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long? {
        if (rawDate.isNullOrBlank()) return null
        val match = EXAM_DATE_REGEX.find(rawDate.trim()) ?: return null
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance(timeZone).apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return runCatching { cal.timeInMillis }.getOrNull()
    }

    private fun minuteOfDay(millis: Long, timeZone: TimeZone): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }
}
