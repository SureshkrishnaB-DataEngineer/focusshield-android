package io.github.sureshkrishnab.focusshield.repositories

import io.github.sureshkrishnab.focusshield.data.local.TaskDao
import io.github.sureshkrishnab.focusshield.data.local.TaskEntity
import io.github.sureshkrishnab.focusshield.data.local.toEntity
import io.github.sureshkrishnab.focusshield.data.local.toModel
import io.github.sureshkrishnab.focusshield.models.FocusTask
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RoomTaskRepository(
    private val taskDao: TaskDao,
    private val ioScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val onTasksChanged: () -> Unit = {}
) : TaskRepository {

    private val _tasks = MutableStateFlow<List<FocusTask>>(emptyList())
    override val tasks: StateFlow<List<FocusTask>> = _tasks.asStateFlow()

    init {
        ioScope.launch {
            taskDao.observeAllTasks().collect { entities ->
                _tasks.value = entities.map { it.toModel() }
            }
        }
    }

    override fun addTask(
        title: String,
        startTimeMillis: Long,
        durationMinutes: Int,
        leadMinutes: Int,
        isFocusEnabled: Boolean
    ): FocusTask {
        val entity = TaskEntity(
            title = title.trim(),
            startTimeMillis = startTimeMillis,
            durationMinutes = durationMinutes.coerceAtLeast(1),
            leadMinutes = leadMinutes.coerceAtLeast(0),
            isFocusEnabled = isFocusEnabled,
            isCompleted = false
        )
        ioScope.launch {
            taskDao.insertTask(entity)
            onTasksChanged()
        }
        return entity.toModel()
    }

    override fun updateTask(task: FocusTask) {
        val sanitized = task.copy(
            title = task.title.trim(),
            durationMinutes = task.durationMinutes.coerceAtLeast(1),
            leadMinutes = task.leadMinutes.coerceAtLeast(0)
        )
        _tasks.update { current ->
            current.map { existing ->
                if (existing.id == sanitized.id) sanitized else existing
            }
        }
        ioScope.launch {
            taskDao.updateTask(sanitized.toEntity())
            onTasksChanged()
        }
    }

    override fun toggleCompleted(taskId: Long) {
        _tasks.update { current ->
            current.map { task ->
                if (task.id == taskId) {
                    task.copy(isCompleted = !task.isCompleted)
                } else {
                    task
                }
            }
        }
        ioScope.launch {
            taskDao.toggleCompleted(taskId)
            onTasksChanged()
        }
    }

    override fun deleteTask(taskId: Long): FocusTask? {
        val removed = _tasks.value.firstOrNull { it.id == taskId } ?: return null
        _tasks.update { current -> current.filterNot { it.id == taskId } }
        ioScope.launch {
            taskDao.deleteById(taskId)
            onTasksChanged()
        }
        return removed
    }

    override fun restoreTask(task: FocusTask) {
        _tasks.update { current ->
            if (current.any { it.id == task.id }) current else current + task
        }
        ioScope.launch {
            taskDao.insertTask(task.toEntity())
            onTasksChanged()
        }
    }

    override fun clearCompletedTasks(): Int {
        val removedCount = _tasks.value.count { it.isCompleted }
        if (removedCount == 0) return 0
        _tasks.update { current -> current.filterNot { it.isCompleted } }
        ioScope.launch {
            taskDao.deleteCompletedTasks()
            onTasksChanged()
        }
        return removedCount
    }
}