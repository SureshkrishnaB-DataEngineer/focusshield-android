package io.github.sureshkrishnab.focusshield.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sureshkrishnab.focusshield.R
import io.github.sureshkrishnab.focusshield.models.FocusShieldFormatter
import io.github.sureshkrishnab.focusshield.models.FocusShieldPhase
import io.github.sureshkrishnab.focusshield.models.FocusShieldSession
import io.github.sureshkrishnab.focusshield.theme.TimerTextStyle
import io.github.sureshkrishnab.focusshield.ui.components.AppIconBadge
import io.github.sureshkrishnab.focusshield.viewmodels.FocusShieldUiState
import kotlinx.coroutines.delay

@Composable
fun FocusShieldScreen(
    uiState: FocusShieldUiState,
    onReturnToFocus: () -> Unit,
    onMarkTaskDone: () -> Unit,
    onHoldProgressUpdate: (Long) -> Unit,
    onCancelHold: () -> Unit,
    onResumeFocusNow: () -> Unit,
    modifier: Modifier = Modifier,
    loadRealIcons: Boolean = true
) {
    val session = uiState.session ?: return

    BackHandler(enabled = true) {
        onReturnToFocus()
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            ShieldTopRow(
                phase = uiState.phase,
                isPreviewMode = session.isPreviewMode,
                onExitPreview = onReturnToFocus
            )

            when (uiState.phase) {
                FocusShieldPhase.ACTIVE -> {
                    ActiveShieldContent(
                        session = session,
                        remainingFocusMillis = uiState.remainingFocusMillis,
                        holdProgress = uiState.holdProgress,
                        isHoldingUnlock = uiState.isHoldingUnlock,
                        holdDurationMillis = uiState.holdDurationMillis,
                        holdRemainingSeconds = uiState.holdRemainingSeconds,
                        loadRealIcons = loadRealIcons,
                        onReturnToFocus = onReturnToFocus,
                        onMarkTaskDone = onMarkTaskDone,
                        onHoldProgressUpdate = onHoldProgressUpdate,
                        onCancelHold = onCancelHold
                    )
                }

                FocusShieldPhase.PAUSED -> {
                    PausedShieldContent(
                        session = session,
                        remainingPauseMillis = uiState.remainingPauseMillis,
                        onResumeFocusNow = onResumeFocusNow,
                        onReturnToFocus = onReturnToFocus
                    )
                }

                FocusShieldPhase.COMPLETED -> {
                    CompletedShieldContent(
                        session = session,
                        onReturnToFocus = onReturnToFocus
                    )
                }
            }
        }
    }
}

@Composable
private fun ShieldTopRow(
    phase: FocusShieldPhase,
    isPreviewMode: Boolean,
    onExitPreview: () -> Unit
) {
    val badgeText = when {
        isPreviewMode -> stringResource(R.string.shield_preview_badge)
        phase == FocusShieldPhase.ACTIVE -> stringResource(R.string.shield_active_badge)
        phase == FocusShieldPhase.PAUSED -> stringResource(R.string.shield_paused_badge)
        else -> stringResource(R.string.shield_completed_badge)
    }

    val badgeContainer = when (phase) {
        FocusShieldPhase.ACTIVE -> MaterialTheme.colorScheme.secondaryContainer
        FocusShieldPhase.PAUSED -> MaterialTheme.colorScheme.primaryContainer
        FocusShieldPhase.COMPLETED -> MaterialTheme.colorScheme.secondaryContainer
    }

    val badgeContent = when (phase) {
        FocusShieldPhase.ACTIVE -> MaterialTheme.colorScheme.onSecondaryContainer
        FocusShieldPhase.PAUSED -> MaterialTheme.colorScheme.onPrimaryContainer
        FocusShieldPhase.COMPLETED -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = badgeContainer
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = badgeContent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelLarge,
                    color = badgeContent
                )
            }
        }

        if (isPreviewMode) {
            TextButton(onClick = onExitPreview) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(stringResource(R.string.shield_exit_preview))
            }
        }
    }
}

