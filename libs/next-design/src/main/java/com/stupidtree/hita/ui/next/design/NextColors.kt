package com.stupidtree.hita.ui.next.design

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * OH-MY-HITA Next 可选主题强调色预设。
 *
 * 与宿主 `ThemeController.colorPreset()`（`classic` / `fresh` / `focus` / `high_contrast`）一一对齐，
 * 同时为 #12 `ui-next-profile` 外观中心提供直接可渲染的色卡预览点阵与标题文案。
 */
enum class NextAccentPreset(
    val hostKey: String,
    val displayName: String,
    val subtitle: String,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightSecondary: Color,
    val lightSecondaryContainer: Color,
    val lightOnSecondaryContainer: Color,
    val lightHeroStart: Color,
    val lightHeroEnd: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkSecondary: Color,
    val darkSecondaryContainer: Color,
    val darkOnSecondaryContainer: Color,
    val darkHeroStart: Color,
    val darkHeroEnd: Color,
) {
    CLASSIC(
        hostKey = "classic",
        displayName = "钴蓝靛 · Cobalt",
        subtitle = "静谧学院主色，清晰现代",
        lightPrimary = Color(0xFF2F5BFF),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE8EEFF),
        lightOnPrimaryContainer = Color(0xFF142B87),
        lightSecondary = Color(0xFF3B6EF6),
        lightSecondaryContainer = Color(0xFFE5EEFF),
        lightOnSecondaryContainer = Color(0xFF15368A),
        lightHeroStart = Color(0xFFEFF4FF),
        lightHeroEnd = Color(0xFFE6ECFF),
        darkPrimary = Color(0xFF7DA2FF),
        darkOnPrimary = Color(0xFF081A52),
        darkPrimaryContainer = Color(0xFF1C2D63),
        darkOnPrimaryContainer = Color(0xFFDCE6FF),
        darkSecondary = Color(0xFF8EB6FF),
        darkSecondaryContainer = Color(0xFF1B325C),
        darkOnSecondaryContainer = Color(0xFFD9E7FF),
        darkHeroStart = Color(0xFF162244),
        darkHeroEnd = Color(0xFF1A203D),
    ),
    FRESH(
        hostKey = "fresh",
        displayName = "青瓷松绿 · Celadon",
        subtitle = "温润松石，舒缓护眼",
        lightPrimary = Color(0xFF0B7A64),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDCFCE7),
        lightOnPrimaryContainer = Color(0xFF064E3B),
        lightSecondary = Color(0xFF0284C7),
        lightSecondaryContainer = Color(0xFFE0F2FE),
        lightOnSecondaryContainer = Color(0xFF0C4A6E),
        lightHeroStart = Color(0xFFECFDF5),
        lightHeroEnd = Color(0xFFE0F2FE),
        darkPrimary = Color(0xFF5EEAD4),
        darkOnPrimary = Color(0xFF042F2E),
        darkPrimaryContainer = Color(0xFF134E4A),
        darkOnPrimaryContainer = Color(0xFFCCFBF1),
        darkSecondary = Color(0xFF7DD3FC),
        darkSecondaryContainer = Color(0xFF0C4A6E),
        darkOnSecondaryContainer = Color(0xFFE0F2FE),
        darkHeroStart = Color(0xFF112E2B),
        darkHeroEnd = Color(0xFF102838),
    ),
    FOCUS(
        hostKey = "focus",
        displayName = "鸢尾暮紫 · Iris",
        subtitle = "沉静专注，适合沉浸研读",
        lightPrimary = Color(0xFF6D28D9),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFEDE9FE),
        lightOnPrimaryContainer = Color(0xFF3B0764),
        lightSecondary = Color(0xFF4F46E5),
        lightSecondaryContainer = Color(0xFFE0E7FF),
        lightOnSecondaryContainer = Color(0xFF1E1B4B),
        lightHeroStart = Color(0xFFF5F3FF),
        lightHeroEnd = Color(0xFFEDE9FE),
        darkPrimary = Color(0xFFC4B5FD),
        darkOnPrimary = Color(0xFF2E1065),
        darkPrimaryContainer = Color(0xFF3B1F7A),
        darkOnPrimaryContainer = Color(0xFFEDE9FE),
        darkSecondary = Color(0xFFA5B4FC),
        darkSecondaryContainer = Color(0xFF282463),
        darkOnSecondaryContainer = Color(0xFFE0E7FF),
        darkHeroStart = Color(0xFF22173D),
        darkHeroEnd = Color(0xFF1B1D42),
    ),
    HIGH_CONTRAST(
        hostKey = "high_contrast",
        displayName = "曜石浓墨 · Obsidian",
        subtitle = "高对比纸墨排版，锐利醒目",
        lightPrimary = Color(0xFF0F172A),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE2E8F0),
        lightOnPrimaryContainer = Color(0xFF020617),
        lightSecondary = Color(0xFF1D4ED8),
        lightSecondaryContainer = Color(0xFFDBEAFE),
        lightOnSecondaryContainer = Color(0xFF1E3A8A),
        lightHeroStart = Color(0xFFF1F5F9),
        lightHeroEnd = Color(0xFFE2E8F0),
        darkPrimary = Color(0xFFF8FAFC),
        darkOnPrimary = Color(0xFF090D16),
        darkPrimaryContainer = Color(0xFF273449),
        darkOnPrimaryContainer = Color(0xFFF8FAFC),
        darkSecondary = Color(0xFF93C5FD),
        darkSecondaryContainer = Color(0xFF1E3A8A),
        darkOnSecondaryContainer = Color(0xFFDBEAFE),
        darkHeroStart = Color(0xFF182232),
        darkHeroEnd = Color(0xFF141E30),
    );

    fun previewDots(darkTheme: Boolean): List<Color> = if (darkTheme) {
        listOf(darkPrimary, darkSecondary, darkPrimaryContainer)
    } else {
        listOf(lightPrimary, lightSecondary, lightPrimaryContainer)
    }

    companion object {
        fun fromHostKey(raw: String?): NextAccentPreset {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.hostKey == normalized } ?: CLASSIC
        }
    }
}

