package com.stupidtree.hita.ui.next.life

import android.content.Context
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEditorialHeader
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextPageContainer
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSegmentedTabs
import com.stupidtree.hita.ui.next.design.NextTheme
import com.stupidtree.hita.ui.next.design.NextTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * OH-MY-HITA Next 原创整合包「生活」UI 插件（Tab 3 · API 15）。
 */
class NextLifeUiPlugin : ComposeUiPlugin {
    override val id: String = "com.stupidtree.hita.ui.next.life"
    override val displayName: String = "生活"
    override val requiresApi: Int = 15

    override fun createView(context: Context, host: PluginUiHost): View {
        return ComposeView(context).apply {
            setContent {
                NextLifeRoot(host = host)
            }
        }
    }
}

private val LIFE_TABS = listOf("校园卡", "宿舍水电", "体育空场")

private data class LifeBannerError(
    val title: String,
    val message: String,
    val isAuthExpired: Boolean,
)

@Composable
private fun NextLifeRoot(host: PluginUiHost) {
    NextTheme(host = host) {
        NextPageContainer {
            NextLifeScreen()
        }
    }
}

@Composable
internal fun NextLifeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val sessionStore = remember(context) { NextLifeSessionStore(context) }
    val client = remember { NextLifeClient() }

    var session by remember { mutableStateOf(sessionStore.loadSession()) }
    var sessionPolicy by remember { mutableStateOf(sessionStore.loadPolicy()) }
    var savedRoom by remember { mutableStateOf(sessionStore.loadSavedRoom()) }
    var selectedFeeItem by remember {
        mutableStateOf(UtilityFeeItem.fromId(savedRoom?.feeItemId))
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var snapshot by remember { mutableStateOf(NextLifeDemoData.demoSnapshot) }
    var bannerError by remember { mutableStateOf<LifeBannerError?>(null) }

    var showAuthDialog by remember { mutableStateOf(false) }
    var isExchangingAuth by remember { mutableStateOf(false) }
    var authDialogError by remember { mutableStateOf<String?>(null) }

    // 宿舍水电级联选房状态
    var level0Options by remember { mutableStateOf<List<UtilitySelectOption>>(emptyList()) }
    var level1Options by remember { mutableStateOf<List<UtilitySelectOption>>(emptyList()) }
    var level2Options by remember { mutableStateOf<List<UtilitySelectOption>>(emptyList()) }
    var pickedBuilding by remember { mutableStateOf<UtilitySelectOption?>(null) }
    var pickedFloor by remember { mutableStateOf<UtilitySelectOption?>(null) }
    var pickedRoom by remember { mutableStateOf<UtilitySelectOption?>(null) }
    var isCascadeLoading by remember { mutableStateOf(false) }

    // 体育空场交互状态
    var selectedSportsType by remember { mutableStateOf(SportsProjectType.COURT) }

    val isDemoMode = session.mode == NextLifeSessionMode.DEMO

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun demoUtilityFor(item: UtilityFeeItem): UtilityBalanceReport {
        val base = NextLifeDemoData.demoSnapshot.utilityReport!!
        return when (item) {
            UtilityFeeItem.LIYUAN_6_10 -> base
            UtilityFeeItem.GRADUATE_ELEC -> base.copy(
                feeItem = item,
                roomDisplayName = "示例·研寓A栋302（电表）",
                surplusYuan = 46.80,
                prepaidYuan = 36.80,
                subsidyElecYuan = 10.00,
                subsidyWaterYuan = null,
                subsidyTotalYuan = 10.00,
                totalElecUsage = "218.5 kWh",
                totalWaterUsage = null,
                showDataRows = listOf("房间名称" to "示例·研寓A栋302", "当前总余额" to "46.80 元"),
            )
            UtilityFeeItem.GRADUATE_WATER -> base.copy(
                feeItem = item,
                roomDisplayName = "示例·研寓A栋302（水表）",
                surplusYuan = 15.20,
                prepaidYuan = 15.20,
                subsidyElecYuan = null,
                subsidyWaterYuan = 0.0,
                subsidyTotalYuan = 0.0,
                totalElecUsage = null,
                totalWaterUsage = "9.4 m³",
                showDataRows = listOf("房间名称" to "示例·研寓A栋302", "当前总余额" to "15.20 元"),
            )
            UtilityFeeItem.DESIGN_COLLEGE -> base.copy(
                feeItem = item,
                roomDisplayName = "示例·设计学院公寓208",
                surplusYuan = 82.00,
                prepaidYuan = 72.00,
                subsidyTotalYuan = 10.00,
                showDataRows = listOf("房间名称" to "示例·设计学院公寓208", "当前总余额" to "82.00 元"),
            )
            UtilityFeeItem.INTERNATIONAL_CAMPUS -> base.copy(
                feeItem = item,
                roomDisplayName = "示例·国际校区书院504",
                surplusYuan = 54.60,
                prepaidYuan = 54.60,
                subsidyTotalYuan = 0.0,
                showDataRows = listOf("房间名称" to "示例·国际校区书院504", "当前总余额" to "54.60 元"),
            )
        }
    }

    LaunchedEffect(session, refreshNonce) {
        if (session.mode == NextLifeSessionMode.DEMO) {
            snapshot = NextLifeDemoData.demoSnapshot.copy(
                utilityReport = demoUtilityFor(selectedFeeItem),
            )
            bannerError = null
            isRefreshing = false
            return@LaunchedEffect
        }

        isRefreshing = true
        bannerError = null
        val previous = snapshot

        val result = withContext(Dispatchers.IO) {
            runCatching {
                val token = session.accessToken
                val card = if (session.hasCardSession) client.fetchCampusCardSummary(token) else null
                val turnovers = if (session.hasCardSession) client.fetchTurnovers(token) else emptyList()
                val stats = if (session.hasCardSession) client.fetchMonthlyStats(token) else null

                val room = savedRoom
                val utility = if (session.hasCardSession && room != null) {
                    runCatching { client.fetchUtilityBalance(token, room) }.getOrNull()
                } else {
                    null
                }

                var projects = emptyList<SportsProject>()
                var calendar = emptyList<SportsCalendarDay>()
                var slices = emptyList<SportsSlice>()
                var tickets = emptyList<SportsAdmissionTicket>()
                var chosenProjectId: String? = null
                var chosenDate: String? = null

                if (session.hasSportsSession) {
                    projects = client.fetchSportsProjects(session.sportsCookie, selectedSportsType)
                    val firstProject = projects.firstOrNull { it.isOpen } ?: projects.firstOrNull()
                    if (firstProject != null) {
                        chosenProjectId = firstProject.projectId
                        if (selectedSportsType == SportsProjectType.COURT) {
                            calendar = client.fetchSportsCalendar(session.sportsCookie, firstProject.projectId)
                            val firstDay = calendar.firstOrNull { it.isBookableDay } ?: calendar.firstOrNull()
                            if (firstDay != null) {
                                chosenDate = firstDay.sliceDate
                                slices = client.fetchSportsSlices(
                                    session.sportsCookie,
                                    firstProject.projectId,
                                    firstDay.sliceDate,
                                ).second
                            }
                        } else {
                            tickets = client.fetchSportsTickets(session.sportsCookie, firstProject.projectId)
                        }
                    }
                }

                NextLifeSnapshot(
                    cardSummary = card,
                    turnovers = turnovers,
                    turnoverStats = stats,
                    utilityReport = utility,
                    sportsProjects = projects,
                    sportsCalendar = calendar,
                    sportsSlices = slices,
                    sportsTickets = tickets,
                    selectedSportsProjectId = chosenProjectId,
                    selectedSportsDate = chosenDate,
                )
            }
        }

        isRefreshing = false
        result.onSuccess { fetched ->
            snapshot = fetched
        }.onFailure { err ->
            // 保留上次结果，不丢失已有视图
            if (previous === NextLifeDemoData.demoSnapshot) {
                snapshot = NextLifeSnapshot(
                    cardSummary = null,
                    turnovers = emptyList(),
                    turnoverStats = null,
                    utilityReport = null,
                    sportsProjects = emptyList(),
                    sportsCalendar = emptyList(),
                    sportsSlices = emptyList(),
                    sportsTickets = emptyList(),
                    selectedSportsProjectId = null,
                    selectedSportsDate = null,
                )
            }
            bannerError = if (err is NextLifeAuthExpiredException) {
                LifeBannerError(
                    title = "会话已过期",
                    message = "点击重新 CAS 登录以更新校园卡与体育中心授权。",
                    isAuthExpired = true,
                )
            } else {
                LifeBannerError(
                    title = "校园网连接超时",
                    message = "已保留上次结果：${err.message ?: "请检查网络后重试"}",
                    isAuthExpired = false,
                )
            }
        }
    }

    val colors = NextDesign.colors
    val spacing = NextDesign.spacing

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.canvas,
        contentColor = colors.inkPrimary,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = spacing.dockClearance),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = spacing.dockClearance),
            verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
        ) {
            item(key = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    NextEditorialHeader(
                        eyebrow = "CAMPUS LIFE · 大学城服务",
                        title = "生活",
                        subtitle = "校园卡账单 · 宿舍水电 · 体育空场",
                        trailingActions = {
                            NextPillBadge(
                                label = session.mode.label,
                                tone = when (session.mode) {
                                    NextLifeSessionMode.CAS -> NextTone.SUCCESS
                                    NextLifeSessionMode.MANUAL -> NextTone.PRIMARY
                                    NextLifeSessionMode.DEMO -> NextTone.NEUTRAL
                                },
                                showDot = true,
                            )
                        },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.pageHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                authDialogError = null
                                showAuthDialog = true
                            },
                            shape = NextDesign.shapes.chip,
                            border = BorderStroke(1.dp, colors.outlineStrong),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "连接/切换会话",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkPrimary,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                refreshNonce++
                                showMessage(if (isDemoMode) "已刷新演示视图" else "正在同步校园生活数据…")
                            },
                            enabled = !isRefreshing,
                            shape = NextDesign.shapes.chip,
                            border = BorderStroke(1.dp, colors.outlineStrong),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.primary,
                                    )
                                }
                                Text(
                                    text = if (isRefreshing) "刷新中" else "刷新",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.inkPrimary,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            item(key = "segmented_tabs") {
                NextSegmentedTabs(
                    items = LIFE_TABS,
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                )
            }

            if (bannerError != null) {
                item(key = "error_banner") {
                    val err = bannerError!!
                    NextErrorBanner(
                        title = err.title,
                        message = err.message,
                        tone = if (err.isAuthExpired) NextTone.WARNING else NextTone.DANGER,
                        retryLabel = if (err.isAuthExpired) "重新 CAS 登录" else "重试",
                        onRetry = {
                            if (err.isAuthExpired) {
                                authDialogError = null
                                showAuthDialog = true
                            } else {
                                refreshNonce++
                            }
                        },
                        dismissLabel = "忽略",
                        onDismiss = { bannerError = null },
                        modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                    )
                }
            }

            item(key = "active_section") {
                val sectionMod = Modifier.padding(horizontal = spacing.pageHorizontal)
                when (selectedTab) {
                    0 -> CampusCardSection(
                        modifier = sectionMod,
                        isDemoMode = isDemoMode,
                        cardSummary = snapshot.cardSummary,
                        turnovers = snapshot.turnovers,
                        stats = snapshot.turnoverStats,
                        onConnectSession = { showAuthDialog = true },
                    )
                    1 -> UtilitySection(
                        modifier = sectionMod,
                        isDemoMode = isDemoMode,
                        selectedFeeItem = selectedFeeItem,
                        savedRoom = savedRoom,
                        report = snapshot.utilityReport,
                        level0Options = level0Options,
                        level1Options = level1Options,
                        level2Options = level2Options,
                        pickedBuilding = pickedBuilding,
                        pickedFloor = pickedFloor,
                        pickedRoom = pickedRoom,
                        isCascadeLoading = isCascadeLoading,
                        onSelectFeeItem = { item ->
                            selectedFeeItem = item
                            level0Options = emptyList()
                            level1Options = emptyList()
                            level2Options = emptyList()
                            pickedBuilding = null
                            pickedFloor = null
                            pickedRoom = null
                            if (isDemoMode) {
                                snapshot = snapshot.copy(utilityReport = demoUtilityFor(item))
                            }
                        },
                        onLoadCascadeLevel0 = {
                            if (isDemoMode) return@UtilitySection
                            scope.launch {
                                isCascadeLoading = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        client.fetchUtilitySelectOptions(
                                            accessToken = session.accessToken,
                                            feeItemId = selectedFeeItem.feeItemId,
                                            level = 0,
                                        )
                                    }
                                }
                                isCascadeLoading = false
                                res.onSuccess { level0Options = it }
                                    .onFailure { showMessage("拉取楼栋列表失败：${it.message}") }
                            }
                        },
                        onPickBuilding = { building ->
                            pickedBuilding = building
                            pickedFloor = null
                            pickedRoom = null
                            level1Options = emptyList()
                            level2Options = emptyList()
                            scope.launch {
                                isCascadeLoading = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        client.fetchUtilitySelectOptions(
                                            accessToken = session.accessToken,
                                            feeItemId = selectedFeeItem.feeItemId,
                                            level = 1,
                                            building = building.value,
                                        )
                                    }
                                }
                                isCascadeLoading = false
                                res.onSuccess { level1Options = it }
                                    .onFailure { showMessage("拉取楼层失败：${it.message}") }
                            }
                        },
                        onPickFloor = { floor ->
                            pickedFloor = floor
                            pickedRoom = null
                            level2Options = emptyList()
                            val bldg = pickedBuilding ?: return@UtilitySection
                            scope.launch {
                                isCascadeLoading = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        client.fetchUtilitySelectOptions(
                                            accessToken = session.accessToken,
                                            feeItemId = selectedFeeItem.feeItemId,
                                            level = 2,
                                            building = bldg.value,
                                            floor = floor.value,
                                        )
                                    }
                                }
                                isCascadeLoading = false
                                res.onSuccess { level2Options = it }
                                    .onFailure { showMessage("拉取房间列表失败：${it.message}") }
                            }
                        },
                        onPickRoom = { room -> pickedRoom = room },
                        onQuerySelectedRoom = {
                            val bldg = pickedBuilding ?: return@UtilitySection
                            val floor = pickedFloor
                            val roomOpt = pickedRoom ?: return@UtilitySection
                            val target = SavedUtilityRoom(
                                feeItemId = selectedFeeItem.feeItemId,
                                building = bldg.value,
                                floor = floor?.value.orEmpty(),
                                room = roomOpt.value,
                                displayName = "${bldg.name} ${roomOpt.name}",
                            )
                            sessionStore.saveRoom(target)
                            savedRoom = target
                            scope.launch {
                                isRefreshing = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching { client.fetchUtilityBalance(session.accessToken, target) }
                                }
                                isRefreshing = false
                                res.onSuccess { report ->
                                    snapshot = snapshot.copy(utilityReport = report)
                                    showMessage("已绑定并刷新 ${target.displayName}")
                                }.onFailure { err ->
                                    showMessage("查询房间余额失败：${err.message}")
                                }
                            }
                        },
                        onConnectSession = { showAuthDialog = true },
                    )
                    else -> SportsSection(
                        modifier = sectionMod,
                        isDemoMode = isDemoMode,
                        hasSportsCookie = session.hasSportsSession,
                        selectedType = selectedSportsType,
                        projects = snapshot.sportsProjects,
                        selectedProjectId = snapshot.selectedSportsProjectId,
                        calendarDays = snapshot.sportsCalendar,
                        selectedDate = snapshot.selectedSportsDate,
                        slices = snapshot.sportsSlices,
                        tickets = snapshot.sportsTickets,
                        onSelectType = { type ->
                            selectedSportsType = type
                            if (isDemoMode) {
                                val first = snapshot.sportsProjects.firstOrNull { it.projectType == type.code }
                                snapshot = snapshot.copy(selectedSportsProjectId = first?.projectId)
                            } else if (session.hasSportsSession) {
                                scope.launch {
                                    isRefreshing = true
                                    val res = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val projs = client.fetchSportsProjects(session.sportsCookie, type)
                                            val first = projs.firstOrNull { it.isOpen } ?: projs.firstOrNull()
                                            if (first == null) {
                                                Triple(projs, emptyList<SportsCalendarDay>(), emptyList<SportsSlice>() to emptyList<SportsAdmissionTicket>())
                                            } else if (type == SportsProjectType.COURT) {
                                                val cal = client.fetchSportsCalendar(session.sportsCookie, first.projectId)
                                                val day = cal.firstOrNull { it.isBookableDay } ?: cal.firstOrNull()
                                                val sl = if (day != null) {
                                                    client.fetchSportsSlices(session.sportsCookie, first.projectId, day.sliceDate).second
                                                } else {
                                                    emptyList()
                                                }
                                                Triple(projs, cal, sl to emptyList())
                                            } else {
                                                val tk = client.fetchSportsTickets(session.sportsCookie, first.projectId)
                                                Triple(projs, emptyList(), emptyList<SportsSlice>() to tk)
                                            }
                                        }
                                    }
                                    isRefreshing = false
                                    res.onSuccess { (projs, cal, pair) ->
                                        val first = projs.firstOrNull { it.isOpen } ?: projs.firstOrNull()
                                        val day = cal.firstOrNull { it.isBookableDay } ?: cal.firstOrNull()
                                        snapshot = snapshot.copy(
                                            sportsProjects = projs,
                                            sportsCalendar = cal,
                                            sportsSlices = pair.first,
                                            sportsTickets = pair.second,
                                            selectedSportsProjectId = first?.projectId,
                                            selectedSportsDate = day?.sliceDate,
                                        )
                                    }.onFailure { err ->
                                        showMessage("加载体育项目失败：${err.message}")
                                    }
                                }
                            }
                        },
                        onSelectProject = { project ->
                            if (isDemoMode) {
                                snapshot = snapshot.copy(selectedSportsProjectId = project.projectId)
                            } else if (session.hasSportsSession) {
                                scope.launch {
                                    isRefreshing = true
                                    val res = withContext(Dispatchers.IO) {
                                        runCatching {
                                            if (selectedSportsType == SportsProjectType.COURT) {
                                                val cal = client.fetchSportsCalendar(session.sportsCookie, project.projectId)
                                                val day = cal.firstOrNull { it.isBookableDay } ?: cal.firstOrNull()
                                                val sl = if (day != null) {
                                                    client.fetchSportsSlices(session.sportsCookie, project.projectId, day.sliceDate).second
                                                } else {
                                                    emptyList()
                                                }
                                                Triple(cal, sl, emptyList<SportsAdmissionTicket>())
                                            } else {
                                                val tk = client.fetchSportsTickets(session.sportsCookie, project.projectId)
                                                Triple(emptyList(), emptyList(), tk)
                                            }
                                        }
                                    }
                                    isRefreshing = false
                                    res.onSuccess { (cal, sl, tk) ->
                                        val day = cal.firstOrNull { it.isBookableDay } ?: cal.firstOrNull()
                                        snapshot = snapshot.copy(
                                            selectedSportsProjectId = project.projectId,
                                            sportsCalendar = cal,
                                            sportsSlices = sl,
                                            sportsTickets = tk,
                                            selectedSportsDate = day?.sliceDate,
                                        )
                                    }.onFailure { err ->
                                        showMessage("加载场次失败：${err.message}")
                                    }
                                }
                            }
                        },
                        onSelectDate = { day ->
                            if (isDemoMode) {
                                snapshot = snapshot.copy(selectedSportsDate = day.sliceDate)
                            } else if (session.hasSportsSession) {
                                val projId = snapshot.selectedSportsProjectId ?: return@SportsSection
                                scope.launch {
                                    isRefreshing = true
                                    val res = withContext(Dispatchers.IO) {
                                        runCatching {
                                            client.fetchSportsSlices(session.sportsCookie, projId, day.sliceDate).second
                                        }
                                    }
                                    isRefreshing = false
                                    res.onSuccess { sl ->
                                        snapshot = snapshot.copy(
                                            selectedSportsDate = day.sliceDate,
                                            sportsSlices = sl,
                                        )
                                    }.onFailure { err ->
                                        showMessage("加载时段失败：${err.message}")
                                    }
                                }
                            }
                        },
                        onConnectSession = { showAuthDialog = true },
                    )
                }
            }
        }
    }

    if (showAuthDialog) {
        NextLifeAuthDialog(
            currentSession = session,
            currentPolicy = sessionPolicy,
            isExchanging = isExchangingAuth,
            authError = authDialogError,
            onPolicyChange = { newPolicy ->
                sessionPolicy = newPolicy
                sessionStore.savePolicy(newPolicy)
            },
            onCasTicketCaptured = { ticket ->
                isExchangingAuth = true
                authDialogError = null
                scope.launch {
                    val exchangeResult = withContext(Dispatchers.IO) {
                        runCatching {
                            val token = client.exchangeCasTicket(ticket)
                            val cookie = client.exchangeSportsCookie(token)
                            NextLifeSession(
                                accessToken = token,
                                sportsCookie = cookie,
                                mode = NextLifeSessionMode.CAS,
                            )
                        }
                    }
                    isExchangingAuth = false
                    exchangeResult.onSuccess { newSession ->
                        sessionStore.saveSession(newSession, sessionPolicy)
                        session = newSession
                        showAuthDialog = false
                        refreshNonce++
                        showMessage(
                            if (newSession.hasSportsSession) {
                                "CAS 已连接（含体育中心会话）"
                            } else {
                                "校园卡 CAS 已连接（体育中心 Cookie 未捕获，可稍后重试）"
                            },
                        )
                    }.onFailure { err ->
                        authDialogError = err.message ?: "CAS 换签失败，请重试"
                    }
                }
            },
            onManualSubmit = { rawToken, rawSportsCookie ->
                val cleanToken = NextLifeSecurity.sanitizeTokenInput(rawToken)
                if (cleanToken.isEmpty()) {
                    authDialogError = "请输入有效的 synjones-auth Token"
                    return@NextLifeAuthDialog
                }
                isExchangingAuth = true
                authDialogError = null
                scope.launch {
                    val cookie = if (rawSportsCookie.isNotBlank()) {
                        rawSportsCookie.trim()
                    } else {
                        withContext(Dispatchers.IO) {
                            client.exchangeSportsCookie(cleanToken)
                        }
                    }
                    val newSession = NextLifeSession(
                        accessToken = cleanToken,
                        sportsCookie = cookie,
                        mode = NextLifeSessionMode.MANUAL,
                    )
                    isExchangingAuth = false
                    sessionStore.saveSession(newSession, sessionPolicy)
                    session = newSession
                    showAuthDialog = false
                    refreshNonce++
                    showMessage("手动会话已连接")
                }
            },
            onSwitchToDemo = {
                session = NextLifeSession()
                bannerError = null
                showAuthDialog = false
                refreshNonce++
                showMessage("已切换回演示数据模式")
            },
            onClearAllSessions = {
                sessionStore.clearAllSessions()
                session = NextLifeSession()
                bannerError = null
                authDialogError = null
                showAuthDialog = false
                refreshNonce++
                showMessage("已清除全部本地及内存会话")
            },
            onDismiss = { showAuthDialog = false },
        )
    }
}
