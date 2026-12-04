package com.stupidtree.hita.ui.next.today

import android.content.Context
import android.view.View
import androidx.compose.ui.platform.ComposeView
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.ui.next.design.NextTheme

/**
 * OH-MY-HITA Next 原创整合包「今日融合首页」运行时 UI 插件（Tab 0）。
 *
 * 仅消费 T1 Core 服务（`TimetableService` 必选，`TodoService` / `ExamService` 可选）与宿主全局服务
 * （`RuntimeUiService` / `HostUiService` / `ThemeController`），不直接依赖其他 `ui-*` 插件。
 */
class NextTodayUiPlugin : ComposeUiPlugin {

    override val id: String = "com.stupidtree.hita.ui.next.today"

    override val displayName: String = "今日"

    override val requiresApi: Int = 15

    override fun createView(context: Context, host: PluginUiHost): View {
        return ComposeView(context).apply {
            setContent {
                NextTheme(host = host) {
                    NextTodayScreen(
                        context = context,
                        host = host,
                    )
                }
            }
        }
    }
}
