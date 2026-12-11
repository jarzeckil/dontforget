package com.jarzeckil.dontforget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.jarzeckil.dontforget.ACTION_ADD_TASK
import com.jarzeckil.dontforget.ACTION_OPEN_PLAN
import com.jarzeckil.dontforget.MainActivity
import com.jarzeckil.dontforget.R
import com.jarzeckil.dontforget.data.DontForgetDatabase
import com.jarzeckil.dontforget.data.TaskEntity
import com.jarzeckil.dontforget.data.TaskRepository
import com.jarzeckil.dontforget.data.SettingsStore
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

val TaskIdKey = ActionParameters.Key<Long>("task_id")
val AllowUncompleteKey = ActionParameters.Key<Boolean>("allow_uncomplete")

private fun upcomingSectionTitle(context: Context, day: Long?, today: Long): String = when (day) {
    null -> context.getString(R.string.overdue)
    today -> context.getString(R.string.today)
    today + 1 -> context.getString(R.string.tomorrow)
    else -> {
        val date = LocalDate.ofEpochDay(day)
        val pattern = if (date.year == LocalDate.ofEpochDay(today).year) "EEE, d MMM" else "EEE, d MMM yyyy"
        date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }
}

internal fun isCompactWidget(size: DpSize): Boolean =
    size.width < 180.dp || size.height < 180.dp

internal fun squareWidgetSize(size: DpSize): Dp =
    minOf(size.width, size.height)

internal fun widgetLayoutSize(size: DpSize, forceSquare: Boolean): DpSize =
    if (forceSquare) {
        val side = squareWidgetSize(size)
        DpSize(side, side)
    } else {
        size
    }

internal fun usesTargetSquareProportions(side: Dp): Boolean = side >= 180.dp

abstract class BaseDontForgetWidget(
    private val forceSquare: Boolean,
    private val upcoming: Boolean = false
) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = if (forceSquare) {
        SizeMode.Responsive(setOf(DpSize(220.dp, 220.dp), DpSize(330.dp, 330.dp)))
    } else {
        SizeMode.Responsive(setOf(DpSize(220.dp, 140.dp), DpSize(220.dp, 220.dp)))
    }

    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val database = DontForgetDatabase.getInstance(context)
        val repository = TaskRepository(database)
        repository.synchronizeRecurrencesThrough(LocalDate.now().toEpochDay())
        if (upcoming) repository.ensureNextRecurringOccurrences()
        val taskDao = database.taskDao()
        val settingsStore = SettingsStore(context)
        val initialSettings = settingsStore.settings.first()
        val dateEpochDay = LocalDate.now().toEpochDay()
        val initialTasks = withContext(Dispatchers.IO) {
            if (upcoming) taskDao.getActiveTasks() else taskDao.getTasksForDate(dateEpochDay)
        }
        val tasksFlow = combine(
            if (upcoming) taskDao.observeActiveTasks() else taskDao.observeTasksForDate(dateEpochDay),
            WidgetTransientCompletion.tasks,
            settingsStore.settings
        ) { allTasks, transientCompletedTasks, settings ->
            if (upcoming) {
                tasksForUpcomingWidget(allTasks, dateEpochDay, transientCompletedTasks)
            } else tasksForWidget(
                activeTasks = allTasks,
                transientCompletedTasks = transientCompletedTasks.filter {
                    it.dateEpochDay == dateEpochDay
                },
                showCompleted = settings.showCompletedInWidget
            )
        }
        val initialWidgetTasks = if (upcoming) {
            tasksForUpcomingWidget(initialTasks, dateEpochDay, WidgetTransientCompletion.tasks.value)
        } else tasksForWidget(
            activeTasks = initialTasks,
            transientCompletedTasks = WidgetTransientCompletion.tasks.value.filter {
                it.dateEpochDay == dateEpochDay
            },
            showCompleted = initialSettings.showCompletedInWidget
        )

        provideContent {
            val tasks by tasksFlow.collectAsState(initial = initialWidgetTasks)
            WidgetContent(
                tasks = tasks, context = context, forceSquare = forceSquare,
                upcoming = upcoming, todayEpochDay = dateEpochDay
            )
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent {
            WidgetContent(
                tasks = listOf(
                    TaskEntity(
                        id = 1,
                        title = context.getString(R.string.widget_preview_task),
                        dateEpochDay = LocalDate.now().toEpochDay() - if (upcoming) 1 else 0
                    ),
                    TaskEntity(
                        id = 2,
                        title = context.getString(R.string.widget_preview_task_two),
                        dateEpochDay = LocalDate.now().toEpochDay()
                    ),
                    TaskEntity(
                        id = 3,
                        title = context.getString(R.string.widget_preview_task_three),
                        dateEpochDay = LocalDate.now().toEpochDay() + if (upcoming) 1 else 0
                    )
                ),
                context = context,
                forceSquare = forceSquare,
                upcoming = upcoming
            )
        }
    }
}

