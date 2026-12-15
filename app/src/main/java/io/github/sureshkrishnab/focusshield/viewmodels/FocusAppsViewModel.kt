package io.github.sureshkrishnab.focusshield.viewmodels

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusApp
import io.github.sureshkrishnab.focusshield.repositories.FocusAppsRepository
import io.github.sureshkrishnab.focusshield.repositories.InMemoryFocusAppsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface FocusAppsLoadState {
    data object Loading : FocusAppsLoadState
    data object Ready : FocusAppsLoadState
    data class Error(@StringRes val messageResId: Int) : FocusAppsLoadState
}

data class FocusAppsUiState(
    val loadState: FocusAppsLoadState = FocusAppsLoadState.Ready,
    val searchQuery: String = "",
    val showBlockedOnly: Boolean = false,
    val popularApps: List<FocusApp> = emptyList(),
    val otherApps: List<FocusApp> = emptyList(),
    val totalBlockedCount: Int = 0,
    val totalAppsCount: Int = 0,
    val totalPopularCount: Int = 0,
    val areAllPopularBlocked: Boolean = false,
    val permissionsState: BlockingPermissionsState = BlockingPermissionsState()
) {
    val hasVisibleApps: Boolean
        get() = popularApps.isNotEmpty() || otherApps.isNotEmpty()

    val isFiltering: Boolean
        get() = searchQuery.isNotBlank() || showBlockedOnly
}

class FocusAppsViewModel(
    private val repository: FocusAppsRepository
) : ViewModel() {

    constructor() : this(repository = InMemoryFocusAppsRepository())

    private val observationScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<FocusAppsUiState> = _uiState.asStateFlow()

    init {
        observationScope.launch {
            repository.apps.collect {
                syncFromRepository()
            }
        }
        observationScope.launch {
            repository.permissionsState.collect {
                syncFromRepository()
            }
        }
    }

    override fun onCleared() {
        observationScope.cancel()
        super.onCleared()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { previous ->
            buildUiState(
                searchQuery = query,
                showBlockedOnly = previous.showBlockedOnly,
                loadState = previous.loadState
            )
        }
    }

    fun clearSearch() {
        onSearchQueryChange("")
    }

    fun toggleBlockedOnlyFilter() {
        _uiState.update { previous ->
            buildUiState(
                searchQuery = previous.searchQuery,
                showBlockedOnly = !previous.showBlockedOnly,
                loadState = previous.loadState
            )
        }
    }

    fun clearFilters() {
        _uiState.update { previous ->
            buildUiState(
                searchQuery = "",
                showBlockedOnly = false,
                loadState = previous.loadState
            )
        }
    }

    fun toggleAppBlocked(packageName: String) {
        repository.toggleAppBlocked(packageName)
        syncFromRepository()
    }

    fun toggleAllPopularApps() {
        val shouldBlock = !_uiState.value.areAllPopularBlocked
        repository.setPopularAppsBlocked(shouldBlock)
        syncFromRepository()
    }

    fun retryLoad() {
        repository.refreshApps()
        _uiState.update { previous ->
            buildUiState(
                searchQuery = previous.searchQuery,
                showBlockedOnly = previous.showBlockedOnly,
                loadState = FocusAppsLoadState.Ready
            )
        }
    }

    private fun syncFromRepository() {
        _uiState.update { previous ->
            buildUiState(
                searchQuery = previous.searchQuery,
                showBlockedOnly = previous.showBlockedOnly,
                loadState = previous.loadState
            )
        }
    }

    private fun buildUiState(
        searchQuery: String = "",
        showBlockedOnly: Boolean = false,
        loadState: FocusAppsLoadState = FocusAppsLoadState.Ready
    ): FocusAppsUiState {
        val allApps = repository.apps.value
        val trimmedQuery = searchQuery.trim().lowercase()

        val filtered = allApps.filter { app ->
            val matchesQuery = trimmedQuery.isEmpty() ||
                app.displayName.lowercase().contains(trimmedQuery)
            val matchesBlocked = !showBlockedOnly || app.isBlocked
            matchesQuery && matchesBlocked
        }

        val popularVisible = filtered
            .filter { it.isPopular }
            .sortedBy { it.displayName.lowercase() }

        val otherVisible = filtered
            .filterNot { it.isPopular }
            .sortedBy { it.displayName.lowercase() }

        val allPopular = allApps.filter { it.isPopular }

        return FocusAppsUiState(
            loadState = loadState,
            searchQuery = searchQuery,
            showBlockedOnly = showBlockedOnly,
            popularApps = popularVisible,
            otherApps = otherVisible,
            totalBlockedCount = allApps.count { it.isBlocked },
            totalAppsCount = allApps.size,
            totalPopularCount = allPopular.size,
            areAllPopularBlocked = allPopular.isNotEmpty() && allPopular.all { it.isBlocked },
            permissionsState = repository.permissionsState.value
        )
    }

    companion object {
        fun factory(repository: FocusAppsRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FocusAppsViewModel(repository) as T
                }
            }
        }
    }
}