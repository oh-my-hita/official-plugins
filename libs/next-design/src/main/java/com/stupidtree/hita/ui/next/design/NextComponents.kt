package com.stupidtree.hita.ui.next.design

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 统一页面画布容器：提供暖白宣纸（浅色 `#F7F8FA`）或深邃墨黑（深色 `#0B0F17`）底色。
 */
@Composable
fun NextPageContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = NextDesign.colors
    Surface(
        modifier = modifier.fillMaxSize(),
        color = colors.canvas,
        contentColor = colors.inkPrimary,
        content = content,
    )
}

/**
 * 期刊风格顶栏标题区（适配今日日期眉题、课表周次、学习仪表盘及二级页返回栏）。
 */
@Composable
fun NextEditorialHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingActions: @Composable RowScope.() -> Unit = {},
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val typo = NextDesign.typography

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.pageHorizontal, vertical = spacing.dp12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
    ) {
        if (leadingAction != null) {
            leadingAction()
        }
        Column(
            modifier = Modifier.weight(1f, fill = true),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow,
                    style = typo.eyebrow,
                    color = colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            content = trailingActions,
        )
    }
}

/**
 * 标准 1dp 细线卡片原语（Quiet Craft：零脏阴影，依靠微表面色差与精细边线建立层级）。
 */
@Composable
fun NextCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = NextDesign.shapes.card,
    containerColor: Color = NextDesign.colors.surface,
    contentColor: Color = NextDesign.colors.inkPrimary,
    borderColor: Color = NextDesign.colors.hairlineBorder,
    contentPadding: PaddingValues = PaddingValues(NextDesign.spacing.cardPadding),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(NextDesign.spacing.dp8),
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = border,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                verticalArrangement = verticalArrangement,
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = border,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                verticalArrangement = verticalArrangement,
                content = content,
            )
        }
    }
}

/**
 * 视觉焦点主卡（用于 #8 今日正在进行/下一节课 Hero、#10 学分进度总览、#12 账号身份焦点卡）。
 */
@Composable
fun NextHeroCard(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing
    val typo = NextDesign.typography
    val gradient = Brush.linearGradient(
        colors = listOf(colors.heroGradientStart, colors.heroGradientEnd),
    )

    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.hero)
            .background(brush = gradient, shape = shapes.hero)
            .border(width = 1.dp, color = colors.heroBorder, shape = shapes.hero)
            .then(clickModifier)
            .padding(spacing.heroPadding),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.dp8),
        ) {
            if (!eyebrow.isNullOrBlank() || badge != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (!eyebrow.isNullOrBlank()) {
                        Text(
                            text = eyebrow,
                            style = typo.eyebrow,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    if (badge != null) {
                        Spacer(modifier = Modifier.width(spacing.dp8))
                        badge()
                    }
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (bottomContent != null) {
                Spacer(modifier = Modifier.height(spacing.dp4))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.dp8),
                    content = bottomContent,
                )
            }
        }
    }
}

/**
 * 模块分节标题栏（支持等宽数字计数胶囊与右侧跳转动作，如「查看全部 ›」）。
 */
@Composable
fun NextSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    countText: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = true),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!countText.isNullOrBlank()) {
                        NextPillBadge(
                            label = countText,
                            tone = NextTone.NEUTRAL,
                        )
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        when {
            trailing != null -> trailing()
            !actionLabel.isNullOrBlank() && onActionClick != null -> {
                TextButton(
                    onClick = onActionClick,
                    contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                    )
                }
            }
        }
    }
}

/**
 * 胶囊语义徽章（自动启用 `tnum` 等宽数字，支持语义状态圆点与自定义色值）。
 */
