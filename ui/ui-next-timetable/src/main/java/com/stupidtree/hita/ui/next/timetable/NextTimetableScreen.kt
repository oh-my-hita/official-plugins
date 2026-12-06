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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.stupidtree.hita.api.HostUiService
import com.stupidtree.hita.api.RuntimeUiService
import com.stupidtree.hita.api.TimetableService
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEmptyState
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextLoadingSkeleton
import com.stupidtree.hita.ui.next.design.NextPageContainer
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextTone
import com.stupidtree.hita.ui.next.design.tabularNums
import com.stupidtree.hitax.data.model.timetable.EventItem
import com.stupidtree.hitax.data.model.timetable.Timetable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TIME_RAIL_WIDTH: Dp = 44.dp
private val COURSE_BLOCK_CORNER: Dp = 10.dp

internal data class ObservedLiveData<T>(
    val received: Boolean,
    val value: T?,
)

@Composable
internal fun <T> LiveData<T>?.observeOptionalState(): ObservedLiveData<T> {
    val state = remember(this) {
        mutableStateOf<ObservedLiveData<T>>(
            if (this == null) {
                ObservedLiveData(received = true, value = null)
            } else {
                ObservedLiveData(received = value != null, value = value)
            },
        )
    }
    DisposableEffect(this) {
        if (this@observeOptionalState == null) {
            onDispose {}
        } else {
            val observer = Observer<T> { emitted ->
                state.value = ObservedLiveData(received = true, value = emitted)
            }
            observeForever(observer)
            onDispose { removeObserver(observer) }
        }
    }
    return state.value
}

private sealed interface WeekLoadState {
    data object Loading : WeekLoadState
    data class Ready(val grid: WeekGridModel) : WeekLoadState
    data class Error(val message: String) : WeekLoadState
}

@Composable
internal fun NextTimetableScreen(
    timetableService: TimetableService?,
    hostUiService: HostUiService?,
    runtimeUiService: RuntimeUiService?,
    hasClassroomService: () -> Boolean,
) {
    val context = LocalContext.current
    val spacing = NextDesign.spacing

    NextPageContainer {
        if (timetableService == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp24),
                contentAlignment = Alignment.Center,
            ) {
                NextEmptyState(
                    eyebrow = "缺少核心插件",
                    title = "未安装课表核心服务",
                    description = "现代周课表依赖 hita.core.timetable 服务读取学期日程，请先安装或启用「课表核心」插件。",
                )
            }
            return@NextPageContainer
        }

        val recentLiveData = remember(timetableService) {
            runCatching { timetableService.getRecentTimetable() }.getOrNull()
        }
        val allTimetablesLiveData = remember(timetableService) {
            runCatching { timetableService.getTimetables() }.getOrNull()
        }
        val recentState = recentLiveData.observeOptionalState()
        val allTimetablesState = allTimetablesLiveData.observeOptionalState()

        var refreshVersion by remember { mutableIntStateOf(0) }
        var selectedTimetableId by remember { mutableStateOf<String?>(null) }

        val timetables = allTimetablesState.value.orEmpty()
        val recentTimetable = recentState.value
        val activeTimetable = remember(timetables, recentTimetable, selectedTimetableId) {
            val explicit = selectedTimetableId?.let { targetId ->
                timetables.firstOrNull { it.id == targetId }
            }
            explicit ?: recentTimetable ?: timetables.firstOrNull()
        }

        // 首次等待 Room LiveData 发射时展示呼吸骨架，避免空态闪烁
        if (!recentState.received && !allTimetablesState.received && activeTimetable == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp20),
                verticalArrangement = Arrangement.spacedBy(spacing.dp16),
            ) {
                NextLoadingSkeleton(showHero = false, cardCount = 4, linesPerCard = 2)
            }
            return@NextPageContainer
        }

        if (activeTimetable == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp24),
                contentAlignment = Alignment.Center,
            ) {
                NextEmptyState(
                    eyebrow = "现代周课表",
                    title = "还没有导入课表",
                    description = "导入教务课表或本地 ICS 日历后，即可在此浏览手势周课表、冲突提示与课程详情。",
                    actionLabel = if (hostUiService != null) "导入课表" else null,
                    onActionClick = if (hostUiService != null) {
                        { runCatching { hostUiService.openImportTimetable(context) } }
                    } else {
                        null
                    },
                    secondaryActionLabel = "刷新",
                    onSecondaryActionClick = { refreshVersion++ },
                )
            }
            return@NextPageContainer
        }

        ActiveTimetableContent(
            timetableService = timetableService,
            hostUiService = hostUiService,
            runtimeUiService = runtimeUiService,
            hasClassroomService = hasClassroomService,
            activeTimetable = activeTimetable,
            allTimetables = timetables.ifEmpty { listOf(activeTimetable) },
            refreshVersion = refreshVersion,
            onRefresh = { refreshVersion++ },
            onSelectTimetable = { chosen -> selectedTimetableId = chosen.id },
        )
    }
}

