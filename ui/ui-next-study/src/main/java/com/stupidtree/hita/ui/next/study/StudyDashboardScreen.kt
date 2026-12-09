package com.stupidtree.hita.ui.next.study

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LiveData
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.EasAccountService
import com.stupidtree.hita.api.EasAuthService
import com.stupidtree.hita.api.EmptyClassroomService
import com.stupidtree.hita.api.ExamService
import com.stupidtree.hita.api.HostUiService
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.RuntimeUiService
import com.stupidtree.hita.api.ScoreService
import com.stupidtree.hita.api.TimetableService
import com.stupidtree.hita.api.TrainingPlanService
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEditorialHeader
import com.stupidtree.hita.ui.next.design.NextEmptyState
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSegmentedTabs
import com.stupidtree.hita.ui.next.design.NextTone
import kotlinx.coroutines.launch

private val STUDY_TABS = listOf("成绩与 GPA", "培养与学分", "空教室")

@Composable
internal fun StudyDashboardScreen(host: PluginUiHost) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val authService = remember(host) { runCatching { host.service(EasAuthService.KEY) }.getOrNull() }
    val accountService = remember(host) { runCatching { host.service(EasAccountService.KEY) }.getOrNull() }
    val examService = remember(host) { runCatching { host.service(ExamService.KEY) }.getOrNull() }
    val scoreService = remember(host) { runCatching { host.service(ScoreService.KEY) }.getOrNull() }
    val trainingService = remember(host) { runCatching { host.service(TrainingPlanService.KEY) }.getOrNull() }
    val classroomService = remember(host) { runCatching { host.service(EmptyClassroomService.KEY) }.getOrNull() }
    val runtimeUiService = remember(host) { runCatching { host.service(RuntimeUiService.KEY) }.getOrNull() }
    val hostUiService = remember(host) { runCatching { host.service(HostUiService.KEY) }.getOrNull() }
    val timetableService = remember(host) { runCatching { host.service(TimetableService.KEY) }.getOrNull() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var globalRefreshNonce by remember { mutableIntStateOf(0) }
    var authCheckNonce by remember { mutableIntStateOf(0) }
    var tokenExpiredHint by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val accountSnapshot = remember(accountService, authService, authCheckNonce, globalRefreshNonce) {
        val dto = runCatching { accountService?.account() }.getOrNull()
        val loggedIn = dto?.loggedIn ?: runCatching { authService?.isLogin() == true }.getOrDefault(false)
        val displayName = dto?.displayName?.takeIf { it.isNotBlank() }
            ?: runCatching { authService?.accountName() }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "教务已连接"
        val subtitle = formatSafeAccountSubtitle(
            major = dto?.major,
            grade = dto?.grade,
            school = dto?.school,
            fallbackSubtitle = dto?.subtitle ?: runCatching { authService?.accountSubtitle() }.getOrNull(),
        )
        EasAccountSnapshot(
            loggedIn = loggedIn,
            displayName = displayName,
            subtitle = subtitle,
        )
    }

    val isLoggedIn = accountSnapshot.loggedIn && !tokenExpiredHint
    val hasAnyEasService = authService != null || scoreService != null || trainingService != null || classroomService != null

    fun openTodoHub() {
        val opened = runtimeUiService != null && (
            runCatching { runtimeUiService.open(context, "hita.ui.next.todo") }.getOrDefault(false) ||
                runCatching { runtimeUiService.open(context, "hita.ui.todo") }.getOrDefault(false)
            )
        if (!opened) {
            scope.launch {
                snackbarHostState.showSnackbar("未安装「作业与实验」插件，请在插件市场启用后使用")
            }
        }
    }

    fun triggerGlobalRefresh() {
        tokenExpiredHint = false
        authCheckNonce += 1
        globalRefreshNonce += 1
    }

    val colors = NextDesign.colors
    val spacing = NextDesign.spacing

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
                eyebrow = "ACADEMIC HUB · 校园与教务",
                title = "学习与教务",
                trailingActions = {
                    QuickTodoEntryPill(onClick = ::openTodoHub)
                    if (hasAnyEasService) {
                        EasStatusCompactPill(
                            loggedIn = isLoggedIn,
                            expired = tokenExpiredHint,
                            accountLabel = if (isLoggedIn) accountSnapshot.displayName else "未登录",
                            onClick = {
                                if (isLoggedIn) {
                                    showAccountSheet = true
                                } else {
                                    triggerGlobalRefresh()
                                }
                            },
                        )
                    }
                },
            )

            if (!hasAnyEasService) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp16),
                ) {
                    NextEmptyState(
                        eyebrow = "核心服务缺失",
                        title = "未检测到教务核心插件",
                        description = "「学习与教务」依赖 hita.core.eas (eas-core) 提供成绩、培养方案与空教室数据。请先在插件市场安装或启用教务核心。",
                        actionLabel = "前往作业与实验",
                        onActionClick = ::openTodoHub,
                    )
                }
            } else if (!isLoggedIn) {
                EasLoginGuidanceView(
                    authService = authService,
                    hostUiService = hostUiService,
                    tokenExpired = tokenExpiredHint,
                    onLoginSuccess = {
                        tokenExpiredHint = false
                        authCheckNonce += 1
                        globalRefreshNonce += 1
                        scope.launch { snackbarHostState.showSnackbar("教务登录成功，正在同步学业数据") }
                    },
                    onRecheckSession = ::triggerGlobalRefresh,
                    onOpenImportTimetable = {
                        runCatching { hostUiService?.openImportTimetable(context) }
                    },
                )
            } else {
                // 已登录状态：紧凑账号摘要条 + 3 段式工作台切换器
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.pageHorizontal),
                    verticalArrangement = Arrangement.spacedBy(spacing.dp12),
                ) {
                    EasCompactAccountStrip(
                        snapshot = accountSnapshot,
                        onRefresh = ::triggerGlobalRefresh,
                        onLogoutClick = { showLogoutConfirm = true },
                    )
                    NextSegmentedTabs(
                        items = STUDY_TABS,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                    )
                }

                Spacer(modifier = Modifier.height(spacing.dp12))

                Box(modifier = Modifier.weight(1f, fill = true)) {
                    when (selectedTab) {
                        0 -> StudyScoresSection(
                            scoreService = scoreService,
                            examService = examService,
                            hostUiService = hostUiService,
                            refreshNonce = globalRefreshNonce,
                            onAuthExpired = { expired ->
                                tokenExpiredHint = true
                                if (expired) {
                                    scope.launch { snackbarHostState.showSnackbar("教务登录状态已失效，请重新登录") }
                                }
                            },
                        )
                        1 -> StudyTrainingPlanSection(
                            trainingService = trainingService,
                            refreshNonce = globalRefreshNonce,
                            onAuthExpired = { expired ->
                                tokenExpiredHint = true
                                if (expired) {
                                    scope.launch { snackbarHostState.showSnackbar("教务登录状态已失效，请重新登录") }
                                }
                            },
                        )
                        else -> StudyEmptyClassroomSection(
                            classroomService = classroomService,
                            timetableService = timetableService,
                            refreshNonce = globalRefreshNonce,
                            onAuthExpired = { expired ->
                                tokenExpiredHint = true
                                if (expired) {
                                    scope.launch { snackbarHostState.showSnackbar("教务登录状态已失效，请重新登录") }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showAccountSheet && isLoggedIn) {
        AlertDialog(
            onDismissRequest = { showAccountSheet = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.inkPrimary,
            textContentColor = colors.inkSecondary,
            title = { Text(accountSnapshot.displayName, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.dp8)) {
                    Text(accountSnapshot.subtitle, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "当前教务会话已连接。所有凭据均由宿主教务核心安全托管，界面插件不缓存或输出任何敏感凭据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccountSheet = false
                        triggerGlobalRefresh()
                    },
                ) {
                    Text("刷新数据", color = colors.primary)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAccountSheet = false
                        showLogoutConfirm = true
                    },
                ) {
                    Text("退出教务", color = colors.dangerTone.content)
                }
            },
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.inkPrimary,
            textContentColor = colors.inkSecondary,
            title = { Text("退出教务账号？", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "退出后将清除当前教务登录会话，需重新登录后才可查询成绩、培养方案与空教室。",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        runCatching { authService?.logout() }
                        tokenExpiredHint = false
                        authCheckNonce += 1
                        globalRefreshNonce += 1
                        scope.launch { snackbarHostState.showSnackbar("已退出教务登录") }
                    },
                ) {
                    Text("确认退出", color = colors.dangerTone.content, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("取消", color = colors.inkSecondary)
                }
            },
        )
    }
}

private data class EasAccountSnapshot(
    val loggedIn: Boolean,
    val displayName: String,
    val subtitle: String,
)

@Composable
private fun QuickTodoEntryPill(onClick: () -> Unit) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    Surface(
        onClick = onClick,
        shape = shapes.pill,
        color = colors.primaryTone.container,
        contentColor = colors.primaryTone.content,
        border = BorderStroke(1.dp, colors.primaryTone.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "作业与实验",
                style = NextDesign.typography.badgeLabel,
                color = colors.primaryTone.content,
                maxLines = 1,
            )
            Text(
                text = "›",
                style = NextDesign.typography.badgeLabel,
                color = colors.primaryTone.accent,
            )
        }
    }
}

