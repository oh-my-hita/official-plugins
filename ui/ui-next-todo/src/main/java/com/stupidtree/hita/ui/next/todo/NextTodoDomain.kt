package com.stupidtree.hita.ui.next.todo

import com.stupidtree.hita.api.TodoError
import com.stupidtree.hita.api.TodoItem
import com.stupidtree.hita.api.TodoLoginState
import com.stupidtree.hita.api.TodoSource
import com.stupidtree.hita.ui.next.design.NextTone
import com.stupidtree.hita.ui.next.design.NextUrgencyLevel

internal const val MILLIS_PER_MINUTE: Long = 60L * 1000L
internal const val MILLIS_PER_HOUR: Long = 60L * MILLIS_PER_MINUTE
internal const val MILLIS_PER_DAY: Long = 24L * MILLIS_PER_HOUR
internal const val MILLIS_48_HOURS: Long = 48L * MILLIS_PER_HOUR
internal const val UNCLASSIFIED_COURSE_TITLE: String = "个人与未分类"

/**
 * 作业 / 实验条目的统一来源枚举（兼容 T1 TodoService 双平台 + 插件本地个人待办）。
 */
enum class NextTodoOrigin(
    val displayLabel: String,
    val badgeLabel: String,
) {
    GRADER(displayLabel = "Grader", badgeLabel = "Grader"),
    GENIUS_TA(displayLabel = "GeniusTA", badgeLabel = "GeniusTA"),
    LOCAL(displayLabel = "本地待办", badgeLabel = "本地");

    fun toTodoSourceOrNull(): TodoSource? = when (this) {
        GRADER -> TodoSource.GRADER
        GENIUS_TA -> TodoSource.GENIUS_TA
        LOCAL -> null
    }

    companion object {
        fun fromTodoSource(source: TodoSource): NextTodoOrigin = when (source) {
            TodoSource.GRADER -> GRADER
            TodoSource.GENIUS_TA -> GENIUS_TA
        }
    }
}

/**
 * 聚合后的统一待办领域模型。
 *
 * 约定：`dueAt <= 0L` 表示无明确截止时间。
 */
data class NextTodoEntry(
    val uid: String,
    val rawId: String,
    val origin: NextTodoOrigin,
    val title: String,
    val courseTitle: String,
    val note: String = "",
    val dueAt: Long,
    val completed: Boolean,
) {
    fun normalizedCourseTitle(): String = courseTitle.trim().ifBlank { UNCLASSIFIED_COURSE_TITLE }

    fun urgencyLevel(nowMillis: Long): NextUrgencyLevel =
        NextUrgencyLevel.fromDueAt(dueAtMillis = dueAt, nowMillis = nowMillis, completed = completed)

    fun urgencyBucket(nowMillis: Long): NextTodoUrgencyBucket =
        NextTodoUrgencyBucket.fromDueAt(dueAtMillis = dueAt, nowMillis = nowMillis, completed = completed)
}

fun TodoItem.toNextTodoEntry(): NextTodoEntry {
    val origin = NextTodoOrigin.fromTodoSource(source)
    return NextTodoEntry(
        uid = "${origin.name}/$id",
        rawId = id,
        origin = origin,
        title = title.trim().ifBlank { "未命名作业" },
        courseTitle = courseTitle.trim(),
        note = "",
        dueAt = dueAt,
        completed = completed,
    )
}

/**
 * 来源维度筛选项。
 */
enum class NextTodoSourceFilter(val label: String) {
    ALL("全部"),
    GRADER("Grader"),
    GENIUS_TA("GeniusTA"),
    LOCAL("本地待办");

    fun matches(origin: NextTodoOrigin): Boolean = when (this) {
        ALL -> true
        GRADER -> origin == NextTodoOrigin.GRADER
        GENIUS_TA -> origin == NextTodoOrigin.GENIUS_TA
        LOCAL -> origin == NextTodoOrigin.LOCAL
    }
}

/**
 * 完成状态维度筛选项。
 */
enum class NextTodoStatusFilter(val label: String) {
    PENDING("待完成"),
    COMPLETED("已完成"),
    ALL("全部");

    fun matches(completed: Boolean): Boolean = when (this) {
        PENDING -> !completed
        COMPLETED -> completed
        ALL -> true
    }
}

/**
 * 列表分组模式。
 */
enum class NextTodoGroupMode(val label: String) {
    BY_URGENCY("按紧急度"),
    BY_COURSE("按课程"),
}

/**
 * 面向列表展示与测试的 5 档紧急度分桶，直接映射自 `:next-design` 的 [NextUrgencyLevel]。
 */
