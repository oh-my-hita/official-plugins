package com.stupidtree.hita.ui.next.todo

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.HostUiService
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.ResourceDataService
import com.stupidtree.hita.api.TodoService
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEditorialHeader
import com.stupidtree.hita.ui.next.design.NextEmptyState
import com.stupidtree.hita.ui.next.design.NextPageContainer
import com.stupidtree.hita.ui.next.design.NextTheme

/**
 * OH-MY-HITA Next「作业与实验聚合」运行时界面插件入口。
 *
 * 契约：
 * - [id] 与 `src/main/assets/plugin.json` 完全一致；
 * - 必选消费 [TodoService.KEY]，可选降级消费 [ResourceDataService.KEY] 与 [HostUiService.KEY]；
 * - [TodoService] 未安装时展示清晰的服务缺失引导并允许安全返回，绝不崩溃。
 */
class NextTodoUiPlugin : ComposeUiPlugin {

    override val id: String = "com.stupidtree.hita.ui.next.todo"

    override val displayName: String = "作业与实验"

    override val requiresApi: Int = 15

    override fun createView(context: Context, host: PluginUiHost): View {
        return ComposeView(context).apply {
            setContent {
                NextTheme(host = host) {
                    NextPageContainer {
                        val todoService = remember(host) {
                            runCatching { host.service(TodoService.KEY) }.getOrNull()
                        }
                        val resourceService = remember(host) {
                            runCatching { host.service(ResourceDataService.KEY) }.getOrNull()
                        }
                        val hostUiService = remember(host) {
                            runCatching { host.service(HostUiService.KEY) }.getOrNull()
                        }
                        if (todoService == null) {
                            NextTodoUnavailableScreen(host = host)
                        } else {
                            NextTodoScreen(
                                host = host,
                                todoService = todoService,
                                resourceService = resourceService,
                                hostUiService = hostUiService,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NextTodoUnavailableScreen(host: PluginUiHost) {
    val spacing = NextDesign.spacing
    val colors = NextDesign.colors

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        NextEditorialHeader(
            eyebrow = "OH-MY-HITA NEXT",
            title = "作业与实验",
            subtitle = "需要待办核心服务支持",
            trailingActions = {
                TextButton(
                    onClick = { host.close() },
                    contentPadding = PaddingValues(horizontal = spacing.dp8, vertical = spacing.dp4),
                ) {
                    Text(text = "关闭", color = colors.inkSecondary)
                }
            },
        )
        NextEmptyState(
            modifier = Modifier.padding(horizontal = spacing.pageHorizontal),
            eyebrow = "缺少必选核心服务",
            title = "待办核心插件未安装或未启用",
            description = "「作业与实验聚合」需要核心插件提供 hita.core.todo（服务键 hita.todo）。请在插件市场安装并启用 todo-core 后重新进入。",
            actionLabel = "返回上一页",
            onActionClick = { host.close() },
        )
    }
}
