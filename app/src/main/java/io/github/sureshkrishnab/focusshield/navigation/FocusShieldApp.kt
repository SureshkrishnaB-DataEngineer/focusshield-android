package io.github.sureshkrishnab.focusshield.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.sureshkrishnab.focusshield.R
import io.github.sureshkrishnab.focusshield.blocking.FocusScheduleCoordinator
import io.github.sureshkrishnab.focusshield.data.backup.FocusBackupManager
import io.github.sureshkrishnab.focusshield.data.backup.FocusBackupPayload
import io.github.sureshkrishnab.focusshield.data.local.FocusShieldDatabase
import io.github.sureshkrishnab.focusshield.data.local.SharedPreferencesFocusRuntimeStateStore
import io.github.sureshkrishnab.focusshield.models.AppThemeMode
import io.github.sureshkrishnab.focusshield.models.FocusShieldFormatter
import io.github.sureshkrishnab.focusshield.models.FocusShieldPhase
import io.github.sureshkrishnab.focusshield.models.FocusState
import io.github.sureshkrishnab.focusshield.permissions.AndroidBlockingPermissionChecker
import io.github.sureshkrishnab.focusshield.permissions.PermissionSettingsNavigator
import io.github.sureshkrishnab.focusshield.repositories.RoomFocusAppsRepository
import io.github.sureshkrishnab.focusshield.repositories.RoomTaskRepository
import io.github.sureshkrishnab.focusshield.repositories.SharedPreferencesSettingsRepository
import io.github.sureshkrishnab.focusshield.theme.FocusShieldTheme
import io.github.sureshkrishnab.focusshield.ui.screens.FocusAppsScreen
import io.github.sureshkrishnab.focusshield.ui.screens.FocusShieldScreen
import io.github.sureshkrishnab.focusshield.ui.screens.SettingsScreen
import io.github.sureshkrishnab.focusshield.ui.screens.TasksScreen
import io.github.sureshkrishnab.focusshield.viewmodels.FocusAppsViewModel
import io.github.sureshkrishnab.focusshield.viewmodels.FocusShieldViewModel
import io.github.sureshkrishnab.focusshield.viewmodels.SettingsViewModel
import io.github.sureshkrishnab.focusshield.viewmodels.TasksViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    tasksViewModel: TasksViewModel? = null,
    focusAppsViewModel: FocusAppsViewModel? = null,
    settingsViewModel: SettingsViewModel? = null,
    focusShieldViewModel: FocusShieldViewModel = viewModel(),
    enableAutoRefresh: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val coordinator = remember(appContext) { FocusScheduleCoordinator.getInstance(appContext) }
    val runtimeStateStore = remember(appContext) { SharedPreferencesFocusRuntimeStateStore(appContext) }
    val coroutineScope = rememberCoroutineScope()

    val resolvedTasksViewModel: TasksViewModel = tasksViewModel ?: viewModel(
        factory = remember(appContext, coordinator) {
            val database = FocusShieldDatabase.getInstance(appContext)
            TasksViewModel.factory(
                RoomTaskRepository(
                    taskDao = database.taskDao(),
                    onTasksChanged = { coordinator.syncScheduleAsync() }
                )
            )
        }
    )

    val resolvedFocusAppsViewModel: FocusAppsViewModel = focusAppsViewModel ?: viewModel(
        factory = remember(appContext, coordinator) {
            val database = FocusShieldDatabase.getInstance(appContext)
            FocusAppsViewModel.factory(
                RoomFocusAppsRepository(
                    context = appContext,
                    blockedAppDao = database.blockedAppDao(),
                    onBlockedAppsChanged = { coordinator.syncScheduleAsync() }
                )
            )
        }
    )

    val appVersionName = remember(appContext) {
        runCatching {
            val pm = appContext.packageManager
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    appContext.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(appContext.packageName, 0)
            }
            packageInfo.versionName?.removeSuffix("-debug")
        }.getOrNull().orEmpty().ifBlank { SettingsViewModel.DEFAULT_VERSION_NAME }
    }

    val settingsRepository = remember(appContext) { SharedPreferencesSettingsRepository(appContext) }
    val resolvedSettingsViewModel: SettingsViewModel = settingsViewModel ?: viewModel(
        factory = remember(appContext, appVersionName, runtimeStateStore, settingsRepository) {
            val permissionChecker = AndroidBlockingPermissionChecker(appContext)
            SettingsViewModel.factory(
                repository = settingsRepository,
                permissionChecker = { permissionChecker.checkPermissions() },
                appVersionName = appVersionName,
                blockedTodayCountProvider = { runtimeStateStore.getBlockedTodayCount() }
            )
        }
    )

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        resolvedSettingsViewModel.refreshPermissions()
        if (granted) {
            coordinator.syncScheduleAsync()
        }
    }

    val backupManager = remember(appContext, settingsRepository, coordinator) {
        val database = FocusShieldDatabase.getInstance(appContext)
        FocusBackupManager(
            context = appContext,
            taskDao = database.taskDao(),
            blockedAppDao = database.blockedAppDao(),
            settingsRepository = settingsRepository,
            database = database,
            onDataRestored = { coordinator.syncScheduleAsync() }
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingRestorePayload by remember { mutableStateOf<FocusBackupPayload?>(null) }
    var showUsageDisclosure by remember { mutableStateOf(false) }
    var showOverlayDisclosure by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val result = backupManager.exportToUri(uri)
                val message = result.fold(
                    onSuccess = { count -> context.getString(R.string.settings_backup_export_success, count) },
                    onFailure = { context.getString(R.string.settings_backup_export_error) }
                )
                snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val preview = backupManager.previewRestoreFromUri(uri)
                preview.fold(
                    onSuccess = { payload ->
                        pendingRestorePayload = payload
                    },
                    onFailure = {
                        snackbarHostState.showSnackbar(
                            message = context.getString(R.string.settings_backup_restore_error),
                            duration = SnackbarDuration.Short
                        )
                    }
                )
            }
        }
    }

    val tasksUiState by resolvedTasksViewModel.uiState.collectAsStateWithLifecycle()
    val focusAppsUiState by resolvedFocusAppsViewModel.uiState.collectAsStateWithLifecycle()
    val settingsUiState by resolvedSettingsViewModel.uiState.collectAsStateWithLifecycle()
    val focusShieldUiState by focusShieldViewModel.uiState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(FocusDestination.TASKS) }
    var notificationPromptAttempted by rememberSaveable { mutableStateOf(false) }

    val sampleBlockedApp = focusAppsUiState.popularApps.firstOrNull { it.isBlocked }
        ?: focusAppsUiState.otherApps.firstOrNull { it.isBlocked }
        ?: focusAppsUiState.popularApps.firstOrNull()
        ?: focusAppsUiState.otherApps.firstOrNull()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, resolvedSettingsViewModel, coordinator) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resolvedSettingsViewModel.refreshPermissions()
                coordinator.syncScheduleAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (enableAutoRefresh) {
        LaunchedEffect(coordinator) {
            coordinator.syncScheduleAsync()
            while (true) {
                delay(30_000L)
                resolvedTasksViewModel.refreshClock()
                resolvedSettingsViewModel.refreshPermissions()
            }
        }
    }

    if (enableAutoRefresh && focusShieldUiState.isVisible) {
        LaunchedEffect(focusShieldUiState.isVisible, focusShieldUiState.phase) {
            while (
                focusShieldUiState.phase == FocusShieldPhase.ACTIVE ||
                focusShieldUiState.phase == FocusShieldPhase.PAUSED
            ) {
                delay(1_000L)
                focusShieldViewModel.tickSecond()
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
                resolvedTasksViewModel.undoDelete()
            } else {
                resolvedTasksViewModel.clearLastDeleted()
            }
        }
    }

    val appContent: @Composable () -> Unit = {
        if (focusShieldUiState.isVisible) {
            FocusShieldScreen(
                uiState = focusShieldUiState,
                onReturnToFocus = {
                    focusShieldViewModel.closeShield()
                    selectedTab = FocusDestination.TASKS
                },
                onMarkTaskDone = {
                    val completedTaskId = focusShieldViewModel.markTaskDone()
                    if (completedTaskId != null) {
                        resolvedTasksViewModel.toggleTaskCompleted(completedTaskId)
                    }
                },
                onHoldProgressUpdate = { elapsed ->
                    val wasActive = focusShieldUiState.phase == FocusShieldPhase.ACTIVE
                    val isPreview = focusShieldUiState.session?.isPreviewMode == true
                    focusShieldViewModel.updateHoldElapsed(elapsed)
                    val isNowPaused = focusShieldViewModel.uiState.value.phase == FocusShieldPhase.PAUSED
                    if (wasActive && isNowPaused && !isPreview) {
                        val pauseUntil = System.currentTimeMillis() +
                            FocusShieldFormatter.EMERGENCY_PAUSE_DURATION_MS
                        runtimeStateStore.setEmergencyPauseUntilMillis(pauseUntil)
                        coordinator.syncScheduleAsync()
                    }
                },
                onCancelHold = { focusShieldViewModel.cancelHold() },
                onResumeFocusNow = {
                    val isPreview = focusShieldUiState.session?.isPreviewMode == true
                    focusShieldViewModel.resumeFocusEarly()
                    if (!isPreview) {
                        runtimeStateStore.clearEmergencyPause()
                        coordinator.syncScheduleAsync()
                    }
                },
                modifier = modifier
            )
        } else {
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
                            onClick = { resolvedTasksViewModel.openAddSheet() },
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
                            onAddTaskClick = { resolvedTasksViewModel.openAddSheet() },
                            onEditTaskClick = { task -> resolvedTasksViewModel.openEditSheet(task) },
                            onToggleTaskCompleted = { id ->
                                resolvedTasksViewModel.toggleTaskCompleted(id)
                            },
                            onDeleteTask = { id -> resolvedTasksViewModel.deleteTask(id) },
                            onDismissEditor = { resolvedTasksViewModel.closeEditorSheet() },
                            onSaveTask = { title, startMillis, durationMinutes, isFocusEnabled ->
                                resolvedTasksViewModel.saveTask(
                                    title = title,
                                    startTimeMillis = startMillis,
                                    durationMinutes = durationMinutes,
                                    isFocusEnabled = isFocusEnabled,
                                    leadMinutes = settingsUiState.settings.defaultLeadMinutes
                                )
                            },
                            onRetryLoad = { resolvedTasksViewModel.retryLoad() },
                            defaultLeadMinutes = settingsUiState.settings.defaultLeadMinutes,
                            defaultDurationMinutes = settingsUiState.settings.defaultDurationMinutes,
                            defaultFocusEnabled = settingsUiState.settings.autoEnableFocusForNewTasks,
                            onActiveBannerClick = {
                                val now = System.currentTimeMillis()
                                val activeTask = tasksUiState.upcomingTasks.firstOrNull { task ->
                                    !task.isCompleted &&
                                        task.isFocusEnabled &&
                                        task.focusStateAt(now) == FocusState.ACTIVE
                                } ?: tasksUiState.upcomingTasks.firstOrNull { task ->
                                    !task.isCompleted &&
                                        task.isFocusEnabled &&
                                        task.focusStateAt(tasksUiState.nowMillis) == FocusState.ACTIVE
                                }
                                if (activeTask != null) {
                                    focusShieldViewModel.openForActiveTask(
                                        task = activeTask,
                                        nowMillis = now,
                                        sampleBlockedApp = sampleBlockedApp
                                    )
                                } else {
                                    focusShieldViewModel.openPreview(
                                        sampleBlockedApp = sampleBlockedApp
                                    )
                                }
                            },
                            onClearCompletedTasks = {
                                val cleared = resolvedTasksViewModel.clearCompletedTasks()
                                if (cleared > 0) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = context.getString(
                                                R.string.tasks_cleared_completed_snackbar,
                                                cleared
                                            ),
                                            duration = SnackbarDuration.Short
                                        )
                                    }
                                }
                            },
                            showPermissionWarning = !settingsUiState.permissionsState.isReady &&
                                tasksUiState.upcomingTasks.any { it.isFocusEnabled },
                            onOpenSettingsClick = { selectedTab = FocusDestination.SETTINGS },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }

                    FocusDestination.FOCUS_APPS -> {
                        FocusAppsScreen(
                            uiState = focusAppsUiState.copy(
                                permissionsState = settingsUiState.permissionsState
                            ),
                            onSearchQueryChange = { query ->
                                resolvedFocusAppsViewModel.onSearchQueryChange(query)
                            },
                            onClearSearch = { resolvedFocusAppsViewModel.clearSearch() },
                            onToggleBlockedOnly = {
                                resolvedFocusAppsViewModel.toggleBlockedOnlyFilter()
                            },
                            onClearFilters = { resolvedFocusAppsViewModel.clearFilters() },
                            onToggleAppBlocked = { packageName ->
                                resolvedFocusAppsViewModel.toggleAppBlocked(packageName)
                            },
                            onToggleAllPopular = {
                                resolvedFocusAppsViewModel.toggleAllPopularApps()
                            },
                            onOpenSettingsClick = { selectedTab = FocusDestination.SETTINGS },
                            onRetryLoad = { resolvedFocusAppsViewModel.retryLoad() },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }

                    FocusDestination.SETTINGS -> {
                        SettingsScreen(
                            uiState = settingsUiState,
                            onOpenUsageAccessSettings = {
                                if (settingsUiState.permissionsState.hasUsageAccess) {
                                    PermissionSettingsNavigator.openUsageAccessSettings(context)
                                } else {
                                    showUsageDisclosure = true
                                }
                            },
                            onOpenOverlaySettings = {
                                if (settingsUiState.permissionsState.hasOverlayPermission) {
                                    PermissionSettingsNavigator.openOverlayPermissionSettings(context)
                                } else {
                                    showOverlayDisclosure = true
                                }
                            },
                            onRequestNotificationPermission = {
                                if (
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !settingsUiState.permissionsState.hasNotificationPermission &&
                                    !notificationPromptAttempted
                                ) {
                                    notificationPromptAttempted = true
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                } else {
                                    PermissionSettingsNavigator.openNotificationSettings(context)
                                }
                            },
                            onOpenBatteryOptimizationSettings = {
                                PermissionSettingsNavigator.openBatteryOptimizationSettings(context)
                            },
                            onOpenAppInfoSettings = {
                                PermissionSettingsNavigator.openAppDetailsSettings(context)
                            },
                            onExportBackupClick = {
                                exportBackupLauncher.launch(FocusBackupManager.DEFAULT_FILE_NAME)
                            },
                            onRestoreBackupClick = {
                                restoreBackupLauncher.launch(
                                    arrayOf("application/json", "text/plain", "*/*")
                                )
                            },
                            onOpenPrivacyPolicy = {
                                PermissionSettingsNavigator.openUrl(
                                    context = context,
                                    url = PRIVACY_POLICY_URL
                                )
                            },
                            onSelectLeadMinutes = { minutes ->
                                resolvedSettingsViewModel.setDefaultLeadMinutes(minutes)
                            },
                            onSelectDurationMinutes = { minutes ->
                                resolvedSettingsViewModel.setDefaultDurationMinutes(minutes)
                            },
                            onToggleAutoEnableFocus = { enabled ->
                                resolvedSettingsViewModel.setAutoEnableFocusForNewTasks(enabled)
                            },
                            onSelectThemeMode = { themeMode ->
                                resolvedSettingsViewModel.setThemeMode(themeMode)
                            },
                            onRetryLoad = { resolvedSettingsViewModel.retryLoad() },
                            onPreviewFocusShieldClick = {
                                val previewTaskTitle = tasksUiState.upcomingTasks.firstOrNull()?.title
                                if (previewTaskTitle != null) {
                                    focusShieldViewModel.openPreview(
                                        sampleBlockedApp = sampleBlockedApp,
                                        previewTaskTitle = previewTaskTitle
                                    )
                                } else {
                                    focusShieldViewModel.openPreview(
                                        sampleBlockedApp = sampleBlockedApp
                                    )
                                }
                            },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }

        val pendingPayload = pendingRestorePayload
        if (pendingPayload != null) {
            AlertDialog(
                onDismissRequest = { pendingRestorePayload = null },
                title = { Text(stringResource(R.string.settings_backup_restore_confirm_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.settings_backup_restore_confirm_body,
                            pendingPayload.tasks.size,
                            pendingPayload.blockedPackages.size
                        )
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingRestorePayload = null
                            coroutineScope.launch {
                                val result = backupManager.restorePayload(pendingPayload)
                                val message = result.fold(
                                    onSuccess = { restored ->
                                        resolvedSettingsViewModel.retryLoad()
                                        resolvedTasksViewModel.refreshClock()
                                        context.getString(
                                            R.string.settings_backup_restore_success,
                                            restored.restoredTasksCount,
                                            restored.restoredBlockedAppsCount
                                        )
                                    },
                                    onFailure = {
                                        context.getString(R.string.settings_backup_restore_error)
                                    }
                                )
                                snackbarHostState.showSnackbar(
                                    message = message,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    ) {
                        Text(stringResource(R.string.settings_backup_restore_confirm_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingRestorePayload = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }

        if (showUsageDisclosure) {
            AlertDialog(
                onDismissRequest = { showUsageDisclosure = false },
                title = { Text(stringResource(R.string.disclosure_usage_title)) },
                text = { Text(stringResource(R.string.disclosure_usage_body)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showUsageDisclosure = false
                            PermissionSettingsNavigator.openUsageAccessSettings(context)
                        }
                    ) {
                        Text(stringResource(R.string.disclosure_agree))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showUsageDisclosure = false }) {
                        Text(stringResource(R.string.disclosure_not_now))
                    }
                }
            )
        }

        if (showOverlayDisclosure) {
            AlertDialog(
                onDismissRequest = { showOverlayDisclosure = false },
                title = { Text(stringResource(R.string.disclosure_overlay_title)) },
                text = { Text(stringResource(R.string.disclosure_overlay_body)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showOverlayDisclosure = false
                            PermissionSettingsNavigator.openOverlayPermissionSettings(context)
                        }
                    ) {
                        Text(stringResource(R.string.disclosure_agree))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showOverlayDisclosure = false }) {
                        Text(stringResource(R.string.disclosure_not_now))
                    }
                }
            )
        }
    }

    when (settingsUiState.settings.themeMode) {
        AppThemeMode.SYSTEM -> appContent()
        AppThemeMode.LIGHT -> FocusShieldTheme(darkTheme = false, content = appContent)
        AppThemeMode.DARK -> FocusShieldTheme(darkTheme = true, content = appContent)
    }
}

private const val PRIVACY_POLICY_URL =
    "https://github.com/SureshkrishnaB-DataEngineer/focusshield-android/blob/main/PRIVACY_POLICY.md"