package com.stupidtree.hita.ui.next.life

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.stupidtree.hita.api.ThemeController
import com.stupidtree.hita.ui.testing.FakePluginUiHost
import com.stupidtree.hita.ui.testing.FakeThemeController
import com.stupidtree.hita.ui.testing.PluginContractAssertions
import com.stupidtree.hita.ui.testing.assertLightAndDarkPlugin
import com.stupidtree.hita.ui.testing.setPluginContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class NextLifeUiPluginOfflineTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun entryContractAndManifestMatchApi15() {
        val plugin = NextLifeUiPlugin()
        PluginContractAssertions.assertEntryContract(
            plugin = plugin,
            expectedId = "com.stupidtree.hita.ui.next.life",
            minRequiresApi = 15,
        )
        val manifest = PluginContractAssertions.assertManifestConsistency(
            plugin = plugin,
            strictRequiresApiMatch = true,
        )
        assertEquals(listOf("hita.ui.next.life"), manifest.provides)
    }

    @Test
    fun demoModeRendersAllThreeTabsInLightAndDarkThemes() {
        composeRule.assertLightAndDarkPlugin(
            plugin = NextLifeUiPlugin(),
            hostFactory = { isDark ->
                FakePluginUiHost.create {
                    registerService(
                        ThemeController.KEY,
                        FakeThemeController(initialNightMode = isDark),
                    )
                }
            },
        ) {
            onNodeWithText("生活").assertIsDisplayed()
            onNodeWithText("演示数据").assertIsDisplayed()
            onNodeWithText("连接/切换会话").assertIsDisplayed()
            onNodeWithText("刷新").assertIsDisplayed()
            onNodeWithText("¥148.60").assertIsDisplayed()

            onNodeWithText("宿舍水电").performClick()
            onNodeWithText("¥18.40").performScrollTo().assertIsDisplayed()
            onNodeWithText("余额低于 ¥20.00 · 请及时充值").performScrollTo().assertIsDisplayed()

            onNodeWithText("体育空场").performScrollTo().performClick()
            onNodeWithText("只读空场速览").performScrollTo().assertIsDisplayed()
            onNodeWithText("羽毛球主馆").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun clickingConnectSessionOpensAuthDialog() {
        composeRule.setPluginContent(
            plugin = NextLifeUiPlugin(),
            host = FakePluginUiHost.empty(),
        )

        composeRule.onNodeWithText("连接/切换会话").performClick()
        composeRule.onNodeWithText("校园生活会话连接").assertIsDisplayed()
        composeRule.onNodeWithText("CAS 登录（推荐）").assertIsDisplayed()
        composeRule.onNodeWithText("手动粘贴会话").assertIsDisplayed()
        composeRule.onNodeWithText("仅内存临时保留").assertIsDisplayed()
    }
}