@Composable
private fun ActiveShieldContent(
    session: FocusShieldSession,
    remainingFocusMillis: Long,
    holdProgress: Float,
    isHoldingUnlock: Boolean,
    holdDurationMillis: Long,
    holdRemainingSeconds: Int,
    loadRealIcons: Boolean,
    onReturnToFocus: () -> Unit,
    onMarkTaskDone: () -> Unit,
    onHoldProgressUpdate: (Long) -> Unit,
    onCancelHold: () -> Unit
) {
    Spacer(modifier = Modifier.height(4.dp))

    AppIconBadge(
        packageName = session.blockedAppPackage,
        category = session.blockedAppCategory,
        size = 64.dp,
        loadRealIcon = loadRealIcons
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.shield_app_paused_title, session.blockedAppName),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )

        Text(
            text = stringResource(R.string.shield_app_paused_subtitle, session.blockedAppName),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.shield_active_task_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Text(
                text = session.taskTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = FocusShieldFormatter.formatCountdown(remainingFocusMillis),
                style = TimerTextStyle,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = stringResource(R.string.shield_time_remaining_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onReturnToFocus,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.shield_return_to_focus),
                style = MaterialTheme.typography.titleMedium
            )
        }

        TextButton(onClick = onMarkTaskDone) {
            Icon(
                imageVector = Icons.Rounded.TaskAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(stringResource(R.string.shield_mark_task_done))
        }
    }

    EmergencyUnlockCard(
        holdProgress = holdProgress,
        isHoldingUnlock = isHoldingUnlock,
        holdDurationMillis = holdDurationMillis,
        holdRemainingSeconds = holdRemainingSeconds,
        onHoldProgressUpdate = onHoldProgressUpdate,
        onCancelHold = onCancelHold
    )
}

@Composable
private fun EmergencyUnlockCard(
    holdProgress: Float,
    isHoldingUnlock: Boolean,
    holdDurationMillis: Long,
    holdRemainingSeconds: Int,
    onHoldProgressUpdate: (Long) -> Unit,
    onCancelHold: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var isPressing by remember { mutableStateOf(false) }

    LaunchedEffect(isPressing) {
        if (!isPressing) return@LaunchedEffect
        val startTime = System.currentTimeMillis()
        while (isPressing) {
            val elapsed = System.currentTimeMillis() - startTime
            onHoldProgressUpdate(elapsed)
            if (elapsed >= holdDurationMillis) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                isPressing = false
                break
            }
            delay(50L)
        }
    }

    val holdButtonDescription = stringResource(R.string.shield_emergency_hold_cd)
    val holdLabel = if (isHoldingUnlock) {
        stringResource(R.string.shield_emergency_hold_progress, holdRemainingSeconds)
    } else {
        stringResource(R.string.shield_emergency_hold_idle)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.shield_emergency_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = stringResource(R.string.shield_emergency_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isHoldingUnlock) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isHoldingUnlock) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = holdButtonDescription }
                    .pointerInput(holdDurationMillis) {
                        detectTapGestures(
                            onPress = {
                                isPressing = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    if (isPressing) {
                                        isPressing = false
                                        onCancelHold()
                                    }
                                }
                            }
                        )
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = if (isHoldingUnlock) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = holdLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isHoldingUnlock) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textAlign = TextAlign.Center
                        )
                    }

                    LinearProgressIndicator(
                        progress = { holdProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PausedShieldContent(
    session: FocusShieldSession,
    remainingPauseMillis: Long,
    onResumeFocusNow: () -> Unit,
    onReturnToFocus: () -> Unit
) {
    Spacer(modifier = Modifier.height(12.dp))

    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.PauseCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp)
        )
    }

    Text(
        text = stringResource(R.string.shield_pause_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() }
    )

    Text(
        text = stringResource(R.string.shield_pause_subtitle, session.blockedAppName),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.shield_pause_remaining_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = FocusShieldFormatter.formatCountdown(remainingPauseMillis),
                style = TimerTextStyle,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onResumeFocusNow,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.shield_resume_focus_now),
                style = MaterialTheme.typography.titleMedium
            )
        }

        OutlinedButton(
            onClick = onReturnToFocus,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(stringResource(R.string.shield_return_to_focus))
        }
    }
}

@Composable
private fun CompletedShieldContent(
    session: FocusShieldSession,
    onReturnToFocus: () -> Unit
) {
    Spacer(modifier = Modifier.height(20.dp))

    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(48.dp)
        )
    }

    Text(
        text = stringResource(R.string.shield_completed_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() }
    )

    Text(
        text = session.taskTitle,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center
    )

    Text(
        text = stringResource(R.string.shield_completed_subtitle),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(8.dp))

    Button(
        onClick = onReturnToFocus,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Text(
            text = stringResource(R.string.shield_back_to_tasks),
            style = MaterialTheme.typography.titleMedium
        )
    }
}