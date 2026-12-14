package io.github.sureshkrishnab.focusshield.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.sureshkrishnab.focusshield.R
import io.github.sureshkrishnab.focusshield.repositories.InstalledFocusAppsRepository
import io.github.sureshkrishnab.focusshield.ui.screens.FocusAppsScreen
import io.github.sureshkrishnab.focusshield.ui.screens.PlaceholderTabScreen
import io.github.sureshkrishnab.focusshield.ui.screens.TasksScreen
import io.github.sureshkrishnab.focusshield.viewmodels.FocusAppsViewModel
import io.github.sureshkrishnab.focusshield.viewmodels.TasksViewModel
import kotlinx.coroutines.delay

enum class FocusDestination(
    @StringRes val labelResId: Int,
    val icon: ImageVector
) {
    TASKS(R.string.nav_tasks, Icons.Rounded.CheckCircle),
    FOCUS_APPS(R.string.nav_focus_apps, Icons.Rounded.Apps),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings)
}

@Composable
fun FocusShieldApp(
    tasksViewModel: TasksViewModel = viewModel(),
    focusAppsViewModel: FocusAppsViewModel? = null,
    enableAutoRefresh: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val resolvedFocusAppsViewModel: FocusAppsViewModel = focusAppsViewModel ?: viewModel(
        factory = remember(appContext) {
            FocusAppsViewModel.factory(InstalledFocusAppsRepository(appContext))
        }
    )

    val tasksUiState by tasksViewModel.uiState.collectAsStateWithLifecycle()
    val focusAppsUiState by resolvedFocusAppsViewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(FocusDestination.TASKS) }
    val snackbarHostState = remember { SnackbarHostState() }

    if (enableAutoRefresh) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(30_000L)
                tasksViewModel.refreshClock()
            }
        }
    }

    val deletedTask = tasksUiState.lastDeletedTask
    LaunchedEffect(deletedTask?.id) {
        if (deletedTask != null) {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.task_deleted_snackbar, deletedTask.title),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                tasksViewModel.undoDelete()
            } else {
                tasksViewModel.clearLastDeleted()
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                FocusDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = selectedTab == destination,
                        onClick = { selectedTab = destination },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null
                            )
                        },
                        label = {
                            Text(text = stringResource(destination.labelResId))
                        }
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == FocusDestination.TASKS) {
                FloatingActionButton(
                    onClick = { tasksViewModel.openAddSheet() },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.tasks_add_fab_cd)
                    )
                }
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            FocusDestination.TASKS -> {
                TasksScreen(
                    uiState = tasksUiState,
                    onAddTaskClick = { tasksViewModel.openAddSheet() },
                    onEditTaskClick = { task -> tasksViewModel.openEditSheet(task) },
                    onToggleTaskCompleted = { id -> tasksViewModel.toggleTaskCompleted(id) },
                    onDeleteTask = { id -> tasksViewModel.deleteTask(id) },
                    onDismissEditor = { tasksViewModel.closeEditorSheet() },
                    onSaveTask = { title, startMillis, durationMinutes, isFocusEnabled ->
                        tasksViewModel.saveTask(
                            title = title,
                            startTimeMillis = startMillis,
                            durationMinutes = durationMinutes,
                            isFocusEnabled = isFocusEnabled
                        )
                    },
                    onRetryLoad = { tasksViewModel.retryLoad() },
                    modifier = Modifier.padding(innerPadding)
                )
            }

            FocusDestination.FOCUS_APPS -> {
                FocusAppsScreen(
                    uiState = focusAppsUiState,
                    onSearchQueryChange = { query ->
                        resolvedFocusAppsViewModel.onSearchQueryChange(query)
                    },
                    onClearSearch = { resolvedFocusAppsViewModel.clearSearch() },
                    onToggleBlockedOnly = { resolvedFocusAppsViewModel.toggleBlockedOnlyFilter() },
                    onClearFilters = { resolvedFocusAppsViewModel.clearFilters() },
                    onToggleAppBlocked = { packageName ->
                        resolvedFocusAppsViewModel.toggleAppBlocked(packageName)
                    },
                    onToggleAllPopular = { resolvedFocusAppsViewModel.toggleAllPopularApps() },
                    onOpenSettingsClick = { selectedTab = FocusDestination.SETTINGS },
                    onRetryLoad = { resolvedFocusAppsViewModel.retryLoad() },
                    modifier = Modifier.padding(innerPadding)
                )
            }

            FocusDestination.SETTINGS -> {
                PlaceholderTabScreen(
                    title = stringResource(R.string.placeholder_settings_title),
                    badgeText = stringResource(R.string.placeholder_settings_badge),
                    description = stringResource(R.string.placeholder_settings_desc),
                    icon = Icons.Rounded.Settings,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}