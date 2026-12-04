package com.stupidtree.hita.ui.next.timetable

import com.stupidtree.hitax.data.model.timetable.EventItem
import com.stupidtree.hitax.data.model.timetable.TimePeriodInDay
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * 单个课表节次的纯 JVM 时间槽表示（1-based 节次编号 + 当日分钟区间）。
 */
data class PeriodSlot(
    val period: Int,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
) {
    val startTotalMinutes: Int get() = startHour * 60 + startMinute
    val endTotalMinutes: Int get() = endHour * 60 + endMinute
    val startLabel: String get() = formatHourMinute(startHour, startMinute)
    val endLabel: String get() = formatHourMinute(endHour, endMinute)
}

/**
 * 周表头中单日元数据（`dayOfWeek`: 1=周一 .. 7=周日）。
 */
data class WeekDayHeader(
    val dayOfWeek: Int,
    val shortLabel: String,
    val month: Int,
    val dayOfMonth: Int,
    val dateLabel: String,
    val dayStartMillis: Long,
    val isToday: Boolean,
)

/**
 * 指定周次的完整起止时间窗口与 7 天日历表头。
 */
data class WeekWindow(
    val week: Int,
    val startMillis: Long,
    val endMillisExclusive: Long,
    val days: List<WeekDayHeader>,
    val dateRangeLabel: String,
    val monthLabel: String,
) {
    val endMillisInclusive: Long get() = endMillisExclusive - 1L
    val todayDayOfWeek: Int? get() = days.firstOrNull { it.isToday }?.dayOfWeek
}

/**
 * 解析后的课程节次跨度（1-based 闭区间 `[startPeriod, endPeriod]`，`spanLength` = 连续节数）。
 */
data class PeriodSpan(
    val startPeriod: Int,
    val spanLength: Int,
    val resolvedFromTimestamps: Boolean,
) {
    val endPeriod: Int get() = startPeriod + spanLength - 1
}

/**
 * 网格上已定位的单个事件条目。
 */
data class PlacedEvent(
    val event: EventItem,
    val dayOfWeek: Int,
    val span: PeriodSpan,
    val swatchKey: String,
)

/**
 * 网格中的一个渲染块：可能包含单门课，或同一天节次重叠的多门冲突课程。
 */
data class TimetableSlotBlock(
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val events: List<PlacedEvent>,
) {
    val spanLength: Int get() = (endPeriod - startPeriod + 1).coerceAtLeast(1)
    val primaryEvent: PlacedEvent get() = events.first()
    val conflictCount: Int get() = (events.size - 1).coerceAtLeast(0)
    val hasConflict: Boolean get() = events.size > 1
}

/**
 * 整周网格布局快照（纯数据，便于 Compose 稳定渲染与纯 JVM 单测）。
 */
data class WeekGridModel(
    val window: WeekWindow,
    val periodSlots: List<PeriodSlot>,
    val blocksByDay: Map<Int, List<TimetableSlotBlock>>,
    val allBlocks: List<TimetableSlotBlock>,
    val totalEventCount: Int,
    val hasWeekendEvents: Boolean,
)

/**
 * 当前时间指示线（Today Time Indicator）在网格中的精确位置。
 */
data class TodayIndicatorPosition(
    val dayOfWeek: Int,
    val rowFraction: Float,
    val timeLabel: String,
)

/**
 * OH-MY-HITA Next 现代周课表纯 JVM 核心计算引擎：
 * 涵盖周次窗口与越界钳制、`lastNumber` 跨度与 ICS 时间戳兜底、冲突聚类、今日指示线与周次范围格式化。
 */
object TimetableGridEngine {
    const val MIN_WEEK: Int = 1
    const val DEFAULT_MAX_WEEK: Int = 25
    const val HARD_MAX_WEEK: Int = 30
    private const val MILLIS_PER_DAY: Long = 24L * 60L * 60L * 1000L
    private const val MILLIS_PER_WEEK: Long = 7L * MILLIS_PER_DAY
    private const val INDICATOR_MARGIN_MINUTES: Int = 30

