package com.jarzeckil.dontforget.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager

suspend fun refreshDontForgetWidgets(
    context: Context,
    firstGlanceId: GlanceId? = null
) {
    val widget = DontForgetWidget()
    val manager = GlanceAppWidgetManager(context)
    val glanceIds = manager.getGlanceIds(DontForgetWidget::class.java)

    firstGlanceId?.let { glanceId ->
        if (glanceId in glanceIds) widget.update(context, glanceId)
    }
    glanceIds.filterNot { it == firstGlanceId }.forEach { glanceId ->
        widget.update(context, glanceId)
    }
}
