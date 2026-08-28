package com.jarzeckil.dontforget

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

private val fullDateFormatter: DateTimeFormatter
    get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.getDefault())
private val mediumDateFormatter: DateTimeFormatter
    get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())

private enum class AppDestination { TODAY, HISTORY }

private enum class CompletionPhase { CONFIRMED, EXITING }

private const val COMPLETION_CONFIRMATION_MILLIS = 240L

private data class CompletingTask(
    val task: TaskEntity,
    val phase: CompletionPhase = CompletionPhase.CONFIRMED
)

@Composable
fun DontForgetApp(
    viewModel: TaskViewModel,
    openAddTask: Boolean = false,
    onOpenAddTaskConsumed: () -> Unit = {}
) {
    val todayTasks by viewModel.todayTasks.collectAsStateWithLifecycle()
    val completedTasks by viewModel.completedTasks.collectAsStateWithLifecycle()
    val todayDate by viewModel.todayDate.collectAsStateWithLifecycle()
    var destination by rememberSaveable { mutableStateOf(AppDestination.TODAY) }
    var showTaskSheet by rememberSaveable { mutableStateOf(false) }
    var selectedTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedTask = remember(selectedTaskId, todayTasks, completedTasks) {
        (todayTasks + completedTasks).firstOrNull { it.id == selectedTaskId }
    }

    LaunchedEffect(openAddTask) {
        if (openAddTask) {
            selectedTaskId = null
            showTaskSheet = true
            onOpenAddTaskConsumed()
        }
    }

    BackHandler(enabled = destination == AppDestination.HISTORY) {
        destination = AppDestination.TODAY
    }

    fun addTask() {
        selectedTaskId = null
        showTaskSheet = true
    }

    fun editTask(task: TaskEntity) {
        selectedTaskId = task.id
        showTaskSheet = true
    }

    val motionScheme = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            if (targetState == AppDestination.HISTORY) {
                (slideInHorizontally(
                    animationSpec = motionScheme.defaultSpatialSpec()
                ) { it / 5 } + fadeIn(motionScheme.defaultEffectsSpec())) togetherWith
                    (slideOutHorizontally(
                        animationSpec = motionScheme.defaultSpatialSpec()
                    ) { -it / 5 } + fadeOut(motionScheme.defaultEffectsSpec()))
            } else {
                (slideInHorizontally(
                    animationSpec = motionScheme.defaultSpatialSpec()
                ) { -it / 5 } + fadeIn(motionScheme.defaultEffectsSpec())) togetherWith
                    (slideOutHorizontally(
                        animationSpec = motionScheme.defaultSpatialSpec()
                    ) { it / 5 } + fadeOut(motionScheme.defaultEffectsSpec()))
            }
        },
        label = "screen navigation"
    ) { screen ->
        when (screen) {
            AppDestination.TODAY -> TodayScreen(
                date = todayDate,
                tasks = todayTasks,
                onAddTask = ::addTask,
                onEditTask = ::editTask,
                onCompleteTask = viewModel::completeTask,
                onUncompleteTask = viewModel::uncompleteTask,
                onOpenHistory = { destination = AppDestination.HISTORY }
            )

            AppDestination.HISTORY -> HistoryScreen(
                tasks = completedTasks,
                onBack = { destination = AppDestination.TODAY },
                onEditTask = ::editTask,
                onUncompleteTask = viewModel::uncompleteTask
            )
        }
    }

    if (showTaskSheet) {
        TaskEditorSheet(
            task = selectedTask,
            defaultDate = todayDate,
            onDismiss = {
                selectedTaskId = null
                showTaskSheet = false
            },
            onDelete = { task ->
                viewModel.deleteTask(task)
                selectedTaskId = null
                showTaskSheet = false
            },
            onSave = { task, title, date, recurrence, interval ->
                viewModel.saveTask(task, title, date, recurrence, interval) {
                    selectedTaskId = null
                    showTaskSheet = false
                }
            }
        )
    }
}