enum class NextTodoUrgencyBucket(
    val sectionTitle: String,
    val sectionSubtitle: String,
    val badgeLabel: String,
    val tone: NextTone,
    val sortOrder: Int,
) {
    OVERDUE(
        sectionTitle = "已逾期",
        sectionSubtitle = "请优先确认补交或核对状态",
        badgeLabel = "已逾期",
        tone = NextTone.DANGER,
        sortOrder = 0,
    ),
    CRITICAL(
        sectionTitle = "24 小时内紧急",
        sectionSubtitle = "临近截止，建议立即收尾",
        badgeLabel = "紧急",
        tone = NextTone.DANGER,
        sortOrder = 1,
    ),
    SOON(
        sectionTitle = "本周待办",
        sectionSubtitle = "7 天内截止的作业与实验",
        badgeLabel = "临近",
        tone = NextTone.WARNING,
        sortOrder = 2,
    ),
    LATER(
        sectionTitle = "后续与无截止",
        sectionSubtitle = "较晚截止或长期个人事项",
        badgeLabel = "规划中",
        tone = NextTone.PRIMARY,
        sortOrder = 3,
    ),
    DONE(
        sectionTitle = "已完成",
        sectionSubtitle = "已勾选或已提交的条目",
        badgeLabel = "已完成",
        tone = NextTone.SUCCESS,
        sortOrder = 4,
    );

    companion object {
        fun fromUrgencyLevel(level: NextUrgencyLevel): NextTodoUrgencyBucket = when (level) {
            NextUrgencyLevel.OVERDUE -> OVERDUE
            NextUrgencyLevel.URGENT_24H -> CRITICAL
            NextUrgencyLevel.THIS_WEEK -> SOON
            NextUrgencyLevel.UPCOMING, NextUrgencyLevel.NO_DEADLINE -> LATER
            NextUrgencyLevel.COMPLETED -> DONE
        }

        fun fromDueAt(
            dueAtMillis: Long,
            nowMillis: Long,
            completed: Boolean = false,
        ): NextTodoUrgencyBucket = fromUrgencyLevel(
            NextUrgencyLevel.fromDueAt(
                dueAtMillis = dueAtMillis,
                nowMillis = nowMillis,
                completed = completed,
            )
        )
    }
}

/**
 * 顶部 KPI 聚合统计快照。
 */
data class NextTodoSummary(
    val totalCount: Int,
    val pendingCount: Int,
    val urgent48hCount: Int,
    val overdueCount: Int,
    val completedCount: Int,
    val nextDueEntry: NextTodoEntry?,
)

/**
 * 分组展示区块（按紧急度或按课程）。
 */
data class NextTodoSection(
    val key: String,
    val title: String,
    val subtitle: String?,
    val tone: NextTone,
    val items: List<NextTodoEntry>,
    val collapsible: Boolean = false,
    val courseKey: String? = null,
)

/**
 * 纯 JVM 可测的待办筛选、排序、分组、倒计时格式化与校验器。
 */
object NextTodoPlanner {

    fun summarize(entries: List<NextTodoEntry>, nowMillis: Long): NextTodoSummary {
        var pending = 0
        var urgent48h = 0
        var overdue = 0
        var completed = 0
        for (entry in entries) {
            if (entry.completed) {
                completed++
            } else {
                pending++
                if (entry.dueAt > 0L) {
                    val remaining = entry.dueAt - nowMillis
                    if (remaining < 0L) {
                        overdue++
                    } else if (remaining <= MILLIS_48_HOURS) {
                        urgent48h++
                    }
                }
            }
        }
        val nextDue = sortEntries(entries.filter { !it.completed }, nowMillis).firstOrNull()
        return NextTodoSummary(
            totalCount = entries.size,
            pendingCount = pending,
            urgent48hCount = urgent48h,
            overdueCount = overdue,
            completedCount = completed,
            nextDueEntry = nextDue,
        )
    }

    fun filter(
        entries: List<NextTodoEntry>,
        sourceFilter: NextTodoSourceFilter,
        statusFilter: NextTodoStatusFilter,
    ): List<NextTodoEntry> = entries.filter { entry ->
        sourceFilter.matches(entry.origin) && statusFilter.matches(entry.completed)
    }

    fun sourceCounts(entries: List<NextTodoEntry>): Map<NextTodoSourceFilter, Int> =
        NextTodoSourceFilter.entries.associateWith { filter ->
            entries.count { filter.matches(it.origin) }
        }

