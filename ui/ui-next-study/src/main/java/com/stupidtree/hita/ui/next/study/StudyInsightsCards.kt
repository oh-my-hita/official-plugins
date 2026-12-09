package com.stupidtree.hita.ui.next.study
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.ExamService
import com.stupidtree.hita.api.ScoreService
import com.stupidtree.hita.ui.next.design.*
import com.stupidtree.hitax.data.model.eas.TermItem
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun rememberStudyExams(service: ExamService?, refresh: Int): List<StudyExamPreview> {
    val live = remember(service, refresh) { runCatching { service?.exams() }.getOrNull() } ?: return emptyList()
    val state by key(live) { live.observeAsState(initial = null) }
    if (state?.state != DataState.STATE.SUCCESS) return emptyList()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L)
        }
    }
    val exams = state?.data.orEmpty()
    return remember(exams, now) { upcomingStudyExams(exams, now) }
}

@Composable
internal fun StudyExamCard(exams: List<StudyExamPreview>) = NextCard {
    val colors = NextDesign.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("近期考试", modifier = Modifier.weight(1f, fill = true), style = MaterialTheme.typography.titleMedium)
        Text("未来 $EXAM_LOOKAHEAD_DAYS 天 · " + exams.size + " 场", color = colors.inkSecondary, style = MaterialTheme.typography.bodySmall)
    }
    exams.forEach { item ->
        NextPillBadge(item.countdown, tone = if (item.days == 0) NextTone.WARNING else NextTone.PRIMARY)
        Text(item.exam.courseName?.takeIf(String::isNotBlank) ?: "未命名考试", style = MaterialTheme.typography.titleSmall)
        // Preserve the source location, including seat information if present.
        Text(listOfNotNull(item.exam.examDate, item.exam.examTime, item.exam.examLocation)
            .map(String::trim).filter(String::isNotEmpty).joinToString(" · "),
            color = colors.inkSecondary, style = MaterialTheme.typography.bodySmall)
    }
}

internal data class StudyTrendState(val total: Int = 0, val points: List<StudyTrendPoint> = emptyList(), val failed: Int = 0)

@Composable
internal fun rememberStudyTrend(
    service: ScoreService, terms: List<TermItem>, includeResit: Boolean, refresh: Int, retry: Int,
    onAuthExpired: (Boolean) -> Unit,
): StudyTrendState = key(service, terms, includeResit, refresh, retry) {
    var points by remember { mutableStateOf<List<StudyTrendPoint>>(emptyList()) }
    var failed by remember { mutableIntStateOf(0) }
    val term = terms.getOrNull(points.size)
    if (term != null) key(term) {
        val live = remember { runCatching { service.report(term, includeResit) }.getOrNull() }
        val state = if (live != null) live.observeAsState(initial = null).value else null
        LaunchedEffect(live, state) {
            val status = state?.state
            when (status) {
                DataState.STATE.NOT_LOGGED_IN -> onAuthExpired(false)
                DataState.STATE.TOKEN_INVALID -> onAuthExpired(true)
                else -> {
                    if (live != null && (status == null || status == DataState.STATE.NOTHING)) delay(15_000L)
                    if (status != DataState.STATE.SUCCESS && status != DataState.STATE.NOT_EXIST) failed++
                    points = points + studyTrendPoint(term, state?.data.takeIf { status == DataState.STATE.SUCCESS })
                }
            }
        }
    }
    StudyTrendState(terms.size, points, failed)
}

