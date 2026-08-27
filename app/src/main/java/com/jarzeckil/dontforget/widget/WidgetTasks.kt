package com.jarzeckil.dontforget.widget

import com.jarzeckil.dontforget.data.TaskEntity

internal const val MAX_VISIBLE_TASKS = 3

internal fun activeTasksForWidget(tasks: List<TaskEntity>): List<TaskEntity> =
    tasks.filterNot(TaskEntity::completed)

internal fun visibleTasksForWidget(tasks: List<TaskEntity>): List<TaskEntity> =
    tasks.take(MAX_VISIBLE_TASKS)