    fun statusCounts(
        entries: List<NextTodoEntry>,
        sourceFilter: NextTodoSourceFilter,
    ): Map<NextTodoStatusFilter, Int> {
        val scoped = entries.filter { sourceFilter.matches(it.origin) }
        return NextTodoStatusFilter.entries.associateWith { status ->
            scoped.count { status.matches(it.completed) }
        }
    }

    /**
     * 排序规则：
     * 1. 未完成在前，已完成在后；
     * 2. 未完成中有截止时间的按截止时间升序（逾期最久 -> 最近截止），无截止时间（`dueAt <= 0L`）排在有截止时间之后；
     * 3. 已完成中按截止时间降序（最近完成/截止在前），无截止时间在后；
     * 4. 最终按标题与 UID 稳定兜底。
     */
    fun sortEntries(entries: List<NextTodoEntry>, nowMillis: Long): List<NextTodoEntry> {
        return entries.sortedWith(
            Comparator { a, b ->
                if (a.completed != b.completed) {
                    return@Comparator if (a.completed) 1 else -1
                }
                if (!a.completed) {
                    val aHasDue = a.dueAt > 0L
                    val bHasDue = b.dueAt > 0L
                    if (aHasDue != bHasDue) return@Comparator if (aHasDue) -1 else 1
                    if (aHasDue && a.dueAt != b.dueAt) {
                        return@Comparator a.dueAt.compareTo(b.dueAt)
                    }
                } else {
                    val aHasDue = a.dueAt > 0L
                    val bHasDue = b.dueAt > 0L
                    if (aHasDue != bHasDue) return@Comparator if (aHasDue) -1 else 1
                    if (aHasDue && a.dueAt != b.dueAt) {
                        return@Comparator b.dueAt.compareTo(a.dueAt)
                    }
                }
                val titleCmp = a.title.compareTo(b.title)
                if (titleCmp != 0) titleCmp else a.uid.compareTo(b.uid)
            }
        )
    }

    fun groupByUrgency(entries: List<NextTodoEntry>, nowMillis: Long): List<NextTodoSection> {
        if (entries.isEmpty()) return emptyList()
        val sorted = sortEntries(entries, nowMillis)
        val grouped = sorted.groupBy { it.urgencyBucket(nowMillis) }
        return NextTodoUrgencyBucket.entries.mapNotNull { bucket ->
            val bucketItems = grouped[bucket].orEmpty()
            if (bucketItems.isEmpty()) {
                null
            } else {
                NextTodoSection(
                    key = "urgency_${bucket.name}",
                    title = bucket.sectionTitle,
                    subtitle = bucket.sectionSubtitle,
                    tone = bucket.tone,
                    items = bucketItems,
                    collapsible = bucket == NextTodoUrgencyBucket.DONE,
                )
            }
        }
    }

    fun groupByCourse(entries: List<NextTodoEntry>, nowMillis: Long): List<NextTodoSection> {
        if (entries.isEmpty()) return emptyList()
        val grouped = entries.groupBy { it.normalizedCourseTitle() }
        val sections = grouped.map { (courseName, courseItems) ->
            val sortedItems = sortEntries(courseItems, nowMillis)
            val pendingItems = sortedItems.filter { !it.completed }
            val topBucket = pendingItems
                .minByOrNull { it.urgencyBucket(nowMillis).sortOrder }
                ?.urgencyBucket(nowMillis)
                ?: NextTodoUrgencyBucket.DONE
            val earliestPendingDue = pendingItems
                .filter { it.dueAt > 0L }
                .minOfOrNull { it.dueAt }
                ?: Long.MAX_VALUE
            val subtitle = when {
                pendingItems.isEmpty() -> "全部 ${sortedItems.size} 项已完成"
                else -> "${pendingItems.size} 项待完成 · 共 ${sortedItems.size} 项"
            }
            Triple(
                NextTodoSection(
                    key = "course_$courseName",
                    title = courseName,
                    subtitle = subtitle,
                    tone = topBucket.tone,
                    items = sortedItems,
                    collapsible = false,
                    courseKey = courseName,
                ),
                topBucket.sortOrder,
                earliestPendingDue,
            )
        }

        return sections
            .sortedWith(
                compareBy<Triple<NextTodoSection, Int, Long>>(
                    { it.second },
                    { it.third },
                    { it.first.title },
                )
            )
            .map { it.first }
    }

