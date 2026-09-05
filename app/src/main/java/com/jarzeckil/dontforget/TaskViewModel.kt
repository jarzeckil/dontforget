package com.jarzeckil.dontforget

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarzeckil.dontforget.data.DontForgetDatabase
import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskEntity
import com.jarzeckil.dontforget.data.TaskRepository
import com.jarzeckil.dontforget.widget.refreshDontForgetWidgets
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

    init {
        synchronizeToday()
    }

    val todayDate: StateFlow<LocalDate> = today

    val todayTasks: StateFlow<List<TaskEntity>> = today
        .flatMapLatest { date -> repository.observeTasksForTodayWithOverdue(date.toEpochDay()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val planTasks: StateFlow<List<TaskEntity>> = today
        .flatMapLatest { date -> repository.observeActiveTasksFromDate(date.toEpochDay()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completedTasks: StateFlow<List<TaskEntity>> = repository
        .observeCompletedTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun refreshToday() {
        val currentDate = LocalDate.now()
        if (today.value != currentDate) today.value = currentDate
        synchronizeToday()
    }

    fun synchronizeToday() {
        viewModelScope.launch {
            repository.synchronizeRecurrencesThrough(LocalDate.now().toEpochDay())
        }
    }

    fun saveTask(
        existingTask: TaskEntity?,
        title: String,
        date: LocalDate,
        recurrenceType: RecurrenceType,
        recurrenceIntervalDays: Int?,
        recurrenceWeekdaysMask: Int = 0,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            if (existingTask == null) {
                repository.createTask(
                    title = title,
                    dateEpochDay = date.toEpochDay(),
                    recurrenceType = recurrenceType,
                    recurrenceIntervalDays = recurrenceIntervalDays,
                    recurrenceWeekdaysMask = recurrenceWeekdaysMask
                )
            } else {
                repository.updateSeriesFrom(
                    task = existingTask,
                    title = title,
                    dateEpochDay = date.toEpochDay(),
                    recurrenceType = recurrenceType,
                    intervalDays = recurrenceIntervalDays,
                    weekdaysMask = recurrenceWeekdaysMask
                )
            }
            refreshDontForgetWidgets(getApplication())
            onSaved()
        }
    }

    fun completeTask(taskId: Long) {
        viewModelScope.launch {
            repository.completeTask(taskId)
            refreshDontForgetWidgets(getApplication())
        }
    }

    fun uncompleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.uncompleteTask(taskId)
            refreshDontForgetWidgets(getApplication())
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
            refreshDontForgetWidgets(getApplication())
        }
    }

    fun restoreTask(taskId: Long) {
        viewModelScope.launch {
            repository.restoreTask(taskId)
            refreshDontForgetWidgets(getApplication())
        }
    }

    fun deleteFutureSeries(task: TaskEntity, onDeleted: (Long?) -> Unit = {}) {
        val seriesId = task.recurrenceSeriesId ?: return
        viewModelScope.launch {
            val previousStoppedFrom = repository.deleteFutureSeriesOccurrences(seriesId, task.dateEpochDay)
            refreshDontForgetWidgets(getApplication())
            onDeleted(previousStoppedFrom)
        }
    }

    fun restoreFutureSeries(task: TaskEntity, previousStoppedFromEpochDay: Long? = null) {
        val seriesId = task.recurrenceSeriesId ?: return
        viewModelScope.launch {
            repository.restoreFutureSeriesOccurrences(seriesId, task.dateEpochDay, previousStoppedFromEpochDay)
            refreshDontForgetWidgets(getApplication())
        }
    }
}
