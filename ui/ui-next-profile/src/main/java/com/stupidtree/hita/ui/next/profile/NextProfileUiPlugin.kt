package com.stupidtree.hita.ui.next.profile

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.EasAuthService
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.ResourceDataService
import com.stupidtree.hita.api.ThemeController
import com.stupidtree.hita.api.ThemeTokens
import com.stupidtree.hita.api.TimetableService
import com.stupidtree.hita.api.TodoService
import com.stupidtree.hita.api.UserProfileService
import com.stupidtree.hita.api.UserProfileSnapshot
import com.stupidtree.hita.ui.next.design.NextAccentPreset
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEditorialHeader
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextPageContainer
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextTheme
import com.stupidtree.hita.ui.next.design.NextTone
import kotlinx.coroutines.launch

/**
 * OH-MY-HITA Next 原创整合包「我的与外观中心」UI 插件（Tab 3 · API 15）。
 */
class NextProfileUiPlugin : ComposeUiPlugin {
    override val id: String = "com.stupidtree.hita.ui.next.profile"
    override val displayName: String = "我的"
    override val requiresApi: Int = 15

    override fun createView(context: Context, host: PluginUiHost): View {
        return ComposeView(context).apply {
            setContent {
                NextProfileRoot(host = host)
            }
        }
    }
}

@Composable
private fun NextProfileRoot(host: PluginUiHost) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val themeController = remember(host) {
        runCatching { host.service(ThemeController.KEY) }.getOrNull()
    }

    var isDarkMode by remember(systemDark) { mutableStateOf(systemDark) }
    var activePresetKey by remember(themeController) {
        mutableStateOf(
            NextAppearanceModel.resolveColorPreset(
                runCatching { themeController?.colorPreset() }.getOrNull(),
            ).hostKey,
        )
    }
    var activeStyleKey by remember(themeController) {
        mutableStateOf(
            NextAppearanceModel.resolveThemeStyle(
                runCatching { themeController?.themeStyle() }.getOrNull(),
            ).key,
        )
    }
    var hostTokens by remember(themeController) {
        mutableStateOf(runCatching { themeController?.tokens() }.getOrNull())
    }
    var appliedFontScale by remember(themeController) {
        mutableStateOf(
            NextAppearanceModel.clampFontScale(
                runCatching { themeController?.fontScale() ?: NextAppearanceModel.FONT_SCALE_DEFAULT }
                    .getOrDefault(NextAppearanceModel.FONT_SCALE_DEFAULT),
            ),
        )
    }
    var draftFontScale by remember(appliedFontScale) { mutableStateOf(appliedFontScale) }

    val resolvedAccent = remember(activePresetKey) {
        NextAppearanceModel.resolveColorPreset(activePresetKey)
    }

    NextTheme(
        darkTheme = isDarkMode,
        host = host,
        accentPreset = resolvedAccent,
        hostTokens = hostTokens,
        themeStyle = activeStyleKey,
    ) {
        NextPageContainer {
            NextProfileScreen(
                context = context,
                host = host,
                themeController = themeController,
                isDarkMode = isDarkMode,
                activePresetKey = activePresetKey,
                activeStyleKey = activeStyleKey,
                hostTokens = hostTokens,
                appliedFontScale = appliedFontScale,
                draftFontScale = draftFontScale,
                onDarkModeChanged = { enabled ->
                    isDarkMode = enabled
                    themeController?.setNightMode(enabled)
                },
                onColorPresetSelected = { preset ->
                    activePresetKey = preset.hostKey
                    val applied = runCatching {
                        themeController?.setColorPreset(preset.hostKey) == true
                    }.getOrDefault(false)
                    if (applied) {
                        hostTokens = runCatching { themeController?.tokens() }.getOrNull()
                        (context as? Activity)?.recreate()
                    }
                    applied
                },
                onThemeStyleSelected = { style ->
                    activeStyleKey = style.key
                    val applied = runCatching {
                        themeController?.setThemeStyle(style.key) == true
                    }.getOrDefault(false)
                    if (applied) {
                        hostTokens = runCatching { themeController?.tokens() }.getOrNull()
                        (context as? Activity)?.recreate()
                    }
                    applied
                },
                onDraftFontScaleChange = { draftFontScale = it },
                onApplyFontScale = { targetScale ->
                    val clamped = NextAppearanceModel.clampFontScale(targetScale)
                    draftFontScale = clamped
                    val applied = runCatching {
                        themeController?.setFontScale(clamped) == true
                    }.getOrDefault(false)
                    if (applied) {
                        appliedFontScale = clamped
                        (context as? Activity)?.recreate()
                    }
                    applied
                },
            )
        }
    }
}

