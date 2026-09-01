package com.jarzeckil.dontforget.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class TaskRepository(private val database: DontForgetDatabase) {
    private val taskDao = database.taskDao()

    fun observeTasksForDate(dateEpochDay: Long): Flow<List<TaskEntity>> =
        taskDao.observeTasksForDate(dateEpochDay)

    fun observeTasksForTodayWithOverdue(dateEpochDay: Long): Flow<List<TaskEntity>> =
        taskDao.observeTasksForTodayWithOverdue(dateEpochDay)

    fun observeActiveTasksFromDate(startDateEpochDay: Long): Flow<List<TaskEntity>> =
        taskDao.observeActiveTasksFromDate()

    fun observeCompletedTasks(): Flow<List<TaskEntity>> = taskDao.observeCompletedTasks()

    suspend fun getTask(id: Long): TaskEntity? = taskDao.getById(id)

    suspend fun createTask(
        title: String,
        dateEpochDay: Long,
        recurrenceType: RecurrenceType,
        recurrenceIntervalDays: Int?,
        recurrenceWeekdaysMask: Int = 0
    ): Long = taskDao.insert(
        TaskEntity(
            title = title,
            dateEpochDay = dateEpochDay,
            recurrenceType = recurrenceType,
            recurrenceIntervalDays = recurrenceIntervalDays,
            recurrenceSeriesId = if (recurrenceType == RecurrenceType.NONE) null else UUID.randomUUID().toString(),
            recurrenceAnchorEpochDay = if (recurrenceType == RecurrenceType.NONE) null else dateEpochDay,
            recurrenceWeekdaysMask = recurrenceWeekdaysMask
        )
    )

    suspend fun updateTask(task: TaskEntity) = taskDao.update(task)

    suspend fun updateSeriesFrom(
        task: TaskEntity,
        title: String,
        dateEpochDay: Long,
        recurrenceType: RecurrenceType,
        intervalDays: Int?,
        weekdaysMask: Int
    ) {
        val seriesId = task.recurrenceSeriesId
        if (seriesId == null || recurrenceType == RecurrenceType.NONE) {
            if (seriesId != null) {
                database.withTransaction {
                    taskDao.deleteFutureSeriesOccurrences(seriesId, task.dateEpochDay + 1)
                    taskDao.update(
                        task.copy(
                            title = title,
                            dateEpochDay = dateEpochDay,
                            recurrenceType = recurrenceType,
                            recurrenceIntervalDays = intervalDays,
                            recurrenceWeekdaysMask = weekdaysMask,
                            recurrenceAnchorEpochDay = null,
                            recurrenceSeriesId = null
                        )
                    )
                }
                return
            }
            taskDao.update(
                task.copy(
                    title = title,
                    dateEpochDay = dateEpochDay,
                    recurrenceType = recurrenceType,
                    recurrenceIntervalDays = intervalDays,
                    recurrenceWeekdaysMask = weekdaysMask,
                    recurrenceAnchorEpochDay = null,
                    recurrenceSeriesId = null
                )
            )
            return
        }
        database.withTransaction {
            taskDao.deleteFutureSeriesOccurrences(seriesId, dateEpochDay + 1)
            taskDao.update(
                task.copy(
                    title = title,
                    dateEpochDay = dateEpochDay,
                    recurrenceType = recurrenceType,
                    recurrenceIntervalDays = intervalDays,
                    recurrenceWeekdaysMask = weekdaysMask,
                    recurrenceAnchorEpochDay = dateEpochDay,
                    recurrenceSeriesId = seriesId,
                    deleted = false
                )
            )
        }
    }

    suspend fun completeTask(id: Long, completedAt: Long = System.currentTimeMillis()) {
        database.withTransaction {
            val task = taskDao.getById(id) ?: return@withTransaction
            if (task.completed || task.deleted) return@withTransaction

            taskDao.update(task.copy(completed = true, completedAt = completedAt))
            task.nextOccurrence()?.let { nextTask ->
                val seriesId = task.recurrenceSeriesId ?: return@let
                if (taskDao.countSeriesOccurrence(seriesId, nextTask.dateEpochDay) == 0) {
                    taskDao.insert(nextTask.copy(recurrenceSeriesId = seriesId))
                }
            }
        }
    }

    suspend fun uncompleteTask(id: Long) {
        database.withTransaction {
            val task = taskDao.getById(id) ?: return@withTransaction
            if (!task.completed || task.deleted) return@withTransaction

            taskDao.update(task.copy(completed = false, completedAt = null))
        }
    }

    suspend fun deleteTask(task: TaskEntity) = taskDao.setDeleted(task.id, true)

    suspend fun restoreTask(taskId: Long) = taskDao.setDeleted(taskId, false)

    suspend fun deleteFutureSeriesOccurrences(seriesId: String, fromEpochDay: Long) =
        taskDao.deleteFutureSeriesOccurrences(seriesId, fromEpochDay)

    suspend fun restoreFutureSeriesOccurrences(seriesId: String, fromEpochDay: Long) =
        taskDao.restoreFutureSeriesOccurrences(seriesId, fromEpochDay)

    suspend fun synchronizeRecurrencesThrough(targetEpochDay: Long) {
        database.withTransaction {
            taskDao.getRecurringTasks()
                .groupBy { it.recurrenceSeriesId }
                .values
                .forEach { occurrences ->
                    val latest = occurrences.maxByOrNull { it.dateEpochDay } ?: return@forEach
                    val seriesId = latest.recurrenceSeriesId ?: return@forEach
                    var cursor = latest.dateEpochDay
                    while (cursor < targetEpochDay) {
                        val next = latest.nextOccurrenceAfter(cursor) ?: break
                        cursor = next.dateEpochDay
                        if (cursor <= targetEpochDay && taskDao.countSeriesOccurrence(seriesId, cursor) == 0) {
                            taskDao.insert(next.copy(recurrenceSeriesId = seriesId))
                        }
                    }
                }
        }
    }
}
