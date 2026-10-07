package com.jarzeckil.dontforget

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jarzeckil.dontforget.data.DontForgetDatabase
import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskEntity
import com.jarzeckil.dontforget.data.TaskRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskDatabaseTest {
    private lateinit var database: DontForgetDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, DontForgetDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun upcomingQueryIncludesAllActiveDatesButExcludesHiddenTasks() = runBlocking {
        val dao = database.taskDao()
        val today = LocalDate.now().toEpochDay()
        val overdue = dao.insert(TaskEntity(title = "Overdue", dateEpochDay = today - 10))
        val current = dao.insert(TaskEntity(title = "Today", dateEpochDay = today))
        val future = dao.insert(TaskEntity(title = "Distant", dateEpochDay = today + 365))
        dao.insert(TaskEntity(title = "Done", dateEpochDay = today, completed = true))
        dao.insert(TaskEntity(title = "Deleted", dateEpochDay = today, deleted = true))
        dao.insert(TaskEntity(title = "Stopped", dateEpochDay = today, recurrenceStoppedFromEpochDay = today))
        assertEquals(listOf(overdue, current, future), dao.getActiveTasks().map { it.id })
        assertEquals(listOf(overdue, current, future), dao.observeActiveTasks().first().map { it.id })
    }

    @Test
    fun upcomingMaterializesOnlyOneNextOccurrenceAndKeepsDeletedDatesDeleted() = runBlocking {
        val repository = TaskRepository(database)
        val today = LocalDate.now().toEpochDay()
        val id = repository.createTask("Daily", today, RecurrenceType.DAILY, null)
        repository.deleteTask(requireNotNull(database.taskDao().getById(id)))
        repository.ensureNextRecurringOccurrences()
        repository.ensureNextRecurringOccurrences()
        assertTrue(requireNotNull(database.taskDao().getById(id)).deleted)
        assertEquals(listOf(today + 1), database.taskDao().getActiveTasks().map { it.dateEpochDay })
        val next = database.taskDao().getActiveTasks().single()
        repository.deleteTask(next)
        repository.ensureNextRecurringOccurrences()
        assertEquals(listOf(today + 2), database.taskDao().getActiveTasks().map { it.dateEpochDay })
    }

    @Test
    fun upcomingDoesNotMaterializeStoppedSeries() = runBlocking {
        val repository = TaskRepository(database)
        val today = LocalDate.now().toEpochDay()
        val id = repository.createTask("Daily", today, RecurrenceType.DAILY, null)
        val task = requireNotNull(database.taskDao().getById(id))
        repository.deleteFutureSeriesOccurrences(requireNotNull(task.recurrenceSeriesId), today)
        repository.ensureNextRecurringOccurrences()
        assertEquals(emptyList<TaskEntity>(), database.taskDao().getActiveTasks())
    }

    @Test
    fun earlyCompletionKeepsScheduledDateAndUndoRestoresUpcomingTask() = runBlocking {
        val repository = TaskRepository(database)
        val scheduled = LocalDate.now().plusDays(14).toEpochDay()
        val id = repository.createTask("Every week", scheduled, RecurrenceType.EVERY_X_DAYS, 7)
        repository.completeTask(id)
        assertEquals(listOf(scheduled + 7), database.taskDao().getActiveTasks().map { it.dateEpochDay })
        repository.uncompleteTask(id)
        assertEquals(listOf(scheduled), database.taskDao().getActiveTasks().map { it.dateEpochDay })
    }

    @Test
    fun completionIsStoredAndRecurringNextOccurrenceIsCreated() = runBlocking {
        val repository = TaskRepository(database)
        val date = LocalDate.of(2026, 8, 27)
        val taskId = repository.createTask(
            title = "Gym",
            dateEpochDay = date.toEpochDay(),
            recurrenceType = RecurrenceType.EVERY_X_DAYS,
            recurrenceIntervalDays = 3
        )

        repository.completeTask(taskId, completedAt = 100L)

        val completed = database.taskDao().getById(taskId)
        val nextTasks = database.taskDao().observeTasksForDate(date.plusDays(3).toEpochDay()).first()
        assertTrue(completed?.completed == true)
        assertEquals(100L, completed?.completedAt)
        assertEquals(1, nextTasks.size)
        assertEquals("Gym", nextTasks.single().title)
        assertEquals(false, nextTasks.single().completed)
    }

    @Test
    fun completionCanBeUndone() = runBlocking {
        val repository = TaskRepository(database)
        val taskId = repository.createTask(
            title = "Read",
            dateEpochDay = LocalDate.of(2026, 8, 27).toEpochDay(),
            recurrenceType = RecurrenceType.NONE,
            recurrenceIntervalDays = null
        )

        repository.completeTask(taskId, completedAt = 100L)
        repository.uncompleteTask(taskId)

        val task = database.taskDao().getById(taskId)
        assertEquals(false, task?.completed)
        assertEquals(null, task?.completedAt)
    }

    @Test
    fun undoingRecurringCompletionRemovesItsGeneratedNextOccurrence() = runBlocking {
        val repository = TaskRepository(database)
        val date = LocalDate.of(2026, 8, 27)
        val taskId = repository.createTask(
            title = "Gym",
            dateEpochDay = date.toEpochDay(),
            recurrenceType = RecurrenceType.DAILY,
            recurrenceIntervalDays = null
        )

        repository.completeTask(taskId, completedAt = 100L)
        repository.uncompleteTask(taskId)

        assertEquals(
            emptyList<Long>(),
            database.taskDao().getTasksForDate(date.plusDays(1).toEpochDay()).map { it.id }
        )
    }

    @Test
    fun dateQueryDoesNotReturnTasksFromOtherDays() = runBlocking {
        val repository = TaskRepository(database)
        val today = LocalDate.of(2026, 8, 27)
        repository.createTask("Today", today.toEpochDay(), RecurrenceType.NONE, null)
        repository.createTask("Tomorrow", today.plusDays(1).toEpochDay(), RecurrenceType.NONE, null)

        val tasks = database.taskDao().observeTasksForDate(today.toEpochDay()).first()

        assertEquals(listOf("Today"), tasks.map { it.title })
    }

    @Test
    fun planQueryExcludesPastAndCompletedTasksAndUsesStableChronologicalOrdering() = runBlocking {
        val repository = TaskRepository(database)
        val startDate = LocalDate.of(2026, 8, 27)

        val tasks = listOf(
            TaskEntity(
                id = 10,
                title = "Past",
                dateEpochDay = startDate.minusDays(1).toEpochDay(),
                createdAt = 10L
            ),
            TaskEntity(
                id = 11,
                title = "Today later",
                dateEpochDay = startDate.toEpochDay(),
                createdAt = 200L
            ),
            TaskEntity(
                id = 12,
                title = "Today first",
                dateEpochDay = startDate.toEpochDay(),
                createdAt = 100L
            ),
            TaskEntity(
                id = 13,
                title = "Tomorrow later",
                dateEpochDay = startDate.plusDays(1).toEpochDay(),
                createdAt = 500L
            ),
            TaskEntity(
                id = 14,
                title = "Tomorrow first",
                dateEpochDay = startDate.plusDays(1).toEpochDay(),
                createdAt = 100L
            ),
            TaskEntity(
                id = 15,
                title = "Today same creation time",
                dateEpochDay = startDate.toEpochDay(),
                createdAt = 100L
            ),
            TaskEntity(
                id = 16,
                title = "Completed future",
                dateEpochDay = startDate.plusDays(2).toEpochDay(),
                completed = true,
                createdAt = 1L,
                completedAt = 900L
            )
        )
        tasks.forEach { database.taskDao().insert(it) }

        val planTasks = repository.observeActiveTasksFromDate(startDate.toEpochDay()).first()

        assertEquals(
            listOf(12L, 15L, 11L, 14L, 13L),
            planTasks.map { it.id }
        )
    }

    @Test
    fun synchronizingRecurringSeriesCreatesMissedCalendarOccurrences() = runBlocking {
        val repository = TaskRepository(database)
        val startDate = LocalDate.of(2026, 8, 27)
        repository.createTask("Daily", startDate.minusDays(2).toEpochDay(), RecurrenceType.DAILY, null)

        repository.synchronizeRecurrencesThrough(startDate.toEpochDay())

        val tasks = database.taskDao().getTasksForDate(startDate.toEpochDay())
        assertEquals(listOf("Daily"), tasks.map { it.title })
    }

    @Test
    fun deletingFutureSeriesSetsPersistentCutoffAndPreventsResurrection() = runBlocking {
        val repository = TaskRepository(database)
        val startDate = LocalDate.of(2026, 8, 27)
        val taskId = repository.createTask("Daily", startDate.toEpochDay(), RecurrenceType.DAILY, null)

        repository.completeTask(taskId)
        val stopFrom = startDate.plusDays(1).toEpochDay()
        val previous = repository.deleteFutureSeriesOccurrences(
            seriesId = requireNotNull(database.taskDao().getById(taskId)?.recurrenceSeriesId),
            fromEpochDay = stopFrom
        )

        assertNull(previous)
        repository.synchronizeRecurrencesThrough(startDate.plusDays(5).toEpochDay())
        assertTrue(database.taskDao().getTasksForDate(stopFrom).isEmpty())
        assertEquals(stopFrom, database.taskDao().getById(taskId)?.recurrenceStoppedFromEpochDay)
    }

    @Test
    fun undoingSeriesDeleteRestoresOnlyPreviousCutoff() = runBlocking {
        val repository = TaskRepository(database)
        val startDate = LocalDate.of(2026, 8, 27)
        val taskId = repository.createTask("Daily", startDate.toEpochDay(), RecurrenceType.DAILY, null)
        val seriesId = requireNotNull(database.taskDao().getById(taskId)?.recurrenceSeriesId)

        repository.deleteFutureSeriesOccurrences(seriesId, startDate.plusDays(3).toEpochDay())
        val previous = repository.deleteFutureSeriesOccurrences(seriesId, startDate.plusDays(2).toEpochDay())
        assertEquals(startDate.plusDays(3).toEpochDay(), previous)
        repository.restoreFutureSeriesOccurrences(seriesId, startDate.plusDays(2).toEpochDay(), previous)

        repository.synchronizeRecurrencesThrough(startDate.plusDays(4).toEpochDay())
        assertTrue(database.taskDao().getTasksForDate(startDate.plusDays(2).toEpochDay()).isNotEmpty())
        assertTrue(database.taskDao().getTasksForDate(startDate.plusDays(3).toEpochDay()).isEmpty())
    }

    @Test
    fun deletingSingleOccurrenceDoesNotStopRecurringSeries() = runBlocking {
        val repository = TaskRepository(database)
        val startDate = LocalDate.of(2026, 8, 27)
        val taskId = repository.createTask("Daily", startDate.toEpochDay(), RecurrenceType.DAILY, null)
        val seriesId = requireNotNull(database.taskDao().getById(taskId)?.recurrenceSeriesId)

        repository.deleteTask(requireNotNull(database.taskDao().getById(taskId)))
        repository.synchronizeRecurrencesThrough(startDate.plusDays(2).toEpochDay())

        assertTrue(database.taskDao().getTasksForDate(startDate.toEpochDay()).isEmpty())
        assertEquals(1, database.taskDao().getTasksForDate(startDate.plusDays(1).toEpochDay()).size)
        assertEquals(1, database.taskDao().getTasksForDate(startDate.plusDays(2).toEpochDay()).size)
        assertNull(database.taskDao().getSeriesStoppedFrom(seriesId))
    }

    @Test
    fun undoingCompletionRemovesGeneratedNextOccurrence() = runBlocking {
        val repository = TaskRepository(database)
        val startDate = LocalDate.of(2026, 8, 27)
        val taskId = repository.createTask("Daily", startDate.toEpochDay(), RecurrenceType.DAILY, null)

        repository.completeTask(taskId)
        repository.uncompleteTask(taskId)

        assertFalse(database.taskDao().getTasksForDate(startDate.plusDays(1).toEpochDay()).any { !it.deleted })
    }
}
