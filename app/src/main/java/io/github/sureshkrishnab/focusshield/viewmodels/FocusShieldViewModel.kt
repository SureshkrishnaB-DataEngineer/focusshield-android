package io.github.sureshkrishnab.focusshield.viewmodels

import androidx.lifecycle.ViewModel
import io.github.sureshkrishnab.focusshield.models.AppCategory
import io.github.sureshkrishnab.focusshield.models.FocusApp
import io.github.sureshkrishnab.focusshield.models.FocusShieldFormatter
import io.github.sureshkrishnab.focusshield.models.FocusShieldPhase
import io.github.sureshkrishnab.focusshield.models.FocusShieldSession
import io.github.sureshkrishnab.focusshield.models.FocusState
import io.github.sureshkrishnab.focusshield.models.FocusTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.ceil

data class FocusShieldUiState(
    val session: FocusShieldSession? = null,
    val phase: FocusShieldPhase = FocusShieldPhase.ACTIVE,
    val remainingFocusMillis: Long = 0L,
    val remainingPauseMillis: Long = 0L,
    val holdProgress: Float = 0f,
    val isHoldingUnlock: Boolean = false,
    val holdDurationMillis: Long = FocusShieldFormatter.EMERGENCY_HOLD_DURATION_MS,
    val holdRemainingSeconds: Int = (FocusShieldFormatter.EMERGENCY_HOLD_DURATION_MS / 1000L).toInt()
) {
    val isVisible: Boolean
        get() = session != null
}

