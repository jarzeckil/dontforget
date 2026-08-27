package com.jarzeckil.dontforget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.glance.LocalSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.background
import androidx.glance.color.DynamicThemeColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import kotlinx.coroutines.withContext

val TaskIdKey = ActionParameters.Key<Long>("task_id")

class DontForgetWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val tasks = withContext(Dispatchers.IO) {
            DontForgetDatabase.getInstance(context)
                .taskDao()
                .getTasksForDate(LocalDate.now().toEpochDay())
                .let(::activeTasksForWidget)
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
        refreshDontForgetWidgets(context, firstGlanceId = glanceId)
    }
}

@Composable
private fun WidgetContent(tasks: List<TaskEntity>, context: Context) {
    val widgetSize = LocalSize.current
    val compact = widgetSize.height < 180.dp || widgetSize.width < 180.dp
    val outerPadding = if (compact) 12.dp else 16.dp
    val rowVerticalPadding = if (compact) 4.dp else 7.dp
    val titleSize = if (compact) 18.sp else 20.sp
    val taskSize = if (compact) 14.sp else 15.sp
    val openAppIntent = Intent(context, MainActivity::class.java)
    val addIntent = Intent(context, MainActivity::class.java).apply {
        action = ACTION_ADD_TASK
    }

    GlanceTheme(colors = DynamicThemeColorProviders) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .cornerRadius(28.dp)
                .padding(outerPadding)
                .clickable(actionStartActivity(openAppIntent)),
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
                        fontSize = titleSize,
                        fontWeight = FontWeight.Bold
                    )
                )
                Box(
                    modifier = GlanceModifier
                        .size(if (compact) 32.dp else 36.dp)
                        .background(GlanceTheme.colors.primaryContainer)
                        .cornerRadius(if (compact) 16.dp else 18.dp)
                        .clickable(actionStartActivity(addIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+",
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = if (compact) 22.sp else 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
            Spacer(GlanceModifier.height(if (compact) 4.dp else 8.dp))

            if (tasks.isEmpty()) {
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxWidth()
                        .padding(top = if (compact) 12.dp else 18.dp),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally
                ) {
                    Text(
                        text = "No tasks today",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = if (compact) 14.sp else 15.sp
                        )
                    )
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        text = "Tap + to add one",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    )
                }
            } else {
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                    horizontalAlignment = Alignment.Horizontal.Start
                ) {
                    items(items = tasks, itemId = { it.id }) { task ->
                        WidgetTaskRow(
                            task = task,
                            taskSize = taskSize,
                            verticalPadding = rowVerticalPadding
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetTaskRow(
    task: TaskEntity,
    taskSize: androidx.compose.ui.unit.TextUnit,
    verticalPadding: androidx.compose.ui.unit.Dp
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = verticalPadding)
            .clickable(
                actionRunCallback<ToggleTaskAction>(
                    parameters = actionParametersOf(TaskIdKey.to(task.id))
                )
            ),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(30.dp)
                .background(GlanceTheme.colors.primary)
                .cornerRadius(15.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = GlanceModifier
                    .size(20.dp)
                    .background(GlanceTheme.colors.widgetBackground)
                    .cornerRadius(10.dp)
            ) {
                Spacer(GlanceModifier.fillMaxSize())
            }
        }
        Spacer(GlanceModifier.width(12.dp))
        Text(
            text = task.title,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = taskSize
            ),
            maxLines = 2
        )
    }
}