/**
 * 统一语义状态色阶。
 */
enum class NextTone {
    PRIMARY,
    SUCCESS,
    WARNING,
    DANGER,
    NEUTRAL,
}

/**
 * 单个语义色组合：保证 `content` 在 `container` 上满足 WCAG AA (>= 4.5:1) 对比度。
 */
@Immutable
data class NextToneColors(
    val container: Color,
    val content: Color,
    val border: Color,
    val accent: Color,
)

/**
 * 成绩与学业表现语义分档（供 #10 `ui-next-study` 统一调用）。
 */
enum class NextScoreTier(
    val label: String,
    val tone: NextTone,
) {
    EXCELLENT(label = "优秀", tone = NextTone.SUCCESS),
    GOOD(label = "良好", tone = NextTone.PRIMARY),
    PASS(label = "及格", tone = NextTone.WARNING),
    FAIL(label = "待重修", tone = NextTone.DANGER);

    companion object {
        fun fromScore(score: Number): NextScoreTier {
            val value = score.toDouble()
            return when {
                value >= 90.0 -> EXCELLENT
                value >= 80.0 -> GOOD
                value >= 60.0 -> PASS
                else -> FAIL
            }
        }
    }
}

/**
 * 作业 / 实验 DDL 紧急度语义分档（供 #8 `ui-next-today` 与 #11 `ui-next-todo` 共享）。
 */
enum class NextUrgencyLevel(
    val sectionTitle: String,
    val badgeLabel: String,
    val tone: NextTone,
) {
    OVERDUE(
        sectionTitle = "已逾期",
        badgeLabel = "已逾期",
        tone = NextTone.DANGER,
    ),
    URGENT_24H(
        sectionTitle = "24 小时内截止",
        badgeLabel = "紧急",
        tone = NextTone.DANGER,
    ),
    THIS_WEEK(
        sectionTitle = "本周待办",
        badgeLabel = "临近",
        tone = NextTone.WARNING,
    ),
    UPCOMING(
        sectionTitle = "后续计划",
        badgeLabel = "规划中",
        tone = NextTone.PRIMARY,
    ),
    NO_DEADLINE(
        sectionTitle = "无截止时间",
        badgeLabel = "长期",
        tone = NextTone.NEUTRAL,
    ),
    COMPLETED(
        sectionTitle = "已完成",
        badgeLabel = "已完成",
        tone = NextTone.SUCCESS,
    );

    companion object {
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
        private const val MILLIS_PER_WEEK = 7L * MILLIS_PER_DAY

        fun fromDueAt(
            dueAtMillis: Long,
            nowMillis: Long,
            completed: Boolean = false,
        ): NextUrgencyLevel {
            if (completed) return COMPLETED
            if (dueAtMillis <= 0L) return NO_DEADLINE
            val remaining = dueAtMillis - nowMillis
            return when {
                remaining < 0L -> OVERDUE
                remaining <= MILLIS_PER_DAY -> URGENT_24H
                remaining <= MILLIS_PER_WEEK -> THIS_WEEK
                else -> UPCOMING
            }
        }
    }
}

