package com.jarzeckil.dontforget.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE completed = 0 AND deleted = 0 AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay) ORDER BY dateEpochDay ASC, createdAt ASC, id ASC")
    fun observeActiveTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE completed = 0 AND deleted = 0 AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay) ORDER BY dateEpochDay ASC, createdAt ASC, id ASC")
    suspend fun getActiveTasks(): List<TaskEntity>

    @Query(
        """
        SELECT * FROM tasks
        WHERE dateEpochDay = :dateEpochDay AND deleted = 0
          AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay)
        ORDER BY completed ASC, createdAt ASC
        """
    )
    fun observeTasksForDate(dateEpochDay: Long): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE deleted = 0
          AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay)
          AND (dateEpochDay = :dateEpochDay OR (dateEpochDay < :dateEpochDay AND completed = 0))
        ORDER BY completed ASC, dateEpochDay ASC, createdAt ASC
        """
    )
    fun observeTasksForTodayWithOverdue(dateEpochDay: Long): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE dateEpochDay = :dateEpochDay AND deleted = 0
          AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay)
        ORDER BY completed ASC, createdAt ASC
        """
    )
    suspend fun getTasksForDate(dateEpochDay: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE deleted = 0 AND completed = 0 AND dateEpochDay <= :dateEpochDay AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay) ORDER BY dateEpochDay ASC, createdAt ASC")
    suspend fun getActiveTasksThroughDate(dateEpochDay: Long): List<TaskEntity>

    @Query(
        """
        SELECT * FROM tasks
        WHERE completed = 0
          AND deleted = 0
          AND dateEpochDay >= :startDateEpochDay
          AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay)
        ORDER BY dateEpochDay ASC, createdAt ASC, id ASC
        """
    )
    fun observeActiveTasksFromDate(startDateEpochDay: Long): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE completed = 1 AND deleted = 0
          AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay)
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

    @Query("DELETE FROM tasks WHERE recurrenceSourceId = :sourceId AND completed = 0 AND deleted = 0")
    suspend fun deletePendingOccurrenceForSource(sourceId: Long)

    @Query(
        """
        SELECT * FROM tasks
        WHERE recurrenceSeriesId = :seriesId AND deleted = 0
          AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay)
        ORDER BY dateEpochDay DESC, createdAt DESC, id DESC
        """
    )
    suspend fun getSeriesTasks(seriesId: String): List<TaskEntity>

    @Query("SELECT MIN(recurrenceStoppedFromEpochDay) FROM tasks WHERE recurrenceSeriesId = :seriesId")
    suspend fun getSeriesStoppedFrom(seriesId: String): Long?

    @Query("UPDATE tasks SET recurrenceStoppedFromEpochDay = :stoppedFromEpochDay WHERE recurrenceSeriesId = :seriesId")
    suspend fun setSeriesStoppedFrom(seriesId: String, stoppedFromEpochDay: Long?)

    @Query("DELETE FROM tasks WHERE recurrenceSeriesId = :seriesId AND dateEpochDay >= :fromEpochDay AND completed = 0")
    suspend fun deletePendingSeriesOccurrences(seriesId: String, fromEpochDay: Long)

    @Query("UPDATE tasks SET deleted = :deleted WHERE id = :id")
    suspend fun setDeleted(id: Long, deleted: Boolean)

    @Query(
        """
        SELECT * FROM tasks
        -- Deleted occurrences remain valid schedule history. They must seed
        -- synchronization so deleting one date does not stop the series.
        WHERE recurrenceSeriesId IS NOT NULL
          AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay)
        ORDER BY recurrenceSeriesId, dateEpochDay DESC, id DESC
        """
    )
    suspend fun getRecurringTasks(): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE recurrenceSeriesId = :seriesId AND dateEpochDay = :dateEpochDay")
    suspend fun countSeriesOccurrence(seriesId: String, dateEpochDay: Long): Int

    @Query(
        """
        SELECT * FROM tasks
        WHERE recurrenceSeriesId = :seriesId AND dateEpochDay >= :fromEpochDay
          AND deleted = 0
          AND (recurrenceStoppedFromEpochDay IS NULL OR dateEpochDay < recurrenceStoppedFromEpochDay)
        ORDER BY dateEpochDay ASC
        """
    )
    suspend fun getFutureSeriesOccurrences(seriesId: String, fromEpochDay: Long): List<TaskEntity>

    @Query(
        """
        UPDATE tasks SET title = :title, recurrenceType = :recurrenceType,
            recurrenceIntervalDays = :intervalDays, recurrenceWeekdaysMask = :weekdaysMask,
            recurrenceAnchorEpochDay = :anchorEpochDay
        WHERE recurrenceSeriesId = :seriesId AND completed = 0 AND deleted = 0
          AND dateEpochDay >= :fromEpochDay
        """
    )
    suspend fun updateFutureSeries(
        seriesId: String,
        fromEpochDay: Long,
        title: String,
        recurrenceType: RecurrenceType,
        intervalDays: Int?,
        weekdaysMask: Int,
        anchorEpochDay: Long
    )

    @Query(
        """
        UPDATE tasks SET title = :title, recurrenceType = :recurrenceType,
            recurrenceIntervalDays = :intervalDays, recurrenceWeekdaysMask = :weekdaysMask,
            recurrenceAnchorEpochDay = :anchorEpochDay
        WHERE recurrenceSeriesId = :seriesId
        """
    )
    suspend fun updateSeriesConfiguration(
        seriesId: String,
        title: String,
        recurrenceType: RecurrenceType,
        intervalDays: Int?,
        weekdaysMask: Int,
        anchorEpochDay: Long
    )

}