@Composable
private fun ActiveTimetableContent(
    timetableService: TimetableService,
    hostUiService: HostUiService?,
    runtimeUiService: RuntimeUiService?,
    hasClassroomService: () -> Boolean,
    activeTimetable: Timetable,
    allTimetables: List<Timetable>,
    refreshVersion: Int,
    onRefresh: () -> Unit,
    onSelectTimetable: (Timetable) -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing

    // 每分钟刷新一次本地时钟，驱动「今日时间指示线」精准移动
    val nowMillis by rememberLiveClockMillis()

    val periodSlots = remember(activeTimetable.id, activeTimetable.scheduleStructure) {
        TimetableGridEngine.resolvePeriodSlots(activeTimetable.scheduleStructure)
    }
    val rawCurrentWeek = remember(activeTimetable.id, activeTimetable.startTime.time, nowMillis) {
        TimetableGridEngine.computeRawWeekNumber(activeTimetable.startTime.time, nowMillis)
    }
    val totalWeeks = remember(activeTimetable.id, activeTimetable.startTime.time, activeTimetable.endTime.time, rawCurrentWeek) {
        TimetableGridEngine.computeTotalWeeks(
            startTimeMillis = activeTimetable.startTime.time,
            endTimeMillis = activeTimetable.endTime.time,
            currentWeek = rawCurrentWeek.coerceAtLeast(1),
        )
    }
    val currentWeek = remember(rawCurrentWeek, totalWeeks) {
        TimetableGridEngine.clampWeek(rawCurrentWeek, totalWeeks)
    }

    val pagerState = rememberPagerState(
        initialPage = (currentWeek - 1).coerceIn(0, (totalWeeks - 1).coerceAtLeast(0)),
        pageCount = { totalWeeks },
    )

    // 切换学期课表时自动定位到新课表的当前周并清空旧周缓存
    val weekCache = remember(activeTimetable.id, refreshVersion) {
        mutableStateMapOf<Int, WeekLoadState>()
    }
    LaunchedEffect(activeTimetable.id) {
        val targetPage = (currentWeek - 1).coerceIn(0, (totalWeeks - 1).coerceAtLeast(0))
        if (pagerState.currentPage != targetPage) {
            pagerState.scrollToPage(targetPage)
        }
    }

    val selectedWeek = (pagerState.currentPage + 1).coerceIn(1, totalWeeks)
    val selectedWindow = remember(activeTimetable.startTime.time, selectedWeek, totalWeeks, nowMillis) {
        TimetableGridEngine.computeWeekWindow(
            timetableStartMillis = activeTimetable.startTime.time,
            week = selectedWeek,
            nowMillis = nowMillis,
            totalWeeks = totalWeeks,
        )
    }
    val selectedWeekState = weekCache[selectedWeek]
    val selectedGrid = (selectedWeekState as? WeekLoadState.Ready)?.grid

    var userOverrideShowWeekend by remember(activeTimetable.id) { mutableStateOf<Boolean?>(null) }
    val showWeekend = TimetableGridEngine.shouldShowWeekend(
        hasWeekendEvents = selectedGrid?.hasWeekendEvents == true,
        window = selectedWindow,
        userOverrideShowWeekend = userOverrideShowWeekend,
    )

    var showWeekPicker by remember { mutableStateOf(false) }
    var showTimetableSwitcher by remember { mutableStateOf(false) }
    var inspectedBlock by remember { mutableStateOf<TimetableSlotBlock?>(null) }
    val densityPrefs = remember(context) {
        val prefs = context.getSharedPreferences("hita_next_timetable", android.content.Context.MODE_PRIVATE)
        TimetableDensityPreference(
            readValue = { prefs.getString("grid_density", null) },
            writeValue = { prefs.edit().putString("grid_density", it).apply() },
        )
    }
    var gridDensity by remember(densityPrefs) { mutableStateOf(densityPrefs.read()) }
    var selectedGap by remember(activeTimetable.id, selectedWeek) { mutableStateOf<String?>(null) }
    var classroomUnavailable by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TimetableTopControlBar(
            selectedWeek = selectedWeek,
            currentWeek = currentWeek,
            isInTermCurrentWeek = rawCurrentWeek in 1..totalWeeks && selectedWeek == currentWeek,
            dateRangeLabel = selectedWindow.dateRangeLabel,
            timetableName = activeTimetable.name?.trim().orEmpty().ifBlank { "我的课表" },
            eventCount = selectedGrid?.totalEventCount,
            hasWeekendEvents = selectedGrid?.hasWeekendEvents == true,
            showWeekend = showWeekend,
            gridDensity = gridDensity,
            onDensityChange = {
                densityPrefs.write(it)
                gridDensity = it
            },
            onOpenWeekPicker = { showWeekPicker = true },
            onJumpToCurrentWeek = {
                coroutineScope.launch {
                    pagerState.animateScrollToPage((currentWeek - 1).coerceIn(0, totalWeeks - 1))
                }
            },
            onOpenTimetableSwitcher = { showTimetableSwitcher = true },
            onToggleWeekend = {
                userOverrideShowWeekend = !showWeekend
            },
            onRefresh = onRefresh,
        )

        HorizontalDivider(thickness = 1.dp, color = colors.divider)

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { pageIndex ->
            val pageWeek = pageIndex + 1
            val pageWindow = remember(activeTimetable.startTime.time, pageWeek, totalWeeks, nowMillis) {
                TimetableGridEngine.computeWeekWindow(
                    timetableStartMillis = activeTimetable.startTime.time,
                    week = pageWeek,
                    nowMillis = nowMillis,
                    totalWeeks = totalWeeks,
                )
            }

            LaunchedEffect(activeTimetable.id, pageWeek, refreshVersion) {
                if (weekCache[pageWeek] is WeekLoadState.Ready) return@LaunchedEffect
                weekCache[pageWeek] = WeekLoadState.Loading
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        val rawEvents = timetableService.getEventsDuringSync(
                            pageWindow.startMillis,
                            pageWindow.endMillisInclusive,
                        )
                        TimetableGridEngine.buildWeekGrid(
                            events = rawEvents,
                            activeTimetableId = activeTimetable.id,
                            window = pageWindow,
                            periodSlots = periodSlots,
                        )
                    }
                }
                weekCache[pageWeek] = result.fold(
                    onSuccess = { WeekLoadState.Ready(it) },
                    onFailure = { err -> WeekLoadState.Error(err.message ?: "读取本周课表失败") },
                )
            }

            val pageState = weekCache[pageWeek] ?: WeekLoadState.Loading
            val pageGrid = (pageState as? WeekLoadState.Ready)?.grid
            val pageShowWeekend = TimetableGridEngine.shouldShowWeekend(
                hasWeekendEvents = pageGrid?.hasWeekendEvents == true,
                window = pageWindow,
                userOverrideShowWeekend = userOverrideShowWeekend,
            )
            val todayIndicator = remember(pageWindow, periodSlots, nowMillis) {
                TimetableGridEngine.computeTodayIndicator(
                    window = pageWindow,
                    periodSlots = periodSlots,
                    nowMillis = nowMillis,
                )
            }

            WeekGridPage(
                window = pageWindow,
                periodSlots = periodSlots,
                state = pageState,
                showWeekend = pageShowWeekend,
                todayIndicator = todayIndicator,
                isCurrentWeek = pageWindow.todayDayOfWeek != null,
                gridDensity = gridDensity,
                onFreePeriodClick = { day, gap ->
                    val first = periodSlots[gap.first - 1]
                    val last = periodSlots[gap.last - 1]
                    selectedGap = "第 $pageWeek 周 · $day · ${first.startLabel}–${last.endLabel}"
                },
                onBlockClick = { block -> inspectedBlock = block },
                onRetry = {
                    weekCache.remove(pageWeek)
                    onRefresh()
                },
                onJumpToCurrentWeek = {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage((currentWeek - 1).coerceIn(0, totalWeeks - 1))
                    }
                },
            )
        }
    }

    if (showWeekPicker) {
        WeekPickerBottomSheet(
            selectedWeek = selectedWeek,
            currentWeek = currentWeek,
            totalWeeks = totalWeeks,
            onSelectWeek = { targetWeek ->
                coroutineScope.launch {
                    pagerState.animateScrollToPage((targetWeek - 1).coerceIn(0, totalWeeks - 1))
                }
            },
            onDismiss = { showWeekPicker = false },
        )
    }

    if (showTimetableSwitcher) {
        TimetableSwitcherBottomSheet(
            timetables = allTimetables,
            activeTimetableId = activeTimetable.id,
            onSelectTimetable = onSelectTimetable,
            onImportTimetable = if (hostUiService != null) {
                { runCatching { hostUiService.openImportTimetable(context) } }
            } else {
                null
            },
            onDismiss = { showTimetableSwitcher = false },
        )
    }

    selectedGap?.let { gap ->
        val available = canOpenClassroomPlugin(runtimeUiService, hasClassroomService)
        AlertDialog(
            onDismissRequest = { selectedGap = null },
            title = { Text("查找空教室") },
            text = {
                Text(
                    if (available) "$gap\n打开「学习」，选择「空教室」查询。"
                    else "$gap\n请在插件市场安装或启用「学习」及其教务核心。",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedGap = null
                    val opened = if (available) {
                        runCatching { runtimeUiService?.open(context, STUDY_UI_CAPABILITY) == true }
                            .getOrDefault(false)
                    } else {
                        openTimetablePluginMarket(context)
                    }
                    if (!opened) classroomUnavailable = true
                }) { Text(if (available) "打开学习" else "前往插件市场") }
            },
            dismissButton = { TextButton(onClick = { selectedGap = null }) { Text("取消") } },
        )
    }
    if (classroomUnavailable) {
        AlertDialog(
            onDismissRequest = { classroomUnavailable = false },
            title = { Text("未能打开空教室查询") },
            text = { Text("请从宿主插件市场检查「学习」及其教务核心是否已安装并启用。") },
            confirmButton = { TextButton(onClick = { classroomUnavailable = false }) { Text("知道了") } },
        )
    }

    val activeBlock = inspectedBlock
    if (activeBlock != null) {
        CourseDetailBottomSheet(
            block = activeBlock,
            timetable = activeTimetable,
            periodSlots = periodSlots,
            timetableService = timetableService,
            onOpenTimetableDetail = if (hostUiService != null && activeTimetable.id.isNotBlank()) {
                { runCatching { hostUiService.openTimetableDetail(context, activeTimetable.id) } }
            } else {
                null
            },
            onDismiss = { inspectedBlock = null },
        )
    }
}

