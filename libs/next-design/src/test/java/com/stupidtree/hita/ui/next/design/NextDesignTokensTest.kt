package com.stupidtree.hita.ui.next.design

import androidx.compose.ui.graphics.Color
import com.stupidtree.hita.api.ThemeTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class NextDesignTokensTest {

    private fun channelLinear(c: Float): Double {
        val v = c.toDouble().coerceIn(0.0, 1.0)
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * channelLinear(color.red) +
            0.7152 * channelLinear(color.green) +
            0.0722 * channelLinear(color.blue)

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun lightAndDarkSurfaceInksMeetWcagAaContrast() {
        for (preset in NextAccentPreset.entries) {
            val light = NextColors.light(preset)
            val dark = NextColors.dark(preset)

            assertTrue(
                "Light inkPrimary on canvas < 12:1 for $preset",
                contrastRatio(light.inkPrimary, light.canvas) >= 12.0,
            )
            assertTrue(
                "Light inkSecondary on surface < 4.5:1 for $preset",
                contrastRatio(light.inkSecondary, light.surface) >= 4.5,
            )
            assertTrue(
                "Light inkMuted on canvas < 4.5:1 for $preset",
                contrastRatio(light.inkMuted, light.canvas) >= 4.5,
            )

            assertTrue(
                "Dark inkPrimary on canvas < 12:1 for $preset",
                contrastRatio(dark.inkPrimary, dark.canvas) >= 12.0,
            )
            assertTrue(
                "Dark inkSecondary on surface < 4.5:1 for $preset",
                contrastRatio(dark.inkSecondary, dark.surface) >= 4.5,
            )
            assertTrue(
                "Dark inkMuted on surface < 4.5:1 for $preset",
                contrastRatio(dark.inkMuted, dark.surface) >= 4.5,
            )

            assertTrue(
                "Light onPrimary on primary < 4.5:1 for $preset",
                contrastRatio(light.onPrimary, light.primary) >= 4.5,
            )
            assertTrue(
                "Light onPrimaryContainer on primaryContainer < 4.5:1 for $preset",
                contrastRatio(light.onPrimaryContainer, light.primaryContainer) >= 4.5,
            )
            assertTrue(
                "Dark onPrimary on primary < 4.5:1 for $preset",
                contrastRatio(dark.onPrimary, dark.primary) >= 4.5,
            )
            assertTrue(
                "Dark onPrimaryContainer on primaryContainer < 4.5:1 for $preset",
                contrastRatio(dark.onPrimaryContainer, dark.primaryContainer) >= 4.5,
            )
        }
    }

    @Test
    fun semanticTonesMeetWcagAaInBothLightAndDark() {
        val light = NextColors.light()
        val dark = NextColors.dark()

        for (tone in NextTone.entries) {
            val lt = light.toneFor(tone)
            val dt = dark.toneFor(tone)
            val lightContrast = contrastRatio(lt.content, lt.container)
            val darkContrast = contrastRatio(dt.content, dt.container)
            assertTrue(
                "Light tone $tone contrast too low: $lightContrast",
                lightContrast >= 4.5,
            )
            assertTrue(
                "Dark tone $tone contrast too low: $darkContrast",
                darkContrast >= 4.5,
            )
        }
    }

    @Test
    fun allEightCourseSwatchesAreLegibleInLightAndDark() {
        assertEquals(8, NextCoursePalette.swatches(darkTheme = false).size)
        assertEquals(8, NextCoursePalette.swatches(darkTheme = true).size)

        for (i in 0 until NextCoursePalette.SIZE) {
            val lightSwatch = NextCoursePalette.swatchAt(i, darkTheme = false)
            val darkSwatch = NextCoursePalette.swatchAt(i, darkTheme = true)
            val lc = contrastRatio(lightSwatch.content, lightSwatch.container)
            val dc = contrastRatio(darkSwatch.content, darkSwatch.container)
            assertTrue(
                "Light course swatch #$i (${lightSwatch.name}) contrast $lc < 4.5",
                lc >= 4.5,
            )
            assertTrue(
                "Dark course swatch #$i (${darkSwatch.name}) contrast $dc < 4.5",
                dc >= 4.5,
            )
        }
    }

    @Test
    fun coursePaletteHashIsDeterministicAndSafeOnEdgeInputs() {
        assertEquals(0, NextCoursePalette.indexForKey(""))
        assertEquals(0, NextCoursePalette.indexForKey("   "))
        assertEquals(
            NextCoursePalette.indexForKey("COMP3011"),
            NextCoursePalette.indexForKey("  COMP3011 "),
        )
        assertEquals(5, NextCoursePalette.swatchAt(-3, darkTheme = false).index)
        assertEquals(2, NextCoursePalette.swatchAt(10, darkTheme = true).index)

        val sampleCourses = listOf(
            "高等数学A",
            "线性代数",
            "数据结构与算法",
            "计算机组成原理",
            "操作系统",
            "计算机网络",
            "编译原理",
            "人工智能导论",
            "大学物理实验",
            "毛泽东思想和中国特色社会主义理论体系概论",
        )
        val indices = sampleCourses.map { NextCoursePalette.indexForKey(it) }
        assertTrue(indices.all { it in 0 until NextCoursePalette.SIZE })
        assertTrue("Expected >= 4 distinct course colors across 10 courses", indices.toSet().size >= 4)
    }

    @Test
    fun scoreTierAndUrgencyMappingMatchCampusRules() {
        assertEquals(NextScoreTier.EXCELLENT, NextScoreTier.fromScore(96))
        assertEquals(NextScoreTier.EXCELLENT, NextScoreTier.fromScore(90.0))
        assertEquals(NextScoreTier.GOOD, NextScoreTier.fromScore(89.5))
        assertEquals(NextScoreTier.GOOD, NextScoreTier.fromScore(80))
        assertEquals(NextScoreTier.PASS, NextScoreTier.fromScore(79))
        assertEquals(NextScoreTier.PASS, NextScoreTier.fromScore(60))
        assertEquals(NextScoreTier.FAIL, NextScoreTier.fromScore(59))

        val now = 1_700_000_000_000L
        val hour = 3_600_000L
        assertEquals(
            NextUrgencyLevel.COMPLETED,
            NextUrgencyLevel.fromDueAt(now - hour, now, completed = true),
        )
        assertEquals(
            NextUrgencyLevel.NO_DEADLINE,
            NextUrgencyLevel.fromDueAt(0L, now, completed = false),
        )
        assertEquals(
            NextUrgencyLevel.OVERDUE,
            NextUrgencyLevel.fromDueAt(now - 1_000L, now),
        )
        assertEquals(
            NextUrgencyLevel.URGENT_24H,
            NextUrgencyLevel.fromDueAt(now + 12 * hour, now),
        )
        assertEquals(
            NextUrgencyLevel.THIS_WEEK,
            NextUrgencyLevel.fromDueAt(now + 72 * hour, now),
        )
        assertEquals(
            NextUrgencyLevel.UPCOMING,
            NextUrgencyLevel.fromDueAt(now + 10 * 24 * hour, now),
        )
    }

    @Test
    fun tokenResolverClampsHostTokensAndHonorsTabularTypography() {
        val defaultResolved = NextTokenResolver.resolve()
        assertEquals(NextAccentPreset.CLASSIC, defaultResolved.accentPreset)
        assertEquals(20f, defaultResolved.cardRadiusDp, 0.01f)
        assertEquals(16f, defaultResolved.cardPaddingDp, 0.01f)
        assertEquals(1.0f, defaultResolved.surfaceAlpha, 0.001f)

        val glassResolved = NextTokenResolver.resolve(
            hostTokens = ThemeTokens(cornerRadiusDp = 40f, spacingDp = 4f, glassAlpha = 0.35f),
            colorPresetKey = "FRESH",
            themeStyle = "apple_glass",
            fontScale = 2.0f,
        )
        assertEquals(NextAccentPreset.FRESH, glassResolved.accentPreset)
        assertEquals(24f, glassResolved.cardRadiusDp, 0.01f)
        assertEquals(28f, glassResolved.heroRadiusDp, 0.01f)
        assertEquals(12f, glassResolved.cardPaddingDp, 0.01f)
        assertEquals(0.82f, glassResolved.surfaceAlpha, 0.001f)
        assertEquals(1.30f, glassResolved.fontScale, 0.001f)

        assertEquals(NextAccentPreset.CLASSIC, NextAccentPreset.fromHostKey("unknown-preset"))

        val typo = NextTypography()
        assertEquals("tnum", typo.metricHero.fontFeatureSettings)
        assertEquals("tnum", typo.metricLarge.fontFeatureSettings)
        assertEquals("tnum", typo.timeCode.fontFeatureSettings)
        assertEquals("tnum", typo.badgeLabel.fontFeatureSettings)
    }
}
