package io.github.sureshkrishnab.focusshield.viewmodels

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.github.sureshkrishnab.focusshield.models.FocusBannerState
import io.github.sureshkrishnab.focusshield.models.FocusState
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.models.FocusWindowCalculator
import io.github.sureshkrishnab.focusshield.repositories.InMemoryTaskRepository
import io.github.sureshkrishnab.focusshield.repositories.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TasksLoadState {
    data object Loading : TasksLoadState
    data object Ready : TasksLoadState
    data class Error(@StringRes val messageResId: Int) : TasksLoadState
}

data class TasksUiState(
    val loadState: TasksLoadState = TasksLoadState.Ready,
    val upcomingTasks: List<FocusTask> = emptyList(),
    val completedTasks: List<FocusTask> = emptyList(),
    val bannerState: FocusBannerState = FocusBannerState.None,
    val isOfflineMode: Boolean = true,
    val isEditorSheetOpen: Boolean = false,
    val editingTask: FocusTask? = null,
    val lastDeletedTask: FocusTask? = null,
    val nowMillis: Long = 0L
) {
    val isEmpty: Boolean
        get() = upcomingTasks.isEmpty() && completedTasks.isEmpty()
}

class TasksViewModel(
    private val repository: TaskRepository,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    constructor() : this(
        repository = InMemoryTaskRepository(),
        clock = { System.currentTimeMillis() }
    )

    private val observationScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<TasksUiState> = _uiState.asStateFlow()

    init {
        observationScope.launch {
            repository.tasks.collect {
                syncFromRepository()
            }
        }
    }

    override fun onCleared() {
        observationScope.cancel()
        super.onCleared()
    }

    fun openAddSheet() {
        _uiState.update {
            it.copy(
                isEditorSheetOpen = true,
                editingTask = null,
                nowMillis = clock()
            )
        }
    }

    fun openEditSheet(task: FocusTask) {
        _uiState.update {
            it.copy(
                isEditorSheetOpen = true,
                editingTask = task,
                nowMillis = clock()
            )
        }
    }

    fun closeEditorSheet() {
        _uiState.update {
            it.copy(
                isEditorSheetOpen = false,
                editingTask = null
            )
        }
    }

    fun saveTask(
        title: String,
        startTimeMillis: Long,
        durationMinutes: Int,
        isFocusEnabled: Boolean,
        leadMinutes: Int = FocusWindowCalculator.DEFAULT_LEAD_MINUTES
    ): Boolean {
        val cleanedTitle = title.trim()
        if (cleanedTitle.isEmpty()) return false

        val currentEditing = _uiState.value.editingTask
        if (currentEditing == null) {
            repository.addTask(
                title = cleanedTitle,
                startTimeMillis = startTimeMillis,
                durationMinutes = durationMinutes,
                leadMinutes = leadMinutes,
                isFocusEnabled = isFocusEnabled
            )
        } else {
            repository.updateTask(
                currentEditing.copy(
                    title = cleanedTitle,
                    startTimeMillis = startTimeMillis,
                    durationMinutes = durationMinutes,
                    isFocusEnabled = isFocusEnabled
                )
            )
        }

        syncFromRepository(closeSheet = true)
        return true
    }

    fun toggleTaskCompleted(taskId: Long) {
        repository.toggleCompleted(taskId)
        syncFromRepository()
    }

    fun deleteTask(taskId: Long) {
        val deleted = repository.deleteTask(taskId) ?: return
        syncFromRepository(lastDeleted = deleted)
    }

    fun undoDelete() {
        val taskToRestore = _uiState.value.lastDeletedTask ?: return
        repository.restoreTask(taskToRestore)
        syncFromRepository(clearDeleted = true)
    }

    fun clearLastDeleted() {
        _uiState.update { it.copy(lastDeletedTask = null) }
    }

    fun clearCompletedTasks(): Int {
        val count = repository.clearCompletedTasks()
        if (count > 0) {
            syncFromRepository()
        }
        return count
    }

    fun refreshClock() {
        syncFromRepository()
    }

    fun retryLoad() {
        syncFromRepository(forceReady = true)
    }

    private fun syncFromRepository(
        closeSheet: Boolean = false,
        lastDeleted: FocusTask? = null,
        clearDeleted: Boolean = false,
        forceReady: Boolean = false
    ) {
        _uiState.update { previous ->
            val refreshed = buildUiState()
            refreshed.copy(
                loadState = if (forceReady) TasksLoadState.Ready else previous.loadState,
                isEditorSheetOpen = if (closeSheet) false else previous.isEditorSheetOpen,
                editingTask = if (closeSheet) null else previous.editingTask,
                lastDeletedTask = when {
                    clearDeleted -> null
                    lastDeleted != null -> lastDeleted
                    else -> previous.lastDeletedTask
                }
            )
        }
    }

    private fun buildUiState(): TasksUiState {
        val now = clock()
        val allTasks = repository.tasks.value
        val upcoming = allTasks
            .filterNot { it.isCompleted }
            .sortedBy { it.startTimeMillis }
        val completed = allTasks
            .filter { it.isCompleted }
            .sortedByDescending { it.startTimeMillis }

        return TasksUiState(
            loadState = TasksLoadState.Ready,
            upcomingTasks = upcoming,
            completedTasks = completed,
            bannerState = computeBannerState(allTasks, now),
            isOfflineMode = true,
            nowMillis = now
        )
    }

    companion object {
        private const val MINUTE_MS = 60_000L

        fun factory(
            repository: TaskRepository,
            clock: () -> Long = { System.currentTimeMillis() }
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TasksViewModel(
                        repository = repository,
                        clock = clock
                    ) as T
                }
            }
        }

        fun computeBannerState(
            tasks: List<FocusTask>,
            nowMillis: Long
        ): FocusBannerState {
            val sortedActiveCandidates = tasks
                .filter { !it.isCompleted && it.isFocusEnabled }
                .sortedBy { it.startTimeMillis }

            val activeTask = sortedActiveCandidates.firstOrNull {
                it.focusStateAt(nowMillis) == FocusState.ACTIVE
            }
            if (activeTask != null) {
                val remainingMs = activeTask.remainingActiveMillisAt(nowMillis)
                val remainingMinutes = ((remainingMs + MINUTE_MS - 1L) / MINUTE_MS)
                    .toInt()
                    .coerceAtLeast(1)
                return FocusBannerState.Active(
                    taskTitle = activeTask.title,
                    remainingMinutes = remainingMinutes
                )
            }

            val nextUpcomingTask = sortedActiveCandidates.firstOrNull {
                it.focusStateAt(nowMillis) == FocusState.BEFORE_WINDOW
            }
            if (nextUpcomingTask != null) {
                val window = FocusWindowCalculator.calculateWindow(
                    taskStartMillis = nextUpcomingTask.startTimeMillis,
                    durationMinutes = nextUpcomingTask.durationMinutes,
                    leadMinutes = nextUpcomingTask.leadMinutes
                )
                val startsInMs = (window.windowStartMillis - nowMillis).coerceAtLeast(0L)
                val startsInMinutes = ((startsInMs + MINUTE_MS - 1L) / MINUTE_MS)
                    .toInt()
                    .coerceAtLeast(1)
                return FocusBannerState.Upcoming(
                    taskTitle = nextUpcomingTask.title,
                    startsInMinutes = startsInMinutes
                )
            }

            return FocusBannerState.None
        }
    }
}