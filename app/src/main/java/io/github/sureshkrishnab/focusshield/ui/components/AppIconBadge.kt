package io.github.sureshkrishnab.focusshield.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import io.github.sureshkrishnab.focusshield.models.AppCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class FallbackBadgeStyle(
    val backgroundColor: Color,
    val iconTint: Color,
    val icon: ImageVector
)

@Composable
fun AppIconBadge(
    packageName: String,
    category: AppCategory,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    loadRealIcon: Boolean = true
) {
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(48) }

    var realIconBitmap by remember(packageName, loadRealIcon) {
        mutableStateOf<ImageBitmap?>(null)
    }

    LaunchedEffect(packageName, loadRealIcon, iconPx) {
        if (!loadRealIcon) {
            realIconBitmap = null
            return@LaunchedEffect
        }
        realIconBitmap = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                drawable.toBitmap(width = iconPx, height = iconPx).asImageBitmap()
            }.getOrNull()
        }
    }

    val shape = RoundedCornerShape(12.dp)
    val bitmap = realIconBitmap

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        val style = fallbackStyleFor(
            packageName = packageName,
            category = category,
            defaultContainer = MaterialTheme.colorScheme.primaryContainer,
            defaultContent = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(style.backgroundColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = style.iconTint,
                modifier = Modifier.size(size * 0.54f)
            )
        }
    }
}

private fun fallbackStyleFor(
    packageName: String,
    category: AppCategory,
    defaultContainer: Color,
    defaultContent: Color
): FallbackBadgeStyle {
    return when (packageName) {
        "com.instagram.android" -> FallbackBadgeStyle(
            backgroundColor = Color(0xFFE1306C),
            iconTint = Color.White,
            icon = Icons.Rounded.PhotoCamera
        )
        "com.google.android.youtube" -> FallbackBadgeStyle(
            backgroundColor = Color(0xFFE53935),
            iconTint = Color.White,
            icon = Icons.Rounded.PlayArrow
        )
        "com.netflix.mediaclient" -> FallbackBadgeStyle(
            backgroundColor = Color(0xFFB71C1C),
            iconTint = Color.White,
            icon = Icons.Rounded.Movie
        )
        "com.amazon.avod.thirdpartyclient" -> FallbackBadgeStyle(
            backgroundColor = Color(0xFF0088CC),
            iconTint = Color.White,
            icon = Icons.Rounded.LiveTv
        )
        "in.startv.hotstar" -> FallbackBadgeStyle(
            backgroundColor = Color(0xFF1F4B99),
            iconTint = Color.White,
            icon = Icons.Rounded.Star
        )
        "com.twitter.android" -> FallbackBadgeStyle(
            backgroundColor = Color(0xFF23252D),
            iconTint = Color.White,
            icon = Icons.Rounded.Tag
        )
        "com.snapchat.android" -> FallbackBadgeStyle(
            backgroundColor = Color(0xFFC99700),
            iconTint = Color.White,
            icon = Icons.Rounded.ChatBubble
        )
        "com.whatsapp" -> FallbackBadgeStyle(
            backgroundColor = Color(0xFF1F9D55),
            iconTint = Color.White,
            icon = Icons.Rounded.Forum
        )
        "com.spotify.music" -> FallbackBadgeStyle(
            backgroundColor = Color(0xFF1DB954),
            iconTint = Color.White,
            icon = Icons.Rounded.MusicNote
        )
        else -> when (category) {
            AppCategory.SOCIAL -> FallbackBadgeStyle(
                backgroundColor = Color(0xFF3F51B5),
                iconTint = Color.White,
                icon = Icons.Rounded.Groups
            )
            AppCategory.VIDEO -> FallbackBadgeStyle(
                backgroundColor = Color(0xFFD84315),
                iconTint = Color.White,
                icon = Icons.Rounded.PlayCircle
            )
            AppCategory.GAMES -> FallbackBadgeStyle(
                backgroundColor = Color(0xFF6A1B9A),
                iconTint = Color.White,
                icon = Icons.Rounded.SportsEsports
            )
            AppCategory.SHOPPING -> FallbackBadgeStyle(
                backgroundColor = Color(0xFF00897B),
                iconTint = Color.White,
                icon = Icons.Rounded.ShoppingBag
            )
            AppCategory.OTHER -> FallbackBadgeStyle(
                backgroundColor = defaultContainer,
                iconTint = defaultContent,
                icon = Icons.Rounded.Apps
            )
        }
    }
}