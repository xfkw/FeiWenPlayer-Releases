package com.lumen.player.ui.island

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.domain.model.IslandState
import com.lumen.player.player.PlaybackUiState
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.WaveformIndicator
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.i18n.localizedTag
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicTopIsland(
    playbackState: PlaybackUiState,
    isFavorite: Boolean,
    showMicroLyrics: Boolean,
    statusBarHidden: Boolean,
    onExpandCompactToCard: () -> Unit,
    onCollapseToCompact: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onOpenLyricsFullscreen: () -> Unit,
    onOpenVideoPlayer: () -> Unit,
    onOpenQueue: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = playbackState.currentItem ?: return
    if (playbackState.islandState == IslandState.HIDDEN || playbackState.islandState == IslandState.FULLSCREEN) {
        return
    }

    val spec = rememberCutoutIslandSpec()
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val isExpanded = playbackState.islandState == IslandState.EXPANDED

    val pillCorner by animateDpAsState(
        targetValue = if (isExpanded) 32.dp else 22.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "islandCorner"
    )

    val activeLyricText = playbackState.lyricsDoc?.lines
        ?.getOrNull(playbackState.activeLyricIndex)
        ?.text

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim when expanded so tapping outside collapses immediately
        if (isExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.54f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCollapseToCompact
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = spec.topInsetDp)
                .offset(x = if (isExpanded) 0.dp else spec.centerOffsetDp),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = isExpanded,
                transitionSpec = {
                    (fadeIn() + scaleIn(
                        initialScale = 0.84f,
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f),
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )) togetherWith (fadeOut() + scaleOut(
                        targetScale = 0.88f,
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    ))
                },
                label = "islandMode"
            ) { expanded ->
                if (!expanded) {
                    // COMPACT TOP PILL: symmetric balanced wings around centered camera cutout
                    val pillHeight = (spec.cutoutHeightDp - 8.dp).coerceIn(32.dp, 36.dp)
                    val cutoutGap = if (spec.alignment == CutoutAlignment.CENTERED) {
                        spec.cutoutWidthDp.coerceIn(22.dp, 118.dp) + 8.dp
                    } else {
                        6.dp
                    }
                    val accentColor = playbackState.fluidPalette.accent
                    val maxPillWidth = (spec.screenWidthDp - 24.dp)
                        .coerceIn(210.dp, if (statusBarHidden) 300.dp else 236.dp)
                    val availableForWings = (maxPillWidth - cutoutGap - 16.dp).coerceAtLeast(108.dp)
                    val wingWidth = (availableForWings / 2f)
                        .coerceIn(54.dp, if (statusBarHidden) 104.dp else 76.dp)
                    val displayMicroText = if (showMicroLyrics && !activeLyricText.isNullOrBlank()) {
                        activeLyricText
                    } else {
                        item.title
                    }

                    Box(
                        modifier = Modifier
                            .pointerInput(item.id, playbackState.isBackgroundVideoAudioMode) {
                                val touchSlop = viewConfiguration.touchSlop
                                val longPressTimeout = viewConfiguration.longPressTimeoutMillis
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val downTime = System.currentTimeMillis()
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    var dragging = false
                                    var longPressTriggered = false

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.first()
                                        if (!change.pressed) {
                                            if (!longPressTriggered) {
                                                if (!dragging) {
                                                    if (item.isVideo && !playbackState.isBackgroundVideoAudioMode) {
                                                        onOpenVideoPlayer()
                                                    } else {
                                                        onOpenFullscreen()
                                                    }
                                                } else if (kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy)) {
                                                    if (totalDx > 50f) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onPrev()
                                                    } else if (totalDx < -50f) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onNext()
                                                    }
                                                } else if (totalDy > 36f) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onExpandCompactToCard()
                                                }
                                            }
                                            break
                                        }

                                        val delta = change.position - change.previousPosition
                                        totalDx += delta.x
                                        totalDy += delta.y
                                        if (kotlin.math.abs(totalDx) > touchSlop || kotlin.math.abs(totalDy) > touchSlop) {
                                            dragging = true
                                            change.consume()
                                        } else if (!longPressTriggered && System.currentTimeMillis() - downTime >= longPressTimeout) {
                                            longPressTriggered = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onExpandCompactToCard()
                                        }
                                    }
                                }
                            }
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = maxPillWidth)
                                .height(pillHeight)
                                .shadow(
                                    elevation = 14.dp,
                                    shape = RoundedCornerShape(pillCorner),
                                    ambientColor = accentColor.copy(alpha = 0.35f),
                                    spotColor = accentColor.copy(alpha = 0.35f)
                                )
                                .clip(RoundedCornerShape(pillCorner))
                                .background(Color(0xF206070B))
                                .border(
                                    width = 0.9.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(LocalLumenTokens.current.textPrimary.copy(alpha = 0.26f), LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f))
                                    ),
                                    shape = RoundedCornerShape(pillCorner)
                                )
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            // Left Wing: Thumbnail + Media Type Icon + Status/Type Label
                            Row(
                                modifier = Modifier.width(wingWidth),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start
                            ) {
                                LumenArtwork(
                                    artworkUri = item.artworkUri,
                                    isVideo = item.isVideo,
                                    cornerRadius = 7.dp,
                                    modifier = Modifier.size(pillHeight - 10.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Icon(
                                    imageVector = if (item.isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                if (statusBarHidden && wingWidth >= 74.dp) {
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = if (item.isVideo) strings.mediaTypeVideo else strings.mediaTypeAudio,
                                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(Modifier.width(cutoutGap))

                            // Right Wing: Scrolling Title / Live Lyric + Waveform
                            Row(
                                modifier = Modifier.width(wingWidth),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = displayMicroText,
                                    color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.94f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .weight(1f)
                                        .basicMarquee(iterations = Int.MAX_VALUE)
                                        .padding(end = 5.dp)
                                )
                                WaveformIndicator(
                                    isPlaying = playbackState.isPlaying,
                                    color = tokens.accent,
                                    barWidth = 2.dp,
                                    maxHeight = 13.dp,
                                    modifier = Modifier.padding(end = 2.dp)
                                )
                            }
                        }
                    }
                } else {
                    // EXPANDED TOP FLOATING CARD
                    val palette = playbackState.fluidPalette
                    var dragUpY by remember { mutableFloatStateOf(0f) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .shadow(24.dp, RoundedCornerShape(pillCorner))
                            .clip(RoundedCornerShape(pillCorner))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        palette.primary.copy(alpha = 0.45f),
                                        Color(0xEE0E1118),
                                        palette.secondary.copy(alpha = 0.32f)
                                    )
                                )
                            )
                            .background(Color(0xD80A0C12))
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(LocalLumenTokens.current.textPrimary.copy(alpha = 0.30f), LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f))
                                ),
                                shape = RoundedCornerShape(pillCorner)
                            )
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragStart = { dragUpY = 0f },
                                    onVerticalDrag = { _, delta -> dragUpY += delta },
                                    onDragEnd = {
                                        if (dragUpY < -45f) {
                                            onCollapseToCompact()
                                        }
                                    }
                                )
                            }
                            .padding(
                                top = (spec.cutoutHeightDp + 6.dp).coerceAtLeast(22.dp),
                                start = 18.dp,
                                end = 18.dp,
                                bottom = 14.dp
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LumenArtwork(
                                artworkUri = item.artworkUri,
                                isVideo = item.isVideo,
                                cornerRadius = 12.dp,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clickable {
                                        onCollapseToCompact()
                                        onOpenFullscreen()
                                    }
                            )

                            Spacer(Modifier.width(12.dp))

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        onCollapseToCompact()
                                        onOpenFullscreen()
                                    }
                            ) {
                                Text(
                                    text = item.title,
                                    color = LocalLumenTokens.current.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${item.artist.localizedTag()} · ${item.audioSpecLabel}",
                                    color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.68f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            WaveformIndicator(
                                isPlaying = playbackState.isPlaying,
                                color = tokens.accent,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )

                            IconButton(onClick = onToggleFavorite) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = t("收藏"),
                                    tint = if (isFavorite) tokens.accent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f)
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Draggable Progress Bar inside Top Card
                        val duration = playbackState.durationMs.coerceAtLeast(1L)
                        var isSeeking by remember { mutableStateOf(false) }
                        var seekFraction by remember { mutableFloatStateOf(0f) }
                        val fraction = if (isSeeking) {
                            seekFraction
                        } else {
                            (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                        }

                        Slider(
                            value = fraction,
                            onValueChange = {
                                isSeeking = true
                                seekFraction = it
                            },
                            onValueChangeFinished = {
                                onSeekTo((seekFraction * duration).toLong())
                                isSeeking = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = LocalLumenTokens.current.textPrimary,
                                activeTrackColor = tokens.accent,
                                inactiveTrackColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.18f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatTimeMs(if (isSeeking) (seekFraction * duration).toLong() else playbackState.positionMs),
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.55f),
                                fontSize = 10.5.sp
                            )
                            Text(
                                text = formatTimeMs(duration),
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.55f),
                                fontSize = 10.5.sp
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.12f))
                                        .clickable {
                                            onCollapseToCompact()
                                            onOpenLyricsFullscreen()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lyrics,
                                            contentDescription = strings.islandLyrics,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.islandLyrics, color = LocalLumenTokens.current.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                if (item.isVideo) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(tokens.accent.copy(alpha = 0.22f))
                                            .clickable {
                                                onCollapseToCompact()
                                                onOpenVideoPlayer()
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.VideoLibrary,
                                                contentDescription = strings.switchToVideo,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.returnToVideoShort, color = LocalLumenTokens.current.textPrimary, fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                IconButton(onClick = onPrev) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = strings.islandPrev, tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                                IconButton(
                                    onClick = onTogglePlayPause,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(LocalLumenTokens.current.textPrimary)
                                ) {
                                    Icon(
                                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = strings.playOrPause,
                                        tint = Color.Black,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                IconButton(onClick = onNext) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = strings.islandNext, tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                            }

                            IconButton(onClick = {
                                onCollapseToCompact()
                                onOpenQueue()
                            }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = strings.islandQueue,
                                    tint = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
