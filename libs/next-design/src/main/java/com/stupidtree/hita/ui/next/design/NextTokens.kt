package com.stupidtree.hita.ui.next.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stupidtree.hita.api.ThemeTokens

/**
 * 为任意 [TextStyle] 开启等宽数字（Tabular Numerals `tnum`），
 * 确保课表时刻、倒计时、GPA 与成绩列在垂直方向严丝合缝对齐。
 */
fun TextStyle.tabularNums(): TextStyle = copy(fontFeatureSettings = NextTypography.TABULAR_FEATURE)

/**
 * 严谨的 4dp 栅格间距系统（`4 / 8 / 12 / 16 / 20 / 24 dp`）及页面节奏语义别名。
 */
@Immutable
data class NextSpacing(
    val dp4: Dp = 4.dp,
    val dp8: Dp = 8.dp,
    val dp12: Dp = 12.dp,
    val dp16: Dp = 16.dp,
    val dp20: Dp = 20.dp,
    val dp24: Dp = 24.dp,
    val pageHorizontal: Dp = 16.dp,
    val sectionGap: Dp = 16.dp,
    val itemGap: Dp = 12.dp,
    val cardPadding: Dp = 16.dp,
    val heroPadding: Dp = 20.dp,
    /** 为宿主底部悬浮 Dock 预留的安全滚动底边距。 */
    val dockClearance: Dp = 88.dp,
)

/**
 * Squircle 圆角层级（`12 / 16 / 20 / 24 / 28 dp`）。
 */
@Immutable
data class NextRadii(
    val r12: Dp = 12.dp,
    val r16: Dp = 16.dp,
    val r20: Dp = 20.dp,
    val r24: Dp = 24.dp,
    val r28: Dp = 28.dp,
    val chip: Dp = 12.dp,
    val compactCard: Dp = 16.dp,
    val card: Dp = 20.dp,
    val hero: Dp = 24.dp,
    val sheet: Dp = 28.dp,
)

/**
 * 基于 [NextRadii] 派生的圆角几何形状集合。
 */
@Immutable
data class NextShapes(
    val chip: RoundedCornerShape,
    val compactCard: RoundedCornerShape,
    val card: RoundedCornerShape,
    val hero: RoundedCornerShape,
    val sheet: RoundedCornerShape,
    val sheetTop: RoundedCornerShape,
    val pill: RoundedCornerShape = RoundedCornerShape(percent = 50),
) {
    fun toMaterialShapes(): Shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = chip,
        medium = compactCard,
        large = card,
        extraLarge = sheet,
    )

    companion object {
        fun fromRadii(radii: NextRadii): NextShapes = NextShapes(
            chip = RoundedCornerShape(radii.chip),
            compactCard = RoundedCornerShape(radii.compactCard),
            card = RoundedCornerShape(radii.card),
            hero = RoundedCornerShape(radii.hero),
            sheet = RoundedCornerShape(radii.sheet),
            sheetTop = RoundedCornerShape(topStart = radii.sheet, topEnd = radii.sheet),
        )
    }
}

/**
 * 学院期刊级排版阶梯（Editorial Typography）与等宽数字专用字号。
 */