class DontForgetWidget : BaseDontForgetWidget(forceSquare = false)

class DontForgetSquareWidget : BaseDontForgetWidget(forceSquare = true)

class DontForgetUpcomingWidget : BaseDontForgetWidget(forceSquare = false, upcoming = true)

class DontForgetUpcomingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DontForgetUpcomingWidget()
}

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
        val settings = SettingsStore(context).settings.first()
        if (task.completed) {
            if (settings.showCompletedInWidget && parameters[AllowUncompleteKey] != false) {
                withContext(Dispatchers.IO) { TaskRepository(DontForgetDatabase.getInstance(context)).uncompleteTask(taskId) }
                refreshDontForgetWidgets(context, firstGlanceId = glanceId)
            }
            return
        }
        if (!WidgetTransientCompletion.show(task)) return
        WidgetTransientCompletion.scheduleRemoval(taskId) { refreshDontForgetWidgets(context, firstGlanceId = glanceId) }
        withContext(Dispatchers.IO) {
            TaskRepository(DontForgetDatabase.getInstance(context)).completeTask(taskId)
        }
        refreshDontForgetWidgets(context, firstGlanceId = glanceId)
    }
}

private data class WidgetMetrics(
    val outerPadding: Dp,
    val titleFontSize: TextUnit,
    val titleStartInset: Dp,
    val addTouchSize: Dp,
    val addCookieSize: Dp,
    val addIconSize: Dp,
    val headerBottomSpacing: Dp,
    val pillHorizontalPadding: Dp,
    val pillVerticalPadding: Dp,
    val pillRadius: Dp,
    val pillGap: Dp,
    val sectionFontSize: TextUnit,
    val taskFontSize: TextUnit,
    val taskMaxLines: Int,
    val emptyContainerSize: Dp,
    val emptyCornerRadius: Dp,
    val emptyIconSize: Dp,
    val emptySpacer: Dp,
    val emptyTitleFontSize: TextUnit
)

private fun responsiveWidgetMetrics(compact: Boolean): WidgetMetrics = WidgetMetrics(
    outerPadding = if (compact) 8.dp else 14.dp,
    titleFontSize = if (compact) 17.sp else 21.sp,
    titleStartInset = if (compact) 4.dp else 6.dp,
    addTouchSize = if (compact) 40.dp else 48.dp,
    addCookieSize = if (compact) 32.dp else 40.dp,
    addIconSize = if (compact) 16.dp else 20.dp,
    headerBottomSpacing = if (compact) 4.dp else 8.dp,
    pillHorizontalPadding = if (compact) 12.dp else 16.dp,
    pillVerticalPadding = if (compact) 7.dp else 10.dp,
    pillRadius = if (compact) 16.dp else 20.dp,
    pillGap = if (compact) 5.dp else 8.dp,
    sectionFontSize = if (compact) 11.sp else 12.sp,
    taskFontSize = if (compact) 13.sp else 15.sp,
    taskMaxLines = if (compact) 1 else 2,
    emptyContainerSize = if (compact) 44.dp else 56.dp,
    emptyCornerRadius = if (compact) 16.dp else 20.dp,
    emptyIconSize = if (compact) 24.dp else 30.dp,
    emptySpacer = if (compact) 8.dp else 12.dp,
    emptyTitleFontSize = if (compact) 14.sp else 15.sp
)