@Composable
private fun EasStatusCompactPill(
    loggedIn: Boolean,
    expired: Boolean,
    accountLabel: String,
    onClick: () -> Unit,
) {
    val tone = when {
        expired -> NextTone.WARNING
        loggedIn -> NextTone.SUCCESS
        else -> NextTone.NEUTRAL
    }
    val label = when {
        expired -> "需重登"
        loggedIn -> accountLabel.take(6)
        else -> "未登录"
    }
    NextPillBadge(
        label = label,
        tone = tone,
        showDot = true,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun EasCompactAccountStrip(
    snapshot: EasAccountSnapshot,
    onRefresh: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shapes.compactCard,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.hairlineBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.successTone.accent),
            )
            Column(
                modifier = Modifier.weight(1f, fill = true),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = snapshot.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = snapshot.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                onClick = onRefresh,
                shape = shapes.chip,
                color = colors.surfaceSubtle,
                border = BorderStroke(1.dp, colors.hairlineBorder),
            ) {
                Text(
                    text = "刷新",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            TextButton(
                onClick = onLogoutClick,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "退出",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                )
            }
        }
    }
}

@Composable
private fun EasLoginGuidanceView(
    authService: EasAuthService?,
    hostUiService: HostUiService?,
    tokenExpired: Boolean,
    onLoginSuccess: () -> Unit,
    onRecheckSession: () -> Unit,
    onOpenImportTimetable: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var loginLive by remember { mutableStateOf<LiveData<DataState<Boolean>>?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val loginState by key(loginLive) {
        loginLive?.observeAsState(initial = null)
            ?: remember { mutableStateOf<DataState<Boolean>?>(null) }
    }
    val isSubmitting = loginLive != null && (loginState == null || loginState?.state == DataState.STATE.NOTHING)

    LaunchedEffect(loginState) {
        val state = loginState ?: return@LaunchedEffect
        when (state.state) {
            DataState.STATE.SUCCESS -> {
                if (state.data == true) {
                    password = ""
                    loginLive = null
                    errorMessage = null
                    onLoginSuccess()
                } else {
                    loginLive = null
                    errorMessage = state.message?.takeIf { it.isNotBlank() } ?: "教务登录未通过，请核对账号或密码"
                }
            }
            DataState.STATE.FETCH_FAILED,
            DataState.STATE.TOKEN_INVALID,
            DataState.STATE.NOT_LOGGED_IN,
            DataState.STATE.NOT_EXIST,
            DataState.STATE.SPECIAL,
            -> {
                loginLive = null
                errorMessage = state.message?.takeIf { it.isNotBlank() } ?: "教务登录失败，请检查网络连接或账号凭据"
            }
            DataState.STATE.NOTHING -> Unit
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp8),
        verticalArrangement = Arrangement.spacedBy(spacing.dp12),
    ) {
        if (tokenExpired) {
            NextErrorBanner(
                title = "教务登录会话已过期",
                message = "请重新验证统一身份或教务账号，以继续查看成绩、培养方案与空教室。",
                tone = NextTone.WARNING,
                retryLabel = "重新检测",
                onRetry = onRecheckSession,
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            NextErrorBanner(
                title = "登录未能完成",
                message = errorMessage,
                tone = NextTone.DANGER,
                dismissLabel = "收起",
                onDismiss = { errorMessage = null },
            )
        }

        NextCard(
            shape = shapes.hero,
            contentPadding = PaddingValues(spacing.heroPadding),
            verticalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = true),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "EAS AUTHENTICATION",
                        style = NextDesign.typography.eyebrow,
                        color = colors.primary,
                    )
                    Text(
                        text = if (tokenExpired) "重新连接教务系统" else "登录教务系统",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.inkPrimary,
                    )
                }
                NextPillBadge(
                    label = if (tokenExpired) "会话失效" else "未连接",
                    tone = if (tokenExpired) NextTone.WARNING else NextTone.NEUTRAL,
                    showDot = true,
                )
            }

            Text(
                text = "登录后可一站式查看学期成绩与 GPA、培养方案学分进度以及实时空教室。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )

            if (authService != null) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.primary,
                    unfocusedBorderColor = colors.hairlineBorder,
                    focusedTextColor = colors.inkPrimary,
                    unfocusedTextColor = colors.inkPrimary,
                    focusedLabelColor = colors.primary,
                    unfocusedLabelColor = colors.inkMuted,
                    cursorColor = colors.primary,
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("学号 / 教务账号") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    shape = shapes.chip,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    shape = shapes.chip,
                    colors = fieldColors,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    trailingIcon = {
                        TextButton(
                            onClick = { showPassword = !showPassword },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = if (showPassword) "隐藏" else "显示",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkMuted,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            val trimmedUser = username.trim()
                            if (trimmedUser.isEmpty() || password.isEmpty()) {
                                errorMessage = "请填写学号与密码"
                            } else {
                                errorMessage = null
                                loginLive = authService.login(trimmedUser, password)
                            }
                        },
                        enabled = !isSubmitting,
                        shape = shapes.chip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        modifier = Modifier.weight(1f, fill = true),
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("正在登录…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Text("登录教务", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = onRecheckSession,
                        enabled = !isSubmitting,
                        shape = shapes.chip,
                        border = BorderStroke(1.dp, colors.outlineStrong),
                    ) {
                        Text("已登录？刷新", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                ) {
                    Button(
                        onClick = onRecheckSession,
                        shape = shapes.chip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text("重新检测登录状态")
                    }
                    if (hostUiService != null) {
                        OutlinedButton(
                            onClick = onOpenImportTimetable,
                            shape = shapes.chip,
                            border = BorderStroke(1.dp, colors.outlineStrong),
                        ) {
                            Text("去宿主导入/登录", color = colors.inkPrimary)
                        }
                    }
                }
            }

            if (hostUiService != null && authService != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.chip)
                        .background(colors.surfaceSubtle)
                        .border(1.dp, colors.hairlineBorder, shapes.chip)
                        .clickable(onClick = onOpenImportTimetable)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "若需通过 Web 教务扫码/统一认证，可前往宿主导入页完成连接后点「刷新」",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        modifier = Modifier.weight(1f, fill = true),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "前往 ›",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                    )
                }
            }
        }
    }
}
