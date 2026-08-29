package com.jarzeckil.dontforget.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager

suspend fun refreshDontForgetWidgets(
    context: Context,
    firstGlanceId: GlanceId? = null
) {
    val manager = GlanceAppWidgetManager(context)
    val widgetVariants = listOf(
        DontForgetWidget() to DontForgetWidget::class.java,
        DontForgetSquareWidget() to DontForgetSquareWidget::class.java
    )

    widgetVariants.forEach { (widget, widgetClass) ->
        val glanceIds = manager.getGlanceIds(widgetClass)
        firstGlanceId?.takeIf { it in glanceIds }?.let { glanceId ->
            widget.update(context, glanceId)
        }
        glanceIds.filterNot { it == firstGlanceId }.forEach { glanceId ->
            widget.update(context, glanceId)
        }
    }
}
