package com.stupidtree.hita.ui.next.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.ThemeController
import com.stupidtree.hita.api.ThemeTokens

private val DefaultResolvedTokens = NextTokenResolver.resolve()
private val DefaultLightColors = NextColors.light()
private val DefaultSpacing = NextSpacing()
private val DefaultRadii = NextRadii()
private val DefaultShapes = NextShapes.fromRadii(DefaultRadii)
private val DefaultTypography = NextTypography()

val LocalNextColors = staticCompositionLocalOf { DefaultLightColors }
val LocalNextSpacing = staticCompositionLocalOf { DefaultSpacing }
val LocalNextRadii = staticCompositionLocalOf { DefaultRadii }
val LocalNextShapes = staticCompositionLocalOf { DefaultShapes }
val LocalNextTypography = staticCompositionLocalOf { DefaultTypography }
val LocalNextHostTokens = staticCompositionLocalOf { DefaultResolvedTokens }

/**
 * OH-MY-HITA Next 统一设计 Token 访问入口。
 *
 * 所有 `ui-next-*` 插件通过 `NextDesign.colors`、`NextDesign.spacing`、
 * `NextDesign.radii`、`NextDesign.shapes` 与 `NextDesign.typography` 读取共享视觉规范。
 */
object NextDesign {
    val colors: NextColors
        @Composable
        @ReadOnlyComposable
        get() = LocalNextColors.current

    val spacing: NextSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalNextSpacing.current

    val radii: NextRadii
        @Composable
        @ReadOnlyComposable
        get() = LocalNextRadii.current

    val shapes: NextShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalNextShapes.current

    val typography: NextTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalNextTypography.current

    val hostTokens: NextResolvedHostTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalNextHostTokens.current

    @Composable
    @ReadOnlyComposable
    fun courseSwatch(key: String): NextCourseSwatch = colors.courseSwatch(key)
}

/**
 * OH-MY-HITA Next 根级主题包装器。
 *
 * - 自动适配系统深浅色（`isSystemInDarkTheme()`）
 * - 自动从宿主 `PluginUiHost.service(ThemeController.KEY)` 安全读取 `colorPreset()`、`themeStyle()` 与 `tokens()`
 * - 注入 Material 3 `ColorScheme` / `Typography` / `Shapes` 以及扩展语义 `CompositionLocal`
 */
@Composable
fun NextTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    host: PluginUiHost? = null,
    accentPreset: NextAccentPreset? = null,
    hostTokens: ThemeTokens? = null,
    themeStyle: String? = null,
    content: @Composable () -> Unit,
) {
    val controller = remember(host) {
        runCatching { host?.service(ThemeController.KEY) }.getOrNull()
    }
    val effectiveHostTokens = hostTokens ?: remember(controller) {
        runCatching { controller?.tokens() }.getOrNull()
    }
    val effectivePresetKey = accentPreset?.hostKey ?: remember(controller) {
        runCatching { controller?.colorPreset() }.getOrNull()
    }
    val effectiveStyle = themeStyle ?: remember(controller) {
        runCatching { controller?.themeStyle() }.getOrNull()
    }
    val effectiveFontScale = remember(controller) {
        runCatching { controller?.fontScale() ?: 1.0f }.getOrDefault(1.0f)
    }

    val resolved = remember(effectiveHostTokens, effectivePresetKey, effectiveStyle, effectiveFontScale) {
        NextTokenResolver.resolve(
            hostTokens = effectiveHostTokens,
            colorPresetKey = effectivePresetKey,
            themeStyle = effectiveStyle,
            fontScale = effectiveFontScale,
        )
    }

    val colors = remember(darkTheme, resolved.accentPreset, resolved.surfaceAlpha) {
        if (darkTheme) {
            NextColors.dark(preset = resolved.accentPreset, surfaceAlpha = resolved.surfaceAlpha)
        } else {
            NextColors.light(preset = resolved.accentPreset, surfaceAlpha = resolved.surfaceAlpha)
        }
    }
    val radii = remember(resolved) { NextTokenResolver.toRadii(resolved) }
    val shapes = remember(radii) { NextShapes.fromRadii(radii) }
    val spacing = remember(resolved) { NextTokenResolver.toSpacing(resolved) }
    val typography = DefaultTypography
    val materialColorScheme = remember(colors) { colors.toMaterialColorScheme() }
    val materialShapes = remember(shapes) { shapes.toMaterialShapes() }

    CompositionLocalProvider(
        LocalNextColors provides colors,
        LocalNextSpacing provides spacing,
        LocalNextRadii provides radii,
        LocalNextShapes provides shapes,
        LocalNextTypography provides typography,
        LocalNextHostTokens provides resolved,
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = typography.materialTypography,
            shapes = materialShapes,
            content = content,
        )
    }
}
