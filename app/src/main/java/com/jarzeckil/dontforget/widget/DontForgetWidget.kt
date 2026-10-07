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
import androidx.glance.layout.width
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

private const val WIDGET_DIVIDER_FRACTION = 0.72f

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
    val addTouchSize: Dp,
    val addHaloSize: Dp,
    val addContainerSize: Dp,
    val addIconSize: Dp,
    val accentTopPadding: Dp,
    val accentBottomPadding: Dp,
    val accentDashWidth: Dp,
    val accentDashHeight: Dp,
    val accentGap: Dp,
    val accentDotSize: Dp,
    val taskVerticalPadding: Dp,
    val taskControlSize: Dp,
    val taskInnerSize: Dp,
    val taskCheckSize: Dp,
    val taskGap: Dp,
    val taskFontSize: TextUnit,
    val taskMaxLines: Int,
    val emptyContainerSize: Dp,
    val emptyCornerRadius: Dp,
    val emptyIconSize: Dp,
    val emptySpacer: Dp,
    val emptyTitleFontSize: TextUnit
)

private fun responsiveWidgetMetrics(compact: Boolean): WidgetMetrics = WidgetMetrics(
    outerPadding = if (compact) 6.dp else 12.dp,
    titleFontSize = if (compact) 18.sp else 24.sp,
    addTouchSize = if (compact) 48.dp else 64.dp,
    addHaloSize = if (compact) 42.dp else 58.dp,
    addContainerSize = if (compact) 28.dp else 42.dp,
    addIconSize = if (compact) 14.dp else 18.dp,
    accentTopPadding = if (compact) 1.dp else 4.dp,
    accentBottomPadding = if (compact) 3.dp else 5.dp,
    accentDashWidth = if (compact) 24.dp else 36.dp,
    accentDashHeight = if (compact) 3.dp else 5.dp,
    accentGap = 5.dp,
    accentDotSize = if (compact) 5.dp else 7.dp,
    taskVerticalPadding = if (compact) 2.dp else 5.dp,
    taskControlSize = if (compact) 20.dp else 26.dp,
    taskInnerSize = if (compact) 14.dp else 18.dp,
    taskCheckSize = if (compact) 14.dp else 16.dp,
    taskGap = if (compact) 10.dp else 12.dp,
    taskFontSize = if (compact) 14.sp else 16.sp,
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

private fun squareWidgetMetrics(side: Dp): WidgetMetrics {
    val taskControlSize = scaledDp(side, 0.095f, 18.dp, 28.dp)
    val addContainerSize = scaledDp(side, 0.14f, 26.dp, 42.dp)
    val emptyContainerSize = scaledDp(side, 0.20f, 40.dp, 56.dp)
    return WidgetMetrics(
        outerPadding = scaledDp(side, 0.07f, 10.dp, 24.dp),
        titleFontSize = scaledSp(side, 0.10f, 18f, 30f),
        addTouchSize = scaledDp(side, 0.22f, 40.dp, 64.dp),
        addHaloSize = scaledDp(side, 0.20f, 36.dp, 58.dp),
        addContainerSize = addContainerSize,
        addIconSize = scaledDp(side, 0.07f, 13.dp, 18.dp),
        accentTopPadding = scaledDp(side, 0.008f, 1.dp, 3.dp),
        accentBottomPadding = scaledDp(side, 0.012f, 2.dp, 4.dp),
        accentDashWidth = scaledDp(side, 0.13f, 24.dp, 40.dp),
        accentDashHeight = scaledDp(side, 0.018f, 3.dp, 5.dp),
        accentGap = scaledDp(side, 0.025f, 5.dp, 8.dp),
        accentDotSize = scaledDp(side, 0.025f, 5.dp, 8.dp),
        taskVerticalPadding = scaledDp(side, 0.045f, 6.dp, 16.dp),
        taskControlSize = taskControlSize,
        taskInnerSize = (taskControlSize.value * 0.70f).dp,
        taskCheckSize = (taskControlSize.value * 0.70f).dp,
        taskGap = scaledDp(side, 0.045f, 8.dp, 14.dp),
        taskFontSize = scaledSp(side, 0.075f, 14f, 21f),
        taskMaxLines = 1,
        emptyContainerSize = emptyContainerSize,
        emptyCornerRadius = (emptyContainerSize.value * 0.36f).dp,
        emptyIconSize = (emptyContainerSize.value * 0.55f).dp,
        emptySpacer = scaledDp(side, 0.04f, 7.dp, 12.dp),
        emptyTitleFontSize = scaledSp(side, 0.065f, 13f, 16f)
    )
}

private fun squareTaskViewportHeight(metrics: WidgetMetrics): Dp {
    val rowHeight = metrics.taskControlSize.value +
        (metrics.taskVerticalPadding.value * 2f) + 1f
    return (rowHeight * 3f).dp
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
    val targetSquareProportions = forceSquare && usesTargetSquareProportions(layoutSize.width)
    val metrics = if (targetSquareProportions) {
        squareWidgetMetrics(layoutSize.width)
    } else {
        responsiveWidgetMetrics(compact)
    }
    val dividerWidth = widgetDividerWidth(layoutSize.width)
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        if (upcoming) action = ACTION_OPEN_PLAN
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
                    // Widget appearance is intentionally independent from the app
                    // background preference and always uses its dynamic surface.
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
                    .padding(metrics.outerPadding)
                    .clickable(actionStartActivity(openAppIntent)),
                    horizontalAlignment = Alignment.Horizontal.Start
                ) {
            if (!upcoming) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = context.getString(R.string.today),
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = metrics.titleFontSize,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Box(
                        modifier = GlanceModifier
                            // Keep the touch target generous while making the visual button smaller.
                            .size(metrics.addTouchSize)
                            .clickable(actionStartActivity(addIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.widget_plus_halo),
                            contentDescription = null,
                            modifier = GlanceModifier.size(metrics.addHaloSize),
                            contentScale = ContentScale.FillBounds,
                            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
                        )
                        Box(
                            modifier = GlanceModifier
                                .size(metrics.addContainerSize)
                                .background(GlanceTheme.colors.primaryContainer)
                                .cornerRadius((metrics.addContainerSize.value / 2f).dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_add),
                                contentDescription = context.getString(R.string.add_task),
                                modifier = GlanceModifier.size(metrics.addIconSize),
                                colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer)
                            )
                        }
                    }
                }
                Row(
                    modifier = GlanceModifier.padding(
                        top = metrics.accentTopPadding,
                        bottom = metrics.accentBottomPadding
                    ),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Box(
                        GlanceModifier
                            .size(metrics.accentDashWidth, metrics.accentDashHeight)
                            .background(GlanceTheme.colors.primary)
                            .cornerRadius(8.dp)
                    ) {}
                    Spacer(GlanceModifier.width(metrics.accentGap))
                    Box(
                        GlanceModifier
                            .size(metrics.accentDotSize)
                            .background(GlanceTheme.colors.primary)
                            .cornerRadius(8.dp)
                    ) {}
                }
            } else if (tasks.isEmpty()) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Spacer(GlanceModifier.defaultWeight())
                    CompactWidgetAddButton(context, addIntent)
                }
            }

            if (tasks.isEmpty()) {
                EmptyWidgetState(
                    modifier = GlanceModifier.defaultWeight(),
                    metrics = metrics,
                    context = context,
                    upcoming = upcoming
                )
            } else {
                LazyColumn(
                    modifier = GlanceModifier.fillMaxWidth().let { modifier ->
                        if (targetSquareProportions) {
                            modifier.height(squareTaskViewportHeight(metrics))
                        } else {
                            modifier.defaultWeight()
                        }
                    },
                    horizontalAlignment = Alignment.Horizontal.Start
                ) {
                    if (upcoming) {
                        upcomingWidgetSections(tasks, todayEpochDay).entries.forEachIndexed { index, (day, sectionTasks) ->
                            item(itemId = upcomingSectionId(day)) {
                                Row(
                                    modifier = GlanceModifier.fillMaxWidth()
                                        .padding(top = if (index == 0) 0.dp else 8.dp, bottom = 4.dp)
                                        .clickable(actionStartActivity(openAppIntent)),
                                    verticalAlignment = Alignment.Vertical.CenterVertically
                                ) {
                                    Text(
                                        text = upcomingSectionTitle(context, day, todayEpochDay),
                                        modifier = GlanceModifier.defaultWeight(),
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    if (index == 0) CompactWidgetAddButton(context, addIntent)
                                }
                            }
                            items(items = sectionTasks, itemId = { it.id }) { task ->
                                WidgetTaskRow(
                                    task = task,
                                    metrics = metrics,
                                    dividerWidth = dividerWidth,
                                    showDivider = task.id != sectionTasks.last().id,
                                    useCard = false,
                                    allowUncomplete = false
                                )
                            }
                        }
                    } else items(items = tasks, itemId = { it.id }) { task ->
                            WidgetTaskRow(
                                task = task,
                                metrics = metrics,
                                dividerWidth = dividerWidth,
                                showDivider = task.id != tasks.lastOrNull()?.id,
                                useCard = false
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
private fun CompactWidgetAddButton(context: Context, addIntent: Intent) {
    Box(
        modifier = GlanceModifier.size(40.dp).clickable(actionStartActivity(addIntent)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = GlanceModifier.size(26.dp)
                .background(GlanceTheme.colors.primaryContainer)
                .cornerRadius(13.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_add),
                contentDescription = context.getString(R.string.add_task),
                modifier = GlanceModifier.size(18.dp),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer)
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
                .background(GlanceTheme.colors.tertiaryContainer)
                .cornerRadius(metrics.emptyCornerRadius),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_task_all_clear),
                contentDescription = null,
                modifier = GlanceModifier.size(metrics.emptyIconSize),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onTertiaryContainer)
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

@Composable
private fun WidgetTaskRow(
    task: TaskEntity,
    metrics: WidgetMetrics,
    dividerWidth: Dp,
    showDivider: Boolean,
    useCard: Boolean,
    allowUncomplete: Boolean = true
) {
    val rowModifier = GlanceModifier
        .fillMaxWidth()
        .padding(vertical = metrics.taskVerticalPadding)
        .clickable(
            actionRunCallback<ToggleTaskAction>(
                parameters = actionParametersOf(TaskIdKey.to(task.id), AllowUncompleteKey.to(allowUncomplete))
            )
        )
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = if (useCard) rowModifier.background(GlanceTheme.colors.primaryContainer).cornerRadius(16.dp) else rowModifier,
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
        Box(
            modifier = GlanceModifier
                .size(metrics.taskControlSize)
                .background(
                    if (task.completed) {
                        GlanceTheme.colors.primaryContainer
                    } else {
                        GlanceTheme.colors.primary
                    }
                )
                    .cornerRadius((metrics.taskControlSize.value / 2f).dp),
            contentAlignment = Alignment.Center
        ) {
            if (task.completed) {
                Image(
                    provider = ImageProvider(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = GlanceModifier.size(metrics.taskCheckSize),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer)
                )
            } else {
                Box(
                    modifier = GlanceModifier
                    .size(metrics.taskInnerSize)
                        .background(GlanceTheme.colors.widgetBackground)
                        .cornerRadius((metrics.taskInnerSize.value / 2f).dp)
                ) {
                    Spacer(GlanceModifier.fillMaxSize())
                }
            }
        }
        Spacer(GlanceModifier.width(metrics.taskGap))
        Text(
            text = task.title,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                color = if (task.completed) {
                    GlanceTheme.colors.onSurfaceVariant
                } else {
                    // The decorative accent uses the dynamic primary color.  Using the
                    // background's foreground color here keeps task labels distinct from that
                    // accent, especially with palettes where primary and onSurface are both
                    // light/pink.
                    GlanceTheme.colors.onBackground
                },
                fontSize = metrics.taskFontSize,
                fontWeight = FontWeight.Normal,
                textDecoration = if (task.completed) {
                    androidx.glance.text.TextDecoration.LineThrough
                } else {
                    androidx.glance.text.TextDecoration.None
                }
            ),
            maxLines = metrics.taskMaxLines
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