@Composable
fun NextPillBadge(
    label: String,
    modifier: Modifier = Modifier,
    tone: NextTone = NextTone.PRIMARY,
    showDot: Boolean = false,
    containerColor: Color? = null,
    contentColor: Color? = null,
    borderColor: Color? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val toneColors = NextDesign.colors.toneFor(tone)
    val resolvedBg = containerColor ?: toneColors.container
    val resolvedFg = contentColor ?: toneColors.content
    val resolvedBorder = borderColor ?: toneColors.border
    val shape = NextDesign.shapes.pill

    Row(
        modifier = modifier
            .clip(shape)
            .background(color = resolvedBg, shape = shape)
            .border(width = 1.dp, color = resolvedBorder, shape = shape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when {
            leading != null -> leading()
            showDot -> {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(toneColors.accent),
                )
            }
        }
        Text(
            text = label,
            style = NextDesign.typography.badgeLabel,
            color = resolvedFg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 通用横向滚动筛选胶囊条（支持自定义选中判定与计数徽标）。
 */
@Composable
fun <T> NextFilterChipRow(
    items: List<T>,
    isSelected: (T) -> Boolean,
    labelMapper: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    countMapper: ((T) -> String?)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val spacing = NextDesign.spacing
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val selected = isSelected(item)
            val bgColor = if (selected) colors.primaryContainer else colors.surface
            val fgColor = if (selected) colors.onPrimaryContainer else colors.inkSecondary
            val strokeColor = if (selected) colors.primary.copy(alpha = 0.45f) else colors.hairlineBorder
            val countLabel = countMapper?.invoke(item)

            Surface(
                onClick = { onSelect(item) },
                shape = shapes.chip,
                color = bgColor,
                contentColor = fgColor,
                border = BorderStroke(1.dp, strokeColor),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = labelMapper(item),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = fgColor,
                        maxLines = 1,
                    )
                    if (!countLabel.isNullOrBlank()) {
                        Text(
                            text = countLabel,
                            style = NextDesign.typography.badgeLabel,
                            color = if (selected) colors.primary else colors.inkMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 单选横向滚动筛选胶囊条便捷重载。
 */
@Composable
fun <T> NextFilterChipRow(
    items: List<T>,
    selectedItem: T,
    labelMapper: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    countMapper: ((T) -> String?)? = null,
) {
    NextFilterChipRow(
        items = items,
        isSelected = { it == selectedItem },
        labelMapper = labelMapper,
        onSelect = onSelect,
        modifier = modifier,
        countMapper = countMapper,
    )
}

/**
 * 内嵌式分段控制器（如 #10 `成绩与 GPA | 培养方案 | 空教室`）。
 */
@Composable
fun NextSegmentedTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.compactCard)
            .background(colors.surfaceSubtle, shapes.compactCard)
            .border(1.dp, colors.hairlineBorder, shapes.compactCard)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, title ->
            val selected = index == selectedIndex
            Surface(
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f, fill = true),
                shape = shapes.chip,
                color = if (selected) colors.surface else Color.Transparent,
                contentColor = if (selected) colors.inkPrimary else colors.inkSecondary,
                border = if (selected) BorderStroke(1.dp, colors.hairlineBorder) else null,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (selected) colors.inkPrimary else colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 关键学业指标数据砖块（自动启用 `tnum` 等宽数字，供 GPA、加权均分、学分与倒计时栅格复用）。
 */
@Composable
fun NextKpiStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    caption: String? = null,
    tone: NextTone = NextTone.PRIMARY,
) {
    val colors = NextDesign.colors
    val toneColors = colors.toneFor(tone)

    NextCard(
        modifier = modifier,
        shape = NextDesign.shapes.compactCard,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = NextDesign.typography.metricLarge,
                color = colors.inkPrimary,
                maxLines = 1,
            )
            if (!unit.isNullOrBlank()) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = toneColors.content,
                    modifier = Modifier.padding(bottom = 3.dp),
                    maxLines = 1,
                )
            }
        }
        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 零死胡同空状态面板（无课表、未登录教务、无待办作业等场景统一引导）。
 */
@Composable
fun NextEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    icon: (@Composable () -> Unit)? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryActionClick: (() -> Unit)? = null,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    NextCard(
        modifier = modifier,
        containerColor = colors.surface,
        borderColor = colors.hairlineBorder,
        contentPadding = PaddingValues(horizontal = spacing.dp20, vertical = spacing.dp24),
        verticalArrangement = Arrangement.spacedBy(spacing.dp12),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.dp8),
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(shapes.compactCard)
                        .background(colors.primaryTone.container)
                        .border(1.dp, colors.primaryTone.border, shapes.compactCard),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }
            } else if (!eyebrow.isNullOrBlank()) {
                NextPillBadge(
                    label = eyebrow,
                    tone = NextTone.NEUTRAL,
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )

            if ((!actionLabel.isNullOrBlank() && onActionClick != null) ||
                (!secondaryActionLabel.isNullOrBlank() && onSecondaryActionClick != null)
            ) {
                Spacer(modifier = Modifier.height(spacing.dp4))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                        Button(
                            onClick = onActionClick,
                            shape = shapes.chip,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                        ) {
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    if (!secondaryActionLabel.isNullOrBlank() && onSecondaryActionClick != null) {
                        OutlinedButton(
                            onClick = onSecondaryActionClick,
                            shape = shapes.chip,
                            border = BorderStroke(1.dp, colors.outlineStrong),
                        ) {
                            Text(
                                text = secondaryActionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 统一异常与服务降级横幅（支持重试与关闭操作，深浅色对比度均符合 AA 标准）。
 */
@Composable
fun NextErrorBanner(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    tone: NextTone = NextTone.DANGER,
    retryLabel: String = "重试",
    onRetry: (() -> Unit)? = null,
    dismissLabel: String? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val toneColors = NextDesign.colors.toneFor(tone)
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shapes.compactCard,
        color = toneColors.container,
        contentColor = toneColors.content,
        border = BorderStroke(1.dp, toneColors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.dp16, vertical = spacing.dp12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(toneColors.accent),
            )
            Column(
                modifier = Modifier.weight(1f, fill = true),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = toneColors.content,
                )
                if (!message.isNullOrBlank()) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = toneColors.content.copy(alpha = 0.90f),
                    )
                }
            }
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                ) {
                    Text(
                        text = retryLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = toneColors.content,
                    )
                }
            }
            if (!dismissLabel.isNullOrBlank() && onDismiss != null) {
                TextButton(
                    onClick = onDismiss,
                    contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                ) {
                    Text(
                        text = dismissLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = toneColors.content,
                    )
                }
            }
        }
    }
}

