package com.stupidtree.hita.ui.next.todo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.MutableLiveData
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.HostUiService
import com.stupidtree.hita.api.ResourceDataService
import com.stupidtree.hitax.data.model.resource.CourseResourceItem
import com.stupidtree.hita.ui.next.design.NextBottomSheetHeader
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextFilterChipRow
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSkeletonBlock
import com.stupidtree.hita.ui.next.design.NextTone
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 作业 / 实验详情底部抽屉：
 * 展示完整标题、紧急度倒计时、精确截止时间、所属课程、来源平台、备注说明，
 * 以及可选降级的课程资料快捷关联（消费 `ResourceDataService` / `HostUiService`）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NextTodoDetailSheet(
    entry: NextTodoEntry,
    nowMillis: Long,
    busy: Boolean,
    resourceService: ResourceDataService?,
    hostUiService: HostUiService?,
    onDismiss: () -> Unit,
    onToggleCompleted: (Boolean) -> Unit,
    onDeleteLocal: (() -> Unit)?,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing
    val context = LocalContext.current

    val courseName = entry.normalizedCourseTitle()
    val courseSwatch = NextDesign.courseSwatch(courseName)
    val urgency = entry.urgencyBucket(nowMillis)
    val countdown = NextTodoPlanner.formatCountdownLabel(entry.dueAt, nowMillis, entry.completed)
    val fullDateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val deadlineText = if (entry.dueAt > 0L) fullDateFormat.format(Date(entry.dueAt)) else "未设置截止时间"

    val resourceQuery = remember(entry.courseTitle) {
        NextTodoPlanner.buildCourseResourceQuery(entry.courseTitle)
    }
    val showResourceSection = resourceQuery.isNotBlank() && (resourceService != null || hostUiService != null)
    val fallbackEmptyLive = remember { MutableLiveData<DataState<List<CourseResourceItem>>>() }
    val resourceLive = remember(resourceService, resourceQuery) {
        if (resourceService != null && resourceQuery.isNotBlank()) {
            runCatching { resourceService.searchCourses(resourceQuery) }.getOrNull()
        } else {
            null
        }
    }
    val resourceState by (resourceLive ?: fallbackEmptyLive).observeAsState()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.inkPrimary,
        shape = shapes.sheetTop,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.dp24),
            verticalArrangement = Arrangement.spacedBy(spacing.dp16),
        ) {
            NextBottomSheetHeader(
                title = entry.title,
                subtitle = "$courseName · ${entry.origin.displayLabel}",
                accentColor = courseSwatch.accentBar,
                badge = {
                    NextPillBadge(
                        label = countdown,
                        tone = urgency.tone,
                        showDot = true,
                    )
                },
                onDismiss = onDismiss,
                showHandle = true,
            )

            // 元信息卡片
            NextCard(
                modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                shape = shapes.compactCard,
                containerColor = colors.surface,
                verticalArrangement = Arrangement.spacedBy(spacing.dp12),
            ) {
                DetailInfoRow(label = "所属课程", value = courseName)
                HorizontalDivider(thickness = 1.dp, color = colors.divider)
                DetailInfoRow(label = "来源平台", value = entry.origin.displayLabel)
                HorizontalDivider(thickness = 1.dp, color = colors.divider)
                DetailInfoRow(
                    label = "截止时间",
                    value = deadlineText,
                    useTimeStyle = true,
                )
                HorizontalDivider(thickness = 1.dp, color = colors.divider)
                DetailInfoRow(
                    label = "当前状态",
                    value = if (entry.completed) "已完成" else urgency.sectionTitle,
                )
            }

            // 个人备注或任务说明
            if (entry.note.isNotBlank()) {
                NextCard(
                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                    shape = shapes.compactCard,
                    containerColor = colors.surface,
                ) {
                    Text(
                        text = "备注说明",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkMuted,
                    )
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkPrimary,
                    )
                }
            }

            // 可选课程资料关联模块（未安装 resource-core 且无 HostUiService 时静默隐藏）
            if (showResourceSection) {
                NextCard(
                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                    shape = shapes.compactCard,
                    containerColor = colors.surface,
                    verticalArrangement = Arrangement.spacedBy(spacing.dp12),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "关联课程资料",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary,
                            )
                            Text(
                                text = "按「$resourceQuery」自动检索课程攻略与参考资料",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        NextPillBadge(label = "可选联动", tone = NextTone.PRIMARY)
                    }

                    if (resourceService != null) {
                        when {
                            resourceState == null || resourceState?.state == DataState.STATE.NOTHING -> {
                                NextSkeletonBlock(modifier = Modifier.fillMaxWidth(0.7f), height = 14.dp)
                                NextSkeletonBlock(modifier = Modifier.fillMaxWidth(0.5f), height = 12.dp)
                            }
                            resourceState?.state == DataState.STATE.SUCCESS -> {
                                val matches = resourceState?.data.orEmpty().take(3)
                                if (matches.isEmpty()) {
                                    Text(
                                        text = "暂未直接匹配到同名仓库，可点击下方按钮在课程资料页放宽关键词搜索。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkMuted,
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(spacing.dp8)) {
                                        matches.forEach { res ->
                                            ResourcePreviewRow(
                                                item = res,
                                                onClick = if (hostUiService != null) {
                                                    {
                                                        val target = res.courseName.ifBlank { res.repoName }
                                                        hostUiService.openCourseResourceSearch(context, target, true)
                                                    }
                                                } else {
                                                    null
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            else -> {
                                Text(
                                    text = "课程资料预检暂不可用，仍可打开完整课程资料检索页。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted,
                                )
                            }
                        }
                    }

                    if (hostUiService != null) {
                        OutlinedButton(
                            onClick = {
                                hostUiService.openCourseResourceSearch(context, resourceQuery, true)
                            },
                            shape = shapes.chip,
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "在课程资料中搜索「$resourceQuery」",
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 主操作栏：标记完成 / 删除个人待办
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.pageHorizontal),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onToggleCompleted(!entry.completed) },
                    enabled = !busy,
                    shape = shapes.chip,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (entry.completed) colors.surfaceSubtle else colors.primary,
                        contentColor = if (entry.completed) colors.inkPrimary else colors.onPrimary,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = when {
                            busy -> "更新中…"
                            entry.completed -> "恢复为待完成"
                            else -> "标记为已完成"
                        }
                    )
                }

                if (entry.origin == NextTodoOrigin.LOCAL && onDeleteLocal != null) {
                    OutlinedButton(
                        onClick = onDeleteLocal,
                        enabled = !busy,
                        shape = shapes.chip,
                        border = BorderStroke(1.dp, colors.dangerTone.border),
                    ) {
                        Text(text = "删除", color = colors.dangerTone.content)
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
    useTimeStyle: Boolean = false,
) {
    val colors = NextDesign.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted,
        )
        Text(
            text = value,
            style = if (useTimeStyle) NextDesign.typography.timeCode else MaterialTheme.typography.bodyMedium,
            color = colors.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ResourcePreviewRow(
    item: CourseResourceItem,
    onClick: (() -> Unit)?,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing

    NextCard(
        onClick = onClick,
        shape = shapes.chip,
        containerColor = colors.surfaceSubtle,
        borderColor = colors.hairlineBorder,
        contentPadding = PaddingValues(horizontal = spacing.dp12, vertical = spacing.dp8),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = item.courseName.ifBlank { item.repoName },
                style = MaterialTheme.typography.labelLarge,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (item.courseCode.isNotBlank()) {
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(
                    text = item.courseCode,
                    style = NextDesign.typography.timeCode,
                    color = colors.inkMuted,
                    maxLines = 1,
                )
            }
        }
        val teachers = item.teachers.take(3).joinToString(" / ")
        if (teachers.isNotBlank()) {
            Text(
                text = "授课教师：$teachers",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private enum class DeadlinePreset(val label: String, val offsetDays: Int?) {
    NONE("无截止", null),
    TODAY("今天", 0),
    TOMORROW("明天", 1),
    IN_3_DAYS("3 天后", 3),
    IN_7_DAYS("7 天后", 7),
}

private enum class DeadlineTimeSlot(val label: String, val hour: Int, val minute: Int) {
    NOON("12:00", 12, 0),
    EVENING("18:00", 18, 0),
    NIGHT("22:00", 22, 0),
    END_OF_DAY("23:59", 23, 59),
}

/**
 * 新建个人待办底部抽屉：支持快速套用既有课程、预设/微调截止时间与备注说明。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewLocalTodoSheet(
    suggestedCourses: List<String>,
    onDismiss: () -> Unit,
    onCreate: (title: String, courseTitle: String, note: String, dueAt: Long) -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing

    var title by remember { mutableStateOf("") }
    var courseTitle by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf(DeadlinePreset.TOMORROW) }
    var extraDayDelta by remember { mutableIntStateOf(0) }
    var selectedTimeSlot by remember { mutableStateOf(DeadlineTimeSlot.END_OF_DAY) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val computedDueAt = remember(selectedPreset, extraDayDelta, selectedTimeSlot) {
        val baseOffset = selectedPreset.offsetDays ?: return@remember 0L
        val totalDays = (baseOffset + extraDayDelta).coerceAtLeast(0)
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, totalDays)
            set(Calendar.HOUR_OF_DAY, selectedTimeSlot.hour)
            set(Calendar.MINUTE, selectedTimeSlot.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val previewFormat = remember { SimpleDateFormat("MM-dd (E) HH:mm", Locale.getDefault()) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.inkPrimary,
        shape = shapes.sheetTop,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.dp24),
            verticalArrangement = Arrangement.spacedBy(spacing.dp16),
        ) {
            NextBottomSheetHeader(
                title = "新建个人待办",
                subtitle = "仅保存在本机，与 Grader / GeniusTA 条目同屏按紧急度聚合",
                accentColor = colors.primary,
                onDismiss = onDismiss,
                showHandle = true,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.pageHorizontal),
                verticalArrangement = Arrangement.spacedBy(spacing.dp12),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    label = { Text("任务标题 *") },
                    placeholder = { Text("例如：完成操作系统实验三报告") },
                    singleLine = true,
                    shape = shapes.chip,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = courseTitle,
                    onValueChange = { courseTitle = it },
                    label = { Text("所属课程（选填）") },
                    placeholder = { Text("例如：操作系统原理") },
                    singleLine = true,
                    shape = shapes.chip,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (suggestedCourses.isNotEmpty()) {
                    NextFilterChipRow(
                        items = suggestedCourses.take(8),
                        isSelected = { it == courseTitle.trim() },
                        labelMapper = { it },
                        onSelect = { courseTitle = it },
                    )
                }

                // 截止日期快速选择
                Column(verticalArrangement = Arrangement.spacedBy(spacing.dp8)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "截止时间",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                        )
                        Text(
                            text = if (computedDueAt > 0L) previewFormat.format(Date(computedDueAt)) else "不设截止时间",
                            style = NextDesign.typography.timeCode,
                            color = colors.primary,
                        )
                    }

                    NextFilterChipRow(
                        items = DeadlinePreset.entries,
                        selectedItem = selectedPreset,
                        labelMapper = { it.label },
                        onSelect = { preset ->
                            selectedPreset = preset
                            extraDayDelta = 0
                        },
                    )

                    if (selectedPreset != DeadlinePreset.NONE) {
                        NextFilterChipRow(
                            items = DeadlineTimeSlot.entries,
                            selectedItem = selectedTimeSlot,
                            labelMapper = { it.label },
                            onSelect = { selectedTimeSlot = it },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "天数微调",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    val base = selectedPreset.offsetDays ?: 0
                                    if (base + extraDayDelta > 0) extraDayDelta--
                                },
                                contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                            ) {
                                Text("-1 天", color = colors.inkSecondary)
                            }
                            TextButton(
                                onClick = { extraDayDelta++ },
                                contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                            ) {
                                Text("+1 天", color = colors.primary)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注说明（选填）") },
                    placeholder = { Text("记录提交要求、实验步骤或参考链接说明…") },
                    minLines = 2,
                    maxLines = 4,
                    shape = shapes.chip,
                    modifier = Modifier.fillMaxWidth(),
                )

                validationError?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.dangerTone.content,
                    )
                }

                Spacer(Modifier.height(spacing.dp4))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = shapes.chip,
                        border = BorderStroke(1.dp, colors.outlineStrong),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("取消", color = colors.inkPrimary)
                    }
                    Button(
                        onClick = {
                            if (title.isBlank()) {
                                validationError = "请填写任务标题"
                                return@Button
                            }
                            onCreate(
                                title.trim(),
                                courseTitle.trim(),
                                note.trim(),
                                computedDueAt,
                            )
                        },
                        shape = shapes.chip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        modifier = Modifier.weight(1.4f),
                    ) {
                        Text("保存待办")
                    }
                }
            }
        }
    }
}
