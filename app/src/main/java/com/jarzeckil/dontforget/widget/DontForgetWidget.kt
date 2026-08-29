package com.jarzeckil.dontforget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.ColorFilter
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.DynamicThemeColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.jarzeckil.dontforget.ACTION_ADD_TASK
import com.jarzeckil.dontforget.MainActivity
import com.jarzeckil.dontforget.R
import com.jarzeckil.dontforget.data.DontForgetDatabase
import com.jarzeckil.dontforget.data.TaskEntity
import com.jarzeckil.dontforget.data.TaskRepository
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

val TaskIdKey = ActionParameters.Key<Long>("task_id")

private const val WIDGET_DIVIDER_FRACTION = 0.72f
private val RESPONSIVE_COMPACT_BREAKPOINT = 180.dp
private val SQUARE_COMPACT_BREAKPOINT = 260.dp

internal fun isCompactWidget(size: DpSize, forceSquare: Boolean = false): Boolean {
    val breakpoint = if (forceSquare) {
        SQUARE_COMPACT_BREAKPOINT
    } else {
        RESPONSIVE_COMPACT_BREAKPOINT
    }
    return size.width < breakpoint || size.height < breakpoint
}

internal fun widgetDividerWidth(widgetWidth: Dp): Dp =
    (widgetWidth.value * WIDGET_DIVIDER_FRACTION).dp

internal fun squareWidgetSize(size: DpSize): Dp =
    minOf(size.width, size.height)

internal fun widgetLayoutSize(size: DpSize, forceSquare: Boolean): DpSize =
    if (forceSquare) {
        val side = squareWidgetSize(size)
        DpSize(side, side)
    } else {
        size
    }

abstract class BaseDontForgetWidget(
    private val forceSquare: Boolean
) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = if (forceSquare) {
        SizeMode.Responsive(setOf(DpSize(220.dp, 220.dp), DpSize(330.dp, 330.dp)))
    } else {
        SizeMode.Responsive(setOf(DpSize(220.dp, 140.dp), DpSize(220.dp, 220.dp)))
    }

    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val database = DontForgetDatabase.getInstance(context)
        val taskDao = database.taskDao()
        val dateEpochDay = LocalDate.now().toEpochDay()
        val initialTasks = withContext(Dispatchers.IO) {
            taskDao.getTasksForDate(dateEpochDay).let(::activeTasksForWidget)
        }
        val tasksFlow = combine(
            taskDao.observeTasksForDate(dateEpochDay).map(::activeTasksForWidget),
            WidgetTransientCompletion.tasks
        ) { activeTasks, transientCompletedTasks ->
            tasksForWidget(
                activeTasks = activeTasks,
                transientCompletedTasks = transientCompletedTasks.filter {
                    it.dateEpochDay == dateEpochDay
                }
            )
        }
        val initialWidgetTasks = tasksForWidget(
            activeTasks = initialTasks,
            transientCompletedTasks = WidgetTransientCompletion.tasks.value.filter {
                it.dateEpochDay == dateEpochDay
            }
        )

        provideContent {
            val tasks by tasksFlow.collectAsState(initial = initialWidgetTasks)
            WidgetContent(tasks = tasks, context = context, forceSquare = forceSquare)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent {
            WidgetContent(
                tasks = listOf(
                    TaskEntity(
                        id = 1,
                        title = context.getString(R.string.widget_preview_task),
                        dateEpochDay = LocalDate.now().toEpochDay()
                    ),
                    TaskEntity(
                        id = 2,
                        title = context.getString(R.string.widget_preview_task_two),
                        dateEpochDay = LocalDate.now().toEpochDay()
                    ),
                    TaskEntity(
                        id = 3,
                        title = context.getString(R.string.widget_preview_task_three),
                        dateEpochDay = LocalDate.now().toEpochDay()
                    )
                ),
                context = context,
                forceSquare = forceSquare
            )
        }
    }
}

class DontForgetWidget : BaseDontForgetWidget(forceSquare = false)

class DontForgetSquareWidget : BaseDontForgetWidget(forceSquare = true)

class DontForgetWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DontForgetWidget()
}

/** Square provider shown separately in the widget picker. */
class DontForgetSquareWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DontForgetSquareWidget()
}

class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: androidx.glance.GlanceId,
        parameters: ActionParameters
    ) {
        val taskId: Long = parameters[TaskIdKey] ?: return
        val task = withContext(Dispatchers.IO) {
            DontForgetDatabase.getInstance(context).taskDao().getById(taskId)
        } ?: return
        if (task.completed || !WidgetTransientCompletion.show(task)) return
        WidgetTransientCompletion.scheduleRemoval(taskId) {
            refreshDontForgetWidgets(context, firstGlanceId = glanceId)
        }
        withContext(Dispatchers.IO) {
            TaskRepository(DontForgetDatabase.getInstance(context)).completeTask(taskId)
        }
        refreshDontForgetWidgets(context, firstGlanceId = glanceId)
    }
}

