package com.lumen.player.ui.video

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.domain.model.RepeatMode
import com.lumen.player.player.PlaybackUiState
import com.lumen.player.player.TrackOption
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private sealed interface DragHudState {
    data class Brightness(val fraction: Float) : DragHudState
    data class Volume(val fraction: Float) : DragHudState
    data class Seek(val targetMs: Long, val deltaMs: Long, val durationMs: Long) : DragHudState
    data class SwitchVideo(val isNext: Boolean, val ready: Boolean, val previewTitle: String?) : DragHudState
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    player: MediaController?,
    state: PlaybackUiState,
    isInPipMode: Boolean,
    isCarMode: Boolean = false,
    restoreHideStatusBar: Boolean,
    onBack: () -> Unit,
    onSwitchToBackgroundAudio: () -> Unit,
    onEnterPip: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevVideo: () -> Unit,
    onNextVideo: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleShuffle: () -> Unit = {},
    onCycleRepeat: () -> Unit = {},
    onSelectTrack: (Int, TrackOption?) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val item = state.currentItem
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val currentPositionMs by rememberUpdatedState(state.positionMs)
    val currentDurationMs by rememberUpdatedState(state.durationMs)
    val currentPlaybackSpeed by rememberUpdatedState(state.playbackSpeed)
    val latestQueue by rememberUpdatedState(state.queue)
    val latestCurrentIndex by rememberUpdatedState(state.currentIndex)
    val latestOnPrevVideo by rememberUpdatedState(onPrevVideo)
    val latestOnNextVideo by rememberUpdatedState(onNextVideo)

    var showControls by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var isSeekingBar by remember { mutableStateOf(false) }
    var barSeekFraction by remember { mutableFloatStateOf(0f) }
    var showRemainingTime by remember { mutableStateOf(false) }

    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var toastBadgeText by remember { mutableStateOf<String?>(null) }
    var toastNonce by remember { mutableIntStateOf(0) }

    var isLocked by remember { mutableStateOf(false) }
    var showLockedUnlockBtn by remember { mutableStateOf(false) }
    var lockedHintNonce by remember { mutableIntStateOf(0) }

    var showSpeedMenu by remember { mutableStateOf(false) }
    var showTracksDialog by remember { mutableStateOf(false) }

    var isFastForwarding by remember { mutableStateOf(false) }
    var speedBeforeFastForward by remember { mutableFloatStateOf(1.0f) }
    var activeDragHud by remember { mutableStateOf<DragHudState?>(null) }
    var doubleTapSide by remember { mutableIntStateOf(0) } // -1=left(-10s), +1=right(+10s), 0=none
    var doubleTapNonce by remember { mutableIntStateOf(0) }

    fun toggleFullscreenOrientation() {
        val target = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        activity?.requestedOrientation = target
        interactionNonce++
    }

    fun cycleResizeMode() {
        resizeMode = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        toastBadgeText = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> strings.aspectZoom
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> strings.aspectFill
            else -> strings.aspectFit
        }
        toastNonce++
        interactionNonce++
    }

    // Full cinema system bar immersion while on VideoPlayerScreen, restoring preference cleanly on exit
    DisposableEffect(Unit) {
        val win = activity?.window
        if (win != null) {
            val controller = WindowCompat.getInsetsController(win, win.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (isFastForwarding) {
                onSetSpeed(speedBeforeFastForward)
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (win != null) {
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
                val controller = WindowCompat.getInsetsController(win, win.decorView)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.show(WindowInsetsCompat.Type.navigationBars())
                if (restoreHideStatusBar) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }
        }
    }

    // 3.5s auto-hide HUD timer when actively playing
    LaunchedEffect(showControls, interactionNonce, state.isPlaying, isSeekingBar, showSpeedMenu, showTracksDialog, isLocked) {
        if (showControls && state.isPlaying && !isSeekingBar && !showSpeedMenu && !showTracksDialog && !isLocked) {
            delay(3500L)
            showControls = false
        }
    }

    // Auto-hide floating unlock button after brief reveal when screen is locked
    LaunchedEffect(isLocked, lockedHintNonce) {
        if (isLocked) {
            showLockedUnlockBtn = true
            delay(2800L)
            showLockedUnlockBtn = false
        } else {
            showLockedUnlockBtn = false
        }
    }

    // Auto-dismiss brief resize-mode / status toast badge
    LaunchedEffect(toastNonce) {
        if (toastNonce > 0 && toastBadgeText != null) {
            delay(1400L)
            toastBadgeText = null
        }
    }

    // Auto-dismiss double-tap +/-10s overlay badge
    LaunchedEffect(doubleTapNonce) {
        if (doubleTapSide != 0) {
            delay(650L)
            doubleTapSide = 0
        }
    }

    BackHandler(enabled = !isInPipMode) {
        when {
            isLocked -> lockedHintNonce++
            showSpeedMenu -> showSpeedMenu = false
            isLandscape -> activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = true
                    this.resizeMode = resizeMode
                    this.player = player
                }
            },
            update = { view ->
                if (view.player !== player) {
                    view.player = player
                }
                if (view.resizeMode != resizeMode) {
                    view.resizeMode = resizeMode
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!isInPipMode) {
            // Gesture Layer: locked mode only flashes unlock button; unlocked supports tap/zoned double-tap/long-press/directional drag
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { lockedHintNonce++ }
                            )
                        }
                )
            } else {
                var dragMode by remember { mutableIntStateOf(0) } // 0=undecided, 1=brightness, 2=volume, 3=seek
                var accumDx by remember { mutableFloatStateOf(0f) }
                var accumDy by remember { mutableFloatStateOf(0f) }
                var dragStartX by remember { mutableFloatStateOf(0f) }
                var seekOriginMs by remember { mutableLongStateOf(0L) }
                var seekPreviewMs by remember { mutableFloatStateOf(0f) }
                var brightnessAccum by remember { mutableFloatStateOf(0.5f) }
                var volumeAccum by remember { mutableFloatStateOf(0.5f) }

                val latestShowSpeedMenu by rememberUpdatedState(showSpeedMenu)
                val latestShowControls by rememberUpdatedState(showControls)
                val latestIsFastForwarding by rememberUpdatedState(isFastForwarding)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    if (latestShowSpeedMenu) {
                                        showSpeedMenu = false
                                    } else {
                                        showControls = !latestShowControls
                                    }
                                    interactionNonce++
                                },
                                onDoubleTap = { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val pos = currentPositionMs
                                    val dur = currentDurationMs.coerceAtLeast(0L)
                                    when {
                                        offset.x < w * 0.35f -> {
                                            val target = (pos - 10_000L).coerceAtLeast(0L)
                                            onSeekTo(target)
                                            doubleTapSide = -1
                                            doubleTapNonce++
                                            interactionNonce++
                                        }
                                        offset.x > w * 0.65f -> {
                                            val target = if (dur > 0L) (pos + 10_000L).coerceAtMost(dur) else pos + 10_000L
                                            onSeekTo(target)
                                            doubleTapSide = 1
                                            doubleTapNonce++
                                            interactionNonce++
                                        }
                                        else -> {
                                            onTogglePlayPause()
                                            interactionNonce++
                                        }
                                    }
                                },
                                onLongPress = {
                                    if (dragMode == 0) {
                                        speedBeforeFastForward = currentPlaybackSpeed
                                        isFastForwarding = true
                                        onSetSpeed(2.0f)
                                    }
                                },
                                onPress = {
                                    tryAwaitRelease()
                                    if (isFastForwarding) {
                                        isFastForwarding = false
                                        onSetSpeed(speedBeforeFastForward)
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    dragMode = 0
                                    accumDx = 0f
                                    accumDy = 0f
                                    dragStartX = offset.x
                                    seekOriginMs = currentPositionMs
                                    seekPreviewMs = currentPositionMs.toFloat()

                                    val curBrightness = activity?.window?.attributes?.screenBrightness?.let {
                                        if (it < 0f) 0.5f else it
                                    } ?: 0.5f
                                    brightnessAccum = curBrightness.coerceIn(0.02f, 1f)

                                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    volumeAccum = (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
                                },
                                onDrag = { change, dragAmount ->
                                    if (latestIsFastForwarding) return@detectDragGestures
                                    change.consume()
                                    accumDx += dragAmount.x
                                    accumDy += dragAmount.y

                                    if (dragMode == 0 && hypot(accumDx, accumDy) > 16f) {
                                        dragMode = when {
                                            abs(accumDx) >= abs(accumDy) -> 3
                                            dragStartX < size.width * 0.22f -> 1
                                            dragStartX > size.width * 0.78f -> 2
                                            else -> 4
                                        }
                                    }

                                    when (dragMode) {
                                        3 -> {
                                            val dur = currentDurationMs.toFloat().coerceAtLeast(1f)
                                            val deltaMs = (dragAmount.x / size.width.toFloat().coerceAtLeast(1f)) * 90_000f
                                            seekPreviewMs = (seekPreviewMs + deltaMs).coerceIn(0f, dur)
                                            val targetMs = seekPreviewMs.toLong()
                                            activeDragHud = DragHudState.Seek(
                                                targetMs = targetMs,
                                                deltaMs = targetMs - seekOriginMs,
                                                durationMs = currentDurationMs.coerceAtLeast(1L)
                                            )
                                        }
                                        1 -> {
                                            val delta = -dragAmount.y / (size.height.toFloat().coerceAtLeast(1f) * 0.65f)
                                            brightnessAccum = (brightnessAccum + delta).coerceIn(0.02f, 1f)
                                            activity?.window?.let { win ->
                                                val lp = win.attributes
                                                lp.screenBrightness = brightnessAccum
                                                win.attributes = lp
                                            }
                                            activeDragHud = DragHudState.Brightness(brightnessAccum)
                                        }
                                        2 -> {
                                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                            val delta = -dragAmount.y / (size.height.toFloat().coerceAtLeast(1f) * 0.65f)
                                            volumeAccum = (volumeAccum + delta).coerceIn(0f, 1f)
                                            val targetVol = (volumeAccum * maxVol).roundToInt().coerceIn(0, maxVol)
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                            activeDragHud = DragHudState.Volume(volumeAccum)
                                        }
                                        4 -> {
                                            val q = latestQueue
                                            if (q.size > 1) {
                                                val isNext = accumDy < 0f
                                                val ready = abs(accumDy) > 120f
                                                val curIdx = latestCurrentIndex.coerceIn(0, q.lastIndex)
                                                val targetIdx = if (isNext) (curIdx + 1) % q.size else (curIdx - 1 + q.size) % q.size
                                                activeDragHud = DragHudState.SwitchVideo(
                                                    isNext = isNext,
                                                    ready = ready,
                                                    previewTitle = q.getOrNull(targetIdx)?.title
                                                )
                                            }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    when (dragMode) {
                                        3 -> {
                                            onSeekTo(seekPreviewMs.toLong())
                                            interactionNonce++
                                        }
                                        4 -> {
                                            if (abs(accumDy) > 120f && latestQueue.size > 1) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (accumDy < 0f) {
                                                    latestOnNextVideo()
                                                } else {
                                                    latestOnPrevVideo()
                                                }
                                                interactionNonce++
                                            }
                                        }
                                    }
                                    dragMode = 0
                                    activeDragHud = null
                                },
                                onDragCancel = {
                                    dragMode = 0
                                    activeDragHud = null
                                }
                            )
                        }
                )
            }

            // Zoned Double-Tap Feedback Badges (-10s left / +10s right)
            AnimatedVisibility(
                visible = doubleTapSide == -1,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = if (isLandscape) 84.dp else 36.dp)
            ) {
                DoubleTapFeedbackBadge(icon = Icons.Rounded.Replay10, label = "-10s")
            }
            AnimatedVisibility(
                visible = doubleTapSide == 1,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = if (isLandscape) 84.dp else 36.dp)
            ) {
                DoubleTapFeedbackBadge(icon = Icons.Rounded.Forward10, label = "+10s")
            }

            // Center Visual Drag HUD (IINA-style frosted progress bar for Brightness / Volume / Seek)
            AnimatedVisibility(
                visible = activeDragHud != null,
                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                exit = fadeOut() + scaleOut(targetScale = 0.94f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                activeDragHud?.let { hud ->
                    CinemaDragHudCard(hud = hud, accentColor = tokens.accent)
                }
            }

            // Top-Center Glowing 2.0x Long-Press Pill
            AnimatedVisibility(
                visible = isFastForwarding,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .displayCutoutPadding()
                    .padding(top = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xC212151E))
                        .border(1.dp, tokens.accent.copy(alpha = 0.72f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = strings.fastForward2x,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Brief Toast Pill (e.g. Aspect Ratio Mode)
            AnimatedVisibility(
                visible = toastBadgeText != null && !isFastForwarding,
                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .displayCutoutPadding()
                    .padding(top = 68.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xBA12151E))
                        .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = toastBadgeText.orEmpty(),
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Subtle Scrim + Floating Infuse / Apple TV+ HUD Controls
            AnimatedVisibility(
                visible = showControls && !isLocked,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Gentle edge gradients so floating glass stays legible over bright frames
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.10f))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.56f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                                )
                            )
                    )

                    // TOP FLOATING BAR
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .displayCutoutPadding()
                            .padding(horizontal = if (isLandscape) 24.dp else 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CinemaGlassCircleButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back,
                            size = 38.dp,
                            iconSize = 20.dp,
                            onClick = {
                                if (isLandscape) {
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                } else {
                                    onBack()
                                }
                            }
                        )

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item?.title ?: strings.localVideoFallback,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val specLabel = remember(item) { buildVideoSpecLabel(item) }
                            if (specLabel.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = specLabel,
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CinemaGlassCircleButton(
                                icon = Icons.Rounded.AspectRatio,
                                contentDescription = strings.aspectRatioLabel,
                                size = 34.dp,
                                iconSize = 17.dp,
                                onClick = { cycleResizeMode() }
                            )
                            CinemaGlassCircleButton(
                                icon = Icons.Rounded.Subtitles,
                                contentDescription = strings.tracksAndSubtitles,
                                size = 34.dp,
                                iconSize = 17.dp,
                                onClick = {
                                    showTracksDialog = true
                                    interactionNonce++
                                }
                            )
                            CinemaGlassCircleButton(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = strings.pipMode,
                                size = 34.dp,
                                iconSize = 17.dp,
                                onClick = onEnterPip
                            )
                            Row(
                                modifier = Modifier
                                    .cinemaGlassSurface(
                                        shape = CircleShape,
                                        fillColor = Color(0x9E12151E),
                                        borderColor = tokens.accent.copy(alpha = 0.42f)
                                    )
                                    .bouncyClickable { onSwitchToBackgroundAudio() }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Headphones,
                                    contentDescription = strings.bgListenShort,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = strings.bgListenShort,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // CENTER FLOATING PLAYBACK TRANSPORT (-10s / PlayPause / +10s): 仅车机模式保留大图标，手机/平板端保持画面纯净
                    if (isCarMode && activeDragHud == null && !isFastForwarding) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(32.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CinemaGlassCircleButton(
                                icon = Icons.Rounded.Replay10,
                                contentDescription = strings.seekBack10s,
                                size = 52.dp,
                                iconSize = 26.dp,
                                onClick = {
                                    onSeekTo((state.positionMs - 10_000L).coerceAtLeast(0L))
                                    interactionNonce++
                                }
                            )

                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .cinemaGlassSurface(
                                        shape = CircleShape,
                                        fillColor = Color(0xB8181C28)
                                    )
                                    .bouncyClickable(pressedScale = 0.91f, hapticFeedback = true) {
                                        onTogglePlayPause()
                                        interactionNonce++
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = strings.playOrPause,
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            CinemaGlassCircleButton(
                                icon = Icons.Rounded.Forward10,
                                contentDescription = strings.seekFwd10s,
                                size = 52.dp,
                                iconSize = 26.dp,
                                onClick = {
                                    val dur = state.durationMs.coerceAtLeast(0L)
                                    val target = if (dur > 0L) (state.positionMs + 10_000L).coerceAtMost(dur) else state.positionMs + 10_000L
                                    onSeekTo(target)
                                    interactionNonce++
                                }
                            )
                        }
                    }

                    // BOTTOM FLOATING FROSTED GLASS DOCK + SPEED POPOVER
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .displayCutoutPadding()
                            .padding(
                                horizontal = if (isLandscape) 28.dp else 14.dp,
                                vertical = if (isLandscape) 14.dp else 22.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedVisibility(
                            visible = showSpeedMenu,
                            enter = fadeIn() + slideInVertically { it / 3 },
                            exit = fadeOut() + slideOutVertically { it / 3 }
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(bottom = 10.dp)
                                    .cinemaGlassSurface(shape = CircleShape, fillColor = Color(0xCC12151E))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                    val active = abs(state.playbackSpeed - spd) < 0.01f
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (active) tokens.accent else Color.Transparent)
                                            .bouncyClickable {
                                                onSetSpeed(spd)
                                                showSpeedMenu = false
                                                interactionNonce++
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = formatSpeedLabel(spd),
                                            color = if (active) tokens.onAccent else Color.White.copy(alpha = 0.84f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        val dur = state.durationMs.coerceAtLeast(1L)
                        val displayFraction = if (isSeekingBar) {
                            barSeekFraction
                        } else {
                            (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                        }
                        val displayPositionMs = if (isSeekingBar) (barSeekFraction * dur).toLong() else state.positionMs

                        // Minimalist borderless progress bar & clean action row (no outer dock box)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 820.dp)
                                .padding(horizontal = 4.dp)
                        ) {
                            CinemaProgressBar(
                                fraction = displayFraction,
                                activeColor = tokens.accent,
                                onFractionChange = { frac ->
                                    isSeekingBar = true
                                    barSeekFraction = frac
                                    interactionNonce++
                                },
                                onDragEnd = {
                                    onSeekTo((barSeekFraction * dur).toLong())
                                    isSeekingBar = false
                                    interactionNonce++
                                }
                            )

                            Spacer(Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            showRemainingTime = !showRemainingTime
                                            interactionNonce++
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatTimeMs(displayPositionMs),
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val rightTime = if (showRemainingTime) {
                                        "-${formatTimeMs((dur - displayPositionMs).coerceAtLeast(0L))}"
                                    } else {
                                        formatTimeMs(dur)
                                    }
                                    Text(
                                        text = " / $rightTime",
                                        color = Color.White.copy(alpha = 0.58f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val canSwitchQueue = state.queue.size > 1
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .bouncyClickable(enabled = canSwitchQueue) {
                                                onPrevVideo()
                                                interactionNonce++
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipPrevious,
                                            contentDescription = strings.prevVideo,
                                            tint = Color.White.copy(alpha = if (canSwitchQueue) 0.92f else 0.32f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    if (!isCarMode) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(tokens.accent.copy(alpha = 0.24f))
                                                .bouncyClickable(hapticFeedback = true) {
                                                    onTogglePlayPause()
                                                    interactionNonce++
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = strings.playOrPause,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .bouncyClickable(enabled = canSwitchQueue) {
                                                onNextVideo()
                                                interactionNonce++
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipNext,
                                            contentDescription = strings.nextVideo,
                                            tint = Color.White.copy(alpha = if (canSwitchQueue) 0.92f else 0.32f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    val isRepeatActive = state.repeatMode != RepeatMode.OFF
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (state.shuffleEnabled) tokens.accent.copy(alpha = 0.24f)
                                                else Color.White.copy(alpha = 0.10f)
                                            )
                                            .bouncyClickable(hapticFeedback = true) {
                                                onToggleShuffle()
                                                interactionNonce++
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shuffle,
                                            contentDescription = if (state.shuffleEnabled) "随机播放，已开启" else "随机播放，已关闭",
                                            tint = if (state.shuffleEnabled) tokens.accent else Color.White.copy(alpha = 0.65f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isRepeatActive) tokens.accent.copy(alpha = 0.24f)
                                                else Color.White.copy(alpha = 0.10f)
                                            )
                                            .bouncyClickable(hapticFeedback = true) {
                                                onCycleRepeat()
                                                interactionNonce++
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                            contentDescription = when (state.repeatMode) {
                                                RepeatMode.ALL -> "列表循环"
                                                RepeatMode.ONE -> "单曲循环"
                                                RepeatMode.OFF -> "顺序播放"
                                            },
                                            tint = if (isRepeatActive) tokens.accent else Color.White.copy(alpha = 0.65f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    val isSpeedCustom = abs(state.playbackSpeed - 1.0f) >= 0.01f
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (showSpeedMenu || isSpeedCustom) {
                                                    tokens.accent.copy(alpha = 0.24f)
                                                } else {
                                                    Color.White.copy(alpha = 0.12f)
                                                }
                                            )
                                            .bouncyClickable {
                                                showSpeedMenu = !showSpeedMenu
                                                interactionNonce++
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = formatSpeedLabel(state.playbackSpeed),
                                            color = if (showSpeedMenu || isSpeedCustom) tokens.accent else Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .semantics {
                                                contentDescription = if (isLandscape) strings.fullscreenExit else strings.fullscreenEnter
                                            }
                                            .bouncyClickable { toggleFullscreenOrientation() }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isLandscape) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (isLandscape) strings.fullscreenExit else strings.fullscreenEnter,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // LEFT-EDGE FLOATING SCREEN LOCK / UNLOCK BUTTON
            AnimatedVisibility(
                visible = (!isLocked && showControls) || (isLocked && showLockedUnlockBtn),
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .displayCutoutPadding()
                    .padding(start = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .cinemaGlassSurface(
                            shape = CircleShape,
                            fillColor = Color(0xBA12151E),
                            borderColor = if (isLocked) tokens.accent.copy(alpha = 0.72f) else null
                        )
                        .bouncyClickable(pressedScale = 0.90f, hapticFeedback = true) {
                            isLocked = !isLocked
                            if (!isLocked) {
                                showControls = true
                                interactionNonce++
                            } else {
                                showSpeedMenu = false
                                showControls = false
                                lockedHintNonce++
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = if (isLocked) strings.unlockScreen else strings.lockScreen,
                        tint = if (isLocked) tokens.accent else Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }

    if (showTracksDialog) {
        AlertDialog(
            onDismissRequest = { showTracksDialog = false },
            containerColor = Color(0xFF141822),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text(strings.tracksAndSubtitles, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Audiotrack, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.audioTrackTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    if (state.audioTrackOptions.isEmpty()) {
                        Text(strings.defaultAudioTrack, color = Color.White.copy(alpha = 0.6f), fontSize = 12.5.sp)
                    } else {
                        state.audioTrackOptions.forEach { opt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (opt.isSelected) tokens.accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                                    .clickable {
                                        onSelectTrack(C.TRACK_TYPE_AUDIO, opt)
                                        showTracksDialog = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = (if (opt.isSelected) "✓ " else "   ") + opt.label,
                                    color = if (opt.isSelected) tokens.accent else Color.White,
                                    fontSize = 13.5.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.subtitleTrackTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    val noSubSelected = state.subtitleTrackOptions.none { it.isSelected }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (noSubSelected) tokens.accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                            .clickable {
                                onSelectTrack(C.TRACK_TYPE_TEXT, null)
                                showTracksDialog = false
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (if (noSubSelected) "✓ " else "   ") + strings.disableSubtitles,
                            color = if (noSubSelected) tokens.accent else Color.White.copy(alpha = 0.85f),
                            fontSize = 13.5.sp
                        )
                    }
                    state.subtitleTrackOptions.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (opt.isSelected) tokens.accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                                .clickable {
                                    onSelectTrack(C.TRACK_TYPE_TEXT, opt)
                                    showTracksDialog = false
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (if (opt.isSelected) "✓ " else "   ") + opt.label,
                                color = if (opt.isSelected) tokens.accent else Color.White,
                                fontSize = 13.5.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTracksDialog = false }) {
                    Text(strings.done, color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

private fun Modifier.cinemaGlassSurface(
    shape: Shape,
    fillColor: Color = Color(0xA812151E),
    borderColor: Color? = null
): Modifier {
    val borderBrush = if (borderColor != null) {
        Brush.verticalGradient(listOf(borderColor, borderColor.copy(alpha = 0.35f)))
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    }
    return this
        .clip(shape)
        .background(fillColor)
        .border(0.8.dp, borderBrush, shape)
}

@Composable
private fun CinemaGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .cinemaGlassSurface(shape = CircleShape)
            .bouncyClickable(pressedScale = 0.90f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun DoubleTapFeedbackBadge(
    icon: ImageVector,
    label: String
) {
    Column(
        modifier = Modifier
            .cinemaGlassSurface(shape = CircleShape, fillColor = Color(0xB812151E))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(2.dp))
        Text(text = label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CinemaDragHudCard(
    hud: DragHudState,
    accentColor: Color
) {
    when (hud) {
        is DragHudState.Brightness, is DragHudState.Volume -> {
            val fraction = if (hud is DragHudState.Brightness) hud.fraction else (hud as DragHudState.Volume).fraction
            val icon = when {
                hud is DragHudState.Brightness -> Icons.Rounded.Brightness6
                fraction <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                else -> Icons.AutoMirrored.Rounded.VolumeUp
            }
            val pct = (fraction * 100f).roundToInt().coerceIn(0, 100)
            Row(
                modifier = Modifier
                    .cinemaGlassSurface(shape = RoundedCornerShape(18.dp), fillColor = Color(0xE812151E))
                    .padding(horizontal = 18.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Box(
                    modifier = Modifier
                        .width(124.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction.coerceIn(0f, 1f))
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
                Text(
                    text = "$pct%",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        is DragHudState.SwitchVideo -> {
            val strings = LocalAppStrings.current
            Row(
                modifier = Modifier
                    .cinemaGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        fillColor = Color(0xE812151E),
                        borderColor = if (hud.ready) accentColor.copy(alpha = 0.72f) else null
                    )
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (hud.isNext) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    tint = if (hud.ready) accentColor else Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = if (hud.isNext) {
                            if (hud.ready) strings.swipeReleaseNext else strings.nextVideo
                        } else {
                            if (hud.ready) strings.swipeReleasePrev else strings.prevVideo
                        },
                        color = if (hud.ready) accentColor else Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (!hud.previewTitle.isNullOrBlank()) {
                        Text(
                            text = hud.previewTitle,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(180.dp)
                        )
                    }
                }
            }
        }
        is DragHudState.Seek -> {
            val deltaSec = (hud.deltaMs / 1000L).toInt()
            val deltaLabel = if (deltaSec >= 0) "+${deltaSec}s" else "${deltaSec}s"
            val frac = (hud.targetMs.toFloat() / hud.durationMs.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .cinemaGlassSurface(shape = RoundedCornerShape(18.dp), fillColor = Color(0xE812151E))
                    .padding(horizontal = 20.dp, vertical = 13.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = formatTimeMs(hud.targetMs),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = deltaLabel,
                        color = accentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(148.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.20f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(frac)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun CinemaProgressBar(
    fraction: Float,
    activeColor: Color,
    onFractionChange: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    var isTouching by remember { mutableStateOf(false) }
    val trackHeight by animateDpAsState(
        targetValue = if (isTouching) 7.dp else 4.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
        label = "cinemaTrackThickness"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isTouching) 7.5.dp else 5.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
        label = "cinemaThumbRadius"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isTouching = true
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    onFractionChange((down.position.x / w).coerceIn(0f, 1f))
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (pointer == null || !pointer.pressed) {
                            break
                        }
                        onFractionChange((pointer.position.x / w).coerceIn(0f, 1f))
                        pointer.consume()
                    }
                    isTouching = false
                    onDragEnd()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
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
            drawLine(
                color = activeColor,
                start = Offset(0f, midY),
                end = Offset(splitX, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = activeColor.copy(alpha = 0.34f),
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

private fun buildVideoSpecLabel(item: MediaItemModel?): String {
    if (item == null) return ""
    val maxDim = maxOf(item.width, item.height)
    val minDim = minOf(item.width, item.height)
    val resBadge = when {
        maxDim >= 3800 || minDim >= 2100 -> "4K"
        maxDim >= 1900 || minDim >= 1060 -> "1080P"
        maxDim >= 1260 || minDim >= 700 -> "720P"
        maxDim > 0 && minDim > 0 -> "${item.width}×${item.height}"
        else -> ""
    }
    val ext = item.title.substringAfterLast('.', "").uppercase()
        .takeIf { it.length in 2..5 }
        ?: item.mimeType.substringAfter('/', "").uppercase()
            .replace("X-MATROSKA", "MKV")
            .replace("QUICKTIME", "MOV")
            .takeIf { it.isNotBlank() && it != "*" }
    return listOfNotNull(resBadge.takeIf { it.isNotBlank() }, ext).distinct().joinToString(" · ")
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun formatSpeedLabel(speed: Float): String {
    return when {
        abs(speed - 0.5f) < 0.01f -> "0.5x"
        abs(speed - 0.75f) < 0.01f -> "0.75x"
        abs(speed - 1.0f) < 0.01f -> "1.0x"
        abs(speed - 1.25f) < 0.01f -> "1.25x"
        abs(speed - 1.5f) < 0.01f -> "1.5x"
        abs(speed - 2.0f) < 0.01f -> "2.0x"
        else -> "${speed}x"
    }
}
