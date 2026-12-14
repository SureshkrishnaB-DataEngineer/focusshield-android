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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import io.github.sureshkrishnab.focusshield.ui.components.FocusAppRow
import io.github.sureshkrishnab.focusshield.viewmodels.FocusAppsLoadState
import io.github.sureshkrishnab.focusshield.viewmodels.FocusAppsUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusAppsScreen(
    uiState: FocusAppsUiState,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onToggleBlockedOnly: () -> Unit,
    onClearFilters: () -> Unit,
    onToggleAppBlocked: (String) -> Unit,
    onToggleAllPopular: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier,
    loadRealIcons: Boolean = true
) {
    when (val loadState = uiState.loadState) {
        FocusAppsLoadState.Loading -> {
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
                        text = stringResource(R.string.focus_apps_loading),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is FocusAppsLoadState.Error -> {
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

        FocusAppsLoadState.Ready -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 12.dp,
                    end = 16.dp,
                    bottom = 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    Text(
                        text = stringResource(R.string.focus_apps_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .semantics { heading() }
                    )
                }

                if (!uiState.permissionsState.isReady) {
                    item(key = "permissions_banner") {
                        MissingPermissionsBanner(onOpenSettingsClick = onOpenSettingsClick)
                    }
                }

                item(key = "summary_and_filter") {
                    SummaryAndFilterBar(
                        totalBlockedCount = uiState.totalBlockedCount,
                        showBlockedOnly = uiState.showBlockedOnly,
                        onToggleBlockedOnly = onToggleBlockedOnly
                    )
                }

                item(key = "search_bar") {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(stringResource(R.string.focus_apps_search_placeholder))
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = onClearSearch) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(
                                            R.string.focus_apps_search_clear_cd
                                        )
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!uiState.hasVisibleApps) {
                    item(key = "empty_state") {
                        EmptyAppsCard(
                            isFiltering = uiState.isFiltering,
                            onClearFilters = onClearFilters
                        )
                    }
                } else {
                    if (uiState.popularApps.isNotEmpty()) {
                        item(key = "section_popular") {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.focus_apps_section_popular,
                                        uiState.popularApps.size
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(vertical = 8.dp)
                                        .semantics { heading() }
                                )

                                TextButton(onClick = onToggleAllPopular) {
                                    Text(
                                        text = if (uiState.areAllPopularBlocked) {
                                            stringResource(R.string.focus_apps_unblock_popular)
                                        } else {
                                            stringResource(R.string.focus_apps_block_all_popular)
                                        }
                                    )
                                }
                            }
                        }

                        items(
                            items = uiState.popularApps,
                            key = { app -> "popular_${app.packageName}" }
                        ) { app ->
                            FocusAppRow(
                                app = app,
                                onToggleBlocked = { onToggleAppBlocked(app.packageName) },
                                loadRealIcon = loadRealIcons
                            )
                        }
                    }

                    if (uiState.otherApps.isNotEmpty()) {
                        item(key = "section_other") {
                            Text(
                                text = stringResource(
                                    R.string.focus_apps_section_other,
                                    uiState.otherApps.size
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 8.dp, bottom = 2.dp)
                                    .semantics { heading() }
                            )
                        }

                        items(
                            items = uiState.otherApps,
                            key = { app -> "other_${app.packageName}" }
                        ) { app ->
                            FocusAppRow(
                                app = app,
                                onToggleBlocked = { onToggleAppBlocked(app.packageName) },
                                loadRealIcon = loadRealIcons
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingPermissionsBanner(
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
                    text = stringResource(R.string.focus_apps_permission_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Text(
                text = stringResource(R.string.focus_apps_permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            FilledTonalButton(onClick = onOpenSettingsClick) {
                Text(stringResource(R.string.focus_apps_permission_action))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryAndFilterBar(
    totalBlockedCount: Int,
    showBlockedOnly: Boolean,
    onToggleBlockedOnly: () -> Unit
) {
    val summaryText = when (totalBlockedCount) {
        0 -> stringResource(R.string.focus_apps_summary_zero)
        1 -> stringResource(R.string.focus_apps_summary_one)
        else -> stringResource(R.string.focus_apps_summary_many, totalBlockedCount)
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = summaryText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        FilterChip(
            selected = showBlockedOnly,
            onClick = onToggleBlockedOnly,
            leadingIcon = if (showBlockedOnly) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                null
            },
            label = { Text(stringResource(R.string.focus_apps_filter_blocked_only)) }
        )
    }
}

@Composable
private fun EmptyAppsCard(
    isFiltering: Boolean,
    onClearFilters: () -> Unit
) {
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
                imageVector = if (isFiltering) Icons.Rounded.SearchOff else Icons.Rounded.Apps,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = stringResource(R.string.focus_apps_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isFiltering) {
                    stringResource(R.string.focus_apps_empty_filter_subtitle)
                } else {
                    stringResource(R.string.focus_apps_empty_all_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (isFiltering) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(onClick = onClearFilters) {
                    Text(stringResource(R.string.focus_apps_clear_filters))
                }
            }
        }
    }
}