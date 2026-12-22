package io.github.sureshkrishnab.focusshield.repositories

import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.models.FocusWindowCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface TaskRepository {
    val tasks: StateFlow<List<FocusTask>>

    fun addTask(
        title: String,
        startTimeMillis: Long,
        durationMinutes: Int,
        leadMinutes: Int = FocusWindowCalculator.DEFAULT_LEAD_MINUTES,
        isFocusEnabled: Boolean = true
    ): FocusTask

    fun updateTask(task: FocusTask)

    fun toggleCompleted(taskId: Long)

    fun deleteTask(taskId: Long): FocusTask?

    fun restoreTask(task: FocusTask)

    fun clearCompletedTasks(): Int = 0
}

class InMemoryTaskRepository(
    initialTasks: List<FocusTask> = defaultSampleTasks()
) : TaskRepository {

    private var nextId: Long = (initialTasks.maxOfOrNull { it.id } ?: 0L) + 1L

    private val _tasks = MutableStateFlow(initialTasks)
    override val tasks: StateFlow<List<FocusTask>> = _tasks.asStateFlow()

    override fun addTask(
        title: String,
        startTimeMillis: Long,
        durationMinutes: Int,
        leadMinutes: Int,
        isFocusEnabled: Boolean
    ): FocusTask {
        val newTask = FocusTask(
            id = nextId++,
            title = title.trim(),
            startTimeMillis = startTimeMillis,
            durationMinutes = durationMinutes.coerceAtLeast(1),
            leadMinutes = leadMinutes.coerceAtLeast(0),
            isFocusEnabled = isFocusEnabled,
            isCompleted = false
        )
        _tasks.update { current -> current + newTask }
        return newTask
    }

    override fun updateTask(task: FocusTask) {
        _tasks.update { current ->
            current.map { existing ->
                if (existing.id == task.id) {
                    task.copy(
                        title = task.title.trim(),
                        durationMinutes = task.durationMinutes.coerceAtLeast(1),
                        leadMinutes = task.leadMinutes.coerceAtLeast(0)
                    )
                } else {
                    existing
                }
            }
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
    }

    override fun deleteTask(taskId: Long): FocusTask? {
        val removed = _tasks.value.firstOrNull { it.id == taskId } ?: return null
        _tasks.update { current -> current.filterNot { it.id == taskId } }
        return removed
    }

    override fun restoreTask(task: FocusTask) {
        _tasks.update { current ->
            if (current.any { it.id == task.id }) current else current + task
        }
    }

    override fun clearCompletedTasks(): Int {
        val removedCount = _tasks.value.count { it.isCompleted }
        if (removedCount == 0) return 0
        _tasks.update { current -> current.filterNot { it.isCompleted } }
        return removedCount
    }

    companion object {
        private const val MINUTE_MS = 60_000L

        fun defaultSampleTasks(nowMillis: Long = System.currentTimeMillis()): List<FocusTask> {
            return listOf(
                FocusTask(
                    id = 1L,
                    title = "Finish SQL practice",
                    startTimeMillis = nowMillis + (25 * MINUTE_MS),
                    durationMinutes = 45,
                    leadMinutes = FocusWindowCalculator.DEFAULT_LEAD_MINUTES,
                    isFocusEnabled = true,
                    isCompleted = false
                ),
                FocusTask(
                    id = 2L,
                    title = "Review daily project notes",
                    startTimeMillis = nowMillis + (120 * MINUTE_MS),
                    durationMinutes = 30,
                    leadMinutes = FocusWindowCalculator.DEFAULT_LEAD_MINUTES,
                    isFocusEnabled = true,
                    isCompleted = false
                ),
                FocusTask(
                    id = 3L,
                    title = "Morning plan checklist",
                    startTimeMillis = nowMillis - (180 * MINUTE_MS),
                    durationMinutes = 15,
                    leadMinutes = FocusWindowCalculator.DEFAULT_LEAD_MINUTES,
                    isFocusEnabled = false,
                    isCompleted = true
                )
            )
        }
    }
}