package com.jarzeckil.dontforget

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskEntity
import com.jarzeckil.dontforget.data.SettingsStore
import com.jarzeckil.dontforget.widget.refreshDontForgetWidgets
import com.jarzeckil.dontforget.reminder.ReminderScheduler
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ExperimentalMaterial3Api

private enum class AppScreen { TASKS, COMPLETED, SETTINGS }
private val fullDateFormatter get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.getDefault())
private val mediumDateFormatter get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())

@Composable
fun DontForgetApp(
    viewModel: TaskViewModel,
    openAddTask: Boolean = false,
    onOpenAddTaskConsumed: () -> Unit = {},
    openPlan: Boolean = false,
    onOpenPlanConsumed: () -> Unit = {}
) {
    val todayTasks by viewModel.todayTasks.collectAsStateWithLifecycle()
    val planTasks by viewModel.planTasks.collectAsStateWithLifecycle()
    val completedTasks by viewModel.completedTasks.collectAsStateWithLifecycle()
    val todayDate by viewModel.todayDate.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(AppScreen.TASKS) }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var selectedTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
    var seriesDeleteCandidate by remember { mutableStateOf<TaskEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val completedMessage = stringResource(R.string.task_completed)
    val undoLabel = stringResource(R.string.undo)
    val deletedMessage = stringResource(R.string.task_deleted)
    val seriesDeletedMessage = stringResource(R.string.series_deleted)
    val selectedTask = remember(selectedTaskId, todayTasks, planTasks, completedTasks) { (todayTasks + planTasks + completedTasks).firstOrNull { it.id == selectedTaskId } }
    LaunchedEffect(openAddTask) { if (openAddTask) { selectedTaskId = null; showSheet = true; onOpenAddTaskConsumed() } }
    LaunchedEffect(openPlan) {
        // Widgets open the single task list, whichever screen was showing.
        if (openPlan) {
            screen = AppScreen.TASKS
            showSheet = false
            selectedTaskId = null
            onOpenPlanConsumed()
        }
    }
    BackHandler(enabled = showSheet) { showSheet = false; selectedTaskId = null }
    BackHandler(enabled = !showSheet && screen != AppScreen.TASKS) { screen = AppScreen.TASKS }
    fun addTask() { selectedTaskId = null; showSheet = true }
    fun editTask(task: TaskEntity) { selectedTaskId = task.id; showSheet = true }
    fun completeTask(id: Long) {
        viewModel.completeTask(id)
        scope.launch { if (snackbarHostState.showSnackbar(completedMessage, undoLabel) == SnackbarResult.ActionPerformed) viewModel.uncompleteTask(id) }
    }
    fun deleteTask(task: TaskEntity) {
        if (task.recurrenceSeriesId != null) {
            seriesDeleteCandidate = task
            return
        }
        viewModel.deleteTask(task)
        scope.launch {
            if (snackbarHostState.showSnackbar(deletedMessage, undoLabel) == SnackbarResult.ActionPerformed) {
                viewModel.restoreTask(task.id)
            }
        }
    }
    val motion = MaterialTheme.motionScheme
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (screen == AppScreen.TASKS) {
                FloatingActionButton(onClick = ::addTask, modifier = Modifier.size(64.dp), shape = RoundedCornerShape(22.dp), containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer) {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_task), Modifier.size(28.dp))
                }
            }
        }
    ) { padding ->
        AnimatedContent(targetState = screen, modifier = Modifier.fillMaxSize().padding(padding), transitionSpec = {
            val forward = targetState != AppScreen.TASKS
            (slideInHorizontally(motion.defaultSpatialSpec()) { if (forward) it / 5 else -it / 5 } + fadeIn(motion.defaultEffectsSpec())) togetherWith (slideOutHorizontally(motion.defaultSpatialSpec()) { if (forward) -it / 5 else it / 5 } + fadeOut(motion.defaultEffectsSpec()))
        }, label = "screen transition") { target ->
            when (target) {
                AppScreen.TASKS -> TaskListScreen(
                    date = todayDate,
                    todayWithOverdue = todayTasks,
                    activeFromToday = planTasks,
                    onEdit = ::editTask,
                    onComplete = ::completeTask,
                    onUncomplete = viewModel::uncompleteTask,
                    onDelete = ::deleteTask,
                    onOpenCompleted = { screen = AppScreen.COMPLETED },
                    onOpenSettings = { screen = AppScreen.SETTINGS }
                )
                AppScreen.COMPLETED -> CompletedScreen(completedTasks, ::editTask, viewModel::uncompleteTask, ::deleteTask, onBack = { screen = AppScreen.TASKS })
                AppScreen.SETTINGS -> SettingsScreen(onBack = { screen = AppScreen.TASKS })
            }
        }
    }
    if (showSheet) TaskEditorSheet(selectedTask, todayDate, { showSheet = false; selectedTaskId = null }, { task ->
        showSheet = false
        selectedTaskId = null
        // Keep editor deletion consistent with swipe deletion, including the
        // recurring-series choice dialog and Undo behavior.
        deleteTask(task)
    }) { task, title, date, recurrence, interval, weekdaysMask ->
        viewModel.saveTask(task, title, date, recurrence, interval, weekdaysMask) { showSheet = false; selectedTaskId = null }
    }
    seriesDeleteCandidate?.let { task ->
        AlertDialog(
            onDismissRequest = { seriesDeleteCandidate = null },
            title = { Text(stringResource(R.string.delete_series_title)) },
            text = { Text(stringResource(R.string.delete_series_message)) },
            confirmButton = {
                    TextButton(onClick = {
                        seriesDeleteCandidate = null
                        viewModel.deleteFutureSeries(task) { previousStoppedFrom ->
                            scope.launch {
                                if (snackbarHostState.showSnackbar(seriesDeletedMessage, undoLabel) == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreFutureSeries(task, previousStoppedFrom)
                                }
                            }
                        }
                    }) {
                    Text(stringResource(R.string.delete_future_occurrences))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.deleteTask(task)
                        seriesDeleteCandidate = null
                        scope.launch {
                            if (snackbarHostState.showSnackbar(deletedMessage, undoLabel) == SnackbarResult.ActionPerformed) viewModel.restoreTask(task.id)
                        }
                    }) { Text(stringResource(R.string.delete_this_occurrence)) }
                    TextButton(onClick = { seriesDeleteCandidate = null }) { Text(stringResource(R.string.cancel)) }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { SettingsStore(context) }
    val settings by store.settings.collectAsStateWithLifecycle(initialValue = com.jarzeckil.dontforget.data.AppSettings())
    val scope = rememberCoroutineScope()
    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) scope.launch { store.update { it.copy(endOfDayReminderEnabled = false) }; ReminderScheduler.schedule(context) }
    }
    var showTimePicker by remember { mutableStateOf(false) }
    val locale = LocalLocale.current.platformLocale
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        SubScreenHeader(stringResource(R.string.settings), onBack)
        Column(Modifier.padding(horizontal = 20.dp)) {
        SettingsToggle(
            title = stringResource(R.string.show_completed_in_widget),
            supporting = stringResource(R.string.show_completed_in_widget_supporting),
            checked = settings.showCompletedInWidget
        ) { checked -> scope.launch { store.update { it.copy(showCompletedInWidget = checked) }; refreshDontForgetWidgets(context) } }
        SettingsToggle(
            title = stringResource(R.string.dynamic_app_background),
            supporting = stringResource(R.string.dynamic_app_background_supporting),
            checked = settings.dynamicAppBackground
        ) { checked -> scope.launch { store.update { it.copy(dynamicAppBackground = checked) } } }
        SettingsToggle(
            title = stringResource(R.string.end_of_day_reminder),
            supporting = stringResource(R.string.end_of_day_reminder_supporting),
            checked = settings.endOfDayReminderEnabled
        ) { checked ->
            scope.launch { store.update { it.copy(endOfDayReminderEnabled = checked) }; ReminderScheduler.createChannel(context); ReminderScheduler.schedule(context) }
            if (checked && android.os.Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        ListItem(headlineContent = { Text(stringResource(R.string.reminder_time)) }, trailingContent = { Text(String.format(locale, "%02d:%02d", settings.reminderMinutes / 60, settings.reminderMinutes % 60)) }, modifier = Modifier.clickable { showTimePicker = true })
        }
    }
    if (showTimePicker) {
        val picker = rememberTimePickerState(initialHour = settings.reminderMinutes / 60, initialMinute = settings.reminderMinutes % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = { TextButton(onClick = { scope.launch { store.update { it.copy(reminderMinutes = picker.hour * 60 + picker.minute) }; ReminderScheduler.schedule(context) }; showTimePicker = false }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state = picker) }
        )
    }
}

