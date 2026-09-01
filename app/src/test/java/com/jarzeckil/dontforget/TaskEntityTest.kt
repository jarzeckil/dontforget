package com.jarzeckil.dontforget

import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskEntity
import com.jarzeckil.dontforget.widget.activeTasksForWidget
import com.jarzeckil.dontforget.widget.tasksForWidget
import com.jarzeckil.dontforget.widget.WidgetTransientCompletion
import com.jarzeckil.dontforget.widget.isCompactWidget
import com.jarzeckil.dontforget.widget.widgetDividerWidth
import com.jarzeckil.dontforget.widget.squareWidgetSize
import com.jarzeckil.dontforget.widget.widgetLayoutSize
import com.jarzeckil.dontforget.widget.usesTargetSquareProportions
import androidx.compose.ui.unit.DpSize
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.unit.dp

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

    @Test
    fun weeklyTaskCreatesTheNextSelectedDay() {
        val task = task(RecurrenceType.WEEKLY).copy(
            recurrenceWeekdaysMask = (1 shl (java.time.DayOfWeek.MONDAY.value - 1)) or
                (1 shl (java.time.DayOfWeek.THURSDAY.value - 1))
        )

        val next = requireNotNull(task.nextOccurrence())

        assertEquals(startDate.plusDays(4).toEpochDay(), next.dateEpochDay)
        assertEquals(task.recurrenceWeekdaysMask, next.recurrenceWeekdaysMask)
    }

    @Test
    fun widgetOnlyKeepsActiveTasks() {
        val tasks = (1..4).map { index ->
            task(RecurrenceType.NONE).copy(id = index.toLong(), completed = index == 2)
        }

        val active = activeTasksForWidget(tasks)

        assertEquals(listOf(1L, 3L, 4L), active.map { it.id })
    }

    @Test
    fun widgetKeepsTransientCompletionInCreationOrder() {
        val active = listOf(
            task(RecurrenceType.NONE).copy(id = 1, createdAt = 1),
            task(RecurrenceType.NONE).copy(id = 3, createdAt = 3)
        )
        val completed = task(RecurrenceType.NONE).copy(
            id = 2,
            createdAt = 2,
            completed = true
        )

        assertEquals(
            listOf(1L, 2L, 3L),
            tasksForWidget(active, listOf(completed)).map { it.id }
        )
    }

    @Test
    fun widgetIgnoresRepeatedCompletionWhileFeedbackIsVisible() {
        val task = task(RecurrenceType.NONE).copy(id = 99)

        assertTrue(WidgetTransientCompletion.show(task))
        assertFalse(WidgetTransientCompletion.show(task))
    }

    @Test
    fun widgetCanKeepCompletedTasksAtTheEnd() {
        val completed = task(RecurrenceType.NONE).copy(id = 2, completed = true, createdAt = 2)
        val active = task(RecurrenceType.NONE).copy(id = 1, createdAt = 1)

        assertEquals(listOf(1L, 2L), tasksForWidget(listOf(completed, active), emptyList(), showCompleted = true).map { it.id })
    }

    @Test
    fun widgetDividerUsesTargetProportion() {
        assertEquals(158.4f, widgetDividerWidth(220.dp).value, 0.01f)
    }

    @Test
    fun widgetUsesCompactLayoutBelowBreakpoint() {
        assertTrue(isCompactWidget(DpSize(110.dp, 220.dp)))
        assertFalse(isCompactWidget(DpSize(220.dp, 220.dp)))
    }

    @Test
    fun squareWidgetUsesTargetProportionsWhenEnoughSpaceIsAvailable() {
        assertFalse(usesTargetSquareProportions(179.dp))
        assertTrue(usesTargetSquareProportions(180.dp))
        assertTrue(usesTargetSquareProportions(330.dp))
    }

    @Test
    fun widgetSurfaceUsesShorterSideWhenResized() {
        assertEquals(140.dp, squareWidgetSize(DpSize(220.dp, 140.dp)))
        assertEquals(220.dp, squareWidgetSize(DpSize(220.dp, 220.dp)))
    }

    @Test
    fun squareLayoutUsesShorterSideWhileResponsiveLayoutKeepsBounds() {
        val resized = DpSize(260.dp, 180.dp)

        assertEquals(DpSize(180.dp, 180.dp), widgetLayoutSize(resized, forceSquare = true))
        assertEquals(resized, widgetLayoutSize(resized, forceSquare = false))
    }

    private fun task(type: RecurrenceType, interval: Int? = null) = TaskEntity(
        id = 1,
        title = "Gym",
        dateEpochDay = startDate.toEpochDay(),
        recurrenceType = type,
        recurrenceIntervalDays = interval
    )
}
