package com.stupidtree.hita.ui.next.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.ClassroomBuilding
import com.stupidtree.hita.api.ClassroomRoom
import com.stupidtree.hita.api.EmptyClassroomService
import com.stupidtree.hita.api.TimetableService
import com.stupidtree.hita.ui.next.design.NextBottomSheetHeader
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEmptyState
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextFilterChipRow
import com.stupidtree.hita.ui.next.design.NextLoadingSkeleton
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSectionHeader
import com.stupidtree.hita.ui.next.design.NextTone
import com.stupidtree.hita.ui.next.design.tabularNums

private val WEEK_OPTIONS = (1..20).toList()
private val DAY_OPTIONS = (1..7).toList()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StudyEmptyClassroomSection(
    classroomService: EmptyClassroomService?,
    timetableService: TimetableService?,
    refreshNonce: Int,
    onAuthExpired: (Boolean) -> Unit,
) {
    val spacing = NextDesign.spacing
    val colors = NextDesign.colors

    if (classroomService == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.pageHorizontal),
        ) {
            NextEmptyState(
                eyebrow = "服务未启用",
                title = "空教室服务不可用",
                description = "当前教务核心未注册 EmptyClassroomService，请升级或重新启用 eas-core。",
            )
        }
        return
    }

    // 若可选课表核心已安装，自动读取当前教学周作为默认周次
    val recentTimetableLive = remember(timetableService) { timetableService?.getRecentTimetable() }
    val recentTimetable by key(recentTimetableLive) {
        recentTimetableLive?.observeAsState(initial = null)
            ?: remember { mutableStateOf(null) }
    }
    val currentWeekLive = remember(timetableService, recentTimetable?.code) {
        timetableService?.getCurrentWeekOfTimetable(recentTimetable?.code)
    }
    val detectedWeek by key(currentWeekLive) {
        currentWeekLive?.observeAsState(initial = null)
            ?: remember { mutableStateOf<Int?>(null) }
    }

    var localRetryNonce by remember { mutableIntStateOf(0) }
    var selectedBuilding by remember { mutableStateOf<ClassroomBuilding?>(null) }
    var selectedWeek by remember { mutableIntStateOf(1) }
    var weekInitializedFromTimetable by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableIntStateOf(currentDayOfWeek1To7()) }
    var selectedPreset by remember { mutableStateOf(ClassroomPeriodPreset.P1_2) }
    var selectedCapacity by remember { mutableStateOf(ClassroomCapacityFilter.ANY) }
    var detailRoom by remember { mutableStateOf<AvailableClassroom?>(null) }

    LaunchedEffect(detectedWeek) {
        val wk = detectedWeek
        if (!weekInitializedFromTimetable && wk != null && wk in WEEK_OPTIONS) {
            selectedWeek = wk
            weekInitializedFromTimetable = true
        }
    }

    val buildingsLive = remember(classroomService, refreshNonce, localRetryNonce) {
        classroomService.buildings()
    }
    val buildingsState by key(buildingsLive) { buildingsLive.observeAsState(initial = null) }

    val buildings = remember(buildingsState) {
        if (buildingsState?.state == DataState.STATE.SUCCESS) buildingsState?.data.orEmpty() else emptyList()
    }
    val activeBuilding = remember(buildings, selectedBuilding) {
        if (buildings.isEmpty()) null else buildings.firstOrNull { it.id == selectedBuilding?.id } ?: buildings.first()
    }

    LaunchedEffect(buildings) {
        if (buildings.isNotEmpty() && selectedBuilding == null) {
            selectedBuilding = buildings.first()
        }
    }

    val roomsLive = remember(classroomService, activeBuilding?.id, selectedWeek, refreshNonce, localRetryNonce) {
        activeBuilding?.let { classroomService.query(it.id, selectedWeek) }
    }
    val roomsState by key(roomsLive) {
        roomsLive?.observeAsState(initial = null)
            ?: remember { mutableStateOf<DataState<List<ClassroomRoom>>?>(null) }
    }

    val buildingsStatus = buildingsState?.state
    val roomsStatus = roomsState?.state

    LaunchedEffect(buildingsStatus, roomsStatus) {
        if (buildingsStatus == DataState.STATE.NOT_LOGGED_IN || roomsStatus == DataState.STATE.NOT_LOGGED_IN) {
            onAuthExpired(false)
        } else if (buildingsStatus == DataState.STATE.TOKEN_INVALID || roomsStatus == DataState.STATE.TOKEN_INVALID) {
            onAuthExpired(true)
        }
    }

    val isBuildingsLoading = buildingsState == null || buildingsStatus == DataState.STATE.NOTHING
    val isRoomsLoading = activeBuilding != null && (roomsState == null || roomsStatus == DataState.STATE.NOTHING)

    val allRooms = remember(roomsState) {
        if (roomsState?.state == DataState.STATE.SUCCESS) roomsState?.data.orEmpty() else emptyList()
    }
    val availableRooms = remember(allRooms, activeBuilding?.name, selectedDay, selectedPreset, selectedCapacity) {
        filterAvailableClassrooms(
            rooms = allRooms,
            buildingName = activeBuilding?.name.orEmpty(),
            dayOfWeek = selectedDay,
            requiredFreePeriods = selectedPreset.periods,
            minCapacity = selectedCapacity.minCapacity,
        )
    }
    val roomRows = remember(availableRooms) { availableRooms.chunked(2) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = spacing.pageHorizontal,
            end = spacing.pageHorizontal,
            top = spacing.dp4,
            bottom = spacing.dockClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.itemGap),
    ) {
        item(key = "classroom_filters") {
            NextCard(
                contentPadding = PaddingValues(spacing.dp12),
                verticalArrangement = Arrangement.spacedBy(spacing.dp12),
            ) {
                if (buildings.isNotEmpty()) {
                    FilterRowGroup(label = "教学楼") {
                        NextFilterChipRow(
                            items = buildings,
                            isSelected = { it.id == activeBuilding?.id },
                            labelMapper = { it.name.trim().ifEmpty { it.id } },
                            onSelect = { selectedBuilding = it },
                        )
                    }
                }

                FilterRowGroup(label = "教学周") {
                    NextFilterChipRow(
                        items = WEEK_OPTIONS,
                        selectedItem = selectedWeek,
                        labelMapper = { "第 $it 周" },
                        onSelect = {
                            selectedWeek = it
                            weekInitializedFromTimetable = true
                        },
                    )
                }

                FilterRowGroup(label = "星期") {
                    NextFilterChipRow(
                        items = DAY_OPTIONS,
                        selectedItem = selectedDay,
                        labelMapper = ::formatDayOfWeekLabel,
                        onSelect = { selectedDay = it },
                    )
                }

                FilterRowGroup(label = "空闲时段") {
                    NextFilterChipRow(
                        items = ClassroomPeriodPreset.entries,
                        selectedItem = selectedPreset,
                        labelMapper = { it.label },
                        onSelect = { selectedPreset = it },
                    )
                }

                FilterRowGroup(label = "座位容量") {
                    NextFilterChipRow(
                        items = ClassroomCapacityFilter.entries,
                        selectedItem = selectedCapacity,
                        labelMapper = { it.label },
                        onSelect = { selectedCapacity = it },
                    )
                }
            }
        }

        when {
            isBuildingsLoading -> {
                item(key = "buildings_loading") {
                    NextLoadingSkeleton(showHero = false, cardCount = 3, linesPerCard = 2)
                }
            }

            buildingsStatus == DataState.STATE.FETCH_FAILED -> {
                item(key = "buildings_error") {
                    NextErrorBanner(
                        title = "教学楼列表获取失败",
                        message = buildingsState?.message?.takeIf { it.isNotBlank() }
                            ?: "网络连接异常或教务接口暂不可用，请重试。",
                        onRetry = { localRetryNonce += 1 },
                    )
                }
            }

            activeBuilding == null -> {
                item(key = "buildings_empty") {
                    NextEmptyState(
                        eyebrow = "暂无楼栋",
                        title = "未查询到可用教学楼",
                        description = "教务系统暂未返回教学楼列表，请稍后刷新重试。",
                        actionLabel = "重新加载",
                        onActionClick = { localRetryNonce += 1 },
                    )
                }
            }

            isRoomsLoading -> {
                item(key = "rooms_loading") {
                    NextLoadingSkeleton(showHero = false, cardCount = 4, linesPerCard = 2)
                }
            }

            roomsStatus == DataState.STATE.FETCH_FAILED -> {
                item(key = "rooms_error") {
                    NextErrorBanner(
                        title = "空教室查询失败",
                        message = roomsState?.message?.takeIf { it.isNotBlank() }
                            ?: "无法获取 ${activeBuilding.name} 第 $selectedWeek 周教室占用表，请重试。",
                        onRetry = { localRetryNonce += 1 },
                    )
                }
            }

            else -> {
                item(key = "rooms_header") {
                    NextSectionHeader(
                        title = "可用空教室",
                        countText = "${availableRooms.size} / ${allRooms.size} 间",
                        subtitle = "${activeBuilding.name} · 第${selectedWeek}周 · ${formatDayOfWeekLabel(selectedDay)} · ${selectedPreset.label}",
                    )
                }

                if (availableRooms.isEmpty()) {
                    item(key = "rooms_empty") {
                        NextEmptyState(
                            eyebrow = activeBuilding.name,
                            title = "当前筛选条件下无空闲教室",
                            description = "可尝试切换其他时段、降低容量筛选条件，或切换教学楼查看。",
                            actionLabel = "重置筛选条件",
                            onActionClick = {
                                selectedCapacity = ClassroomCapacityFilter.ANY
                                selectedPreset = ClassroomPeriodPreset.P1_2
                            },
                            secondaryActionLabel = "刷新",
                            onSecondaryActionClick = { localRetryNonce += 1 },
                        )
                    }
                } else {
                    items(
                        items = roomRows,
                        key = { row -> row.joinToString("_") { it.room.id } },
                    ) { rowRooms ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                        ) {
                            rowRooms.forEach { available ->
                                ClassroomGridTile(
                                    item = available,
                                    onClick = { detailRoom = available },
                                    modifier = Modifier.weight(1f, fill = true),
                                )
                            }
                            if (rowRooms.size == 1) {
                                Spacer(modifier = Modifier.weight(1f, fill = true))
                            }
                        }
                    }
                }
            }
        }
    }

    val currentRoom = detailRoom
    if (currentRoom != null) {
        ClassroomDetailBottomSheet(
            item = currentRoom,
            week = selectedWeek,
            dayOfWeek = selectedDay,
            onDismiss = { detailRoom = null },
        )
    }
}

