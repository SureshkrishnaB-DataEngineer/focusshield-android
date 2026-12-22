package io.github.sureshkrishnab.focusshield.viewmodels

import io.github.sureshkrishnab.focusshield.models.FocusBannerState
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.repositories.InMemoryTaskRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TasksViewModelTest {

    private val minuteMs = 60_000L
    private val fixedNow = 1_700_000_000_000L

    private fun createViewModel(tasks: List<FocusTask>): TasksViewModel {
        return TasksViewModel(
            repository = InMemoryTaskRepository(initialTasks = tasks),
            clock = { fixedNow }
        )
    }

    @Test
    fun initialTasks_areSplitAndSortedProperly() {
        val laterTask = FocusTask(1L, "Later task", fixedNow + 90 * minuteMs)
        val earlierTask = FocusTask(2L, "Earlier task", fixedNow + 30 * minuteMs)
        val doneTask = FocusTask(3L, "Done task", fixedNow - 60 * minuteMs, isCompleted = true)

        val vm = createViewModel(listOf(laterTask, earlierTask, doneTask))
        val state = vm.uiState.value

        assertEquals(listOf(2L, 1L), state.upcomingTasks.map { it.id })
        assertEquals(listOf(3L), state.completedTasks.map { it.id })
        assertFalse(state.isEmpty)
    }

    @Test
    fun saveTask_addsNewTaskAndClosesEditorSheet() {
        val vm = createViewModel(emptyList())
        vm.openAddSheet()
        assertTrue(vm.uiState.value.isEditorSheetOpen)

        val saved = vm.saveTask(
            title = "  Study Jetpack Compose  ",
            startTimeMillis = fixedNow + 45 * minuteMs,
            durationMinutes = 60,
            isFocusEnabled = true
        )

        assertTrue(saved)
        assertFalse(vm.uiState.value.isEditorSheetOpen)
        assertEquals(1, vm.uiState.value.upcomingTasks.size)
        assertEquals("Study Jetpack Compose", vm.uiState.value.upcomingTasks.first().title)
        assertEquals(60, vm.uiState.value.upcomingTasks.first().durationMinutes)
    }

    @Test
    fun saveTask_withBlankTitle_returnsFalseAndDoesNotAdd() {
        val vm = createViewModel(emptyList())
        vm.openAddSheet()

        val saved = vm.saveTask(
            title = "   ",
            startTimeMillis = fixedNow + 30 * minuteMs,
            durationMinutes = 30,
            isFocusEnabled = true
        )

        assertFalse(saved)
        assertTrue(vm.uiState.value.isEmpty)
        assertTrue(vm.uiState.value.isEditorSheetOpen)
    }

    @Test
    fun editTask_updatesExistingTaskInPlace() {
        val original = FocusTask(10L, "Draft report", fixedNow + 40 * minuteMs, durationMinutes = 30)
        val vm = createViewModel(listOf(original))

        vm.openEditSheet(original)
        val saved = vm.saveTask(
            title = "Finish final report",
            startTimeMillis = fixedNow + 60 * minuteMs,
            durationMinutes = 45,
            isFocusEnabled = false
        )

        assertTrue(saved)
        assertEquals(1, vm.uiState.value.upcomingTasks.size)
        val updated = vm.uiState.value.upcomingTasks.first()
        assertEquals(10L, updated.id)
        assertEquals("Finish final report", updated.title)
        assertEquals(45, updated.durationMinutes)
        assertFalse(updated.isFocusEnabled)
    }

    @Test
    fun toggleTaskCompleted_movesTaskBetweenSections() {
        val task = FocusTask(1L, "Write unit tests", fixedNow + 20 * minuteMs)
        val vm = createViewModel(listOf(task))

        vm.toggleTaskCompleted(1L)
        assertTrue(vm.uiState.value.upcomingTasks.isEmpty())
        assertEquals(1, vm.uiState.value.completedTasks.size)

        vm.toggleTaskCompleted(1L)
        assertEquals(1, vm.uiState.value.upcomingTasks.size)
        assertTrue(vm.uiState.value.completedTasks.isEmpty())
    }

    @Test
    fun deleteAndUndo_removesAndRestoresTask() {
        val task = FocusTask(5L, "Read chapter 3", fixedNow + 50 * minuteMs)
        val vm = createViewModel(listOf(task))

        vm.deleteTask(5L)
        assertTrue(vm.uiState.value.isEmpty)
        assertEquals(task, vm.uiState.value.lastDeletedTask)

        vm.undoDelete()
        assertEquals(1, vm.uiState.value.upcomingTasks.size)
        assertNull(vm.uiState.value.lastDeletedTask)
    }

    @Test
    fun bannerState_showsActiveWhenTaskIsInsideLeadWindow() {
        val activeTask = FocusTask(
            id = 1L,
            title = "Focus coding",
            startTimeMillis = fixedNow + 10 * minuteMs,
            durationMinutes = 30,
            leadMinutes = 15,
            isFocusEnabled = true
        )
        val vm = createViewModel(listOf(activeTask))

        val banner = vm.uiState.value.bannerState
        assertTrue(banner is FocusBannerState.Active)
        val active = banner as FocusBannerState.Active
        assertEquals("Focus coding", active.taskTitle)
        assertEquals(40, active.remainingMinutes)
    }

    @Test
    fun bannerState_showsUpcomingWhenTaskFocusStartsLater() {
        val upcomingTask = FocusTask(
            id = 1L,
            title = "SQL practice",
            startTimeMillis = fixedNow + 25 * minuteMs,
            durationMinutes = 30,
            leadMinutes = 15,
            isFocusEnabled = true
        )
        val vm = createViewModel(listOf(upcomingTask))

        val banner = vm.uiState.value.bannerState
        assertTrue(banner is FocusBannerState.Upcoming)
        val upcoming = banner as FocusBannerState.Upcoming
        assertEquals("SQL practice", upcoming.taskTitle)
        assertEquals(10, upcoming.startsInMinutes)
    }

    @Test
    fun bannerState_isNoneWhenFocusDisabledOrCompleted() {
        val disabledTask = FocusTask(1L, "Walk", fixedNow + 5 * minuteMs, isFocusEnabled = false)
        val completedTask = FocusTask(2L, "Quiz", fixedNow + 5 * minuteMs, isCompleted = true)
        val vm = createViewModel(listOf(disabledTask, completedTask))

        assertEquals(FocusBannerState.None, vm.uiState.value.bannerState)
    }

    @Test
    fun clearCompletedTasks_removesOnlyCompletedTasks() {
        val activeTask = FocusTask(1L, "Keep working", fixedNow + 20 * minuteMs, isCompleted = false)
        val doneA = FocusTask(2L, "Done A", fixedNow - 20 * minuteMs, isCompleted = true)
        val doneB = FocusTask(3L, "Done B", fixedNow - 10 * minuteMs, isCompleted = true)
        val vm = createViewModel(listOf(activeTask, doneA, doneB))

        val cleared = vm.clearCompletedTasks()

        assertEquals(2, cleared)
        assertEquals(1, vm.uiState.value.upcomingTasks.size)
        assertEquals(activeTask.id, vm.uiState.value.upcomingTasks.first().id)
        assertTrue(vm.uiState.value.completedTasks.isEmpty())
    }
}