package io.github.sureshkrishnab.focusshield.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sureshkrishnab.focusshield.R
import io.github.sureshkrishnab.focusshield.models.FocusSettingsOptions
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.models.FocusWindowCalculator
import java.util.Calendar
import java.util.Date

private enum class StartTimePreset {
    IN_15_MIN,
    IN_1_HOUR,
    CUSTOM
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorBottomSheet(
    editingTask: FocusTask?,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onSave: (title: String, startTimeMillis: Long, durationMinutes: Int, isFocusEnabled: Boolean) -> Unit,
    defaultLeadMinutes: Int = FocusWindowCalculator.DEFAULT_LEAD_MINUTES,
    defaultDurationMinutes: Int = FocusWindowCalculator.DEFAULT_DURATION_MINUTES,
    defaultFocusEnabled: Boolean = true
) {
    val minuteMs = 60_000L
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeLeadMinutes = editingTask?.leadMinutes ?: defaultLeadMinutes

    var title by remember(editingTask?.id) {
        mutableStateOf(editingTask?.title.orEmpty())
    }
    var showTitleError by remember(editingTask?.id) {
        mutableStateOf(false)
    }
    var selectedPreset by remember(editingTask?.id) {
        mutableStateOf(
            if (editingTask == null) StartTimePreset.IN_15_MIN else StartTimePreset.CUSTOM
        )
    }
    var selectedStartMillis by remember(editingTask?.id) {
        mutableLongStateOf(editingTask?.startTimeMillis ?: (nowMillis + 15 * minuteMs))
    }
    var selectedDurationMinutes by remember(editingTask?.id, defaultDurationMinutes) {
        mutableIntStateOf(editingTask?.durationMinutes ?: defaultDurationMinutes)
    }
    var isFocusEnabled by remember(editingTask?.id, defaultFocusEnabled) {
        mutableStateOf(editingTask?.isFocusEnabled ?: defaultFocusEnabled)
    }
    var showTimePickerDialog by remember { mutableStateOf(false) }

    val formattedSelectedTime = remember(selectedStartMillis, context) {
        DateFormat.getTimeFormat(context).format(Date(selectedStartMillis))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (editingTask == null) {
                    stringResource(R.string.editor_add_title)
                } else {
                    stringResource(R.string.editor_edit_title)
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (showTitleError && it.isNotBlank()) {
                        showTitleError = false
                    }
                },
                label = { Text(stringResource(R.string.editor_title_label)) },
                placeholder = { Text(stringResource(R.string.editor_title_placeholder)) },
                singleLine = true,
                isError = showTitleError,
                supportingText = if (showTitleError) {
                    { Text(stringResource(R.string.editor_title_error)) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.editor_start_time_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedPreset == StartTimePreset.IN_15_MIN,
                        onClick = {
                            selectedPreset = StartTimePreset.IN_15_MIN
                            selectedStartMillis = nowMillis + (15 * minuteMs)
                        },
                        label = { Text(stringResource(R.string.editor_start_in_15m)) }
                    )
                    FilterChip(
                        selected = selectedPreset == StartTimePreset.IN_1_HOUR,
                        onClick = {
                            selectedPreset = StartTimePreset.IN_1_HOUR
                            selectedStartMillis = nowMillis + (60 * minuteMs)
                        },
                        label = { Text(stringResource(R.string.editor_start_in_1h)) }
                    )
                    FilterChip(
                        selected = selectedPreset == StartTimePreset.CUSTOM,
                        onClick = { showTimePickerDialog = true },
                        label = { Text(stringResource(R.string.editor_start_custom)) }
                    )
                }

                Text(
                    text = stringResource(R.string.editor_selected_time, formattedSelectedTime),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.editor_duration_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusSettingsOptions.durationOptions.forEach { minutes ->
                        FilterChip(
                            selected = selectedDurationMinutes == minutes,
                            onClick = { selectedDurationMinutes = minutes },
                            label = {
                                Text(stringResource(R.string.editor_duration_chip, minutes))
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.editor_focus_toggle_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            R.string.editor_focus_toggle_subtitle,
                            activeLeadMinutes
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isFocusEnabled,
                    onCheckedChange = { isFocusEnabled = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val cleaned = title.trim()
                        if (cleaned.isEmpty()) {
                            showTitleError = true
                        } else {
                            onSave(
                                cleaned,
                                selectedStartMillis,
                                selectedDurationMinutes,
                                isFocusEnabled
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showTimePickerDialog) {
        val initialCalendar = remember(selectedStartMillis) {
            Calendar.getInstance().apply { timeInMillis = selectedStartMillis }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = initialCalendar.get(Calendar.HOUR_OF_DAY),
            initialMinute = initialCalendar.get(Calendar.MINUTE),
            is24Hour = DateFormat.is24HourFormat(context)
        )

        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = { Text(stringResource(R.string.editor_time_picker_title)) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = Calendar.getInstance().apply {
                            timeInMillis = nowMillis
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                            if (timeInMillis <= nowMillis) {
                                add(Calendar.DAY_OF_YEAR, 1)
                            }
                        }
                        selectedStartMillis = picked.timeInMillis
                        selectedPreset = StartTimePreset.CUSTOM
                        showTimePickerDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}