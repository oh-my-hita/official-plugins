package com.stupidtree.hita.ui.score

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.ScoreEntry
import com.stupidtree.hita.api.ScoreReport
import com.stupidtree.hita.api.ScoreService
import com.stupidtree.hita.ui.testing.FakePluginUiHost
import com.stupidtree.hita.ui.testing.PluginContractAssertions
import com.stupidtree.hita.ui.testing.assertLightAndDarkPlugin
import com.stupidtree.hita.ui.testing.setPluginContent
import com.stupidtree.hitax.data.model.eas.TermItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 成绩分析 UI 插件离线 Compose 渲染回归测试套件（零真机/零模拟器）。
 *
 * 覆盖：入口契约与 plugin.json 一致性、服务缺失降级、加载态、未登录/登录失效态、
 * 错误重试态、空成绩态，以及正常成绩列表在浅色与深色主题下的组合渲染。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ScoreUiPluginOfflineTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeScoreService(
        private val termsProvider: () -> LiveData<DataState<List<TermItem>>>,
        private val reportProvider: (TermItem, Boolean) -> LiveData<DataState<ScoreReport>> = { _, _ ->
            MutableLiveData()
        },
    ) : ScoreService {
        var termsCallCount: Int = 0
            private set
        var reportCallCount: Int = 0
            private set
        var lastIncludeResit: Boolean? = null
            private set

        override fun terms(): LiveData<DataState<List<TermItem>>> {
            termsCallCount += 1
            return termsProvider()
        }

        override fun report(term: TermItem, includeResit: Boolean): LiveData<DataState<ScoreReport>> {
            reportCallCount += 1
            lastIncludeResit = includeResit
            return reportProvider(term, includeResit)
        }
    }

    private fun sampleTerm(): TermItem = TermItem(
        "2025-2026",
        "2025-2026学年",
        "1",
        "秋季",
    ).apply {
        isCurrent = true
    }

    @Test
    fun entryContractAndManifestAreConsistent() {
        val plugin = ScoreUiPlugin()
        PluginContractAssertions.assertEntryContract(
            plugin = plugin,
            expectedId = "com.stupidtree.hita.ui.score",
        )
        val manifest = PluginContractAssertions.assertManifestConsistency(
            plugin = plugin,
            strictRequiresApiMatch = false,
        )
        assertEquals(listOf("hita.ui.score"), manifest.provides)
    }

    @Test
    fun serviceUnavailableStateRendersAndClosesHost() {
        val host = FakePluginUiHost.empty()

        composeRule.setPluginContent(
            plugin = ScoreUiPlugin(),
            host = host,
        )

        composeRule.onNodeWithText("成绩服务不可用").assertIsDisplayed()
        composeRule.onNodeWithText("关闭").assertIsDisplayed().performClick()
        assertTrue(host.isClosed)
        assertEquals(1, host.closeCount)
        assertTrue(ScoreService.KEY.name in host.requestedServiceKeys)
    }

    @Test
    fun loadingStateRendersWhileTermsPending() {
        val service = FakeScoreService(
            termsProvider = { MutableLiveData() },
        )
        val host = FakePluginUiHost.create {
            registerService(ScoreService.KEY, service)
        }

        composeRule.setPluginContent(
            plugin = ScoreUiPlugin(),
            host = host,
        )

        composeRule.onNodeWithText("正在加载学期列表…").assertIsDisplayed()
        assertEquals(1, service.termsCallCount)
    }

    @Test
    fun unauthenticatedStateRendersLoginPrompt() {
        val service = FakeScoreService(
            termsProvider = {
                MutableLiveData(DataState(DataState.STATE.NOT_LOGGED_IN))
            },
        )
        val host = FakePluginUiHost.create {
            registerService(ScoreService.KEY, service)
        }

        composeRule.setPluginContent(
            plugin = ScoreUiPlugin(),
            host = host,
        )

        composeRule.onNodeWithText("尚未登录教务系统").assertIsDisplayed()
        composeRule.onNodeWithText("重新加载").assertIsDisplayed()
    }

    @Test
    fun fetchFailedErrorStateRendersMessageAndRetries() {
        val service = FakeScoreService(
            termsProvider = {
                MutableLiveData(DataState(DataState.STATE.FETCH_FAILED, "教务网关连接超时"))
            },
        )
        val host = FakePluginUiHost.create {
            registerService(ScoreService.KEY, service)
        }

        composeRule.setPluginContent(
            plugin = ScoreUiPlugin(),
            host = host,
        )

        composeRule.onNodeWithText("学期列表加载失败").assertIsDisplayed()
        composeRule.onNodeWithText("教务网关连接超时").assertIsDisplayed()
        composeRule.onNodeWithText("重试").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(2, service.termsCallCount)
    }

    @Test
    fun emptyTermReportRendersEmptyScoresCardAndSwitchesToAll() {
        val term = sampleTerm()
        val service = FakeScoreService(
            termsProvider = { MutableLiveData(DataState(listOf(term))) },
            reportProvider = { target, _ ->
                MutableLiveData(
                    DataState(
                        ScoreReport(
                            term = target,
                            gpa = "",
                            rank = "",
                            total = "",
                            entries = emptyList(),
                        ),
                    ),
                )
            },
        )
        val host = FakePluginUiHost.create {
            registerService(ScoreService.KEY, service)
        }

        composeRule.setPluginContent(
            plugin = ScoreUiPlugin(),
            host = host,
        )

        composeRule.onNodeWithText("当前学期暂无成绩").assertIsDisplayed()
        composeRule.onNodeWithText("查看全部成绩").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(true, service.lastIncludeResit)
    }

    @Test
    fun populatedReportRendersInLightAndDarkThemes() {
        val term = sampleTerm()
        val report = ScoreReport(
            term = term,
            gpa = "3.856",
            rank = "5",
            total = "120",
            entries = listOf(
                ScoreEntry(courseName = "数据结构", credits = 4, score = 95, termName = term.name),
                ScoreEntry(courseName = "大学物理", credits = 2, score = 82, termName = term.name),
            ),
        )
        val service = FakeScoreService(
            termsProvider = { MutableLiveData(DataState(listOf(term))) },
            reportProvider = { _, _ -> MutableLiveData(DataState(report)) },
        )

        composeRule.assertLightAndDarkPlugin(
            plugin = ScoreUiPlugin(),
            hostFactory = {
                FakePluginUiHost.create {
                    registerService(ScoreService.KEY, service)
                }
            },
        ) {
            onNodeWithText("学期 GPA").assertIsDisplayed()
            onNodeWithText("3.86").assertIsDisplayed()
            onNodeWithText("成绩明细").assertIsDisplayed()
            onNodeWithText("数据结构").assertIsDisplayed()
            onNodeWithText("95").assertIsDisplayed()
        }
    }
}
