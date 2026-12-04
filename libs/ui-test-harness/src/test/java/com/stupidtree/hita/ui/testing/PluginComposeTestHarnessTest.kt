package com.stupidtree.hita.ui.testing

import android.content.Context
import android.view.View
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Text
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PluginComposeTestHarnessTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class ThemeEchoPlugin : ComposeUiPlugin {
        override val id: String = "com.example.hita.ui.theme_echo"
        override val displayName: String = "ThemeEcho"
        override val requiresApi: Int = 15

        override fun createView(context: Context, host: PluginUiHost): View {
            return ComposeView(context).apply {
                setContent {
                    val label = if (isSystemInDarkTheme()) "mode:dark" else "mode:light"
                    Text(label)
                }
            }
        }
    }

    @Test
    fun assertLightAndDarkCompose_togglesSystemDarkThemeDeterministically() {
        val observed = mutableListOf<Boolean>()
        composeRule.assertLightAndDarkCompose(
            content = {
                val dark = isSystemInDarkTheme()
                Text(if (dark) "compose:dark" else "compose:light")
            },
        ) { expectedDark ->
            observed += expectedDark
            val expectedText = if (expectedDark) "compose:dark" else "compose:light"
            onNodeWithText(expectedText).assertIsDisplayed()
        }
        assertEquals(listOf(false, true), observed)
    }

    @Test
    fun assertLightAndDarkPlugin_propagatesNightModeIntoPluginCreateViewContext() {
        val observed = mutableListOf<Boolean>()
        composeRule.assertLightAndDarkPlugin(
            plugin = ThemeEchoPlugin(),
            hostFactory = { FakePluginUiHost.empty() },
        ) { expectedDark ->
            observed += expectedDark
            val expectedText = if (expectedDark) "mode:dark" else "mode:light"
            onNodeWithText(expectedText).assertIsDisplayed()
        }
        assertEquals(listOf(false, true), observed)
    }
}
