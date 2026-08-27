package com.jarzeckil.dontforget

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jarzeckil.dontforget.data.DontForgetDatabase
import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
}
