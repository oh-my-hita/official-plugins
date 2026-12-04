package com.stupidtree.hita.ui.testing

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.viewinterop.AndroidView
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost

/**
 * 离线 Compose + Robolectric UI 测试渲染辅助工具。
 *
 * 无需真机或模拟器，即可在 `testDebugUnitTest` 中完成：
 * - 通过 `ComposeUiPlugin.createView(context, host)` 端到端挂载并断言语义树；
 * - 在同一用例内分别以浅色（Light）与深色（Dark）系统配置渲染并回归验证主题兼容性。
 */
object PluginComposeTestHarness {

    /**
     * 返回带有显式深/浅色 `uiMode` 的 [Configuration] 副本。
     */
    fun withNightMode(base: Configuration, darkTheme: Boolean): Configuration {
        return Configuration(base).apply {
            val mask = Configuration.UI_MODE_NIGHT_MASK
            val nightFlag = if (darkTheme) {
                Configuration.UI_MODE_NIGHT_YES
            } else {
                Configuration.UI_MODE_NIGHT_NO
            }
            uiMode = (uiMode and mask.inv()) or nightFlag
        }
    }

    /**
     * 基于 [base] 创建显式应用深/浅色系统配置的 [Context]，
     * 便于向 [ComposeUiPlugin.createView] 注入确定性的深浅色环境。
     */
    fun createThemedContext(base: Context, darkTheme: Boolean): Context {
        val config = withNightMode(base.resources.configuration, darkTheme)
        return base.createConfigurationContext(config)
    }
}

/**
 * 覆写 [LocalConfiguration] 的深/浅色标志，使内部调用 `isSystemInDarkTheme()` 的任意
 * Compose 主题包装器（如 `MaterialTheme`、`NextTheme`、`ScorePluginTheme`）在离线测试中可控切换。
 */
@Composable
fun PluginThemeTestWrapper(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val baseConfig = LocalConfiguration.current
    val themedConfig = PluginComposeTestHarness.withNightMode(baseConfig, darkTheme)
    CompositionLocalProvider(LocalConfiguration provides themedConfig) {
        content()
    }
}

/**
 * 将任意 [ComposeUiPlugin] 通过真实入口 [ComposeUiPlugin.createView] 挂载至 [ComposeContentTestRule]。
 */
fun ComposeContentTestRule.setPluginContent(
    plugin: ComposeUiPlugin,
    host: PluginUiHost,
    darkTheme: Boolean = false,
) {
    setContent {
        PluginThemeTestWrapper(darkTheme = darkTheme) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val themed = PluginComposeTestHarness.createThemedContext(ctx, darkTheme)
                    plugin.createView(themed, host)
                },
            )
        }
    }
    waitForIdle()
}

/**
 * 在单个测试方法内依次以浅色（`darkTheme = false`）和深色（`darkTheme = true`）组合渲染
 * 任意 Composable，并分别执行 [verify] 断言。
 */
fun ComposeContentTestRule.assertLightAndDarkCompose(
    content: @Composable (darkTheme: Boolean) -> Unit,
    verify: ComposeContentTestRule.(darkTheme: Boolean) -> Unit,
) {
    var darkTheme by mutableStateOf(false)
    setContent {
        PluginThemeTestWrapper(darkTheme = darkTheme) {
            key(darkTheme) {
                content(darkTheme)
            }
        }
    }
    waitForIdle()
    verify(false)

    runOnIdle { darkTheme = true }
    waitForIdle()
    verify(true)
}

/**
 * 在单个测试方法内依次以浅色（`darkTheme = false`）和深色（`darkTheme = true`）挂载
 * [ComposeUiPlugin.createView]，并分别执行 [verify] 断言。
 */
fun ComposeContentTestRule.assertLightAndDarkPlugin(
    plugin: ComposeUiPlugin,
    hostFactory: (darkTheme: Boolean) -> PluginUiHost,
    verify: ComposeContentTestRule.(darkTheme: Boolean) -> Unit,
) {
    var darkTheme by mutableStateOf(false)
    setContent {
        PluginThemeTestWrapper(darkTheme = darkTheme) {
            key(darkTheme) {
                val activeDark = darkTheme
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val themed = PluginComposeTestHarness.createThemedContext(ctx, activeDark)
                        plugin.createView(themed, hostFactory(activeDark))
                    },
                )
            }
        }
    }
    waitForIdle()
    verify(false)

    runOnIdle { darkTheme = true }
    waitForIdle()
    verify(true)
}
