package io.github.sureshkrishnab.focusshield.blocking

import io.github.sureshkrishnab.focusshield.models.AppCatalogRules
import io.github.sureshkrishnab.focusshield.models.FocusShieldFormatter
import io.github.sureshkrishnab.focusshield.models.FocusState
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.models.FocusWindowCalculator

enum class BlockingAllowReason {
    NO_ACTIVE_FOCUS_WINDOW,
    EMERGENCY_PAUSE_ACTIVE,
    NO_FOREGROUND_APP,
    EXCLUDED_SYSTEM_OR_OWN_APP,
    APP_NOT_BLOCKED,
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

enum class NextAlarmReason {
    FOCUS_WINDOW_START,
    EMERGENCY_PAUSE_END,
    FOCUS_WINDOW_END
}

data class NextAlarmSchedule(
    val triggerAtMillis: Long,
    val reason: NextAlarmReason,
    val taskId: Long? = null
)

object FocusBlockerDecisionEngine {
    const val DEFAULT_COOLDOWN_MILLIS = 3_000L
    const val DEFAULT_EMERGENCY_PAUSE_MILLIS = FocusShieldFormatter.EMERGENCY_PAUSE_DURATION_MS

    fun findActiveFocusTask(
        tasks: List<FocusTask>,
        nowMillis: Long
    ): FocusTask? {
        return tasks
            .asSequence()
            .filter { task -> isTaskWindowActive(task, nowMillis) }
            .sortedWith(compareBy<FocusTask> { it.startTimeMillis }.thenBy { it.id })
            .firstOrNull()
    }

    fun isTaskWindowActive(
        task: FocusTask,
        nowMillis: Long
    ): Boolean {
        return !task.isCompleted &&
            task.isFocusEnabled &&
            task.focusStateAt(nowMillis) == FocusState.ACTIVE
    }

    fun isAnyFocusWindowActive(
        tasks: List<FocusTask>,
        nowMillis: Long
    ): Boolean {
        return findActiveFocusTask(tasks, nowMillis) != null
    }

    fun isEmergencyPauseActive(
        nowMillis: Long,
        emergencyPauseUntilMillis: Long
    ): Boolean {
        return emergencyPauseUntilMillis > nowMillis
    }

    fun remainingEmergencyPauseMillis(
        nowMillis: Long,
        emergencyPauseUntilMillis: Long
    ): Long {
        return (emergencyPauseUntilMillis - nowMillis).coerceAtLeast(0L)
    }

    fun calculateEmergencyPauseUntil(
        nowMillis: Long,
        pauseDurationMillis: Long = DEFAULT_EMERGENCY_PAUSE_MILLIS
    ): Long {
        return nowMillis + pauseDurationMillis.coerceAtLeast(0L)
    }

    fun isAppBlocked(
        packageName: String?,
        blockedPackages: Set<String>,
        ownPackageName: String = AppCatalogRules.DEFAULT_OWN_PACKAGE
    ): Boolean {
        val normalized = packageName?.trim().orEmpty()
        if (normalized.isEmpty()) return false
        if (AppCatalogRules.isExcluded(normalized, ownPackageName)) return false
        return normalized in blockedPackages
    }

    fun isWithinCooldown(
        packageName: String,
        lastTriggeredPackage: String?,
        lastTriggeredAtMillis: Long,
        nowMillis: Long,
        cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS
    ): Boolean {
        val safeCooldown = cooldownMillis.coerceAtLeast(0L)
        if (safeCooldown == 0L) return false
        if (lastTriggeredPackage == null || lastTriggeredPackage != packageName) return false
        if (lastTriggeredAtMillis <= 0L) return false

        val elapsed = nowMillis - lastTriggeredAtMillis
        return elapsed in 0L until safeCooldown
    }

    fun evaluateBlocking(
        foregroundPackage: String?,
        tasks: List<FocusTask>,
        blockedPackages: Set<String>,
        nowMillis: Long,
        emergencyPauseUntilMillis: Long = 0L,
        lastTriggeredPackage: String? = null,
        lastTriggeredAtMillis: Long = 0L,
        ownPackageName: String = AppCatalogRules.DEFAULT_OWN_PACKAGE,
        cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS
    ): BlockingDecision {
        val activeTask = findActiveFocusTask(tasks, nowMillis)
            ?: return BlockingDecision.Allow(BlockingAllowReason.NO_ACTIVE_FOCUS_WINDOW)

        if (isEmergencyPauseActive(nowMillis, emergencyPauseUntilMillis)) {
            return BlockingDecision.Allow(BlockingAllowReason.EMERGENCY_PAUSE_ACTIVE)
        }

        val normalizedPackage = foregroundPackage?.trim().orEmpty()
        if (normalizedPackage.isEmpty()) {
            return BlockingDecision.Allow(BlockingAllowReason.NO_FOREGROUND_APP)
        }

        if (AppCatalogRules.isExcluded(normalizedPackage, ownPackageName)) {
            return BlockingDecision.Allow(BlockingAllowReason.EXCLUDED_SYSTEM_OR_OWN_APP)
        }

        if (normalizedPackage !in blockedPackages) {
            return BlockingDecision.Allow(BlockingAllowReason.APP_NOT_BLOCKED)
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
                        reason = NextAlarmReason.FOCUS_WINDOW_START,
                        taskId = task.id
                    )
                }

                window.windowEndMillis > nowMillis -> {
                    candidates += NextAlarmSchedule(
                        triggerAtMillis = window.windowEndMillis,
                        reason = NextAlarmReason.FOCUS_WINDOW_END,
                        taskId = task.id
                    )
                }
            }
        }

        if (emergencyPauseUntilMillis > nowMillis) {
            val activeAtPauseEnd = findActiveFocusTask(tasks, emergencyPauseUntilMillis)
            if (activeAtPauseEnd != null) {
                candidates += NextAlarmSchedule(
                    triggerAtMillis = emergencyPauseUntilMillis,
                    reason = NextAlarmReason.EMERGENCY_PAUSE_END,
                    taskId = activeAtPauseEnd.id
                )
            }
        }

        return candidates.minWithOrNull(
            compareBy<NextAlarmSchedule> { it.triggerAtMillis }
                .thenBy { it.reason.ordinal }
                .thenBy { it.taskId ?: Long.MAX_VALUE }
        )
    }

    fun calculateNextAlarmTimeMillis(
        tasks: List<FocusTask>,
        nowMillis: Long,
        emergencyPauseUntilMillis: Long = 0L
    ): Long? {
        return calculateNextAlarm(
            tasks = tasks,
            nowMillis = nowMillis,
            emergencyPauseUntilMillis = emergencyPauseUntilMillis
        )?.triggerAtMillis
    }
}