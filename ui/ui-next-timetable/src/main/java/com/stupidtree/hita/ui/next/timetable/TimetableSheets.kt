package com.stupidtree.hita.ui.next.timetable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stupidtree.hita.api.TimetableService
import com.stupidtree.hita.ui.next.design.NextBottomSheetHeader
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextFilterChipRow
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextTone
import com.stupidtree.hita.ui.next.design.tabularNums
import com.stupidtree.hitax.data.model.timetable.EventItem
import com.stupidtree.hitax.data.model.timetable.Timetable

/**
 * 课程详情底部抽屉：
 * - 单门课直接展示完整课程元信息（节次、精确时间、地点、教师、上课周次、所属课表）；
 * - 冲突时段在顶部提供课程切换胶囊条，可逐一查看重叠的每一项安排。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CourseDetailBottomSheet(
    block: TimetableSlotBlock,
    timetable: Timetable,
    periodSlots: List<PeriodSlot>,
    timetableService: TimetableService,
    onOpenTimetableDetail: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    var selectedIndex by remember(block) { mutableIntStateOf(0) }
    val safeIndex = selectedIndex.coerceIn(0, (block.events.size - 1).coerceAtLeast(0))
    val placed = block.events[safeIndex]
    val event = placed.event
    val swatch = NextDesign.courseSwatch(placed.swatchKey)

    val subjectEventsLiveData = remember(event.subjectId) {
        if (event.subjectId.isNotBlank()) {
            runCatching { timetableService.getClassesOfSubject(event.subjectId) }.getOrNull()
        } else {
            null
        }
    }
    val subjectEventsState = subjectEventsLiveData.observeOptionalState()
    val weekSummary = remember(subjectEventsState.value, timetable.startTime.time, event.from.time) {
        val list = subjectEventsState.value.orEmpty()
        if (list.isNotEmpty()) {
            val weeks = list.map { item ->
                TimetableGridEngine.computeRawWeekNumber(timetable.startTime.time, item.from.time)
            }.filter { it > 0 }
            val formatted = TimetableGridEngine.formatWeekRanges(weeks)
            if (formatted.isNotBlank()) "$formatted · 共 ${list.size} 次课" else ""
        } else {
            val singleWeek = TimetableGridEngine.computeRawWeekNumber(timetable.startTime.time, event.from.time)
            if (singleWeek > 0) "第 $singleWeek 周" else ""
        }
    }

    val dayFull = TimetableGridEngine.formatDayOfWeekFull(placed.dayOfWeek)
    val periodLabel = TimetableGridEngine.formatPeriodRange(placed.span)
    val timeRange = TimetableGridEngine.formatTimeRange(event, periodSlots, placed.span)
    val typeLabel = TimetableGridEngine.eventTypeLabel(event.type)
    val typeTone = when (event.type) {
        EventItem.TYPE.EXAM -> NextTone.DANGER
        EventItem.TYPE.CLASS -> NextTone.PRIMARY
        EventItem.TYPE.OTHER -> NextTone.WARNING
        EventItem.TYPE.TAG -> NextTone.NEUTRAL
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetTop,
        containerColor = colors.surfaceElevated,
        contentColor = colors.inkPrimary,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = spacing.dp20),
            verticalArrangement = Arrangement.spacedBy(spacing.dp16),
        ) {
            NextBottomSheetHeader(
                title = event.name.ifBlank { "未命名课程" },
                subtitle = "$dayFull · $periodLabel · $timeRange",
                accentColor = swatch.accentBar,
                badge = {
                    NextPillBadge(
                        label = typeLabel,
                        tone = typeTone,
                    )
                },
                onDismiss = onDismiss,
                showHandle = true,
                showDivider = true,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.dp20),
                verticalArrangement = Arrangement.spacedBy(spacing.dp12),
            ) {
                if (block.hasConflict) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = shapes.compactCard,
                        color = colors.dangerTone.container,
                        border = BorderStroke(1.dp, colors.dangerTone.border),
                    ) {
                        Column(
                            modifier = Modifier.padding(spacing.dp12),
                            verticalArrangement = Arrangement.spacedBy(spacing.dp8),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(colors.dangerTone.accent),
                                )
                                Text(
                                    text = "该时段有 ${block.events.size} 项重叠安排，点击切换查看",
                                    style = MaterialTheme.typography.labelLarge.tabularNums(),
                                    color = colors.dangerTone.content,
                                )
                            }
                            NextFilterChipRow(
                                items = block.events.indices.toList(),
                                selectedItem = safeIndex,
                                labelMapper = { idx ->
                                    block.events[idx].event.name.ifBlank { "课程 ${idx + 1}" }
                                },
                                countMapper = { idx ->
                                    TimetableGridEngine.formatPeriodRange(block.events[idx].span)
                                },
                                onSelect = { selectedIndex = it },
                            )
                        }
                    }
                }

                NextCard(
                    shape = shapes.card,
                    containerColor = colors.surface,
                    borderColor = colors.hairlineBorder,
                    contentPadding = PaddingValues(horizontal = spacing.dp16, vertical = spacing.dp12),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    DetailInfoRow(
                        label = "上课时间",
                        value = "$dayFull · $periodLabel（$timeRange）",
                        tabular = true,
                    )
                    DetailDivider()
                    DetailInfoRow(
                        label = "教室地点",
                        value = event.place?.trim().orEmpty().ifBlank { "未标注地点" },
                        muted = event.place.isNullOrBlank(),
                    )
                    DetailDivider()
                    DetailInfoRow(
                        label = "授课教师",
                        value = event.teacher?.trim().orEmpty().ifBlank { "未标注教师" },
                        muted = event.teacher.isNullOrBlank(),
                    )
                    if (weekSummary.isNotBlank()) {
                        DetailDivider()
                        DetailInfoRow(
                            label = "上课周次",
                            value = weekSummary,
                            tabular = true,
                        )
                    }
                    DetailDivider()
                    val timetableLabel = buildString {
                        append(timetable.name?.trim().orEmpty().ifBlank { "当前课表" })
                        val code = timetable.code?.trim().orEmpty()
                        if (code.isNotEmpty()) {
                            append(" · ")
                            append(code)
                        }
                    }
                    DetailInfoRow(
                        label = "所属课表",
                        value = timetableLabel,
                    )
                }

                if (placed.span.resolvedFromTimestamps) {
                    Text(
                        text = "提示：该日程由外部日历（ICS）导入，节次跨度已按课表时间轴自动映射。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                    )
                }

                if (onOpenTimetableDetail != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenTimetableDetail()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = shapes.chip,
                        border = BorderStroke(1.dp, colors.outlineStrong),
                    ) {
                        Text(
                            text = "打开课表管理详情",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    tabular: Boolean = false,
    muted: Boolean = false,
) {
    val colors = NextDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.inkMuted,
            modifier = Modifier.width(68.dp),
        )
        val baseStyle = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = if (muted) FontWeight.Normal else FontWeight.Medium,
        )
        Text(
            text = value,
            style = if (tabular) baseStyle.tabularNums() else baseStyle,
            color = if (muted) colors.inkMuted else colors.inkPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DetailDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = NextDesign.colors.divider,
    )
}

/**
 * 周次快选底部抽屉（5 列网格，清晰标示当前周与选中周，一键直达任意周次）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeekPickerBottomSheet(
    selectedWeek: Int,
    currentWeek: Int,
    totalWeeks: Int,
    onSelectWeek: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetTop,
        containerColor = colors.surfaceElevated,
        contentColor = colors.inkPrimary,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = spacing.dp20),
            verticalArrangement = Arrangement.spacedBy(spacing.dp16),
        ) {
            NextBottomSheetHeader(
                title = "选择周次",
                subtitle = "当前为第 $currentWeek 周 · 共 $totalWeeks 周",
                onDismiss = onDismiss,
                showHandle = true,
                showDivider = true,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.dp20),
                verticalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                val rows = (1..totalWeeks).chunked(5)
                rows.forEach { rowWeeks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                    ) {
                        rowWeeks.forEach { weekNum ->
                            val isSelected = weekNum == selectedWeek
                            val isCurrent = weekNum == currentWeek
                            val bg = when {
                                isSelected -> colors.primary
                                isCurrent -> colors.primaryContainer
                                else -> colors.surface
                            }
                            val fg = when {
                                isSelected -> colors.onPrimary
                                isCurrent -> colors.onPrimaryContainer
                                else -> colors.inkPrimary
                            }
                            val border = when {
                                isSelected -> colors.primary
                                isCurrent -> colors.primary.copy(alpha = 0.50f)
                                else -> colors.hairlineBorder
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(shapes.chip)
                                    .background(bg, shapes.chip)
                                    .border(1.dp, border, shapes.chip)
                                    .clickable {
                                        onSelectWeek(weekNum)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = "$weekNum",
                                        style = NextDesign.typography.metricMedium,
                                        color = fg,
                                    )
                                    if (isCurrent) {
                                        Text(
                                            text = "本周",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) colors.onPrimary.copy(alpha = 0.9f) else colors.primary,
                                        )
                                    }
                                }
                            }
                        }
                        repeat(5 - rowWeeks.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                if (selectedWeek != currentWeek) {
                    Spacer(modifier = Modifier.height(spacing.dp8))
                    Button(
                        onClick = {
                            onSelectWeek(currentWeek)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = shapes.chip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text(
                            text = "回到本周（第 $currentWeek 周）",
                            style = MaterialTheme.typography.labelLarge.tabularNums(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 学期课表切换底部抽屉：展示本地全部课表并支持快速跳转导入新课表。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimetableSwitcherBottomSheet(
    timetables: List<Timetable>,
    activeTimetableId: String,
    onSelectTimetable: (Timetable) -> Unit,
    onImportTimetable: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetTop,
        containerColor = colors.surfaceElevated,
        contentColor = colors.inkPrimary,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = spacing.dp20),
            verticalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            NextBottomSheetHeader(
                title = "切换课表",
                subtitle = "共 ${timetables.size} 份本地学期课表",
                onDismiss = onDismiss,
                showHandle = true,
                showDivider = true,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.dp20),
                verticalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                timetables.forEach { table ->
                    val isSelected = table.id == activeTimetableId
                    NextCard(
                        onClick = {
                            onSelectTimetable(table)
                            onDismiss()
                        },
                        shape = shapes.compactCard,
                        containerColor = if (isSelected) colors.primaryContainer.copy(alpha = 0.55f) else colors.surface,
                        borderColor = if (isSelected) colors.primary.copy(alpha = 0.55f) else colors.hairlineBorder,
                        contentPadding = PaddingValues(horizontal = spacing.dp16, vertical = spacing.dp12),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = table.name?.trim().orEmpty().ifBlank { "未命名课表" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val subtitleText = buildString {
                                    val code = table.code?.trim().orEmpty()
                                    if (code.isNotEmpty()) {
                                        append(code)
                                        append(" · ")
                                    }
                                    append("${table.scheduleStructure.size.takeIf { it > 0 } ?: 12} 节制")
                                }
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodySmall.tabularNums(),
                                    color = colors.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSelected) {
                                NextPillBadge(
                                    label = "当前",
                                    tone = NextTone.PRIMARY,
                                    showDot = true,
                                )
                            }
                        }
                    }
                }

                if (onImportTimetable != null) {
                    Spacer(modifier = Modifier.height(spacing.dp4))
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onImportTimetable()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = shapes.chip,
                        border = BorderStroke(1.dp, colors.outlineStrong),
                    ) {
                        Text(
                            text = "导入新课表",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                    }
                }
            }
        }
    }
}
