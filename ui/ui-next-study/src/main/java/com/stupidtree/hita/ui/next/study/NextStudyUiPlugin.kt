package com.stupidtree.hita.ui.next.study

import android.content.Context
import android.view.View
import androidx.compose.ui.platform.ComposeView
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.ui.next.design.NextPageContainer
import com.stupidtree.hita.ui.next.design.NextTheme

/**
 * OH-MY-HITA Next 原创整合包「学习与教务仪表盘」UI 插件（底栏 Tab 2）。
 *
 * 严格遵循 API 15 运行时契约：
 * - 复用 `core/eas-core` 提供的 `EasAuthService`、`EasAccountService`、`ScoreService`、
 *   `TrainingPlanService` 与 `EmptyClassroomService`；
 * - 通过 `RuntimeUiService` 弱耦合联动 `hita.ui.next.todo`（回退 `hita.ui.todo`）；
 * - 零敏感信息日志输出，完整支持深浅色与宿主主题色预设。
 */
class NextStudyUiPlugin : ComposeUiPlugin {
    override val id: String = "com.stupidtree.hita.ui.next.study"
    override val displayName: String = "学习"
    override val requiresApi: Int = 15

    override fun createView(context: Context, host: PluginUiHost): View {
        return ComposeView(context).apply {
            setContent {
                NextTheme(host = host) {
                    NextPageContainer {
                        StudyDashboardScreen(host = host)
                    }
                }
            }
        }
    }
}
