package com.stupidtree.hita.ui.next.todo

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stupidtree.hita.api.TodoService
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextTone
import kotlinx.coroutines.launch

/** Grader CAS 入口页；登录成功后系统 CookieManager 会写入 sessionid。 */
internal const val GRADER_ORIGIN = "https://grader.hitsz.edu.cn"

/**
 * GeniusTA 账号密码登录弹窗。
 *
 * 安全不变式：密码仅存于局部可组合状态，成功后立即清空，绝不写入日志或非加密缓存。
 */
@Composable
internal fun NextGeniusTaLoginDialog(
    service: TodoService,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (submitting) return
        if (username.isBlank() || password.isBlank()) {
            error = "请输入完整的账号与密码"
            return
        }
        submitting = true
        error = null
        scope.launch {
            val ok = try {
                service.loginGeniusTa(username.trim(), password)
            } finally {
                submitting = false
            }
            if (ok) {
                password = ""
                onSuccess()
            } else {
                error = "登录失败：请核对账号密码与网络连接，或稍后重试。"
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        containerColor = colors.surfaceElevated,
        titleContentColor = colors.inkPrimary,
        textContentColor = colors.inkSecondary,
        shape = shapes.hero,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                Text(
                    text = "连接 GeniusTA",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.inkPrimary,
                )
                NextPillBadge(label = "账号密码", tone = NextTone.PRIMARY)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.dp12)) {
                Text(
                    text = "凭据仅传递给 todo-core 私有加密存储，用于拉取实验与作业截止时间，不会被插件记录或打印。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        error = null
                    },
                    label = { Text("账号") },
                    singleLine = true,
                    enabled = !submitting,
                    shape = shapes.chip,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                    },
                    label = { Text("密码") },
                    singleLine = true,
                    enabled = !submitting,
                    shape = shapes.chip,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { msg ->
                    NextErrorBanner(
                        title = "认证未通过",
                        message = msg,
                        tone = NextTone.DANGER,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                enabled = !submitting && username.isNotBlank() && password.isNotBlank(),
                shape = shapes.chip,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(if (submitting) "连接中…" else "登录并同步")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text("取消", color = colors.inkSecondary)
            }
        },
    )
}

/**
 * Grader 会话连接弹窗（提供一键切入内嵌 CAS 网页登录 + 粘贴 Cookie 兜底）。
 *
 * 安全不变式：Cookie 文本仅存于局部状态，连接成功后立即清空，绝不持久化到界面层或输出日志。
 */
