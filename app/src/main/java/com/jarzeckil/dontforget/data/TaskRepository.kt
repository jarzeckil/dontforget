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
        taskDao.observeActiveTasksFromDate(startDateEpochDay)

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
                    // Keep completed history, but permanently stop the old series after
                    // the occurrence being edited. The edited row becomes standalone.
                    taskDao.setSeriesStoppedFrom(seriesId, task.dateEpochDay + 1)
                    taskDao.update(
                        task.copy(
                            title = title,
                            dateEpochDay = dateEpochDay,
                            recurrenceType = recurrenceType,
                            recurrenceIntervalDays = intervalDays,
                            recurrenceWeekdaysMask = weekdaysMask,
                            recurrenceAnchorEpochDay = null,
                            recurrenceSeriesId = null,
                            recurrenceStoppedFromEpochDay = null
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
            // Rebuilding the pending tail avoids stale dates and old tombstones blocking
            // the newly selected schedule. Completed history remains intact.
            taskDao.deletePendingSeriesOccurrences(seriesId, task.dateEpochDay + 1)
            taskDao.setSeriesStoppedFrom(seriesId, null)
            taskDao.updateSeriesConfiguration(
                seriesId = seriesId,
                title = title,
                recurrenceType = recurrenceType,
                intervalDays = intervalDays,
                weekdaysMask = weekdaysMask,
                anchorEpochDay = dateEpochDay
            )
            taskDao.update(
                task.copy(
                    title = title,
                    dateEpochDay = dateEpochDay,
                    recurrenceType = recurrenceType,
                    recurrenceIntervalDays = intervalDays,
                    recurrenceWeekdaysMask = weekdaysMask,
                    recurrenceAnchorEpochDay = dateEpochDay,
                    recurrenceSeriesId = seriesId,
                    deleted = false,
                    recurrenceStoppedFromEpochDay = null
                )
            )
        }
    }

    suspend fun completeTask(id: Long, completedAt: Long = System.currentTimeMillis()) {
        database.withTransaction {
            val task = taskDao.getById(id) ?: return@withTransaction
            if (task.completed || task.deleted) return@withTransaction
            if (task.recurrenceStoppedFromEpochDay?.let { task.dateEpochDay >= it } == true) {
                return@withTransaction
            }

            taskDao.update(task.copy(completed = true, completedAt = completedAt))
            task.nextOccurrence()?.takeIf {
                task.recurrenceStoppedFromEpochDay?.let { stop -> it.dateEpochDay < stop } ?: true
            }?.let { nextTask ->
                val seriesId = task.recurrenceSeriesId ?: return@let
                if (taskDao.countSeriesOccurrence(seriesId, nextTask.dateEpochDay) == 0) {
                    taskDao.insert(
                        nextTask.copy(
                            recurrenceSeriesId = seriesId,
                            recurrenceStoppedFromEpochDay = task.recurrenceStoppedFromEpochDay
                        )
                    )
                }
            }
        }
    }

    suspend fun uncompleteTask(id: Long) {
        database.withTransaction {
            val task = taskDao.getById(id) ?: return@withTransaction
            if (!task.completed || task.deleted) return@withTransaction

            // A next occurrence created directly by this completion is not history.
            // Remove it on Undo while retaining any single-occurrence tombstone.
            taskDao.deletePendingOccurrenceForSource(task.id)
            taskDao.update(task.copy(completed = false, completedAt = null))
        }
    }

    suspend fun deleteTask(task: TaskEntity) = taskDao.setDeleted(task.id, true)

    suspend fun restoreTask(taskId: Long) = taskDao.setDeleted(taskId, false)

    suspend fun deleteFutureSeriesOccurrences(seriesId: String, fromEpochDay: Long): Long? =
        database.withTransaction {
            val previousStop = taskDao.getSeriesStoppedFrom(seriesId)
            val effectiveStop = if (previousStop == null) fromEpochDay else minOf(previousStop, fromEpochDay)
            taskDao.setSeriesStoppedFrom(seriesId, effectiveStop)
            previousStop
        }

    suspend fun restoreFutureSeriesOccurrences(
        seriesId: String,
        fromEpochDay: Long,
        previousStoppedFromEpochDay: Long? = null
    ) = database.withTransaction {
        // `fromEpochDay` is retained for source compatibility with the UI. Restoration
        // changes only the series boundary; individually deleted occurrences stay deleted.
        taskDao.setSeriesStoppedFrom(seriesId, previousStoppedFromEpochDay)
    }

    suspend fun synchronizeRecurrencesThrough(targetEpochDay: Long) {
        database.withTransaction {
            taskDao.getRecurringTasks()
                .groupBy { it.recurrenceSeriesId }
                .values
                .forEach { occurrences ->
                    val latest = occurrences.maxByOrNull { it.dateEpochDay } ?: return@forEach
                    val seriesId = latest.recurrenceSeriesId ?: return@forEach
                    val stoppedFrom = occurrences.mapNotNull { it.recurrenceStoppedFromEpochDay }.minOrNull()
                    var cursor = latest.dateEpochDay
                    while (cursor < targetEpochDay) {
                        val next = latest.nextOccurrenceAfter(cursor) ?: break
                        cursor = next.dateEpochDay
                        if (stoppedFrom != null && cursor >= stoppedFrom) break
                        if (cursor <= targetEpochDay && taskDao.countSeriesOccurrence(seriesId, cursor) == 0) {
                            taskDao.insert(
                                next.copy(
                                    recurrenceSeriesId = seriesId,
                                    recurrenceStoppedFromEpochDay = stoppedFrom
                                )
                            )
                        }
                    }
                }
        }
    }

    /** Keep one actionable occurrence even when the latest scheduled date was deleted. */
    suspend fun ensureNextRecurringOccurrences() {
        database.withTransaction {
            val activeSeries = taskDao.getActiveTasks().mapNotNull { it.recurrenceSeriesId }.toSet()
            taskDao.getRecurringTasks().groupBy { it.recurrenceSeriesId }.forEach { (seriesId, occurrences) ->
                if (seriesId == null || seriesId in activeSeries) return@forEach
                val latest = occurrences.maxByOrNull { it.dateEpochDay } ?: return@forEach
                val next = latest.nextOccurrence() ?: return@forEach
                val stop = taskDao.getSeriesStoppedFrom(seriesId)
                if (stop != null && next.dateEpochDay >= stop) return@forEach
                if (taskDao.countSeriesOccurrence(seriesId, next.dateEpochDay) == 0) {
                    taskDao.insert(next.copy(recurrenceStoppedFromEpochDay = stop))
                }
            }
        }
    }
}
