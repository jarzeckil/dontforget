package com.jarzeckil.dontforget.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class RecurrenceType {
    NONE,
    DAILY,
    EVERY_X_DAYS
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val dateEpochDay: Long,
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val recurrenceIntervalDays: Int? = null,
    val recurrenceSourceId: Long? = null
) {
    fun nextOccurrence(): TaskEntity? {
        val interval = when (recurrenceType) {
            RecurrenceType.NONE -> return null
            RecurrenceType.DAILY -> 1
            RecurrenceType.EVERY_X_DAYS -> recurrenceIntervalDays ?: return null
        }

        return copy(
            id = 0,
            dateEpochDay = dateEpochDay + interval,
            completed = false,
            createdAt = System.currentTimeMillis(),
            completedAt = null,
            recurrenceSourceId = id
        )
    }
}
