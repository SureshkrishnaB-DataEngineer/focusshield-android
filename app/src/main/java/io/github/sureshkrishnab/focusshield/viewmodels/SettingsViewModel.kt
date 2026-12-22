package io.github.sureshkrishnab.focusshield.viewmodels

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.github.sureshkrishnab.focusshield.models.AppThemeMode
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusSettings
import io.github.sureshkrishnab.focusshield.repositories.InMemorySettingsRepository
import io.github.sureshkrishnab.focusshield.repositories.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface SettingsLoadState {
    data object Loading : SettingsLoadState
    data object Ready : SettingsLoadState
    data class Error(@StringRes val messageResId: Int) : SettingsLoadState
}

data class SettingsUiState(
    val loadState: SettingsLoadState = SettingsLoadState.Ready,
    val permissionsState: BlockingPermissionsState = BlockingPermissionsState(),
    val settings: FocusSettings = FocusSettings(),
    val appVersionName: String = SettingsViewModel.DEFAULT_VERSION_NAME,
    val blockedTodayCount: Int = 0
)

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val permissionChecker: () -> BlockingPermissionsState = { BlockingPermissionsState() },
    private val appVersionName: String = DEFAULT_VERSION_NAME,
    private val blockedTodayCountProvider: () -> Int = { 0 }
) : ViewModel() {

    constructor() : this(repository = InMemorySettingsRepository())

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun refreshPermissions() {
        syncState()
    }

    fun setDefaultLeadMinutes(minutes: Int) {
        repository.setDefaultLeadMinutes(minutes)
        syncState()
    }

    fun setDefaultDurationMinutes(minutes: Int) {
        repository.setDefaultDurationMinutes(minutes)
        syncState()
    }

    fun setAutoEnableFocusForNewTasks(enabled: Boolean) {
        repository.setAutoEnableFocusForNewTasks(enabled)
        syncState()
    }

    fun setThemeMode(themeMode: AppThemeMode) {
        repository.setThemeMode(themeMode)
        syncState()
    }

    fun retryLoad() {
        syncState(forceReady = true)
    }

    private fun syncState(forceReady: Boolean = false) {
        _uiState.update { previous ->
            val refreshed = buildUiState()
            refreshed.copy(
                loadState = if (forceReady) SettingsLoadState.Ready else previous.loadState
            )
        }
    }

    private fun buildUiState(): SettingsUiState {
        return SettingsUiState(
            loadState = SettingsLoadState.Ready,
            permissionsState = permissionChecker(),
            settings = repository.settings.value,
            appVersionName = appVersionName,
            blockedTodayCount = blockedTodayCountProvider().coerceAtLeast(0)
        )
    }

    companion object {
        const val DEFAULT_VERSION_NAME = "0.7.0"

        fun factory(
            repository: SettingsRepository,
            permissionChecker: () -> BlockingPermissionsState,
            appVersionName: String = DEFAULT_VERSION_NAME,
            blockedTodayCountProvider: () -> Int = { 0 }
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(
                        repository = repository,
                        permissionChecker = permissionChecker,
                        appVersionName = appVersionName,
                        blockedTodayCountProvider = blockedTodayCountProvider
                    ) as T
                }
            }
        }
    }
}