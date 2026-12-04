package com.stupidtree.hita.ui.next.today

import android.content.Context
import android.os.Bundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.EasAuthService
import com.stupidtree.hita.api.ExamService
import com.stupidtree.hita.api.HostUiService
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.RuntimeUiService
import com.stupidtree.hita.api.TimetableService
import com.stupidtree.hita.api.TodoAccountState
import com.stupidtree.hita.api.TodoItem
import com.stupidtree.hita.api.TodoLoginState
import com.stupidtree.hita.api.TodoService
import com.stupidtree.hita.api.TodoSource
import com.stupidtree.hita.ui.next.design.NextBottomSheetHeader
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEditorialHeader
import com.stupidtree.hita.ui.next.design.NextEmptyState
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextHeroCard
import com.stupidtree.hita.ui.next.design.NextLoadingSkeleton
import com.stupidtree.hita.ui.next.design.NextPageContainer
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSectionHeader
import com.stupidtree.hita.ui.next.design.NextTone
import com.stupidtree.hita.ui.next.design.NextUrgencyLevel
import com.stupidtree.hita.ui.next.design.tabularNums
import com.stupidtree.hitax.data.model.eas.ExamItem
import com.stupidtree.hitax.data.model.timetable.EventItem
import com.stupidtree.hitax.data.model.timetable.Timetable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NextTodayScreen(
    context: Context,
    host: PluginUiHost,
) {
    val timetableService = remember(host) { runCatching { host.service(TimetableService.KEY) }.getOrNull() }
    val todoService = remember(host) { runCatching { host.service(TodoService.KEY) }.getOrNull() }
    val easAuthService = remember(host) { runCatching { host.service(EasAuthService.KEY) }.getOrNull() }
    val examService = remember(host) { runCatching { host.service(ExamService.KEY) }.getOrNull() }
    val runtimeUi = remember(host) { runCatching { host.service(RuntimeUiService.KEY) }.getOrNull() }
    val hostUi = remember(host) { runCatching { host.service(HostUiService.KEY) }.getOrNull() }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var selectedCourse by remember { mutableStateOf<TodayCourseItem?>(null) }

    // 实时时钟每 30 秒推进，驱动进行中课程进度条与下节课倒计时平滑更新
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    fun showNotice(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun openRoute(
        route: CapabilityRoute,
        arguments: Bundle = Bundle(),
        unavailableMessage: String,
    ) {
        val ui = runtimeUi
        if (ui == null) {
            showNotice(unavailableMessage)
            return
        }
        val target = TodayDomain.resolveTargetCapability(route) { cap ->
            runCatching { ui.isAvailable(cap) }.getOrDefault(false)
        }
        val opened = if (target != null) {
            runCatching { ui.open(context, target, arguments) }.getOrDefault(false)
        } else {
            false
        }
        if (!opened) {
            showNotice(unavailableMessage)
        }
    }

    fun openImportTimetable() {
        val ui = hostUi
        if (ui == null) {
            showNotice("当前宿主环境不支持直接打开课表导入")
            return
        }
        runCatching { ui.openImportTimetable(context) }
            .onFailure { showNotice("打开课表导入失败：${it.message ?: "请稍后重试"}") }
    }

    // 1. 课表主数据订阅（T1 core/timetable-core）
    val timetableLive = remember(timetableService) { timetableService?.getRecentTimetable() }
    val (timetable, timetableObserved) = timetableLive.observeNullableStateWithLoaded()

    val weekLive = remember(timetableService, timetable?.code) {
        if (timetableService != null && timetable != null) {
            runCatching { timetableService.getCurrentWeekOfTimetable(timetable.code) }.getOrNull()
        } else {
            null
        }
    }
    val (serviceWeek, _) = weekLive.observeNullableStateWithLoaded()
    val currentWeek = remember(timetable, serviceWeek, nowMillis) {
        val fromTable = timetable?.let {
            runCatching { it.getWeekNumber(nowMillis) }.getOrNull()
        }?.takeIf { it > 0 }
        fromTable ?: serviceWeek?.takeIf { it > 0 }
    }

    var todayEvents by remember { mutableStateOf<List<EventItem>>(emptyList()) }
    var eventsLoading by remember { mutableStateOf(false) }
    var eventsLoadedOnce by remember { mutableStateOf(false) }
    var eventsError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(timetableService, timetable?.id, refreshTick) {
        if (timetableService == null || timetable == null) {
            todayEvents = emptyList()
            eventsLoading = false
            eventsError = null
            if (timetableObserved) eventsLoadedOnce = true
            return@LaunchedEffect
        }
        eventsLoading = true
        eventsError = null
        val snapshotNow = System.currentTimeMillis()
        nowMillis = snapshotNow
        val (dayStart, dayEnd) = TodayDomain.todayDayWindow(snapshotNow)
        runCatching {
            withContext(Dispatchers.IO) {
                timetableService.getEventsDuringSync(dayStart, dayEnd)
            }
        }.onSuccess { fetched ->
            val filtered = fetched.filter { event ->
                event.timetableId.isBlank() || event.timetableId == timetable.id
            }
            todayEvents = filtered
            eventsLoadedOnce = true
        }.onFailure { err ->
            eventsError = err.message ?: "无法读取今日课程，请检查课表核心插件"
            eventsLoadedOnce = true
        }
        eventsLoading = false
    }

    // 2. 可选作业 DDL 订阅（T1 core/todo-core）
    val todoItemsLive = remember(todoService) { todoService?.items() }
    val graderStateLive = remember(todoService) { todoService?.state(TodoSource.GRADER) }
    val geniusStateLive = remember(todoService) { todoService?.state(TodoSource.GENIUS_TA) }
    val (rawTodoItems, _) = todoItemsLive.observeNullableStateWithLoaded()
    val todoItems = rawTodoItems.orEmpty()
    val (graderState, _) = graderStateLive.observeNullableStateWithLoaded()
    val (geniusState, _) = geniusStateLive.observeNullableStateWithLoaded()

    var togglingTodoKeys by remember { mutableStateOf(setOf<String>()) }

    fun markTodoCompleted(item: TodoItem) {
        val service = todoService ?: return
        val key = "${item.source.name}/${item.id}"
        if (key in togglingTodoKeys) return
        togglingTodoKeys = togglingTodoKeys + key
        scope.launch {
            val ok = try {
                service.setCompleted(item.source, item.id, true)
            } catch (_: Throwable) {
                false
            } finally {
                togglingTodoKeys = togglingTodoKeys - key
            }
            if (ok) {
                showNotice("已标记「${item.title}」为完成")
            } else {
                showNotice("更新待办状态失败，请前往作业中心查看")
            }
        }
    }

    // 3. 可选近期考试订阅（T1 core/eas-core，未安装或未登录时静默省略）
    val easLoggedIn = remember(easAuthService, refreshTick) {
        runCatching { easAuthService?.isLogin() == true }.getOrDefault(false)
    }
    val examsLive = remember(examService, easLoggedIn, refreshTick) {
        if (easLoggedIn && examService != null) {
            runCatching { examService.exams() }.getOrNull()
        } else {
            null
        }
    }
    val (examState, _) = examsLive.observeNullableStateWithLoaded()
    val upcomingExams = remember(examState, nowMillis) {
        if (examState?.state == DataState.STATE.SUCCESS) {
            TodayDomain.buildUpcomingExams(
                exams = examState.data.orEmpty(),
                nowMillis = nowMillis,
                limit = 2,
            )
        } else {
            emptyList()
        }
    }

    val scheduleSummary = remember(todayEvents, timetable?.scheduleStructure, nowMillis) {
        TodayDomain.buildTodayScheduleSummary(
            events = todayEvents,
            nowMillis = nowMillis,
            scheduleStructure = timetable?.scheduleStructure.orEmpty(),
        )
    }

    val deadlineSummary = remember(todoItems, nowMillis) {
        TodayDomain.buildUrgentDeadlines(
            items = todoItems,
            nowMillis = nowMillis,
            limit = 3,
        )
    }

    val anyTodoLoggedIn = remember(graderState, geniusState) {
        graderState?.loginState == TodoLoginState.ACTIVE ||
            geniusState?.loginState == TodoLoginState.ACTIVE ||
            graderState?.loginState == TodoLoginState.EXPIRED ||
            geniusState?.loginState == TodoLoginState.EXPIRED
    }

    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    NextPageContainer {
        Scaffold(
            containerColor = colors.canvas,
            contentColor = colors.inkPrimary,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = spacing.dockClearance),
                )
            },
        ) { innerPadding ->
            val eyebrowDate = TodayDomain.formatEditorialDateEyebrow(
                nowMillis = nowMillis,
                weekNumber = currentWeek,
            )
            val greeting = TodayDomain.timeGreeting(nowMillis)
            val headerSubtitle = buildString {
                append(greeting)
                val tableName = timetable?.name?.takeIf { it.isNotBlank() }
                if (tableName != null) {
                    append(" · ")
                    append(tableName)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(bottom = spacing.dockClearance),
                verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
            ) {
                // 顶部期刊式问候与周次标题栏
                item(key = "header") {
                    NextEditorialHeader(
                        eyebrow = eyebrowDate,
                        title = "今日日程",
                        subtitle = headerSubtitle,
                        trailingActions = {
                            if (currentWeek != null) {
                                NextPillBadge(
                                    label = "第 $currentWeek 周",
                                    tone = NextTone.PRIMARY,
                                )
                            }
                            Surface(
                                onClick = {
                                    nowMillis = System.currentTimeMillis()
                                    refreshTick++
                                },
                                shape = shapes.chip,
                                color = colors.surface,
                                contentColor = colors.inkPrimary,
                                border = BorderStroke(1.dp, colors.hairlineBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    NextRefreshGlyph(
                                        tint = if (eventsLoading) colors.primary else colors.inkSecondary,
                                        size = 14.dp,
                                    )
                                    Text(
                                        text = if (eventsLoading) "刷新中" else "刷新",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (eventsLoading) colors.primary else colors.inkSecondary,
                                    )
                                }
                            }
                        },
                    )
                }

                // 快捷功能 Dock
                item(key = "quick_dock") {
                    QuickActionDock(
                        modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                        onOpenTimetable = {
                            openRoute(
                                route = TodayDomain.ROUTE_TIMETABLE,
                                unavailableMessage = "尚未安装周课表 UI 插件",
                            )
                        },
                        onOpenTodo = {
                            openRoute(
                                route = TodayDomain.ROUTE_TODO,
                                unavailableMessage = "尚未安装作业待办 UI 插件",
                            )
                        },
                        onOpenAi = {
                            openRoute(
                                route = TodayDomain.ROUTE_AI,
                                unavailableMessage = "尚未安装 AI 助手插件，可在插件市场中安装",
                            )
                        },
                        onImportTimetable = ::openImportTimetable,
                    )
                }

                // 课表主区块：缺失核心 / 骨架屏 / 无课表空态 / 正常 Hero + 时间线
                when {
                    timetableService == null -> {
                        item(key = "missing_timetable_core") {
                            NextEmptyState(
                                modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                eyebrow = "缺少核心服务",
                                title = "未安装课表核心插件",
                                description = "「今日」需要课表核心服务（hita.core.timetable）才能展示当前课程与时间线。请在插件市场安装并启用课表核心后重试。",
                                actionLabel = "重新检测",
                                onActionClick = { refreshTick++ },
                            )
                        }
                    }

                    !timetableObserved || (timetable != null && eventsLoading && !eventsLoadedOnce) -> {
                        item(key = "loading_skeleton") {
                            NextLoadingSkeleton(
                                modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                showHero = true,
                                cardCount = 3,
                                linesPerCard = 2,
                            )
                        }
                    }

                    timetable == null -> {
                        item(key = "no_timetable_empty") {
                            NextEmptyState(
                                modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                eyebrow = "开始使用",
                                icon = { NextCalendarGlyph(tint = colors.primary, size = 22.dp) },
                                title = "还没有导入课表",
                                description = "导入本学期教务课表或 ICS 文件后，今日首页将自动呈现正在进行与下一节课程的实时进度。",
                                actionLabel = "导入课表",
                                onActionClick = ::openImportTimetable,
                                secondaryActionLabel = "刷新",
                                onSecondaryActionClick = { refreshTick++ },
                            )
                        }
                    }

                    else -> {
                        if (!eventsError.isNullOrBlank()) {
                            item(key = "events_error") {
                                NextErrorBanner(
                                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                    title = "今日课程同步遇到问题",
                                    message = eventsError,
                                    onRetry = { refreshTick++ },
                                )
                            }
                        }

                        // 正在上课 / 下节课 / 今日结束 焦点 Hero 卡
                        item(key = "hero") {
                            TodayHeroSection(
                                hero = scheduleSummary.hero,
                                modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                onSelectCourse = { selectedCourse = it },
                                onOpenTimetable = {
                                    openRoute(
                                        route = TodayDomain.ROUTE_TIMETABLE,
                                        unavailableMessage = "尚未安装周课表 UI 插件",
                                    )
                                },
                            )
                        }

                        // 今日课程时间线
                        item(key = "timeline_header") {
                            NextSectionHeader(
                                modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                title = "今日课表",
                                countText = if (scheduleSummary.courses.isNotEmpty()) {
                                    "${scheduleSummary.courses.size} 节"
                                } else {
                                    null
                                },
                                subtitle = if (scheduleSummary.courses.isNotEmpty()) {
                                    "已完成 ${scheduleSummary.finishedCount} · 待上 ${scheduleSummary.upcomingCount + scheduleSummary.ongoingCount}"
                                } else {
                                    null
                                },
                                actionLabel = "完整周课表",
                                onActionClick = {
                                    openRoute(
                                        route = TodayDomain.ROUTE_TIMETABLE,
                                        unavailableMessage = "尚未安装周课表 UI 插件",
                                    )
                                },
                            )
                        }

                        if (scheduleSummary.courses.isEmpty()) {
                            item(key = "timeline_empty_day") {
                                NextCard(
                                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(shapes.chip)
                                                .background(colors.successTone.container)
                                                .border(1.dp, colors.successTone.border, shapes.chip),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            NextClockGlyph(tint = colors.successTone.content, size = 16.dp)
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = "今日暂无课程安排",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.inkPrimary,
                                            )
                                            Text(
                                                text = "可随时切换至周课表查看本周其余日程",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.inkSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            items(
                                items = scheduleSummary.courses,
                                key = { course ->
                                    val base = course.event.id.ifBlank { course.event.name }
                                    "$base-${course.event.from.time}-${course.event.fromNumber}"
                                },
                            ) { course ->
                                TodayCourseTimelineRow(
                                    course = course,
                                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                    onClick = { selectedCourse = course },
                                )
                            }
                        }
                    }
                }

                // 临近 DDL 聚合区块（TodoService 可选优雅降级）
                item(key = "ddl_header") {
                    NextSectionHeader(
                        modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                        title = "临近 DDL",
                        countText = if (todoService != null && deadlineSummary.totalUnfinishedCount > 0) {
                            "${deadlineSummary.totalUnfinishedCount} 项"
                        } else {
                            null
                        },
                        subtitle = when {
                            todoService == null -> "可选作业与实验聚合"
                            deadlineSummary.urgentOrOverdueCount > 0 ->
                                "${deadlineSummary.urgentOrOverdueCount} 项已逾期或 24 小时内截止"
                            else -> "Grader · GeniusTA"
                        },
                        actionLabel = if (todoService != null) "查看全部作业" else null,
                        onActionClick = if (todoService != null) {
                            {
                                openRoute(
                                    route = TodayDomain.ROUTE_TODO,
                                    unavailableMessage = "尚未安装作业待办 UI 插件",
                                )
                            }
                        } else {
                            null
                        },
                    )
                }

                item(key = "ddl_content") {
                    TodayDeadlineSection(
                        modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                        todoServiceAvailable = todoService != null,
                        anyAccountConnected = anyTodoLoggedIn,
                        summary = deadlineSummary,
                        togglingKeys = togglingTodoKeys,
                        onCompleteItem = ::markTodoCompleted,
                        onOpenTodoCenter = {
                            openRoute(
                                route = TodayDomain.ROUTE_TODO,
                                unavailableMessage = "尚未安装作业待办 UI 插件",
                            )
                        },
                    )
                }

                // 近期考试速览（仅在已安装并登录 EAS 且存在考表时渲染，否则静默隐藏）
                if (upcomingExams.isNotEmpty()) {
                    item(key = "exams_header") {
                        NextSectionHeader(
                            modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                            title = "近期考试",
                            countText = "${upcomingExams.size} 场",
                            actionLabel = "教务考表",
                            onActionClick = {
                                openRoute(
                                    route = TodayDomain.ROUTE_STUDY,
                                    unavailableMessage = "尚未安装学习与教务 UI 插件",
                                )
                            },
                        )
                    }
                    item(key = "exams_card") {
                        UpcomingExamsCard(
                            exams = upcomingExams,
                            modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                            onOpenStudy = {
                                openRoute(
                                    route = TodayDomain.ROUTE_STUDY,
                                    unavailableMessage = "尚未安装学习与教务 UI 插件",
                                )
                            },
                        )
                    }
                }

                // AI 助手快捷提问入口卡片
                item(key = "ai_quick_card") {
                    AiQuickEntryCard(
                        modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                        onPromptClick = { prompt ->
                            openRoute(
                                route = TodayDomain.ROUTE_AI,
                                arguments = Bundle().apply { putString("prompt", prompt) },
                                unavailableMessage = "尚未安装 AI 助手插件，可在插件市场中安装",
                            )
                        },
                        onOpenAi = {
                            openRoute(
                                route = TodayDomain.ROUTE_AI,
                                unavailableMessage = "尚未安装 AI 助手插件，可在插件市场中安装",
                            )
                        },
                    )
                }
            }
        }
    }

    // 课程详情底部抽屉
    selectedCourse?.let { course ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedCourse = null },
            sheetState = sheetState,
            shape = shapes.sheetTop,
            containerColor = colors.surfaceElevated,
            contentColor = colors.inkPrimary,
            dragHandle = null,
        ) {
            CourseDetailSheetContent(
                course = course,
                nowMillis = nowMillis,
                hasResourceSearch = hostUi != null,
                onDismiss = { selectedCourse = null },
                onOpenTimetable = {
                    selectedCourse = null
                    openRoute(
                        route = TodayDomain.ROUTE_TIMETABLE,
                        unavailableMessage = "尚未安装周课表 UI 插件",
                    )
                },
                onSearchCourseResource = {
                    val name = course.event.name
                    selectedCourse = null
                    runCatching {
                        hostUi?.openCourseResourceSearch(context, name, true)
                    }.onFailure {
                        showNotice("打开课程资料检索失败")
                    }
                },
            )
        }
    }
}

