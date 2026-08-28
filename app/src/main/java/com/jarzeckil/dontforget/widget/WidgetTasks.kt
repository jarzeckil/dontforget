package com.jarzeckil.dontforget.widget

import com.jarzeckil.dontforget.data.TaskEntity

internal fun activeTasksForWidget(tasks: List<TaskEntity>): List<TaskEntity> =
    tasks.filterNot(TaskEntity::completed)

internal fun tasksForWidget(
    activeTasks: List<TaskEntity>,
    transientCompletedTasks: List<TaskEntity>
): List<TaskEntity> {
    val tasksById = LinkedHashMap<Long, TaskEntity>(activeTasks.size + transientCompletedTasks.size)
    activeTasks.forEach { task -> tasksById[task.id] = task }
    transientCompletedTasks.forEach { task ->
        if (task.id !in tasksById) tasksById[task.id] = task
    }
    return tasksById.values.sortedWith(compareBy<TaskEntity> { it.createdAt }.thenBy { it.id })
}
