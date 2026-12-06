package com.stupidtree.hita.ui.next.timetable

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.stupidtree.hita.api.RuntimeUiService

internal const val STUDY_UI_CAPABILITY = "hita.ui.next.study"

internal fun canOpenClassroomPlugin(runtime: RuntimeUiService?, hasClassroomService: () -> Boolean): Boolean =
    runCatching { runtime?.isAvailable(STUDY_UI_CAPABILITY) == true && hasClassroomService() }
        .getOrDefault(false)

internal fun openTimetablePluginMarket(context: Context): Boolean = runCatching {
    val intent = Intent().setClassName(context.packageName, "com.stupidtree.hitax.market.PluginMarketActivity")
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
    true
}.getOrDefault(false)
