package io.github.sureshkrishnab.focusshield.repositories

import android.content.Context
import io.github.sureshkrishnab.focusshield.models.AppThemeMode
import io.github.sureshkrishnab.focusshield.models.FocusSettings
import io.github.sureshkrishnab.focusshield.models.FocusWindowCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface SettingsRepository {
    val settings: StateFlow<FocusSettings>

    fun setDefaultLeadMinutes(minutes: Int)
    fun setDefaultDurationMinutes(minutes: Int)
    fun setAutoEnableFocusForNewTasks(enabled: Boolean)
    fun setThemeMode(themeMode: AppThemeMode)
}

class InMemorySettingsRepository(
    initialSettings: FocusSettings = FocusSettings()
) : SettingsRepository {

    private val _settings = MutableStateFlow(sanitize(initialSettings))
    override val settings: StateFlow<FocusSettings> = _settings.asStateFlow()

    override fun setDefaultLeadMinutes(minutes: Int) {
        _settings.update { current ->
            current.copy(defaultLeadMinutes = minutes.coerceIn(0, MAX_LEAD_MINUTES))
        }
    }

    override fun setDefaultDurationMinutes(minutes: Int) {
        _settings.update { current ->
            current.copy(defaultDurationMinutes = minutes.coerceIn(1, MAX_DURATION_MINUTES))
        }
    }

    override fun setAutoEnableFocusForNewTasks(enabled: Boolean) {
        _settings.update { current ->
            current.copy(autoEnableFocusForNewTasks = enabled)
        }
    }

    override fun setThemeMode(themeMode: AppThemeMode) {
        _settings.update { current ->
            current.copy(themeMode = themeMode)
        }
    }

    companion object {
        internal const val MAX_LEAD_MINUTES = 120
        internal const val MAX_DURATION_MINUTES = 240

        internal fun sanitize(settings: FocusSettings): FocusSettings {
            return settings.copy(
                defaultLeadMinutes = settings.defaultLeadMinutes.coerceIn(0, MAX_LEAD_MINUTES),
                defaultDurationMinutes = settings.defaultDurationMinutes.coerceIn(1, MAX_DURATION_MINUTES)
            )
        }
    }
}

class SharedPreferencesSettingsRepository(
    context: Context
) : SettingsRepository {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _settings = MutableStateFlow(loadSettings())
    override val settings: StateFlow<FocusSettings> = _settings.asStateFlow()

    override fun setDefaultLeadMinutes(minutes: Int) {
        val safeMinutes = minutes.coerceIn(0, InMemorySettingsRepository.MAX_LEAD_MINUTES)
        prefs.edit().putInt(KEY_LEAD_MINUTES, safeMinutes).apply()
        _settings.update { it.copy(defaultLeadMinutes = safeMinutes) }
    }

    override fun setDefaultDurationMinutes(minutes: Int) {
        val safeMinutes = minutes.coerceIn(1, InMemorySettingsRepository.MAX_DURATION_MINUTES)
        prefs.edit().putInt(KEY_DURATION_MINUTES, safeMinutes).apply()
        _settings.update { it.copy(defaultDurationMinutes = safeMinutes) }
    }

    override fun setAutoEnableFocusForNewTasks(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_ENABLE_FOCUS, enabled).apply()
        _settings.update { it.copy(autoEnableFocusForNewTasks = enabled) }
    }

    override fun setThemeMode(themeMode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, themeMode.name).apply()
        _settings.update { it.copy(themeMode = themeMode) }
    }

    private fun loadSettings(): FocusSettings {
        val leadMinutes = prefs.getInt(
            KEY_LEAD_MINUTES,
            FocusWindowCalculator.DEFAULT_LEAD_MINUTES
        )
        val durationMinutes = prefs.getInt(
            KEY_DURATION_MINUTES,
            FocusWindowCalculator.DEFAULT_DURATION_MINUTES
        )
        val autoEnable = prefs.getBoolean(KEY_AUTO_ENABLE_FOCUS, true)
        val themeName = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
        val themeMode = runCatching {
            AppThemeMode.valueOf(themeName ?: AppThemeMode.SYSTEM.name)
        }.getOrDefault(AppThemeMode.SYSTEM)

        return InMemorySettingsRepository.sanitize(
            FocusSettings(
                defaultLeadMinutes = leadMinutes,
                defaultDurationMinutes = durationMinutes,
                autoEnableFocusForNewTasks = autoEnable,
                themeMode = themeMode
            )
        )
    }

    companion object {
        private const val PREFS_NAME = "focusshield_settings"
        private const val KEY_LEAD_MINUTES = "default_lead_minutes"
        private const val KEY_DURATION_MINUTES = "default_duration_minutes"
        private const val KEY_AUTO_ENABLE_FOCUS = "auto_enable_focus"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}