@Composable
private fun QuickActionDock(
    onOpenTimetable: () -> Unit,
    onOpenTodo: () -> Unit,
    onOpenAi: () -> Unit,
    onImportTimetable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = NextDesign.spacing
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
    ) {
        QuickActionTile(
            label = "周课表",
            tone = NextTone.PRIMARY,
            onClick = onOpenTimetable,
            modifier = Modifier.weight(1f),
        ) { tint -> NextCalendarGlyph(tint = tint, size = 18.dp) }

        QuickActionTile(
            label = "作业 DDL",
            tone = NextTone.WARNING,
            onClick = onOpenTodo,
            modifier = Modifier.weight(1f),
        ) { tint -> NextChecklistGlyph(tint = tint, size = 18.dp) }

        QuickActionTile(
            label = "AI 助手",
            tone = NextTone.SUCCESS,
            onClick = onOpenAi,
            modifier = Modifier.weight(1f),
        ) { tint -> NextSparkleGlyph(tint = tint, size = 18.dp) }

        QuickActionTile(
            label = "导入课表",
            tone = NextTone.NEUTRAL,
            onClick = onImportTimetable,
            modifier = Modifier.weight(1f),
        ) { tint -> NextImportGlyph(tint = tint, size = 18.dp) }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    tone: NextTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val toneColors = colors.toneFor(tone)

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = shapes.compactCard,
        color = colors.surface,
        contentColor = colors.inkPrimary,
        border = BorderStroke(1.dp, colors.hairlineBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(shapes.chip)
                    .background(toneColors.container)
                    .border(1.dp, toneColors.border, shapes.chip),
                contentAlignment = Alignment.Center,
            ) {
                icon(toneColors.content)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TodayHeroSection(
    hero: TodayHeroState,
    onSelectCourse: (TodayCourseItem) -> Unit,
    onOpenTimetable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing
    val typo = NextDesign.typography

    when (hero) {
        is TodayHeroState.Ongoing -> {
            val course = hero.course
            val percent = (course.progress * 100f).toInt().coerceIn(0, 100)
            val metaLine = buildCourseMetaLine(
                place = course.event.place,
                teacher = course.event.teacher,
                periodLabel = course.periodLabel,
            )
            NextHeroCard(
                modifier = modifier,
                eyebrow = "正在上课 · ${TodayDomain.formatRemainingInClass(hero.remainingMinutes)}",
                title = course.event.name,
                subtitle = metaLine,
                onClick = { onSelectCourse(course) },
                badge = {
                    NextPillBadge(
                        label = course.timeRangeLabel,
                        tone = NextTone.PRIMARY,
                        showDot = true,
                    )
                },
                bottomContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "课堂进度",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary,
                            )
                            Text(
                                text = "$percent% · 共 ${course.durationMinutes} 分钟",
                                style = typo.timeCode,
                                color = colors.primary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(shapes.pill)
                                .background(colors.primary.copy(alpha = 0.16f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(course.progress.coerceIn(0.03f, 1f))
                                    .height(6.dp)
                                    .clip(shapes.pill)
                                    .background(colors.primary),
                            )
                        }
                    }

                    hero.nextAfter?.let { next ->
                        HorizontalDivider(
                            modifier = Modifier.padding(top = 4.dp),
                            thickness = 1.dp,
                            color = colors.heroBorder,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "下节 · ${next.event.name}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(spacing.dp8))
                            Text(
                                text = buildString {
                                    append(next.startTimeLabel)
                                    next.event.place?.takeIf { it.isNotBlank() }?.let {
                                        append(" · ")
                                        append(it)
                                    }
                                },
                                style = typo.timeCode,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
            )
        }

        is TodayHeroState.Upcoming -> {
            val course = hero.course
            val metaLine = buildCourseMetaLine(
                place = course.event.place,
                teacher = course.event.teacher,
                periodLabel = null,
            )
            NextHeroCard(
                modifier = modifier,
                eyebrow = "下节课 · ${TodayDomain.formatCountdownUntilStart(hero.minutesUntilStart)}",
                title = course.event.name,
                subtitle = metaLine.ifBlank { "点击查看课程详情" },
                onClick = { onSelectCourse(course) },
                badge = {
                    NextPillBadge(
                        label = course.periodLabel ?: course.startTimeLabel,
                        tone = NextTone.WARNING,
                        showDot = true,
                    )
                },
                bottomContent = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NextPillBadge(
                            label = course.timeRangeLabel,
                            tone = NextTone.PRIMARY,
                        )
                        NextPillBadge(
                            label = "今日待上 ${hero.remainingCount} / ${hero.totalCount} 节",
                            tone = NextTone.NEUTRAL,
                        )
                    }
                },
            )
        }

        is TodayHeroState.AllFinished -> {
            NextHeroCard(
                modifier = modifier,
                eyebrow = "今日课程已全部结束",
                title = "辛苦了，今天已完成 ${hero.totalCount} 节课",
                subtitle = "最后一节「${hero.lastCourse.event.name}」已于 ${hero.lastCourse.endTimeLabel} 结束",
                onClick = onOpenTimetable,
                badge = {
                    NextPillBadge(
                        label = "全部完成",
                        tone = NextTone.SUCCESS,
                        showDot = true,
                    )
                },
            )
        }

        TodayHeroState.NoClassesToday -> {
            NextHeroCard(
                modifier = modifier,
                eyebrow = "今日无课",
                title = "今天没有排课，节奏自由",
                subtitle = "适合整理课堂笔记、推进临近 DDL，或去图书馆沉浸自习",
                onClick = onOpenTimetable,
                badge = {
                    NextPillBadge(
                        label = "轻松日程",
                        tone = NextTone.SUCCESS,
                    )
                },
            )
        }
    }
}

@Composable
private fun TodayCourseTimelineRow(
    course: TodayCourseItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing
    val typo = NextDesign.typography
    val swatch = NextDesign.courseSwatch(course.colorKey)
    val isFinished = course.status == TodayCourseStatus.FINISHED
    val isOngoing = course.status == TodayCourseStatus.ONGOING
    val rowAlpha = if (isFinished) 0.68f else 1f
    val compactPeriod = TodayDomain.formatCompactPeriodRange(course.periodRange)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(rowAlpha),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧等宽时间轴列
        Column(
            modifier = Modifier.width(54.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = course.startTimeLabel,
                style = typo.timeCode.copy(
                    fontWeight = if (isOngoing) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (isOngoing) colors.primary else colors.inkPrimary,
                maxLines = 1,
            )
            Text(
                text = course.endTimeLabel,
                style = typo.timeCode,
                color = colors.inkMuted,
                maxLines = 1,
            )
            if (!compactPeriod.isNullOrBlank()) {
                Text(
                    text = compactPeriod,
                    style = typo.badgeLabel,
                    color = colors.inkMuted,
                    maxLines = 1,
                )
            }
        }

        // 右侧带课程色条的 1dp 细边卡片
        NextCard(
            modifier = Modifier.weight(1f),
            onClick = onClick,
            shape = shapes.compactCard,
            borderColor = if (isOngoing) swatch.accentBar.copy(alpha = 0.55f) else colors.hairlineBorder,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(42.dp)
                        .clip(shapes.pill)
                        .background(swatch.accentBar),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = course.event.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(spacing.dp8))
                        when (course.status) {
                            TodayCourseStatus.ONGOING -> NextPillBadge(
                                label = "进行中",
                                tone = NextTone.PRIMARY,
                                showDot = true,
                            )
                            TodayCourseStatus.UPCOMING -> {
                                if (course.event.type == com.stupidtree.hitax.data.model.timetable.EventItem.TYPE.EXAM) {
                                    NextPillBadge(label = "考试", tone = NextTone.DANGER)
                                } else {
                                    NextPillBadge(
                                        label = "待上",
                                        containerColor = swatch.container,
                                        contentColor = swatch.content,
                                        borderColor = swatch.border,
                                    )
                                }
                            }
                            TodayCourseStatus.FINISHED -> NextPillBadge(
                                label = "已结束",
                                tone = NextTone.NEUTRAL,
                            )
                        }
                    }

                    val details = buildCourseMetaLine(
                        place = course.event.place,
                        teacher = course.event.teacher,
                        periodLabel = null,
                    )
                    Text(
                        text = details.ifBlank { "${course.durationMinutes} 分钟 · 点击查看详情" },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayDeadlineSection(
    todoServiceAvailable: Boolean,
    anyAccountConnected: Boolean,
    summary: TodayDeadlineSummary,
    togglingKeys: Set<String>,
    onCompleteItem: (TodoItem) -> Unit,
    onOpenTodoCenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing
    val typo = NextDesign.typography

    if (!todoServiceAvailable) {
        NextCard(
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(shapes.chip)
                        .background(colors.neutralTone.container)
                        .border(1.dp, colors.neutralTone.border, shapes.chip),
                    contentAlignment = Alignment.Center,
                ) {
                    NextChecklistGlyph(tint = colors.neutralTone.content, size = 16.dp)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "未安装待办核心插件",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                    )
                    Text(
                        text = "安装 hita.core.todo 后，可在此聚合 Grader 与 GeniusTA 临近作业截止提醒。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                }
            }
        }
        return
    }

    if (summary.previewItems.isEmpty()) {
        NextCard(
            modifier = modifier,
            onClick = onOpenTodoCenter,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(shapes.chip)
                        .background(
                            if (anyAccountConnected) colors.successTone.container else colors.primaryTone.container
                        )
                        .border(
                            1.dp,
                            if (anyAccountConnected) colors.successTone.border else colors.primaryTone.border,
                            shapes.chip,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    NextChecklistGlyph(
                        tint = if (anyAccountConnected) colors.successTone.content else colors.primaryTone.content,
                        size = 16.dp,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (anyAccountConnected) "当前没有未完成的 DDL" else "连接 Grader / GeniusTA",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                    )
                    Text(
                        text = if (anyAccountConnected) {
                            "所有已同步作业与实验均已完成，轻触前往作业中心刷新"
                        } else {
                            "前往作业中心绑定账号，首页将自动提醒 24 小时内临近截止任务"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                }
            }
        }
        return
    }

    NextCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        summary.previewItems.forEachIndexed { index, entry ->
            val itemKey = "${entry.item.source.name}/${entry.item.id}"
            val busy = itemKey in togglingKeys
            val showDot = entry.urgency == NextUrgencyLevel.OVERDUE ||
                entry.urgency == NextUrgencyLevel.URGENT_24H

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = entry.item.completed,
                    onCheckedChange = { checked ->
                        if (checked) onCompleteItem(entry.item)
                    },
                    enabled = !busy,
                    colors = CheckboxDefaults.colors(
                        checkedColor = colors.primary,
                        uncheckedColor = colors.outlineStrong,
                    ),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = entry.item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(spacing.dp8))
                        NextPillBadge(
                            label = entry.urgency.badgeLabel,
                            tone = entry.urgency.tone,
                            showDot = showDot,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = TodayDomain.todoSourceLabel(entry.item.source),
                            style = typo.badgeLabel,
                            color = colors.primary,
                        )
                        val courseTitle = entry.item.courseTitle.takeIf { it.isNotBlank() }
                        if (courseTitle != null) {
                            Text(
                                text = "· $courseTitle",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                    }

                    Text(
                        text = "${entry.relativeDueLabel} · ${entry.formattedDueLabel}",
                        style = typo.timeCode,
                        color = if (showDot) colors.dangerTone.content else colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (index < summary.previewItems.lastIndex) {
                HorizontalDivider(thickness = 1.dp, color = colors.divider)
            }
        }
    }
}

@Composable
private fun UpcomingExamsCard(
    exams: List<TodayExamPreview>,
    onOpenStudy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val typo = NextDesign.typography

    NextCard(
        modifier = modifier,
        onClick = onOpenStudy,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        exams.forEachIndexed { index, preview ->
            val tone = when {
                preview.daysUntil != null && preview.daysUntil <= 1 -> NextTone.DANGER
                preview.daysUntil != null && preview.daysUntil <= 7 -> NextTone.WARNING
                else -> NextTone.PRIMARY
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = preview.exam.courseName?.takeIf { it.isNotBlank() } ?: "未命名考试",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        preview.exam.examDate?.takeIf { it.isNotBlank() },
                        preview.exam.examTime?.takeIf { it.isNotBlank() },
                        preview.exam.examLocation?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = typo.timeCode,
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(spacing.dp8))
                NextPillBadge(
                    label = preview.countdownLabel,
                    tone = tone,
                    showDot = preview.daysUntil != null && preview.daysUntil <= 1,
                )
            }
            if (index < exams.lastIndex) {
                HorizontalDivider(thickness = 1.dp, color = colors.divider)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiQuickEntryCard(
    onPromptClick: (String) -> Unit,
    onOpenAi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing

    NextCard(
        modifier = modifier,
        onClick = onOpenAi,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.dp12),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(shapes.chip)
                    .background(colors.primaryTone.container)
                    .border(1.dp, colors.primaryTone.border, shapes.chip),
                contentAlignment = Alignment.Center,
            ) {
                NextSparkleGlyph(tint = colors.primaryTone.content, size = 18.dp)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "AI 校园助手",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary,
                )
                Text(
                    text = "点选高频问题，直接唤起对话助手",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
            }
            NextPillBadge(
                label = "快捷提问",
                tone = NextTone.PRIMARY,
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TodayDomain.AI_PRESET_PROMPTS.forEach { prompt ->
                Surface(
                    onClick = { onPromptClick(prompt) },
                    shape = shapes.pill,
                    color = colors.surfaceSubtle,
                    contentColor = colors.inkPrimary,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseDetailSheetContent(
    course: TodayCourseItem,
    nowMillis: Long,
    hasResourceSearch: Boolean,
    onDismiss: () -> Unit,
    onOpenTimetable: () -> Unit,
    onSearchCourseResource: () -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing
    val swatch = NextDesign.courseSwatch(course.colorKey)

    val statusText = when (course.status) {
        TodayCourseStatus.ONGOING -> {
            val rem = TodayDomain.computeRemainingMinutes(course.event.to.time, nowMillis)
            val pct = (course.progress * 100f).toInt().coerceIn(0, 100)
            "正在上课 · $pct% · ${TodayDomain.formatRemainingInClass(rem)}"
        }
        TodayCourseStatus.UPCOMING -> {
            val wait = TodayDomain.computeRemainingMinutes(course.event.from.time, nowMillis)
            TodayDomain.formatCountdownUntilStart(wait)
        }
        TodayCourseStatus.FINISHED -> "今日该节课程已结束"
    }

    val statusTone = when (course.status) {
        TodayCourseStatus.ONGOING -> NextTone.PRIMARY
        TodayCourseStatus.UPCOMING -> NextTone.WARNING
        TodayCourseStatus.FINISHED -> NextTone.NEUTRAL
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = spacing.dp24),
        verticalArrangement = Arrangement.spacedBy(spacing.dp16),
    ) {
        NextBottomSheetHeader(
            title = course.event.name,
            subtitle = "${course.timeRangeLabel} · ${course.durationMinutes} 分钟",
            accentColor = swatch.accentBar,
            badge = {
                NextPillBadge(
                    label = TodayDomain.eventTypeLabel(course.event.type),
                    tone = statusTone,
                    showDot = course.status == TodayCourseStatus.ONGOING,
                )
            },
            onDismiss = onDismiss,
            showHandle = true,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.dp20),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CourseDetailRow(label = "当前状态", value = statusText, tabular = true)
            CourseDetailRow(
                label = "节次范围",
                value = course.periodLabel ?: "按时间段排课",
                tabular = true,
            )
            CourseDetailRow(
                label = "上课地点",
                value = course.event.place?.takeIf { it.isNotBlank() } ?: "未标注地点",
            )
            CourseDetailRow(
                label = "授课教师",
                value = course.event.teacher?.takeIf { it.isNotBlank() } ?: "未标注教师",
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.dp20, vertical = spacing.dp4),
            horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            Button(
                onClick = onOpenTimetable,
                modifier = Modifier.weight(1f),
                shape = shapes.chip,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(
                    text = "查看周课表",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (hasResourceSearch) {
                OutlinedButton(
                    onClick = onSearchCourseResource,
                    modifier = Modifier.weight(1f),
                    shape = shapes.chip,
                    border = BorderStroke(1.dp, colors.outlineStrong),
                ) {
                    Text(
                        text = "查课程资料",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseDetailRow(
    label: String,
    value: String,
    tabular: Boolean = false,
) {
    val colors = NextDesign.colors
    val baseStyle = MaterialTheme.typography.bodyMedium
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkMuted,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = value,
            style = if (tabular) baseStyle.tabularNums() else baseStyle,
            color = colors.inkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun buildCourseMetaLine(
    place: String?,
    teacher: String?,
    periodLabel: String?,
): String = listOfNotNull(
    place?.takeIf { it.isNotBlank() },
    teacher?.takeIf { it.isNotBlank() },
    periodLabel?.takeIf { it.isNotBlank() },
).joinToString(" · ")

/**
 * 安全的 LiveData 观察器：自动在 [DisposableEffect.onDispose] 解绑，
 * 同时区分「尚未收到首次数据」与「已收到空值」，避免骨架屏误判。
 */
@Composable
private fun <T> LiveData<T>?.observeNullableStateWithLoaded(): Pair<T?, Boolean> {
    var value by remember(this) { mutableStateOf<T?>(this?.value) }
    var loaded by remember(this) { mutableStateOf(this == null || this.value != null) }

    DisposableEffect(this) {
        if (this@observeNullableStateWithLoaded == null) {
            return@DisposableEffect onDispose {}
        }
        val observer = Observer<T> { emitted ->
            value = emitted
            loaded = true
        }
        observeForever(observer)
        onDispose {
            removeObserver(observer)
        }
    }
    return value to loaded
}
