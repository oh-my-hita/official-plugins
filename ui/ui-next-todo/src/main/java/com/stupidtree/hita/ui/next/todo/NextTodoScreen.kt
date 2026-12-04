package com.stupidtree.hita.ui.next.todo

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stupidtree.hita.api.HostUiService
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.ResourceDataService
import com.stupidtree.hita.api.TodoAccountState
import com.stupidtree.hita.api.TodoError
import com.stupidtree.hita.api.TodoLoginState
import com.stupidtree.hita.api.TodoService
import com.stupidtree.hita.api.TodoSource
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEditorialHeader
import com.stupidtree.hita.ui.next.design.NextEmptyState
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextFilterChipRow
import com.stupidtree.hita.ui.next.design.NextHeroCard
import com.stupidtree.hita.ui.next.design.NextKpiStatTile
import com.stupidtree.hita.ui.next.design.NextLoadingSkeleton
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSectionHeader
import com.stupidtree.hita.ui.next.design.NextSegmentedTabs
import com.stupidtree.hita.ui.next.design.NextTone
import com.stupidtree.hita.ui.next.design.tabularNums
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * OH-MY-HITA Next「作业与实验聚合」主界面。
 *
 * 视觉与交互层级：
 * 1. Editorial 顶栏 + 一键刷新 / 新建个人待办 / 关闭操作；
 * 2. 折叠式双源账号状态胶囊条（Grader / GeniusTA），未登录时默认展开登录引导；
 * 3. Hero 紧急焦点卡 + 2x2 KPI 等宽数字统计面板（待完成 / 48h 内紧急 / 已逾期 / 已完成）；
 * 4. 来源 × 状态 × 分组方式（按紧急度 / 按课程）多维筛选控制条；
 * 5. 紧迫度或课程分组列表，点击卡片弹出详情抽屉并可选联动课程资料检索。
 */
