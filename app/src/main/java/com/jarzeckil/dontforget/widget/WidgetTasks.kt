package com.jarzeckil.dontforget.widget

import com.jarzeckil.dontforget.data.TaskEntity

/** Stay above Glance's reserved ID range and separate from positive Room task IDs. */
internal fun upcomingSectionId(day: Long?): Long =
    if (day == null) -1L else -1_000_000_000_000L + day

/** Apply the future cap after collapsing series so daily tasks cannot crowd it out. */
internal fun tasksForUpcomingWidget(
    tasks: List<TaskEntity>,
    todayEpochDay: Long,
    transientCompletedTasks: List<TaskEntity> = emptyList()
): List<TaskEntity> {
    val order = compareBy<TaskEntity> { it.dateEpochDay }.thenBy { it.createdAt }.thenBy { it.id }
    val pendingIds = transientCompletedTasks.map { it.id }.toSet()
    val candidates = tasks.filter {
        !it.completed && !it.deleted && it.id !in pendingIds &&
            (it.recurrenceStoppedFromEpochDay?.let { stop -> it.dateEpochDay < stop } ?: true)
    } + transientCompletedTasks
    val seenSeries = HashSet<String>()
    val nearestOccurrences = candidates.sortedWith(order).filter { task ->
        task.recurrenceSeriesId?.let(seenSeries::add) ?: true
    }
    val current = nearestOccurrences.filter { it.dateEpochDay <= todayEpochDay }
    // Retain feedback rows in their place until the short removal delay ends.
    val future = nearestOccurrences.filter { it.dateEpochDay > todayEpochDay }.take(10)
    return current + future
}

/** Null denotes the single Overdue section; other keys are scheduled epoch days. */
internal fun upcomingWidgetSections(
    tasks: List<TaskEntity>,
    todayEpochDay: Long
): Map<Long?, List<TaskEntity>> = tasks.groupBy {
    it.dateEpochDay.takeIf { day -> day >= todayEpochDay }
}

internal fun activeTasksForWidget(tasks: List<TaskEntity>): List<TaskEntity> =
    tasks.filterNot(TaskEntity::completed)

internal fun tasksForWidget(
    activeTasks: List<TaskEntity>,
    transientCompletedTasks: List<TaskEntity>,
    showCompleted: Boolean = false
): List<TaskEntity> {
    val visibleTasks = if (showCompleted) activeTasks else activeTasks.filterNot(TaskEntity::completed)
    val tasksById = LinkedHashMap<Long, TaskEntity>(visibleTasks.size + transientCompletedTasks.size)
    visibleTasks.forEach { task -> tasksById[task.id] = task }
    transientCompletedTasks.forEach { task ->
        if (task.id !in tasksById) tasksById[task.id] = task
    }
    return if (showCompleted) {
        tasksById.values.sortedWith(compareBy<TaskEntity> { it.completed }.thenBy { it.createdAt }.thenBy { it.id })
    } else {
        tasksById.values.sortedWith(compareBy<TaskEntity> { it.createdAt }.thenBy { it.id })
    }
}
