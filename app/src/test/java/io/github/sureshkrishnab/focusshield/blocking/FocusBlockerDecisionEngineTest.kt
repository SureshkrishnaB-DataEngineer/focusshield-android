package io.github.sureshkrishnab.focusshield.blocking

import io.github.sureshkrishnab.focusshield.models.AppCatalogRules
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusBlockerDecisionEngineTest {

    private val minuteMs = 60_000L
    private val baseNow = 1_700_000_000_000L
    private val readyPermissions = BlockingPermissionsState(
        hasUsageAccess = true,
        hasOverlayPermission = true,
        hasNotificationPermission = true
    )

    private fun activeTask(
        id: Long = 1L,
        title: String = "SQL Practice",
        startOffsetMinutes: Long = 10L,
        durationMinutes: Int = 30,
        leadMinutes: Int = 15,
        isFocusEnabled: Boolean = true,
        isCompleted: Boolean = false
    ): FocusTask {
        return FocusTask(
            id = id,
            title = title,
            startTimeMillis = baseNow + (startOffsetMinutes * minuteMs),
            durationMinutes = durationMinutes,
            leadMinutes = leadMinutes,
            isFocusEnabled = isFocusEnabled,
            isCompleted = isCompleted
        )
    }

    @Test
    fun shouldBlockApp_blocksListedAppDuringActiveWindow() {
        val task = activeTask()
        val decision = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.instagram.android",
            tasks = listOf(task),
            blockedPackages = setOf("com.instagram.android"),
            nowMillis = baseNow,
            permissionsState = readyPermissions
        )

        assertTrue(decision is BlockingDecision.Block)
        val block = decision as BlockingDecision.Block
        assertEquals(task.id, block.task.id)
        assertEquals("com.instagram.android", block.blockedPackageName)
        assertEquals(40 * minuteMs, block.remainingFocusMillis)
    }

    @Test
    fun shouldBlockApp_allowsWhenNoActiveTask() {
        val futureTask = activeTask(startOffsetMinutes = 60L, leadMinutes = 15)
        val completedTask = activeTask(id = 2L, isCompleted = true)
        val disabledTask = activeTask(id = 3L, isFocusEnabled = false)

        val decision = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.instagram.android",
            tasks = listOf(futureTask, completedTask, disabledTask),
            blockedPackages = setOf("com.instagram.android"),
            nowMillis = baseNow,
            permissionsState = readyPermissions
        )

        assertEquals(BlockingDecision.Allow(BlockingAllowReason.NO_ACTIVE_TASK), decision)
    }

    @Test
    fun shouldBlockApp_allowsWhenPermissionsMissing() {
        val decision = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.instagram.android",
            tasks = listOf(activeTask()),
            blockedPackages = setOf("com.instagram.android"),
            nowMillis = baseNow,
            permissionsState = BlockingPermissionsState(hasUsageAccess = true, hasOverlayPermission = false)
        )

        assertEquals(BlockingDecision.Allow(BlockingAllowReason.MISSING_PERMISSIONS), decision)
    }

    @Test
    fun shouldBlockApp_allowsDuringEmergencyPauseAndBlocksAfterExpiry() {
        val task = activeTask()
        val paused = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.instagram.android",
            tasks = listOf(task),
            blockedPackages = setOf("com.instagram.android"),
            nowMillis = baseNow,
            permissionsState = readyPermissions,
            emergencyPauseUntilMillis = baseNow + (5 * minuteMs)
        )
        assertEquals(BlockingDecision.Allow(BlockingAllowReason.EMERGENCY_PAUSED), paused)

        val resumed = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.instagram.android",
            tasks = listOf(task),
            blockedPackages = setOf("com.instagram.android"),
            nowMillis = baseNow + (5 * minuteMs),
            permissionsState = readyPermissions,
            emergencyPauseUntilMillis = baseNow + (5 * minuteMs)
        )
        assertTrue(resumed is BlockingDecision.Block)
    }

    @Test
    fun shouldBlockApp_allowsExcludedAndOwnPackagesEvenIfInBlockedSet() {
        val task = activeTask()
        val blocked = setOf(
            "com.android.settings",
            AppCatalogRules.DEFAULT_OWN_PACKAGE,
            "${AppCatalogRules.DEFAULT_OWN_PACKAGE}.debug",
            "com.google.android.dialer"
        )

        for (pkg in blocked) {
            val decision = FocusBlockerDecisionEngine.shouldBlockApp(
                foregroundPackage = pkg,
                tasks = listOf(task),
                blockedPackages = blocked,
                nowMillis = baseNow,
                permissionsState = readyPermissions,
                ownPackageName = "${AppCatalogRules.DEFAULT_OWN_PACKAGE}.debug"
            )
            assertEquals(BlockingDecision.Allow(BlockingAllowReason.EXCLUDED_APP), decision)
        }
    }

    @Test
    fun shouldBlockApp_allowsUnblockedAndBlankPackages() {
        val task = activeTask()
        assertEquals(
            BlockingDecision.Allow(BlockingAllowReason.NO_FOREGROUND_APP),
            FocusBlockerDecisionEngine.shouldBlockApp(
                foregroundPackage = "   ",
                tasks = listOf(task),
                blockedPackages = setOf("com.instagram.android"),
                nowMillis = baseNow,
                permissionsState = readyPermissions
            )
        )
        assertEquals(
            BlockingDecision.Allow(BlockingAllowReason.NOT_BLOCKED),
            FocusBlockerDecisionEngine.shouldBlockApp(
                foregroundPackage = "com.google.android.apps.docs",
                tasks = listOf(task),
                blockedPackages = setOf("com.instagram.android"),
                nowMillis = baseNow,
                permissionsState = readyPermissions
            )
        )
    }

    @Test
    fun shouldBlockApp_honorsCooldownWindowForSamePackageOnly() {
        val task = activeTask()
        val cooldown = FocusBlockerDecisionEngine.DEFAULT_COOLDOWN_MILLIS

        val withinCooldown = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.instagram.android",
            tasks = listOf(task),
            blockedPackages = setOf("com.instagram.android", "com.google.android.youtube"),
            nowMillis = baseNow + cooldown - 1L,
            permissionsState = readyPermissions,
            lastTriggeredPackage = "com.instagram.android",
            lastTriggeredAtMillis = baseNow
        )
        assertEquals(BlockingDecision.Allow(BlockingAllowReason.COOLDOWN_ACTIVE), withinCooldown)

        val differentApp = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.google.android.youtube",
            tasks = listOf(task),
            blockedPackages = setOf("com.instagram.android", "com.google.android.youtube"),
            nowMillis = baseNow + 500L,
            permissionsState = readyPermissions,
            lastTriggeredPackage = "com.instagram.android",
            lastTriggeredAtMillis = baseNow
        )
        assertTrue(differentApp is BlockingDecision.Block)

        val afterCooldown = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.instagram.android",
            tasks = listOf(task),
            blockedPackages = setOf("com.instagram.android"),
            nowMillis = baseNow + cooldown,
            permissionsState = readyPermissions,
            lastTriggeredPackage = "com.instagram.android",
            lastTriggeredAtMillis = baseNow
        )
        assertTrue(afterCooldown is BlockingDecision.Block)
    }

    @Test
    fun shouldMonitor_returnsFalseWhenEmptyBlockedListOrPausedOrMissingPermissions() {
        val task = activeTask()
        assertTrue(
            FocusBlockerDecisionEngine.shouldMonitor(
                tasks = listOf(task),
                nowMillis = baseNow,
                permissionsState = readyPermissions,
                blockedPackages = setOf("com.instagram.android")
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.shouldMonitor(
                tasks = listOf(task),
                nowMillis = baseNow,
                permissionsState = readyPermissions,
                blockedPackages = emptySet()
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.shouldMonitor(
                tasks = listOf(task),
                nowMillis = baseNow,
                permissionsState = BlockingPermissionsState(false, true),
                blockedPackages = setOf("com.instagram.android")
            )
        )
        assertFalse(
            FocusBlockerDecisionEngine.shouldMonitor(
                tasks = listOf(task),
                nowMillis = baseNow,
                permissionsState = readyPermissions,
                blockedPackages = setOf("com.instagram.android"),
                emergencyPauseUntilMillis = baseNow + minuteMs
            )
        )
    }

    @Test
    fun calculateNextAlarm_prioritizesStartEndAndEmergencyPauseEnd() {
        val futureTask = activeTask(id = 10L, startOffsetMinutes = 60L, leadMinutes = 15)
        val startAlarm = FocusBlockerDecisionEngine.calculateNextAlarm(
            tasks = listOf(futureTask),
            nowMillis = baseNow
        )
        assertEquals(
            NextAlarmSchedule(
                triggerAtMillis = baseNow + 45 * minuteMs,
                reason = AlarmReason.FOCUS_WINDOW_START,
                taskId = 10L
            ),
            startAlarm
        )

        val currentTask = activeTask(id = 20L, startOffsetMinutes = 0L, durationMinutes = 30, leadMinutes = 15)
        val pauseEnd = baseNow + 5 * minuteMs
        val pauseAlarm = FocusBlockerDecisionEngine.calculateNextAlarm(
            tasks = listOf(currentTask),
            nowMillis = baseNow,
            emergencyPauseUntilMillis = pauseEnd
        )
        assertEquals(
            NextAlarmSchedule(
                triggerAtMillis = pauseEnd,
                reason = AlarmReason.EMERGENCY_PAUSE_END,
                taskId = 20L
            ),
            pauseAlarm
        )

        val endAlarm = FocusBlockerDecisionEngine.calculateNextAlarm(
            tasks = listOf(currentTask),
            nowMillis = baseNow
        )
        assertEquals(
            NextAlarmSchedule(
                triggerAtMillis = baseNow + 30 * minuteMs,
                reason = AlarmReason.FOCUS_WINDOW_END,
                taskId = 20L
            ),
            endAlarm
        )

        val none = FocusBlockerDecisionEngine.calculateNextAlarm(
            tasks = listOf(activeTask(id = 30L, isCompleted = true)),
            nowMillis = baseNow
        )
        assertNull(none)
    }

    @Test
    fun findActiveTask_selectsEarliestStartTimeThenLowestId() {
        val later = activeTask(id = 1L, startOffsetMinutes = 10L, durationMinutes = 30)
        val earlierIdHigh = activeTask(id = 5L, startOffsetMinutes = 5L, durationMinutes = 30)
        val earlierIdLow = activeTask(id = 2L, startOffsetMinutes = 5L, durationMinutes = 30)

        val selected = FocusBlockerDecisionEngine.findActiveTask(
            tasks = listOf(later, earlierIdHigh, earlierIdLow),
            nowMillis = baseNow
        )
        assertEquals(2L, selected?.id)
    }

    @Test
    fun shouldBlockApp_allowsDynamicallyExcludedLaunchersAndDialers() {
        val task = activeTask()
        val dynamicProtected = setOf("com.google.android.apps.nexuslauncher", "com.oem.dialer")

        val launcherDecision = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.google.android.apps.nexuslauncher",
            tasks = listOf(task),
            blockedPackages = setOf("com.google.android.apps.nexuslauncher"),
            nowMillis = baseNow,
            permissionsState = readyPermissions,
            additionalExcludedPackages = dynamicProtected
        )
        assertEquals(BlockingDecision.Allow(BlockingAllowReason.EXCLUDED_APP), launcherDecision)

        val dialerDecision = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.oem.dialer",
            tasks = listOf(task),
            blockedPackages = setOf("com.oem.dialer"),
            nowMillis = baseNow,
            permissionsState = readyPermissions,
            additionalExcludedPackages = dynamicProtected
        )
        assertEquals(BlockingDecision.Allow(BlockingAllowReason.EXCLUDED_APP), dialerDecision)
    }

    @Test
    fun shouldBlockApp_handlesFocusWindowCrossingMidnight() {
        val midnightTask = FocusTask(
            id = 99L,
            title = "Late study",
            startTimeMillis = baseNow + (20 * minuteMs), // e.g., 23:50
            durationMinutes = 30,                         // ends 00:20
            leadMinutes = 15,                             // starts 23:35
            isFocusEnabled = true,
            isCompleted = false
        )
        // Simulate 00:05 (35 min after baseNow = 15 min past task start, 15 min before end)
        val afterMidnightNow = baseNow + (35 * minuteMs)
        val decision = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.instagram.android",
            tasks = listOf(midnightTask),
            blockedPackages = setOf("com.instagram.android"),
            nowMillis = afterMidnightNow,
            permissionsState = readyPermissions
        )
        assertTrue(decision is BlockingDecision.Block)
        assertEquals(15 * minuteMs, (decision as BlockingDecision.Block).remainingFocusMillis)

        // After 00:20 window ends -> allowed
        val afterEndNow = baseNow + (50 * minuteMs)
        val endedDecision = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = "com.instagram.android",
            tasks = listOf(midnightTask),
            blockedPackages = setOf("com.instagram.android"),
            nowMillis = afterEndNow,
            permissionsState = readyPermissions
        )
        assertEquals(BlockingDecision.Allow(BlockingAllowReason.NO_ACTIVE_TASK), endedDecision)
    }
}
