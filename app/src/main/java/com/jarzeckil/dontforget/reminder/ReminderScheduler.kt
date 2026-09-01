package com.jarzeckil.dontforget.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import com.jarzeckil.dontforget.MainActivity
import com.jarzeckil.dontforget.R
import com.jarzeckil.dontforget.data.DontForgetDatabase
import com.jarzeckil.dontforget.data.SettingsStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val REQUEST_CODE = 7001
private const val CHANNEL_ID = "end_of_day"
private const val NOTIFICATION_ID = 7001

object ReminderScheduler {
    fun schedule(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            schedule(context, SettingsStore(context).settings.first())
        }
    }

    suspend fun schedule(context: Context, settings: com.jarzeckil.dontforget.data.AppSettings) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = pendingIntent(context)
        alarmManager.cancel(pendingIntent)
        if (!settings.endOfDayReminderEnabled) return
        val now = LocalDateTime.now()
        var trigger = LocalDate.now().atTime(LocalTime.of(settings.reminderMinutes / 60, settings.reminderMinutes % 60))
        if (!trigger.isAfter(now)) trigger = trigger.plusDays(1)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            pendingIntent
        )
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, context.getString(R.string.end_of_day_reminder), NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun postIfNeeded(context: Context) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        CoroutineScope(Dispatchers.IO).launch {
            val today = LocalDate.now().toEpochDay()
            val tasks = DontForgetDatabase.getInstance(context).taskDao().getActiveTasksThroughDate(today)
            val count = tasks.size
            if (count > 0) {
                val openIntent = PendingIntent.getActivity(context, REQUEST_CODE, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_check)
                    .setContentTitle(context.getString(R.string.reminder_notification_title))
                    .setContentText(context.resources.getQuantityString(R.plurals.reminder_notification_count, count, count))
                    .setAutoCancel(true)
                    .setContentIntent(openIntent)
                    .build()
                context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
            }
            schedule(context)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ReminderScheduler.postIfNeeded(context.applicationContext)
    }
}