private fun scaledDp(side: Dp, fraction: Float, minimum: Dp, maximum: Dp): Dp =
    (side.value * fraction).coerceIn(minimum.value, maximum.value).dp

private fun scaledSp(side: Dp, fraction: Float, minimum: Float, maximum: Float): TextUnit =
    (side.value * fraction).coerceIn(minimum, maximum).sp

/** Proportions follow the agreed reference widget, scaled with the square side. */
private fun squareWidgetMetrics(side: Dp): WidgetMetrics {
    val emptyContainerSize = scaledDp(side, 0.20f, 40.dp, 56.dp)
    return WidgetMetrics(
        outerPadding = scaledDp(side, 0.064f, 10.dp, 22.dp),
        titleFontSize = scaledSp(side, 0.092f, 17f, 28f),
        titleStartInset = scaledDp(side, 0.026f, 4.dp, 9.dp),
        addTouchSize = scaledDp(side, 0.21f, 40.dp, 64.dp),
        addCookieSize = scaledDp(side, 0.17f, 32.dp, 54.dp),
        addIconSize = scaledDp(side, 0.08f, 16.dp, 26.dp),
        headerBottomSpacing = scaledDp(side, 0.03f, 4.dp, 10.dp),
        pillHorizontalPadding = scaledDp(side, 0.066f, 12.dp, 22.dp),
        pillVerticalPadding = scaledDp(side, 0.04f, 7.dp, 13.dp),
        pillRadius = scaledDp(side, 0.09f, 16.dp, 28.dp),
        pillGap = scaledDp(side, 0.036f, 5.dp, 12.dp),
        sectionFontSize = scaledSp(side, 0.05f, 11f, 15f),
        taskFontSize = scaledSp(side, 0.064f, 13f, 20f),
        taskMaxLines = 2,
        emptyContainerSize = emptyContainerSize,
        emptyCornerRadius = (emptyContainerSize.value * 0.36f).dp,
        emptyIconSize = (emptyContainerSize.value * 0.55f).dp,
        emptySpacer = scaledDp(side, 0.04f, 7.dp, 12.dp),
        emptyTitleFontSize = scaledSp(side, 0.065f, 13f, 16f)
    )
}