@Composable
private fun WidgetContent(tasks: List<TaskEntity>, context: Context, forceSquare: Boolean) {
    val size = LocalSize.current
    val layoutSize = widgetLayoutSize(size, forceSquare)
    val compact = isCompactWidget(layoutSize, forceSquare)
    val dividerWidth = widgetDividerWidth(layoutSize.width)
    val outerPadding = if (compact) 6.dp else 12.dp
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
    val addIntent = Intent(context, MainActivity::class.java).apply {
        action = ACTION_ADD_TASK
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    GlanceTheme(colors = DynamicThemeColorProviders) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(actionStartActivity(openAppIntent)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = (if (forceSquare) {
                    GlanceModifier.size(layoutSize.width)
                } else {
                    GlanceModifier.fillMaxSize()
                })
                    .background(GlanceTheme.colors.widgetBackground)
                    .cornerRadius(android.R.dimen.system_app_widget_background_radius)
            ) {
                Image(
                    provider = ImageProvider(R.drawable.widget_accent_cutout),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
                )
                Column(
                    modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(outerPadding)
                    .clickable(actionStartActivity(openAppIntent)),
                    horizontalAlignment = Alignment.Horizontal.Start
                ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = context.getString(R.string.today),
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = if (compact) 18.sp else 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Box(
                    modifier = GlanceModifier
                        // Keep the touch target generous while making the visual button smaller.
                        .size(if (compact) 48.dp else 64.dp)
                        .clickable(actionStartActivity(addIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.widget_plus_halo),
                        contentDescription = null,
                        modifier = GlanceModifier.size(if (compact) 42.dp else 58.dp),
                        contentScale = ContentScale.FillBounds,
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
                    )
                    Box(
                        modifier = GlanceModifier
                            .size(if (compact) 28.dp else 42.dp)
                            .background(GlanceTheme.colors.primaryContainer)
                            .cornerRadius(if (compact) 14.dp else 21.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_add),
                            contentDescription = context.getString(R.string.add_task),
                            modifier = GlanceModifier.size(if (compact) 14.dp else 18.dp),
                            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer)
                        )
                    }
                }
            }
            Row(
                modifier = GlanceModifier.padding(top = if (compact) 1.dp else 4.dp, bottom = if (compact) 3.dp else 5.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Box(GlanceModifier.size(if (compact) 24.dp else 36.dp, if (compact) 3.dp else 5.dp).background(GlanceTheme.colors.primary).cornerRadius(8.dp)) {}
                Spacer(GlanceModifier.width(5.dp))
                Box(GlanceModifier.size(if (compact) 5.dp else 7.dp).background(GlanceTheme.colors.primary).cornerRadius(8.dp)) {}
            }

            if (tasks.isEmpty()) {
                EmptyWidgetState(
                    modifier = GlanceModifier.defaultWeight(),
                    compact = compact,
                    context = context
                )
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
                            compact = compact,
                            dividerWidth = dividerWidth,
                            showDivider = task.id != tasks.lastOrNull()?.id
                        )
                    }
                }
            }
                }
            }
        }
    }
}

@Composable
private fun EmptyWidgetState(modifier: GlanceModifier, compact: Boolean, context: Context) {
    Column(
        modifier = modifier
            .fillMaxWidth(),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(if (compact) 44.dp else 56.dp)
                .background(GlanceTheme.colors.tertiaryContainer)
                .cornerRadius(if (compact) 16.dp else 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_check),
                contentDescription = null,
                modifier = GlanceModifier.size(if (compact) 24.dp else 30.dp),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onTertiaryContainer)
            )
        }
        Spacer(GlanceModifier.height(if (compact) 8.dp else 12.dp))
        Text(
            text = context.getString(R.string.widget_all_clear),
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = if (compact) 14.sp else 15.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = context.getString(R.string.widget_add_hint),
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 12.sp
            )
        )
    }
}

@Composable
private fun WidgetTaskRow(
    task: TaskEntity,
    compact: Boolean,
    dividerWidth: Dp,
    showDivider: Boolean
) {
    val verticalPadding: Dp = if (compact) 2.dp else 5.dp
    val rowModifier = GlanceModifier
        .fillMaxWidth()
        .padding(vertical = verticalPadding)
        .let { modifier ->
            if (task.completed) {
                modifier
            } else {
                modifier.clickable(
                    actionRunCallback<ToggleTaskAction>(
                        parameters = actionParametersOf(TaskIdKey.to(task.id))
                    )
                )
            }
        }
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
        Box(
            modifier = GlanceModifier
                .size(if (compact) 20.dp else 26.dp)
                .background(
                    if (task.completed) {
                        GlanceTheme.colors.primaryContainer
                    } else {
                        GlanceTheme.colors.primary
                    }
                )
                    .cornerRadius(if (compact) 10.dp else 13.dp),
            contentAlignment = Alignment.Center
        ) {
            if (task.completed) {
                Image(
                    provider = ImageProvider(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = GlanceModifier.size(if (compact) 14.dp else 16.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer)
                )
            } else {
                Box(
                    modifier = GlanceModifier
                    .size(if (compact) 14.dp else 18.dp)
                        .background(GlanceTheme.colors.widgetBackground)
                        .cornerRadius(if (compact) 7.dp else 9.dp)
                ) {
                    Spacer(GlanceModifier.fillMaxSize())
                }
            }
        }
        Spacer(GlanceModifier.width(if (compact) 10.dp else 12.dp))
        Text(
            text = task.title,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                color = if (task.completed) {
                    GlanceTheme.colors.onSurfaceVariant
                } else {
                    GlanceTheme.colors.onSurface
                },
                fontSize = if (compact) 14.sp else 16.sp,
                fontWeight = FontWeight.Normal,
                textDecoration = if (task.completed) {
                    androidx.glance.text.TextDecoration.LineThrough
                } else {
                    androidx.glance.text.TextDecoration.None
                }
            ),
            maxLines = if (compact) 1 else 2
        )
        }
        if (showDivider) {
            Box(
                modifier = GlanceModifier
                    .width(dividerWidth)
                    .height(1.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
            ) {}
        }
    }
}