/**
 * 课表课程色板项（Pastel-Ink 矿物墨色系，兼顾浅色温润与深色清晰可读）。
 */
@Immutable
data class NextCourseSwatch(
    val index: Int,
    val name: String,
    val container: Color,
    val content: Color,
    val accentBar: Color,
    val border: Color,
)

/**
 * 8 色学院矿物墨色课表色板与确定性哈希映射工具。
 */
object NextCoursePalette {
    const val SIZE: Int = 8

    private val LightSwatches: List<NextCourseSwatch> = listOf(
        NextCourseSwatch(
            index = 0,
            name = "群青 · Cobalt",
            container = Color(0xFFEBF1FF),
            content = Color(0xFF1D3FA8),
            accentBar = Color(0xFF2F5BFF),
            border = Color(0xFFC9DAFF),
        ),
        NextCourseSwatch(
            index = 1,
            name = "青瓷 · Celadon",
            container = Color(0xFFE6F6F1),
            content = Color(0xFF0B5D4B),
            accentBar = Color(0xFF109878),
            border = Color(0xFFBCE8DC),
        ),
        NextCourseSwatch(
            index = 2,
            name = "杏珀 · Ochre",
            container = Color(0xFFFEF3DF),
            content = Color(0xFF8A4508),
            accentBar = Color(0xFFE58A13),
            border = Color(0xFFFAD8A0),
        ),
        NextCourseSwatch(
            index = 3,
            name = "鸢尾 · Iris",
            container = Color(0xFFF2ECFF),
            content = Color(0xFF5528A8),
            accentBar = Color(0xFF7C4DFF),
            border = Color(0xFFD9CAFF),
        ),
        NextCourseSwatch(
            index = 4,
            name = "丹霞 · Coral",
            container = Color(0xFFFFECEA),
            content = Color(0xFF9C2222),
            accentBar = Color(0xFFE5484D),
            border = Color(0xFFFFC9C4),
        ),
        NextCourseSwatch(
            index = 5,
            name = "晴岚 · Cerulean",
            container = Color(0xFFE5F5FC),
            content = Color(0xFF0B5578),
            accentBar = Color(0xFF0EA5E9),
            border = Color(0xFFB8E4F8),
        ),
        NextCourseSwatch(
            index = 6,
            name = "竹青 · Sage",
            container = Color(0xFFECF6E8),
            content = Color(0xFF285C22),
            accentBar = Color(0xFF469A3C),
            border = Color(0xFFC5E5BA),
        ),
        NextCourseSwatch(
            index = 7,
            name = "桑葚 · Mulberry",
            container = Color(0xFFFBEAF6),
            content = Color(0xFF802060),
            accentBar = Color(0xFFC83E9B),
            border = Color(0xFFF3C6E6),
        ),
    )

    private val DarkSwatches: List<NextCourseSwatch> = listOf(
        NextCourseSwatch(
            index = 0,
            name = "群青 · Cobalt",
            container = Color(0xFF182647),
            content = Color(0xFFB4CAFF),
            accentBar = Color(0xFF7DA2FF),
            border = Color(0xFF2B437A),
        ),
        NextCourseSwatch(
            index = 1,
            name = "青瓷 · Celadon",
            container = Color(0xFF122E28),
            content = Color(0xFF7AEBD1),
            accentBar = Color(0xFF34D399),
            border = Color(0xFF215247),
        ),
        NextCourseSwatch(
            index = 2,
            name = "杏珀 · Ochre",
            container = Color(0xFF332512),
            content = Color(0xFFFCD678),
            accentBar = Color(0xFFFBBF24),
            border = Color(0xFF5C421E),
        ),
        NextCourseSwatch(
            index = 3,
            name = "鸢尾 · Iris",
            container = Color(0xFF271E45),
            content = Color(0xFFD7C6FF),
            accentBar = Color(0xFFA78BFA),
            border = Color(0xFF47367A),
        ),
        NextCourseSwatch(
            index = 4,
            name = "丹霞 · Coral",
            container = Color(0xFF381B20),
            content = Color(0xFFFFB4B8),
            accentBar = Color(0xFFF87171),
            border = Color(0xFF663039),
        ),
        NextCourseSwatch(
            index = 5,
            name = "晴岚 · Cerulean",
            container = Color(0xFF132B3B),
            content = Color(0xFF8CE0FF),
            accentBar = Color(0xFF38BDF8),
            border = Color(0xFF234E6B),
        ),
        NextCourseSwatch(
            index = 6,
            name = "竹青 · Sage",
            container = Color(0xFF1A2E1B),
            content = Color(0xFFA3EA9C),
            accentBar = Color(0xFF68D362),
            border = Color(0xFF2F5431),
        ),
        NextCourseSwatch(
            index = 7,
            name = "桑葚 · Mulberry",
            container = Color(0xFF331B30),
            content = Color(0xFFF7B5E8),
            accentBar = Color(0xFFE879F9),
            border = Color(0xFF5E3158),
        ),
    )

