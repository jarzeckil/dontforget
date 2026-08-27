package com.jarzeckil.dontforget

import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskEntityTest {
    private val startDate = LocalDate.of(2026, 8, 27)

    @Test
    fun nonRecurringTaskHasNoNextOccurrence() {
        val task = task(RecurrenceType.NONE)

        assertNull(task.nextOccurrence())
    }

    @Test
    fun dailyTaskCreatesTheNextDay() {
        val task = task(RecurrenceType.DAILY)

        val next = requireNotNull(task.nextOccurrence())
        assertEquals(startDate.plusDays(1).toEpochDay(), next.dateEpochDay)
        assertEquals(false, next.completed)
        assertEquals(task.title, next.title)
    }

    @Test
    fun everyXDaysTaskUsesItsInterval() {
        val task = task(RecurrenceType.EVERY_X_DAYS, interval = 3)

        val next = requireNotNull(task.nextOccurrence())

        assertEquals(startDate.plusDays(3).toEpochDay(), next.dateEpochDay)
        assertEquals(RecurrenceType.EVERY_X_DAYS, next.recurrenceType)
        assertEquals(3, next.recurrenceIntervalDays)
    }

    private fun task(type: RecurrenceType, interval: Int? = null) = TaskEntity(
        id = 1,
        title = "Gym",
        dateEpochDay = startDate.toEpochDay(),
        recurrenceType = type,
        recurrenceIntervalDays = interval
    )
}
