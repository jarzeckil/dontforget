package com.jarzeckil.dontforget.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager

suspend fun refreshDontForgetWidgets(context: Context) {
    val widget = DontForgetWidget()
    val manager = GlanceAppWidgetManager(context)
    manager.getGlanceIds(DontForgetWidget::class.java).forEach { glanceId ->
        widget.update(context, glanceId)
    }
}
