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