@Composable
private fun WidgetContent(
    tasks: List<TaskEntity>,
    context: Context,
    forceSquare: Boolean,
    upcoming: Boolean = false,
    todayEpochDay: Long = LocalDate.now().toEpochDay()
) {
    val size = LocalSize.current
    val layoutSize = widgetLayoutSize(size, forceSquare)
    val compact = isCompactWidget(layoutSize)
    val metrics = if (forceSquare && usesTargetSquareProportions(layoutSize.width)) {
        squareWidgetMetrics(layoutSize.width)
    } else {
        responsiveWidgetMetrics(compact)
    }
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        action = ACTION_OPEN_PLAN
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
            Column(
                modifier = (if (forceSquare) {
                    GlanceModifier.size(layoutSize.width)
                } else {
                    GlanceModifier.fillMaxSize()
                })
                    // Widget appearance is intentionally independent from the app
                    // background preference and always uses its dynamic surface.
                    .background(GlanceTheme.colors.widgetBackground)
                    .cornerRadius(android.R.dimen.system_app_widget_background_radius)
                    .padding(metrics.outerPadding)
                    .clickable(actionStartActivity(openAppIntent)),
                horizontalAlignment = Alignment.Horizontal.Start
            ) {
                WidgetHeader(
                    title = context.getString(if (upcoming) R.string.plan else R.string.today),
                    addIntent = addIntent,
                    metrics = metrics,
                    context = context
                )
                Spacer(GlanceModifier.height(metrics.headerBottomSpacing))
                if (tasks.isEmpty()) {
                    EmptyWidgetState(
                        modifier = GlanceModifier.defaultWeight(),
                        metrics = metrics,
                        context = context,
                        upcoming = upcoming
                    )
                } else {
                    LazyColumn(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        horizontalAlignment = Alignment.Horizontal.Start
                    ) {
                        if (upcoming) {
                            upcomingWidgetSections(tasks, todayEpochDay).entries.forEachIndexed { index, (day, sectionTasks) ->
                                item(itemId = upcomingSectionId(day)) {
                                    Text(
                                        text = upcomingSectionTitle(context, day, todayEpochDay),
                                        modifier = GlanceModifier.fillMaxWidth()
                                            .padding(
                                                start = metrics.pillHorizontalPadding,
                                                top = if (index == 0) 0.dp else metrics.pillGap / 2,
                                                bottom = metrics.pillGap / 2
                                            )
                                            .clickable(actionStartActivity(openAppIntent)),
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = if (day == null) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
                                            fontSize = metrics.sectionFontSize,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                items(items = sectionTasks, itemId = { it.id }) { task ->
                                    WidgetTaskPill(task = task, metrics = metrics, allowUncomplete = false)
                                }
                            }
                        } else items(items = tasks, itemId = { it.id }) { task ->
                            WidgetTaskPill(task = task, metrics = metrics)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetHeader(
    title: String,
    addIntent: Intent,
    metrics: WidgetMetrics,
    context: Context
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = title,
            modifier = GlanceModifier.defaultWeight().padding(start = metrics.titleStartInset),
            maxLines = 1,
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = metrics.titleFontSize,
                fontWeight = FontWeight.Bold
            )
        )
        Box(
            modifier = GlanceModifier
                // Keep the touch target generous while the visible cookie stays compact.
                .size(metrics.addTouchSize)
                .clickable(actionStartActivity(addIntent)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.widget_add_cookie),
                contentDescription = null,
                modifier = GlanceModifier.size(metrics.addCookieSize),
                contentScale = ContentScale.FillBounds,
                colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
            )
            Image(
                provider = ImageProvider(R.drawable.ic_add),
                contentDescription = context.getString(R.string.add_task),
                modifier = GlanceModifier.size(metrics.addIconSize),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary)
            )
        }
    }
}

@Composable
private fun EmptyWidgetState(
    modifier: GlanceModifier,
    metrics: WidgetMetrics,
    context: Context,
    upcoming: Boolean = false
) {
    Column(
        modifier = modifier
            .fillMaxWidth(),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(metrics.emptyContainerSize)
                .background(GlanceTheme.colors.secondaryContainer)
                .cornerRadius(metrics.emptyCornerRadius),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_task_all_clear),
                contentDescription = null,
                modifier = GlanceModifier.size(metrics.emptyIconSize),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer)
            )
        }
        Spacer(GlanceModifier.height(metrics.emptySpacer))
        Text(
            text = context.getString(if (upcoming) R.string.widget_upcoming_all_clear else R.string.widget_all_clear),
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = metrics.emptyTitleFontSize,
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

/** A filled, fully rounded task row; tapping it completes the task. */
@Composable
private fun WidgetTaskPill(
    task: TaskEntity,
    metrics: WidgetMetrics,
    allowUncomplete: Boolean = true
) {
    Column(
        modifier = GlanceModifier.fillMaxWidth().padding(bottom = metrics.pillGap)
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.secondaryContainer)
                .cornerRadius(metrics.pillRadius)
                .padding(
                    horizontal = metrics.pillHorizontalPadding,
                    vertical = metrics.pillVerticalPadding
                )
                .clickable(
                    actionRunCallback<ToggleTaskAction>(
                        parameters = actionParametersOf(
                            TaskIdKey.to(task.id),
                            AllowUncompleteKey.to(allowUncomplete)
                        )
                    )
                ),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = task.title,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(
                    // A completed pill stays in place with faded text, like the
                    // reference design, instead of a separate check control.
                    color = if (task.completed) {
                        GlanceTheme.colors.outline
                    } else {
                        GlanceTheme.colors.onSecondaryContainer
                    },
                    fontSize = metrics.taskFontSize,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = metrics.taskMaxLines
            )
        }
    }
}