@Composable
internal fun NextTodoScreen(
    host: PluginUiHost,
    todoService: TodoService,
    resourceService: ResourceDataService?,
    hostUiService: HostUiService?,
) {
    val context = LocalContext.current
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    val graderLive = remember(todoService) { todoService.state(TodoSource.GRADER) }
    val geniusLive = remember(todoService) { todoService.state(TodoSource.GENIUS_TA) }
    val remoteItemsLive = remember(todoService) { todoService.items() }

    val graderState by graderLive.observeAsState(TodoAccountState(TodoSource.GRADER))
    val geniusState by geniusLive.observeAsState(TodoAccountState(TodoSource.GENIUS_TA))
    val remoteItems by remoteItemsLive.observeAsState(emptyList())

    val localStore = remember(context) { LocalTodoStore(context) }
    var localEntries by remember(localStore) { mutableStateOf(localStore.load()) }

    val allEntries = remember(remoteItems, localEntries) {
        remoteItems.map { it.toNextTodoEntry() } + localEntries
    }

    // 每分钟温和刷新一次当前时间，确保倒计时徽标实时准确
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val bothLoggedOut = graderState.loginState == TodoLoginState.LOGGED_OUT &&
        geniusState.loginState == TodoLoginState.LOGGED_OUT
    var accountsExpanded by remember { mutableStateOf(bothLoggedOut) }
    var userToggledAccounts by remember { mutableStateOf(false) }
    LaunchedEffect(bothLoggedOut) {
        if (!userToggledAccounts) {
            accountsExpanded = bothLoggedOut
        }
    }

    var sourceFilter by remember { mutableStateOf(NextTodoSourceFilter.ALL) }
    var statusFilter by remember { mutableStateOf(NextTodoStatusFilter.PENDING) }
    var groupMode by remember { mutableStateOf(NextTodoGroupMode.BY_URGENCY) }
    var doneSectionExpanded by remember { mutableStateOf(false) }

    var activeLogin by remember { mutableStateOf<TodoSource?>(null) }
    var showGraderWeb by remember { mutableStateOf(false) }
    var showNewLocalSheet by remember { mutableStateOf(false) }
    var selectedEntryUid by remember { mutableStateOf<String?>(null) }

    var busySource by remember { mutableStateOf<TodoSource?>(null) }
    var refreshingAll by remember { mutableStateOf(false) }
    var togglingUids by remember { mutableStateOf(setOf<String>()) }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dueDateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    fun stateOf(source: TodoSource): TodoAccountState =
        if (source == TodoSource.GRADER) graderState else geniusState

    fun notify(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun refreshSource(source: TodoSource) {
        if (busySource != null || refreshingAll) return
        scope.launch {
            busySource = source
            val ok = try {
                when (source) {
                    TodoSource.GRADER -> todoService.fetchGraderAssignments()
                    TodoSource.GENIUS_TA -> todoService.importGeniusTaAssignments()
                }
            } finally {
                busySource = null
            }
            nowMillis = System.currentTimeMillis()
            val label = NextTodoPlanner.sourceLabel(source)
            notify(
                if (ok) "$label 已同步最新作业"
                else "$label 同步失败：请检查登录态或网络连接"
            )
        }
    }

    fun refreshAll() {
        if (busySource != null || refreshingAll) return
        scope.launch {
            refreshingAll = true
            try {
                val activeSources = TodoSource.entries.filter {
                    stateOf(it).loginState != TodoLoginState.LOGGED_OUT
                }
                if (activeSources.isEmpty()) {
                    accountsExpanded = true
                    notify("尚未连接 Grader 或 GeniusTA，请先在账号面板登录")
                    return@launch
                }
                var succeeded = 0
                for (source in activeSources) {
                    val ok = when (source) {
                        TodoSource.GRADER -> todoService.fetchGraderAssignments()
                        TodoSource.GENIUS_TA -> todoService.importGeniusTaAssignments()
                    }
                    if (ok) succeeded++
                }
                nowMillis = System.currentTimeMillis()
                notify(
                    when {
                        succeeded == activeSources.size -> "已同步 ${activeSources.size} 个作业平台"
                        succeeded == 0 -> "同步失败，请检查账号会话或网络状态"
                        else -> "部分平台同步失败，请查看上方状态"
                    }
                )
            } finally {
                refreshingAll = false
            }
        }
    }

    fun logoutSource(source: TodoSource) {
        if (busySource != null || refreshingAll) return
        scope.launch {
            busySource = source
            val ok = try {
                todoService.logout(source)
            } finally {
                busySource = null
            }
            val label = NextTodoPlanner.sourceLabel(source)
            notify(if (ok) "已退出 $label" else "退出 $label 失败")
        }
    }

    fun toggleEntry(entry: NextTodoEntry, completed: Boolean) {
        if (entry.origin == NextTodoOrigin.LOCAL) {
            localEntries = localStore.setCompleted(entry.rawId, completed)
            return
        }
        val source = entry.origin.toTodoSourceOrNull() ?: return
        if (entry.uid in togglingUids) return
        togglingUids = togglingUids + entry.uid
        scope.launch {
            val ok = try {
                todoService.setCompleted(source, entry.rawId, completed)
            } finally {
                togglingUids = togglingUids - entry.uid
            }
            if (!ok) {
                notify("更新失败：平台未登录、条目不存在或远端状态已锁定")
            }
        }
    }

    val summary = remember(allEntries, nowMillis) {
        NextTodoPlanner.summarize(allEntries, nowMillis)
    }
    val sourceCounts = remember(allEntries) {
        NextTodoPlanner.sourceCounts(allEntries)
    }
    val statusCounts = remember(allEntries, sourceFilter) {
        NextTodoPlanner.statusCounts(allEntries, sourceFilter)
    }
    val filteredEntries = remember(allEntries, sourceFilter, statusFilter) {
        NextTodoPlanner.filter(allEntries, sourceFilter, statusFilter)
    }
    val sections = remember(filteredEntries, groupMode, nowMillis) {
        when (groupMode) {
            NextTodoGroupMode.BY_URGENCY -> NextTodoPlanner.groupByUrgency(filteredEntries, nowMillis)
            NextTodoGroupMode.BY_COURSE -> NextTodoPlanner.groupByCourse(filteredEntries, nowMillis)
        }
    }
    val suggestedCourses = remember(allEntries) {
        NextTodoPlanner.distinctCourses(allEntries)
    }
    val selectedEntry = remember(selectedEntryUid, allEntries) {
        selectedEntryUid?.let { uid -> allEntries.firstOrNull { it.uid == uid } }
    }

    val anySyncing = refreshingAll || busySource != null || graderState.syncing || geniusState.syncing
    val errorSummary = remember(graderState.error, geniusState.error) {
        buildList {
            NextTodoPlanner.errorMessage(graderState.error)?.let { add("Grader：$it") }
            NextTodoPlanner.errorMessage(geniusState.error)?.let { add("GeniusTA：$it") }
        }.joinToString("；")
    }

    Scaffold(
        containerColor = colors.canvas,
        contentColor = colors.inkPrimary,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            NextEditorialHeader(
                eyebrow = "OH-MY-HITA NEXT · 作业聚合",
                title = "作业与实验",
                subtitle = "${summary.pendingCount} 项待完成 · 共 ${summary.totalCount} 项",
                trailingActions = {
                    HeaderActionPill(
                        label = if (anySyncing) "同步中" else "刷新",
                        tone = NextTone.PRIMARY,
                        enabled = !anySyncing,
                        onClick = { refreshAll() },
                    )
                    HeaderActionPill(
                        label = "+ 待办",
                        tone = NextTone.SUCCESS,
                        enabled = true,
                        onClick = { showNewLocalSheet = true },
                    )
                    TextButton(
                        onClick = { host.close() },
                        contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                    ) {
                        Text(
                            text = "关闭",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkSecondary,
                        )
                    }
                },
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = spacing.dockClearance),
                verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
            ) {
                // 1. 折叠式双源账号状态胶囊条
                item(key = "platform-sync-bar") {
                    PlatformSyncStrip(
                        modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                        grader = graderState,
                        genius = geniusState,
                        expanded = accountsExpanded,
                        busySource = busySource,
                        refreshingAll = refreshingAll,
                        onToggleExpand = {
                            userToggledAccounts = true
                            accountsExpanded = !accountsExpanded
                        },
                        onLogin = { source ->
                            activeLogin = source
                            showGraderWeb = source == TodoSource.GRADER
                        },
                        onRefresh = { refreshSource(it) },
                        onLogout = { logoutSource(it) },
                    )
                }

                // 2. 非阻塞同步异常横幅（保留本地缓存列表）
                if (errorSummary.isNotBlank()) {
                    item(key = "sync-error-banner") {
                        NextErrorBanner(
                            modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                            title = "平台同步出现异常",
                            message = errorSummary,
                            tone = NextTone.WARNING,
                            retryLabel = "重试",
                            onRetry = { refreshAll() },
                        )
                    }
                }

                // 3. Hero 紧急焦点卡 + 2x2 KPI 统计条
                item(key = "summary-kpi-hero") {
                    TodoSummarySection(
                        modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                        summary = summary,
                        nowMillis = nowMillis,
                        dueDateFormat = dueDateFormat,
                        onOpenNextDue = { entry -> selectedEntryUid = entry.uid },
                        onCreateLocal = { showNewLocalSheet = true },
                    )
                }

                // 4. 多维筛选与分组控制区
                item(key = "filter-controls") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.pageHorizontal),
                        verticalArrangement = Arrangement.spacedBy(spacing.dp8),
                    ) {
                        NextFilterChipRow(
                            items = NextTodoSourceFilter.entries,
                            selectedItem = sourceFilter,
                            labelMapper = { it.label },
                            countMapper = { filter ->
                                val count = sourceCounts[filter] ?: 0
                                if (count > 0 || filter == NextTodoSourceFilter.ALL) "$count" else null
                            },
                            onSelect = { sourceFilter = it },
                        )
                        NextFilterChipRow(
                            items = NextTodoStatusFilter.entries,
                            selectedItem = statusFilter,
                            labelMapper = { it.label },
                            countMapper = { status ->
                                val count = statusCounts[status] ?: 0
                                "$count"
                            },
                            onSelect = { statusFilter = it },
                        )
                        NextSegmentedTabs(
                            items = NextTodoGroupMode.entries.map { it.label },
                            selectedIndex = NextTodoGroupMode.entries.indexOf(groupMode),
                            onSelect = { index ->
                                groupMode = NextTodoGroupMode.entries.getOrElse(index) {
                                    NextTodoGroupMode.BY_URGENCY
                                }
                            },
                        )
                    }
                }

                // 5. 列表主体（骨架屏 / 空状态 / 分组卡片）
                when {
                    anySyncing && allEntries.isEmpty() -> {
                        item(key = "loading-skeleton") {
                            NextLoadingSkeleton(
                                modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                showHero = false,
                                cardCount = 3,
                                linesPerCard = 2,
                            )
                        }
                    }

                    allEntries.isEmpty() -> {
                        item(key = "empty-all") {
                            NextEmptyState(
                                modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                eyebrow = if (bothLoggedOut) "尚未连接作业平台" else "暂无作业记录",
                                title = if (bothLoggedOut) "连接 Grader 或 GeniusTA 开始聚合" else "当前暂无作业与实验",
                                description = if (bothLoggedOut) {
                                    "连接学校 Grader 与 GeniusTA 后将自动按紧急度归类 DDL；你也可以直接创建个人本地待办。"
                                } else {
                                    "点击上方「刷新」拉取最新作业，或新建一条个人待办记录学习计划。"
                                },
                                actionLabel = if (bothLoggedOut) "连接 Grader" else "立即刷新",
                                onActionClick = {
                                    if (bothLoggedOut) {
                                        activeLogin = TodoSource.GRADER
                                        showGraderWeb = true
                                    } else {
                                        refreshAll()
                                    }
                                },
                                secondaryActionLabel = "新建个人待办",
                                onSecondaryActionClick = { showNewLocalSheet = true },
                            )
                        }
                    }

                    sections.isEmpty() -> {
                        item(key = "empty-filtered") {
                            val isPendingClear = statusFilter == NextTodoStatusFilter.PENDING &&
                                summary.pendingCount == 0 &&
                                sourceFilter == NextTodoSourceFilter.ALL
                            NextEmptyState(
                                modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                eyebrow = if (isPendingClear) "全部清零" else "筛选结果为空",
                                title = if (isPendingClear) "当前所有待办均已完成" else "当前筛选条件下没有条目",
                                description = if (isPendingClear) {
                                    "干得漂亮！你可以切换到「已完成」回顾记录，或新建个人待办规划下一步。"
                                } else {
                                    "尝试切换来源或完成状态筛选，即可查看其余作业与实验。"
                                },
                                actionLabel = if (isPendingClear) "查看已完成" else "重置筛选",
                                onActionClick = {
                                    if (isPendingClear) {
                                        statusFilter = NextTodoStatusFilter.COMPLETED
                                    } else {
                                        sourceFilter = NextTodoSourceFilter.ALL
                                        statusFilter = NextTodoStatusFilter.ALL
                                    }
                                },
                                secondaryActionLabel = "新建个人待办",
                                onSecondaryActionClick = { showNewLocalSheet = true },
                            )
                        }
                    }

                    else -> {
                        sections.forEach { section ->
                            val isCollapsed = section.collapsible &&
                                statusFilter == NextTodoStatusFilter.ALL &&
                                !doneSectionExpanded

                            item(key = "header_${section.key}") {
                                NextSectionHeader(
                                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                    title = section.title,
                                    subtitle = section.subtitle,
                                    countText = "${section.items.size}",
                                    actionLabel = if (section.collapsible && statusFilter == NextTodoStatusFilter.ALL) {
                                        if (doneSectionExpanded) "收起" else "展开"
                                    } else {
                                        null
                                    },
                                    onActionClick = if (section.collapsible && statusFilter == NextTodoStatusFilter.ALL) {
                                        { doneSectionExpanded = !doneSectionExpanded }
                                    } else {
                                        null
                                    },
                                )
                            }

                            if (!isCollapsed) {
                                items(
                                    items = section.items,
                                    key = { "${section.key}/${it.uid}" },
                                ) { entry ->
                                    TodoEntryCard(
                                        modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                                        entry = entry,
                                        nowMillis = nowMillis,
                                        busy = entry.uid in togglingUids,
                                        dueDateFormat = dueDateFormat,
                                        onToggle = { checked -> toggleEntry(entry, checked) },
                                        onClick = { selectedEntryUid = entry.uid },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 详情底部抽屉（支持课程资料可选联动）
    selectedEntry?.let { entry ->
        NextTodoDetailSheet(
            entry = entry,
            nowMillis = nowMillis,
            busy = entry.uid in togglingUids,
            resourceService = resourceService,
            hostUiService = hostUiService,
            onDismiss = { selectedEntryUid = null },
            onToggleCompleted = { checked -> toggleEntry(entry, checked) },
            onDeleteLocal = if (entry.origin == NextTodoOrigin.LOCAL) {
                {
                    localEntries = localStore.delete(entry.rawId)
                    selectedEntryUid = null
                    notify("已删除个人待办")
                }
            } else {
                null
            },
        )
    }

    // 新建个人待办抽屉
    if (showNewLocalSheet) {
        NewLocalTodoSheet(
            suggestedCourses = suggestedCourses,
            onDismiss = { showNewLocalSheet = false },
            onCreate = { title, course, note, dueAt ->
                localEntries = localStore.add(
                    title = title,
                    courseTitle = course,
                    note = note,
                    dueAt = dueAt,
                )
                showNewLocalSheet = false
                if (statusFilter == NextTodoStatusFilter.COMPLETED) {
                    statusFilter = NextTodoStatusFilter.PENDING
                }
                if (sourceFilter != NextTodoSourceFilter.ALL && sourceFilter != NextTodoSourceFilter.LOCAL) {
                    sourceFilter = NextTodoSourceFilter.ALL
                }
                nowMillis = System.currentTimeMillis()
                notify("已添加个人待办「$title」")
            },
        )
    }

    // 平台认证弹窗（Grader WebView / Cookie & GeniusTA 账号密码）
    activeLogin?.let { source ->
        val dismiss = {
            activeLogin = null
            showGraderWeb = false
        }
        when (source) {
            TodoSource.GRADER -> if (showGraderWeb) {
                NextGraderWebLoginDialog(
                    service = todoService,
                    onDismiss = dismiss,
                    onSwitchToCookie = { showGraderWeb = false },
                    onSuccess = {
                        activeLogin = null
                        showGraderWeb = false
                        notify("Grader 会话已连接，正在同步作业")
                    },
                )
            } else {
                NextGraderCookieDialog(
                    service = todoService,
                    onDismiss = dismiss,
                    onOpenWebLogin = { showGraderWeb = true },
                    onSuccess = {
                        activeLogin = null
                        notify("Grader 会话已连接，正在同步作业")
                    },
                )
            }

            TodoSource.GENIUS_TA -> NextGeniusTaLoginDialog(
                service = todoService,
                onDismiss = dismiss,
                onSuccess = {
                    activeLogin = null
                    notify("GeniusTA 登录成功，正在同步作业")
                },
            )
        }
    }
}

@Composable
private fun HeaderActionPill(
    label: String,
    tone: NextTone,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val toneColors = NextDesign.colors.toneFor(tone)
    val shapes = NextDesign.shapes
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shapes.pill,
        color = toneColors.container,
        contentColor = toneColors.content,
        border = BorderStroke(1.dp, toneColors.border),
    ) {
        Text(
            text = label,
            style = NextDesign.typography.badgeLabel,
            color = if (enabled) toneColors.content else NextDesign.colors.inkMuted,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun PlatformSyncStrip(
    grader: TodoAccountState,
    genius: TodoAccountState,
    expanded: Boolean,
    busySource: TodoSource?,
    refreshingAll: Boolean,
    onToggleExpand: () -> Unit,
    onLogin: (TodoSource) -> Unit,
    onRefresh: (TodoSource) -> Unit,
    onLogout: (TodoSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.dp8),
    ) {
        // 紧凑双源状态胶囊行
        Surface(
            onClick = onToggleExpand,
            modifier = Modifier.fillMaxWidth(),
            shape = shapes.compactCard,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.dp12, vertical = spacing.dp12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                NextPillBadge(
                    label = buildPlatformPillLabel("Grader", grader),
                    tone = NextTodoPlanner.loginStateTone(grader.loginState),
                    showDot = true,
                )
                NextPillBadge(
                    label = buildPlatformPillLabel("GeniusTA", genius),
                    tone = NextTodoPlanner.loginStateTone(genius.loginState),
                    showDot = true,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (expanded) "收起 ▴" else "账号 ▾",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                    maxLines = 1,
                )
            }
        }

        // 展开后的双源账号连接卡片
        if (expanded) {
            PlatformAccountCard(
                state = grader,
                busy = busySource == TodoSource.GRADER || refreshingAll,
                onLogin = { onLogin(TodoSource.GRADER) },
                onRefresh = { onRefresh(TodoSource.GRADER) },
                onLogout = { onLogout(TodoSource.GRADER) },
            )
            PlatformAccountCard(
                state = genius,
                busy = busySource == TodoSource.GENIUS_TA || refreshingAll,
                onLogin = { onLogin(TodoSource.GENIUS_TA) },
                onRefresh = { onRefresh(TodoSource.GENIUS_TA) },
                onLogout = { onLogout(TodoSource.GENIUS_TA) },
            )
        }
    }
}

private fun buildPlatformPillLabel(name: String, state: TodoAccountState): String = when {
    state.syncing -> "$name 同步中"
    state.loginState == TodoLoginState.ACTIVE -> "$name · ${state.itemCount}"
    state.loginState == TodoLoginState.EXPIRED -> "$name 过期"
    else -> "$name 未连接"
}

@Composable
private fun PlatformAccountCard(
    state: TodoAccountState,
    busy: Boolean,
    onLogin: () -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes
    val sourceName = NextTodoPlanner.sourceLabel(state.source)

    NextCard(
        shape = shapes.compactCard,
        containerColor = colors.surface,
        contentPadding = PaddingValues(spacing.dp16),
        verticalArrangement = Arrangement.spacedBy(spacing.dp8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
        ) {
            Text(
                text = sourceName,
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary,
            )
            NextPillBadge(
                label = NextTodoPlanner.loginStateLabel(state.loginState),
                tone = NextTodoPlanner.loginStateTone(state.loginState),
                showDot = true,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (state.syncing) "同步中…" else "${state.itemCount} 条缓存",
                style = NextDesign.typography.timeCode,
                color = if (state.syncing) colors.primary else colors.inkMuted,
            )
        }

        val accountText = state.accountName?.takeIf { it.isNotBlank() }
            ?: state.accountId?.takeIf { it.isNotBlank() }
            ?: "未绑定账号"
        Text(
            text = "当前账号：$accountText",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (state.source == TodoSource.GRADER && state.loginState != TodoLoginState.ACTIVE) {
            Text(
                text = "支持应用内 CAS 网页登录，或粘贴 Cookie 兜底连接。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
            )
        }

        NextTodoPlanner.errorMessage(state.error)?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = colors.dangerTone.content,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
        ) {
            when (state.loginState) {
                TodoLoginState.LOGGED_OUT -> {
                    Button(
                        onClick = onLogin,
                        enabled = !busy,
                        shape = shapes.chip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text(if (state.source == TodoSource.GRADER) "网页登录" else "账号密码登录")
                    }
                }

                TodoLoginState.EXPIRED -> {
                    Button(
                        onClick = onLogin,
                        enabled = !busy,
                        shape = shapes.chip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text(if (state.source == TodoSource.GRADER) "重新网页登录" else "重新登录")
                    }
                    TextButton(onClick = onLogout, enabled = !busy) {
                        Text("退出登录", color = colors.inkSecondary)
                    }
                }

                TodoLoginState.ACTIVE -> {
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !busy,
                        shape = shapes.chip,
                        border = BorderStroke(1.dp, colors.outlineStrong),
                    ) {
                        Text(
                            text = if (state.syncing || busy) "同步中…" else "单独刷新",
                            color = colors.inkPrimary,
                        )
                    }
                    TextButton(onClick = onLogout, enabled = !busy) {
                        Text("退出登录", color = colors.inkSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoSummarySection(
    summary: NextTodoSummary,
    nowMillis: Long,
    dueDateFormat: SimpleDateFormat,
    onOpenNextDue: (NextTodoEntry) -> Unit,
    onCreateLocal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = NextDesign.spacing
    val nextDue = summary.nextDueEntry

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.itemGap),
    ) {
        if (nextDue != null) {
            val bucket = nextDue.urgencyBucket(nowMillis)
            val countdown = NextTodoPlanner.formatCountdownLabel(nextDue.dueAt, nowMillis, nextDue.completed)
            val deadlineLine = if (nextDue.dueAt > 0L) {
                "${nextDue.normalizedCourseTitle()} · 截止 ${dueDateFormat.format(Date(nextDue.dueAt))}"
            } else {
                "${nextDue.normalizedCourseTitle()} · ${nextDue.origin.displayLabel}"
            }
            NextHeroCard(
                eyebrow = if (bucket == NextTodoUrgencyBucket.OVERDUE) "优先处理 · 已逾期提醒" else "最近截止 · 焦点提醒",
                title = nextDue.title,
                subtitle = deadlineLine,
                onClick = { onOpenNextDue(nextDue) },
                badge = {
                    NextPillBadge(
                        label = countdown,
                        tone = bucket.tone,
                        showDot = true,
                    )
                },
            )
        } else {
            NextHeroCard(
                eyebrow = "节奏良好 · 暂无紧急截止",
                title = if (summary.completedCount > 0) "全部作业与实验已清零" else "开启井然有序的学习清单",
                subtitle = if (summary.completedCount > 0) {
                    "已完成 ${summary.completedCount} 项任务，可随时新建个人待办或刷新平台同步"
                } else {
                    "连接 Grader / GeniusTA 或创建一条个人待办，所有 DDL 将按紧迫度自动排期"
                },
                onClick = onCreateLocal,
                badge = {
                    NextPillBadge(
                        label = if (summary.completedCount > 0) "已清零" else "随时开始",
                        tone = NextTone.SUCCESS,
                        showDot = true,
                    )
                },
            )
        }

        // 2x2 KPI 统计面板（启用 tabularNums 等宽数字）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.itemGap),
        ) {
            NextKpiStatTile(
                modifier = Modifier.weight(1f),
                label = "待完成",
                value = "${summary.pendingCount}",
                unit = "项",
                tone = NextTone.PRIMARY,
            )
            NextKpiStatTile(
                modifier = Modifier.weight(1f),
                label = "48h 内紧急",
                value = "${summary.urgent48hCount}",
                unit = "项",
                tone = if (summary.urgent48hCount > 0) NextTone.WARNING else NextTone.NEUTRAL,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.itemGap),
        ) {
            NextKpiStatTile(
                modifier = Modifier.weight(1f),
                label = "已逾期",
                value = "${summary.overdueCount}",
                unit = "项",
                tone = if (summary.overdueCount > 0) NextTone.DANGER else NextTone.NEUTRAL,
            )
            NextKpiStatTile(
                modifier = Modifier.weight(1f),
                label = "已完成",
                value = "${summary.completedCount}",
                unit = "项",
                tone = NextTone.SUCCESS,
            )
        }
    }
}

@Composable
private fun TodoEntryCard(
    entry: NextTodoEntry,
    nowMillis: Long,
    busy: Boolean,
    dueDateFormat: SimpleDateFormat,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing

    val urgencyLevel = entry.urgencyLevel(nowMillis)
    val urgencyTone = colors.urgencyTone(urgencyLevel)
    val countdown = NextTodoPlanner.formatCountdownLabel(entry.dueAt, nowMillis, entry.completed)
    val courseName = entry.normalizedCourseTitle()
    val courseSwatch = NextDesign.courseSwatch(courseName)

    NextCard(
        modifier = modifier,
        onClick = onClick,
        shape = shapes.card,
        containerColor = if (entry.completed) colors.surface.copy(alpha = 0.78f) else colors.surface,
        borderColor = if (!entry.completed && urgencyLevel.tone == NextTone.DANGER) {
            urgencyTone.border
        } else {
            colors.hairlineBorder
        },
        contentPadding = PaddingValues(horizontal = spacing.dp12, vertical = spacing.dp12),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
        ) {
            // 左侧紧急度语义色条
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .width(4.dp)
                    .height(44.dp)
                    .clip(shapes.pill)
                    .background(urgencyTone.accent),
            )

            Checkbox(
                checked = entry.completed,
                onCheckedChange = onToggle,
                enabled = !busy,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.primary,
                    uncheckedColor = colors.outlineStrong,
                    checkmarkColor = colors.onPrimary,
                ),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // 顶部课程色卡标签 + 来源徽章
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NextPillBadge(
                        label = courseName,
                        containerColor = courseSwatch.container,
                        contentColor = courseSwatch.content,
                        borderColor = courseSwatch.border,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    NextPillBadge(
                        label = entry.origin.badgeLabel,
                        tone = when (entry.origin) {
                            NextTodoOrigin.GRADER -> NextTone.PRIMARY
                            NextTodoOrigin.GENIUS_TA -> NextTone.WARNING
                            NextTodoOrigin.LOCAL -> NextTone.NEUTRAL
                        },
                    )
                }

                // 标题
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (entry.completed) colors.inkMuted else colors.inkPrimary,
                    textDecoration = if (entry.completed) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                // 备注摘要（仅本地待办有备注时展示）
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // 底部倒计时胶囊 + 精确截止时间
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                ) {
                    NextPillBadge(
                        label = countdown,
                        tone = urgencyLevel.tone,
                        showDot = !entry.completed,
                    )
                    Text(
                        text = if (entry.dueAt > 0L) {
                            "截止 ${dueDateFormat.format(Date(entry.dueAt))}"
                        } else {
                            "随时安排"
                        },
                        style = NextDesign.typography.timeCode.tabularNums(),
                        color = if (!entry.completed && urgencyLevel.tone == NextTone.DANGER) {
                            urgencyTone.content
                        } else {
                            colors.inkMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