@Composable
private fun SettingsToggle(title: String, supporting: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    ListItem(headlineContent = { Text(title) }, supportingContent = { Text(supporting) }, trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) })
}

@Composable
private fun SubScreenHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 20.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back_to_tasks)) }
        Spacer(Modifier.width(4.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun TaskListHeader(date: LocalDate, onOpenCompleted: () -> Unit, onOpenSettings: () -> Unit) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 32.dp, bottom = 18.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.today), style = MaterialTheme.typography.displaySmall)
            Text(date.format(fullDateFormatter), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) { Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options)) }
            DropdownMenu(menuExpanded, { menuExpanded = false }) {
                DropdownMenuItem({ Text(stringResource(R.string.completed)) }, { menuExpanded = false; onOpenCompleted() })
                DropdownMenuItem({ Text(stringResource(R.string.settings)) }, { menuExpanded = false; onOpenSettings() })
            }
        }
    }
}

@Composable
private fun TaskListScreen(
    date: LocalDate,
    todayWithOverdue: List<TaskEntity>,
    activeFromToday: List<TaskEntity>,
    onEdit: (TaskEntity) -> Unit,
    onComplete: (Long) -> Unit,
    onUncomplete: (Long) -> Unit,
    onDelete: (TaskEntity) -> Unit,
    onOpenCompleted: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val todayEpochDay = date.toEpochDay()
    // Overdue and future rows leave the list once completed. Keep a completed
    // copy briefly so the check is visible before animateItem removes it.
    val pending = remember { mutableStateMapOf<Long, TaskEntity>() }
    val scope = rememberCoroutineScope()
    val sections = remember(todayWithOverdue, activeFromToday, todayEpochDay, pending.toMap()) {
        // Section held rows as if still active, then show them checked.
        fun hold(tasks: List<TaskEntity>, extra: List<TaskEntity>) =
            tasks.map { if (it.id in pending) it.copy(completed = false) else it } + extra
        val missing = pending.values
            .filter { held -> (todayWithOverdue + activeFromToday).none { it.id == held.id } }
            .map { it.copy(completed = false) }
        taskListSections(
            hold(todayWithOverdue, missing.filter { it.dateEpochDay < todayEpochDay }),
            hold(activeFromToday, missing.filter { it.dateEpochDay > todayEpochDay }),
            todayEpochDay
        ).map { section -> section.copy(tasks = section.tasks.map { pending[it.id] ?: it }) }
    }
    fun complete(task: TaskEntity) {
        if (task.dateEpochDay != todayEpochDay) {
            pending[task.id] = task.copy(completed = true)
            scope.launch { delay(240); pending.remove(task.id) }
        }
        onComplete(task.id)
    }
    Column(Modifier.fillMaxSize()) {
        TaskListHeader(date, onOpenCompleted, onOpenSettings)
        if (sections.isEmpty()) {
            EmptyState(stringResource(R.string.all_clear_today), stringResource(R.string.add_task_supporting), Modifier.weight(1f).fillMaxWidth())
        } else {
            val showTodayLabel = sections.any { it.kind != TaskSectionKind.TODAY }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 104.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sections.forEachIndexed { index, section ->
                    if (section.kind != TaskSectionKind.TODAY || showTodayLabel) {
                        item(key = "label-${section.kind}-${section.epochDay}") {
                            SectionLabel(sectionTitle(section, todayEpochDay), section.kind == TaskSectionKind.OVERDUE, Modifier.animateItem().padding(top = if (index == 0) 0.dp else 8.dp))
                        }
                    }
                    items(section.tasks, key = { "task-${it.id}" }) { task ->
                        TaskCard(task, onEdit, { complete(task) }, onUncomplete, onDelete, Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun sectionTitle(section: TaskSection, todayEpochDay: Long): String = when (section.kind) {
    TaskSectionKind.OVERDUE -> "${stringResource(R.string.overdue)} · ${shortDateLabel(section.epochDay, todayEpochDay)}"
    TaskSectionKind.TODAY -> stringResource(R.string.today)
    TaskSectionKind.UPCOMING -> if (section.epochDay == todayEpochDay + 1) stringResource(R.string.tomorrow) else shortDateLabel(section.epochDay, todayEpochDay)
}

/** Abbreviated weekday and date, adding the year only when it differs from today. */
private fun shortDateLabel(epochDay: Long, todayEpochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val pattern = if (date.year == LocalDate.ofEpochDay(todayEpochDay).year) "EEE, d MMM" else "EEE, d MMM yyyy"
    return date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

@Composable
private fun SectionLabel(title: String, overdue: Boolean, modifier: Modifier = Modifier) {
    Text(
        title,
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        style = MaterialTheme.typography.titleSmall,
        color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun CompletedScreen(tasks: List<TaskEntity>, onEdit: (TaskEntity) -> Unit, onUncomplete: (Long) -> Unit, onDelete: (TaskEntity) -> Unit, onBack: () -> Unit) {
    val groups = remember(tasks) { tasks.groupBy(::completionDate).toSortedMap(compareByDescending { it }) }
    Column(Modifier.fillMaxSize()) {
        SubScreenHeader(stringResource(R.string.completed), onBack)
        if (groups.isEmpty()) {
            EmptyState(stringResource(R.string.no_completed_tasks), stringResource(R.string.completed_tasks_supporting), Modifier.weight(1f).fillMaxWidth())
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.entries.forEachIndexed { index, (date, groupTasks) ->
                item(key = "completed-label-$date") { SectionLabel(date.format(mediumDateFormatter), overdue = false, modifier = Modifier.padding(top = if (index == 0) 0.dp else 8.dp)) }
                items(groupTasks, key = { "completed-task-${it.id}" }) { TaskCard(it, onEdit, {}, onUncomplete, onDelete, Modifier.animateItem()) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskCard(task: TaskEntity, onEdit: (TaskEntity) -> Unit, onComplete: (Long) -> Unit, onUncomplete: (Long) -> Unit, onDelete: (TaskEntity) -> Unit = {}, modifier: Modifier = Modifier) {
    val completionDescription = stringResource(if (task.completed) R.string.uncomplete_task else R.string.complete_task, task.title)
    val completionState = stringResource(if (task.completed) R.string.completed_state else R.string.not_completed_state)
    val shape = RoundedCornerShape(28.dp)
    val dismissState = rememberSwipeToDismissBoxState(confirmValueChange = { value ->
        if (value != SwipeToDismissBoxValue.Settled) onDelete(task)
        true
    })
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer, shape).padding(horizontal = 24.dp), contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_task), tint = MaterialTheme.colorScheme.onErrorContainer) } },
        modifier = modifier.fillMaxWidth()
    ) {
        Surface(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { onEdit(task) }, shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            // Completed rows stay readable but recede, like faded widget pills.
            Row(Modifier.fillMaxWidth().alpha(if (task.completed) 0.6f else 1f).padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).semantics { role = Role.Checkbox; contentDescription = completionDescription; stateDescription = completionState }.clickable { if (task.completed) onUncomplete(task.id) else onComplete(task.id) }, contentAlignment = Alignment.Center) { Box(Modifier.size(26.dp).background(if (task.completed) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent, CircleShape).border(if (task.completed) 0.dp else 2.dp, MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) { if (task.completed) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onPrimary) } }
                Spacer(Modifier.width(6.dp))
                Text(task.title, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleMedium, color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface, textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
@Composable private fun EmptyState(title: String, subtitle: String, modifier: Modifier) { Column(modifier.padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Box(Modifier.size(88.dp).background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(topStart = 32.dp, topEnd = 20.dp, bottomEnd = 32.dp, bottomStart = 20.dp)), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_task_all_clear), null, Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer) }; Spacer(Modifier.height(16.dp)); Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center); Spacer(Modifier.height(4.dp)); Text(subtitle, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
private fun completionDate(task: TaskEntity) = task.completedAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() } ?: LocalDate.ofEpochDay(task.dateEpochDay)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorSheet(task: TaskEntity?, defaultDate: LocalDate, onDismiss: () -> Unit, onDelete: (TaskEntity) -> Unit, onSave: (TaskEntity?, String, LocalDate, RecurrenceType, Int?, Int) -> Unit) {
    var title by remember(task?.id) { mutableStateOf(task?.title.orEmpty()) }; var date by remember(task?.id) { mutableStateOf(task?.let { LocalDate.ofEpochDay(it.dateEpochDay) } ?: defaultDate) }; var recurrence by remember(task?.id) { mutableStateOf(task?.recurrenceType ?: RecurrenceType.NONE) }; var intervalText by remember(task?.id) { mutableStateOf(task?.recurrenceIntervalDays?.toString().orEmpty()) }; var weekdaysMask by remember(task?.id) { mutableIntStateOf(task?.recurrenceWeekdaysMask ?: 0) }; var recurrenceExpanded by remember { mutableStateOf(false) }; var editorMenuExpanded by remember { mutableStateOf(false) }; var showDatePicker by remember { mutableStateOf(false) }; var titleError by remember { mutableStateOf(false) }; var intervalError by remember { mutableStateOf(false) }; var weekdaysError by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }; val keyboardController = LocalSoftwareKeyboardController.current; val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val locale = LocalLocale.current.platformLocale
    LaunchedEffect(Unit) {
        delay(280)
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    fun submit() { val clean = title.trim(); val interval = intervalText.toIntOrNull(); titleError = clean.isEmpty(); intervalError = recurrence == RecurrenceType.EVERY_X_DAYS && (interval == null || interval < 1); weekdaysError = recurrence == RecurrenceType.WEEKLY && weekdaysMask == 0; if (!titleError && !intervalError && !weekdaysError) onSave(task, clean, date, recurrence, if (recurrence == RecurrenceType.EVERY_X_DAYS) interval else null, weekdaysMask) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.imePadding()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(if (task == null) R.string.new_task else R.string.edit_task), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall); if (task != null) Box { IconButton({ editorMenuExpanded = true }) { Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.task_actions)) }; DropdownMenu(editorMenuExpanded, { editorMenuExpanded = false }) { DropdownMenuItem({ Text(stringResource(R.string.delete_task)) }, { editorMenuExpanded = false; onDelete(task) }, leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) }) } } }
            TextField(value = title, onValueChange = { title = it; titleError = false }, label = { Text(stringResource(R.string.task_title)) }, placeholder = { Text(stringResource(R.string.task_title_placeholder)) }, supportingText = if (titleError) ({ Text(stringResource(R.string.enter_title)) }) else null, isError = titleError, singleLine = true, textStyle = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth().focusRequester(focusRequester), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submit() }), shape = MaterialTheme.shapes.medium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilledTonalButton({ showDatePicker = true }, Modifier.weight(1f), shape = MaterialTheme.shapes.large) { Icon(painterResource(R.drawable.ic_calendar), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(date.format(mediumDateFormatter), maxLines = 1, overflow = TextOverflow.Ellipsis) }; Box(Modifier.weight(1f)) { FilledTonalButton({ recurrenceExpanded = true }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) { Icon(painterResource(R.drawable.ic_repeat), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(recurrenceLabel(recurrence), maxLines = 1, overflow = TextOverflow.Ellipsis) }; DropdownMenu(recurrenceExpanded, { recurrenceExpanded = false }) { RecurrenceType.entries.forEach { option -> DropdownMenuItem({ Text(recurrenceLabel(option)) }, { recurrence = option; recurrenceExpanded = false; intervalError = false }, trailingIcon = if (recurrence == option) ({ Icon(painterResource(R.drawable.ic_check), null) }) else null) } } } }
            AnimatedVisibility(recurrence == RecurrenceType.EVERY_X_DAYS, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) { TextField(value = intervalText, onValueChange = { intervalText = it.filter(Char::isDigit); intervalError = false }, label = { Text(stringResource(R.string.every_how_many_days)) }, supportingText = if (intervalError) ({ Text(stringResource(R.string.enter_positive_number)) }) else null, isError = intervalError, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = MaterialTheme.shapes.medium) }
            AnimatedVisibility(recurrence == RecurrenceType.WEEKLY, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.select_weekdays), style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        java.time.DayOfWeek.entries.forEach { day ->
                            val bit = 1 shl (day.value - 1)
                            FilterChip(
                                selected = weekdaysMask and bit != 0,
                                onClick = { weekdaysMask = weekdaysMask xor bit; weekdaysError = false },
                                label = { Text(day.getDisplayName(java.time.format.TextStyle.SHORT, locale).take(2)) }
                            )
                        }
                    }
                    if (weekdaysError) Text(stringResource(R.string.select_at_least_one_day), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            Button({ submit() }, Modifier.fillMaxWidth().height(60.dp), shape = MaterialTheme.shapes.extraLarge) { Text(stringResource(if (task == null) R.string.add_task else R.string.save_changes)) }
        }
    }
    if (showDatePicker) { val picker = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()); DatePickerDialog({ showDatePicker = false }, confirmButton = { TextButton({ picker.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }; showDatePicker = false }) { Text(stringResource(R.string.ok)) } }, dismissButton = { TextButton({ showDatePicker = false }) { Text(stringResource(R.string.cancel)) } }) { DatePicker(state = picker) } }
}
@Composable private fun recurrenceLabel(type: RecurrenceType): String = when (type) { RecurrenceType.NONE -> stringResource(R.string.does_not_repeat); RecurrenceType.DAILY -> stringResource(R.string.every_day); RecurrenceType.EVERY_X_DAYS -> stringResource(R.string.every_x_days); RecurrenceType.WEEKLY -> stringResource(R.string.weekly) }
