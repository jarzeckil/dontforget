package com.jarzeckil.dontforget

import android.os.Build
import android.os.Bundle
import android.content.Intent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.collection.intSetOf
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.mutableStateOf
import com.jarzeckil.dontforget.ui.theme.DontForgetTheme
import com.jarzeckil.dontforget.widget.DontForgetWidgetReceiver
import com.jarzeckil.dontforget.widget.DontForgetSquareWidgetReceiver
import com.jarzeckil.dontforget.widget.DontForgetUpcomingWidgetReceiver
import com.jarzeckil.dontforget.widget.WidgetDateChangeReceiver
import com.jarzeckil.dontforget.reminder.ReminderScheduler
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.launch

const val ACTION_ADD_TASK = "com.jarzeckil.dontforget.action.ADD_TASK"
const val ACTION_OPEN_PLAN = "com.jarzeckil.dontforget.action.OPEN_PLAN"

class MainActivity : ComponentActivity() {
    private val viewModel: TaskViewModel by viewModels()
    private val openAddTaskRequest = mutableStateOf(false)
    private val openPlanRequest = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openAddTaskRequest.value = intent?.action == ACTION_ADD_TASK
        openPlanRequest.value = intent?.action == ACTION_OPEN_PLAN
        setContent {
            DontForgetTheme {
                DontForgetApp(
                    viewModel = viewModel,
                    openAddTask = openAddTaskRequest.value,
                    onOpenAddTaskConsumed = { openAddTaskRequest.value = false },
                    openPlan = openPlanRequest.value,
                    onOpenPlanConsumed = { openPlanRequest.value = false }
                )
            }
        }
        publishWidgetPreview()
        WidgetDateChangeReceiver.scheduleNextRefresh(this)
        ReminderScheduler.createChannel(this)
        ReminderScheduler.schedule(this)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent?.action == ACTION_ADD_TASK) {
            openAddTaskRequest.value = true
        }
        if (intent?.action == ACTION_OPEN_PLAN) {
            openPlanRequest.value = true
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
    }

    private fun publishWidgetPreview() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        lifecycleScope.launch {
            GlanceAppWidgetManager(this@MainActivity).setWidgetPreviews(
                DontForgetWidgetReceiver::class,
                intSetOf(AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
            )
            GlanceAppWidgetManager(this@MainActivity).setWidgetPreviews(
                DontForgetSquareWidgetReceiver::class,
                intSetOf(AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
            )
            GlanceAppWidgetManager(this@MainActivity).setWidgetPreviews(
                DontForgetUpcomingWidgetReceiver::class,
                intSetOf(AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
            )
        }
    }
}
