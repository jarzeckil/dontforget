package com.jarzeckil.dontforget

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

private enum class AppScreen {
    TODAY,
    COMPLETED,
    EDITOR
}

@Composable
fun DontForgetApp(viewModel: TaskViewModel, openAddTask: Boolean = false) {
    val todayTasks by viewModel.todayTasks.collectAsStateWithLifecycle()
    val completedTasks by viewModel.completedTasks.collectAsStateWithLifecycle()
    val todayDate by viewModel.todayDate.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(if (openAddTask) AppScreen.EDITOR else AppScreen.TODAY) }
    var selectedTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedTask = (todayTasks + completedTasks).firstOrNull { it.id == selectedTaskId }

    when (screen) {
        AppScreen.TODAY -> TodayScreen(
            date = todayDate,
            tasks = todayTasks,
            onAddTask = {
                selectedTaskId = null
                screen = AppScreen.EDITOR
            },
            onEditTask = { task ->
                selectedTaskId = task.id
                screen = AppScreen.EDITOR
            },
            onCompleteTask = viewModel::completeTask,
            onDeleteTask = viewModel::deleteTask,
            onShowCompleted = { screen = AppScreen.COMPLETED }
        )

        AppScreen.COMPLETED -> CompletedScreen(
            tasks = completedTasks,
            onEditTask = { task ->
                selectedTaskId = task.id
                screen = AppScreen.EDITOR
            },
            onDeleteTask = viewModel::deleteTask,
            onShowToday = { screen = AppScreen.TODAY }
        )

        AppScreen.EDITOR -> TaskEditorScreen(
            task = selectedTask,
            defaultDate = todayDate,
            onBack = {
                selectedTaskId = null
                screen = AppScreen.TODAY
            },
            onDelete = { task ->
                viewModel.deleteTask(task)
                selectedTaskId = null
                screen = AppScreen.TODAY
            },
            onSave = { task, title, date, recurrence, interval ->
                viewModel.saveTask(task, title, date, recurrence, interval) {
                    selectedTaskId = null
                    screen = AppScreen.TODAY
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
    onDeleteTask: (TaskEntity) -> Unit,
    onShowCompleted: () -> Unit
) {
    TaskListScaffold(
        title = "Today",
        selectedTab = 0,
        onShowToday = {},
        onShowCompleted = onShowCompleted,
        onAddTask = onAddTask
    ) { contentPadding ->
        if (tasks.isEmpty()) {
            EmptyState(
                title = "No tasks today",
                subtitle = "Tap + to add something to remember.",
                modifier = Modifier.padding(contentPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                item {
                    Text(
                        text = date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
                items(tasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        onToggle = { if (!task.completed) onCompleteTask(task.id) },
                        onEdit = { onEditTask(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun CompletedScreen(
    tasks: List<TaskEntity>,
    onEditTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onShowToday: () -> Unit
) {
    TaskListScaffold(
        title = "Completed",
        selectedTab = 1,
        onShowToday = onShowToday,
        onShowCompleted = {},
        onAddTask = null
    ) { contentPadding ->
        if (tasks.isEmpty()) {
            EmptyState(
                title = "Nothing completed yet",
                subtitle = "Finished tasks will stay here as history.",
                modifier = Modifier.padding(contentPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                items(tasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        onToggle = {},
                        onEdit = { onEditTask(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskListScaffold(
    title: String,
    selectedTab: Int,
    onShowToday: () -> Unit,
    onShowCompleted: () -> Unit,
    onAddTask: (() -> Unit)?,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(title) }) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = onShowToday,
                    icon = { Text("○") },
                    label = { Text("Today") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = onShowCompleted,
                    icon = { Text("✓") },
                    label = { Text("Completed") }
                )
            }
        },
        floatingActionButton = {
            if (onAddTask != null) {
                FloatingActionButton(onClick = onAddTask) {
                    Text("+", style = MaterialTheme.typography.headlineSmall)
                }
            }
        },
        content = content
    )
}

@Composable
private fun EmptyState(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("☀", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Task ${task.title}" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = task.completed,
            onCheckedChange = { onToggle() },
            modifier = Modifier.size(48.dp)
        )
        TextButton(
            onClick = onEdit,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Text(
                text = task.title,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurface,
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
            )
        }
        TextButton(onClick = onDelete) { Text("Delete") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorScreen(
    task: TaskEntity?,
    defaultDate: LocalDate,
    onBack: () -> Unit,
    onDelete: (TaskEntity) -> Unit,
    onSave: (TaskEntity?, String, LocalDate, RecurrenceType, Int?) -> Unit
) {
    BackHandler(onBack = onBack)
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
    var showDatePicker by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }
    var intervalError by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (task == null) "Add task" else "Edit task") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
            )
        }
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = false
                },
                label = { Text("Task title") },
                placeholder = { Text("What do you need to remember?") },
                singleLine = true,
                isError = titleError,
                supportingText = if (titleError) ({ Text("Enter a title") }) else null,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Date", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(onClick = { showDatePicker = true }) {
                    Text(date.format(dateFormatter))
                }
            }

            ExposedDropdownMenuBox(
                expanded = recurrenceExpanded,
                onExpandedChange = { recurrenceExpanded = !recurrenceExpanded }
            ) {
                OutlinedTextField(
                    value = recurrenceLabel(recurrence),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Repeat") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(recurrenceExpanded) },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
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
                            }
                        )
                    }
                }
            }

            if (recurrence == RecurrenceType.EVERY_X_DAYS) {
                OutlinedTextField(
                    value = intervalText,
                    onValueChange = {
                        intervalText = it.filter(Char::isDigit)
                        intervalError = false
                    },
                    label = { Text("Repeat every how many days?") },
                    singleLine = true,
                    isError = intervalError,
                    supportingText = if (intervalError) ({ Text("Enter a number greater than zero") }) else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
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
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (task == null) "Add task" else "Save changes") }

            if (task != null) {
                TextButton(
                    onClick = { onDelete(task) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Delete task") }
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
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = datePickerState) }
    }
}

private fun recurrenceLabel(type: RecurrenceType): String = when (type) {
    RecurrenceType.NONE -> "Does not repeat"
    RecurrenceType.DAILY -> "Every day"
    RecurrenceType.EVERY_X_DAYS -> "Every X days"
}