@Composable
private fun TodayScreen(
    date: LocalDate,
    tasks: List<TaskEntity>,
    onAddTask: () -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onCompleteTask: (Long) -> Unit,
    onUncompleteTask: (Long) -> Unit,
    onOpenHistory: () -> Unit,
) {
    val completingTasks = remember { mutableStateMapOf<Long, CompletingTask>() }
    val completionScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val hapticFeedback = LocalHapticFeedback.current
    val completedMessage = stringResource(R.string.task_completed)
    val undoLabel = stringResource(R.string.undo)
    val activeTasks = buildList {
        addAll(tasks.filterNot(TaskEntity::completed))
        addAll(completingTasks.values.map { it.task })
    }.distinctBy(TaskEntity::id).sortedWith(compareBy<TaskEntity> { it.createdAt }.thenBy { it.id })
    val completedToday = tasks.filter { it.completed && it.id !in completingTasks }
    var completedExpanded by remember(activeTasks.isEmpty()) {
        mutableStateOf(activeTasks.isEmpty())
    }

    fun completeTask(task: TaskEntity) {
        if (completingTasks.containsKey(task.id)) return
        completingTasks[task.id] = CompletingTask(task.copy(completed = true))
        onCompleteTask(task.id)
        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
        completionScope.launch {
            val durationScale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
            delay((COMPLETION_CONFIRMATION_MILLIS * durationScale).toLong())
            completingTasks[task.id]?.let { pending ->
                completingTasks[task.id] = pending.copy(phase = CompletionPhase.EXITING)
            }
        }
        completionScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = completedMessage,
                actionLabel = undoLabel
            )
            if (result == SnackbarResult.ActionPerformed) {
                completingTasks.remove(task.id)
                onUncompleteTask(task.id)
            }
        }
    }

    TaskListScaffold(
        title = stringResource(R.string.today),
        subtitle = date.format(fullDateFormatter),
        onAddTask = onAddTask,
        historyAction = onOpenHistory,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { contentPadding ->
        val motionScheme = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = tasks.isEmpty(),
            transitionSpec = {
                (fadeIn(motionScheme.defaultEffectsSpec()) +
                    scaleIn(
                        initialScale = 0.98f,
                        animationSpec = motionScheme.defaultSpatialSpec()
                    )) togetherWith
                    (fadeOut(motionScheme.defaultEffectsSpec()) +
                        scaleOut(
                            targetScale = 0.98f,
                            animationSpec = motionScheme.defaultSpatialSpec()
                        ))
            },
            label = "today empty state"
        ) { isEmpty ->
            if (isEmpty) {
                EmptyState(
                    title = stringResource(R.string.all_clear_today),
                    subtitle = stringResource(R.string.add_task_supporting),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                if (activeTasks.isNotEmpty()) {
                    itemsIndexed(
                        items = activeTasks,
                        key = { _, task -> "active-${task.id}" }
                    ) { index, task ->
                        TaskGroupRow(
                            modifier = Modifier.animateItem(
                                fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec()
                            ),
                            task = task,
                            index = index,
                            count = activeTasks.size,
                            onEditTask = onEditTask,
                            onToggleTask = { completeTask(task) },
                            completionPhase = completingTasks[task.id]?.phase,
                            onExitFinished = { completingTasks.remove(task.id) }
                        )
                    }
                }

                if (completedToday.isNotEmpty()) {
                    item(key = "completed-header") {
                        Spacer(Modifier.height(12.dp))
                        CompletedSectionHeader(
                            count = completedToday.size,
                            expanded = completedExpanded,
                            onClick = { completedExpanded = !completedExpanded }
                        )
                    }
                    if (completedExpanded) {
                        itemsIndexed(
                            items = completedToday,
                            key = { _, task -> "completed-${task.id}" }
                        ) { index, task ->
                            TaskGroupRow(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                    placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                    fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec()
                                ),
                                task = task,
                                index = index,
                                count = completedToday.size,
                                onEditTask = onEditTask,
                                onToggleTask = { onUncompleteTask(task.id) }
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
private fun HistoryScreen(
    tasks: List<TaskEntity>,
    onBack: () -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onUncompleteTask: (Long) -> Unit
) {
    TaskListScaffold(
        title = stringResource(R.string.completed),
        onAddTask = {},
        showFab = false,
        backAction = onBack,
        compactTopBar = true
    ) { contentPadding ->
        val motionScheme = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = tasks.isEmpty(),
            transitionSpec = {
                (fadeIn(motionScheme.defaultEffectsSpec()) +
                    scaleIn(
                        initialScale = 0.98f,
                        animationSpec = motionScheme.defaultSpatialSpec()
                    )) togetherWith
                    (fadeOut(motionScheme.defaultEffectsSpec()) +
                        scaleOut(
                            targetScale = 0.98f,
                            animationSpec = motionScheme.defaultSpatialSpec()
                        ))
            },
            label = "history empty state"
        ) { isEmpty ->
            if (isEmpty) {
                EmptyState(
                    title = stringResource(R.string.no_completed_tasks),
                    subtitle = stringResource(R.string.completed_tasks_supporting),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                )
            } else {
                val groupedTasks = remember(tasks) {
                    tasks.groupBy { task ->
                        task.completedAt?.let { timestamp ->
                            Instant.ofEpochMilli(timestamp)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                        } ?: LocalDate.ofEpochDay(task.dateEpochDay)
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                groupedTasks.entries.forEachIndexed { groupIndex, (date, dateTasks) ->
                    item(key = "history-date-$date") {
                        if (groupIndex > 0) Spacer(Modifier.height(12.dp))
                        Text(
                            text = date.format(mediumDateFormatter),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    itemsIndexed(
                        items = dateTasks,
                        key = { _, task -> "history-${date}-${task.id}" }
                    ) { index, task ->
                        TaskGroupRow(
                            modifier = Modifier.animateItem(
                                fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec()
                            ),
                            task = task,
                            index = index,
                            count = dateTasks.size,
                            onEditTask = onEditTask,
                            onToggleTask = { onUncompleteTask(task.id) }
                        )
                    }
                }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TaskListScaffold(
    title: String,
    subtitle: String? = null,
    onAddTask: () -> Unit,
    showFab: Boolean = true,
    historyAction: (() -> Unit)? = null,
    backAction: (() -> Unit)? = null,
    compactTopBar: Boolean = false,
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val addTaskDescription = stringResource(R.string.add_task)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val isHero = subtitle != null
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (compactTopBar) {
                TopAppBar(
                    title = { Text(text = title, style = MaterialTheme.typography.headlineSmall) },
                    navigationIcon = {
                        if (backAction != null) {
                            IconButton(onClick = backAction) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_back),
                                    contentDescription = stringResource(R.string.back)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            } else {
                LargeFlexibleTopAppBar(
                    title = {
                        Text(
                            text = title,
                            style = if (isHero) {
                                MaterialTheme.typography.displaySmall
                            } else {
                                MaterialTheme.typography.headlineMedium
                            }
                        )
                    },
                    subtitle = subtitle?.let { value ->
                        {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        if (backAction != null) {
                            IconButton(onClick = backAction) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_back),
                                    contentDescription = stringResource(R.string.back)
                                )
                            }
                        }
                    },
                    actions = {
                        if (historyAction != null) {
                            FilledTonalIconButton(
                                onClick = historyAction,
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_history),
                                    contentDescription = stringResource(R.string.open_completed_tasks)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isHero) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        scrolledContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    scrollBehavior = scrollBehavior
                )
            }
        },
        floatingActionButton = {
            if (showFab) {
                FloatingActionButton(
                    onClick = onAddTask,
                    modifier = Modifier
                        .size(68.dp)
                        .semantics { contentDescription = addTaskDescription },
                    shape = MaterialTheme.shapes.large,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        snackbarHost = snackbarHost,
        content = content
    )
}

@Composable
private fun TaskGroupRow(
    modifier: Modifier,
    task: TaskEntity,
    index: Int,
    count: Int,
    onEditTask: (TaskEntity) -> Unit,
    onToggleTask: () -> Unit,
    completionPhase: CompletionPhase? = null,
    onExitFinished: () -> Unit = {}
) {
    val visibleState = remember(task.id) { MutableTransitionState(true) }
    visibleState.targetState = completionPhase != CompletionPhase.EXITING

    if (completionPhase == CompletionPhase.EXITING) {
        LaunchedEffect(task.id) {
            snapshotFlow { visibleState.isIdle && !visibleState.currentState }
                .filter { it }
                .first()
            onExitFinished()
        }
    }

    AnimatedVisibility(
        visibleState = visibleState,
        modifier = modifier.fillMaxWidth(),
        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
            scaleIn(
                initialScale = 0.98f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
            ) +
            expandVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
            scaleOut(
                targetScale = 0.96f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
            ) +
            shrinkVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec())
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = taskGroupShape(index, count),
            color = animateColorAsState(
                targetValue = if (task.completed && completionPhase == null) {
                    MaterialTheme.colorScheme.surfaceContainerLow
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "task surface color"
            ).value
        ) {
            Column {
                TaskRow(
                    task = task,
                    onToggle = onToggleTask,
                    onEdit = { onEditTask(task) }
                )
                if (index < count - 1) {
                    androidx.compose.material3.HorizontalDivider(
                        modifier = Modifier.padding(start = 72.dp, end = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}

private fun taskGroupShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 28.dp
    val inner = 8.dp
    val top = if (index == 0) outer else inner
    val bottom = if (index == count - 1) outer else inner
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomEnd = bottom,
        bottomStart = bottom
    )
}

@Composable
private fun CompletedSectionHeader(
    count: Int,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "completed section chevron"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.completed_count, count),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Icon(
            painter = painterResource(R.drawable.ic_expand_more),
            contentDescription = stringResource(
                if (expanded) R.string.collapse_completed_tasks else R.string.expand_completed_tasks
            ),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(24.dp)
                .rotate(chevronRotation)
        )
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(
                    MaterialTheme.colorScheme.tertiaryContainer,
                    RoundedCornerShape(
                        topStart = 38.dp,
                        topEnd = 26.dp,
                        bottomEnd = 42.dp,
                        bottomStart = 30.dp
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    val completionDescription = stringResource(
        if (task.completed) R.string.uncomplete_task else R.string.complete_task,
        task.title
    )
    val completionState = stringResource(
        if (task.completed) R.string.completed_state else R.string.not_completed_state
    )
    val controlColor by animateColorAsState(
        targetValue = if (task.completed) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "task completion background"
    )
    val outlineColor by animateColorAsState(
        targetValue = if (task.completed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "task completion outline"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (task.completed) 1f else 0.65f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "task completion check scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onEdit)
            .semantics { contentDescription = task.title },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .toggleable(
                    value = task.completed,
                    role = Role.Checkbox,
                    onValueChange = { onToggle() }
                )
                .semantics {
                    contentDescription = completionDescription
                    stateDescription = completionState
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(controlColor, CircleShape)
                    .border(
                        width = if (task.completed) 0.dp else 1.5.dp,
                        color = outlineColor,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (task.completed) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(18.dp)
                            .scale(checkScale)
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = task.title,
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp),
            style = MaterialTheme.typography.titleMedium,
            color = if (task.completed) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorSheet(
    task: TaskEntity?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onDelete: (TaskEntity) -> Unit,
    onSave: (TaskEntity?, String, LocalDate, RecurrenceType, Int?) -> Unit
) {
    var title by remember(task?.id) { mutableStateOf(task?.title.orEmpty()) }
    var date by remember(task?.id) {
        mutableStateOf(task?.let { LocalDate.ofEpochDay(it.dateEpochDay) } ?: defaultDate)
    }
    var recurrence by remember(task?.id) {
        mutableStateOf(task?.recurrenceType ?: RecurrenceType.NONE)
    }
    var intervalText by remember(task?.id) {
        mutableStateOf(task?.recurrenceIntervalDays?.toString().orEmpty())
    }
    var recurrenceExpanded by remember { mutableStateOf(false) }
    var editorMenuExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }
    var intervalError by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    fun submitTask() {
        val cleanTitle = title.trim()
        val interval = intervalText.toIntOrNull()
        titleError = cleanTitle.isEmpty()
        intervalError = recurrence == RecurrenceType.EVERY_X_DAYS && (interval == null || interval < 1)
        if (!titleError && !intervalError) {
            onSave(
                task,
                cleanTitle,
                date,
                recurrence,
                if (recurrence == RecurrenceType.EVERY_X_DAYS) interval else null
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(if (task == null) R.string.new_task else R.string.edit_task),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall
                )
                if (task != null) {
                    Box {
                        IconButton(onClick = { editorMenuExpanded = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = stringResource(R.string.task_actions)
                            )
                        }
                        DropdownMenu(
                            expanded = editorMenuExpanded,
                            onDismissRequest = { editorMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete_task)) },
                                onClick = {
                                    editorMenuExpanded = false
                                    onDelete(task)
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = null
                                    )
                                }
                            )
                        }
                    }
                }
            }

            androidx.compose.material3.TextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = false
                },
                label = { Text(stringResource(R.string.task_title)) },
                placeholder = { Text(stringResource(R.string.task_title_placeholder)) },
                supportingText = if (titleError) ({ Text(stringResource(R.string.enter_title)) }) else null,
                isError = titleError,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submitTask() }),
                shape = MaterialTheme.shapes.medium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_calendar),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = date.format(mediumDateFormatter),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    FilledTonalButton(
                        onClick = { recurrenceExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_repeat),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = recurrenceLabel(recurrence),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = recurrenceExpanded,
                        onDismissRequest = { recurrenceExpanded = false }
                    ) {
                        RecurrenceType.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(recurrenceLabel(option)) },
                                onClick = {
                                    recurrence = option
                                    recurrenceExpanded = false
                                    intervalError = false
                                },
                                trailingIcon = if (recurrence == option) {
                                    {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = null
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = recurrence == RecurrenceType.EVERY_X_DAYS,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    expandVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    shrinkVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec())
            ) {
                androidx.compose.material3.TextField(
                    value = intervalText,
                    onValueChange = {
                        intervalText = it.filter(Char::isDigit)
                        intervalError = false
                    },
                    label = { Text(stringResource(R.string.every_how_many_days)) },
                    supportingText = if (intervalError) ({
                        Text(stringResource(R.string.enter_positive_number))
                    }) else null,
                    isError = intervalError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium
                )
            }

            Button(
                onClick = ::submitTask,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                shape = MaterialTheme.shapes.extraLarge,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(stringResource(if (task == null) R.string.add_task else R.string.save_changes))
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        ) { DatePicker(state = datePickerState) }
    }
}

@Composable
private fun recurrenceLabel(type: RecurrenceType): String = when (type) {
    RecurrenceType.NONE -> stringResource(R.string.does_not_repeat)
    RecurrenceType.DAILY -> stringResource(R.string.every_day)
    RecurrenceType.EVERY_X_DAYS -> stringResource(R.string.every_x_days)
}
