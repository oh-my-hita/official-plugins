package com.stupidtree.hita.ui.next.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stupidtree.hita.api.ThemeTokens
import com.stupidtree.hita.api.UserProfileSnapshot
import com.stupidtree.hita.ui.next.design.NextAccentPreset
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextHeroCard
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSectionHeader
import com.stupidtree.hita.ui.next.design.NextTone
import com.stupidtree.hita.ui.next.design.tabularNums

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountOverviewSection(
    userServiceAvailable: Boolean,
    profile: UserProfileSnapshot?,
    loginUsername: String,
    loginPassword: String,
    loginLoading: Boolean,
    loginError: String?,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmitLogin: () -> Unit,
    onDismissLoginError: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onRefreshProfile: () -> Unit,
    onRequestLogout: () -> Unit,
    onOpenPluginMarket: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    if (!userServiceAvailable) {
        NextCard(
            modifier = modifier,
            containerColor = colors.surface,
            borderColor = colors.hairlineBorder,
            verticalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "未安装个人主页核心",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(spacing.dp8))
                NextPillBadge(
                    label = "可选扩展",
                    tone = NextTone.NEUTRAL,
                )
            }
            Text(
                text = "当前未检测到 hita.core.user 服务。下方的外观与主题色板中心仍可正常使用；如需管理账号资料，可在插件市场安装「个人主页核心」。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )
            OutlinedButton(
                onClick = onOpenPluginMarket,
                shape = shapes.chip,
                border = BorderStroke(1.dp, colors.outlineStrong),
                contentPadding = PaddingValues(horizontal = spacing.dp16, vertical = spacing.dp8),
            ) {
                Text(
                    text = "前往插件市场",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.inkPrimary,
                )
            }
        }
        return
    }

    if (profile != null) {
        val displayName = remember(profile) {
            NextProfileFormatter.resolveDisplayName(profile.nickname, profile.username, profile.id)
        }
        val monogram = remember(displayName) {
            NextProfileFormatter.resolveAvatarMonogram(displayName)
        }
        val schoolAndId = remember(profile) {
            NextProfileFormatter.formatSchoolAndStudentId(profile.school, profile.studentId)
        }
        val signatureText = remember(profile) {
            NextProfileFormatter.resolveSignature(profile.signature)
        }

        NextHeroCard(
            modifier = modifier,
            eyebrow = "OH-MY-HITA 账号",
            title = displayName,
            subtitle = schoolAndId ?: profile.username?.takeIf { it.isNotBlank() && it != displayName },
            badge = {
                NextPillBadge(
                    label = "已登录",
                    tone = NextTone.SUCCESS,
                    showDot = true,
                )
            },
            bottomContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(colors.primaryContainer)
                            .border(1.5.dp, colors.primary.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = monogram,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.onPrimaryContainer,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = signatureText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (profile.signature.isNullOrBlank()) colors.inkMuted else colors.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val accountHandle = profile.username?.trim()?.takeIf { it.isNotEmpty() }
                        if (accountHandle != null && accountHandle != displayName) {
                            Text(
                                text = "@$accountHandle",
                                style = NextDesign.typography.timeCode,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.dp4))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                    verticalArrangement = Arrangement.spacedBy(spacing.dp8),
                ) {
                    Button(
                        onClick = onOpenEditProfile,
                        shape = shapes.chip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = spacing.dp16, vertical = spacing.dp8),
                    ) {
                        Text(
                            text = "编辑资料",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }

                    OutlinedButton(
                        onClick = onRefreshProfile,
                        shape = shapes.chip,
                        border = BorderStroke(1.dp, colors.outlineStrong),
                        contentPadding = PaddingValues(horizontal = spacing.dp12, vertical = spacing.dp8),
                    ) {
                        Text(
                            text = "刷新状态",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkPrimary,
                            maxLines = 1,
                        )
                    }

                    OutlinedButton(
                        onClick = onRequestLogout,
                        shape = shapes.chip,
                        border = BorderStroke(1.dp, colors.dangerTone.border),
                        contentPadding = PaddingValues(horizontal = spacing.dp12, vertical = spacing.dp8),
                    ) {
                        Text(
                            text = "退出登录",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.dangerTone.content,
                            maxLines = 1,
                        )
                    }
                }
            },
        )
        return
    }

    // Logged out inline login CTA card
    var passwordVisible by remember { mutableStateOf(false) }

    NextHeroCard(
        modifier = modifier,
        eyebrow = "OH-MY-HITA 账号",
        title = "登录个人账号",
        subtitle = "登录后可查看脱敏学号、同步昵称与个性签名；不登录也可直接定制下方外观主题。",
        badge = {
            NextPillBadge(
                label = "未登录",
                tone = NextTone.NEUTRAL,
            )
        },
        bottomContent = {
            OutlinedTextField(
                value = loginUsername,
                onValueChange = onUsernameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("用户名 / 账号") },
                singleLine = true,
                enabled = !loginLoading,
                shape = shapes.chip,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                ),
            )
            OutlinedTextField(
                value = loginPassword,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("密码") },
                singleLine = true,
                enabled = !loginLoading,
                shape = shapes.chip,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    TextButton(
                        onClick = { passwordVisible = !passwordVisible },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (passwordVisible) "隐藏" else "显示",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (!loginLoading && loginUsername.isNotBlank() && loginPassword.isNotBlank()) {
                            onSubmitLogin()
                        }
                    },
                ),
            )

            if (!loginError.isNullOrBlank()) {
                NextErrorBanner(
                    title = "登录未成功",
                    message = loginError,
                    tone = NextTone.DANGER,
                    dismissLabel = "收起",
                    onDismiss = onDismissLoginError,
                )
            }

            Button(
                onClick = onSubmitLogin,
                modifier = Modifier.fillMaxWidth(),
                enabled = !loginLoading && loginUsername.isNotBlank() && loginPassword.isNotBlank(),
                shape = shapes.chip,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                if (loginLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colors.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(spacing.dp8))
                    Text(
                        text = "正在登录…",
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else {
                    Text(
                        text = "登录个人账号",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceCenterSection(
    themeControllerAvailable: Boolean,
    isDarkMode: Boolean,
    activePresetKey: String,
    activeStyleKey: String,
    hostTokens: ThemeTokens?,
    appliedFontScale: Float,
    draftFontScale: Float,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectColorPreset: (NextAccentPreset) -> Unit,
    onSelectThemeStyle: (NextThemeStyleSpec) -> Unit,
    onDraftFontScaleChange: (Float) -> Unit,
    onStepFontScale: (Int) -> Unit,
    onApplyFontScale: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes
    val activePreset = remember(activePresetKey) {
        NextAppearanceModel.resolveColorPreset(activePresetKey)
    }
    val activeStyle = remember(activeStyleKey) {
        NextAppearanceModel.resolveThemeStyle(activeStyleKey)
    }
    val tokensSummary = remember(hostTokens) {
        val corner = hostTokens?.cornerRadiusDp ?: 20f
        val gap = hostTokens?.spacingDp ?: 16f
        val glass = hostTokens?.glassAlpha ?: 1.0f
        NextAppearanceModel.formatThemeTokensSummary(corner, gap, glass)
    }
    val hasPendingFontChange = remember(appliedFontScale, draftFontScale) {
        NextAppearanceModel.hasPendingFontScaleChange(appliedFontScale, draftFontScale)
    }
    val darkForPreview = isDarkMode || isSystemInDarkTheme()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.itemGap),
    ) {
        NextSectionHeader(
            title = "外观与主题中心",
            subtitle = "切换后同步宿主主题，部分参数将刷新当前界面",
            trailing = {
                NextPillBadge(
                    label = if (themeControllerAvailable) "宿主已连接" else "预览模式",
                    tone = if (themeControllerAvailable) NextTone.PRIMARY else NextTone.WARNING,
                    showDot = true,
                )
            },
        )

        if (!themeControllerAvailable) {
            NextErrorBanner(
                title = "未检测到宿主主题服务",
                message = "当前界面仍可本地预览配色与字体效果，但无法写入宿主主题配置。",
                tone = NextTone.WARNING,
            )
        }

        // 1. Dark Mode Toggle Card
        NextCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "深色模式",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary,
                    )
                    Text(
                        text = if (isDarkMode) "当前启用墨黑夜空深色表面，低眩光护眼" else "当前启用暖白宣纸浅色表面，清爽明快",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                }
                Switch(
                    checked = isDarkMode,
                    onCheckedChange = onToggleDarkMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onPrimary,
                        checkedTrackColor = colors.primary,
                    ),
                )
            }
        }

        // 2. Interactive Color Preset Swatch Grid (2x2)
        NextCard(
            verticalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "配色色板",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary,
                    )
                    Text(
                        text = "选择主题主色，影响焦点卡片、按钮与导航高亮",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                }
                Spacer(modifier = Modifier.width(spacing.dp8))
                NextPillBadge(
                    label = activePreset.hostKey,
                    tone = NextTone.PRIMARY,
                )
            }

            val presetRows = remember { NextAppearanceModel.COLOR_PRESETS.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                presetRows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { preset ->
                            val selected = preset == activePreset
                            ColorPresetSwatchTile(
                                preset = preset,
                                darkPreview = darkForPreview,
                                selected = selected,
                                onClick = { onSelectColorPreset(preset) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 3. Theme Style Selector Chips + Live Token Preview Pill
        NextCard(
            verticalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "主题风格",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary,
                    )
                    Text(
                        text = activeStyle.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(spacing.dp8))
                NextPillBadge(
                    label = activeStyle.label,
                    tone = NextTone.PRIMARY,
                )
            }

            // Live tokens() preview pill
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.chip,
                color = colors.surfaceSubtle,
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
                        text = "实时参数",
                        style = NextDesign.typography.badgeLabel,
                        color = colors.inkMuted,
                    )
                    Spacer(modifier = Modifier.width(spacing.dp8))
                    Text(
                        text = tokensSummary,
                        style = NextDesign.typography.timeCode,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                verticalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                NextAppearanceModel.THEME_STYLES.forEach { style ->
                    val selected = style.key == activeStyle.key
                    val bgColor = if (selected) colors.primaryContainer else colors.surfaceSubtle
                    val fgColor = if (selected) colors.onPrimaryContainer else colors.inkPrimary
                    val borderColor = if (selected) colors.primary else colors.hairlineBorder

                    Surface(
                        onClick = { onSelectThemeStyle(style) },
                        shape = shapes.chip,
                        color = bgColor,
                        contentColor = fgColor,
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary),
                                )
                            }
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = fgColor,
                                maxLines = 1,
                            )
                            Text(
                                text = style.tag,
                                style = NextDesign.typography.badgeLabel,
                                color = if (selected) colors.primary else colors.inkMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 4. Font Scale Stepper + Slider + Live Typography Preview + Apply CTA
        NextCard(
            verticalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "字体缩放",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary,
                    )
                    Text(
                        text = "支持 0.85x – 1.30x 精细调节，应用后同步全局界面",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                }
                Spacer(modifier = Modifier.width(spacing.dp8))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NextPillBadge(
                        label = NextAppearanceModel.formatFontScale(draftFontScale),
                        tone = if (hasPendingFontChange) NextTone.WARNING else NextTone.PRIMARY,
                    )
                    NextPillBadge(
                        label = NextAppearanceModel.fontScaleLevelLabel(draftFontScale),
                        tone = NextTone.NEUTRAL,
                    )
                }
            }

            // Stepper + Slider Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                OutlinedButton(
                    onClick = { onStepFontScale(-1) },
                    enabled = draftFontScale > NextAppearanceModel.FONT_SCALE_MIN + 0.001f,
                    shape = shapes.chip,
                    border = BorderStroke(1.dp, colors.outlineStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "A-",
                        style = MaterialTheme.typography.labelLarge.tabularNums(),
                        color = colors.inkPrimary,
                    )
                }

                Slider(
                    value = draftFontScale,
                    onValueChange = { onDraftFontScaleChange(NextAppearanceModel.clampFontScale(it)) },
                    valueRange = NextAppearanceModel.FONT_SCALE_MIN..NextAppearanceModel.FONT_SCALE_MAX,
                    steps = NextAppearanceModel.FONT_SCALE_SLIDER_STEPS,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.primary,
                        activeTrackColor = colors.primary,
                        inactiveTrackColor = colors.surfaceMuted,
                    ),
                )

                OutlinedButton(
                    onClick = { onStepFontScale(1) },
                    enabled = draftFontScale < NextAppearanceModel.FONT_SCALE_MAX - 0.001f,
                    shape = shapes.chip,
                    border = BorderStroke(1.dp, colors.outlineStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "A+",
                        style = MaterialTheme.typography.labelLarge.tabularNums(),
                        color = colors.inkPrimary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "0.85x 紧凑",
                    style = NextDesign.typography.badgeLabel,
                    color = colors.inkMuted,
                )
                Text(
                    text = "1.00x 标准",
                    style = NextDesign.typography.badgeLabel,
                    color = colors.inkMuted,
                )
                Text(
                    text = "1.30x 超大",
                    style = NextDesign.typography.badgeLabel,
                    color = colors.inkMuted,
                )
            }

            // Live Typography Preview Card
            val relativePreviewScale = remember(draftFontScale, appliedFontScale) {
                val base = appliedFontScale.coerceAtLeast(0.5f)
                (draftFontScale / base).coerceIn(0.65f, 1.55f)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.compactCard,
                color = colors.surfaceSubtle,
                border = BorderStroke(1.dp, colors.hairlineBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.dp12),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "排版实时预览",
                        style = NextDesign.typography.eyebrow,
                        color = colors.primary,
                    )
                    Text(
                        text = "高等数学（工科）· 第 3–4 节",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (15f * relativePreviewScale).sp,
                            lineHeight = (21f * relativePreviewScale).sp,
                        ),
                        color = colors.inkPrimary,
                    )
                    Text(
                        text = "08:00–09:45 · 正心楼 304 · 清晰舒适的学院阅读体验",
                        style = MaterialTheme.typography.bodyMedium.tabularNums().copy(
                            fontSize = (13f * relativePreviewScale).sp,
                            lineHeight = (19f * relativePreviewScale).sp,
                        ),
                        color = colors.inkSecondary,
                    )
                }
            }

            // Apply / Reset CTA row
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                verticalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                Button(
                    onClick = { onApplyFontScale(draftFontScale) },
                    enabled = hasPendingFontChange,
                    shape = shapes.chip,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = spacing.dp16, vertical = spacing.dp8),
                ) {
                    Text(
                        text = if (hasPendingFontChange) {
                            "应用 ${NextAppearanceModel.formatFontScale(draftFontScale)}"
                        } else {
                            "已应用当前字号"
                        },
                        style = MaterialTheme.typography.labelLarge.tabularNums(),
                        maxLines = 1,
                    )
                }

                TextButton(
                    onClick = {
                        onDraftFontScaleChange(NextAppearanceModel.FONT_SCALE_DEFAULT)
                        if (NextAppearanceModel.hasPendingFontScaleChange(
                                appliedFontScale,
                                NextAppearanceModel.FONT_SCALE_DEFAULT,
                            )
                        ) {
                            onApplyFontScale(NextAppearanceModel.FONT_SCALE_DEFAULT)
                        }
                    },
                    enabled = NextAppearanceModel.hasPendingFontScaleChange(
                        draftFontScale,
                        NextAppearanceModel.FONT_SCALE_DEFAULT,
                    ) || NextAppearanceModel.hasPendingFontScaleChange(
                        appliedFontScale,
                        NextAppearanceModel.FONT_SCALE_DEFAULT,
                    ),
                    contentPadding = PaddingValues(horizontal = spacing.dp12, vertical = spacing.dp8),
                ) {
                    Text(
                        text = "恢复默认 1.00x",
                        style = MaterialTheme.typography.labelLarge.tabularNums(),
                        color = colors.inkSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorPresetSwatchTile(
    preset: NextAccentPreset,
    darkPreview: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val dots = remember(preset, darkPreview) { preset.previewDots(darkPreview) }
    val bgColor = if (selected) colors.primaryContainer.copy(alpha = 0.48f) else colors.surfaceSubtle
    val borderWidth = if (selected) 2.dp else 1.dp
    val borderColor = if (selected) colors.primary else colors.hairlineBorder

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 98.dp),
        shape = shapes.compactCard,
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    dots.forEach { dotColor ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(1.dp, Color.Black.copy(alpha = 0.12f), CircleShape),
                        )
                    }
                }
                if (selected) {
                    Text(
                        text = "当前",
                        style = NextDesign.typography.badgeLabel,
                        color = colors.primary,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preset.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = preset.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EcosystemHealthSection(
    summary: NextServiceHealthSummary,
    onOpenPluginMarket: () -> Unit,
    onRecheckServices: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes
    val overallTone = when {
        summary.availableCount == summary.totalCount && summary.totalCount > 0 -> NextTone.SUCCESS
        summary.isAllRequiredHealthy -> NextTone.PRIMARY
        else -> NextTone.WARNING
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.itemGap),
    ) {
        NextSectionHeader(
            title = "OH-MY-HITA Next 生态",
            subtitle = "核心服务连接状态与插件管理入口",
            countText = "${summary.availableCount}/${summary.totalCount}",
        )

        NextCard(
            verticalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "OH-MY-HITA Next 原创整合包",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "API 15 · Compose 1.9.4 · 4-Tab 学院视觉体系",
                        style = NextDesign.typography.timeCode,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(spacing.dp8))
                NextPillBadge(
                    label = summary.statusLabel,
                    tone = overallTone,
                    showDot = true,
                )
            }

            HorizontalDivider(thickness = 1.dp, color = colors.divider)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                summary.items.forEachIndexed { index, item ->
                    ServiceHealthRow(item = item)
                    if (index < summary.items.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = colors.divider.copy(alpha = 0.65f))
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = colors.divider)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                verticalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                Button(
                    onClick = onOpenPluginMarket,
                    shape = shapes.chip,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = spacing.dp16, vertical = spacing.dp8),
                ) {
                    Text(
                        text = "打开插件市场",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }

                OutlinedButton(
                    onClick = onRecheckServices,
                    shape = shapes.chip,
                    border = BorderStroke(1.dp, colors.outlineStrong),
                    contentPadding = PaddingValues(horizontal = spacing.dp12, vertical = spacing.dp8),
                ) {
                    Text(
                        text = "重新自检",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ServiceHealthRow(item: NextServiceHealthItem) {
    val colors = NextDesign.colors
    val badgeTone = when {
        item.available -> NextTone.SUCCESS
        item.tier == NextServiceTier.OPTIONAL -> NextTone.NEUTRAL
        else -> NextTone.WARNING
    }
    val badgeLabel = if (item.available) "已连接" else "未安装"

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${item.capabilityHint} · ${item.tier.label}",
                style = NextDesign.typography.timeCode,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        NextPillBadge(
            label = badgeLabel,
            tone = badgeTone,
            showDot = true,
        )
    }
}
