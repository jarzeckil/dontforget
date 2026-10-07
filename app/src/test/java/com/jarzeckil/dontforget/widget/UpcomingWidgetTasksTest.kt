package com.jarzeckil.dontforget.widget

import com.jarzeckil.dontforget.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.time.LocalDate
import org.junit.Test

class UpcomingWidgetTasksTest {
    private val today = 20000L
    private fun task(id: Long, day: Long = today, series: String? = null) = TaskEntity(
        id = id, title = "Task $id", dateEpochDay = day, createdAt = id,
        recurrenceSeriesId = series
    )

    @Test
    fun headerIdsAvoidGlanceReservedRangeAcrossSupportedDates() {
        val ids = listOf(null, LocalDate.MIN.toEpochDay(), 0L, today, today + 1, LocalDate.MAX.toEpochDay())
            .map(::upcomingSectionId)
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it > -(1L shl 62) && it < 0L })
    }

    @Test
    fun crowdedTodayAndOverdueDoNotConsumeFuturePlaces() {
        val current = (1L..25L).map { task(it, today - it % 2) }
        val future = (26L..40L).map { task(it, today + it) }
        val result = tasksForUpcomingWidget((current + future).reversed(), today)
        assertEquals(25, result.count { it.dateEpochDay <= today })
        assertEquals((26L..35L).toList(), result.filter { it.dateEpochDay > today }.map { it.id })
    }

    @Test
    fun distantTasksHaveNoDateHorizonAndStandaloneTasksAreNotCollapsed() {
        val tasks = listOf(task(1, today + 365), task(2, today + 365))
        assertEquals(tasks, tasksForUpcomingWidget(tasks, today))
    }

    @Test
    fun oldestUnfinishedOccurrenceWinsAcrossEverySection() {
        val tasks = listOf(task(3, today + 1, "daily"), task(2, today, "daily"), task(1, today - 2, "daily"), task(4, today, "other"))
        assertEquals(listOf(1L, 4L), tasksForUpcomingWidget(tasks, today).map { it.id })
        assertEquals(listOf(2L, 4L), tasksForUpcomingWidget(tasks.filter { it.id != 1L }, today).map { it.id })
    }

    @Test
    fun seriesCollapseHappensBeforeFutureLimit() {
        val repeated = (1L..15L).map { task(it, today + it, "daily") }
        val standalone = (16L..27L).map { task(it, today + it) }
        assertEquals(listOf(1L) + (16L..24L).toList(), tasksForUpcomingWidget(repeated + standalone, today).map { it.id })
    }

    @Test
    fun hiddenTasksCannotOccupyPlaces() {
        val tasks = listOf(task(1).copy(completed = true), task(2).copy(deleted = true),
            task(3).copy(recurrenceStoppedFromEpochDay = today), task(4).copy(recurrenceStoppedFromEpochDay = today + 1))
        assertEquals(listOf(4L), tasksForUpcomingWidget(tasks, today).map { it.id })
    }

    @Test
    fun futureCompletionFeedbackRetainsPlaceThenRefillsIt() {
        val tasks = (1L..11L).map { task(it, today + it) }
        val completed = tasks.first().copy(completed = true)
        val active = tasks.drop(1)
        assertEquals((1L..10L).toList(), tasksForUpcomingWidget(active, today, listOf(completed)).map { it.id })
        assertEquals((2L..11L).toList(), tasksForUpcomingWidget(active, today).map { it.id })
    }

    @Test
    fun seriesFeedbackDoesNotShowNextOccurrenceUntilRemoved() {
        val completed = task(1, today, "daily").copy(completed = true)
        val next = task(2, today + 1, "daily")
        assertEquals(listOf(completed), tasksForUpcomingWidget(listOf(next), today, listOf(completed)))
        assertEquals(listOf(next), tasksForUpcomingWidget(listOf(next), today))
    }

    @Test
    fun sectionsCombineOverdueAndOmitEmptyDates() {
        val tasks = tasksForUpcomingWidget(listOf(task(1, today - 4), task(2, today - 1), task(3), task(4, today + 14)), today)
        val sections = upcomingWidgetSections(tasks, today)
        assertEquals(listOf(null, today, today + 14), sections.keys.toList())
        assertEquals(listOf(1L, 2L), sections[null]?.map { it.id })
    }
}