@Immutable
data class NextTypography(
    val materialTypography: Typography = DefaultMaterialTypography,
    val eyebrow: TextStyle = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = TABULAR_FEATURE,
    ),
    val metricHero: TextStyle = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TABULAR_FEATURE,
    ),
    val metricLarge: TextStyle = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = TABULAR_FEATURE,
    ),
    val metricMedium: TextStyle = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = TABULAR_FEATURE,
    ),
    val timeCode: TextStyle = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = TABULAR_FEATURE,
    ),
    val badgeLabel: TextStyle = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = TABULAR_FEATURE,
    ),
) {
    companion object {
        const val TABULAR_FEATURE: String = "tnum"

        val DefaultMaterialTypography: Typography = Typography(
            displaySmall = TextStyle(
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                fontFeatureSettings = TABULAR_FEATURE,
            ),
            headlineMedium = TextStyle(
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            ),
            headlineSmall = TextStyle(
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            ),
            titleLarge = TextStyle(
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            titleMedium = TextStyle(
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            titleSmall = TextStyle(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            bodyLarge = TextStyle(
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Normal,
            ),
            bodyMedium = TextStyle(
                fontSize = 13.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Normal,
            ),
            bodySmall = TextStyle(
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Normal,
            ),
            labelLarge = TextStyle(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = TABULAR_FEATURE,
            ),
            labelMedium = TextStyle(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = TABULAR_FEATURE,
            ),
            labelSmall = TextStyle(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = TABULAR_FEATURE,
            ),
        )
    }
}

/**
 * 经安全裁剪与归一化的宿主外观参数快照。
 */
@Immutable
data class NextResolvedHostTokens(
    val accentPreset: NextAccentPreset,
    val themeStyle: String,
    val fontScale: Float,
    val cardRadiusDp: Float,
    val heroRadiusDp: Float,
    val chipRadiusDp: Float,
    val cardPaddingDp: Float,
    val sectionGapDp: Float,
    val surfaceAlpha: Float,
    val rawGlassAlpha: Float,
)

/**
 * 纯 JVM 可测的宿主 [ThemeTokens] 桥接器：
 * 在尊重宿主 `ThemeController` 圆角/间距/玻璃透明度的同时，施加安全边界以杜绝极端值破坏排版。
 */
object NextTokenResolver {
    const val DEFAULT_STYLE: String = "classic"
    private const val DEFAULT_CORNER_DP = 20f
    private const val DEFAULT_SPACING_DP = 16f

    fun clampFontScale(scale: Float): Float = scale.coerceIn(0.85f, 1.30f)

    fun resolve(
        hostTokens: ThemeTokens? = null,
        colorPresetKey: String? = null,
        themeStyle: String? = null,
        fontScale: Float = 1.0f,
    ): NextResolvedHostTokens {
        val preset = NextAccentPreset.fromHostKey(colorPresetKey)
        val normalizedStyle = themeStyle?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: DEFAULT_STYLE
        val clampedFont = clampFontScale(fontScale)

        // 宿主默认 cornerRadiusDp 常在 12~24 之间；温和向 20dp 基准靠拢并钳制在 [12, 24]
        val baseCardRadius = if (hostTokens != null && hostTokens.cornerRadiusDp > 0f) {
            ((hostTokens.cornerRadiusDp + DEFAULT_CORNER_DP) * 0.5f).coerceIn(12f, 24f)
        } else {
            DEFAULT_CORNER_DP
        }
        val chipRadius = (baseCardRadius - 8f).coerceIn(8f, 14f)
        val heroRadius = (baseCardRadius + 4f).coerceIn(16f, 28f)

        val baseSpacing = if (hostTokens != null && hostTokens.spacingDp > 0f) {
            ((hostTokens.spacingDp + DEFAULT_SPACING_DP) * 0.5f).coerceIn(12f, 20f)
        } else {
            DEFAULT_SPACING_DP
        }

        val rawGlass = (hostTokens?.glassAlpha ?: 1.0f).coerceIn(0f, 1f)
        // 仅在宿主处于 apple_glass 风格时启用受控半透明，保障文字对比度始终 >= AA
        val surfaceAlpha = if (normalizedStyle == "apple_glass") {
            rawGlass.coerceIn(0.82f, 0.96f)
        } else {
            1.0f
        }

        return NextResolvedHostTokens(
            accentPreset = preset,
            themeStyle = normalizedStyle,
            fontScale = clampedFont,
            cardRadiusDp = baseCardRadius,
            heroRadiusDp = heroRadius,
            chipRadiusDp = chipRadius,
            cardPaddingDp = baseSpacing,
            sectionGapDp = baseSpacing,
            surfaceAlpha = surfaceAlpha,
            rawGlassAlpha = rawGlass,
        )
    }

    fun toRadii(resolved: NextResolvedHostTokens): NextRadii = NextRadii(
        r12 = 12.dp,
        r16 = 16.dp,
        r20 = 20.dp,
        r24 = 24.dp,
        r28 = 28.dp,
        chip = resolved.chipRadiusDp.dp,
        compactCard = (resolved.cardRadiusDp - 4f).coerceIn(12f, 20f).dp,
        card = resolved.cardRadiusDp.dp,
        hero = resolved.heroRadiusDp.dp,
        sheet = 28.dp,
    )

    fun toSpacing(resolved: NextResolvedHostTokens): NextSpacing = NextSpacing(
        dp4 = 4.dp,
        dp8 = 8.dp,
        dp12 = 12.dp,
        dp16 = 16.dp,
        dp20 = 20.dp,
        dp24 = 24.dp,
        pageHorizontal = 16.dp,
        sectionGap = resolved.sectionGapDp.dp,
        itemGap = 12.dp,
        cardPadding = resolved.cardPaddingDp.dp,
        heroPadding = (resolved.cardPaddingDp + 4f).coerceAtMost(24f).dp,
        dockClearance = 88.dp,
    )
}
