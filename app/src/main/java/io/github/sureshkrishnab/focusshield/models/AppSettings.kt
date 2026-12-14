package io.github.sureshkrishnab.focusshield.models

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class FocusSettings(
    val defaultLeadMinutes: Int = FocusWindowCalculator.DEFAULT_LEAD_MINUTES,
    val defaultDurationMinutes: Int = FocusWindowCalculator.DEFAULT_DURATION_MINUTES,
    val autoEnableFocusForNewTasks: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM
)

object FocusSettingsOptions {
    val leadTimeOptions: List<Int> = listOf(5, 10, 15, 30)
    val durationOptions: List<Int> = listOf(15, 30, 45, 60)
}