package com.lumen.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.lumen.player.ui.theme.LocalLumenTokens

@Composable
fun LumenArtwork(
    artworkUri: String?,
    isVideo: Boolean = false,
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    // 占位背景随主题：浅色用浅灰紫渐变，深色保留原深蓝黑渐变。
    // 这样无封面歌曲在浅色主题下不再呈现突兀的黑块。
    val placeholderColors = if (tokens.isLight) {
        listOf(Color(0xFFEDE9F0), Color(0xFFE4DFE8), Color(0xFFDCD7E2))
    } else {
        listOf(Color(0xFF1D283A), Color(0xFF312238), Color(0xFF141822))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(placeholderColors)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = tokens.brandTint.copy(alpha = if (tokens.isLight) 0.55f else 0.35f),
            modifier = Modifier.size(22.dp)
        )
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun WaveformIndicator(
    isPlaying: Boolean,
    color: Color,
    barWidth: Dp = 2.5.dp,
    maxHeight: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val p1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val p2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(530, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val p3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3"
    )
    val p4 by transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(tween(390, easing = LinearEasing), RepeatMode.Reverse),
        label = "b4"
    )

    val ratios = if (isPlaying) listOf(p1, p2, p3, p4) else listOf(0.28f, 0.42f, 0.32f, 0.28f)

    Row(
        modifier = modifier.height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        ratios.forEach { r ->
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * r)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format("%02d:%02d", mins, secs)
    }
}