@Composable
internal fun NextGraderCookieDialog(
    service: TodoService,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit,
    onOpenWebLogin: () -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing

    var cookie by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (submitting) return
        val header = cookie.trim()
        val problem = NextTodoPlanner.validateGraderCookie(header)
        if (problem != null) {
            error = problem
            return
        }
        submitting = true
        error = null
        scope.launch {
            val ok = try {
                service.connectGrader(header)
            } finally {
                submitting = false
            }
            if (ok) {
                cookie = ""
                onSuccess()
            } else {
                error = "连接失败：会话无效、已过期或网络不可达，建议改用网页登录。"
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        containerColor = colors.surfaceElevated,
        titleContentColor = colors.inkPrimary,
        textContentColor = colors.inkSecondary,
        shape = shapes.hero,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                Text(
                    text = "连接 Grader",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.inkPrimary,
                )
                NextPillBadge(label = "CAS 会话", tone = NextTone.PRIMARY)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.dp12)) {
                Text(
                    text = "推荐直接使用内嵌网页登录完成学校 CAS 认证；如需手动兜底，可在浏览器登录后粘贴包含 sessionid 的 Cookie 头。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
                OutlinedButton(
                    onClick = onOpenWebLogin,
                    enabled = !submitting,
                    shape = shapes.chip,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "打开内嵌 CAS 网页登录（推荐）", color = colors.primary)
                }
                OutlinedTextField(
                    value = cookie,
                    onValueChange = {
                        cookie = it
                        error = null
                    },
                    label = { Text("手动粘贴 Cookie 头（可选兜底）") },
                    placeholder = { Text("sessionid=...") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !submitting,
                    shape = shapes.chip,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { msg ->
                    NextErrorBanner(
                        title = "无法建立会话",
                        message = msg,
                        tone = NextTone.DANGER,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                enabled = !submitting && cookie.isNotBlank(),
                shape = shapes.chip,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(if (submitting) "连接中…" else "验证并连接")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text("取消", color = colors.inkSecondary)
            }
        },
    )
}

/**
 * 内嵌 WebView 完成 Grader 学校 CAS 登录，捕获 `sessionid` 后直连 [TodoService.connectGrader]。
 *
 * 安全不变式：Cookie 仅在内存中传递给 [TodoService.connectGrader]，不打印日志，退出时立即销毁 WebView。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun NextGraderWebLoginDialog(
    service: TodoService,
    onDismiss: () -> Unit,
    onSwitchToCookie: () -> Unit,
    onSuccess: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing

    var loading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val webViewHolder = remember { mutableStateOf<WebView?>(null) }
    val scope = rememberCoroutineScope()
    val currentOnSuccess by rememberUpdatedState(onSuccess)

    fun connect(header: String) {
        if (connecting || done) return
        connecting = true
        error = null
        scope.launch {
            val ok = try {
                service.connectGrader(header)
            } finally {
                connecting = false
            }
            if (ok) {
                done = true
                currentOnSuccess()
            } else {
                error = "已检测到会话 Cookie，但认证校验未通过，请确认已完成 CAS 登录或切换粘贴 Cookie。"
            }
        }
    }

    fun checkCookie() {
        if (connecting || done) return
        val header = runCatching { CookieManager.getInstance().getCookie(GRADER_ORIGIN) }
            .getOrNull()
            .orEmpty()
        if (NextTodoPlanner.hasGraderSession(header)) {
            connect(header)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.canvas,
            contentColor = colors.inkPrimary,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Grader 网页登录",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary,
                        )
                        Text(
                            text = if (connecting) "已捕获会话，正在安全连接…" else "完成学校 CAS 登录后将自动同步作业",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                        )
                    }
                    TextButton(
                        onClick = { webViewHolder.value?.goBack() },
                        enabled = canGoBack && !connecting,
                        contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                    ) {
                        Text("后退", color = colors.inkSecondary)
                    }
                    TextButton(
                        onClick = { webViewHolder.value?.reload() },
                        enabled = !connecting,
                        contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                    ) {
                        Text("刷新", color = colors.primary)
                    }
                    TextButton(
                        onClick = onSwitchToCookie,
                        enabled = !connecting,
                        contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                    ) {
                        Text("Cookie", color = colors.inkSecondary)
                    }
                    TextButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                    ) {
                        Text("关闭", color = colors.inkSecondary)
                    }
                }
                if (loading || connecting) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.primary,
                        trackColor = colors.surfaceSubtle,
                    )
                } else {
                    Spacer(Modifier.height(4.dp))
                }
                error?.let { msg ->
                    NextErrorBanner(
                        modifier = Modifier.padding(
                            horizontal = spacing.pageHorizontal,
                            vertical = spacing.dp8,
                        ),
                        title = "网页连接提示",
                        message = msg,
                        tone = NextTone.WARNING,
                        retryLabel = "切换 Cookie",
                        onRetry = onSwitchToCookie,
                    )
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(
                                    view: WebView,
                                    url: String,
                                    favicon: android.graphics.Bitmap?,
                                ) {
                                    loading = true
                                    error = null
                                }

                                override fun onPageFinished(view: WebView, url: String) {
                                    loading = false
                                    canGoBack = view.canGoBack()
                                    checkCookie()
                                }

                                override fun onReceivedError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    webError: WebResourceError,
                                ) {
                                    if (!request.isForMainFrame) return
                                    loading = false
                                    error = "页面加载受阻：${webError.description}，请检查校园网或点击刷新。"
                                }
                            }
                            webViewHolder.value = this
                            loadUrl("$GRADER_ORIGIN/api/login/sso")
                        }
                    },
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewHolder.value?.let { view ->
                (view.parent as? ViewGroup)?.removeView(view)
                view.stopLoading()
                view.destroy()
            }
        }
    }
}
