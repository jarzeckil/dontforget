package com.jarzeckil.dontforget.widget

import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.jarzeckil.dontforget.data.DontForgetDatabase
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

suspend fun refreshDontForgetWidgets(
    context: Context,
    firstGlanceId: GlanceId? = null
) {
    val manager = GlanceAppWidgetManager(context)
    val widgetVariants = listOf(
        DontForgetWidget() to DontForgetWidget::class.java,
        DontForgetSquareWidget() to DontForgetSquareWidget::class.java,
        DontForgetUpcomingWidget() to DontForgetUpcomingWidget::class.java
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

suspend fun synchronizeAndRefreshDontForgetWidgets(context: Context) {
    val database = DontForgetDatabase.getInstance(context)
    com.jarzeckil.dontforget.data.TaskRepository(database)
        .synchronizeRecurrencesThrough(java.time.LocalDate.now().toEpochDay())
    refreshDontForgetWidgets(context)
}

class WidgetDateChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                synchronizeAndRefreshDontForgetWidgets(context.applicationContext)
                scheduleNextRefresh(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun scheduleNextRefresh(context: Context) {
            val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
            val intent = Intent(context, WidgetDateChangeReceiver::class.java)
            val pendingIntent = android.app.PendingIntent.getBroadcast(
                context,
                6001,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            val nextMidnight = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 3)
                set(Calendar.MILLISECOND, 0)
            }
            alarmManager.setAndAllowWhileIdle(
                android.app.AlarmManager.RTC_WAKEUP,
                nextMidnight.timeInMillis,
                pendingIntent
            )
        }
    }
}