    private val DAY_SHORT_LABELS: List<String> = listOf("一", "二", "三", "四", "五", "六", "日")
    private val DAY_FULL_LABELS: List<String> = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    /**
     * 当 `Timetable.scheduleStructure` 为空时的标准 12 节次兜底时间表。
     */
    val DEFAULT_PERIOD_SLOTS: List<PeriodSlot> = listOf(
        PeriodSlot(1, 8, 30, 9, 15),
        PeriodSlot(2, 9, 20, 10, 5),
        PeriodSlot(3, 10, 25, 11, 10),
        PeriodSlot(4, 11, 15, 12, 0),
        PeriodSlot(5, 14, 0, 14, 45),
        PeriodSlot(6, 14, 50, 15, 35),
        PeriodSlot(7, 15, 55, 16, 40),
        PeriodSlot(8, 16, 45, 17, 30),
        PeriodSlot(9, 18, 45, 19, 30),
        PeriodSlot(10, 19, 35, 20, 20),
        PeriodSlot(11, 20, 30, 21, 15),
        PeriodSlot(12, 21, 20, 22, 5),
    )

    fun resolvePeriodSlots(scheduleStructure: List<TimePeriodInDay>?): List<PeriodSlot> {
        if (scheduleStructure.isNullOrEmpty()) return DEFAULT_PERIOD_SLOTS
        return scheduleStructure.mapIndexed { index, period ->
            PeriodSlot(
                period = index + 1,
                startHour = period.from.hour.coerceIn(0, 23),
                startMinute = period.from.minute.coerceIn(0, 59),
                endHour = period.to.hour.coerceIn(0, 23),
                endMinute = period.to.minute.coerceIn(0, 59),
            )
        }
    }

    /**
     * 将任意时间戳归一化到所在周的周一 00:00:00.000。
     */
    fun normalizeToMondayStart(
        timeMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dowOffset = calendarDowToMondayZeroOffset(cal.get(Calendar.DAY_OF_WEEK))
        if (dowOffset != 0) {
            cal.add(Calendar.DAY_OF_YEAR, -dowOffset)
        }
        return cal.timeInMillis
    }

    fun clampWeek(week: Int, totalWeeks: Int = DEFAULT_MAX_WEEK): Int {
        val safeMax = totalWeeks.coerceIn(MIN_WEEK, HARD_MAX_WEEK)
        return week.coerceIn(MIN_WEEK, safeMax)
    }

    /**
     * 估算课表可选总周数：默认至少提供 25 周（支持 1..25 手势滑周与选择器），
     * 若学期跨度或当前周更大则平滑扩展至最多 30 周。
     */
    fun computeTotalWeeks(
        startTimeMillis: Long,
        endTimeMillis: Long,
        currentWeek: Int = MIN_WEEK,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val startMonday = normalizeToMondayStart(startTimeMillis, timeZone)
        val durationWeeks = if (endTimeMillis > startMonday) {
            ceil((endTimeMillis - startMonday).toDouble() / MILLIS_PER_WEEK.toDouble()).toInt()
        } else {
            DEFAULT_MAX_WEEK
        }
        return maxOf(DEFAULT_MAX_WEEK, durationWeeks, currentWeek).coerceIn(MIN_WEEK, HARD_MAX_WEEK)
    }

    /**
     * 计算未钳制的原始周数（可能 <= 0 表示未开学，或 > totalWeeks 表示已结课）。
     */
    fun computeRawWeekNumber(
        timetableStartMillis: Long,
        targetMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val startMonday = normalizeToMondayStart(timetableStartMillis, timeZone)
        val targetMonday = normalizeToMondayStart(targetMillis, timeZone)
        val diffMillis = targetMonday - startMonday
        // 加上半天做四舍五入，彻底消除夏令时（DST ±1h）导致的整除偏差
        val adjusted = if (diffMillis >= 0L) {
            (diffMillis + MILLIS_PER_DAY / 2L) / MILLIS_PER_WEEK
        } else {
            -(((-diffMillis) + MILLIS_PER_DAY / 2L) / MILLIS_PER_WEEK)
        }
        return adjusted.toInt() + 1
    }