    fun swatches(darkTheme: Boolean): List<NextCourseSwatch> =
        if (darkTheme) DarkSwatches else LightSwatches

    fun swatchAt(index: Int, darkTheme: Boolean): NextCourseSwatch {
        val list = swatches(darkTheme)
        val safeIndex = ((index % SIZE) + SIZE) % SIZE
        return list[safeIndex]
    }

    /**
     * 使用确定性 FNV-1a 32-bit 哈希将 `subjectId.ifBlank { courseName }` 映射到 `0..7`，
     * 保证同一门课在 `#8` 今日与 `#9` 周课表中始终呈现完全相同的色板。
     */
    fun indexForKey(key: String): Int {
        val normalized = key.trim()
        if (normalized.isEmpty()) return 0
        var hash = -0x7ee3623b // 0x811C9DC5u
        for (ch in normalized) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        val unsigned = hash.toLong() and 0xFFFFFFFFL
        return (unsigned % SIZE).toInt()
    }

    fun swatchFor(key: String, darkTheme: Boolean): NextCourseSwatch =
        swatchAt(indexForKey(key), darkTheme)
}

/**
 * OH-MY-HITA Next 完整语义调色板（Refined Academic Editorial / Quiet Craft）。
 */
@Immutable
data class NextColors(
    val isDark: Boolean,
    val accentPreset: NextAccentPreset,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val surfaceMuted: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val hairlineBorder: Color,
    val outlineStrong: Color,
    val divider: Color,
    val sheetHandle: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val heroBorder: Color,
    val primaryTone: NextToneColors,
    val successTone: NextToneColors,
    val warningTone: NextToneColors,
    val dangerTone: NextToneColors,
    val neutralTone: NextToneColors,
) {
    fun toneFor(tone: NextTone): NextToneColors = when (tone) {
        NextTone.PRIMARY -> primaryTone
        NextTone.SUCCESS -> successTone
        NextTone.WARNING -> warningTone
        NextTone.DANGER -> dangerTone
        NextTone.NEUTRAL -> neutralTone
    }

    fun scoreTone(score: Number): NextToneColors =
        toneFor(NextScoreTier.fromScore(score).tone)

    fun urgencyTone(level: NextUrgencyLevel): NextToneColors =
        toneFor(level.tone)

    fun courseSwatch(key: String): NextCourseSwatch =
        NextCoursePalette.swatchFor(key, isDark)

    fun toMaterialColorScheme(): ColorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onPrimary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            background = canvas,
            onBackground = inkPrimary,
            surface = surface,
            onSurface = inkPrimary,
            surfaceVariant = surfaceSubtle,
            onSurfaceVariant = inkSecondary,
            outline = outlineStrong,
            outlineVariant = hairlineBorder,
            error = dangerTone.accent,
            onError = Color(0xFF450A0A),
            errorContainer = dangerTone.container,
            onErrorContainer = dangerTone.content,
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            background = canvas,
            onBackground = inkPrimary,
            surface = surface,
            onSurface = inkPrimary,
            surfaceVariant = surfaceSubtle,
            onSurfaceVariant = inkSecondary,
            outline = outlineStrong,
            outlineVariant = hairlineBorder,
            error = dangerTone.content,
            onError = Color.White,
            errorContainer = dangerTone.container,
            onErrorContainer = dangerTone.content,
        )
    }

    companion object {
        fun light(
            preset: NextAccentPreset = NextAccentPreset.CLASSIC,
            surfaceAlpha: Float = 1f,
        ): NextColors {
            val clampedAlpha = surfaceAlpha.coerceIn(0.78f, 1f)
            val cardSurface = Color(0xFFFFFFFF).copy(alpha = clampedAlpha)
            return NextColors(
                isDark = false,
                accentPreset = preset,
                canvas = Color(0xFFF7F8FA),
                surface = cardSurface,
                surfaceElevated = Color(0xFFFCFCFD),
                surfaceSubtle = Color(0xFFEFF2F7),
                surfaceMuted = Color(0xFFE6EBF3),
                primary = preset.lightPrimary,
                onPrimary = preset.lightOnPrimary,
                primaryContainer = preset.lightPrimaryContainer,
                onPrimaryContainer = preset.lightOnPrimaryContainer,
                secondary = preset.lightSecondary,
                secondaryContainer = preset.lightSecondaryContainer,
                onSecondaryContainer = preset.lightOnSecondaryContainer,
                inkPrimary = Color(0xFF0F172A),
                inkSecondary = Color(0xFF475569),
                inkMuted = Color(0xFF5B6B82),
                hairlineBorder = Color(0xFFE2E8F0),
                outlineStrong = Color(0xFFCBD5E1),
                divider = Color(0xFFE8ECF2),
                sheetHandle = Color(0xFFCBD5E1),
                heroGradientStart = preset.lightHeroStart,
                heroGradientEnd = preset.lightHeroEnd,
                heroBorder = preset.lightPrimary.copy(alpha = 0.20f),
                primaryTone = NextToneColors(
                    container = Color(0xFFEBF0FF),
                    content = Color(0xFF1E40AF),
                    border = Color(0xFFC7D7FE),
                    accent = Color(0xFF2F5BFF),
                ),
                successTone = NextToneColors(
                    container = Color(0xFFE6F7F0),
                    content = Color(0xFF065F46),
                    border = Color(0xFFB6E8D4),
                    accent = Color(0xFF10B981),
                ),
                warningTone = NextToneColors(
                    container = Color(0xFFFEF4E2),
                    content = Color(0xFF92400E),
                    border = Color(0xFFFBD9A0),
                    accent = Color(0xFFF59E0B),
                ),
                dangerTone = NextToneColors(
                    container = Color(0xFFFEECEB),
                    content = Color(0xFF991B1B),
                    border = Color(0xFFFECACA),
                    accent = Color(0xFFEF4444),
                ),
                neutralTone = NextToneColors(
                    container = Color(0xFFEEF2F6),
                    content = Color(0xFF334155),
                    border = Color(0xFFDCE3EC),
                    accent = Color(0xFF64748B),
                ),
            )
        }

        fun dark(
            preset: NextAccentPreset = NextAccentPreset.CLASSIC,
            surfaceAlpha: Float = 1f,
        ): NextColors {
            val clampedAlpha = surfaceAlpha.coerceIn(0.78f, 1f)
            val cardSurface = Color(0xFF131A26).copy(alpha = clampedAlpha)
            return NextColors(
                isDark = true,
                accentPreset = preset,
                canvas = Color(0xFF0B0F17),
                surface = cardSurface,
                surfaceElevated = Color(0xFF182130),
                surfaceSubtle = Color(0xFF1B2433),
                surfaceMuted = Color(0xFF243044),
                primary = preset.darkPrimary,
                onPrimary = preset.darkOnPrimary,
                primaryContainer = preset.darkPrimaryContainer,
                onPrimaryContainer = preset.darkOnPrimaryContainer,
                secondary = preset.darkSecondary,
                secondaryContainer = preset.darkSecondaryContainer,
                onSecondaryContainer = preset.darkOnSecondaryContainer,
                inkPrimary = Color(0xFFF1F5F9),
                inkSecondary = Color(0xFF94A3B8),
                inkMuted = Color(0xFF8596AD),
                hairlineBorder = Color(0xFF222D40),
                outlineStrong = Color(0xFF334155),
                divider = Color(0xFF1E293B),
                sheetHandle = Color(0xFF475569),
                heroGradientStart = preset.darkHeroStart,
                heroGradientEnd = preset.darkHeroEnd,
                heroBorder = preset.darkPrimary.copy(alpha = 0.28f),
                primaryTone = NextToneColors(
                    container = Color(0xFF17254A),
                    content = Color(0xFFA5C0FF),
                    border = Color(0xFF2B4480),
                    accent = Color(0xFF7DA2FF),
                ),
                successTone = NextToneColors(
                    container = Color(0xFF102E25),
                    content = Color(0xFF6EE7B7),
                    border = Color(0xFF1F5746),
                    accent = Color(0xFF34D399),
                ),
                warningTone = NextToneColors(
                    container = Color(0xFF33240E),
                    content = Color(0xFFFCD34D),
                    border = Color(0xFF5C4119),
                    accent = Color(0xFFFBBF24),
                ),
                dangerTone = NextToneColors(
                    container = Color(0xFF381619),
                    content = Color(0xFFFCA5A5),
                    border = Color(0xFF69282D),
                    accent = Color(0xFFF87171),
                ),
                neutralTone = NextToneColors(
                    container = Color(0xFF1C2534),
                    content = Color(0xFFCBD5E1),
                    border = Color(0xFF2E3B52),
                    accent = Color(0xFF94A3B8),
                ),
            )
        }
    }
}
