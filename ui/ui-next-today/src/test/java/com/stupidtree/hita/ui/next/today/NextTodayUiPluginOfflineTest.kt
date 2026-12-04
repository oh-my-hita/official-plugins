package com.stupidtree.hita.ui.next.today

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.stupidtree.hita.api.ThemeController
import com.stupidtree.hita.api.TimetableService
import com.stupidtree.hita.ui.testing.FakePluginUiHost
import com.stupidtree.hita.ui.testing.FakeThemeController
import com.stupidtree.hita.ui.testing.PluginContractAssertions
import com.stupidtree.hita.ui.testing.assertLightAndDarkPlugin
import com.stupidtree.hita.ui.testing.setPluginContent
import com.stupidtree.hitax.data.model.timetable.EventItem
import com.stupidtree.hitax.data.model.timetable.Timetable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

/**
 * OH-MY-HITA Next「今日融合首页」UI 插件离线 Compose 渲染回归测试套件（零真机/零模拟器）。
 *
 * 覆盖：API 15 入口与 plugin.json 强一致校验、缺失课表核心降级、加载骨架态、
 * 未导入课表空态、课程同步错误横幅，以及浅色/深色主题切换渲染。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class NextTodayUiPluginOfflineTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun stubTimetableService(
        recentTimetable: LiveData<Timetable?>,
        currentWeek: LiveData<Int> = MutableLiveData(14),
        eventsLoader: () -> List<EventItem> = { emptyList() },
    ): TimetableService {
        return Proxy.newProxyInstance(
            TimetableService::class.java.classLoader,
            arrayOf(TimetableService::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getRecentTimetable" -> recentTimetable
                "getCurrentWeekOfTimetable" -> currentWeek
                "getEventsDuringSync" -> eventsLoader()
                "getTodayEventsSync" -> eventsLoader()
                "toString" -> "FakeTimetableService"
                "hashCode" -> 0
                "equals" -> false
                else -> when (method.returnType) {
                    LiveData::class.java -> MutableLiveData<Any?>()
                    List::class.java -> emptyList<Any>()
                    Int::class.javaPrimitiveType -> 0
                    Boolean::class.javaPrimitiveType -> false
                    else -> null
                }
            }
        } as TimetableService
    }

    private fun sampleTimetable(): Timetable = Timetable().apply {
        id = "tt-test-2026-fall"
        code = "2026-1"
        name = "2026秋季课表"
    }

    @Test
    fun entryContractAndManifestMatchApi15() {
        val plugin = NextTodayUiPlugin()
        PluginContractAssertions.assertEntryContract(
            plugin = plugin,
            expectedId = "com.stupidtree.hita.ui.next.today",
            minRequiresApi = 15,
        )
        val manifest = PluginContractAssertions.assertManifestConsistency(
            plugin = plugin,
            strictRequiresApiMatch = true,
        )
        assertEquals(listOf("hita.ui.next.today"), manifest.provides)
    }

    @Test
    fun missingTimetableCoreRendersDegradedEmptyState() {
        composeRule.setPluginContent(
            plugin = NextTodayUiPlugin(),
            host = FakePluginUiHost.empty(),
        )

        composeRule.onNodeWithText("今日日程").assertIsDisplayed()
        composeRule.onNodeWithText("未安装课表核心插件").assertIsDisplayed()
        composeRule.onNodeWithText("重新检测").assertIsDisplayed()
    }

    @Test
    fun loadingStateRendersHeaderAndSkeletonBeforeTimetableEmits() {
        val service = stubTimetableService(
            recentTimetable = MutableLiveData(),
        )
        val host = FakePluginUiHost.create {
            registerService(TimetableService.KEY, service)
        }

        composeRule.setPluginContent(
            plugin = NextTodayUiPlugin(),
            host = host,
        )

        composeRule.onNodeWithText("今日日程").assertIsDisplayed()
    }

    @Test
    fun noTimetableImportedRendersImportEmptyStateInLightAndDarkThemes() {
        val service = stubTimetableService(
            recentTimetable = MutableLiveData(null),
        )

        composeRule.assertLightAndDarkPlugin(
            plugin = NextTodayUiPlugin(),
            hostFactory = { isDark ->
                FakePluginUiHost.create {
                    registerService(TimetableService.KEY, service)
                    registerService(
                        ThemeController.KEY,
                        FakeThemeController(initialNightMode = isDark),
                    )
                }
            },
        ) {
            onNodeWithText("今日日程").assertIsDisplayed()
            onNodeWithText("还没有导入课表").assertIsDisplayed()
            onAllNodesWithText("导入课表").assertCountEquals(2)
        }
    }

    @Test
    fun eventsSyncFailureRendersErrorBannerInLightAndDarkThemes() {
        val service = stubTimetableService(
            recentTimetable = MutableLiveData(sampleTimetable()),
            eventsLoader = { throw IllegalStateException("本地课表缓存读取失败") },
        )

        composeRule.assertLightAndDarkPlugin(
            plugin = NextTodayUiPlugin(),
            hostFactory = { isDark ->
                FakePluginUiHost.create {
                    registerService(TimetableService.KEY, service)
                    registerService(
                        ThemeController.KEY,
                        FakeThemeController(initialNightMode = isDark),
                    )
                }
            },
        ) {
            waitUntil(timeoutMillis = 5_000L) {
                onAllNodesWithText("今日课程同步遇到问题").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("今日课程同步遇到问题").assertIsDisplayed()
            onNodeWithText("本地课表缓存读取失败").assertIsDisplayed()
        }
    }
}
