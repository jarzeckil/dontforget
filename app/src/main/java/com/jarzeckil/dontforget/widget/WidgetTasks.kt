package com.jarzeckil.dontforget.widget

import com.jarzeckil.dontforget.data.TaskEntity

internal fun activeTasksForWidget(tasks: List<TaskEntity>): List<TaskEntity> =
    tasks.filterNot(TaskEntity::completed)
