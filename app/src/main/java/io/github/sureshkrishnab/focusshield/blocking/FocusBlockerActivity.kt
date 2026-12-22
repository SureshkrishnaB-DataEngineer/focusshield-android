package io.github.sureshkrishnab.focusshield.blocking

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sureshkrishnab.focusshield.MainActivity
import io.github.sureshkrishnab.focusshield.data.local.FocusShieldDatabase
import io.github.sureshkrishnab.focusshield.data.local.SharedPreferencesFocusRuntimeStateStore
import io.github.sureshkrishnab.focusshield.models.AppCatalogRules
import io.github.sureshkrishnab.focusshield.models.AppThemeMode
import io.github.sureshkrishnab.focusshield.models.FocusShieldFormatter
import io.github.sureshkrishnab.focusshield.models.FocusShieldPhase
import io.github.sureshkrishnab.focusshield.models.FocusShieldSession
import io.github.sureshkrishnab.focusshield.repositories.SharedPreferencesSettingsRepository
import io.github.sureshkrishnab.focusshield.theme.FocusShieldTheme
import io.github.sureshkrishnab.focusshield.ui.screens.FocusShieldScreen
import io.github.sureshkrishnab.focusshield.viewmodels.FocusShieldViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FocusBlockerActivity : ComponentActivity() {

    private val shieldViewModel: FocusShieldViewModel by viewModels()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var runtimeStateStore: SharedPreferencesFocusRuntimeStateStore
    private lateinit var settingsRepository: SharedPreferencesSettingsRepository
    private lateinit var coordinator: FocusScheduleCoordinator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        runtimeStateStore = SharedPreferencesFocusRuntimeStateStore(applicationContext)
        settingsRepository = SharedPreferencesSettingsRepository(applicationContext)
        coordinator = FocusScheduleCoordinator.getInstance(applicationContext)

        if (!applySessionFromIntent(intent)) {
            finish()
            return
        }

        setContent {
            val uiState by shieldViewModel.uiState.collectAsStateWithLifecycle()
            val settings by settingsRepository.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            LaunchedEffect(uiState.isVisible, uiState.phase) {
                while (
                    uiState.phase == FocusShieldPhase.ACTIVE ||
                    uiState.phase == FocusShieldPhase.PAUSED
                ) {
                    delay(1_000L)
                    shieldViewModel.tickSecond()
                }
            }

            FocusShieldTheme(darkTheme = darkTheme) {
                FocusShieldScreen(
                    uiState = uiState,
                    onReturnToFocus = {
                        if (uiState.phase == FocusShieldPhase.PAUSED) {
                            finish()
                        } else {
                            openMainTasksAndFinish()
                        }
                    },
                    onMarkTaskDone = {
                        val completedTaskId = shieldViewModel.markTaskDone()
                        if (completedTaskId != null && completedTaskId > 0L) {
                            markTaskCompletedInDatabase(completedTaskId)
                        }
                    },
                    onHoldProgressUpdate = { elapsedMillis ->
                        val wasActive = shieldViewModel.uiState.value.phase == FocusShieldPhase.ACTIVE
                        shieldViewModel.updateHoldElapsed(elapsedMillis)
                        val isNowPaused = shieldViewModel.uiState.value.phase == FocusShieldPhase.PAUSED
                        if (wasActive && isNowPaused) {
                            persistEmergencyPause()
                        }
                    },
                    onCancelHold = {
                        shieldViewModel.cancelHold()
                    },
                    onResumeFocusNow = {
                        runtimeStateStore.clearEmergencyPause()
                        shieldViewModel.resumeFocusEarly()
                        coordinator.syncScheduleAsync()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applySessionFromIntent(intent)
    }

    override fun onDestroy() {
        ioScope.cancel()
        super.onDestroy()
    }

    private fun applySessionFromIntent(intent: Intent?): Boolean {
        val blockedPackage = intent?.getStringExtra(FocusMonitorService.EXTRA_BLOCKED_PACKAGE)
            ?.takeIf { it.isNotBlank() }
            ?: return false
        val rawTaskId = intent.getLongExtra(
            FocusMonitorService.EXTRA_TASK_ID,
            FocusScheduleCoordinator.NO_TASK_ID
        )
        val taskId = rawTaskId.takeIf { it > 0L }
        val taskTitle = intent.getStringExtra(FocusMonitorService.EXTRA_TASK_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: "Focus Session"
        val remainingMillis = intent.getLongExtra(
            FocusMonitorService.EXTRA_REMAINING_FOCUS_MILLIS,
            0L
        ).coerceAtLeast(0L)

        val appName = resolveAppLabel(blockedPackage)
        val category = AppCatalogRules.categoryFor(blockedPackage)

        shieldViewModel.openShield(
            FocusShieldSession(
                taskId = taskId,
                taskTitle = taskTitle,
                blockedAppPackage = blockedPackage,
                blockedAppName = appName,
                blockedAppCategory = category,
                initialFocusMillis = remainingMillis,
                isPreviewMode = false
            )
        )
        return true
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val pm = packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString().trim().ifEmpty { packageName }
        }.getOrDefault(packageName)
    }

    private fun persistEmergencyPause() {
        val pauseUntil = System.currentTimeMillis() + FocusShieldFormatter.EMERGENCY_PAUSE_DURATION_MS
        runtimeStateStore.setEmergencyPauseUntilMillis(pauseUntil)
        coordinator.syncScheduleAsync()
    }

    private fun markTaskCompletedInDatabase(taskId: Long) {
        val appContext = applicationContext
        ioScope.launch {
            runCatching {
                FocusShieldDatabase.getInstance(appContext).taskDao().markCompleted(taskId)
            }
            FocusScheduleCoordinator.getInstance(appContext).syncSchedule()
        }
    }

    private fun openMainTasksAndFinish() {
        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        startActivity(mainIntent)
        finish()
    }
}
