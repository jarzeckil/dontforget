package com.jarzeckil.dontforget.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class TaskRepository(private val database: DontForgetDatabase) {
    private val taskDao = database.taskDao()

    fun observeTasksForDate(dateEpochDay: Long): Flow<List<TaskEntity>> =
        taskDao.observeTasksForDate(dateEpochDay)

    fun observeActiveTasksFromDate(startDateEpochDay: Long): Flow<List<TaskEntity>> =
        taskDao.observeActiveTasksFromDate(startDateEpochDay)

    fun observeCompletedTasks(): Flow<List<TaskEntity>> = taskDao.observeCompletedTasks()

    suspend fun getTask(id: Long): TaskEntity? = taskDao.getById(id)

    suspend fun createTask(
        title: String,
        dateEpochDay: Long,
        recurrenceType: RecurrenceType,
        recurrenceIntervalDays: Int?
    ): Long = taskDao.insert(
        TaskEntity(
            title = title,
            dateEpochDay = dateEpochDay,
            recurrenceType = recurrenceType,
            recurrenceIntervalDays = recurrenceIntervalDays
        )
    )

    suspend fun updateTask(task: TaskEntity) = taskDao.update(task)

    suspend fun deleteTask(task: TaskEntity) = taskDao.delete(task)

    suspend fun completeTask(id: Long, completedAt: Long = System.currentTimeMillis()) {
        database.withTransaction {
            val task = taskDao.getById(id) ?: return@withTransaction
            if (task.completed) return@withTransaction

            taskDao.update(task.copy(completed = true, completedAt = completedAt))
            task.nextOccurrence()?.let { nextTask -> taskDao.insert(nextTask) }
        }
    }

    suspend fun uncompleteTask(id: Long) {
        database.withTransaction {
            val task = taskDao.getById(id) ?: return@withTransaction
            if (!task.completed) return@withTransaction

            taskDao.update(task.copy(completed = false, completedAt = null))
            taskDao.deletePendingOccurrenceForSource(task.id)
        }
    }
}
