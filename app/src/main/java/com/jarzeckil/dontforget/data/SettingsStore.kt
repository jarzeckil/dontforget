package com.jarzeckil.dontforget.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val showCompletedInWidget: Boolean = false,
    /** Controls whether the app's page/chrome surfaces use dynamic colors. */
    val dynamicAppBackground: Boolean = true,
    val endOfDayReminderEnabled: Boolean = false,
    val reminderMinutes: Int = 22 * 60
)

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val showCompleted = booleanPreferencesKey("show_completed_in_widget")
        val dynamicBackground = booleanPreferencesKey("dynamic_widget_background")
        val reminderEnabled = booleanPreferencesKey("end_of_day_reminder_enabled")
        val reminderMinutes = intPreferencesKey("reminder_minutes")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { values ->
        AppSettings(
            showCompletedInWidget = values[Keys.showCompleted] ?: false,
            dynamicAppBackground = values[Keys.dynamicBackground] ?: true,
            endOfDayReminderEnabled = values[Keys.reminderEnabled] ?: false,
            reminderMinutes = values[Keys.reminderMinutes] ?: 22 * 60
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { values ->
            val current = AppSettings(
                showCompletedInWidget = values[Keys.showCompleted] ?: false,
                dynamicAppBackground = values[Keys.dynamicBackground] ?: true,
                endOfDayReminderEnabled = values[Keys.reminderEnabled] ?: false,
                reminderMinutes = values[Keys.reminderMinutes] ?: 22 * 60
            )
            transform(current).let { next ->
                values[Keys.showCompleted] = next.showCompletedInWidget
                values[Keys.dynamicBackground] = next.dynamicAppBackground
                values[Keys.reminderEnabled] = next.endOfDayReminderEnabled
                values[Keys.reminderMinutes] = next.reminderMinutes.coerceIn(0, 1439)
            }
        }
    }
}
