package com.stupidtree.hita.ui.next.life

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSegmentedTabs
import com.stupidtree.hita.ui.next.design.NextTone

@Composable
internal fun NextLifeAuthDialog(
    currentSession: NextLifeSession,
    currentPolicy: NextLifeSessionPolicy,
    isExchanging: Boolean,
    authError: String?,
    onPolicyChange: (NextLifeSessionPolicy) -> Unit,
    onCasTicketCaptured: (String) -> Unit,
    onManualSubmit: (accessToken: String, sportsCookie: String) -> Unit,
    onSwitchToDemo: () -> Unit,
    onClearAllSessions: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing

    var authTab by remember { mutableIntStateOf(0) }
    var showWebView by remember { mutableStateOf(false) }
    var manualToken by remember { mutableStateOf("") }
    var manualSportsCookie by remember { mutableStateOf("") }
    var webPageStatus by remember { mutableStateOf("等待加载哈工大深圳 CAS 登录页…") }

    Dialog(
        onDismissRequest = {
            if (!isExchanging) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = shapes.hero,
            color = colors.surfaceElevated,
            contentColor = colors.inkPrimary,
            border = BorderStroke(1.dp, colors.hairlineBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.dp20)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.dp12),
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
                            text = "校园生活会话连接",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.inkPrimary,
                        )
                        Text(
                            text = "支持免微信 HITSZ CAS 一键授权或手动粘贴会话",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                        )
                    }
                    NextPillBadge(
                        label = currentSession.mode.label,
                        tone = when (currentSession.mode) {
                            NextLifeSessionMode.CAS -> NextTone.SUCCESS
                            NextLifeSessionMode.MANUAL -> NextTone.PRIMARY
                            NextLifeSessionMode.DEMO -> NextTone.NEUTRAL
                        },
                        showDot = true,
                    )
                }

                NextSegmentedTabs(
                    items = listOf("CAS 登录（推荐）", "手动粘贴会话"),
                    selectedIndex = authTab,
                    onSelect = {
                        if (!isExchanging) {
                            authTab = it
                            if (it != 0) showWebView = false
                        }
                    },
                )

                if (!authError.isNullOrBlank()) {
                    NextErrorBanner(
                        title = "会话连接未完成",
                        message = authError,
                        tone = NextTone.DANGER,
                    )
                }

                if (authTab == 0) {
                    if (isExchanging) {
                        NextCard(
                            containerColor = colors.surfaceSubtle,
                            borderColor = colors.hairlineBorder,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = colors.primary,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "正在换取校园卡与体育中心会话…",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.inkPrimary,
                                    )
                                    Text(
                                        text = "仅向 yktdt.utsz.edu.cn 与 yktwtt.utsz.edu.cn 发起受控请求",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary,
                                    )
                                }
                            }
                        }
                    } else if (!showWebView) {
                        NextCard(
                            containerColor = colors.surfaceSubtle,
                            borderColor = colors.hairlineBorder,
                        ) {
                            Text(
                                text = "免微信 CAS OAuth2 授权",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary,
                            )
                            Text(
                                text = "内嵌 WebView 仅允许访问 yktdt.utsz.edu.cn、ids.hit.edu.cn 与 yktwtt.utsz.edu.cn，不记录密码明文，登录成功后自动提取一次性 ticket 换取会话。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { showWebView = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = shapes.chip,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                ),
                            ) {
                                Text("打开 HITSZ CAS 登录页")
                            }
                        }
                    } else {
                        NextCard(
                            containerColor = colors.surface,
                            borderColor = colors.outlineStrong,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = webPageStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { showWebView = false }) {
                                    Text("收起网页")
                                }
                            }
                            CasOAuthWebView(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(360.dp),
                                onStatusChanged = { webPageStatus = it },
                                onTicketCaptured = { ticket ->
                                    showWebView = false
                                    onCasTicketCaptured(ticket)
                                },
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.dp8),
                    ) {
                        OutlinedTextField(
                            value = manualToken,
                            onValueChange = { manualToken = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("synjones-auth Bearer Token") },
                            placeholder = { Text("粘贴 access_token（自动识别 bearer 前缀）") },
                            singleLine = true,
                            enabled = !isExchanging,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = shapes.chip,
                        )
                        OutlinedTextField(
                            value = manualSportsCookie,
                            onValueChange = { manualSportsCookie = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("yktwtt 体育中心 Cookie（可选）") },
                            placeholder = { Text("留空时将尝试自动联动换取体育中心会话") },
                            singleLine = true,
                            enabled = !isExchanging,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = shapes.chip,
                        )
                        Button(
                            onClick = {
                                onManualSubmit(manualToken, manualSportsCookie)
                            },
                            enabled = !isExchanging && manualToken.trim().isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = shapes.chip,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                        ) {
                            Text(if (isExchanging) "验证中…" else "连接手动会话")
                        }
                    }
                }

                // 会话存储策略开关
                NextCard(
                    containerColor = colors.surfaceSubtle,
                    borderColor = colors.hairlineBorder,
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
                                text = "仅内存临时保留",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary,
                            )
                            Text(
                                text = if (currentPolicy == NextLifeSessionPolicy.MEMORY_ONLY) {
                                    "当前：关闭宿主后自动销毁会话凭据"
                                } else {
                                    "当前：安全保存在插件私有 SharedPreferences"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                            )
                        }
                        Switch(
                            checked = currentPolicy == NextLifeSessionPolicy.MEMORY_ONLY,
                            onCheckedChange = { memoryOnly ->
                                onPolicyChange(
                                    if (memoryOnly) {
                                        NextLifeSessionPolicy.MEMORY_ONLY
                                    } else {
                                        NextLifeSessionPolicy.PRIVATE_PERSISTENT
                                    },
                                )
                            },
                            enabled = !isExchanging,
                        )
                    }
                }

                // 底部动作区
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                manualToken = ""
                                manualSportsCookie = ""
                                showWebView = false
                                onClearAllSessions()
                            },
                            enabled = !isExchanging,
                        ) {
                            Text(
                                text = "清除全部会话",
                                color = colors.dangerTone.content,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        if (currentSession.mode != NextLifeSessionMode.DEMO) {
                            TextButton(
                                onClick = onSwitchToDemo,
                                enabled = !isExchanging,
                            ) {
                                Text("演示模式", color = colors.inkSecondary)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isExchanging,
                        shape = shapes.chip,
                        border = BorderStroke(1.dp, colors.outlineStrong),
                    ) {
                        Text("关闭", color = colors.inkPrimary)
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CasOAuthWebView(
    modifier: Modifier = Modifier,
    onStatusChanged: (String) -> Unit,
    onTicketCaptured: (String) -> Unit,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var captured by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    runCatching {
                        CookieManager.getInstance().setAcceptCookie(true)
                    }
                    webViewClient = object : WebViewClient() {
                        private fun maybeCaptureTicket(url: String?): Boolean {
                            if (url.isNullOrBlank() || captured) return false
                            val ticket = NextLifeHosts.extractCasLoginTransitTicket(url)
                            if (ticket != null) {
                                captured = true
                                stopLoading()
                                onTicketCaptured(ticket)
                                return true
                            }
                            return false
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            if (maybeCaptureTicket(target)) return true
                            if (!NextLifeHosts.isAllowedWebViewUrl(target)) {
                                onStatusChanged("已拦截非白名单跳转")
                                return true
                            }
                            return false
                        }

                        override fun onPageStarted(
                            view: WebView?,
                            url: String?,
                            favicon: Bitmap?,
                        ) {
                            if (!maybeCaptureTicket(url)) {
                                onStatusChanged("正在加载登录流程…")
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (!maybeCaptureTicket(url)) {
                                onStatusChanged("请在页面内完成 HITSZ 统一身份认证")
                            }
                        }

                        override fun doUpdateVisitedHistory(
                            view: WebView?,
                            url: String?,
                            isReload: Boolean,
                        ) {
                            maybeCaptureTicket(url)
                        }
                    }
                    loadUrl(NextLifeHosts.CAS_LOGIN_ENTRY_URL)
                    webViewRef = this
                }
            },
        )
    }
}