    fun formatCountdownLabel(
        dueAtMillis: Long,
        nowMillis: Long,
        completed: Boolean,
    ): String {
        if (completed) return "已完成"
        if (dueAtMillis <= 0L) return "无截止时间"
        val diff = dueAtMillis - nowMillis
        if (diff < 0L) {
            val elapsed = -diff
            return when {
                elapsed < MILLIS_PER_HOUR -> {
                    val mins = (elapsed / MILLIS_PER_MINUTE).coerceAtLeast(1L)
                    "已逾期 $mins 分钟"
                }
                elapsed < MILLIS_PER_DAY -> {
                    val hours = (elapsed / MILLIS_PER_HOUR).coerceAtLeast(1L)
                    "已逾期 $hours 小时"
                }
                else -> {
                    val days = (elapsed / MILLIS_PER_DAY).coerceAtLeast(1L)
                    "已逾期 $days 天"
                }
            }
        }
        return when {
            diff < MILLIS_PER_MINUTE -> "即将截止"
            diff < MILLIS_PER_HOUR -> {
                val mins = (diff / MILLIS_PER_MINUTE).coerceAtLeast(1L)
                "剩余 $mins 分钟"
            }
            diff < MILLIS_48_HOURS -> {
                val hours = (diff / MILLIS_PER_HOUR).coerceAtLeast(1L)
                "剩余 $hours 小时"
            }
            else -> {
                val days = (diff / MILLIS_PER_DAY).coerceAtLeast(1L)
                "剩余 $days 天"
            }
        }
    }

    fun distinctCourses(entries: List<NextTodoEntry>): List<String> = entries
        .map { it.courseTitle.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()

    /**
     * 为 `ResourceDataService` / `HostUiService.openCourseResourceSearch` 生成干净的课程检索关键词。
     */
    fun buildCourseResourceQuery(courseTitle: String, fallbackTitle: String = ""): String {
        val primary = courseTitle.trim()
        if (primary.isNotEmpty() && primary != UNCLASSIFIED_COURSE_TITLE) {
            // 去除常见学期/班号前缀括号，保留核心课程名
            val cleaned = primary
                .replace(Regex("^\\[[^\\]]+]\\s*"), "")
                .replace(Regex("^【[^】]+】\\s*"), "")
                .trim()
            return cleaned.ifBlank { primary }
        }
        return fallbackTitle.trim()
    }

    /**
     * 校验 Grader Cookie 头格式：必须包含唯一且非空的 sessionid，且全部为可打印 ASCII。
     */
    fun validateGraderCookie(header: String): String? {
        val trimmed = header.trim()
        if (trimmed.isBlank()) return "请粘贴 Cookie"
        if (trimmed.any { it.code < 0x20 || it.code > 0x7e }) return "Cookie 只能包含可打印 ASCII 字符"
        val matches = trimmed.split(';')
            .map { it.trim() }
            .filter { it.substringBefore('=').trim() == "sessionid" }
        val value = matches.singleOrNull()?.substringAfter('=', "")
            ?: return "Cookie 必须且只能包含一个 sessionid"
        if (value.isEmpty()) return "sessionid 不能为空"
        if (value.any { it == '"' || it == ',' || it == ';' || it == '\\' || it == ' ' }) {
            return "sessionid 含有非法字符"
        }
        return null
    }

    /**
     * 判断 WebView CookieManager 返回的 Cookie 头是否已出现非空 sessionid。
     */
    fun hasGraderSession(header: String): Boolean = header.split(';').any { segment ->
        val trimmed = segment.trim()
        trimmed.substringBefore('=').trim() == "sessionid" &&
            trimmed.substringAfter('=', "").isNotBlank()
    }

    fun sourceLabel(source: TodoSource): String = NextTodoOrigin.fromTodoSource(source).displayLabel

    fun loginStateLabel(state: TodoLoginState): String = when (state) {
        TodoLoginState.LOGGED_OUT -> "未连接"
        TodoLoginState.ACTIVE -> "已连接"
        TodoLoginState.EXPIRED -> "会话已过期"
    }

    fun loginStateTone(state: TodoLoginState): NextTone = when (state) {
        TodoLoginState.LOGGED_OUT -> NextTone.NEUTRAL
        TodoLoginState.ACTIVE -> NextTone.SUCCESS
        TodoLoginState.EXPIRED -> NextTone.DANGER
    }

    fun errorMessage(error: TodoError): String? = when (error) {
        TodoError.NONE -> null
        TodoError.AUTHENTICATION -> "认证失败或会话已过期，请重新登录"
        TodoError.NETWORK -> "网络连接异常，请稍后重试"
        TodoError.STORAGE -> "本地缓存读写失败"
        TodoError.INVALID_RESPONSE -> "远端数据格式异常，请稍后重试"
    }
}