@Composable
internal fun StudyTrendCard(expanded: Boolean, trend: StudyTrendState, onToggle: () -> Unit, onRetry: () -> Unit) = NextCard {
    val colors = NextDesign.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("多学期 GPA 趋势", modifier = Modifier.weight(1f, fill = true), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onToggle) { Text(if (expanded) "收起" else "查看") }
    }
    if (!expanded) {
        Text("比较最近最多 $TREND_TERM_LIMIT 个学期的 GPA 和加权均分", color = colors.inkSecondary, style = MaterialTheme.typography.bodySmall)
    } else {
        var average by remember { mutableStateOf(false) }
        var picked by remember(trend.points.isEmpty()) { mutableStateOf<Int?>(null) }
        if (trend.points.size < trend.total) Text("正在读取学期成绩（" + trend.points.size + "/" + trend.total + "）")
        if (trend.failed > 0) {
            Text(trend.failed.toString() + " 个学期不可用，折线保留缺口。", color = colors.inkSecondary)
            if (trend.points.size == trend.total) TextButton(onClick = onRetry) { Text("重试") }
        }
        if (trend.points.isNotEmpty()) {
            val values = trend.points.map { if (average) it.average else it.gpa }
            val selected = picked?.takeIf { it in values.indices } ?: values.indexOfLast { it != null }.takeIf { it >= 0 } ?: values.lastIndex
            NextFilterChipRow(items = listOf(false, true), selectedItem = average,
                labelMapper = { if (it) "加权均分" else "GPA" }, onSelect = { average = it })
            if (values.any { it != null }) {
                val limit = if (average) 100 else if (values.any { it != null && it > 4.0 }) 5 else 4
                Text("0 – $limit", color = colors.inkSecondary, style = MaterialTheme.typography.labelSmall)
                StudyTrendPlot(values, limit, selected) { picked = it }
            } else Text("暂无可绘制的数据", color = colors.inkSecondary)
            NextFilterChipRow(items = trend.points.indices.toList(), selectedItem = selected,
                labelMapper = { trend.points[it].label }, onSelect = { picked = it })
            val point = trend.points[selected]
            val gpa = point.gpa?.let { number(it) + if (point.official) "（教务）" else "（估算）" } ?: "—"
            Text("GPA $gpa · 均分 " + number(point.average) + " · 学分 " + (point.credits ?: "—"),
                color = colors.inkPrimary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun number(value: Double?): String = value?.let { String.format(Locale.ROOT, "%.2f", it) } ?: "—"
private fun xAt(index: Int, count: Int, width: Float, inset: Float) =
    if (count <= 1) width / 2f else inset + (width - 2f * inset) * index / (count - 1)

@Composable
private fun StudyTrendPlot(values: List<Double?>, limit: Int, selected: Int, onSelect: (Int) -> Unit) {
    val colors = NextDesign.colors
    Canvas(Modifier.fillMaxWidth().height(108.dp).pointerInput(values) {
        detectTapGestures { tap ->
            val inset = 16.dp.toPx().coerceAtMost(size.width / 4f)
            values.indices.filter { values[it] != null }
                .minByOrNull { abs(tap.x - xAt(it, values.size, size.width.toFloat(), inset)) }
                ?.let(onSelect)
        }
    }) {
        val inset = 16.dp.toPx().coerceAtMost(size.width / 4f)
        val pad = 10.dp.toPx()
        val height = (size.height - 2f * pad).coerceAtLeast(1f)
        for (row in 0..4) {
            val y = pad + height * row / 4f
            drawLine(colors.hairlineBorder, Offset(inset, y), Offset(size.width - inset, y), 1.dp.toPx())
        }
        val pts = values.mapIndexed { i, v ->
            v?.let { Offset(xAt(i, values.size, size.width, inset), pad + height * (1 - it.toFloat() / limit)) }
        }
        pts.zipWithNext().forEach { (a, b) ->
            if (a != null && b != null) drawLine(colors.primary, a, b, 2.dp.toPx())
        }
        pts.forEachIndexed { i, p ->
            if (p != null) {
                if (i == selected) drawCircle(colors.primaryContainer, 8.dp.toPx(), p)
                drawCircle(colors.primary, if (i == selected) 5.dp.toPx() else 3.dp.toPx(), p)
            }
        }
    }
}