@Composable
private fun NextProfileScreen(
    context: Context,
    host: PluginUiHost,
    themeController: ThemeController?,
    isDarkMode: Boolean,
    activePresetKey: String,
    activeStyleKey: String,
    hostTokens: ThemeTokens?,
    appliedFontScale: Float,
    draftFontScale: Float,
    onDarkModeChanged: (Boolean) -> Unit,
    onColorPresetSelected: (NextAccentPreset) -> Boolean,
    onThemeStyleSelected: (NextThemeStyleSpec) -> Boolean,
    onDraftFontScaleChange: (Float) -> Unit,
    onApplyFontScale: (Float) -> Boolean,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val observerRegistry = remember { OneShotLiveDataRegistry() }
    DisposableEffect(observerRegistry) {
        onDispose { observerRegistry.clear() }
    }

    var healthCheckNonce by remember { mutableIntStateOf(0) }
    val userService = remember(host, healthCheckNonce) {
        runCatching { host.service(UserProfileService.KEY) }.getOrNull()
    }
    var profileRefreshNonce by remember { mutableIntStateOf(0) }
    val profileLiveData = remember(userService, profileRefreshNonce) {
        runCatching { userService?.current() }.getOrNull()
    }
    val currentProfile: UserProfileSnapshot? = if (profileLiveData != null) {
        profileLiveData.observeAsState(initial = null).value
    } else {
        null
    }

    val healthSummary = remember(host, healthCheckNonce) {
        probeServiceHealth(host)
    }

    // Inline login form state (password is never logged and cleared on success)
    var loginUsername by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var loginLoading by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }

    // Edit profile dialog state
    var showEditDialog by remember { mutableStateOf(false) }
    var editNickname by remember { mutableStateOf("") }
    var editSignature by remember { mutableStateOf("") }
    var editSaving by remember { mutableStateOf(false) }
    var editError by remember { mutableStateOf<String?>(null) }

    // Logout confirmation dialog state
    var showLogoutConfirm by remember { mutableStateOf(false) }

    fun showToast(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun handleOpenPluginMarket() {
        val launched = launchPluginMarketSafely(context)
        if (!launched) {
            showToast("当前宿主未开放插件市场直达入口，请从宿主首页进入「插件管理」")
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
                NextEditorialHeader(
                    eyebrow = "OH-MY-HITA NEXT · 个人中心",
                    title = "我的与外观",
                    subtitle = "账号资料、主题色板与核心服务自检",
                    trailingActions = {
                        val headerTone = when {
                            userService == null -> NextTone.NEUTRAL
                            currentProfile != null -> NextTone.SUCCESS
                            else -> NextTone.PRIMARY
                        }
                        val headerBadge = when {
                            userService == null -> "独立外观"
                            currentProfile != null -> "账号在线"
                            else -> "访客模式"
                        }
                        NextPillBadge(
                            label = headerBadge,
                            tone = headerTone,
                            showDot = true,
                        )
                    },
                )
            }

            item(key = "account_overview") {
                AccountOverviewSection(
                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                    userServiceAvailable = userService != null,
                    profile = currentProfile,
                    loginUsername = loginUsername,
                    loginPassword = loginPassword,
                    loginLoading = loginLoading,
                    loginError = loginError,
                    onUsernameChange = {
                        loginUsername = it
                        if (loginError != null) loginError = null
                    },
                    onPasswordChange = {
                        loginPassword = it
                        if (loginError != null) loginError = null
                    },
                    onSubmitLogin = {
                        val service = userService ?: return@AccountOverviewSection
                        val cleanUser = loginUsername.trim()
                        val rawPass = loginPassword
                        if (cleanUser.isEmpty() || rawPass.isEmpty()) return@AccountOverviewSection
                        loginLoading = true
                        loginError = null
                        val liveData = runCatching { service.login(cleanUser, rawPass) }.getOrNull()
                        if (liveData == null) {
                            loginLoading = false
                            loginError = "无法发起登录请求，请检查核心服务状态"
                            return@AccountOverviewSection
                        }
                        observerRegistry.observeOnce(
                            slot = "login",
                            liveData = liveData,
                        ) { state ->
                            loginLoading = false
                            if (state.state == DataState.STATE.SUCCESS && state.data == true) {
                                loginPassword = ""
                                loginError = null
                                profileRefreshNonce++
                                showToast("登录成功")
                            } else {
                                loginError = state.message?.takeIf { it.isNotBlank() }
                                    ?: "账号或密码校验未通过，请重试"
                            }
                        }
                    },
                    onDismissLoginError = { loginError = null },
                    onOpenEditProfile = {
                        editNickname = currentProfile?.nickname.orEmpty()
                        editSignature = currentProfile?.signature.orEmpty()
                        editError = null
                        showEditDialog = true
                    },
                    onRefreshProfile = {
                        profileRefreshNonce++
                        showToast("已刷新账号资料")
                    },
                    onRequestLogout = { showLogoutConfirm = true },
                    onOpenPluginMarket = ::handleOpenPluginMarket,
                )
            }

            item(key = "appearance_center") {
                AppearanceCenterSection(
                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                    themeControllerAvailable = themeController != null,
                    isDarkMode = isDarkMode,
                    activePresetKey = activePresetKey,
                    activeStyleKey = activeStyleKey,
                    hostTokens = hostTokens,
                    appliedFontScale = appliedFontScale,
                    draftFontScale = draftFontScale,
                    onToggleDarkMode = { enabled ->
                        onDarkModeChanged(enabled)
                        if (themeController == null) {
                            showToast("已切换本页深浅色预览")
                        }
                    },
                    onSelectColorPreset = { preset ->
                        val applied = onColorPresetSelected(preset)
                        if (!applied) {
                            showToast("已切换「${preset.displayName}」本页预览")
                        }
                    },
                    onSelectThemeStyle = { style ->
                        val applied = onThemeStyleSelected(style)
                        if (!applied) {
                            showToast("已切换「${style.label}」本页预览")
                        }
                    },
                    onDraftFontScaleChange = onDraftFontScaleChange,
                    onStepFontScale = { delta ->
                        onDraftFontScaleChange(NextAppearanceModel.stepFontScale(draftFontScale, delta))
                    },
                    onApplyFontScale = { scale ->
                        val applied = onApplyFontScale(scale)
                        if (applied) {
                            showToast("已应用 ${NextAppearanceModel.formatFontScale(scale)} 字体缩放")
                        } else {
                            showToast("未连接到宿主主题服务，已保留本页字号预览")
                        }
                    },
                )
            }

            item(key = "ecosystem_health") {
                EcosystemHealthSection(
                    modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
                    summary = healthSummary,
                    onOpenPluginMarket = ::handleOpenPluginMarket,
                    onRecheckServices = {
                        healthCheckNonce++
                        showToast("已完成核心服务自检（${healthSummary.availableCount}/${healthSummary.totalCount}）")
                    },
                )
            }
        }
    }

    if (showEditDialog && userService != null) {
        EditProfileModal(
            nickname = editNickname,
            signature = editSignature,
            saving = editSaving,
            error = editError,
            onNicknameChange = { editNickname = it },
            onSignatureChange = { editSignature = it },
            onDismiss = {
                if (!editSaving) {
                    showEditDialog = false
                }
            },
            onSave = {
                editSaving = true
                editError = null
                val liveData = runCatching {
                    userService.updateProfile(
                        nickname = editNickname.trim(),
                        signature = editSignature.trim(),
                    )
                }.getOrNull()
                if (liveData == null) {
                    editSaving = false
                    editError = "保存资料失败，请稍后重试"
                    return@EditProfileModal
                }
                observerRegistry.observeOnce(
                    slot = "updateProfile",
                    liveData = liveData,
                ) { state ->
                    editSaving = false
                    if (state.state == DataState.STATE.SUCCESS) {
                        showEditDialog = false
                        profileRefreshNonce++
                        showToast("个人资料已更新")
                    } else {
                        editError = state.message?.takeIf { it.isNotBlank() } ?: "保存资料失败"
                    }
                }
            },
        )
    }

    if (showLogoutConfirm && userService != null) {
        LogoutConfirmModal(
            onDismiss = { showLogoutConfirm = false },
            onConfirm = {
                showLogoutConfirm = false
                runCatching { userService.logout() }
                loginPassword = ""
                profileRefreshNonce++
                showToast("已安全退出当前账号")
            },
        )
    }
}

