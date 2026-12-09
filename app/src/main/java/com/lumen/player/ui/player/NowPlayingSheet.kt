package com.lumen.player.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.data.local.TrackSwitchAnimationStyle
import com.lumen.player.domain.model.LyricCandidate
import com.lumen.player.domain.model.RepeatMode
import com.lumen.player.player.PlaybackUiState
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.WaveformIndicator
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.theme.FluidShaderBackground
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
    state: PlaybackUiState,
    isFavorite: Boolean,
    showTranslation: Boolean,
    lyricsFontScale: Float,
    startInLyricsMode: Boolean,
    startWithQueueOpen: Boolean,
    useVinylMode: Boolean,
    trackSwitchAnim: TrackSwitchAnimationStyle = TrackSwitchAnimationStyle.DIRECTIONAL_SLIDE,
    playCount: Int,
    topSafePadding: Dp,
    onCollapse: () -> Unit,
    onToggleVinylMode: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onSearchLyrics: (String) -> Unit,
    onApplyLyricCandidate: (LyricCandidate) -> Unit,
    onShiftLyricsOffset: (Long) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onSelectEqPreset: (Int) -> Unit,
    onSwitchToVideo: () -> Unit
) {
    val item = state.currentItem ?: return
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current

    var isLyricsMode by remember(startInLyricsMode) { mutableStateOf(startInLyricsMode) }
    var showQueueSheet by remember(startWithQueueOpen) { mutableStateOf(startWithQueueOpen) }
    var showInfoAndLyricsSheet by remember { mutableStateOf(false) }
    var showTimerEqSheet by remember { mutableStateOf(false) }
    var dragDownOffset by remember { mutableFloatStateOf(0f) }

    var prevIndex by remember { mutableStateOf(state.currentIndex) }
    var switchDirection by remember { mutableStateOf(1) }
    LaunchedEffect(state.currentIndex) {
        if (state.currentIndex != prevIndex) {
            switchDirection = if (state.currentIndex > prevIndex || (prevIndex > 2 && state.currentIndex == 0)) 1 else -1
            prevIndex = state.currentIndex
        }
    }

    val prevItem = if (state.queue.size > 1) {
        state.queue.getOrNull(if (state.currentIndex > 0) state.currentIndex - 1 else state.queue.lastIndex)
    } else null
    val nextItem = if (state.queue.size > 1) {
        state.queue.getOrNull(if (state.currentIndex < state.queue.lastIndex) state.currentIndex + 1 else 0)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topSafePadding)
                .graphicsLayer {
                    translationY = dragDownOffset.coerceAtLeast(0f)
                }
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                FluidShaderBackground(
                    palette = state.fluidPalette,
                    isPlaying = state.isPlaying
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    // Drag handle + Spec Pill + Vinyl toggle / Mini Lyrics Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragDownOffset > 150f) {
                                            onCollapse()
                                        }
                                        dragDownOffset = 0f
                                    },
                                    onDragCancel = { dragDownOffset = 0f },
                                    onVerticalDrag = { _, delta ->
                                        dragDownOffset = (dragDownOffset + delta).coerceAtLeast(0f)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(4.5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.36f))
                                    .clickable(onClick = onCollapse)
                            )
                            Spacer(Modifier.height(10.dp))

                            if (!isLyricsMode) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = state.onlineTrackInfo?.releaseYear?.let {
                                                "${item.audioSpecLabel} · $it"
                                            } ?: item.audioSpecLabel,
                                            color = Color.White.copy(alpha = 0.90f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    // Vinyl vs Cover toggle pill
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (useVinylMode) tokens.accent.copy(alpha = 0.28f)
                                                else Color.White.copy(alpha = 0.12f)
                                            )
                                            .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                            .bouncyClickable(onClick = onToggleVinylMode)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Album, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (useVinylMode) strings.vinylMode else strings.coverMode, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }

                                    if (item.isVideo) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(tokens.accent.copy(alpha = 0.26f))
                                                .bouncyClickable(onClick = onSwitchToVideo)
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.switchToVideo, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LumenArtwork(
                                        artworkUri = item.artworkUri,
                                        isVideo = item.isVideo,
                                        cornerRadius = 10.dp,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clickable { isLyricsMode = false }
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.artist,
                                            color = Color.White.copy(alpha = 0.65f),
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    state.lyricsDoc?.source?.let { src ->
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.14f))
                                                .clickable { showInfoAndLyricsSheet = true }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(src, color = Color.White.copy(alpha = 0.86f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    IconButton(onClick = { isLyricsMode = false }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "返回封面", tint = Color.White.copy(alpha = 0.8f))
                                    }
                                }
                            }
                        }
                    }

                    // CENTER STAGE: COVER / VINYL OR SYNCED LYRICS
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = Triple(isLyricsMode, if (isLyricsMode) "" else item.id, useVinylMode),
                            transitionSpec = {
                                val lyricsChanged = targetState.first != initialState.first
                                if (lyricsChanged) {
                                    fadeIn(tween(240)) togetherWith fadeOut(tween(200))
                                } else {
                                    val dir = if (switchDirection >= 0) 1 else -1
                                    (slideInHorizontally(
                                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 340f),
                                        initialOffsetX = { w -> dir * (w / 2) }
                                    ) + scaleIn(
                                        initialScale = 0.86f,
                                        animationSpec = tween(260)
                                    ) + fadeIn(tween(240))) togetherWith
                                        (slideOutHorizontally(
                                            animationSpec = tween(220),
                                            targetOffsetX = { w -> -dir * (w / 2) }
                                        ) + scaleOut(
                                            targetScale = 0.86f,
                                            animationSpec = tween(220)
                                        ) + fadeOut(tween(180)))
                                }
                            },
                            label = "coverOrLyrics"
                        ) { (lyricsActive, _, vinylActive) ->
                            if (lyricsActive) {
                                SyncedLyricsView(
                                    lyricsDoc = state.lyricsDoc,
                                    activeIndex = state.activeLyricIndex,
                                    positionMs = state.positionMs,
                                    isLoading = state.isLoadingLyrics,
                                    showTranslation = showTranslation,
                                    fontScale = lyricsFontScale,
                                    accentColor = tokens.accent,
                                    onLineClick = onSeekTo,
                                    onOpenManualSearch = { showInfoAndLyricsSheet = true }
                                )
                            } else if (vinylActive) {
                                VinylStageCard(
                                    artworkUri = item.artworkUri,
                                    isVideo = item.isVideo,
                                    isPlaying = state.isPlaying,
                                    ambientColor = state.fluidPalette.accent,
                                    showCoverFlow = trackSwitchAnim == TrackSwitchAnimationStyle.COVER_FLOW_3D,
                                    prevArtworkUri = prevItem?.artworkUri,
                                    prevIsVideo = prevItem?.isVideo ?: false,
                                    nextArtworkUri = nextItem?.artworkUri,
                                    nextIsVideo = nextItem?.isVideo ?: false,
                                    onSwipeNext = {
                                        switchDirection = 1
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNext()
                                    },
                                    onSwipePrev = {
                                        switchDirection = -1
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onPrev()
                                    }
                                )
                            } else {
                                CoverStageCard(
                                    artworkUri = item.artworkUri,
                                    isVideo = item.isVideo,
                                    isPlaying = state.isPlaying,
                                    ambientColor = state.fluidPalette.accent,
                                    useHaloRing = tokens.useHaloRing,
                                    showCoverFlow = trackSwitchAnim == TrackSwitchAnimationStyle.COVER_FLOW_3D,
                                    prevArtworkUri = prevItem?.artworkUri,
                                    prevIsVideo = prevItem?.isVideo ?: false,
                                    nextArtworkUri = nextItem?.artworkUri,
                                    nextIsVideo = nextItem?.isVideo ?: false,
                                    onSwipeNext = {
                                        switchDirection = 1
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNext()
                                    },
                                    onSwipePrev = {
                                        switchDirection = -1
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onPrev()
                                    }
                                )
                            }
                        }
                    }

                    if (!isLyricsMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "${item.artist} · ${item.album}",
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavorite()
                            }) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "收藏",
                                    tint = if (isFavorite) tokens.accent else Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    val duration = state.durationMs.coerceAtLeast(1L)
                    var isDragging by remember { mutableStateOf(false) }
                    var dragFraction by remember { mutableFloatStateOf(0f) }
                    val fraction = if (isDragging) {
                        dragFraction
                    } else {
                        (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    }

                    FluidProgressBar(
                        fraction = fraction,
                        isPlaying = state.isPlaying,
                        isSquiggly = tokens.useSquigglyProgress,
                        activeColor = if (tokens.style == com.lumen.player.domain.model.AppThemeStyle.IPOD_MINIMAL) {
                            Color.White
                        } else {
                            tokens.accent
                        },
                        onFractionChange = {
                            isDragging = true
                            dragFraction = it
                        },
                        onDragEnd = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSeekTo((dragFraction * duration).toLong())
                            isDragging = false
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatTimeMs(if (isDragging) (dragFraction * duration).toLong() else state.positionMs),
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.5.sp
                        )
                        Text(
                            text = formatTimeMs(duration),
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.5.sp
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // MAIN PLAYBACK CONTROLS WITH SPRING BOUNCE
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = onToggleShuffle) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "随机播放",
                                tint = if (state.shuffleEnabled) tokens.accent else Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .bouncyClickable(hapticFeedback = true, onClick = onPrev),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一曲", tint = Color.White, modifier = Modifier.size(36.dp))
                        }

                        val playCorner by animateDpAsState(
                            targetValue = if (tokens.useSquigglyProgress) 22.dp else 34.dp,
                            label = "playCorner"
                        )
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .shadow(16.dp, RoundedCornerShape(playCorner))
                                .clip(RoundedCornerShape(playCorner))
                                .background(Color.White)
                                .bouncyClickable(pressedScale = 0.89f, hapticFeedback = true, onClick = onTogglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "播放/暂停",
                                tint = Color(0xFF0C0F18),
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .bouncyClickable(hapticFeedback = true, onClick = onNext),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "下一曲", tint = Color.White, modifier = Modifier.size(36.dp))
                        }

                        IconButton(onClick = onCycleRepeat) {
                            val icon = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                            Icon(
                                imageVector = icon,
                                contentDescription = "循环模式",
                                tint = if (state.repeatMode == RepeatMode.OFF) Color.White.copy(alpha = 0.55f) else tokens.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // BOTTOM UTILITY ROW
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { isLyricsMode = !isLyricsMode }) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = "歌词",
                                tint = if (isLyricsMode) tokens.accent else Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(onClick = { showInfoAndLyricsSheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "歌曲详情与歌词纠偏",
                                tint = Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(onClick = { showQueueSheet = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = "播放队列",
                                tint = Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(onClick = { showTimerEqSheet = true }) {
                            val activeExtras = state.sleepTimerRemainingSec > 0 || state.equalizerPresetIndex > 0
                            Icon(
                                imageVector = if (state.equalizerPresetIndex > 0) Icons.Rounded.GraphicEq else Icons.Rounded.Timer,
                                contentDescription = "定时关闭与均衡器",
                                tint = if (activeExtras) tokens.accent else Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = Color(0xFF14161D),
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("${strings.playQueue} (${state.queue.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                LazyColumn(modifier = Modifier.height(380.dp)) {
                    itemsIndexed(state.queue, key = { idx, q -> "${idx}_${q.id}" }) { idx, qItem ->
                        val isCurrent = idx == state.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                                .clickable {
                                    onPlayQueueIndex(idx)
                                    showQueueSheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LumenArtwork(qItem.artworkUri, qItem.isVideo, cornerRadius = 8.dp, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = qItem.title,
                                    color = if (isCurrent) tokens.accent else Color.White,
                                    fontSize = 14.5.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${qItem.artist} · ${qItem.formatBadge}",
                                    color = Color.White.copy(alpha = 0.58f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isCurrent) {
                                WaveformIndicator(isPlaying = state.isPlaying, color = tokens.accent)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    if (showInfoAndLyricsSheet) {
        var searchQuery by remember(item.id) {
            val artist = if (item.artist == "未知艺术家") "" else item.artist
            mutableStateOf(listOf(item.title, artist).filter { it.isNotBlank() }.joinToString(" "))
        }

        ModalBottomSheet(
            onDismissRequest = { showInfoAndLyricsSheet = false },
            containerColor = Color(0xFF14161D),
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text(strings.songInfoAndLyrics, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                Text("${item.title} · ${item.audioSpecLabel}", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
                Text(
                    "${item.album} · ${item.folderName}${strings.playCountInline(playCount)}",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 12.5.sp
                )
                state.onlineTrackInfo?.let { info ->
                    val extra = listOfNotNull(info.genre, info.releaseYear).joinToString(" · ")
                    if (extra.isNotBlank()) {
                        Text("在线资料：$extra", color = tokens.accent, fontSize = 12.5.sp)
                    }
                }

                Spacer(Modifier.height(14.dp))
                val currentOffset = state.lyricsDoc?.offsetMs ?: 0L
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "时间轴微调 (${String.format("%+.1fs", currentOffset / 1000f)})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onShiftLyricsOffset(-500L) }) { Text("-0.5s", color = tokens.accent) }
                        TextButton(onClick = { onShiftLyricsOffset(500L) }) { Text("+0.5s", color = tokens.accent) }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        label = { Text(strings.searchLyricsPlaceholder) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tokens.accent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = tokens.accent,
                            focusedLabelColor = tokens.accent,
                            unfocusedLabelColor = Color.White.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSearchLyrics(searchQuery) },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "搜索", tint = tokens.onAccent)
                    }
                }

                Spacer(Modifier.height(12.dp))
                if (state.isSearchingLyrics) {
                    Text("正在从 LRCLIB / 网易云检索...", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
                } else {
                    LazyColumn(modifier = Modifier.height(230.dp)) {
                        itemsIndexed(state.lyricCandidates) { _, cand ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onApplyLyricCandidate(cand)
                                        isLyricsMode = true
                                        showInfoAndLyricsSheet = false
                                    }
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${cand.title} - ${cand.artist}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${cand.source} · ${if (cand.isSynced) "逐行同步" else "纯文本"}",
                                        color = tokens.accent,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Text("应用", color = Color.White.copy(alpha = 0.85f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showTimerEqSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTimerEqSheet = false },
            containerColor = Color(0xFF14161D),
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(strings.timerAndEq, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (state.sleepTimerRemainingSec > 0) {
                    Text(
                        text = formatTimeMs(state.sleepTimerRemainingSec * 1000L),
                        color = tokens.accent,
                        fontSize = 13.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        0 to strings.sleepTimerOff,
                        15 to strings.sleepMinLabel(15),
                        30 to strings.sleepMinLabel(30),
                        60 to strings.sleepMinLabel(60)
                    ).forEach { (mins, label) ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable { onStartSleepTimer(mins) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(label, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text(strings.eqTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.equalizerPresets.chunked(3).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { presetName ->
                                val idx = state.equalizerPresets.indexOf(presetName)
                                val selected = idx == state.equalizerPresetIndex
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) tokens.accent else Color.White.copy(alpha = 0.10f))
                                        .clickable { onSelectEqPreset(idx) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = presetName,
                                        color = if (selected) tokens.onAccent else Color.White.copy(alpha = 0.85f),
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
            }
        }
    }
}

@Composable
private fun CoverStageCard(
    artworkUri: String?,
    isVideo: Boolean,
    isPlaying: Boolean,
    ambientColor: Color,
    useHaloRing: Boolean,
    showCoverFlow: Boolean,
    prevArtworkUri: String?,
    prevIsVideo: Boolean,
    nextArtworkUri: String?,
    nextIsVideo: Boolean,
    onSwipeNext: () -> Unit,
    onSwipePrev: () -> Unit
) {
    val coverScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.82f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "coverBreath"
    )
    var dragX by remember { mutableFloatStateOf(0f) }
    val smoothDragX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "coverSpringDrag"
    )
    val dragProgress = (smoothDragX / 220f).coerceIn(-1f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(312.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onHorizontalDrag = { _, delta -> dragX += delta },
                    onDragEnd = {
                        if (dragX < -90f) onSwipeNext() else if (dragX > 90f) onSwipePrev()
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (showCoverFlow) {
            LumenArtwork(
                artworkUri = prevArtworkUri,
                isVideo = prevIsVideo,
                cornerRadius = 18.dp,
                modifier = Modifier
                    .size(210.dp)
                    .graphicsLayer {
                        val p = dragProgress.coerceAtLeast(0f)
                        translationX = -178.dp.toPx() + smoothDragX * 0.65f
                        rotationY = 30f * (1f - p * 0.7f)
                        scaleX = 0.72f + p * 0.2f
                        scaleY = 0.72f + p * 0.2f
                        alpha = (0.55f + p * 0.35f).coerceIn(0.2f, 0.9f)
                        cameraDistance = 12f * density
                    }
                    .clickable(onClick = onSwipePrev)
            )
            LumenArtwork(
                artworkUri = nextArtworkUri,
                isVideo = nextIsVideo,
                cornerRadius = 18.dp,
                modifier = Modifier
                    .size(210.dp)
                    .graphicsLayer {
                        val p = (-dragProgress).coerceAtLeast(0f)
                        translationX = 178.dp.toPx() + smoothDragX * 0.65f
                        rotationY = -30f * (1f - p * 0.7f)
                        scaleX = 0.72f + p * 0.2f
                        scaleY = 0.72f + p * 0.2f
                        alpha = (0.55f + p * 0.35f).coerceIn(0.2f, 0.9f)
                        cameraDistance = 12f * density
                    }
                    .clickable(onClick = onSwipeNext)
            )
        }

        if (useHaloRing) {
            Box(
                modifier = Modifier
                    .size(296.dp)
                    .graphicsLayer {
                        scaleX = coverScale * 1.03f
                        scaleY = coverScale * 1.03f
                    }
                    .border(
                        width = 2.dp,
                        brush = Brush.sweepGradient(
                            listOf(Color(0xFF19E6FF), ambientColor, Color(0xFFFF6E5E), Color(0xFF19E6FF))
                        ),
                        shape = RoundedCornerShape(26.dp)
                    )
            )
        }

        LumenArtwork(
            artworkUri = artworkUri,
            isVideo = isVideo,
            cornerRadius = 22.dp,
            modifier = Modifier
                .size(if (showCoverFlow) 254.dp else 284.dp)
                .graphicsLayer {
                    val centerDrop = kotlin.math.abs(dragProgress) * 0.14f
                    scaleX = (coverScale - centerDrop).coerceAtLeast(0.7f)
                    scaleY = (coverScale - centerDrop).coerceAtLeast(0.7f)
                    translationX = (smoothDragX * 0.48f).coerceIn(-110f, 110f)
                    rotationY = (smoothDragX / 13f).coerceIn(-22f, 22f)
                    cameraDistance = 12f * density
                }
                .shadow(
                    elevation = if (isPlaying) 28.dp else 10.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = ambientColor,
                    spotColor = ambientColor
                )
        )
    }
}

@Composable
private fun VinylStageCard(
    artworkUri: String?,
    isVideo: Boolean,
    isPlaying: Boolean,
    ambientColor: Color,
    showCoverFlow: Boolean = false,
    prevArtworkUri: String? = null,
    prevIsVideo: Boolean = false,
    nextArtworkUri: String? = null,
    nextIsVideo: Boolean = false,
    onSwipeNext: () -> Unit,
    onSwipePrev: () -> Unit
) {
    var vinylAngle by remember { mutableFloatStateOf(0f) }
    var dragX by remember { mutableFloatStateOf(0f) }
    val smoothDragX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "vinylSpringDrag"
    )
    val dragProgress = (smoothDragX / 220f).coerceIn(-1f, 1f)

    // Continuous smooth rotation that pauses cleanly in-place without snapping back
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    vinylAngle = (vinylAngle + dt * 32f) % 360f
                }
                lastNs = frameNs
            }
        }
    }

    val armAngle by animateFloatAsState(
        targetValue = if (isPlaying) 4f else -24f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "tonearm"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(312.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onHorizontalDrag = { _, delta -> dragX += delta },
                    onDragEnd = {
                        if (dragX < -90f) onSwipeNext() else if (dragX > 90f) onSwipePrev()
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (showCoverFlow) {
            LumenArtwork(
                artworkUri = prevArtworkUri,
                isVideo = prevIsVideo,
                cornerRadius = 999.dp,
                modifier = Modifier
                    .size(196.dp)
                    .graphicsLayer {
                        val p = dragProgress.coerceAtLeast(0f)
                        translationX = -176.dp.toPx() + smoothDragX * 0.65f
                        rotationY = 28f * (1f - p * 0.7f)
                        scaleX = 0.72f + p * 0.2f
                        scaleY = 0.72f + p * 0.2f
                        alpha = (0.52f + p * 0.35f).coerceIn(0.2f, 0.9f)
                        cameraDistance = 12f * density
                    }
                    .clickable(onClick = onSwipePrev)
            )
            LumenArtwork(
                artworkUri = nextArtworkUri,
                isVideo = nextIsVideo,
                cornerRadius = 999.dp,
                modifier = Modifier
                    .size(196.dp)
                    .graphicsLayer {
                        val p = (-dragProgress).coerceAtLeast(0f)
                        translationX = 176.dp.toPx() + smoothDragX * 0.65f
                        rotationY = -28f * (1f - p * 0.7f)
                        scaleX = 0.72f + p * 0.2f
                        scaleY = 0.72f + p * 0.2f
                        alpha = (0.52f + p * 0.35f).coerceIn(0.2f, 0.9f)
                        cameraDistance = 12f * density
                    }
                    .clickable(onClick = onSwipeNext)
            )
        }
        // Rotating Vinyl Record
        Box(
            modifier = Modifier
                .size(if (showCoverFlow) 246.dp else 276.dp)
                .graphicsLayer {
                    rotationZ = vinylAngle
                    translationX = (smoothDragX * 0.45f).coerceIn(-100f, 100f)
                    rotationY = (smoothDragX / 15f).coerceIn(-18f, 18f)
                    cameraDistance = 12f * density
                }
                .shadow(24.dp, CircleShape, ambientColor = ambientColor, spotColor = ambientColor)
                .clip(CircleShape)
                .background(Color(0xFF0A0B0E)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                // Vinyl specular sweep sheen
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.08f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    )
                )
                // Concentric vinyl grooves
                for (i in 1..14) {
                    val radius = r * (0.48f + i * 0.035f)
                    drawCircle(
                        color = Color.White.copy(alpha = if (i % 3 == 0) 0.09f else 0.04f),
                        radius = radius,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                // Outer rim highlight
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = r - 1.dp.toPx(),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Center album art label
            LumenArtwork(
                artworkUri = artworkUri,
                isVideo = isVideo,
                cornerRadius = 70.dp,
                modifier = Modifier
                    .size(126.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            )

            // Center spindle hole
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF14161D))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            )
        }

        // Dynamic Metallic Tonearm at Top-Right
        Canvas(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-10).dp, y = 2.dp)
                .size(110.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.75f, 0.16f)
                    rotationZ = armAngle
                }
        ) {
            val pivot = Offset(size.width * 0.75f, size.height * 0.16f)
            val elbow = Offset(size.width * 0.48f, size.height * 0.56f)
            val head = Offset(size.width * 0.22f, size.height * 0.86f)

            drawCircle(color = Color(0xFFD0D5DD), radius = 12.dp.toPx(), center = pivot)
            drawCircle(color = Color(0xFF343944), radius = 6.dp.toPx(), center = pivot)

            drawLine(
                color = Color(0xFFE4E7EC),
                start = pivot,
                end = elbow,
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFE4E7EC),
                start = elbow,
                end = head,
                strokeWidth = 3.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = ambientColor, radius = 5.dp.toPx(), center = head)
        }
    }
}

@Composable
private fun FluidProgressBar(
    fraction: Float,
    isPlaying: Boolean,
    isSquiggly: Boolean,
    activeColor: Color,
    onFractionChange: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    var isTouching by remember { mutableStateOf(false) }
    val trackHeight by animateDpAsState(
        targetValue = if (isTouching) 7.dp else 4.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
        label = "trackThickness"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isTouching) 7.5.dp else 5.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
        label = "thumbRadius"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isTouching = true
                        val f = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        onFractionChange(f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        onFractionChange(f)
                    },
                    onDragEnd = {
                        isTouching = false
                        onDragEnd()
                    },
                    onDragCancel = {
                        isTouching = false
                        onDragEnd()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val midY = size.height / 2f
            val splitX = size.width * fraction.coerceIn(0f, 1f)
            val strokePx = trackHeight.toPx()

            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )

            if (!isSquiggly) {
                drawLine(
                    color = activeColor,
                    start = Offset(0f, midY),
                    end = Offset(splitX, midY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            } else {
                val wavePath = Path().apply {
                    moveTo(0f, midY)
                    val amp = if (isPlaying) 3.5.dp.toPx() else 1.2.dp.toPx()
                    val step = 6f
                    var x = 0f
                    while (x <= splitX) {
                        val y = midY + sin(x * 0.08f) * amp
                        lineTo(x, y)
                        x += step
                    }
                }
                drawPath(
                    path = wavePath,
                    color = activeColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            drawCircle(
                color = activeColor.copy(alpha = 0.32f),
                radius = thumbRadius.toPx() * 1.7f,
                center = Offset(splitX, midY)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius.toPx(),
                center = Offset(splitX, midY)
            )
        }
    }
}
