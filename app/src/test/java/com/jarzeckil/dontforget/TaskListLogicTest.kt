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

    @Test
    fun singleListOrdersOverdueTodayThenLaterDates() {
        val todayWithOverdue = listOf(
            task("today", today, id = 1),
            task("overdue", today - 2, id = 2),
            task("done today", today, completed = true, id = 3)
        )
        val activeFromToday = listOf(
            task("today", today, id = 1),
            task("next week", today + 7, id = 4),
            task("tomorrow", today + 1, id = 5)
        )

        val sections = taskListSections(todayWithOverdue, activeFromToday, today)

        assertEquals(
            listOf(
                TaskSectionKind.OVERDUE to today - 2,
                TaskSectionKind.TODAY to today,
                TaskSectionKind.UPCOMING to today + 1,
                TaskSectionKind.UPCOMING to today + 7
            ),
            sections.map { it.kind to it.epochDay }
        )
        assertEquals(listOf("today", "done today"), sections[1].tasks.map { it.title })
    }

    @Test
    fun singleListKeepsTodayCompletionsButHidesOtherCompletedTasks() {
        val sections = taskListSections(
            todayWithOverdue = listOf(
                task("done today", today, completed = true, id = 1),
                task("done overdue", today - 1, completed = true, id = 2)
            ),
            activeFromToday = listOf(task("done later", today + 1, completed = true, id = 3)),
            todayEpochDay = today
        )

        assertEquals(listOf(TaskSectionKind.TODAY), sections.map { it.kind })
        assertEquals(listOf("done today"), sections.single().tasks.map { it.title })
    }

    @Test
    fun singleListIsEmptyWithoutTasks() {
        assertEquals(emptyList<TaskSection>(), taskListSections(emptyList(), emptyList(), today))
    }

    private fun task(title: String, date: Long, completed: Boolean = false, id: Long = 0) = TaskEntity(
        id = id,
        title = title,
        dateEpochDay = date,
        completed = completed
    )
}