@Composable
private fun EditProfileModal(
    nickname: String,
    signature: String,
    saving: Boolean,
    error: String?,
    onNicknameChange: (String) -> Unit,
    onSignatureChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        titleContentColor = colors.inkPrimary,
        textContentColor = colors.inkSecondary,
        shape = shapes.hero,
        title = {
            Text(
                text = "编辑个人资料",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = onNicknameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("昵称") },
                    singleLine = true,
                    enabled = !saving,
                    shape = shapes.chip,
                )
                OutlinedTextField(
                    value = signature,
                    onValueChange = onSignatureChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("个性签名") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !saving,
                    shape = shapes.chip,
                )
                if (!error.isNullOrBlank()) {
                    NextErrorBanner(
                        title = "保存失败",
                        message = error,
                        tone = NextTone.DANGER,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                enabled = !saving,
                shape = shapes.chip,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(text = if (saving) "保存中…" else "保存")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !saving,
            ) {
                Text(
                    text = "取消",
                    color = colors.inkSecondary,
                )
            }
        },
    )
}

@Composable
private fun LogoutConfirmModal(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        titleContentColor = colors.inkPrimary,
        textContentColor = colors.inkSecondary,
        shape = shapes.hero,
        title = {
            Text(
                text = "确认退出登录？",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = "退出后将清除本地个人账号会话，已配置的主题配色与字体缩放不会受到影响。",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = shapes.chip,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.dangerTone.accent,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(text = "退出登录")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = shapes.chip,
                border = BorderStroke(1.dp, colors.outlineStrong),
            ) {
                Text(
                    text = "取消",
                    color = colors.inkPrimary,
                )
            }
        },
    )
}

