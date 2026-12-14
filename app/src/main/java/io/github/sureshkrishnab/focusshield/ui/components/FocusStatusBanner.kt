package io.github.sureshkrishnab.focusshield.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sureshkrishnab.focusshield.R
import io.github.sureshkrishnab.focusshield.models.FocusBannerState

@Composable
fun FocusStatusBanner(
    bannerState: FocusBannerState,
    isOfflineMode: Boolean,
    modifier: Modifier = Modifier,
    onActiveBannerClick: (() -> Unit)? = null
) {
    val containerColor = when (bannerState) {
        is FocusBannerState.Active -> MaterialTheme.colorScheme.secondaryContainer
        is FocusBannerState.Upcoming -> MaterialTheme.colorScheme.primaryContainer
        FocusBannerState.None -> MaterialTheme.colorScheme.surfaceVariant
    }

    val contentColor = when (bannerState) {
        is FocusBannerState.Active -> MaterialTheme.colorScheme.onSecondaryContainer
        is FocusBannerState.Upcoming -> MaterialTheme.colorScheme.onPrimaryContainer
        FocusBannerState.None -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val icon = when (bannerState) {
        is FocusBannerState.Active -> Icons.Rounded.Shield
        is FocusBannerState.Upcoming -> Icons.Rounded.Schedule
        FocusBannerState.None -> Icons.Rounded.Shield
    }

    val badgeText = when (bannerState) {
        is FocusBannerState.Active -> stringResource(R.string.banner_active_badge)
        is FocusBannerState.Upcoming -> stringResource(R.string.banner_upcoming_badge)
        FocusBannerState.None -> null
    }

    val titleText = when (bannerState) {
        is FocusBannerState.Active -> stringResource(
            R.string.banner_active_title,
            bannerState.remainingMinutes
        )
        is FocusBannerState.Upcoming -> stringResource(
            R.string.banner_upcoming_title,
            bannerState.startsInMinutes
        )
        FocusBannerState.None -> stringResource(R.string.banner_idle_title)
    }

    val subtitleText = when (bannerState) {
        is FocusBannerState.Active -> stringResource(
            R.string.banner_active_subtitle,
            bannerState.taskTitle
        )
        is FocusBannerState.Upcoming -> stringResource(
            R.string.banner_upcoming_subtitle,
            bannerState.taskTitle
        )
        FocusBannerState.None -> stringResource(R.string.banner_idle_subtitle)
    }

    val isActiveClickable = bannerState is FocusBannerState.Active && onActiveBannerClick != null

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isActiveClickable) {
                    Modifier.clickable(onClick = onActiveBannerClick!!)
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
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
                    imageVector = icon,
                    contentDescription = stringResource(R.string.banner_icon_cd),
                    tint = contentColor,
                    modifier = Modifier.size(22.dp)
                )
                if (badgeText != null) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor
                    )
                }
            }

            Text(
                text = titleText,
                style = MaterialTheme.typography.titleLarge,
                color = contentColor
            )

            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor
            )

            if (isActiveClickable) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.banner_active_tap_hint),
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isOfflineMode) {
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.banner_offline_chip),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}