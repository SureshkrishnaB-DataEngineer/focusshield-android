package io.github.sureshkrishnab.focusshield.blocking

import io.github.sureshkrishnab.focusshield.models.AppCatalogRules
import io.github.sureshkrishnab.focusshield.models.FocusTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusBlockerDecisionEngineTest {

    private val secondMs = 1_000L
    private val minuteMs = 60_000L
    private val baseNow = 1_700_000_000_000L
    private val blockedSet = setOf(
        "com.instagram.android",
        "com.google.android.youtube"
    )

    private fun sampleTask(
        id: Long = 1L,
        title: String = "Finish SQL practice",
        startTimeMillis: Long = baseNow + 10 * minuteMs,
        durationMinutes: Int = 30,
        leadMinutes: Int = 15,
        isFocusEnabled: Boolean = true,
        isCompleted: Boolean = false
    ): FocusTask {
        return FocusTask(
            id = id,
            title = title,
            startTimeMillis = startTimeMillis,
            durationMinutes = durationMinutes,
            leadMinutes = leadMinutes,
            isFocusEnabled = isFocusEnabled,
            isCompleted = isCompleted
        )
    }

    @Test
    fun isTaskWindowActive_respectsWindowBoundariesAndTaskFlags() {
        val taskStart = baseNow + 15 * minuteMs
        val task = sampleTask(
            startTimeMillis = taskStart,
            durationMinutes = 30,
            leadMinutes = 15
        )
        val windowStart = baseNow
        val windowEnd = taskStart + 30 * minuteMs

        assertFalse(FocusBlockerDecisionEngine.isTaskWindowActive(task, windowStart - 1L))
        assertTrue(FocusBlockerDecisionEngine.isTaskWindowActive(task, windowStart))
        assertTrue(FocusBlockerDecisionEngine.isTaskWindowActive(task, windowEnd - 1L))
        assertFalse(FocusBlockerDecisionEngine.isTaskWindowActive(task, windowEnd))

        assertFalse(
            FocusBlockerDecisionEngine.isTaskWindowActive(
                task.copy(isCompleted = true),
                windowStart + minuteMs
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.isTaskWindowActive(
                task.copy(isFocusEnabled = false),
                windowStart + minuteMs
            )
        )
    }

    @Test
    fun findActiveFocusTaskAndIsAnyActive_selectsEarliestStartThenLowestId() {
        assertNull(FocusBlockerDecisionEngine.findActiveFocusTask(emptyList(), baseNow))
        assertFalse(FocusBlockerDecisionEngine.isAnyFocusWindowActive(emptyList(), baseNow))

        val completedEarlier = sampleTask(
            id = 1L,
            startTimeMillis = baseNow + 2 * minuteMs,
            isCompleted = true
        )
        val disabledEarlier = sampleTask(
            id = 2L,
            startTimeMillis = baseNow + 3 * minuteMs,
            isFocusEnabled = false
        )
        val laterActive = sampleTask(
            id = 3L,
            startTimeMillis = baseNow + 12 * minuteMs
        )
        val tieHigherId = sampleTask(
            id = 8L,
            startTimeMillis = baseNow + 5 * minuteMs
        )
        val tieLowerId = sampleTask(
            id = 4L,
            startTimeMillis = baseNow + 5 * minuteMs
        )
        val futureInactive = sampleTask(
            id = 5L,
            startTimeMillis = baseNow + 60 * minuteMs
        )

        val tasks = listOf(
            completedEarlier,
            disabledEarlier,
            laterActive,
            tieHigherId,
            tieLowerId,
            futureInactive
        )

        val active = FocusBlockerDecisionEngine.findActiveFocusTask(tasks, baseNow)
        assertEquals(4L, active?.id)
        assertTrue(FocusBlockerDecisionEngine.isAnyFocusWindowActive(tasks, baseNow))
    }

    @Test
    fun emergencyPauseHelpers_handleActiveExactExpiryExpiredAndNegativeDuration() {
        val pauseUntil = FocusBlockerDecisionEngine.calculateEmergencyPauseUntil(baseNow)
        assertEquals(baseNow + 5 * minuteMs, pauseUntil)

        assertEquals(
            baseNow,
            FocusBlockerDecisionEngine.calculateEmergencyPauseUntil(baseNow, pauseDurationMillis = -500L)
        )
        assertEquals(
            baseNow + 90 * secondMs,
            FocusBlockerDecisionEngine.calculateEmergencyPauseUntil(baseNow, pauseDurationMillis = 90 * secondMs)
        )

        assertTrue(FocusBlockerDecisionEngine.isEmergencyPauseActive(baseNow, pauseUntil))
        assertEquals(5 * minuteMs, FocusBlockerDecisionEngine.remainingEmergencyPauseMillis(baseNow, pauseUntil))

        assertTrue(FocusBlockerDecisionEngine.isEmergencyPauseActive(pauseUntil - 1L, pauseUntil))
        assertEquals(1L, FocusBlockerDecisionEngine.remainingEmergencyPauseMillis(pauseUntil - 1L, pauseUntil))

        assertFalse(FocusBlockerDecisionEngine.isEmergencyPauseActive(pauseUntil, pauseUntil))
        assertEquals(0L, FocusBlockerDecisionEngine.remainingEmergencyPauseMillis(pauseUntil, pauseUntil))

        assertFalse(FocusBlockerDecisionEngine.isEmergencyPauseActive(pauseUntil + secondMs, pauseUntil))
        assertEquals(0L, FocusBlockerDecisionEngine.remainingEmergencyPauseMillis(pauseUntil + secondMs, pauseUntil))
    }

    @Test
    fun isAppBlocked_enforcesBlockListTrimmingAndSystemOrOwnExclusions() {
        assertFalse(FocusBlockerDecisionEngine.isAppBlocked(null, blockedSet))
        assertFalse(FocusBlockerDecisionEngine.isAppBlocked("   ", blockedSet))
        assertFalse(FocusBlockerDecisionEngine.isAppBlocked("com.whatsapp", blockedSet))

        assertTrue(FocusBlockerDecisionEngine.isAppBlocked("com.instagram.android", blockedSet))
        assertTrue(FocusBlockerDecisionEngine.isAppBlocked("  com.instagram.android  ", blockedSet))

        val setWithExcluded = blockedSet + setOf(
            "com.android.settings",
            "com.android.dialer",
            AppCatalogRules.DEFAULT_OWN_PACKAGE,
            "${AppCatalogRules.DEFAULT_OWN_PACKAGE}.debug",
            "com.custom.own.package"
        )

        assertFalse(FocusBlockerDecisionEngine.isAppBlocked("com.android.settings", setWithExcluded))
        assertFalse(FocusBlockerDecisionEngine.isAppBlocked("com.android.dialer", setWithExcluded))
        assertFalse(FocusBlockerDecisionEngine.isAppBlocked(AppCatalogRules.DEFAULT_OWN_PACKAGE, setWithExcluded))
        assertFalse(FocusBlockerDecisionEngine.isAppBlocked("${AppCatalogRules.DEFAULT_OWN_PACKAGE}.debug", setWithExcluded))
        assertFalse(
            FocusBlockerDecisionEngine.isAppBlocked(
                packageName = "com.custom.own.package",
                blockedPackages = setWithExcluded,
                ownPackageName = "com.custom.own.package"
            )
        )
    }

    @Test
    fun isWithinCooldown_checksBoundariesClockDriftPackageMatchAndZeroCooldown() {
        val triggeredAt = baseNow
        val cooldown = FocusBlockerDecisionEngine.DEFAULT_COOLDOWN_MILLIS

        assertTrue(
            FocusBlockerDecisionEngine.isWithinCooldown(
                packageName = "com.instagram.android",
                lastTriggeredPackage = "com.instagram.android",
                lastTriggeredAtMillis = triggeredAt,
                nowMillis = triggeredAt
            )
        )
        assertTrue(
            FocusBlockerDecisionEngine.isWithinCooldown(
                packageName = "com.instagram.android",
                lastTriggeredPackage = "com.instagram.android",
                lastTriggeredAtMillis = triggeredAt,
                nowMillis = triggeredAt + cooldown - 1L
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.isWithinCooldown(
                packageName = "com.instagram.android",
                lastTriggeredPackage = "com.instagram.android",
                lastTriggeredAtMillis = triggeredAt,
                nowMillis = triggeredAt + cooldown
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.isWithinCooldown(
                packageName = "com.instagram.android",
                lastTriggeredPackage = "com.instagram.android",
                lastTriggeredAtMillis = triggeredAt,
                nowMillis = triggeredAt - 1L
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.isWithinCooldown(
                packageName = "com.google.android.youtube",
                lastTriggeredPackage = "com.instagram.android",
                lastTriggeredAtMillis = triggeredAt,
                nowMillis = triggeredAt + secondMs
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.isWithinCooldown(
                packageName = "com.instagram.android",
                lastTriggeredPackage = null,
                lastTriggeredAtMillis = triggeredAt,
                nowMillis = triggeredAt + secondMs
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.isWithinCooldown(
                packageName = "com.instagram.android",
                lastTriggeredPackage = "com.instagram.android",
                lastTriggeredAtMillis = 0L,
                nowMillis = triggeredAt + secondMs
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.isWithinCooldown(
                packageName = "com.instagram.android",
                lastTriggeredPackage = "com.instagram.android",
                lastTriggeredAtMillis = triggeredAt,
                nowMillis = triggeredAt + secondMs,
                cooldownMillis = 0L
            )
        )
    }

    @Test
    fun evaluateBlocking_returnsExpectedAllowReasonsInPriorityOrder() {
        val activeTask = sampleTask(
            id = 10L,
            startTimeMillis = baseNow + 10 * minuteMs,
            durationMinutes = 30,
            leadMinutes = 15
        )
        val inactiveTask = sampleTask(
            id = 11L,
            startTimeMillis = baseNow + 60 * minuteMs,
            durationMinutes = 30,
            leadMinutes = 15
        )
        val completedTask = activeTask.copy(isCompleted = true)

        assertEquals(
            BlockingDecision.Allow(BlockingAllowReason.NO_ACTIVE_FOCUS_WINDOW),
            FocusBlockerDecisionEngine.evaluateBlocking(
                foregroundPackage = "com.instagram.android",
                tasks = listOf(inactiveTask, completedTask),
                blockedPackages = blockedSet,
                nowMillis = baseNow
            )
        )

        assertEquals(
            BlockingDecision.Allow(BlockingAllowReason.EMERGENCY_PAUSE_ACTIVE),
            FocusBlockerDecisionEngine.evaluateBlocking(
                foregroundPackage = "com.instagram.android",
                tasks = listOf(activeTask),
                blockedPackages = blockedSet,
                nowMillis = baseNow,
                emergencyPauseUntilMillis = baseNow + 1L
            )
        )

        assertEquals(
            BlockingDecision.Allow(BlockingAllowReason.NO_FOREGROUND_APP),
            FocusBlockerDecisionEngine.evaluateBlocking(
                foregroundPackage = "  ",
                tasks = listOf(activeTask),
                blockedPackages = blockedSet,
                nowMillis = baseNow
            )
        )

        assertEquals(
            BlockingDecision.Allow(BlockingAllowReason.EXCLUDED_SYSTEM_OR_OWN_APP),
            FocusBlockerDecisionEngine.evaluateBlocking(
                foregroundPackage = "com.android.settings",
                tasks = listOf(activeTask),
                blockedPackages = blockedSet + "com.android.settings",
                nowMillis = baseNow
            )
        )

        assertEquals(
            BlockingDecision.Allow(BlockingAllowReason.APP_NOT_BLOCKED),
            FocusBlockerDecisionEngine.evaluateBlocking(
                foregroundPackage = "com.whatsapp",
                tasks = listOf(activeTask),
                blockedPackages = blockedSet,
                nowMillis = baseNow
            )
        )

        assertEquals(
            BlockingDecision.Allow(BlockingAllowReason.COOLDOWN_ACTIVE),
            FocusBlockerDecisionEngine.evaluateBlocking(
                foregroundPackage = "com.instagram.android",
                tasks = listOf(activeTask),
                blockedPackages = blockedSet,
                nowMillis = baseNow + 2_999L,
                lastTriggeredPackage = "com.instagram.android",
                lastTriggeredAtMillis = baseNow
            )
        )
    }

    @Test
    fun evaluateBlocking_blocksTrimmedAppOncePauseAndCooldownExpire() {
        val activeTask = sampleTask(
            id = 20L,
            startTimeMillis = baseNow + 10 * minuteMs,
            durationMinutes = 30,
            leadMinutes = 15
        )
        val decision = FocusBlockerDecisionEngine.evaluateBlocking(
            foregroundPackage = " com.instagram.android ",
            tasks = listOf(activeTask),
            blockedPackages = blockedSet,
            nowMillis = baseNow + 3_000L,
            emergencyPauseUntilMillis = baseNow + 3_000L,
            lastTriggeredPackage = "com.instagram.android",
            lastTriggeredAtMillis = baseNow
        )

        assertTrue(decision is BlockingDecision.Block)
        val block = decision as BlockingDecision.Block
        assertEquals(20L, block.task.id)
        assertEquals("com.instagram.android", block.blockedPackageName)
        assertEquals((40 * minuteMs) - 3_000L, block.remainingFocusMillis)
    }

    @Test
    fun calculateNextAlarm_handlesEmptyCompletedPastUpcomingAndActiveWindows() {
        val completed = sampleTask(id = 1L, startTimeMillis = baseNow + 30 * minuteMs, isCompleted = true)
        val disabled = sampleTask(id = 2L, startTimeMillis = baseNow + 30 * minuteMs, isFocusEnabled = false)
        val endedAtNow = sampleTask(id = 3L, startTimeMillis = baseNow - 30 * minuteMs, durationMinutes = 30)

        assertNull(FocusBlockerDecisionEngine.calculateNextAlarm(emptyList(), baseNow))
        assertNull(FocusBlockerDecisionEngine.calculateNextAlarmTimeMillis(emptyList(), baseNow))
        assertNull(
            FocusBlockerDecisionEngine.calculateNextAlarm(
                listOf(completed, disabled, endedAtNow),
                baseNow
            )
        )

        val upcoming = sampleTask(
            id = 4L,
            startTimeMillis = baseNow + 45 * minuteMs,
            durationMinutes = 30,
            leadMinutes = 15
        )
        val startSchedule = FocusBlockerDecisionEngine.calculateNextAlarm(listOf(upcoming), baseNow)
        assertEquals(
            NextAlarmSchedule(
                triggerAtMillis = baseNow + 30 * minuteMs,
                reason = NextAlarmReason.FOCUS_WINDOW_START,
                taskId = 4L
            ),
            startSchedule
        )
        assertEquals(
            baseNow + 30 * minuteMs,
            FocusBlockerDecisionEngine.calculateNextAlarmTimeMillis(listOf(upcoming), baseNow)
        )

        val exactStartNow = baseNow + 30 * minuteMs
        val endSchedule = FocusBlockerDecisionEngine.calculateNextAlarm(listOf(upcoming), exactStartNow)
        assertEquals(
            NextAlarmSchedule(
                triggerAtMillis = baseNow + 75 * minuteMs,
                reason = NextAlarmReason.FOCUS_WINDOW_END,
                taskId = 4L
            ),
            endSchedule
        )
    }

    @Test
    fun calculateNextAlarm_handlesEmergencyPauseEndAndSimultaneousTieBreakers() {
        val activeTask = sampleTask(
            id = 5L,
            startTimeMillis = baseNow + 10 * minuteMs,
            durationMinutes = 30,
            leadMinutes = 15
        )
        val windowEnd = baseNow + 40 * minuteMs
        val pauseEndDuringWindow = baseNow + 5 * minuteMs

        val pauseSchedule = FocusBlockerDecisionEngine.calculateNextAlarm(
            tasks = listOf(activeTask),
            nowMillis = baseNow,
            emergencyPauseUntilMillis = pauseEndDuringWindow
        )
        assertEquals(
            NextAlarmSchedule(
                triggerAtMillis = pauseEndDuringWindow,
                reason = NextAlarmReason.EMERGENCY_PAUSE_END,
                taskId = 5L
            ),
            pauseSchedule
        )

        val pauseAfterWindowEnd = windowEnd + 5 * minuteMs
        val ignoredPauseSchedule = FocusBlockerDecisionEngine.calculateNextAlarm(
            tasks = listOf(activeTask),
            nowMillis = baseNow,
            emergencyPauseUntilMillis = pauseAfterWindowEnd
        )
        assertEquals(
            NextAlarmSchedule(
                triggerAtMillis = windowEnd,
                reason = NextAlarmReason.FOCUS_WINDOW_END,
                taskId = 5L
            ),
            ignoredPauseSchedule
        )

        val startingAtSameTime = sampleTask(
            id = 9L,
            startTimeMillis = windowEnd + 15 * minuteMs,
            durationMinutes = 30,
            leadMinutes = 15
        )
        val tieBreakSchedule = FocusBlockerDecisionEngine.calculateNextAlarm(
            tasks = listOf(activeTask, startingAtSameTime),
            nowMillis = baseNow
        )
        assertEquals(
            NextAlarmSchedule(
                triggerAtMillis = windowEnd,
                reason = NextAlarmReason.FOCUS_WINDOW_START,
                taskId = 9L
            ),
            tieBreakSchedule
        )
    }
}