private fun probeServiceHealth(host: PluginUiHost): NextServiceHealthSummary {
    val items = listOf(
        NextServiceHealthItem(
            key = TimetableService.KEY.name,
            name = "课表核心 · TimetableService",
            capabilityHint = "hita.core.timetable",
            tier = NextServiceTier.REQUIRED,
            available = runCatching { host.service(TimetableService.KEY) != null }.getOrDefault(false),
        ),
        NextServiceHealthItem(
            key = EasAuthService.KEY.name,
            name = "教务核心 · EasAuthService",
            capabilityHint = "hita.core.eas",
            tier = NextServiceTier.REQUIRED,
            available = runCatching { host.service(EasAuthService.KEY) != null }.getOrDefault(false),
        ),
        NextServiceHealthItem(
            key = TodoService.KEY.name,
            name = "作业待办 · TodoService",
            capabilityHint = "hita.core.todo",
            tier = NextServiceTier.REQUIRED,
            available = runCatching { host.service(TodoService.KEY) != null }.getOrDefault(false),
        ),
        NextServiceHealthItem(
            key = UserProfileService.KEY.name,
            name = "个人主页 · UserProfileService",
            capabilityHint = "hita.core.user",
            tier = NextServiceTier.OPTIONAL,
            available = runCatching { host.service(UserProfileService.KEY) != null }.getOrDefault(false),
        ),
        NextServiceHealthItem(
            key = ResourceDataService.KEY.name,
            name = "课程资料 · ResourceDataService",
            capabilityHint = "hita.core.resource",
            tier = NextServiceTier.OPTIONAL,
            available = runCatching { host.service(ResourceDataService.KEY) != null }.getOrDefault(false),
        ),
        NextServiceHealthItem(
            key = ThemeController.KEY.name,
            name = "宿主主题 · ThemeController",
            capabilityHint = "hita.theme",
            tier = NextServiceTier.HOST,
            available = runCatching { host.service(ThemeController.KEY) != null }.getOrDefault(false),
        ),
    )
    return NextServiceHealthAggregator.summarize(items)
}

private fun launchPluginMarketSafely(context: Context): Boolean {
    return runCatching {
        val intent = Intent().setClassName(
            context.packageName,
            NextServiceHealthAggregator.PLUGIN_MARKET_ACTIVITY_CLASS,
        )
        val resolved = context.packageManager?.resolveActivity(intent, 0)
        if (resolved != null) {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } else {
            false
        }
    }.getOrDefault(false)
}

/**
 * 生命周期安全的一次性 `LiveData<DataState<T>>` 订阅管理器：
 * 自动忽略 `NOTHING` 中间态，收到终态后立即反注册，并在 Composable 销毁时清理所有悬空监听。
 */
private class OneShotLiveDataRegistry {
    private val active = LinkedHashMap<String, () -> Unit>()

    fun <T> observeOnce(
        slot: String,
        liveData: LiveData<DataState<T>>,
        onTerminal: (DataState<T>) -> Unit,
    ) {
        active.remove(slot)?.invoke()
        var observer: Observer<DataState<T>>? = null
        val detach = {
            observer?.let { obs ->
                runCatching { liveData.removeObserver(obs) }
            }
            observer = null
        }
        observer = Observer { state ->
            if (state.state == DataState.STATE.NOTHING) return@Observer
            detach()
            active.remove(slot)
            onTerminal(state)
        }
        active[slot] = detach
        observer?.let { liveData.observeForever(it) }
    }

    fun clear() {
        val snapshot = active.values.toList()
        active.clear()
        snapshot.forEach { it.invoke() }
    }
}