    fun computeCurrentWeek(
        timetableStartMillis: Long,
        nowMillis: Long,
        totalWeeks: Int = DEFAULT_MAX_WEEK,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val raw = computeRawWeekNumber(timetableStartMillis, nowMillis, timeZone)
        return clampWeek(raw, totalWeeks)
    }

    /**
     * 计算第 [week] 周（1-based）的起止时间戳窗口与 7 天日期表头。
     */
    fun computeWeekWindow(
        timetableStartMillis: Long,
        week: Int,
        nowMillis: Long,
        totalWeeks: Int = DEFAULT_MAX_WEEK,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): WeekWindow {
        val clampedWeek = clampWeek(week, totalWeeks)
        val week1Monday = normalizeToMondayStart(timetableStartMillis, timeZone)

        val todayCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val todayYear = todayCal.get(Calendar.YEAR)
        val todayDayOfYear = todayCal.get(Calendar.DAY_OF_YEAR)

        val cursor = Calendar.getInstance(timeZone).apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = week1Monday
            add(Calendar.DAY_OF_YEAR, (clampedWeek - 1) * 7)
        }
        val startMillis = cursor.timeInMillis

        val headers = ArrayList<WeekDayHeader>(7)
        for (i in 0 until 7) {
            val year = cursor.get(Calendar.YEAR)
            val dayOfYear = cursor.get(Calendar.DAY_OF_YEAR)
            val month = cursor.get(Calendar.MONTH) + 1
            val dayOfMonth = cursor.get(Calendar.DAY_OF_MONTH)
            headers.add(
                WeekDayHeader(
                    dayOfWeek = i + 1,
                    shortLabel = DAY_SHORT_LABELS[i],
                    month = month,
                    dayOfMonth = dayOfMonth,
                    dateLabel = if (dayOfMonth == 1 || i == 0) "$month/$dayOfMonth" else "$dayOfMonth",
                    dayStartMillis = cursor.timeInMillis,
                    isToday = (year == todayYear && dayOfYear == todayDayOfYear),
                ),
            )
            cursor.add(Calendar.DAY_OF_YEAR, 1)
        }
        val endMillisExclusive = cursor.timeInMillis

        val firstDay = headers.first()
        val lastDay = headers.last()
        val dateRangeLabel = "${firstDay.month}月${firstDay.dayOfMonth}日 – ${lastDay.month}月${lastDay.dayOfMonth}日"
        val monthLabel = "${firstDay.month}月"

