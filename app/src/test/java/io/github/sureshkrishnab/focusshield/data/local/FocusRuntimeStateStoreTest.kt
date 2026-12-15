package io.github.sureshkrishnab.focusshield.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusRuntimeStateStoreTest {

    private val minuteMs = 60_000L

    @Test
    fun emergencyPause_tracksActiveRemainingAndExpiry() {
        val store = InMemoryFocusRuntimeStateStore()
        val now = 1_700_000_000_000L

        assertFalse(store.isEmergencyPauseActive(now))
        assertEquals(0L, store.remainingEmergencyPauseMillis(now))

        store.setEmergencyPauseUntilMillis(now + 5 * minuteMs)
        assertTrue(store.isEmergencyPauseActive(now))
        assertEquals(5 * minuteMs, store.remainingEmergencyPauseMillis(now))
        assertEquals(2 * minuteMs, store.remainingEmergencyPauseMillis(now + 3 * minuteMs))

        assertFalse(store.isEmergencyPauseActive(now + 5 * minuteMs))
        assertEquals(0L, store.remainingEmergencyPauseMillis(now + 6 * minuteMs))

        store.clearEmergencyPause()
        assertEquals(0L, store.getEmergencyPauseUntilMillis())
    }

    @Test
    fun emergencyPause_clampsNegativeValuesToZero() {
        val store = InMemoryFocusRuntimeStateStore()
        store.setEmergencyPauseUntilMillis(-100L)
        assertEquals(0L, store.getEmergencyPauseUntilMillis())
    }

    @Test
    fun blockedTodayCount_incrementsSameDayResetsNextDayAndSupportsManualReset() {
        var currentDay = 20261215L
        val store = InMemoryFocusRuntimeStateStore(dayKeyProvider = { currentDay })

        assertEquals(0, store.getBlockedTodayCount(0L))
        assertEquals(1, store.recordBlockedAttempt(0L))
        assertEquals(2, store.recordBlockedAttempt(0L))
        assertEquals(2, store.getBlockedTodayCount(0L))

        currentDay = 20261216L
        assertEquals(0, store.getBlockedTodayCount(0L))
        assertEquals(1, store.recordBlockedAttempt(0L))
        assertEquals(1, store.getBlockedTodayCount(0L))

        store.resetBlockedTodayCount(0L)
        assertEquals(0, store.getBlockedTodayCount(0L))
    }
}