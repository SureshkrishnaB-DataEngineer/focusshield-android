package io.github.sureshkrishnab.focusshield.models

data class FocusTask(
    val id: Long,
    val title: String,
    val startTimeMillis: Long,
    val durationMinutes: Int = FocusWindowCalculator.DEFAULT_DURATION_MINUTES,
    val leadMinutes: Int = FocusWindowCalculator.DEFAULT_LEAD_MINUTES,
    val isFocusEnabled: Boolean = true,
    val isCompleted: Boolean = false
) {
    fun focusStateAt(nowMillis: Long): FocusState {
        return FocusWindowCalculator.evaluateState(
            nowMillis = nowMillis,
            taskStartMillis = startTimeMillis,
            durationMinutes = durationMinutes,
            leadMinutes = leadMinutes,
            isFocusEnabled = isFocusEnabled,
            isCompleted = isCompleted
        )
    }

    fun remainingActiveMillisAt(nowMillis: Long): Long {
        return FocusWindowCalculator.remainingActiveMillis(
            nowMillis = nowMillis,
            taskStartMillis = startTimeMillis,
            durationMinutes = durationMinutes,
            leadMinutes = leadMinutes,
            isFocusEnabled = isFocusEnabled,
            isCompleted = isCompleted
        )
    }
}

sealed interface FocusBannerState {
    data object None : FocusBannerState

    data class Upcoming(
        val taskTitle: String,
        val startsInMinutes: Int
    ) : FocusBannerState

    data class Active(
        val taskTitle: String,
        val remainingMinutes: Int
    ) : FocusBannerState
}