/**
 * 单个呼吸骨架色块原语。
 */
@Composable
fun NextSkeletonBlock(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    shape: Shape = NextDesign.shapes.chip,
) {
    val colors = NextDesign.colors
    val transition = rememberInfiniteTransition(label = "next_skeleton_transition")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "next_skeleton_alpha",
    )

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(colors.surfaceMuted.copy(alpha = alpha)),
    )
}

/**
 * 页面级加载骨架占位组件（替代生硬的全屏转圈，保持平静的视觉节奏）。
 */
@Composable
fun NextLoadingSkeleton(
    modifier: Modifier = Modifier,
    showHero: Boolean = true,
    cardCount: Int = 3,
    linesPerCard: Int = 2,
) {
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.itemGap),
    ) {
        if (showHero) {
            NextCard(
                shape = shapes.hero,
                contentPadding = PaddingValues(spacing.heroPadding),
                verticalArrangement = Arrangement.spacedBy(spacing.dp12),
            ) {
                NextSkeletonBlock(
                    modifier = Modifier.fillMaxWidth(0.32f),
                    height = 12.dp,
                )
                NextSkeletonBlock(
                    modifier = Modifier.fillMaxWidth(0.76f),
                    height = 24.dp,
                )
                NextSkeletonBlock(
                    modifier = Modifier.fillMaxWidth(0.54f),
                    height = 14.dp,
                )
            }
        }

        repeat(cardCount.coerceAtLeast(0)) {
            NextCard(
                shape = shapes.card,
                verticalArrangement = Arrangement.spacedBy(spacing.dp12),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NextSkeletonBlock(
                        modifier = Modifier.fillMaxWidth(0.52f),
                        height = 16.dp,
                    )
                    NextSkeletonBlock(
                        modifier = Modifier.width(56.dp),
                        height = 20.dp,
                        shape = shapes.pill,
                    )
                }
                repeat((linesPerCard - 1).coerceAtLeast(0)) { lineIdx ->
                    NextSkeletonBlock(
                        modifier = Modifier.fillMaxWidth(if (lineIdx % 2 == 0) 0.85f else 0.62f),
                        height = 13.dp,
                    )
                }
            }
        }
    }
}

/**
 * 底部抽屉（ModalBottomSheet）统一标题头（支持课程色条指示器、副标题、徽章与关闭操作）。
 */
@Composable
fun NextBottomSheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accentColor: Color? = null,
    badge: (@Composable () -> Unit)? = null,
    dismissLabel: String = "关闭",
    onDismiss: (() -> Unit)? = null,
    showHandle: Boolean = false,
    showDivider: Boolean = true,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.dp12),
    ) {
        if (showHandle) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.dp8),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(shapes.pill)
                        .background(colors.sheetHandle),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.dp20),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
        ) {
            if (accentColor != null) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(34.dp)
                        .clip(shapes.pill)
                        .background(accentColor),
                )
            }

            Column(
                modifier = Modifier.weight(1f, fill = true),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (badge != null) {
                        badge()
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (onDismiss != null) {
                TextButton(
                    onClick = onDismiss,
                    contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                ) {
                    Text(
                        text = dismissLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkSecondary,
                    )
                }
            }
        }

        if (showDivider) {
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.divider,
            )
        }
    }
}
