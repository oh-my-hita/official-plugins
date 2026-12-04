package com.stupidtree.hita.ui.next.profile

import com.stupidtree.hita.ui.next.design.NextAccentPreset
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 个人资料展示与脱敏纯逻辑工具（纯 JVM 可测，不依赖 Android 运行时）。
 */
object NextProfileFormatter {
    const val DEFAULT_DISPLAY_NAME: String = "校园用户"
    const val DEFAULT_SIGNATURE: String = "未设置个性签名，点击「编辑资料」添加"
    const val DEFAULT_MONOGRAM: String = "H"

    /**
     * 按 `nickname -> username -> id -> 默认称呼` 顺序解析展示名。
     */
    fun resolveDisplayName(
        nickname: String?,
        username: String?,
        id: String?,
    ): String {
        return sequenceOf(nickname, username, id)
            .mapNotNull { it?.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: DEFAULT_DISPLAY_NAME
    }

    /**
     * 提取头像单字徽章（首字符字母转大写，支持中文与数字）。
     */
    fun resolveAvatarMonogram(displayName: String?): String {
        val cleaned = displayName?.trim().orEmpty()
        val firstValid = cleaned.firstOrNull { !it.isWhitespace() } ?: return DEFAULT_MONOGRAM
        return firstValid.toString().uppercase(Locale.US)
    }

    /**
     * 对学号做隐私脱敏展示，避免在个人主页截屏或日常浏览中暴露完整学号。
     *
     * - 空白 -> `null`
     * - 1~2 位 -> 全掩码（如 `*` / `**`）
     * - 3~4 位 -> 保留首尾各 1 位（如 `1**4`）
     * - 5~6 位 -> 保留前 2 后 2 位（如 `23**05`）
     * - 7 位及以上 -> 保留前 3 后 2 位，中间以 `*` 补齐（如 `202*****42`）
     */
    fun maskStudentId(rawStudentId: String?): String? {
        val cleaned = rawStudentId?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val len = cleaned.length
        return when {
            len <= 2 -> "*".repeat(len)
            len <= 4 -> cleaned.first() + "*".repeat(len - 2) + cleaned.last()
            len <= 6 -> cleaned.take(2) + "*".repeat(len - 4) + cleaned.takeLast(2)
            else -> cleaned.take(3) + "*".repeat(len - 5) + cleaned.takeLast(2)
        }
    }

    /**
     * 组合学校与脱敏学号副标题。
     */
    fun formatSchoolAndStudentId(
        school: String?,
        rawStudentId: String?,
    ): String? {
        val parts = buildList {
            school?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            maskStudentId(rawStudentId)?.let { add("学号 $it") }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    fun resolveSignature(rawSignature: String?): String {
        return rawSignature?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_SIGNATURE
    }
}

/**
 * 主题风格元数据描述（与宿主 `ThemeController.themeStyle()` 合法 ID 一一对齐）。
 */
data class NextThemeStyleSpec(
    val key: String,
    val label: String,
    val description: String,
    val tag: String,
)

/**
 * 外观中心纯逻辑模型：字体缩放夹紧/步进/格式化、配色与主题风格元数据映射。
 */
object NextAppearanceModel {
    const val FONT_SCALE_MIN: Float = 0.85f
    const val FONT_SCALE_MAX: Float = 1.30f
    const val FONT_SCALE_STEP: Float = 0.05f
    const val FONT_SCALE_DEFAULT: Float = 1.00f
    const val FONT_SCALE_SLIDER_STEPS: Int = 8 // (1.30 - 0.85) / 0.05 - 1 = 8

    val COLOR_PRESETS: List<NextAccentPreset> = listOf(
        NextAccentPreset.CLASSIC,
        NextAccentPreset.FRESH,
        NextAccentPreset.FOCUS,
        NextAccentPreset.HIGH_CONTRAST,
    )

    val THEME_STYLES: List<NextThemeStyleSpec> = listOf(
        NextThemeStyleSpec(
            key = "classic",
            label = "经典学院",
            description = "平衡圆角与标准留白，适合全天候阅读",
            tag = "默认",
        ),
        NextThemeStyleSpec(
            key = "apple_glass",
            label = "灵动琉璃",
            description = "通透半透明玻璃表面，层次轻盈柔和",
            tag = "通透",
        ),
        NextThemeStyleSpec(
            key = "cyber",
            label = "赛博霓虹",
            description = "利落几何折角与高辨识度线条",
            tag = "锐利",
        ),
        NextThemeStyleSpec(
            key = "sora_cloud",
            label = "晴空流云",
            description = "柔和舒展的大圆角与宽呼吸间距",
            tag = "轻盈",
        ),
        NextThemeStyleSpec(
            key = "p5",
            label = "视觉张力",
            description = "高对比紧凑卡片节奏，信息密度更高",
            tag = "个性",
        ),
        NextThemeStyleSpec(
            key = "deep_space",
            label = "深空静谧",
            description = "低眩光深邃静场，夜晚阅读更舒适",
            tag = "静谧",
        ),
        NextThemeStyleSpec(
            key = "sumi",
            label = "水墨素笺",
            description = "克制留白与细线勾勒，纸墨质感",
            tag = "素雅",
        ),
    )

    /**
     * 安全夹紧字体缩放至 `[0.85f, 1.30f]`，并对 `NaN` / 无穷值回退至 `1.00f`，
     * 同时四舍五入到 2 位小数以消除浮点累加漂移。
     */
    fun clampFontScale(raw: Float): Float {
        if (!raw.isFinite()) return FONT_SCALE_DEFAULT
        val clamped = raw.coerceIn(FONT_SCALE_MIN, FONT_SCALE_MAX)
        return (clamped * 100f).roundToInt() / 100f
    }

    /**
     * 按步长增减字体缩放并对齐到 0.05 刻度。
     */
    fun stepFontScale(current: Float, deltaSteps: Int): Float {
        val base = clampFontScale(current)
        val rawNext = base + deltaSteps * FONT_SCALE_STEP
        val snapped = (rawNext / FONT_SCALE_STEP).roundToInt() * FONT_SCALE_STEP
        return clampFontScale(snapped)
    }

    fun formatFontScale(scale: Float): String {
        return String.format(Locale.US, "%.2fx", clampFontScale(scale))
    }

    fun fontScaleLevelLabel(scale: Float): String {
        val s = clampFontScale(scale)
        return when {
            s <= 0.90f -> "紧凑"
            s <= 1.05f -> "标准"
            s <= 1.15f -> "舒适"
            s <= 1.25f -> "大字"
            else -> "超大"
        }
    }

    fun hasPendingFontScaleChange(applied: Float, draft: Float): Boolean {
        return abs(clampFontScale(applied) - clampFontScale(draft)) >= 0.005f
    }

    fun resolveColorPreset(rawKey: String?): NextAccentPreset {
        return NextAccentPreset.fromHostKey(rawKey)
    }

    fun resolveThemeStyle(rawKey: String?): NextThemeStyleSpec {
        val normalized = rawKey?.trim()?.lowercase(Locale.US).orEmpty()
        return THEME_STYLES.firstOrNull { it.key == normalized } ?: THEME_STYLES.first()
    }

    fun formatThemeTokensSummary(
        cornerRadiusDp: Float,
        spacingDp: Float,
        glassAlpha: Float,
    ): String {
        val corner = if (cornerRadiusDp.isFinite()) cornerRadiusDp.coerceAtLeast(0f).roundToInt() else 20
        val spacing = if (spacingDp.isFinite()) spacingDp.coerceAtLeast(0f).roundToInt() else 16
        val alpha = if (glassAlpha.isFinite()) glassAlpha.coerceIn(0f, 1f) else 1f
        return String.format(Locale.US, "圆角 %ddp · 间距 %ddp · 玻璃 %.2f", corner, spacing, alpha)
    }
}

/**
 * OH-MY-HITA Next 整合包服务依赖等级。
 */
enum class NextServiceTier(val label: String) {
    REQUIRED("核心必选"),
    OPTIONAL("可选扩展"),
    HOST("宿主内置"),
}

/**
 * 单个核心服务实时自检状态。
 */
data class NextServiceHealthItem(
    val key: String,
    val name: String,
    val capabilityHint: String,
    val tier: NextServiceTier,
    val available: Boolean,
)

/**
 * 整合包核心服务自检聚合结果。
 */
data class NextServiceHealthSummary(
    val items: List<NextServiceHealthItem>,
    val totalCount: Int,
    val availableCount: Int,
    val requiredMissingCount: Int,
    val optionalMissingCount: Int,
    val isAllRequiredHealthy: Boolean,
    val statusLabel: String,
)

object NextServiceHealthAggregator {
    const val PLUGIN_MARKET_ACTIVITY_CLASS: String = "com.stupidtree.hitax.market.PluginMarketActivity"

    fun summarize(items: List<NextServiceHealthItem>): NextServiceHealthSummary {
        val total = items.size
        val available = items.count { it.available }
        val requiredMissing = items.count {
            (it.tier == NextServiceTier.REQUIRED || it.tier == NextServiceTier.HOST) && !it.available
        }
        val optionalMissing = items.count {
            it.tier == NextServiceTier.OPTIONAL && !it.available
        }
        val allRequiredHealthy = requiredMissing == 0
        val statusLabel = when {
            total == 0 -> "未检测"
            available == total -> "全部就绪"
            allRequiredHealthy -> "核心就绪"
            else -> "缺 $requiredMissing 项核心"
        }
        return NextServiceHealthSummary(
            items = items,
            totalCount = total,
            availableCount = available,
            requiredMissingCount = requiredMissing,
            optionalMissingCount = optionalMissing,
            isAllRequiredHealthy = allRequiredHealthy,
            statusLabel = statusLabel,
        )
    }
}
