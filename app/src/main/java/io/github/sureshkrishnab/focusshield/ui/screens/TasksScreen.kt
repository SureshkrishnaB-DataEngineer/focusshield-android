package io.github.sureshkrishnab.focusshield.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sureshkrishnab.focusshield.R
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.models.FocusWindowCalculator
import io.github.sureshkrishnab.focusshield.ui.components.FocusStatusBanner
import io.github.sureshkrishnab.focusshield.ui.components.TaskCard
import io.github.sureshkrishnab.focusshield.ui.components.TaskEditorBottomSheet
import io.github.sureshkrishnab.focusshield.viewmodels.TasksLoadState
import io.github.sureshkrishnab.focusshield.viewmodels.TasksUiState

@Composable
fun TasksScreen(
    uiState: TasksUiState,
    onAddTaskClick: () -> Unit,
    onEditTaskClick: (FocusTask) -> Unit,
    onToggleTaskCompleted: (Long) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onDismissEditor: () -> Unit,
    onSaveTask: (title: String, startTimeMillis: Long, durationMinutes: Int, isFocusEnabled: Boolean) -> Unit,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier,
    defaultLeadMinutes: Int = FocusWindowCalculator.DEFAULT_LEAD_MINUTES,
    defaultDurationMinutes: Int = FocusWindowCalculator.DEFAULT_DURATION_MINUTES,
    defaultFocusEnabled: Boolean = true,
    onActiveBannerClick: (() -> Unit)? = null,
    onClearCompletedTasks: (() -> Unit)? = null,
    showPermissionWarning: Boolean = false,
    onOpenSettingsClick: (() -> Unit)? = null
) {
    when (val loadState = uiState.loadState) {
        TasksLoadState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = stringResource(R.string.tasks_loading),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is TasksLoadState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = stringResource(loadState.messageResId),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = onRetryLoad) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }

        TasksLoadState.Ready -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 12.dp,
                    end = 16.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    Text(
                        text = stringResource(R.string.tasks_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .semantics { heading() }
                    )
                }

                item(key = "focus_banner") {
                    FocusStatusBanner(
                        bannerState = uiState.bannerState,
                        isOfflineMode = uiState.isOfflineMode,
                        onActiveBannerClick = onActiveBannerClick
                    )
                }

                if (showPermissionWarning && onOpenSettingsClick != null) {
                    item(key = "permission_warning") {
                        TasksPermissionWarningCard(onOpenSettingsClick = onOpenSettingsClick)
                    }
                }

                if (uiState.isEmpty) {
                    item(key = "empty_state") {
                        EmptyTasksCard(onAddTaskClick = onAddTaskClick)
                    }
                } else {
                    if (uiState.upcomingTasks.isNotEmpty()) {
                        item(key = "section_upcoming") {
                            SectionHeader(
                                text = stringResource(
                                    R.string.tasks_section_upcoming,
                                    uiState.upcomingTasks.size
                                )
                            )
                        }

                        items(
                            items = uiState.upcomingTasks,
                            key = { task -> "upcoming_${task.id}" }
                        ) { task ->
                            TaskCard(
                                task = task,
                                nowMillis = uiState.nowMillis,
                                onToggleCompleted = { onToggleTaskCompleted(task.id) },
                                onEdit = { onEditTaskClick(task) },
                                onDelete = { onDeleteTask(task.id) }
                            )
                        }
                    }

                    if (uiState.completedTasks.isNotEmpty()) {
                        item(key = "section_completed") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SectionHeader(
                                    text = stringResource(
                                        R.string.tasks_section_completed,
                                        uiState.completedTasks.size
                                    )
                                )
                                if (onClearCompletedTasks != null) {
                                    TextButton(onClick = onClearCompletedTasks) {
                                        Text(stringResource(R.string.tasks_clear_completed))
                                    }
                                }
                            }
                        }

                        items(
                            items = uiState.completedTasks,
                            key = { task -> "completed_${task.id}" }
                        ) { task ->
                            TaskCard(
                                task = task,
                                nowMillis = uiState.nowMillis,
                                onToggleCompleted = { onToggleTaskCompleted(task.id) },
                                onEdit = { onEditTaskClick(task) },
                                onDelete = { onDeleteTask(task.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.isEditorSheetOpen) {
        TaskEditorBottomSheet(
            editingTask = uiState.editingTask,
            nowMillis = uiState.nowMillis,
            onDismiss = onDismissEditor,
            onSave = onSaveTask,
            defaultLeadMinutes = defaultLeadMinutes,
            defaultDurationMinutes = defaultDurationMinutes,
            defaultFocusEnabled = defaultFocusEnabled
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(top = 8.dp, bottom = 2.dp)
            .semantics { heading() }
    )
}

@Composable
private fun EmptyTasksCard(onAddTaskClick: () -> Unit) {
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.TaskAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = stringResource(R.string.tasks_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.tasks_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(onClick = onAddTaskClick) {
                Text(stringResource(R.string.tasks_empty_action))
            }
        }
    }
}

@Composable
private fun TasksPermissionWarningCard(
    onOpenSettingsClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.tasks_permission_warning_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = stringResource(R.string.tasks_permission_warning_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            FilledTonalButton(onClick = onOpenSettingsClick) {
                Text(stringResource(R.string.focus_apps_permission_action))
            }
        }
    }
}