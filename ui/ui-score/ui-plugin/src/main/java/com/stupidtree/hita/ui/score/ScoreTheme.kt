package com.stupidtree.hita.ui.score

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
internal data class ScoreTierStyle(
    val container: Color,
    val content: Color,
)

@Immutable
internal data class ScoreExtraPalette(
    val isDark: Boolean,
    val excellent: ScoreTierStyle,
    val good: ScoreTierStyle,
    val fair: ScoreTierStyle,
    val pass: ScoreTierStyle,
    val fail: ScoreTierStyle,
    val chipContainer: Color,
    val chipContent: Color,
    val subtleDivider: Color,
    val emptyEmblemBg: Color,
    val sheetHandle: Color,
    val heroAccentBg: Color,
) {
    fun styleFor(tier: ScoreTier): ScoreTierStyle = when (tier) {
        ScoreTier.EXCELLENT -> excellent
        ScoreTier.GOOD -> good
        ScoreTier.FAIR -> fair
        ScoreTier.PASS -> pass
        ScoreTier.FAIL -> fail
    }
}

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF304FFE),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8ECFF),
    onPrimaryContainer = Color(0xFF1A2CA3),
    secondary = Color(0xFF3C8CE7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3F2FD),
    onSecondaryContainer = Color(0xFF0D47A1),
    background = Color(0xFFF6F7FA),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEEF1F8),
    onSurfaceVariant = Color(0xFF6B7280),
    outline = Color(0xFFCBD4E2),
    outlineVariant = Color(0xFFE5E7EB),
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8197FF),
    onPrimary = Color(0xFF0A164D),
    primaryContainer = Color(0xFF1E2A5E),
    onPrimaryContainer = Color(0xFFDCE2FF),
    secondary = Color(0xFF6BB5FF),
    onSecondary = Color(0xFF072544),
    secondaryContainer = Color(0xFF1A3352),
    onSecondaryContainer = Color(0xFFD3E9FF),
    background = Color(0xFF0B0D12),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF161922),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF222736),
    onSurfaceVariant = Color(0xFF9CA3AF),
    outline = Color(0xFF3B4358),
    outlineVariant = Color(0xFF282E3E),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
)

private val LightExtraPalette = ScoreExtraPalette(
    isDark = false,
    // 继承上游 lite_score_colors.xml (#11304FFE) 的淡蓝靛徽章语义，并按成绩档位细分
    excellent = ScoreTierStyle(container = Color(0x18304FFE), content = Color(0xFF304FFE)),
    good = ScoreTierStyle(container = Color(0x180F766E), content = Color(0xFF0F766E)),
    fair = ScoreTierStyle(container = Color(0x180369A1), content = Color(0xFF0369A1)),
    pass = ScoreTierStyle(container = Color(0x1FD97706), content = Color(0xFFB45309)),
    fail = ScoreTierStyle(container = Color(0x1ADC2626), content = Color(0xFFDC2626)),
    chipContainer = Color(0xFFF0F2F7),
    chipContent = Color(0xFF525866),
    subtleDivider = Color(0x1F000000),
    emptyEmblemBg = Color(0x14304FFE),
    sheetHandle = Color(0xFFD1D5DB),
    heroAccentBg = Color(0x0D304FFE),
)

private val DarkExtraPalette = ScoreExtraPalette(
    isDark = true,
    excellent = ScoreTierStyle(container = Color(0x33304FFE), content = Color(0xFF9AB0FF)),
    good = ScoreTierStyle(container = Color(0x2E14B8A6), content = Color(0xFF5EEAD4)),
    fair = ScoreTierStyle(container = Color(0x2E0EA5E9), content = Color(0xFF7DD3FC)),
    pass = ScoreTierStyle(container = Color(0x2EF59E0B), content = Color(0xFFFCD34D)),
    fail = ScoreTierStyle(container = Color(0x33EF4444), content = Color(0xFFFCA5A5)),
    chipContainer = Color(0xFF232838),
    chipContent = Color(0xFFB3BAC8),
    subtleDivider = Color(0x24FFFFFF),
    emptyEmblemBg = Color(0x26304FFE),
    sheetHandle = Color(0xFF4B5563),
    heroAccentBg = Color(0x1A8197FF),
)

internal val LocalScorePalette = staticCompositionLocalOf { LightExtraPalette }

@Composable
internal fun ScorePluginTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extraPalette = if (darkTheme) DarkExtraPalette else LightExtraPalette
    CompositionLocalProvider(LocalScorePalette provides extraPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
