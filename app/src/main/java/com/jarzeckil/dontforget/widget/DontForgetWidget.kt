package com.jarzeckil.dontforget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.background
import androidx.glance.color.DynamicThemeColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.jarzeckil.dontforget.ACTION_ADD_TASK
import com.jarzeckil.dontforget.MainActivity
import com.jarzeckil.dontforget.data.DontForgetDatabase
import com.jarzeckil.dontforget.data.TaskEntity
import com.jarzeckil.dontforget.data.TaskRepository
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

val TaskIdKey = ActionParameters.Key<Long>("task_id")

class DontForgetWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val tasks = withContext(Dispatchers.IO) {
            TaskRepository(DontForgetDatabase.getInstance(context))
                .observeTasksForDate(LocalDate.now().toEpochDay())
                .first()
                .filterNot(TaskEntity::completed)
        }

        provideContent {
            WidgetContent(tasks = tasks, context = context)
        }
    }
}

class DontForgetWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DontForgetWidget()
}

class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: androidx.glance.GlanceId,
        parameters: ActionParameters
    ) {
        val taskId: Long = parameters[TaskIdKey] ?: return
        withContext(Dispatchers.IO) {
            TaskRepository(DontForgetDatabase.getInstance(context)).completeTask(taskId)
        }
        DontForgetWidget().updateAll(context)
    }
}

@Composable
private fun WidgetContent(tasks: List<TaskEntity>, context: Context) {
    val addIntent = Intent(context, MainActivity::class.java).apply {
        action = ACTION_ADD_TASK
    }

    GlanceTheme(colors = DynamicThemeColorProviders) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .cornerRadius(28.dp)
                .padding(16.dp),
            horizontalAlignment = Alignment.Horizontal.Start
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = "Today",
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "+",
                    modifier = GlanceModifier
                        .width(32.dp)
                        .clickable(actionStartActivity(addIntent)),
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(GlanceModifier.height(8.dp))

            if (tasks.isEmpty()) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .padding(top = 18.dp),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally
                ) {
                    Text("☀", style = TextStyle(fontSize = 28.sp))
                    Spacer(GlanceModifier.height(6.dp))
                    Text(
                        text = "No tasks today",
                        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant)
                    )
                }
            } else {
                tasks.take(MAX_VISIBLE_TASKS).forEach { task ->
                    CheckBox(
                        checked = false,
                        onCheckedChange = actionRunCallback<ToggleTaskAction>(
                            parameters = actionParametersOf(TaskIdKey.to(task.id))
                        ),
                        text = task.title,
                        modifier = GlanceModifier.fillMaxWidth(),
                        style = TextStyle(color = GlanceTheme.colors.onSurface)
                    )
                }
                val remaining = tasks.size - MAX_VISIBLE_TASKS
                if (remaining > 0) {
                    Text(
                        text = "+$remaining more",
                        modifier = GlanceModifier.padding(start = 8.dp, top = 4.dp),
                        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant)
                    )
                }
            }
        }
    }
}

private const val MAX_VISIBLE_TASKS = 3
