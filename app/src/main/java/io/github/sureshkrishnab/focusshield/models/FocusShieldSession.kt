package io.github.sureshkrishnab.focusshield.models

import java.util.Locale

enum class FocusShieldPhase {
    ACTIVE,
    PAUSED,
    COMPLETED
}

data class FocusShieldSession(
    val taskId: Long?,
    val taskTitle: String,
    val blockedAppPackage: String,
    val blockedAppName: String,
    val blockedAppCategory: AppCategory = AppCategory.SOCIAL,
    val initialFocusMillis: Long,
    val isPreviewMode: Boolean = false
)

object FocusShieldFormatter {
    const val EMERGENCY_HOLD_DURATION_MS = 10_000L
    const val EMERGENCY_PAUSE_DURATION_MS = 5 * 60_000L

    fun formatCountdown(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L) + 999L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}