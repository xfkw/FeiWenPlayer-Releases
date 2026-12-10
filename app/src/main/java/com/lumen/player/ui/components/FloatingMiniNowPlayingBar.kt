package com.lumen.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.player.PlaybackUiState
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.i18n.localizedTag
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingMiniNowPlayingBar(
    state: PlaybackUiState,
    onClickBar: () -> Unit,
    onOpenVideoView: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = state.currentItem ?: return
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current

    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var accumDx by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (tokens.isLight) Color(0xFFFFFFFF) else Color(0xFF0E1119))
            .pointerInput(item.id) {
                detectHorizontalDragGestures(
                    onDragStart = { accumDx = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        accumDx += dragAmount
                    },
                    onDragEnd = {
                        when {
                            accumDx < -70f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            }
                            accumDx > 70f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrev()
                            }
                        }
                        accumDx = 0f
                    },
                    onDragCancel = { accumDx = 0f }
                )
            }
            .bouncyClickable(pressedScale = 0.99f, onClick = onClickBar)
    ) {
        HorizontalDivider(color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f), thickness = 0.5.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: 30dp thumbnail with tiny corner media-type badge
            Box(modifier = Modifier.size(30.dp)) {
                LumenArtwork(
                    artworkUri = item.artworkUri,
                    isVideo = item.isVideo,
                    cornerRadius = if (item.isVideo) 7.dp else 15.dp,
                    modifier = Modifier.size(30.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0D14))
                        .border(0.6.dp, tokens.accent.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(8.dp)
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            // Center: ultra-clean single-line scrolling title (+ type badge or artist)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (item.isVideo) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(tokens.accent.copy(alpha = 0.18f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = strings.mediaTypeVideo,
                            color = tokens.accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                val titleLine = if (!item.isVideo && item.artist != "未知艺术家" && item.artist.isNotBlank()) {
                    "${item.title} · ${item.artist.localizedTag()}"
                } else {
                    item.title
                }
                Text(
                    text = titleLine,
                    color = LocalLumenTokens.current.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(iterations = Int.MAX_VALUE)
                )
            }

            Spacer(Modifier.width(10.dp))

            // Right: optional quick video view icon + circular-progress Play/Pause + SkipNext
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.isVideo) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(tokens.accent.copy(alpha = 0.16f))
                            .bouncyClickable(onClick = onOpenVideoView),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = strings.returnToVideoShort,
                            tint = tokens.accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Play/Pause button with integrated circular progress ring
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .bouncyClickable(pressedScale = 0.88f, hapticFeedback = true, onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(28.dp)) {
                        val strokePx = 2.dp.toPx()
                        drawArc(
                            color = tokens.strongFill,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        if (progress > 0f) {
                            drawArc(
                                color = tokens.accent,
                                startAngle = -90f,
                                sweepAngle = progress * 360f,
                                useCenter = false,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = strings.playOrPause,
                        tint = LocalLumenTokens.current.iconTint,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .bouncyClickable(pressedScale = 0.88f, onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = strings.islandNext,
                        tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.88f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
