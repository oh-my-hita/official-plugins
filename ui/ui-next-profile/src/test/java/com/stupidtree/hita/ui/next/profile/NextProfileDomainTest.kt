package com.stupidtree.hita.ui.next.profile

import com.stupidtree.hita.ui.next.design.NextAccentPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextProfileDomainTest {

    // --- 1. Profile display name, monogram & privacy masking ---

    @Test
    fun resolveDisplayName_prefersNicknameThenUsernameThenIdThenFallback() {
        assertEquals("林同学", NextProfileFormatter.resolveDisplayName("  林同学 ", "lin_user", "u1"))
        assertEquals("lin_user", NextProfileFormatter.resolveDisplayName("   ", "lin_user", "u1"))
        assertEquals("u1", NextProfileFormatter.resolveDisplayName(null, "", " u1 "))
        assertEquals(
            NextProfileFormatter.DEFAULT_DISPLAY_NAME,
            NextProfileFormatter.resolveDisplayName(null, "  ", ""),
        )
    }

    @Test
    fun resolveAvatarMonogram_extractsUppercasedInitialOrCjk() {
        assertEquals("A", NextProfileFormatter.resolveAvatarMonogram("alice"))
        assertEquals("B", NextProfileFormatter.resolveAvatarMonogram("  bob"))
        assertEquals("陈", NextProfileFormatter.resolveAvatarMonogram("陈同学"))
        assertEquals(
            NextProfileFormatter.DEFAULT_MONOGRAM,
            NextProfileFormatter.resolveAvatarMonogram("   "),
        )
        assertEquals(
            NextProfileFormatter.DEFAULT_MONOGRAM,
            NextProfileFormatter.resolveAvatarMonogram(null),
        )
    }

    @Test
    fun maskStudentId_hidesMiddleDigitsAcrossLengths() {
        assertNull(NextProfileFormatter.maskStudentId(null))
        assertNull(NextProfileFormatter.maskStudentId("   "))
        assertEquals("*", NextProfileFormatter.maskStudentId("7"))
        assertEquals("**", NextProfileFormatter.maskStudentId("42"))
        assertEquals("1*3", NextProfileFormatter.maskStudentId("123"))
        assertEquals("1**4", NextProfileFormatter.maskStudentId("1234"))
        assertEquals("90*23", NextProfileFormatter.maskStudentId("90123"))
        assertEquals("90**34", NextProfileFormatter.maskStudentId("901234"))

        val syntheticId = "S209900042"
        val masked = NextProfileFormatter.maskStudentId(syntheticId)
        assertEquals("S20*****42", masked)
        assertEquals(syntheticId.length, masked?.length)
        assertNotEquals(syntheticId, masked)
    }

    @Test
    fun formatSchoolAndStudentId_combinesNonBlankPartsCleanly() {
        assertEquals(
            "计算机学院 · 学号 S20*****42",
            NextProfileFormatter.formatSchoolAndStudentId("计算机学院", "S209900042"),
        )
        assertEquals(
            "计算机学院",
            NextProfileFormatter.formatSchoolAndStudentId(" 计算机学院 ", ""),
        )
        assertEquals(
            "学号 S20*****42",
            NextProfileFormatter.formatSchoolAndStudentId(null, "S209900042"),
        )
        assertNull(NextProfileFormatter.formatSchoolAndStudentId("  ", null))
    }

    @Test
    fun resolveSignature_fallsBackWhenBlank() {
        assertEquals("好好学习，天天向上", NextProfileFormatter.resolveSignature(" 好好学习，天天向上 "))
        assertEquals(NextProfileFormatter.DEFAULT_SIGNATURE, NextProfileFormatter.resolveSignature("  "))
        assertEquals(NextProfileFormatter.DEFAULT_SIGNATURE, NextProfileFormatter.resolveSignature(null))
    }

    // --- 2. Font scale clamping, stepping & formatting ---

    @Test
    fun clampFontScale_enforcesBoundsAndHandlesNonFiniteValues() {
        assertEquals(0.85f, NextAppearanceModel.clampFontScale(0.40f), 0.0001f)
        assertEquals(0.85f, NextAppearanceModel.clampFontScale(0.85f), 0.0001f)
        assertEquals(1.05f, NextAppearanceModel.clampFontScale(1.0499999f), 0.0001f)
        assertEquals(1.30f, NextAppearanceModel.clampFontScale(1.30f), 0.0001f)
        assertEquals(1.30f, NextAppearanceModel.clampFontScale(2.50f), 0.0001f)
        assertEquals(1.00f, NextAppearanceModel.clampFontScale(Float.NaN), 0.0001f)
        assertEquals(1.00f, NextAppearanceModel.clampFontScale(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(1.00f, NextAppearanceModel.clampFontScale(Float.NEGATIVE_INFINITY), 0.0001f)
    }

    @Test
    fun stepFontScale_incrementsDecrementsAndClampsAtBoundaries() {
        assertEquals(1.05f, NextAppearanceModel.stepFontScale(1.00f, +1), 0.0001f)
        assertEquals(0.95f, NextAppearanceModel.stepFontScale(1.00f, -1), 0.0001f)
        assertEquals(0.85f, NextAppearanceModel.stepFontScale(0.85f, -1), 0.0001f)
        assertEquals(1.30f, NextAppearanceModel.stepFontScale(1.30f, +1), 0.0001f)
        assertEquals(1.15f, NextAppearanceModel.stepFontScale(1.00f, +3), 0.0001f)
    }

    @Test
    fun formatFontScaleAndLabels_produceExpectedStrings() {
        assertEquals("0.85x", NextAppearanceModel.formatFontScale(0.50f))
        assertEquals("1.00x", NextAppearanceModel.formatFontScale(1.0f))
        assertEquals("1.30x", NextAppearanceModel.formatFontScale(1.9f))

        assertEquals("紧凑", NextAppearanceModel.fontScaleLevelLabel(0.85f))
        assertEquals("标准", NextAppearanceModel.fontScaleLevelLabel(1.00f))
        assertEquals("舒适", NextAppearanceModel.fontScaleLevelLabel(1.15f))
        assertEquals("大字", NextAppearanceModel.fontScaleLevelLabel(1.20f))
        assertEquals("超大", NextAppearanceModel.fontScaleLevelLabel(1.30f))

        assertFalse(NextAppearanceModel.hasPendingFontScaleChange(1.00f, 1.00f))
        assertTrue(NextAppearanceModel.hasPendingFontScaleChange(1.00f, 1.05f))
    }

    // --- 3. Color presets, theme styles & token summary ---

    @Test
    fun colorPresets_coverAllFourHostKeysAndFallbackToClassic() {
        assertEquals(
            listOf("classic", "fresh", "focus", "high_contrast"),
            NextAppearanceModel.COLOR_PRESETS.map { it.hostKey },
        )
        assertEquals(NextAccentPreset.CLASSIC, NextAppearanceModel.resolveColorPreset("classic"))
        assertEquals(NextAccentPreset.FRESH, NextAppearanceModel.resolveColorPreset(" FRESH "))
        assertEquals(NextAccentPreset.FOCUS, NextAppearanceModel.resolveColorPreset("focus"))
        assertEquals(NextAccentPreset.HIGH_CONTRAST, NextAppearanceModel.resolveColorPreset("high_contrast"))
        assertEquals(NextAccentPreset.CLASSIC, NextAppearanceModel.resolveColorPreset("unknown_preset"))
        assertEquals(NextAccentPreset.CLASSIC, NextAppearanceModel.resolveColorPreset(null))
    }

    @Test
    fun themeStyles_coverAllSevenHostStylesAndFallbackToClassic() {
        val expectedKeys = listOf(
            "classic",
            "apple_glass",
            "cyber",
            "sora_cloud",
            "p5",
            "deep_space",
            "sumi",
        )
        assertEquals(expectedKeys, NextAppearanceModel.THEME_STYLES.map { it.key })
        NextAppearanceModel.THEME_STYLES.forEach { style ->
            assertTrue(style.label.isNotBlank())
            assertTrue(style.description.isNotBlank())
            assertTrue(style.tag.isNotBlank())
        }
        assertEquals("apple_glass", NextAppearanceModel.resolveThemeStyle(" APPLE_GLASS ").key)
        assertEquals("sumi", NextAppearanceModel.resolveThemeStyle("sumi").key)
        assertEquals("classic", NextAppearanceModel.resolveThemeStyle("nonexistent").key)
        assertEquals("classic", NextAppearanceModel.resolveThemeStyle(null).key)
    }

    @Test
    fun formatThemeTokensSummary_formatsAndClampsEdgeValues() {
        assertEquals(
            "圆角 20dp · 间距 16dp · 玻璃 0.88",
            NextAppearanceModel.formatThemeTokensSummary(20f, 16f, 0.88f),
        )
        assertEquals(
            "圆角 0dp · 间距 0dp · 玻璃 1.00",
            NextAppearanceModel.formatThemeTokensSummary(-5f, -2f, 2.5f),
        )
        assertEquals(
            "圆角 20dp · 间距 16dp · 玻璃 1.00",
            NextAppearanceModel.formatThemeTokensSummary(Float.NaN, Float.POSITIVE_INFINITY, Float.NaN),
        )
    }

    // --- 4. Ecosystem & core service health aggregation ---

    @Test
    fun serviceHealthAggregator_reportsAllReadyWhenAllSixServicesAvailable() {
        val items = sampleServices(
            timetable = true,
            eas = true,
            todo = true,
            user = true,
            resource = true,
            theme = true,
        )
        val summary = NextServiceHealthAggregator.summarize(items)
        assertEquals(6, summary.totalCount)
        assertEquals(6, summary.availableCount)
        assertEquals(0, summary.requiredMissingCount)
        assertEquals(0, summary.optionalMissingCount)
        assertTrue(summary.isAllRequiredHealthy)
        assertEquals("全部就绪", summary.statusLabel)
    }

    @Test
    fun serviceHealthAggregator_reportsCoreReadyWhenOnlyOptionalMissing() {
        val items = sampleServices(
            timetable = true,
            eas = true,
            todo = true,
            user = false,
            resource = false,
            theme = true,
        )
        val summary = NextServiceHealthAggregator.summarize(items)
        assertEquals(6, summary.totalCount)
        assertEquals(4, summary.availableCount)
        assertEquals(0, summary.requiredMissingCount)
        assertEquals(2, summary.optionalMissingCount)
        assertTrue(summary.isAllRequiredHealthy)
        assertEquals("核心就绪", summary.statusLabel)
    }

    @Test
    fun serviceHealthAggregator_reportsMissingRequiredCount() {
        val items = sampleServices(
            timetable = false,
            eas = true,
            todo = false,
            user = true,
            resource = true,
            theme = true,
        )
        val summary = NextServiceHealthAggregator.summarize(items)
        assertEquals(4, summary.availableCount)
        assertEquals(2, summary.requiredMissingCount)
        assertFalse(summary.isAllRequiredHealthy)
        assertEquals("缺 2 项核心", summary.statusLabel)
    }

    @Test
    fun serviceHealthAggregator_handlesEmptyServiceList() {
        val summary = NextServiceHealthAggregator.summarize(emptyList())
        assertEquals(0, summary.totalCount)
        assertEquals(0, summary.availableCount)
        assertTrue(summary.isAllRequiredHealthy)
        assertEquals("未检测", summary.statusLabel)
    }

    private fun sampleServices(
        timetable: Boolean,
        eas: Boolean,
        todo: Boolean,
        user: Boolean,
        resource: Boolean,
        theme: Boolean,
    ): List<NextServiceHealthItem> = listOf(
        NextServiceHealthItem("hita.timetable", "课表核心", "hita.core.timetable", NextServiceTier.REQUIRED, timetable),
        NextServiceHealthItem("hita.eas.auth", "教务核心", "hita.core.eas", NextServiceTier.REQUIRED, eas),
        NextServiceHealthItem("hita.todo", "作业待办", "hita.core.todo", NextServiceTier.REQUIRED, todo),
        NextServiceHealthItem("hita.user.profile", "个人主页", "hita.core.user", NextServiceTier.OPTIONAL, user),
        NextServiceHealthItem("hita.resource.data", "课程资料", "hita.core.resource", NextServiceTier.OPTIONAL, resource),
        NextServiceHealthItem("hita.theme", "宿主主题", "hita.theme", NextServiceTier.HOST, theme),
    )
}
