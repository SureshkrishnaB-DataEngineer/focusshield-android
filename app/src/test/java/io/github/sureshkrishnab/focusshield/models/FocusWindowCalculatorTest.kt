package io.github.sureshkrishnab.focusshield.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusWindowCalculatorTest {

    private val minuteMs = 60_000L
    private val taskStart = 1_000_000_000L

    @Test
    fun beforeLeadWindow_isNotActive() {
        val now = taskStart - (16 * minuteMs)
        val state = FocusWindowCalculator.evaluateState(
            nowMillis = now,
            taskStartMillis = taskStart
        )
        assertEquals(FocusState.BEFORE_WINDOW, state)
        assertFalse(FocusWindowCalculator.isFocusActive(now, taskStart))
        assertEquals(0L, FocusWindowCalculator.remainingActiveMillis(now, taskStart))
    }

    @Test
    fun exactlyAtLeadStart_isActiveWithFullRemainingTime() {
        val now = taskStart - (15 * minuteMs)
        val state = FocusWindowCalculator.evaluateState(
            nowMillis = now,
            taskStartMillis = taskStart,
            durationMinutes = 30,
            leadMinutes = 15
        )
        assertEquals(FocusState.ACTIVE, state)
        assertTrue(FocusWindowCalculator.isFocusActive(now, taskStart, 30, 15))
        assertEquals(45 * minuteMs, FocusWindowCalculator.remainingActiveMillis(now, taskStart, 30, 15))
    }

    @Test
    fun duringTask_isActiveWithRemainingTaskDuration() {
        val now = taskStart + (10 * minuteMs)
        assertTrue(FocusWindowCalculator.isFocusActive(now, taskStart, durationMinutes = 30))
        assertEquals(20 * minuteMs, FocusWindowCalculator.remainingActiveMillis(now, taskStart, durationMinutes = 30))
    }

    @Test
    fun atExactEndOfTask_endsAutomatically() {
        val now = taskStart + (30 * minuteMs)
        val state = FocusWindowCalculator.evaluateState(
            nowMillis = now,
            taskStartMillis = taskStart,
            durationMinutes = 30
        )
        assertEquals(FocusState.COMPLETED, state)
        assertFalse(FocusWindowCalculator.isFocusActive(now, taskStart, durationMinutes = 30))
        assertEquals(0L, FocusWindowCalculator.remainingActiveMillis(now, taskStart, durationMinutes = 30))
    }

    @Test
    fun markedCompletedEarly_turnsFocusOffImmediately() {
        val now = taskStart + (5 * minuteMs)
        val state = FocusWindowCalculator.evaluateState(
            nowMillis = now,
            taskStartMillis = taskStart,
            isCompleted = true
        )
        assertEquals(FocusState.COMPLETED, state)
        assertFalse(FocusWindowCalculator.isFocusActive(now, taskStart, isCompleted = true))
    }

    @Test
    fun focusDisabled_neverActivates() {
        val now = taskStart + (5 * minuteMs)
        val state = FocusWindowCalculator.evaluateState(
            nowMillis = now,
            taskStartMillis = taskStart,
            isFocusEnabled = false
        )
        assertEquals(FocusState.DISABLED, state)
        assertFalse(FocusWindowCalculator.isFocusActive(now, taskStart, isFocusEnabled = false))
    }

    @Test
    fun invalidInputs_areClampedSafely() {
        val window = FocusWindowCalculator.calculateWindow(
            taskStartMillis = taskStart,
            durationMinutes = 0,
            leadMinutes = -10
        )
        assertEquals(taskStart, window.windowStartMillis)
        assertEquals(taskStart + minuteMs, window.windowEndMillis)
    }
}