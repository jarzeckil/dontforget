package com.jarzeckil.dontforget.widget

import com.jarzeckil.dontforget.data.TaskEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val COMPLETION_FEEDBACK_MILLIS = 400L

internal object WidgetTransientCompletion {
    private data class Pending(val task: TaskEntity, val token: Any)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private val pendingById = LinkedHashMap<Long, Pending>()
    private val _tasks = MutableStateFlow<List<TaskEntity>>(emptyList())
    val tasks: StateFlow<List<TaskEntity>> = _tasks.asStateFlow()

    fun show(task: TaskEntity): Boolean {
        val pending = Pending(task.copy(completed = true), Any())
        synchronized(lock) {
            if (pendingById.containsKey(task.id)) return false
            pendingById[task.id] = pending
            publishLocked()
        }
        return true
    }

    fun scheduleRemoval(taskId: Long, onRemoved: suspend () -> Unit) {
        val pending = synchronized(lock) { pendingById[taskId] } ?: return
        scope.launch {
            delay(COMPLETION_FEEDBACK_MILLIS)
            val removed = synchronized(lock) {
                if (pendingById[taskId]?.token == pending.token) {
                    pendingById.remove(taskId)
                    publishLocked()
                    true
                } else {
                    false
                }
            }
            if (removed) onRemoved()
        }
    }

    private fun publishLocked() {
        _tasks.value = pendingById.values.map { it.task }
    }
}
