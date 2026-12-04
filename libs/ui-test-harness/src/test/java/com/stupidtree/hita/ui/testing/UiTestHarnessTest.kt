package com.stupidtree.hita.ui.testing

import android.content.Context
import android.view.View
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.ServiceKey
import com.stupidtree.hita.api.ThemeController
import com.stupidtree.hita.api.ThemeTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiTestHarnessTest {

    private interface DummyService {
        fun ping(): String

        companion object {
            val KEY = ServiceKey<DummyService>("dummy.service")
        }
    }

    private class SampleUiPlugin : ComposeUiPlugin {
        override val id: String = "com.example.hita.ui.sample"
        override val displayName: String = "示例插件"
        override val requiresApi: Int = 15

        override fun createView(context: Context, host: PluginUiHost): View {
            throw UnsupportedOperationException("Not used in pure-JVM contract test")
        }
    }

    @Test
    fun fakePluginUiHost_registersUnregistersAndTracksInteractions() {
        var callbackCount = 0
        val dummy = object : DummyService {
            override fun ping(): String = "pong"
        }
        val host = FakePluginUiHost.create(onClose = { callbackCount += 1 }) {
            registerService(DummyService.KEY, dummy)
        }

        assertSame(dummy, host.service(DummyService.KEY))
        assertEquals("pong", host.service(DummyService.KEY)?.ping())
        assertEquals(listOf("dummy.service", "dummy.service"), host.requestedServiceKeys)

        host.unregisterService(DummyService.KEY)
        assertNull(host.service(DummyService.KEY))

        assertFalse(host.isClosed)
        host.close()
        assertTrue(host.isClosed)
        assertEquals(1, host.closeCount)
        assertEquals(1, callbackCount)

        host.resetInteractions()
        assertFalse(host.isClosed)
        assertEquals(0, host.closeCount)
        assertTrue(host.requestedServiceKeys.isEmpty())
    }

    @Test
    fun fakeThemeController_tracksMutationsAndProvidesTokens() {
        val controller = FakeThemeController()
        assertFalse(controller.nightMode)
        assertEquals("CLASSIC", controller.colorPreset())
        assertEquals("material", controller.themeStyle())
        assertEquals(1.0f, controller.fontScale(), 0.001f)

        controller.setNightMode(true)
        assertTrue(controller.setColorPreset("FRESH"))
        assertTrue(controller.setThemeStyle("apple_glass"))
        assertTrue(controller.setFontScale(1.15f))
        controller.updateTokens(ThemeTokens(cornerRadiusDp = 24f, spacingDp = 12f, glassAlpha = 0.85f))

        assertTrue(controller.nightMode)
        assertEquals(listOf(true), controller.nightModeChanges)
        assertEquals("FRESH", controller.colorPreset())
        assertEquals("apple_glass", controller.themeStyle())
        assertEquals(1.15f, controller.fontScale(), 0.001f)
        assertEquals(0.85f, controller.tokens().glassAlpha, 0.001f)

        val host = FakePluginUiHost.create {
            registerService(ThemeController.KEY, controller)
        }
        assertSame(controller, host.service(ThemeController.KEY))
    }

    @Test
    fun pluginContractAssertions_validatesManifestAndEntryConsistency() {
        val plugin = SampleUiPlugin()
        PluginContractAssertions.assertEntryContract(plugin, expectedId = "com.example.hita.ui.sample")

        val tempManifest = File.createTempFile("sample-plugin-", ".json").apply {
            deleteOnExit()
            writeText(
                """
                {
                  "schema": 2,
                  "id": "com.example.hita.ui.sample",
                  "type": "ui",
                  "name": "示例插件",
                  "version": "0.1.0",
                  "entryClass": "${SampleUiPlugin::class.java.name}",
                  "requiresApi": 15,
                  "composeVersion": "1.9.4",
                  "capabilities": ["com.example.sample"],
                  "provides": ["com.example.sample"],
                  "dependencies": [
                    { "capability": "hita.core.timetable", "version": "^0.2.0" }
                  ]
                }
                """.trimIndent(),
                Charsets.UTF_8,
            )
        }

        val parsed = PluginContractAssertions.assertManifestConsistency(
            plugin = plugin,
            manifestFile = tempManifest,
            strictRequiresApiMatch = true,
        )
        assertEquals("1.9.4", parsed.composeVersion)
        assertEquals(1, parsed.dependencyCount)
        assertEquals(listOf("com.example.sample"), parsed.provides)
    }
}
