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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.data.local.TrackSwitchAnimationStyle
import com.lumen.player.data.local.VinylRhythmStyle
import com.lumen.player.domain.model.LyricCandidate
import com.lumen.player.domain.model.RepeatMode
import com.lumen.player.player.PlaybackUiState
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.WaveformIndicator
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.i18n.localizedTag
import com.lumen.player.ui.i18n.t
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
    onSelectTrackSwitchAnim: (TrackSwitchAnimationStyle) -> Unit = {},
    enableEffects: Boolean = true,
    rhythmStyle: VinylRhythmStyle = VinylRhythmStyle.PULSE_AURA,
    onSelectRhythmStyle: (VinylRhythmStyle) -> Unit = {},
    enableWhispers: Boolean = true,
    enableLoveEgg: Boolean = true,
    enableHaptic: Boolean = true,
    announcedMilestones: Set<String> = emptySet(),
    onMarkMilestoneAnnounced: (String) -> Unit = {},
    playCount: Int,
    topSafePadding: Dp,
    onCollapse: () -> Unit,
    onToggleVinylMode: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onResumePlaying: () -> Unit = {},
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onUndoShuffle: () -> Unit = {},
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

    val context = LocalContext.current
    val sheetSnackbarHost = remember { SnackbarHostState() }
    val tapController = remember { VinylInteractionController() }
    var loveTriggerNonce by remember { mutableLongStateOf(0L) }
    var discCenterInOverlay by remember { mutableStateOf(Offset.Zero) }
    var discRadiusPx by remember { mutableFloatStateOf(300f) }
    var activeWhisper by remember { mutableStateOf<String?>(null) }

    val reduceMotion = remember(context) {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val rhythm = rememberAudioRhythm(
        isPlaying = state.isPlaying,
        enabled = enableEffects,
        reduceMotion = reduceMotion
    )
    var shakeX by remember { mutableFloatStateOf(0f) }
    var shakeY by remember { mutableFloatStateOf(0f) }
    var shakeRot by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(loveTriggerNonce) {
        if (loveTriggerNonce <= 0L) {
            shakeX = 0f
            shakeY = 0f
            shakeRot = 0f
            return@LaunchedEffect
        }
        if (enableHaptic) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        val startNs = System.nanoTime()
        val durationMs = 720L
        while (true) {
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            if (elapsedMs >= durationMs) break
            val progress = elapsedMs.toFloat() / durationMs.toFloat()
            val decay = (1f - progress) * (1f - progress)
            val t = elapsedMs * 0.085f
            shakeX = sin(t * 2.1f) * 34f * decay
            shakeY = kotlin.math.cos(t * 2.7f) * 24f * decay
            shakeRot = sin(t * 1.6f) * 2.6f * decay
            androidx.compose.runtime.withFrameNanos { }
        }
        shakeX = 0f
        shakeY = 0f
        shakeRot = 0f
    }
    val isVeteranTrack = playCount > 10

    LaunchedEffect(item.id, playCount, enableWhispers) {
        if (!enableWhispers) {
            activeWhisper = null
            return@LaunchedEffect
        }
        val resolved = resolveCompanionWhisper(item.id, playCount, announcedMilestones)
        if (resolved != null) {
            val (line, markKey) = resolved
            if (loveTriggerNonce > 0L) kotlinx.coroutines.delay(2600L)
            activeWhisper = line
            if (markKey != null) onMarkMilestoneAnnounced(markKey)
            kotlinx.coroutines.delay(3400L)
            if (activeWhisper == line) activeWhisper = null
        } else {
            activeWhisper = null
        }
    }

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
            .graphicsLayer {
                translationX = shakeX
                translationY = shakeY
                rotationZ = shakeRot
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = dragDownOffset.coerceAtLeast(0f)
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                FluidShaderBackground(
                    palette = state.fluidPalette,
                    isPlaying = state.isPlaying
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topSafePadding)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 0.dp)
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
                            if (!isLyricsMode) {
                                Row(
                                    modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = state.onlineTrackInfo?.releaseYear?.let {
                                                "${item.audioSpecLabel} · $it"
                                            } ?: item.audioSpecLabel,
                                            color = Color.White.copy(alpha = 0.90f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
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
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Album, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (useVinylMode) strings.vinylMode else strings.coverMode,
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    // 封面动态（切歌封面动效）切换小按钮：顺序轮换
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                            .bouncyClickable {
                                                val entries = TrackSwitchAnimationStyle.entries
                                                val next = entries[(entries.indexOf(trackSwitchAnim) + 1) % entries.size]
                                                onSelectTrackSwitchAnim(next)
                                            }
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Rounded.Animation,
                                                contentDescription = t("切换封面动态"),
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = when (trackSwitchAnim) {
                                                    TrackSwitchAnimationStyle.DIRECTIONAL_SLIDE -> t("滑切")
                                                    TrackSwitchAnimationStyle.COVER_FLOW_3D -> t("唱片流")
                                                },
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    // 胶片四周律动特效切换小按钮（仅胶片模式显示）
                                    if (enableEffects && useVinylMode) {
                                        val rhythmShortLabel = when (rhythmStyle) {
                                            VinylRhythmStyle.PULSE_AURA -> t("光环")
                                            VinylRhythmStyle.LIQUID_RIBBON -> t("丝带")
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.12f))
                                                .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                                .bouncyClickable {
                                                    val entries = VinylRhythmStyle.entries
                                                    val next = entries[(entries.indexOf(rhythmStyle) + 1) % entries.size]
                                                    onSelectRhythmStyle(next)
                                                }
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.GraphicEq, contentDescription = t("切换律动特效"), tint = tokens.accent, modifier = Modifier.size(13.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    text = rhythmShortLabel,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }

                                    if (item.isVideo) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(tokens.accent.copy(alpha = 0.26f))
                                                .bouncyClickable(onClick = onSwitchToVideo)
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = strings.switchToVideo,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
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
                                            text = item.artist.localizedTag(),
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
                                        Icon(Icons.Rounded.Close, contentDescription = t("返回封面"), tint = Color.White.copy(alpha = 0.8f))
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(4.5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.36f))
                                    .clickable(onClick = onCollapse)
                            )
                        }
                    }

                    // CENTER STAGE: COVER / VINYL OR SYNCED LYRICS
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                discCenterInOverlay = Offset(
                                    x = pos.x + coords.size.width / 2f,
                                    y = pos.y + coords.size.height / 2f
                                )
                                discRadiusPx = (minOf(coords.size.width, coords.size.height) * 0.42f).coerceAtLeast(120f)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // 胶片四周律动光环：仅胶片模式开启，封面模式关闭
                        if (enableEffects && !isLyricsMode && useVinylMode) {
                            VinylOuterRhythmHalo(
                                rhythm = rhythm,
                                rhythmStyle = rhythmStyle,
                                isPlaying = state.isPlaying,
                                isVeteranTrack = isVeteranTrack,
                                baseColor = state.fluidPalette.accent,
                                veteranColor = Color(0xFFFFD166),
                                reduceMotion = reduceMotion,
                                vinylDiameterDp = if (useVinylMode) 276.dp else 284.dp,
                                modifier = Modifier.size(348.dp)
                            )
                        }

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
                                        if (enableHaptic) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNext()
                                    },
                                    onSwipePrev = {
                                        switchDirection = -1
                                        if (enableHaptic) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onPrev()
                                    },
                                    onDiscTap = {
                                        tapController.onDiscTap(
                                            loveEggEnabled = enableLoveEgg,
                                            isCurrentlyPlaying = state.isPlaying,
                                            onTogglePlayPause = onTogglePlayPause,
                                            onResumePlaying = onResumePlaying,
                                            onTriggerFeiYueLove = { loveTriggerNonce = System.currentTimeMillis() }
                                        )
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
                                        if (enableHaptic) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNext()
                                    },
                                    onSwipePrev = {
                                        switchDirection = -1
                                        if (enableHaptic) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onPrev()
                                    },
                                    onDiscTap = {
                                        tapController.onDiscTap(
                                            loveEggEnabled = enableLoveEgg,
                                            isCurrentlyPlaying = state.isPlaying,
                                            onTogglePlayPause = onTogglePlayPause,
                                            onResumePlaying = onResumePlaying,
                                            onTriggerFeiYueLove = { loveTriggerNonce = System.currentTimeMillis() }
                                        )
                                    }
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isVeteranTrack && !isLyricsMode) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFFFFD166).copy(alpha = 0.22f))
                                        .border(0.7.dp, Color(0xFFFFD166).copy(alpha = 0.65f), CircleShape)
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = t("老友 · 第 %d 次", playCount),
                                        color = Color(0xFFFFE599),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            activeWhisper?.let { msg ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.62f))
                                        .border(0.6.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = msg,
                                        color = Color.White.copy(alpha = 0.92f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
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
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "${item.artist.localizedTag()} · ${item.album.localizedTag()}",
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            FavoriteHeartButton(
                                isFavorite = isFavorite,
                                snackbarHostState = sheetSnackbarHost,
                                hapticEnabled = enableHaptic,
                                addedText = t("已加入收藏"),
                                removedText = t("已取消收藏"),
                                onToggle = onToggleFavorite
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    SnackbarHost(
                        hostState = sheetSnackbarHost,
                        modifier = Modifier.fillMaxWidth()
                    ) { data ->
                        Snackbar(
                            containerColor = Color(0xFF1D2230).copy(alpha = 0.94f),
                            contentColor = Color.White,
                            shape = CircleShape,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                        ) {
                            Text(data.visuals.message, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    val duration = state.durationMs.coerceAtLeast(1L)
                    var isDragging by remember { mutableStateOf(false) }
                    var dragFraction by remember { mutableFloatStateOf(0f) }
                    val fraction = if (isDragging) {
                        dragFraction
                    } else {
                        (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    }

                    // 进度条上方的全宽律动频谱柱
                    if (enableEffects && !isLyricsMode) {
                        RhythmSpectrumBars(
                            rhythm = rhythm,
                            isPlaying = state.isPlaying,
                            color = tokens.accent,
                            barCount = 32,
                            maxAlpha = 0.55f,
                            maxHeight = 24.dp,
                            alignBottom = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                        )
                        Spacer(Modifier.height(6.dp))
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
                        ControlButton(
                            icon = Icons.Rounded.Shuffle,
                            active = state.shuffleEnabled,
                            contentDescriptionText = if (state.shuffleEnabled) t("随机播放，已开启") else t("随机播放，已关闭"),
                            snackbarHostState = sheetSnackbarHost,
                            feedbackMessage = if (!state.shuffleEnabled) t("已开启随机播放") else t("已关闭随机播放"),
                            activeTint = tokens.accent,
                            hapticEnabled = enableHaptic,
                            onClick = onToggleShuffle
                        )

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .bouncyClickable(hapticFeedback = true, onClick = onPrev),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = t("上一曲"), tint = Color.White, modifier = Modifier.size(36.dp))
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
                                contentDescription = t("播放/暂停"),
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
                            Icon(Icons.Rounded.SkipNext, contentDescription = t("下一曲"), tint = Color.White, modifier = Modifier.size(36.dp))
                        }

                        val repeatIcon = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                        val nextRepeatText = when (state.repeatMode) {
                            RepeatMode.ALL -> t("单曲循环")
                            RepeatMode.ONE -> t("顺序播放")
                            RepeatMode.OFF -> t("列表循环")
                        }
                        val currentRepeatDesc = when (state.repeatMode) {
                            RepeatMode.ALL -> t("列表循环")
                            RepeatMode.ONE -> t("单曲循环")
                            RepeatMode.OFF -> t("顺序播放")
                        }
                        ControlButton(
                            icon = repeatIcon,
                            active = state.repeatMode != RepeatMode.OFF,
                            contentDescriptionText = t("循环模式：%s", currentRepeatDesc),
                            snackbarHostState = sheetSnackbarHost,
                            feedbackMessage = nextRepeatText,
                            activeTint = tokens.accent,
                            hapticEnabled = enableHaptic,
                            onClick = onCycleRepeat
                        )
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
                                contentDescription = t("歌词"),
                                tint = if (isLyricsMode) tokens.accent else Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(onClick = { showInfoAndLyricsSheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = t("歌曲详情与歌词纠偏"),
                                tint = Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(onClick = { showQueueSheet = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = t("播放队列"),
                                tint = Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(onClick = { showTimerEqSheet = true }) {
                            val activeExtras = state.sleepTimerRemainingSec > 0 || state.equalizerPresetIndex > 0
                            Icon(
                                imageVector = if (state.equalizerPresetIndex > 0) Icons.Rounded.GraphicEq else Icons.Rounded.Timer,
                                contentDescription = t("定时关闭与均衡器"),
                                tint = if (activeExtras) tokens.accent else Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5-Tap 「飞月寻敏」 + LOVE Fullscreen Overlay (non-blocking pointer layer)
        if (loveTriggerNonce > 0L && enableLoveEgg) {
            LoveFullScreenOverlay(
                triggerNonce = loveTriggerNonce,
                discCenter = discCenterInOverlay,
                discRadiusPx = discRadiusPx,
                reduceMotion = reduceMotion,
                onFinished = { loveTriggerNonce = 0L }
            )
        }
    }

    if (showQueueSheet) {
        val modeBadge = when {
            state.repeatMode == RepeatMode.ONE -> t("单曲循环")
            state.shuffleEnabled -> t("随机播放中")
            state.repeatMode == RepeatMode.ALL -> t("列表循环")
            else -> t("顺序播放")
        }
        val listState = rememberLazyListState()
        val density = androidx.compose.ui.platform.LocalDensity.current
        LaunchedEffect(showQueueSheet, state.currentIndex) {
            if (state.currentIndex in state.queue.indices) {
                val centerOffsetPx = with(density) { 145.dp.roundToPx() }
                listState.animateScrollToItem(state.currentIndex, scrollOffset = -centerOffsetPx)
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = Color(0xFF14161D),
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("${strings.playQueue} (${state.queue.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.09f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(modeBadge, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                        }
                    }
                    if (state.shuffleEnabled && state.originalQueueBackup.isNotEmpty()) {
                        TextButton(onClick = onUndoShuffle) {
                            Text(t("撤销打乱"), color = tokens.accent, fontSize = 12.5.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 410.dp) // 自适应高度，随歌曲数量自然伸缩
                ) {
                    itemsIndexed(state.queue, key = { idx, q -> "${idx}_${q.id}" }) { idx, qItem ->
                        val isCurrent = idx == state.currentIndex
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isCurrent) tokens.accent.copy(alpha = 0.14f) else Color.Transparent)
                                .then(
                                    if (isCurrent) {
                                        Modifier.border(0.9.dp, tokens.accent.copy(alpha = 0.44f), RoundedCornerShape(14.dp))
                                    } else Modifier
                                )
                                .clickable {
                                    if (isCurrent) {
                                        onTogglePlayPause()
                                    } else {
                                        onPlayQueueIndex(idx)
                                    }
                                }
                                .padding(
                                    start = if (isCurrent) 10.dp else 10.dp,
                                    end = 8.dp,
                                    top = if (isCurrent) 11.dp else 9.dp,
                                    bottom = if (isCurrent) 8.dp else 9.dp
                                )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.5.dp)
                                            .height(34.dp)
                                            .clip(CircleShape)
                                            .background(tokens.accent)
                                    )
                                    Spacer(Modifier.width(9.dp))
                                }
                                LumenArtwork(qItem.artworkUri, qItem.isVideo, cornerRadius = 8.dp, modifier = Modifier.size(if (isCurrent) 46.dp else 40.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = qItem.title,
                                        color = if (isCurrent) tokens.accent else Color.White,
                                        fontSize = if (isCurrent) 15.sp else 14.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${qItem.artist} · ${qItem.formatBadge}",
                                        color = Color.White.copy(alpha = if (isCurrent) 0.74f else 0.55f),
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isCurrent) {
                                    WaveformIndicator(isPlaying = state.isPlaying, color = tokens.accent)
                                    Spacer(Modifier.width(4.dp))
                                }
                                if (!state.shuffleEnabled) {
                                    if (idx > 0) {
                                        IconButton(
                                            onClick = { onMoveQueueItem(idx, idx - 1) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = Color.White.copy(alpha = 0.52f), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    if (idx < state.queue.lastIndex) {
                                        IconButton(
                                            onClick = { onMoveQueueItem(idx, idx + 1) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = Color.White.copy(alpha = 0.52f), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                if (state.queue.size > 1) {
                                    IconButton(
                                        onClick = { onRemoveQueueItem(idx) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            if (isCurrent) {
                                Spacer(Modifier.height(7.dp))
                                val qDur = state.durationMs.coerceAtLeast(1L)
                                LinearProgressIndicator(
                                    progress = { (state.positionMs.toFloat() / qDur.toFloat()).coerceIn(0f, 1f) },
                                    color = tokens.accent,
                                    trackColor = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showInfoAndLyricsSheet) {
        var searchQuery by remember(item.id) {
            val artist = if (item.artist == t("未知艺术家")) "" else item.artist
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
                        Text(t("在线资料：%s", extra), color = tokens.accent, fontSize = 12.5.sp)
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
                        text = t("时间轴微调 (%s)", String.format("%+.1fs", currentOffset / 1000f)),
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
                        Icon(Icons.Rounded.Search, contentDescription = t("搜索"), tint = tokens.onAccent)
                    }
                }

                Spacer(Modifier.height(12.dp))
                if (state.isSearchingLyrics) {
                    Text(t("正在从 LRCLIB / 网易云检索..."), color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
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
                                Text(t("应用"), color = Color.White.copy(alpha = 0.85f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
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
    onSwipePrev: () -> Unit,
    onDiscTap: () -> Unit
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
                detectTapGestures(onTap = { onDiscTap() })
            }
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
    onSwipePrev: () -> Unit,
    onDiscTap: () -> Unit
) {
    var vinylAngle by remember { mutableFloatStateOf(0f) }
    val angularSpeed by animateFloatAsState(
        targetValue = if (isPlaying) 45f else 0f, // 8s per revolution with smooth spin-down/up
        animationSpec = tween(durationMillis = 650),
        label = "vinylSpinSpeed"
    )
    var dragX by remember { mutableFloatStateOf(0f) }
    val smoothDragX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "vinylSpringDrag"
    )
    val dragProgress = (smoothDragX / 220f).coerceIn(-1f, 1f)

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L && angularSpeed > 0.05f) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    vinylAngle = (vinylAngle + dt * angularSpeed) % 360f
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
                detectTapGestures(onTap = { onDiscTap() })
            }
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
