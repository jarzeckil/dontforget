package com.jarzeckil.dontforget.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class RecurrenceType {
    NONE,
    DAILY,
    EVERY_X_DAYS,
    WEEKLY
}

@Entity(
    tableName = "tasks",
    indices = [Index(value = ["recurrenceSeriesId", "dateEpochDay"], unique = true)]
)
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
    val recurrenceSourceId: Long? = null,
    /** Stable identifier shared by all occurrences in one recurring task. */
    val recurrenceSeriesId: String? = null,
    /** Date from which the series schedule is calculated. */
    val recurrenceAnchorEpochDay: Long? = null,
    /** ISO day-of-week bit mask: bit 0 = Monday, bit 6 = Sunday. */
    val recurrenceWeekdaysMask: Int = 0,
    /** Soft deletion keeps recurring dates from being regenerated and enables Undo. */
    val deleted: Boolean = false,
    /** Inclusive date at which this recurring series was stopped, or null while active. */
    val recurrenceStoppedFromEpochDay: Long? = null
) {
    fun nextOccurrence(): TaskEntity? = nextOccurrenceAfter(dateEpochDay)

    fun nextOccurrenceAfter(afterEpochDay: Long): TaskEntity? {
        val interval = when (recurrenceType) {
            RecurrenceType.NONE -> return null
            RecurrenceType.DAILY -> 1
            RecurrenceType.EVERY_X_DAYS -> recurrenceIntervalDays ?: return null
            RecurrenceType.WEEKLY -> null
        }

        val nextDate = if (recurrenceType == RecurrenceType.WEEKLY) {
            (1L..7L).asSequence()
                .map { afterEpochDay + it }
                .firstOrNull { day ->
                    val dayOfWeek = java.time.LocalDate.ofEpochDay(day).dayOfWeek.value
                    recurrenceWeekdaysMask and (1 shl (dayOfWeek - 1)) != 0
                }
                ?: return null
        } else {
            afterEpochDay + (interval ?: return null)
        }

        return copy(
            id = 0,
            dateEpochDay = nextDate,
            completed = false,
            createdAt = System.currentTimeMillis(),
            completedAt = null,
            recurrenceSourceId = id,
            deleted = false
        )
    }

    fun occursOn(epochDay: Long): Boolean {
        if (recurrenceStoppedFromEpochDay?.let { epochDay >= it } == true) return false
        val anchor = recurrenceAnchorEpochDay ?: dateEpochDay
        return when (recurrenceType) {
            RecurrenceType.NONE -> epochDay == dateEpochDay
            RecurrenceType.DAILY -> epochDay >= anchor
            RecurrenceType.EVERY_X_DAYS -> {
                val interval = recurrenceIntervalDays ?: return false
                epochDay >= anchor && (epochDay - anchor) % interval == 0L
            }
            RecurrenceType.WEEKLY -> {
                epochDay >= anchor && recurrenceWeekdaysMask and
                    (1 shl (java.time.LocalDate.ofEpochDay(epochDay).dayOfWeek.value - 1)) != 0
            }
        }
    }
}