@Composable
private fun TimetableTopControlBar(
    selectedWeek: Int,
    currentWeek: Int,
    isInTermCurrentWeek: Boolean,
    dateRangeLabel: String,
    timetableName: String,
    eventCount: Int?,
    hasWeekendEvents: Boolean,
    showWeekend: Boolean,
    gridDensity: TimetableDensity,
    onDensityChange: (TimetableDensity) -> Unit,
    onOpenWeekPicker: () -> Unit,
    onJumpToCurrentWeek: () -> Unit,
    onOpenTimetableSwitcher: () -> Unit,
    onToggleWeekend: () -> Unit,
    onRefresh: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes
    val typo = NextDesign.typography
    var densityMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.canvas)
            .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp12),
        verticalArrangement = Arrangement.spacedBy(spacing.dp8),
    ) {
        // 第一行：日期眉题 + 可点击「第 X 周 ▾」 + 条件「回到本周」 + 刷新
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = dateRangeLabel,
                        style = typo.eyebrow,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isInTermCurrentWeek) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(colors.primary),
                        )
                        Text(
                            text = "本周",
                            style = typo.eyebrow,
                            color = colors.inkMuted,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .clickable(onClick = onOpenWeekPicker)
                        .padding(end = 6.dp, top = 1.dp, bottom = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "第 $selectedWeek 周",
                        style = MaterialTheme.typography.headlineSmall.tabularNums(),
                        color = colors.inkPrimary,
                    )
                    Text(
                        text = "▾",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkSecondary,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                if (selectedWeek != currentWeek) {
                    Surface(
                        onClick = onJumpToCurrentWeek,
                        shape = shapes.pill,
                        color = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                    ) {
                        Text(
                            text = "回到本周",
                            style = typo.badgeLabel,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }
                }
                Box {
                    Surface(
                        onClick = { densityMenuOpen = true },
                        shape = shapes.chip,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                    ) {
                        Text(
                            text = "${gridDensity.label} ▾",
                            style = typo.badgeLabel,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        )
                    }
                    DropdownMenu(expanded = densityMenuOpen, onDismissRequest = { densityMenuOpen = false }) {
                        TimetableDensity.entries.forEach { density ->
                            DropdownMenuItem(
                                text = { Text(if (density == gridDensity) "${density.label} ✓" else density.label) },
                                onClick = {
                                    onDensityChange(density)
                                    densityMenuOpen = false
                                },
                            )
                        }
                    }
                }
                Surface(
                    onClick = onRefresh,
                    shape = shapes.chip,
                    color = colors.surface,
                    contentColor = colors.inkSecondary,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                ) {
                    Text(
                        text = "刷新",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // 第二行：课表切换胶囊 + 本周课节数 + 周末显示模式开关
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
        ) {
            Surface(
                onClick = onOpenTimetableSwitcher,
                modifier = Modifier.weight(1f, fill = false),
                shape = shapes.chip,
                color = colors.surface,
                contentColor = colors.inkPrimary,
                border = BorderStroke(1.dp, colors.hairlineBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = timetableName,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "▾",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
            }

            if (eventCount != null) {
                NextPillBadge(
                    label = if (eventCount == 0) "本周无课" else "$eventCount 项日程",
                    tone = if (eventCount == 0) NextTone.NEUTRAL else NextTone.PRIMARY,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (!hasWeekendEvents) {
                Surface(
                    onClick = onToggleWeekend,
                    shape = shapes.chip,
                    color = colors.surfaceSubtle,
                    contentColor = colors.inkSecondary,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                ) {
                    Text(
                        text = if (showWeekend) "7天视图" else "5天精简",
                        style = typo.badgeLabel,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekGridPage(
    window: WeekWindow,
    periodSlots: List<PeriodSlot>,
    state: WeekLoadState,
    showWeekend: Boolean,
    todayIndicator: TodayIndicatorPosition?,
    isCurrentWeek: Boolean,
    gridDensity: TimetableDensity,
    onFreePeriodClick: (String, IntRange) -> Unit,
    onBlockClick: (TimetableSlotBlock) -> Unit,
    onRetry: () -> Unit,
    onJumpToCurrentWeek: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val visibleDays = remember(window.days, showWeekend) {
        if (showWeekend) window.days else window.days.take(5)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DayHeaderStrip(
            monthLabel = window.monthLabel,
            days = visibleDays,
        )
        HorizontalDivider(thickness = 1.dp, color = colors.divider)

        when (state) {
            is WeekLoadState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp16),
                ) {
                    NextLoadingSkeleton(showHero = false, cardCount = 3, linesPerCard = 2)
                }
            }

            is WeekLoadState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp16),
                    verticalArrangement = Arrangement.spacedBy(spacing.dp12),
                ) {
                    NextErrorBanner(
                        title = "本周课表加载失败",
                        message = state.message,
                        onRetry = onRetry,
                    )
                }
            }

            is WeekLoadState.Ready -> {
                val grid = state.grid
                val scrollState = rememberScrollState()
                val rowHeight = gridDensity.rowHeightDp.dp
                val totalGridHeight = rowHeight * periodSlots.size
                val visibleIndicator = todayIndicator?.takeIf { indicator ->
                    visibleDays.any { it.dayOfWeek == indicator.dayOfWeek }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState),
                ) {
                    if (grid.totalEventCount == 0) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp8),
                            shape = NextDesign.shapes.compactCard,
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.dp12, vertical = spacing.dp8),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "第 ${window.week} 周暂无课程安排 · 左右滑动可查看其他周",
                                    style = MaterialTheme.typography.bodySmall.tabularNums(),
                                    color = colors.inkSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!isCurrentWeek) {
                                    Text(
                                        text = "回本周",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.primary,
                                        modifier = Modifier
                                            .clip(NextDesign.shapes.chip)
                                            .clickable(onClick = onJumpToCurrentWeek)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(totalGridHeight),
                    ) {
                        // 背景节次横线（午休第 4 节后、晚课第 8 节后微微加强分隔层次）
                        Column(modifier = Modifier.fillMaxSize()) {
                            periodSlots.forEach { slot ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(rowHeight),
                                ) {
                                    val isSectionBreak = slot.period == 4 || slot.period == 8
                                    HorizontalDivider(
                                        modifier = Modifier.align(Alignment.BottomCenter),
                                        thickness = if (isSectionBreak) 1.dp else 0.5.dp,
                                        color = if (isSectionBreak) colors.outlineStrong.copy(alpha = 0.55f) else colors.divider,
                                    )
                                }
                            }
                        }

                        // 主体列：左侧节次时间轴 + 5/7 日课程列
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(Modifier.width(TIME_RAIL_WIDTH).fillMaxHeight()) {
                                PeriodTimeRail(periodSlots = periodSlots, density = gridDensity)
                                if (visibleIndicator != null) {
                                    val y = rowHeight * visibleIndicator.rowFraction
                                    Text(
                                        text = visibleIndicator.timeLabel,
                                        style = NextDesign.typography.timeCode.copy(fontSize = 9.sp, lineHeight = 12.sp),
                                        color = colors.onPrimary,
                                        maxLines = 1,
                                        modifier = Modifier.align(Alignment.TopEnd)
                                            .offset(y = (y - 9.dp).coerceIn(0.dp, (totalGridHeight - 18.dp).coerceAtLeast(0.dp)))
                                            .height(18.dp)
                                            .semantics { contentDescription = "当前时间 ${visibleIndicator.timeLabel}" }
                                            .clip(NextDesign.shapes.pill)
                                            .background(colors.primary)
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                    )
                                }
                            }

                            visibleDays.forEach { dayHeader ->
                                val dayBlocks = grid.blocksByDay[dayHeader.dayOfWeek].orEmpty()
                                val weekdayLabel = "周" + dayHeader.shortLabel.removePrefix("周")
                                val todayTint = if (dayHeader.isToday) {
                                    colors.primary.copy(alpha = if (colors.isDark) 0.07f else 0.035f)
                                } else {
                                    colors.canvas.copy(alpha = 0f)
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(todayTint),
                                ) {
                                    // 列左侧极细竖向参考线
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .width(0.5.dp)
                                            .fillMaxHeight()
                                            .background(colors.divider.copy(alpha = 0.7f)),
                                    )

                                    val gaps = remember(dayBlocks, periodSlots.size) {
                                        findFreePeriodRanges(periodSlots.size, dayBlocks.map { it.startPeriod..it.endPeriod })
                                    }
                                    gaps.forEach { gap ->
                                        Box(
                                            modifier = Modifier.fillMaxWidth()
                                                .offset(y = rowHeight * (gap.first - 1))
                                                .height(rowHeight * (gap.last - gap.first + 1))
                                                .semantics {
                                                    contentDescription = "${weekdayLabel}第${gap.first}至${gap.last}节空档"
                                                }
                                                .clickable(onClickLabel = "查找空教室") {
                                                    onFreePeriodClick(weekdayLabel, gap)
                                                },
                                        )
                                    }

                                    dayBlocks.forEach { block ->
                                        val topOffset = rowHeight * (block.startPeriod - 1)
                                        val blockHeight = rowHeight * block.spanLength
                                        CourseSlotBlockCard(
                                            block = block,
                                            compactColumns = showWeekend,
                                            compactRows = gridDensity == TimetableDensity.COMPACT,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .offset(y = topOffset)
                                                .height(blockHeight)
                                                .padding(horizontal = 2.dp, vertical = 2.dp),
                                            onClick = { onBlockClick(block) },
                                        )
                                    }

                                    if (visibleIndicator != null && visibleIndicator.dayOfWeek == dayHeader.dayOfWeek) {
                                        val indicatorY = rowHeight * visibleIndicator.rowFraction
                                        TodayTimeIndicatorLine(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .offset(y = (indicatorY - 4.dp).coerceIn(0.dp, (totalGridHeight - 8.dp).coerceAtLeast(0.dp))),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 为底部悬浮 Dock 留足安全滚动余量
                    Spacer(modifier = Modifier.height(spacing.dockClearance))
                }
            }
        }
    }
}

@Composable
private fun DayHeaderStrip(
    monthLabel: String,
    days: List<WeekDayHeader>,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val typo = NextDesign.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(TIME_RAIL_WIDTH),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = monthLabel,
                style = typo.eyebrow,
                color = colors.inkMuted,
                maxLines = 1,
            )
        }

        days.forEach { day ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp)
                    .clip(shapes.chip)
                    .background(
                        if (day.isToday) colors.primaryContainer.copy(alpha = 0.75f) else colors.surface,
                    )
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = day.shortLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (day.isToday) colors.primary else colors.inkSecondary,
                )
                Text(
                    text = day.dateLabel,
                    style = typo.timeCode.copy(
                        fontSize = 11.sp,
                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (day.isToday) colors.onPrimaryContainer else colors.inkMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PeriodTimeRail(periodSlots: List<PeriodSlot>, density: TimetableDensity) {
    val rowHeight = density.rowHeightDp.dp
    val colors = NextDesign.colors
    val typo = NextDesign.typography

    Column(
        modifier = Modifier
            .width(TIME_RAIL_WIDTH)
            .background(colors.surface.copy(alpha = 0.55f)),
    ) {
        periodSlots.forEach { slot ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "${slot.period}",
                    style = typo.timeCode.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    ),
                    color = colors.inkPrimary,
                )
                Text(
                    text = slot.startLabel,
                    style = typo.timeCode.copy(fontSize = 9.sp, lineHeight = 11.sp),
                    color = colors.inkMuted,
                    maxLines = 1,
                )
                if (density == TimetableDensity.COMFORTABLE) Text(
                    text = slot.endLabel,
                    style = typo.timeCode.copy(fontSize = 9.sp, lineHeight = 11.sp),
                    color = colors.inkMuted.copy(alpha = 0.75f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CourseSlotBlockCard(
    block: TimetableSlotBlock,
    compactColumns: Boolean,
    compactRows: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = NextDesign.colors
    val primary = block.primaryEvent
    val event = primary.event
    val swatch = NextDesign.courseSwatch(primary.swatchKey)
    val blockShape = RoundedCornerShape(COURSE_BLOCK_CORNER)

    val titleSize = if (compactColumns) 11.sp else 12.sp
    val placeSize = if (compactColumns) 9.5.sp else 10.5.sp
    val titleMaxLines = when {
        compactRows && block.spanLength == 1 -> 1
        block.spanLength >= 3 -> 4
        block.spanLength == 2 -> 3
        else -> 2
    }

    Box(
        modifier = modifier
            .clip(blockShape)
            .background(swatch.container, blockShape)
            .border(1.dp, swatch.border, blockShape)
            .clickable(onClick = onClick),
    ) {
        // 左侧 3dp 矿物墨色强调条
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(3.dp)
                .fillMaxHeight()
                .background(swatch.accentBar),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 6.dp, end = 4.dp, top = 5.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = event.name.ifBlank { "未命名" },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = titleSize,
                        lineHeight = (titleSize.value + 3f).sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = swatch.content,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )

                val placeText = event.place?.trim().orEmpty()
                if (placeText.isNotEmpty()) {
                    Text(
                        text = "@$placeText",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = placeSize,
                            lineHeight = (placeSize.value + 2.5f).sp,
                        ),
                        color = swatch.content.copy(alpha = 0.84f),
                        maxLines = if (block.spanLength >= 2) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (block.spanLength >= 2 && !event.teacher.isNullOrBlank()) {
                Text(
                    text = event.teacher.orEmpty().trim(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                    ),
                    color = swatch.content.copy(alpha = 0.70f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 重叠冲突角标（+N）或考试角标
        if (block.hasConflict) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .clip(NextDesign.shapes.pill)
                    .background(colors.dangerTone.container)
                    .border(1.dp, colors.dangerTone.border, NextDesign.shapes.pill)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "+${block.conflictCount}",
                    style = NextDesign.typography.badgeLabel.copy(fontSize = 9.sp, lineHeight = 11.sp),
                    color = colors.dangerTone.content,
                    textAlign = TextAlign.Center,
                )
            }
        } else if (event.type == EventItem.TYPE.EXAM) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .clip(NextDesign.shapes.pill)
                    .background(colors.dangerTone.accent)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "考",
                    style = NextDesign.typography.badgeLabel.copy(fontSize = 8.5.sp, lineHeight = 10.sp),
                    color = colors.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun TodayTimeIndicatorLine(modifier: Modifier = Modifier) {
    val primary = NextDesign.colors.primary
    Row(
        modifier = modifier.height(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(primary),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .background(primary.copy(alpha = 0.88f)),
        )
    }
}

@Composable
private fun rememberLiveClockMillis(): State<Long> {
    val state = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            state.longValue = now
            delay(60_000L - Math.floorMod(now, 60_000L))
        }
    }
    return state
}
