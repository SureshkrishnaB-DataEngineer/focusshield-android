package io.github.sureshkrishnab.focusshield.blocking

import io.github.sureshkrishnab.focusshield.models.AppCatalogRules
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusState
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.models.FocusWindowCalculator

enum class BlockingAllowReason {
    NO_ACTIVE_TASK,
    EMERGENCY_PAUSED,
    MISSING_PERMISSIONS,
    NO_FOREGROUND_APP,
    EXCLUDED_APP,
    NOT_BLOCKED,
    COOLDOWN_ACTIVE
}

sealed interface BlockingDecision {
    data class Allow(val reason: BlockingAllowReason) : BlockingDecision
    data class Block(
        val task: FocusTask,
        val blockedPackageName: String,
        val remainingFocusMillis: Long
    ) : BlockingDecision
}

enum class AlarmReason {
    FOCUS_WINDOW_START,
    FOCUS_WINDOW_END,
    EMERGENCY_PAUSE_END
}

data class NextAlarmSchedule(
    val triggerAtMillis: Long,
    val reason: AlarmReason,
    val taskId: Long? = null
)

object FocusBlockerDecisionEngine {
    const val DEFAULT_COOLDOWN_MILLIS = 3_000L

    fun findActiveTask(
        tasks: List<FocusTask>,
        nowMillis: Long
    ): FocusTask? {
        return tasks
            .asSequence()
            .filter { !it.isCompleted && it.isFocusEnabled }
            .filter { it.focusStateAt(nowMillis) == FocusState.ACTIVE }
            .sortedWith(
                compareBy<FocusTask> { it.startTimeMillis }
                    .thenBy { it.id }
            )
            .firstOrNull()
    }

    fun isWithinCooldown(
        packageName: String,
        lastTriggeredPackage: String?,
        lastTriggeredAtMillis: Long,
        nowMillis: Long,
        cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS
    ): Boolean {
        if (cooldownMillis <= 0L) return false
        if (lastTriggeredPackage.isNullOrBlank()) return false
        if (lastTriggeredPackage != packageName) return false
        val elapsed = nowMillis - lastTriggeredAtMillis
        return elapsed in 0L until cooldownMillis
    }

    fun shouldBlockApp(
        foregroundPackage: String?,
        tasks: List<FocusTask>,
        blockedPackages: Set<String>,
        nowMillis: Long,
        permissionsState: BlockingPermissionsState,
        ownPackageName: String = AppCatalogRules.DEFAULT_OWN_PACKAGE,
        additionalExcludedPackages: Set<String> = emptySet(),
        emergencyPauseUntilMillis: Long = 0L,
        lastTriggeredPackage: String? = null,
        lastTriggeredAtMillis: Long = Long.MIN_VALUE,
        cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS
    ): BlockingDecision {
        val activeTask = findActiveTask(tasks = tasks, nowMillis = nowMillis)
            ?: return BlockingDecision.Allow(BlockingAllowReason.NO_ACTIVE_TASK)

        if (!permissionsState.isReady) {
            return BlockingDecision.Allow(BlockingAllowReason.MISSING_PERMISSIONS)
        }

        if (emergencyPauseUntilMillis > nowMillis) {
            return BlockingDecision.Allow(BlockingAllowReason.EMERGENCY_PAUSED)
        }

        val normalizedPackage = foregroundPackage?.trim().orEmpty()
        if (normalizedPackage.isEmpty()) {
            return BlockingDecision.Allow(BlockingAllowReason.NO_FOREGROUND_APP)
        }

        if (AppCatalogRules.isExcluded(normalizedPackage, ownPackageName, additionalExcludedPackages)) {
            return BlockingDecision.Allow(BlockingAllowReason.EXCLUDED_APP)
        }

        if (normalizedPackage !in blockedPackages) {
            return BlockingDecision.Allow(BlockingAllowReason.NOT_BLOCKED)
        }

        if (
            isWithinCooldown(
                packageName = normalizedPackage,
                lastTriggeredPackage = lastTriggeredPackage,
                lastTriggeredAtMillis = lastTriggeredAtMillis,
                nowMillis = nowMillis,
                cooldownMillis = cooldownMillis
            )
        ) {
            return BlockingDecision.Allow(BlockingAllowReason.COOLDOWN_ACTIVE)
        }

        return BlockingDecision.Block(
            task = activeTask,
            blockedPackageName = normalizedPackage,
            remainingFocusMillis = activeTask.remainingActiveMillisAt(nowMillis)
        )
    }

    fun shouldMonitor(
        tasks: List<FocusTask>,
        nowMillis: Long,
        permissionsState: BlockingPermissionsState,
        blockedPackages: Set<String>,
        emergencyPauseUntilMillis: Long = 0L
    ): Boolean {
        if (!permissionsState.isReady) return false
        if (blockedPackages.isEmpty()) return false
        if (emergencyPauseUntilMillis > nowMillis) return false
        return findActiveTask(tasks = tasks, nowMillis = nowMillis) != null
    }

    fun calculateNextAlarm(
        tasks: List<FocusTask>,
        nowMillis: Long,
        emergencyPauseUntilMillis: Long = 0L
    ): NextAlarmSchedule? {
        val candidates = mutableListOf<NextAlarmSchedule>()

        for (task in tasks) {
            if (task.isCompleted || !task.isFocusEnabled) continue
            val window = FocusWindowCalculator.calculateWindow(
                taskStartMillis = task.startTimeMillis,
                durationMinutes = task.durationMinutes,
                leadMinutes = task.leadMinutes
            )
            when {
                window.windowStartMillis > nowMillis -> {
                    candidates += NextAlarmSchedule(
                        triggerAtMillis = window.windowStartMillis,
                        reason = AlarmReason.FOCUS_WINDOW_START,
                        taskId = task.id
                    )
                }

                window.windowEndMillis > nowMillis -> {
                    candidates += NextAlarmSchedule(
                        triggerAtMillis = window.windowEndMillis,
                        reason = AlarmReason.FOCUS_WINDOW_END,
                        taskId = task.id
                    )
                }
            }
        }

        if (emergencyPauseUntilMillis > nowMillis) {
            val activeTaskDuringPauseEnd = findActiveTask(
                tasks = tasks,
                nowMillis = emergencyPauseUntilMillis
            )
            if (activeTaskDuringPauseEnd != null) {
                candidates += NextAlarmSchedule(
                    triggerAtMillis = emergencyPauseUntilMillis,
                    reason = AlarmReason.EMERGENCY_PAUSE_END,
                    taskId = activeTaskDuringPauseEnd.id
                )
            }
        }

        return candidates.minWithOrNull(
            compareBy<NextAlarmSchedule> { it.triggerAtMillis }
                .thenBy { alarmPriority(it.reason) }
                .thenBy { it.taskId ?: Long.MAX_VALUE }
        )
    }

    private fun alarmPriority(reason: AlarmReason): Int {
        return when (reason) {
            AlarmReason.EMERGENCY_PAUSE_END -> 0
            AlarmReason.FOCUS_WINDOW_START -> 1
            AlarmReason.FOCUS_WINDOW_END -> 2
        }
    }
}
