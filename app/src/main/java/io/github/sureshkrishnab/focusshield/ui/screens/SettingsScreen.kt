package io.github.sureshkrishnab.focusshield.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sureshkrishnab.focusshield.R
import io.github.sureshkrishnab.focusshield.models.AppThemeMode
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusSettings
import io.github.sureshkrishnab.focusshield.models.FocusSettingsOptions
import io.github.sureshkrishnab.focusshield.viewmodels.SettingsLoadState
import io.github.sureshkrishnab.focusshield.viewmodels.SettingsUiState

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onSelectLeadMinutes: (Int) -> Unit,
    onSelectDurationMinutes: (Int) -> Unit,
    onToggleAutoEnableFocus: (Boolean) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier,
    onPreviewFocusShieldClick: () -> Unit = {},
    onRequestNotificationPermission: () -> Unit = {},
    onOpenBatteryOptimizationSettings: () -> Unit = {},
    onOpenAppInfoSettings: () -> Unit = {},
    onExportBackupClick: () -> Unit = {},
    onRestoreBackupClick: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {}
) {
    when (val loadState = uiState.loadState) {
        SettingsLoadState.Loading -> {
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
                        text = stringResource(R.string.settings_loading),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is SettingsLoadState.Error -> {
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

        SettingsLoadState.Ready -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 12.dp,
                    end = 16.dp,
                    bottom = 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "header") {
                    Text(
                        text = stringResource(R.string.settings_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .semantics { heading() }
                    )
                }

                item(key = "permissions_section") {
                    SettingsSectionTitle(text = stringResource(R.string.settings_section_permissions))
                }

                item(key = "permissions_card") {
                    PermissionsCard(
                        permissionsState = uiState.permissionsState,
                        onOpenUsageAccessSettings = onOpenUsageAccessSettings,
                        onOpenOverlaySettings = onOpenOverlaySettings,
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onOpenBatteryOptimizationSettings = onOpenBatteryOptimizationSettings
                    )
                }

                item(key = "sideload_guide_card") {
                    SideloadGuideCard(onOpenAppInfoSettings = onOpenAppInfoSettings)
                }

                item(key = "preview_shield_card") {
                    PreviewShieldCard(
                        blockedTodayCount = uiState.blockedTodayCount,
                        onPreviewFocusShieldClick = onPreviewFocusShieldClick
                    )
                }

                item(key = "focus_defaults_section") {
                    SettingsSectionTitle(text = stringResource(R.string.settings_section_focus_defaults))
                }

                item(key = "focus_defaults_card") {
                    FocusDefaultsCard(
                        settings = uiState.settings,
                        onSelectLeadMinutes = onSelectLeadMinutes,
                        onSelectDurationMinutes = onSelectDurationMinutes,
                        onToggleAutoEnableFocus = onToggleAutoEnableFocus
                    )
                }

                item(key = "appearance_section") {
                    SettingsSectionTitle(text = stringResource(R.string.settings_section_appearance))
                }

                item(key = "appearance_card") {
                    AppearanceCard(
                        selectedTheme = uiState.settings.themeMode,
                        onSelectThemeMode = onSelectThemeMode
                    )
                }

                item(key = "backup_section") {
                    SettingsSectionTitle(text = stringResource(R.string.settings_section_backup))
                }

                item(key = "backup_card") {
                    BackupRestoreCard(
                        onExportBackupClick = onExportBackupClick,
                        onRestoreBackupClick = onRestoreBackupClick
                    )
                }

                item(key = "about_section") {
                    SettingsSectionTitle(text = stringResource(R.string.settings_section_about))
                }

                item(key = "about_card") {
                    AboutPrivacyCard(
                        appVersionName = uiState.appVersionName,
                        onOpenPrivacyPolicy = onOpenPrivacyPolicy
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(top = 4.dp)
            .semantics { heading() }
    )
}

@Composable
private fun PreviewShieldCard(
    blockedTodayCount: Int,
    onPreviewFocusShieldClick: () -> Unit
) {
    val blockedText = when (blockedTodayCount) {
        0 -> stringResource(R.string.settings_blocked_today_zero)
        1 -> stringResource(R.string.settings_blocked_today_one)
        else -> stringResource(R.string.settings_blocked_today_many, blockedTodayCount)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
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
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.settings_preview_shield_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            ) {
                Text(
                    text = blockedText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Text(
                text = stringResource(R.string.settings_preview_shield_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Button(onClick = onPreviewFocusShieldClick) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.settings_preview_shield_action))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionsCard(
    permissionsState: BlockingPermissionsState,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit
) {
    val statusBadgeContainer = if (permissionsState.isReady) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val statusBadgeContent = if (permissionsState.isReady) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = statusBadgeContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (permissionsState.isReady) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.Warning
                        },
                        contentDescription = null,
                        tint = statusBadgeContent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (permissionsState.isReady) {
                            stringResource(R.string.settings_permissions_ready_badge)
                        } else {
                            stringResource(R.string.settings_permissions_missing_badge)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = statusBadgeContent
                    )
                }
            }

            PermissionItemRow(
                icon = Icons.Rounded.Assessment,
                title = stringResource(R.string.settings_perm_usage_title),
                description = stringResource(R.string.settings_perm_usage_desc),
                isGranted = permissionsState.hasUsageAccess,
                onActionClick = onOpenUsageAccessSettings
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            PermissionItemRow(
                icon = Icons.Rounded.Layers,
                title = stringResource(R.string.settings_perm_overlay_title),
                description = stringResource(R.string.settings_perm_overlay_desc),
                isGranted = permissionsState.hasOverlayPermission,
                onActionClick = onOpenOverlaySettings
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            PermissionItemRow(
                icon = Icons.Rounded.Notifications,
                title = stringResource(R.string.settings_perm_notifications_title),
                description = stringResource(R.string.settings_perm_notifications_desc),
                isGranted = permissionsState.hasNotificationPermission,
                onActionClick = onRequestNotificationPermission
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            PermissionItemRow(
                icon = Icons.Rounded.BatterySaver,
                title = stringResource(R.string.settings_perm_battery_title),
                description = stringResource(R.string.settings_perm_battery_desc),
                isGranted = permissionsState.isIgnoringBatteryOptimizations,
                onActionClick = onOpenBatteryOptimizationSettings,
                grantedBadgeText = stringResource(R.string.settings_perm_battery_unrestricted),
                notGrantedBadgeText = stringResource(R.string.settings_perm_battery_optimized),
                actionTextOverride = stringResource(R.string.settings_perm_battery_action)
            )

            Text(
                text = stringResource(R.string.settings_perm_refresh_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionItemRow(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    onActionClick: () -> Unit,
    grantedBadgeText: String? = null,
    notGrantedBadgeText: String? = null,
    actionTextOverride: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (isGranted) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
            ) {
                Text(
                    text = if (isGranted) {
                        grantedBadgeText ?: stringResource(R.string.settings_perm_status_granted)
                    } else {
                        notGrantedBadgeText ?: stringResource(R.string.settings_perm_status_not_granted)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isGranted) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (isGranted) {
            TextButton(onClick = onActionClick) {
                Text(actionTextOverride ?: stringResource(R.string.settings_perm_action_manage))
            }
        } else {
            FilledTonalButton(onClick = onActionClick) {
                Text(actionTextOverride ?: stringResource(R.string.settings_perm_action_grant))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusDefaultsCard(
    settings: FocusSettings,
    onSelectLeadMinutes: (Int) -> Unit,
    onSelectDurationMinutes: (Int) -> Unit,
    onToggleAutoEnableFocus: (Boolean) -> Unit
) {
    val switchDescription = stringResource(R.string.settings_auto_enable_cd)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_default_lead_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.settings_default_lead_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusSettingsOptions.leadTimeOptions.forEach { minutes ->
                        val selected = settings.defaultLeadMinutes == minutes
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectLeadMinutes(minutes) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            label = {
                                Text(stringResource(R.string.settings_lead_chip, minutes))
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_default_duration_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusSettingsOptions.durationOptions.forEach { minutes ->
                        val selected = settings.defaultDurationMinutes == minutes
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDurationMinutes(minutes) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            label = {
                                Text(stringResource(R.string.editor_duration_chip, minutes))
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_auto_enable_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_auto_enable_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.autoEnableFocusForNewTasks,
                    onCheckedChange = onToggleAutoEnableFocus,
                    modifier = Modifier.semantics {
                        contentDescription = switchDescription
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceCard(
    selectedTheme: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_theme_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.settings_theme_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeChip(
                    label = stringResource(R.string.settings_theme_system),
                    icon = Icons.Rounded.SettingsBrightness,
                    selected = selectedTheme == AppThemeMode.SYSTEM,
                    onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) }
                )
                ThemeChip(
                    label = stringResource(R.string.settings_theme_light),
                    icon = Icons.Rounded.LightMode,
                    selected = selectedTheme == AppThemeMode.LIGHT,
                    onClick = { onSelectThemeMode(AppThemeMode.LIGHT) }
                )
                ThemeChip(
                    label = stringResource(R.string.settings_theme_dark),
                    icon = Icons.Rounded.DarkMode,
                    selected = selectedTheme == AppThemeMode.DARK,
                    onClick = { onSelectThemeMode(AppThemeMode.DARK) }
                )
            }
        }
    }
}

@Composable
private fun ThemeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        label = { Text(label) }
    )
}

@Composable
private fun AboutPrivacyCard(
    appVersionName: String,
    onOpenPrivacyPolicy: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.settings_about_version, appVersionName),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_about_offline_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Text(
                text = stringResource(R.string.settings_about_privacy_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                )
                Text(
                    text = stringResource(R.string.settings_about_emergency_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TextButton(onClick = onOpenPrivacyPolicy) {
                Text(stringResource(R.string.settings_privacy_policy_action))
            }
        }
    }
}

@Composable
private fun SideloadGuideCard(
    onOpenAppInfoSettings: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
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
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.settings_sideload_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = stringResource(R.string.settings_sideload_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            TextButton(onClick = onOpenAppInfoSettings) {
                Text(stringResource(R.string.settings_sideload_action))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackupRestoreCard(
    onExportBackupClick: () -> Unit,
    onRestoreBackupClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_backup_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.settings_backup_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(onClick = onExportBackupClick) {
                    Icon(
                        imageVector = Icons.Rounded.Upload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.settings_backup_export))
                }
                OutlinedButton(onClick = onRestoreBackupClick) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.settings_backup_restore))
                }
            }
        }
    }
}