@Composable
private fun FilterRowGroup(
    label: String,
    content: @Composable () -> Unit,
) {
    val colors = NextDesign.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkMuted,
        )
        content()
    }
}

@Composable
private fun ClassroomGridTile(
    item: AvailableClassroom,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes

    NextCard(
        modifier = modifier,
        onClick = onClick,
        shape = shapes.compactCard,
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.room.name.trim().ifEmpty { item.room.id },
                style = MaterialTheme.typography.titleMedium.tabularNums(),
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = true),
            )
            NextPillBadge(
                label = "空闲",
                tone = NextTone.SUCCESS,
                showDot = true,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (item.buildingName.isNotEmpty()) {
                NextPillBadge(
                    label = item.buildingName.take(8),
                    tone = NextTone.NEUTRAL,
                )
            }
            if (item.room.capacity > 0) {
                NextPillBadge(
                    label = "${item.room.capacity} 座",
                    tone = NextTone.PRIMARY,
                )
            }
        }

        Text(
            text = item.freeSummary,
            style = MaterialTheme.typography.bodySmall.tabularNums(),
            color = colors.inkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassroomDetailBottomSheet(
    item: AvailableClassroom,
    week: Int,
    dayOfWeek: Int,
    onDismiss: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        contentColor = colors.inkPrimary,
        shape = shapes.sheetTop,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = spacing.dp24),
            verticalArrangement = Arrangement.spacedBy(spacing.dp16),
        ) {
            NextBottomSheetHeader(
                title = item.room.name.trim().ifEmpty { item.room.id },
                subtitle = "${item.buildingName} · 第 $week 周 · ${formatDayOfWeekLabel(dayOfWeek)}",
                accentColor = colors.successTone.accent,
                badge = {
                    if (item.room.capacity > 0) {
                        NextPillBadge(label = "${item.room.capacity} 座", tone = NextTone.PRIMARY)
                    }
                },
                onDismiss = onDismiss,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.dp20),
                verticalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                Text(
                    text = "当日 1–12 节占用一览",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary,
                )
                Text(
                    text = item.freeSummary,
                    style = MaterialTheme.typography.bodySmall.tabularNums(),
                    color = colors.inkSecondary,
                )

                val periodRows = (1..12).chunked(4)
                periodRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                    ) {
                        row.forEach { period ->
                            val occupied = period in item.occupiedPeriodsToday
                            val tone = if (occupied) colors.dangerTone else colors.successTone
                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = true)
                                    .clip(shapes.chip)
                                    .background(tone.container)
                                    .border(1.dp, tone.border, shapes.chip)
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "第 $period 节",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                        .tabularNums(),
                                    color = tone.content,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = if (occupied) "占用" else "空闲",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tone.content.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
