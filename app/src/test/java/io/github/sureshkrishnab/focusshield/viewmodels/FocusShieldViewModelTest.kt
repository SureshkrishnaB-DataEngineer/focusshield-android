package io.github.sureshkrishnab.focusshield.viewmodels

import io.github.sureshkrishnab.focusshield.models.AppCategory
import io.github.sureshkrishnab.focusshield.models.FocusApp
import io.github.sureshkrishnab.focusshield.models.FocusShieldFormatter
import io.github.sureshkrishnab.focusshield.models.FocusShieldPhase
import io.github.sureshkrishnab.focusshield.models.FocusShieldSession
import io.github.sureshkrishnab.focusshield.models.FocusTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusShieldViewModelTest {

    private val minuteMs = 60_000L
    private val secondMs = 1_000L

    private fun sampleSession(
        taskId: Long? = 42L,
        initialFocusMillis: Long = 10 * minuteMs,
        isPreviewMode: Boolean = false
    ): FocusShieldSession {
        return FocusShieldSession(
            taskId = taskId,
            taskTitle = "Finish SQL practice",
            blockedAppPackage = "com.instagram.android",
            blockedAppName = "Instagram",
            blockedAppCategory = AppCategory.SOCIAL,
            initialFocusMillis = initialFocusMillis,
            isPreviewMode = isPreviewMode
        )
    }

    @Test
    fun formatCountdown_formatsMinutesAndHoursWithLeadingZeros() {
        assertEquals("00:00", FocusShieldFormatter.formatCountdown(0L))
        assertEquals("00:01", FocusShieldFormatter.formatCountdown(500L))
        assertEquals("01:05", FocusShieldFormatter.formatCountdown(65 * secondMs))
        assertEquals("1:01:01", FocusShieldFormatter.formatCountdown(3_661 * secondMs))
    }

    @Test
    fun openShieldAndTick_countsDownAndCompletesAtZero() {
        val vm = FocusShieldViewModel()
        vm.openShield(sampleSession(initialFocusMillis = 2 * secondMs))

        assertTrue(vm.uiState.value.isVisible)
        assertEquals(FocusShieldPhase.ACTIVE, vm.uiState.value.phase)
        assertEquals(2 * secondMs, vm.uiState.value.remainingFocusMillis)

        vm.tickSecond()
        assertEquals(FocusShieldPhase.ACTIVE, vm.uiState.value.phase)
        assertEquals(1 * secondMs, vm.uiState.value.remainingFocusMillis)

        vm.tickSecond()
        assertEquals(FocusShieldPhase.COMPLETED, vm.uiState.value.phase)
        assertEquals(0L, vm.uiState.value.remainingFocusMillis)
    }

    @Test
    fun holdUnlock_updatesProgressResetsOnCancelAndPausesAtFullDuration() {
        val vm = FocusShieldViewModel(
            holdDurationMillis = 10 * secondMs,
            pauseDurationMillis = 5 * minuteMs
        )
        vm.openShield(sampleSession(initialFocusMillis = 20 * minuteMs))

        vm.updateHoldElapsed(4 * secondMs)
        assertTrue(vm.uiState.value.isHoldingUnlock)
        assertEquals(0.4f, vm.uiState.value.holdProgress, 0.001f)
        assertEquals(6, vm.uiState.value.holdRemainingSeconds)

        vm.cancelHold()
        assertFalse(vm.uiState.value.isHoldingUnlock)
        assertEquals(0f, vm.uiState.value.holdProgress, 0.001f)
        assertEquals(10, vm.uiState.value.holdRemainingSeconds)

        vm.updateHoldElapsed(10 * secondMs)
        assertEquals(FocusShieldPhase.PAUSED, vm.uiState.value.phase)
        assertFalse(vm.uiState.value.isHoldingUnlock)
        assertEquals(5 * minuteMs, vm.uiState.value.remainingPauseMillis)
    }

    @Test
    fun pausedShield_autoResumesFocusWhenPauseTimerFinishes() {
        val vm = FocusShieldViewModel(
            holdDurationMillis = 10 * secondMs,
            pauseDurationMillis = 2 * secondMs
        )
        vm.openShield(sampleSession(initialFocusMillis = 10 * secondMs))
        vm.activateEmergencyPause()

        assertEquals(FocusShieldPhase.PAUSED, vm.uiState.value.phase)
        assertEquals(2 * secondMs, vm.uiState.value.remainingPauseMillis)

        vm.tickSecond()
        assertEquals(FocusShieldPhase.PAUSED, vm.uiState.value.phase)
        assertEquals(1 * secondMs, vm.uiState.value.remainingPauseMillis)
        assertEquals(9 * secondMs, vm.uiState.value.remainingFocusMillis)

        vm.tickSecond()
        assertEquals(FocusShieldPhase.ACTIVE, vm.uiState.value.phase)
        assertEquals(0L, vm.uiState.value.remainingPauseMillis)
        assertEquals(8 * secondMs, vm.uiState.value.remainingFocusMillis)
    }

    @Test
    fun resumeFocusEarly_returnsImmediatelyToActivePhase() {
        val vm = FocusShieldViewModel()
        vm.openShield(sampleSession(initialFocusMillis = 15 * minuteMs))
        vm.activateEmergencyPause()
        assertEquals(FocusShieldPhase.PAUSED, vm.uiState.value.phase)

        vm.resumeFocusEarly()
        assertEquals(FocusShieldPhase.ACTIVE, vm.uiState.value.phase)
        assertEquals(0L, vm.uiState.value.remainingPauseMillis)
    }

    @Test
    fun markTaskDone_returnsTaskIdForRealSessionAndNullForPreview() {
        val vm = FocusShieldViewModel()

        vm.openPreview()
        assertNull(vm.markTaskDone())
        assertEquals(FocusShieldPhase.COMPLETED, vm.uiState.value.phase)

        vm.openShield(sampleSession(taskId = 99L, isPreviewMode = false))
        assertEquals(99L, vm.markTaskDone())
        assertEquals(FocusShieldPhase.COMPLETED, vm.uiState.value.phase)
    }

    @Test
    fun openForActiveTask_calculatesRemainingActiveWindow() {
        val fixedNow = 1_700_000_000_000L
        val activeTask = FocusTask(
            id = 7L,
            title = "Deep work: DataStage job",
            startTimeMillis = fixedNow + 5 * minuteMs,
            durationMinutes = 30,
            leadMinutes = 15,
            isFocusEnabled = true
        )
        val youtube = FocusApp(
            packageName = "com.google.android.youtube",
            displayName = "YouTube",
            category = AppCategory.VIDEO,
            isPopular = true,
            isBlocked = true
        )

        val vm = FocusShieldViewModel()
        vm.openForActiveTask(
            task = activeTask,
            nowMillis = fixedNow,
            sampleBlockedApp = youtube
        )

        val state = vm.uiState.value
        assertEquals(FocusShieldPhase.ACTIVE, state.phase)
        assertEquals(35 * minuteMs, state.remainingFocusMillis)
        assertEquals("YouTube", state.session?.blockedAppName)
        assertFalse(state.session?.isPreviewMode ?: true)

        vm.closeShield()
        assertFalse(vm.uiState.value.isVisible)
    }
}