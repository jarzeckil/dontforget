package com.jarzeckil.dontforget.widget

import com.jarzeckil.dontforget.data.TaskEntity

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
