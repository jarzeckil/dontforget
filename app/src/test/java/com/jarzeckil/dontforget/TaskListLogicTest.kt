package com.jarzeckil.dontforget

import com.jarzeckil.dontforget.data.TaskEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskListLogicTest {
    private val today = LocalDate.of(2026, 9, 5).toEpochDay()

    @Test
    fun overdueOccurrencesAreGroupedByDateInChronologicalOrder() {
        val tasks = listOf(
            task("later", today - 1),
            task("old", today - 4),
            task("same old", today - 4),
            task("today", today)
        )

        val groups = overdueTasksByDate(tasks, today)

        assertEquals(listOf(today - 4, today - 1), groups.keys.toList())
        assertEquals(listOf("old", "same old"), groups[today - 4]?.map { it.title })
    }

    @Test
    fun completedOverdueOccurrencesAreNotCountedAsOverdue() {
        val tasks = listOf(task("done", today - 1, completed = true), task("today", today))

        assertEquals(emptyMap<Long, List<TaskEntity>>(), overdueTasksByDate(tasks, today))
        assertEquals(listOf("today"), tasksForToday(tasks, today).map { it.title })
    }

    private fun task(title: String, date: Long, completed: Boolean = false) = TaskEntity(
        title = title,
        dateEpochDay = date,
        completed = completed
    )
}
