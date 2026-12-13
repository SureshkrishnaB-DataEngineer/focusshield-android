package io.github.sureshkrishnab.focusshield.models

enum class FocusState {
    DISABLED,
    BEFORE_WINDOW,
    ACTIVE,
    COMPLETED
}

data class FocusWindow(
    val windowStartMillis: Long,
    val taskStartMillis: Long,
    val windowEndMillis: Long
)

object FocusWindowCalculator {
    const val DEFAULT_LEAD_MINUTES = 15
    const val DEFAULT_DURATION_MINUTES = 30
    private const val MILLIS_PER_MINUTE = 60_000L

    fun calculateWindow(
        taskStartMillis: Long,
        durationMinutes: Int = DEFAULT_DURATION_MINUTES,
        leadMinutes: Int = DEFAULT_LEAD_MINUTES
    ): FocusWindow {
        val safeLeadMinutes = leadMinutes.coerceAtLeast(0)
        val safeDurationMinutes = durationMinutes.coerceAtLeast(1)

        val windowStart = taskStartMillis - (safeLeadMinutes * MILLIS_PER_MINUTE)
        val windowEnd = taskStartMillis + (safeDurationMinutes * MILLIS_PER_MINUTE)

        return FocusWindow(
            windowStartMillis = windowStart,
            taskStartMillis = taskStartMillis,
            windowEndMillis = windowEnd
        )
    }

    fun evaluateState(
        nowMillis: Long,
        taskStartMillis: Long,
        durationMinutes: Int = DEFAULT_DURATION_MINUTES,
        leadMinutes: Int = DEFAULT_LEAD_MINUTES,
        isFocusEnabled: Boolean = true,
        isCompleted: Boolean = false
    ): FocusState {
        if (isCompleted) return FocusState.COMPLETED
        if (!isFocusEnabled) return FocusState.DISABLED

        val window = calculateWindow(
            taskStartMillis = taskStartMillis,
            durationMinutes = durationMinutes,
            leadMinutes = leadMinutes
        )

        return when {
            nowMillis < window.windowStartMillis -> FocusState.BEFORE_WINDOW
            nowMillis < window.windowEndMillis -> FocusState.ACTIVE
            else -> FocusState.COMPLETED
        }
    }

    fun isFocusActive(
        nowMillis: Long,
        taskStartMillis: Long,
        durationMinutes: Int = DEFAULT_DURATION_MINUTES,
        leadMinutes: Int = DEFAULT_LEAD_MINUTES,
        isFocusEnabled: Boolean = true,
        isCompleted: Boolean = false
    ): Boolean {
        return evaluateState(
            nowMillis = nowMillis,
            taskStartMillis = taskStartMillis,
            durationMinutes = durationMinutes,
            leadMinutes = leadMinutes,
            isFocusEnabled = isFocusEnabled,
            isCompleted = isCompleted
        ) == FocusState.ACTIVE
    }

    fun remainingActiveMillis(
        nowMillis: Long,
        taskStartMillis: Long,
        durationMinutes: Int = DEFAULT_DURATION_MINUTES,
        leadMinutes: Int = DEFAULT_LEAD_MINUTES,
        isFocusEnabled: Boolean = true,
        isCompleted: Boolean = false
    ): Long {
        if (!isFocusActive(
                nowMillis = nowMillis,
                taskStartMillis = taskStartMillis,
                durationMinutes = durationMinutes,
                leadMinutes = leadMinutes,
                isFocusEnabled = isFocusEnabled,
                isCompleted = isCompleted
            )
        ) {
            return 0L
        }

        val window = calculateWindow(
            taskStartMillis = taskStartMillis,
            durationMinutes = durationMinutes,
            leadMinutes = leadMinutes
        )
        return (window.windowEndMillis - nowMillis).coerceAtLeast(0L)
    }
}