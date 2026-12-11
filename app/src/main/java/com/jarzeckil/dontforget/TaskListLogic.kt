package com.jarzeckil.dontforget

import com.jarzeckil.dontforget.data.TaskEntity

/** Returns today's occurrences, including completed ones, in their DAO order. */
internal fun tasksForToday(tasks: List<TaskEntity>, todayEpochDay: Long): List<TaskEntity> =
    tasks.filter { it.dateEpochDay == todayEpochDay }

/** Groups unfinished overdue occurrences by their original due date. */
internal fun overdueTasksByDate(
    tasks: List<TaskEntity>,
    todayEpochDay: Long
): Map<Long, List<TaskEntity>> =
    tasks.asSequence()
        .filter { it.dateEpochDay < todayEpochDay && !it.completed }
        .groupBy { it.dateEpochDay }
        .toSortedMap()

internal enum class TaskSectionKind { OVERDUE, TODAY, UPCOMING }

/** One labelled block of the single task list, keyed by its scheduled epoch day. */
internal data class TaskSection(
    val kind: TaskSectionKind,
    val epochDay: Long,
    val tasks: List<TaskEntity>
)

/**
 * Builds the app's single list: overdue dates, today (with its completed
 * occurrences), then each later date with active tasks only.
 */
internal fun taskListSections(
    todayWithOverdue: List<TaskEntity>,
    activeFromToday: List<TaskEntity>,
    todayEpochDay: Long
): List<TaskSection> {
    val todayAndOverdue = todayWithOverdue.distinctBy { it.id }
    val overdue = overdueTasksByDate(todayAndOverdue, todayEpochDay).map { (day, tasks) ->
        TaskSection(TaskSectionKind.OVERDUE, day, tasks)
    }
    val today = tasksForToday(todayAndOverdue, todayEpochDay)
        .takeIf { it.isNotEmpty() }
        ?.let { listOf(TaskSection(TaskSectionKind.TODAY, todayEpochDay, it)) }
        .orEmpty()
    val upcoming = activeFromToday.asSequence()
        .filter { it.dateEpochDay > todayEpochDay && !it.completed }
        .distinctBy { it.id }
        .groupBy { it.dateEpochDay }
        .toSortedMap()
        .map { (day, tasks) -> TaskSection(TaskSectionKind.UPCOMING, day, tasks) }
    return overdue + today + upcoming
}
