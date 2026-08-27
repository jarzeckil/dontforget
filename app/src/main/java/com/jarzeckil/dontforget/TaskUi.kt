package com.jarzeckil.dontforget

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")

@Composable
fun DontForgetApp(viewModel: TaskViewModel, openAddTask: Boolean = false) {
    val todayTasks by viewModel.todayTasks.collectAsStateWithLifecycle()
    val todayDate by viewModel.todayDate.collectAsStateWithLifecycle()
    var showTaskSheet by rememberSaveable { mutableStateOf(openAddTask) }
    var selectedTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedTask = todayTasks.firstOrNull { it.id == selectedTaskId }

    TodayScreen(
        date = todayDate,
        tasks = todayTasks,
        onAddTask = {
            selectedTaskId = null
            showTaskSheet = true
        },
        onEditTask = { task ->
            selectedTaskId = task.id
            showTaskSheet = true
        },
        onCompleteTask = viewModel::completeTask,
        onUncompleteTask = viewModel::uncompleteTask,
        onDeleteTask = viewModel::deleteTask,
    )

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
    onDeleteTask: (TaskEntity) -> Unit,
) {
    TaskListScaffold(
        onAddTask = onAddTask
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            ScreenHeader(
                title = "Today",
                subtitle = date.format(dateFormatter)
            )

            if (tasks.isEmpty()) {
                EmptyState(
                    title = "No tasks today",
                    subtitle = "Tap the plus button to add something to remember.",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Spacer(Modifier.height(4.dp))
                    }
                    items(tasks, key = { it.id }) { task ->
                        TaskRow(
                            task = task,
                            onToggle = {
                                if (task.completed) {
                                    onUncompleteTask(task.id)
                                } else {
                                    onCompleteTask(task.id)
                                }
                            },
                            onEdit = { onEditTask(task) },
                            onDelete = { onDeleteTask(task) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskListScaffold(
    onAddTask: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddTask,
                icon = { PlusIcon() },
                text = { Text("Add task") },
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        },
        content = content
    )
}

@Composable
private fun ScreenHeader(title: String, subtitle: String) {
    Column(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    CheckIcon(
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val controlColor by animateColorAsState(
        targetValue = if (task.completed) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        label = "task completion background"
    )
    val outlineColor by animateColorAsState(
        targetValue = if (task.completed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline
        },
        label = "task completion outline"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .semantics { contentDescription = "Task ${task.title}" },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(controlColor)
                    .border(1.5.dp, outlineColor, CircleShape)
                    .clickable(
                        role = Role.Checkbox,
                        onClick = onToggle
                    )
                    .semantics {
                        contentDescription = if (task.completed) {
                            "Uncomplete task ${task.title}"
                        } else {
                            "Complete task ${task.title}"
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (task.completed) {
                    CheckIcon(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.size(16.dp))
            Text(
                text = task.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = if (task.completed) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
            )
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.semantics {
                        contentDescription = "Actions for ${task.title}"
                    }
                ) {
                    OverflowIcon()
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlusIcon() {
    val iconColor = MaterialTheme.colorScheme.onPrimaryContainer
    Canvas(Modifier.size(24.dp)) {
        val strokeWidth = 2.dp.toPx()
        val center = size.width / 2f
        drawLine(
            color = iconColor,
            start = androidx.compose.ui.geometry.Offset(center, 5.dp.toPx()),
            end = androidx.compose.ui.geometry.Offset(center, size.height - 5.dp.toPx()),
            strokeWidth = strokeWidth
        )
        drawLine(
            color = iconColor,
            start = androidx.compose.ui.geometry.Offset(5.dp.toPx(), center),
            end = androidx.compose.ui.geometry.Offset(size.width - 5.dp.toPx(), center),
            strokeWidth = strokeWidth
        )
    }
}

@Composable
private fun OverflowIcon() {
    val iconColor = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(24.dp)) {
        val dotRadius = 1.5.dp.toPx()
        val center = size.width / 2f
        drawCircle(iconColor, dotRadius, androidx.compose.ui.geometry.Offset(center, 6.dp.toPx()))
        drawCircle(iconColor, dotRadius, androidx.compose.ui.geometry.Offset(center, center))
        drawCircle(iconColor, dotRadius, androidx.compose.ui.geometry.Offset(center, size.height - 6.dp.toPx()))
    }
}

@Composable
private fun CheckIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val strokeWidth = 2.5.dp.toPx()
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.2f, size.height * 0.52f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.43f, size.height * 0.75f),
            strokeWidth = strokeWidth
        )
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.43f, size.height * 0.75f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.82f, size.height * 0.28f),
            strokeWidth = strokeWidth
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    var showDatePicker by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }
    var intervalError by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (task == null) "New task" else "Edit task",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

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
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submitTask() }),
                shape = RoundedCornerShape(18.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Date", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = date.format(dateFormatter),
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start
                    )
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
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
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
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(18.dp)
                )
            }

            Button(
                onClick = ::submitTask,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(18.dp)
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