        return WeekWindow(
            week = clampedWeek,
            startMillis = startMillis,
            endMillisExclusive = endMillisExclusive,
            days = headers,
            dateRangeLabel = dateRangeLabel,
            monthLabel = monthLabel,
        )
    }

    /**
     * 解析事件的节次跨度。
     *
     * 重要契约：`EventItem.lastNumber` 表示**连续节数（span length）**而非结束节次，
     * 因此结束节次为 `fromNumber + lastNumber - 1`。
     * 当 `fromNumber <= 0 || lastNumber <= 0`（例如 ICS 导入的日程）时，自动根据
     * `event.from..event.to` 与 `periodSlots` 匹配落位节次与跨度。
     */
    fun resolvePeriodSpan(
        event: EventItem,
        periodSlots: List<PeriodSlot>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): PeriodSpan {
        val slots = periodSlots.ifEmpty { DEFAULT_PERIOD_SLOTS }
        val maxPeriod = slots.size

        if (event.fromNumber > 0 && event.lastNumber > 0) {
            val start = event.fromNumber.coerceIn(1, maxPeriod)
            val end = (event.fromNumber + event.lastNumber - 1).coerceIn(start, maxPeriod)
            return PeriodSpan(
                startPeriod = start,
                spanLength = (end - start + 1).coerceAtLeast(1),
                resolvedFromTimestamps = false,
            )
        }

        val startMin = minuteOfDay(event.from.time, timeZone)
        val rawEndMin = minuteOfDay(event.to.time, timeZone)
        val durationMin = ((event.to.time - event.from.time) / 60_000L).toInt()
        val endMin = when {
            rawEndMin > startMin -> rawEndMin
            durationMin > 0 -> (startMin + durationMin).coerceAtMost(24 * 60)
            else -> (startMin + 45).coerceAtMost(24 * 60)
        }

        val overlapping = slots.filter { slot ->
            slot.startTotalMinutes < endMin && slot.endTotalMinutes > startMin
        }
        if (overlapping.isNotEmpty()) {
            val start = overlapping.first().period
            val end = overlapping.last().period
            return PeriodSpan(
                startPeriod = start,
                spanLength = (end - start + 1).coerceAtLeast(1),
                resolvedFromTimestamps = true,
            )
        }

        // 若落在午休或晚间节次外，就近吸附到中心时刻最接近的节次
        val midMin = (startMin + endMin) / 2
        val nearest = slots.minByOrNull { slot ->
            val slotMid = (slot.startTotalMinutes + slot.endTotalMinutes) / 2
            abs(slotMid - midMin)
        } ?: slots.first()
        val estimatedSpan = max(1, ((endMin - startMin) + 25) / 45)
        val clampedEnd = (nearest.period + estimatedSpan - 1).coerceIn(nearest.period, maxPeriod)
        return PeriodSpan(
            startPeriod = nearest.period,
            spanLength = (clampedEnd - nearest.period + 1).coerceAtLeast(1),
            resolvedFromTimestamps = true,
        )
    }

    /**
     * 过滤属于当前课表与周窗口的事件，并对重复导入的同内容 `CLASS` 事件去重。
     */
    fun filterAndDedupeWeekEvents(
        events: List<EventItem>,
        activeTimetableId: String?,
        window: WeekWindow,
    ): List<EventItem> {
        val targetId = activeTimetableId?.trim().orEmpty()
        val seenClasses = HashSet<String>()
        val result = ArrayList<EventItem>(events.size)

        for (event in events) {
            if (targetId.isNotEmpty() && event.timetableId.isNotBlank() && event.timetableId != targetId) {
                continue
            }
            val startMs = event.from.time
            val endMs = event.to.time
            val inWindow = if (endMs > startMs) {
                startMs < window.endMillisExclusive && endMs > window.startMillis
            } else {
                startMs in window.startMillis until window.endMillisExclusive
            }
            if (!inWindow) continue

            if (event.type == EventItem.TYPE.CLASS) {
                val key = dedupeKey(event)
                if (!seenClasses.add(key)) continue
            }
            result.add(event)
        }
        return result
    }

    /**
     * 将整周事件定位至 1..7 日列与节次行，并把同日重叠课程聚合为冲突块。
     */
    fun buildWeekGrid(
        events: List<EventItem>,
        activeTimetableId: String?,
        window: WeekWindow,
        periodSlots: List<PeriodSlot>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): WeekGridModel {
        val slots = periodSlots.ifEmpty { DEFAULT_PERIOD_SLOTS }
        val filtered = filterAndDedupeWeekEvents(events, activeTimetableId, window)

        val placedByDay = (1..7).associateWith { mutableListOf<PlacedEvent>() }
        for (event in filtered) {
            val dow = dayOfWeekMondayBased(event.from.time, timeZone)
            val span = resolvePeriodSpan(event, slots, timeZone)
            val swatchKey = event.subjectId.trim().ifEmpty { event.name.trim() }
            placedByDay.getValue(dow).add(
                PlacedEvent(
                    event = event,
                    dayOfWeek = dow,
                    span = span,
                    swatchKey = swatchKey,
                ),
            )
        }

        val blocksByDay = LinkedHashMap<Int, List<TimetableSlotBlock>>(7)
        val allBlocks = mutableListOf<TimetableSlotBlock>()
        for (day in 1..7) {
            val clusters = clusterOverlappingDayEvents(day, placedByDay.getValue(day))
            blocksByDay[day] = clusters
            allBlocks.addAll(clusters)
        }

        val hasWeekendEvents = blocksByDay[6].orEmpty().isNotEmpty() || blocksByDay[7].orEmpty().isNotEmpty()
        return WeekGridModel(
            window = window,
            periodSlots = slots,
            blocksByDay = blocksByDay,
            allBlocks = allBlocks,
            totalEventCount = filtered.size,
            hasWeekendEvents = hasWeekendEvents,
        )
    }

    /**
     * 判断当前周是否展示周末列：
     * - 若周末有课：始终展示 7 天；
     * - 若用户手动切换过显示模式：尊重用户选择；
     * - 若周末无课：今日为周六/周日时仍展示 7 天以便高亮今日，其余工作日自动紧凑为 5 天。
     */
    fun shouldShowWeekend(
        hasWeekendEvents: Boolean,
        window: WeekWindow,
        userOverrideShowWeekend: Boolean?,
    ): Boolean {
        if (hasWeekendEvents) return true
        if (userOverrideShowWeekend != null) return userOverrideShowWeekend
        val todayDow = window.todayDayOfWeek
        return todayDow == 6 || todayDow == 7
    }

    /**
     * 计算当周视图内的「当前时间指示线」精确行偏移（`0f..periodSlots.size`）。
     * 若当前周不包含今日，或当前时刻远离上课时间段超过 30 分钟，则返回 `null`。
     */
    fun computeTodayIndicator(
        window: WeekWindow,
        periodSlots: List<PeriodSlot>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): TodayIndicatorPosition? {
        val todayDow = window.todayDayOfWeek ?: return null
        val slots = periodSlots.ifEmpty { DEFAULT_PERIOD_SLOTS }
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val nowMin = hour * 60 + minute

        val firstStart = slots.first().startTotalMinutes
        val lastEnd = slots.last().endTotalMinutes
        if (nowMin < firstStart - INDICATOR_MARGIN_MINUTES || nowMin > lastEnd + INDICATOR_MARGIN_MINUTES) {
            return null
        }

        val rowFraction = when {
            nowMin <= firstStart -> 0f
            nowMin >= lastEnd -> slots.size.toFloat()
            else -> {
                var resolved = slots.size.toFloat()
                for (i in slots.indices) {
                    val slot = slots[i]
                    if (nowMin < slot.startTotalMinutes) {
                        // 课间休息：精准落在上一节与下一节交界处
                        resolved = i.toFloat()
                        break
                    }
                    if (nowMin <= slot.endTotalMinutes) {
                        val length = (slot.endTotalMinutes - slot.startTotalMinutes).coerceAtLeast(1)
                        val progress = (nowMin - slot.startTotalMinutes).toFloat() / length.toFloat()
                        resolved = i.toFloat() + progress.coerceIn(0f, 1f)
                        break
                    }
                }
                resolved
            }
        }

        return TodayIndicatorPosition(
            dayOfWeek = todayDow,
            rowFraction = rowFraction.coerceIn(0f, slots.size.toFloat()),
            timeLabel = formatHourMinute(hour, minute),
        )
    }

    /**
     * 将课程的全部上课周次集合格式化为紧凑的中文周次摘要（支持连续区间与单/双周识别）。
     */
    fun formatWeekRanges(weeks: Collection<Int>): String {
        val sorted = weeks.filter { it > 0 }.distinct().sorted()
        if (sorted.isEmpty()) return ""
        if (sorted.size == 1) return "第 ${sorted.first()} 周"

        // 检查纯单周 / 纯双周等步长序列（至少 3 周）
        if (sorted.size >= 3) {
            val allStep2 = (1 until sorted.size).all { sorted[it] - sorted[it - 1] == 2 }
            if (allStep2) {
                val parity = if (sorted.first() % 2 == 1) "单周" else "双周"
                return "第 ${sorted.first()}–${sorted.last()} 周（$parity）"
            }
        }

        val segments = mutableListOf<String>()
        var rangeStart = sorted.first()
        var prev = sorted.first()
        for (i in 1 until sorted.size) {
            val cur = sorted[i]
            if (cur == prev + 1) {
                prev = cur
            } else {
                segments.add(if (rangeStart == prev) "$rangeStart" else "$rangeStart–$prev")
                rangeStart = cur
                prev = cur
            }
        }
        segments.add(if (rangeStart == prev) "$rangeStart" else "$rangeStart–$prev")
        return "第 ${segments.joinToString("、")} 周"
    }

    fun formatPeriodRange(span: PeriodSpan): String =
        if (span.spanLength <= 1) "第 ${span.startPeriod} 节" else "第 ${span.startPeriod}–${span.endPeriod} 节"

    fun formatDayOfWeekFull(dayOfWeek: Int): String =
        DAY_FULL_LABELS.getOrElse(dayOfWeek - 1) { "周?" }

    fun formatTimeRange(
        event: EventItem,
        periodSlots: List<PeriodSlot>,
        span: PeriodSpan,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val startMs = event.from.time
        val endMs = event.to.time
        if (endMs > startMs) {
            return "${formatClock(startMs, timeZone)}–${formatClock(endMs, timeZone)}"
        }
        val slots = periodSlots.ifEmpty { DEFAULT_PERIOD_SLOTS }
        val startSlot = slots.getOrNull(span.startPeriod - 1)
        val endSlot = slots.getOrNull(span.endPeriod - 1)
        if (startSlot != null && endSlot != null) {
            return "${startSlot.startLabel}–${endSlot.endLabel}"
        }
        return formatClock(startMs, timeZone)
    }

    fun eventTypeLabel(type: EventItem.TYPE): String = when (type) {
        EventItem.TYPE.CLASS -> "课程"
        EventItem.TYPE.EXAM -> "考试"
        EventItem.TYPE.OTHER -> "日程"
        EventItem.TYPE.TAG -> "标记"
    }

    fun dayOfWeekMondayBased(
        timeMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timeMillis }
        return calendarDowToMondayZeroOffset(cal.get(Calendar.DAY_OF_WEEK)) + 1
    }

    private fun clusterOverlappingDayEvents(
        dayOfWeek: Int,
        dayEvents: List<PlacedEvent>,
    ): List<TimetableSlotBlock> {
        if (dayEvents.isEmpty()) return emptyList()
        val sorted = dayEvents.sortedWith(
            compareBy<PlacedEvent> { it.span.startPeriod }
                .thenByDescending { it.span.spanLength }
                .thenBy { it.event.from.time }
                .thenBy { it.event.name },
        )

        val blocks = mutableListOf<TimetableSlotBlock>()
        var currentGroup = mutableListOf(sorted.first())
        var clusterStart = sorted.first().span.startPeriod
        var clusterEnd = sorted.first().span.endPeriod

        for (i in 1 until sorted.size) {
            val item = sorted[i]
            if (item.span.startPeriod <= clusterEnd) {
                currentGroup.add(item)
                clusterStart = min(clusterStart, item.span.startPeriod)
                clusterEnd = max(clusterEnd, item.span.endPeriod)
            } else {
                blocks.add(
                    TimetableSlotBlock(
                        dayOfWeek = dayOfWeek,
                        startPeriod = clusterStart,
                        endPeriod = clusterEnd,
                        events = currentGroup.toList(),
                    ),
                )
                currentGroup = mutableListOf(item)
                clusterStart = item.span.startPeriod
                clusterEnd = item.span.endPeriod
            }
        }
        blocks.add(
            TimetableSlotBlock(
                dayOfWeek = dayOfWeek,
                startPeriod = clusterStart,
                endPeriod = clusterEnd,
                events = currentGroup.toList(),
            ),
        )
        return blocks
    }

    private fun dedupeKey(event: EventItem): String = listOf(
        event.name.trim(),
        event.place.orEmpty().trim(),
        event.teacher.orEmpty().trim(),
        event.from.time.toString(),
        event.to.time.toString(),
        event.fromNumber.toString(),
        event.lastNumber.toString(),
    ).joinToString("|")

    private fun minuteOfDay(timeMillis: Long, timeZone: TimeZone): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timeMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    private fun formatClock(timeMillis: Long, timeZone: TimeZone): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timeMillis }
        return formatHourMinute(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }

    private fun calendarDowToMondayZeroOffset(calendarDow: Int): Int = when (calendarDow) {
        Calendar.MONDAY -> 0
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        Calendar.SATURDAY -> 5
        Calendar.SUNDAY -> 6
        else -> 0
    }
}

private fun formatHourMinute(hour: Int, minute: Int): String =
    String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