class FocusShieldViewModel(
    private val holdDurationMillis: Long = FocusShieldFormatter.EMERGENCY_HOLD_DURATION_MS,
    private val pauseDurationMillis: Long = FocusShieldFormatter.EMERGENCY_PAUSE_DURATION_MS
) : ViewModel() {

    private val defaultHoldSeconds = ceil(holdDurationMillis / 1000.0).toInt().coerceAtLeast(1)

    private val _uiState = MutableStateFlow(
        FocusShieldUiState(
            holdDurationMillis = holdDurationMillis,
            holdRemainingSeconds = defaultHoldSeconds
        )
    )
    val uiState: StateFlow<FocusShieldUiState> = _uiState.asStateFlow()

    fun openShield(session: FocusShieldSession) {
        val safeInitialMillis = session.initialFocusMillis.coerceAtLeast(0L)
        _uiState.value = FocusShieldUiState(
            session = session,
            phase = if (safeInitialMillis > 0L) {
                FocusShieldPhase.ACTIVE
            } else {
                FocusShieldPhase.COMPLETED
            },
            remainingFocusMillis = safeInitialMillis,
            remainingPauseMillis = 0L,
            holdProgress = 0f,
            isHoldingUnlock = false,
            holdDurationMillis = holdDurationMillis,
            holdRemainingSeconds = defaultHoldSeconds
        )
    }

    fun openPreview(
        sampleBlockedApp: FocusApp? = null,
        previewTaskTitle: String = DEFAULT_PREVIEW_TASK_TITLE,
        previewDurationMillis: Long = DEFAULT_PREVIEW_FOCUS_MS
    ) {
        val app = sampleBlockedApp ?: FocusApp(
            packageName = DEFAULT_PREVIEW_PACKAGE,
            displayName = DEFAULT_PREVIEW_APP_NAME,
            category = AppCategory.SOCIAL,
            isPopular = true,
            isBlocked = true
        )
        openShield(
            FocusShieldSession(
                taskId = null,
                taskTitle = previewTaskTitle,
                blockedAppPackage = app.packageName,
                blockedAppName = app.displayName,
                blockedAppCategory = app.category,
                initialFocusMillis = previewDurationMillis,
                isPreviewMode = true
            )
        )
    }

    fun openForActiveTask(
        task: FocusTask,
        nowMillis: Long,
        sampleBlockedApp: FocusApp? = null
    ) {
        val remainingMs = if (task.focusStateAt(nowMillis) == FocusState.ACTIVE) {
            task.remainingActiveMillisAt(nowMillis)
        } else {
            task.durationMinutes * 60_000L
        }
        val app = sampleBlockedApp ?: FocusApp(
            packageName = DEFAULT_PREVIEW_PACKAGE,
            displayName = DEFAULT_PREVIEW_APP_NAME,
            category = AppCategory.SOCIAL,
            isPopular = true,
            isBlocked = true
        )
        openShield(
            FocusShieldSession(
                taskId = task.id,
                taskTitle = task.title,
                blockedAppPackage = app.packageName,
                blockedAppName = app.displayName,
                blockedAppCategory = app.category,
                initialFocusMillis = remainingMs,
                isPreviewMode = false
            )
        )
    }

    fun closeShield() {
        _uiState.value = FocusShieldUiState(
            holdDurationMillis = holdDurationMillis,
            holdRemainingSeconds = defaultHoldSeconds
        )
    }

    fun tickSecond() {
        _uiState.update { state ->
            if (state.session == null) return@update state
            when (state.phase) {
                FocusShieldPhase.ACTIVE -> {
                    val nextFocus = (state.remainingFocusMillis - SECOND_MS).coerceAtLeast(0L)
                    if (nextFocus == 0L) {
                        state.copy(
                            phase = FocusShieldPhase.COMPLETED,
                            remainingFocusMillis = 0L,
                            isHoldingUnlock = false,
                            holdProgress = 0f,
                            holdRemainingSeconds = defaultHoldSeconds
                        )
                    } else {
                        state.copy(remainingFocusMillis = nextFocus)
                    }
                }

                FocusShieldPhase.PAUSED -> {
                    val nextFocus = (state.remainingFocusMillis - SECOND_MS).coerceAtLeast(0L)
                    if (nextFocus == 0L) {
                        return@update state.copy(
                            phase = FocusShieldPhase.COMPLETED,
                            remainingFocusMillis = 0L,
                            remainingPauseMillis = 0L
                        )
                    }
                    val nextPause = (state.remainingPauseMillis - SECOND_MS).coerceAtLeast(0L)
                    if (nextPause == 0L) {
                        state.copy(
                            phase = FocusShieldPhase.ACTIVE,
                            remainingFocusMillis = nextFocus,
                            remainingPauseMillis = 0L
                        )
                    } else {
                        state.copy(
                            remainingFocusMillis = nextFocus,
                            remainingPauseMillis = nextPause
                        )
                    }
                }

                FocusShieldPhase.COMPLETED -> state
            }
        }
    }

    fun updateHoldElapsed(elapsedMillis: Long) {
        val state = _uiState.value
        if (state.session == null || state.phase != FocusShieldPhase.ACTIVE) return

        val clamped = elapsedMillis.coerceIn(0L, holdDurationMillis)
        if (clamped >= holdDurationMillis) {
            activateEmergencyPause()
            return
        }

        val progress = clamped.toFloat() / holdDurationMillis.toFloat()
        val remainingMs = (holdDurationMillis - clamped).coerceAtLeast(0L)
        val remainingSeconds = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)

        _uiState.update { current ->
            current.copy(
                isHoldingUnlock = true,
                holdProgress = progress,
                holdRemainingSeconds = remainingSeconds
            )
        }
    }

    fun cancelHold() {
        _uiState.update { current ->
            current.copy(
                isHoldingUnlock = false,
                holdProgress = 0f,
                holdRemainingSeconds = defaultHoldSeconds
            )
        }
    }

    fun activateEmergencyPause() {
        _uiState.update { current ->
            if (current.session == null || current.phase != FocusShieldPhase.ACTIVE) {
                return@update current
            }
            val effectivePause = minOf(pauseDurationMillis, current.remainingFocusMillis)
            current.copy(
                phase = FocusShieldPhase.PAUSED,
                remainingPauseMillis = effectivePause.coerceAtLeast(SECOND_MS),
                isHoldingUnlock = false,
                holdProgress = 0f,
                holdRemainingSeconds = defaultHoldSeconds
            )
        }
    }

    fun resumeFocusEarly() {
        _uiState.update { current ->
            if (current.session == null || current.phase != FocusShieldPhase.PAUSED) {
                return@update current
            }
            current.copy(
                phase = if (current.remainingFocusMillis > 0L) {
                    FocusShieldPhase.ACTIVE
                } else {
                    FocusShieldPhase.COMPLETED
                },
                remainingPauseMillis = 0L
            )
        }
    }

    fun markTaskDone(): Long? {
        val currentSession = _uiState.value.session ?: return null
        _uiState.update { current ->
            current.copy(
                phase = FocusShieldPhase.COMPLETED,
                remainingFocusMillis = 0L,
                remainingPauseMillis = 0L,
                isHoldingUnlock = false,
                holdProgress = 0f,
                holdRemainingSeconds = defaultHoldSeconds
            )
        }
        return if (currentSession.isPreviewMode) null else currentSession.taskId
    }

    companion object {
        private const val SECOND_MS = 1_000L
        private const val DEFAULT_PREVIEW_FOCUS_MS = 25 * 60_000L
        private const val DEFAULT_PREVIEW_TASK_TITLE = "Finish SQL practice"
        private const val DEFAULT_PREVIEW_PACKAGE = "com.instagram.android"
        private const val DEFAULT_PREVIEW_APP_NAME = "Instagram"
    }
}