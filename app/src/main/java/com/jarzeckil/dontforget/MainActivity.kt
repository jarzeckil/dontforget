package com.jarzeckil.dontforget

import android.os.Build
import android.os.Bundle
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.collection.intSetOf
import androidx.lifecycle.lifecycleScope
import com.jarzeckil.dontforget.ui.theme.DontForgetTheme
import com.jarzeckil.dontforget.widget.DontForgetWidgetReceiver
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.launch

const val ACTION_ADD_TASK = "com.jarzeckil.dontforget.action.ADD_TASK"

class MainActivity : ComponentActivity() {
    private val viewModel: TaskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openAddTask = intent?.action == ACTION_ADD_TASK
        setContent {
            DontForgetTheme {
                DontForgetApp(viewModel = viewModel, openAddTask = openAddTask)
            }
        }
        publishWidgetPreview()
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
        }
    }
}
