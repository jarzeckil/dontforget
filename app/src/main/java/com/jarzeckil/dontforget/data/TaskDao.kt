package com.jarzeckil.dontforget.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query(
        """
        SELECT * FROM tasks
        WHERE dateEpochDay = :dateEpochDay
        ORDER BY completed ASC, createdAt ASC
        """
    )
    fun observeTasksForDate(dateEpochDay: Long): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE dateEpochDay = :dateEpochDay
        ORDER BY completed ASC, createdAt ASC
        """
    )
    suspend fun getTasksForDate(dateEpochDay: Long): List<TaskEntity>

    @Query(
        """
        SELECT * FROM tasks
        WHERE completed = 0
          AND dateEpochDay >= :startDateEpochDay
        ORDER BY dateEpochDay ASC, createdAt ASC, id ASC
        """
    )
    fun observeActiveTasksFromDate(startDateEpochDay: Long): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE completed = 1
        ORDER BY completedAt DESC, dateEpochDay DESC, createdAt DESC
        """
    )
    fun observeCompletedTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TaskEntity?

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE recurrenceSourceId = :sourceId AND completed = 0")
    suspend fun deletePendingOccurrenceForSource(sourceId: Long)
}
