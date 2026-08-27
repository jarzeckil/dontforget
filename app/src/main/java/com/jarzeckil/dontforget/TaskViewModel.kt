package com.jarzeckil.dontforget

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarzeckil.dontforget.data.DontForgetDatabase
import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskEntity
import com.jarzeckil.dontforget.data.TaskRepository
import com.jarzeckil.dontforget.widget.DontForgetWidget
import androidx.glance.appwidget.updateAll
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TaskViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TaskRepository(DontForgetDatabase.getInstance(application))
    private val today = MutableStateFlow(LocalDate.now())

    val todayDate: StateFlow<LocalDate> = today

    val todayTasks: StateFlow<List<TaskEntity>> = today
        .flatMapLatest { date -> repository.observeTasksForDate(date.toEpochDay()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completedTasks: StateFlow<List<TaskEntity>> = repository
        .observeCompletedTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun refreshToday() {
        val currentDate = LocalDate.now()
        if (today.value != currentDate) today.value = currentDate
    }

    fun saveTask(
        existingTask: TaskEntity?,
        title: String,
        date: LocalDate,
        recurrenceType: RecurrenceType,
        recurrenceIntervalDays: Int?,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            if (existingTask == null) {
                repository.createTask(
                    title = title,
                    dateEpochDay = date.toEpochDay(),
                    recurrenceType = recurrenceType,
                    recurrenceIntervalDays = recurrenceIntervalDays
                )
            } else {
                repository.updateTask(
                    existingTask.copy(
                        title = title,
                        dateEpochDay = date.toEpochDay(),
                        recurrenceType = recurrenceType,
                        recurrenceIntervalDays = recurrenceIntervalDays
                    )
                )
            }
            DontForgetWidget().updateAll(getApplication())
            onSaved()
        }
    }

    fun completeTask(taskId: Long) {
        viewModelScope.launch {
            repository.completeTask(taskId)
            DontForgetWidget().updateAll(getApplication())
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
            DontForgetWidget().updateAll(getApplication())
        }
    }
}
