package com.stupidtree.hita.ui.next.timetable

import android.content.Context
import android.view.View
import androidx.compose.ui.platform.ComposeView
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.EmptyClassroomService
import com.stupidtree.hita.api.HostUiService
import com.stupidtree.hita.api.RuntimeUiService
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.TimetableService
import com.stupidtree.hita.ui.next.design.NextTheme

/**
 * OH-MY-HITA Next 原创整合包「现代周课表」UI 插件入口（Tab 1 · 课表）。
 *
 * 严格遵循 API 15 契约：仅通过 [TimetableService.KEY] 读取课表与课程事件，
 * 并可选通过 [HostUiService.KEY] 衔接课表导入与详情管理，绝不直接耦合核心实现。
 */
class NextTimetableUiPlugin : ComposeUiPlugin {
    override val id: String = PLUGIN_ID
    override val displayName: String = "课表"
    override val requiresApi: Int = 15

    override fun createView(context: Context, host: PluginUiHost): View = ComposeView(context).apply {
        setContent {
            val timetableService = runCatching { host.service(TimetableService.KEY) }.getOrNull()
            val hostUiService = runCatching { host.service(HostUiService.KEY) }.getOrNull()
            NextTheme(host = host) {
                NextTimetableScreen(
                    timetableService = timetableService,
                    hostUiService = hostUiService,
                    runtimeUiService = runCatching { host.service(RuntimeUiService.KEY) }.getOrNull(),
                    hasClassroomService = {
                        runCatching { host.service(EmptyClassroomService.KEY) != null }.getOrDefault(false)
                    },
                )
            }
        }
    }

    companion object {
        const val PLUGIN_ID: String = "com.stupidtree.hita.ui.next.timetable"
    }
}
