package com.lumen.player.ui.car

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.audiofx.Visualizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.lumen.player.data.local.CarCockpitStyle
import com.lumen.player.data.local.CarColorPalette
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.player.PlaybackSessionBridge
import com.lumen.player.player.PlaybackUiState
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.RefreshScanButton
import com.lumen.player.ui.components.ScanFolderCard
import com.lumen.player.ui.components.WaveformIndicator
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.i18n.localizedTag
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class CarPlayView {
    STAGE_LYRICS,
    STAGE_QUEUE,
    VIDEO
}

private enum class CarMusicSegment {
    SONGS,
    FOLDERS
}

private enum class CarSwipeHudKind {
    VOLUME,
    PREV_TRACK,
    NEXT_TRACK
}

private fun Modifier.carFocusable(
    shape: androidx.compose.ui.graphics.Shape,
    focusColor: Color
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused }
        .focusable()
        .then(
            if (focused) Modifier.border(2.dp, focusColor, shape) else Modifier
        )
}

private fun Modifier.liquidGlassSurface(
    shape: androidx.compose.ui.graphics.Shape,
    elevated: Boolean = false
): Modifier = this
    .clip(shape)
    .background(
        Brush.linearGradient(
            if (elevated) {
                listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.14f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.04f),
                    Color.White.copy(alpha = 0.09f)
                )
            }
        )
    )
    .border(
        width = 0.85.dp,
        brush = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.20f)
            )
        ),
        shape = shape
    )

@Composable
fun CarPlayCockpitScreen(
    audioItems: List<MediaItemModel>,
    videoItems: List<MediaItemModel>,
    playbackState: PlaybackUiState,
    isScanning: Boolean,
    cockpitStyle: CarCockpitStyle,
    colorPalette: CarColorPalette,
    onSelectCockpitStyle: (CarCockpitStyle) -> Unit,
    onSelectColorPalette: (CarColorPalette) -> Unit,
    onPlaySong: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRefresh: () -> Unit,
    onPickScanFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current

    var currentView by remember { mutableStateOf(CarPlayView.STAGE_LYRICS) }
    var musicSegment by remember { mutableStateOf(CarMusicSegment.SONGS) }
    var selectedFolderPath by remember { mutableStateOf<String?>(null) }
    var vinylMode by remember { mutableStateOf(false) }

    // Live dock clock
    var clockText by remember { mutableStateOf(formatCarClock()) }
    LaunchedEffect(Unit) {
        while (true) {
            clockText = formatCarClock()
            delay(15_000L)
        }
    }

    // Gesture HUD state (vertical swipe = media volume, horizontal swipe = prev/next track)
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var hudKind by remember { mutableStateOf<CarSwipeHudKind?>(null) }
    var hudVolumePct by remember { mutableIntStateOf((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / maxVolume)) }
    var hudTriggerNonce by remember { mutableLongStateOf(0L) }

    LaunchedEffect(hudTriggerNonce) {
        if (hudTriggerNonce > 0L) {
            delay(1500L)
            hudKind = null
        }
    }

    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrev by rememberUpdatedState(onPrev)

    val resolvedPrimary = if (colorPalette == CarColorPalette.ALBUM_ADAPTIVE) {
        playbackState.fluidPalette.accent
    } else {
        Color(colorPalette.primaryHex)
    }
    val resolvedSecondary = if (colorPalette == CarColorPalette.ALBUM_ADAPTIVE) {
        playbackState.fluidPalette.primary
    } else {
        Color(colorPalette.secondaryHex)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (cockpitStyle == CarCockpitStyle.PORSCHE_OBSIDIAN) Color(0xFF030407) else Color(0xFF06080E))
    ) {
        val isWidescreen = maxWidth >= 560.dp
        val isShortScreen = maxHeight < 460.dp

        // 1. Clean Deep Ambient Background (Scheme 1: Rich Dual-Blob Aurora; Scheme 4: Low-Glare Obsidian Wash)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (cockpitStyle == CarCockpitStyle.PORSCHE_OBSIDIAN) {
                        Brush.radialGradient(
                            colors = listOf(
                                resolvedPrimary.copy(alpha = 0.13f),
                                Color(0xFF040509),
                                Color(0xFF020305)
                            )
                        )
                    } else {
                        Brush.radialGradient(
                            colors = listOf(
                                resolvedPrimary.copy(alpha = 0.25f),
                                resolvedSecondary.copy(alpha = 0.15f),
                                Color(0xFF06080E)
                            )
                        )
                    }
                )
        )

        // 2. Full-Width Bottom Ambient Music Visualizer Melted into Background
        BottomMeltedVisualizer(
            isPlaying = playbackState.isPlaying,
            primaryColor = resolvedPrimary,
            secondaryColor = resolvedSecondary,
            intensityScale = if (cockpitStyle == CarCockpitStyle.PORSCHE_OBSIDIAN) 0.58f else 1.0f,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.36f)
        )

        // 3. Foreground Cockpit Content (Scheme 1: Xiaomi SU7 x Tesla Dual Split | Scheme 4: Porsche Obsidian Night Drive)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (cockpitStyle == CarCockpitStyle.PORSCHE_OBSIDIAN) {
                PorscheObsidianHeader(
                    clockText = clockText,
                    currentView = currentView,
                    cockpitStyle = cockpitStyle,
                    colorPalette = colorPalette,
                    onSelectView = { currentView = it },
                    onToggleStyle = { onSelectCockpitStyle(CarCockpitStyle.SU7_TESLA_SPLIT) },
                    onCyclePalette = {
                        val entries = CarColorPalette.entries
                        onSelectColorPalette(entries[(entries.indexOf(colorPalette) + 1) % entries.size])
                    },
                    onOpenSettings = onOpenSettings
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (cockpitStyle == CarCockpitStyle.SU7_TESLA_SPLIT) {
                    // Left Floating Monochrome Liquid Glass Sidebar (No CarPlay label)
                    Column(
                        modifier = Modifier
                            .width(66.dp)
                            .fillMaxHeight()
                            .liquidGlassSurface(RoundedCornerShape(22.dp))
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = clockText,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.appName,
                                color = Color.White.copy(alpha = 0.56f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AppleDockButton(
                                icon = Icons.Rounded.MusicNote,
                                label = strings.carTabLyrics,
                                selected = currentView == CarPlayView.STAGE_LYRICS,
                                onClick = { currentView = CarPlayView.STAGE_LYRICS }
                            )
                            AppleDockButton(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                label = strings.carTabSongs,
                                selected = currentView == CarPlayView.STAGE_QUEUE,
                                onClick = { currentView = CarPlayView.STAGE_QUEUE }
                            )
                            AppleDockButton(
                                icon = Icons.Rounded.Movie,
                                label = strings.carTabVideo,
                                selected = currentView == CarPlayView.VIDEO,
                                onClick = { currentView = CarPlayView.VIDEO }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .carFocusable(CircleShape, Color.White)
                                .bouncyClickable(onClick = onOpenSettings),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = strings.settings,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                // Main Open Canvas (Gesture Stage + Video Grid)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        // Horizontal swipe = Next / Prev song; Vertical swipe (on non-list stage) = Media Volume
                    .pointerInput(currentView, maxVolume) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var totalDx = 0f
                            var totalDy = 0f
                            var lockMode = 0 // 0=none, 1=horizontal(track), 2=vertical(volume)
                            var accumVolSteps = 0f
                            val stepPx = (size.height.coerceAtLeast(360) * 0.65f) / maxVolume.coerceAtLeast(10)

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.first()
                                if (!change.pressed) {
                                    if (lockMode == 1) {
                                        if (totalDx < -70f) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnNext()
                                            hudKind = CarSwipeHudKind.NEXT_TRACK
                                            hudTriggerNonce++
                                        } else if (totalDx > 70f) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnPrev()
                                            hudKind = CarSwipeHudKind.PREV_TRACK
                                            hudTriggerNonce++
                                        }
                                    }
                                    break
                                }

                                val delta = change.position - change.previousPosition
                                totalDx += delta.x
                                totalDy += delta.y

                                if (lockMode == 0) {
                                    if (abs(totalDx) > touchSlop * 1.5f && abs(totalDx) > abs(totalDy) * 1.3f) {
                                        lockMode = 1
                                    } else if (
                                        currentView == CarPlayView.STAGE_LYRICS &&
                                        abs(totalDy) > touchSlop * 1.5f &&
                                        abs(totalDy) > abs(totalDx) * 1.3f
                                    ) {
                                        lockMode = 2
                                    }
                                }

                                if (lockMode == 1) {
                                    change.consume()
                                } else if (lockMode == 2) {
                                    change.consume()
                                    accumVolSteps += -delta.y
                                    val deltaVol = (accumVolSteps / stepPx).toInt()
                                    if (deltaVol != 0) {
                                        accumVolSteps -= deltaVol * stepPx
                                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        val nextVol = (curVol + deltaVol).coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        hudVolumePct = (nextVol * 100f / maxVolume).roundToInt()
                                        hudKind = CarSwipeHudKind.VOLUME
                                        hudTriggerNonce++
                                    } else {
                                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        hudVolumePct = (curVol * 100f / maxVolume).roundToInt()
                                        hudKind = CarSwipeHudKind.VOLUME
                                        hudTriggerNonce++
                                    }
                                }
                            }
                        }
                    }
            ) {
                when (currentView) {
                    CarPlayView.VIDEO -> CarVideoGridView(
                        videoItems = videoItems,
                        currentMediaId = playbackState.currentItem?.id,
                        isPlaying = playbackState.isPlaying,
                        isScanning = isScanning,
                        onPlayVideo = onPlayVideo,
                        onRefresh = onRefresh,
                        onPickScanFolder = onPickScanFolder
                    )

                    CarPlayView.STAGE_LYRICS, CarPlayView.STAGE_QUEUE -> {
                        if (cockpitStyle == CarCockpitStyle.PORSCHE_OBSIDIAN && currentView == CarPlayView.STAGE_LYRICS) {
                            PorscheObsidianStage(
                                playbackState = playbackState,
                                vinylMode = vinylMode,
                                accentColor = resolvedPrimary,
                                onToggleVinyl = { vinylMode = !vinylMode },
                                onTogglePlayPause = onTogglePlayPause,
                                onNext = onNext,
                                onPrev = onPrev,
                                onSeekTo = onSeekTo,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            val rightContent: @Composable (Modifier) -> Unit = { mod ->
                                if (currentView == CarPlayView.STAGE_LYRICS) {
                                    AppleLyricsStagePanel(
                                        playbackState = playbackState,
                                        isShortScreen = isShortScreen,
                                        onSwitchToQueue = { currentView = CarPlayView.STAGE_QUEUE },
                                        modifier = mod
                                    )
                                } else {
                                    AppleQueueLibraryPanel(
                                        audioItems = audioItems,
                                        segment = musicSegment,
                                        selectedFolderPath = selectedFolderPath,
                                        currentMediaId = playbackState.currentItem?.id,
                                        isPlaying = playbackState.isPlaying,
                                        isScanning = isScanning,
                                        onSelectSegment = {
                                            musicSegment = it
                                            selectedFolderPath = null
                                        },
                                        onSelectFolder = { selectedFolderPath = it },
                                        onPlaySong = onPlaySong,
                                        onRefresh = onRefresh,
                                        onPickScanFolder = onPickScanFolder,
                                        onSwitchToLyrics = { currentView = CarPlayView.STAGE_LYRICS },
                                        modifier = mod
                                    )
                                }
                            }

                            Column(modifier = Modifier.fillMaxSize()) {
                                if (cockpitStyle == CarCockpitStyle.SU7_TESLA_SPLIT) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 4.dp),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CarQuickModePills(
                                            cockpitStyle = cockpitStyle,
                                            colorPalette = colorPalette,
                                            onToggleStyle = { onSelectCockpitStyle(CarCockpitStyle.PORSCHE_OBSIDIAN) },
                                            onCyclePalette = {
                                                val entries = CarColorPalette.entries
                                                onSelectColorPalette(entries[(entries.indexOf(colorPalette) + 1) % entries.size])
                                            }
                                        )
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    if (isWidescreen) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AppleAlignedPlayerDeck(
                                                playbackState = playbackState,
                                                vinylMode = vinylMode,
                                                isShortScreen = isShortScreen,
                                                onToggleVinyl = { vinylMode = !vinylMode },
                                                onTogglePlayPause = onTogglePlayPause,
                                                onNext = onNext,
                                                onPrev = onPrev,
                                                onSeekTo = onSeekTo,
                                                modifier = Modifier
                                                    .weight(0.45f)
                                                    .fillMaxHeight()
                                            )
                                            rightContent(
                                                Modifier
                                                    .weight(0.55f)
                                                    .fillMaxHeight()
                                            )
                                        }
                                    } else {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            AppleAlignedPlayerDeck(
                                                playbackState = playbackState,
                                                vinylMode = vinylMode,
                                                isShortScreen = true,
                                                onToggleVinyl = { vinylMode = !vinylMode },
                                                onTogglePlayPause = onTogglePlayPause,
                                                onNext = onNext,
                                                onPrev = onPrev,
                                                onSeekTo = onSeekTo,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(0.54f)
                                            )
                                            rightContent(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .weight(0.46f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Apple Liquid Glass Gesture HUD (Volume / Next / Prev feedback)
                androidx.compose.animation.AnimatedVisibility(
                    visible = hudKind != null,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(240)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    CarGestureHudPill(
                        kind = hudKind ?: CarSwipeHudKind.VOLUME,
                        volumePct = hudVolumePct,
                        accentColor = resolvedPrimary
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun CarQuickModePills(
    cockpitStyle: CarCockpitStyle,
    colorPalette: CarColorPalette,
    onToggleStyle: () -> Unit,
    onCyclePalette: () -> Unit
) {
    val strings = LocalAppStrings.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .liquidGlassSurface(CircleShape)
                .bouncyClickable(onClick = onToggleStyle)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = "${strings.carStyleName(cockpitStyle)} ⇄",
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Row(
            modifier = Modifier
                .liquidGlassSurface(CircleShape)
                .bouncyClickable(onClick = onCyclePalette)
                .padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Color(colorPalette.primaryHex))
            )
            Text(
                text = strings.carPaletteName(colorPalette),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun PorscheObsidianHeader(
    clockText: String,
    currentView: CarPlayView,
    cockpitStyle: CarCockpitStyle,
    colorPalette: CarColorPalette,
    onSelectView: (CarPlayView) -> Unit,
    onToggleStyle: () -> Unit,
    onCyclePalette: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "FEIWEN COCKPIT  ·  $clockText",
            color = Color.White.copy(alpha = 0.56f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                CarPlayView.STAGE_LYRICS to strings.carTabLyrics,
                CarPlayView.STAGE_QUEUE to strings.carTabSongs,
                CarPlayView.VIDEO to strings.carTabVideo
            ).forEach { (view, label) ->
                val selected = currentView == view
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                        .bouncyClickable { onSelectView(view) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = label,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
            CarQuickModePills(
                cockpitStyle = cockpitStyle,
                colorPalette = colorPalette,
                onToggleStyle = onToggleStyle,
                onCyclePalette = onCyclePalette
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .bouncyClickable(onClick = onOpenSettings),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = strings.settings, tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PorscheObsidianStage(
    playbackState: PlaybackUiState,
    vinylMode: Boolean,
    accentColor: Color,
    onToggleVinyl: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val item = playbackState.currentItem
    val dur = playbackState.durationMs.coerceAtLeast(1L)
    val pos = playbackState.positionMs.coerceIn(0L, dur)
    val hasCoverArt = !item?.artworkUri.isNullOrBlank()
    val showSpinningCover = hasCoverArt || vinylMode

    val vinylSpin = rememberInfiniteTransition(label = "porscheVinyl")
    val vinylAngle by vinylSpin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "porscheVinylAngle"
    )

    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(30.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.bouncyClickable(onClick = onToggleVinyl)
            ) {
                if (showSpinningCover) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 110.dp, minHeight = 110.dp, maxWidth = 196.dp, maxHeight = 196.dp)
                            .aspectRatio(1f)
                            .rotate(if (playbackState.isPlaying) vinylAngle else 0f)
                            .shadow(22.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color(0xFF232734), Color(0xFF0A0C12), Color(0xFF1D212E), Color(0xFF090B10))))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        LumenArtwork(
                            artworkUri = item?.artworkUri,
                            isVideo = item?.isVideo ?: false,
                            cornerRadius = 999.dp,
                            modifier = Modifier.fillMaxSize(if (hasCoverArt) 0.92f else 0.62f)
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF07090F))
                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        )
                    }
                } else {
                    LumenArtwork(
                        artworkUri = null,
                        isVideo = item?.isVideo ?: false,
                        cornerRadius = 28.dp,
                        modifier = Modifier
                            .sizeIn(minWidth = 110.dp, minHeight = 110.dp, maxWidth = 196.dp, maxHeight = 196.dp)
                            .aspectRatio(1f)
                            .shadow(20.dp, RoundedCornerShape(28.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = item?.title ?: LocalAppStrings.current.appTagline,
                    color = Color.White,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee()
                )
                Text(
                    text = item?.let { "${it.artist.localizedTag()}  ·  ${it.album.localizedTag()}" } ?: LocalAppStrings.current.noLyricsYet,
                    color = Color.White.copy(alpha = 0.56f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val lyricLines = playbackState.lyricsDoc?.lines.orEmpty()
                val activeIdx = playbackState.activeLyricIndex
                val activeLine = lyricLines.getOrNull(activeIdx)?.text
                val nextLine = lyricLines.getOrNull(activeIdx + 1)?.text
                if (!activeLine.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.85f))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = activeLine,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!nextLine.isNullOrBlank()) {
                                Text(
                                    text = nextLine,
                                    color = Color.White.copy(alpha = 0.45f),
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(RoundedCornerShape(18.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .bouncyClickable(onClick = onPrev),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .bouncyClickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFF0A0C12),
                        modifier = Modifier.size(28.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .bouncyClickable(onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(formatTimeMs(pos), color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp)
                Slider(
                    value = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac -> onSeekTo((frac * dur).toLong()) },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                )
                Text(formatTimeMs(dur), color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp)
            }
        }
    }
}

@Composable
private fun AppleDockButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = Modifier
            .size(46.dp)
            .then(
                if (selected) Modifier.liquidGlassSurface(shape, elevated = true)
                else Modifier.clip(shape)
            )
            .carFocusable(shape, Color.White)
            .bouncyClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
            modifier = Modifier.size(23.dp)
        )
    }
}

/**
 * Apple Music style aligned player deck:
 * Cover / Rotating Vinyl + Title/Artist + Slim Progress Bar + Centered Transport Controls on the same width axis.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppleAlignedPlayerDeck(
    playbackState: PlaybackUiState,
    vinylMode: Boolean,
    isShortScreen: Boolean,
    onToggleVinyl: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val item = playbackState.currentItem
    val accentColor = playbackState.fluidPalette.accent
    val dur = playbackState.durationMs.coerceAtLeast(1L)
    val pos = playbackState.positionMs.coerceIn(0L, dur)
    val artMaxDp = if (isShortScreen) 124.dp else 178.dp
    val hasCoverArt = !item?.artworkUri.isNullOrBlank()
    val showSpinningCover = hasCoverArt || vinylMode

    val vinylSpin = rememberInfiniteTransition(label = "carVinyl")
    val vinylAngle by vinylSpin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinylAngle"
    )

    Box(
        modifier = modifier.padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Artwork: automatically spins as a circular cover disc when album cover is recognized
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(bottom = if (isShortScreen) 10.dp else 16.dp)
                    .bouncyClickable(onClick = onToggleVinyl)
            ) {
                if (showSpinningCover) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 92.dp, minHeight = 92.dp, maxWidth = artMaxDp, maxHeight = artMaxDp)
                            .aspectRatio(1f)
                            .rotate(if (playbackState.isPlaying) vinylAngle else 0f)
                            .shadow(22.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFF232734), Color(0xFF0A0C12), Color(0xFF1D212E), Color(0xFF090B10))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        LumenArtwork(
                            artworkUri = item?.artworkUri,
                            isVideo = item?.isVideo ?: false,
                            cornerRadius = 999.dp,
                            modifier = Modifier.fillMaxSize(if (hasCoverArt) 0.92f else 0.62f)
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF07090F))
                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        )
                    }
                } else {
                    LumenArtwork(
                        artworkUri = item?.artworkUri,
                        isVideo = item?.isVideo ?: false,
                        cornerRadius = 20.dp,
                        modifier = Modifier
                            .sizeIn(minWidth = 92.dp, minHeight = 92.dp, maxWidth = artMaxDp, maxHeight = artMaxDp)
                            .aspectRatio(1f)
                            .shadow(24.dp, RoundedCornerShape(20.dp))
                            .border(0.9.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(20.dp))
                    )
                }
            }

            // Title + Artist + Liquid Glass Format Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item?.title ?: LocalAppStrings.current.appTagline,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item?.let { "${it.artist.localizedTag()} · ${it.album.localizedTag()}" } ?: "",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .liquidGlassSurface(RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = item.formatBadge,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Slim Progress Slider (Exact same width axis as transport buttons below)
            Slider(
                value = pos.toFloat() / dur.toFloat(),
                onValueChange = { onSeekTo((it * dur).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTimeMs(pos), color = Color.White.copy(alpha = 0.56f), fontSize = 12.sp)
                Text("-${formatTimeMs((dur - pos).coerceAtLeast(0L))}", color = Color.White.copy(alpha = 0.56f), fontSize = 12.sp)
            }

            // Aligned Liquid Glass Transport Controls directly beneath Progress Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidTransportButton(
                    icon = Icons.Rounded.SkipPrevious,
                    size = 54.dp,
                    elevated = false,
                    onClick = onPrev
                )
                LiquidTransportButton(
                    icon = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    size = 66.dp,
                    elevated = true,
                    onClick = onTogglePlayPause
                )
                LiquidTransportButton(
                    icon = Icons.Rounded.SkipNext,
                    size = 54.dp,
                    elevated = false,
                    onClick = onNext
                )
            }
        }
    }
}

@Composable
private fun LiquidTransportButton(
    icon: ImageVector,
    size: Dp,
    elevated: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .liquidGlassSurface(CircleShape, elevated = elevated)
            .carFocusable(CircleShape, Color.White)
            .bouncyClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

@Composable
private fun AppleLyricsStagePanel(
    playbackState: PlaybackUiState,
    isShortScreen: Boolean,
    onSwitchToQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val lines = playbackState.lyricsDoc?.lines.orEmpty()
    val activeIdx = playbackState.activeLyricIndex.coerceIn(0, (lines.size - 1).coerceAtLeast(0))

    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .liquidGlassSurface(CircleShape)
                    .carFocusable(CircleShape, Color.White)
                    .bouncyClickable(onClick = onSwitchToQueue)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = strings.carTabSongs,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center
        ) {
            if (lines.isEmpty()) {
                Text(
                    text = playbackState.currentItem?.title ?: strings.appTagline,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = strings.noLyricsYet,
                    color = Color.White.copy(alpha = 0.50f),
                    fontSize = 15.sp
                )
            } else {
                val window = (-2..2).map { offset ->
                    val idx = activeIdx + offset
                    offset to lines.getOrNull(idx)?.text
                }
                window.forEach { (offset, text) ->
                    if (!text.isNullOrBlank()) {
                        val alpha = when (abs(offset)) {
                            0 -> 1f
                            1 -> 0.52f
                            else -> 0.26f
                        }
                        val sizeSp = when {
                            offset == 0 && isShortScreen -> 22.sp
                            offset == 0 -> 26.sp
                            abs(offset) == 1 -> 18.sp
                            else -> 15.sp
                        }
                        Text(
                            text = text,
                            color = Color.White.copy(alpha = alpha),
                            fontSize = sizeSp,
                            fontWeight = if (offset == 0) FontWeight.Bold else FontWeight.SemiBold,
                            lineHeight = if (offset == 0) 34.sp else 24.sp,
                            maxLines = if (offset == 0) 3 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 5.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun AppleQueueLibraryPanel(
    audioItems: List<MediaItemModel>,
    segment: CarMusicSegment,
    selectedFolderPath: String?,
    currentMediaId: String?,
    isPlaying: Boolean,
    isScanning: Boolean,
    onSelectSegment: (CarMusicSegment) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onPlaySong: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onRefresh: () -> Unit,
    onPickScanFolder: () -> Unit,
    onSwitchToLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current

    Column(
        modifier = modifier
            .liquidGlassSurface(RoundedCornerShape(22.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .liquidGlassSurface(CircleShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(CarMusicSegment.SONGS to strings.tabSongs, CarMusicSegment.FOLDERS to strings.tabFolders).forEach { (seg, label) ->
                    val selected = seg == segment
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                            .carFocusable(CircleShape, Color.White)
                            .bouncyClickable { onSelectSegment(seg) }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RefreshScanButton(isScanning = isScanning, onClick = onRefresh)
                Box(
                    modifier = Modifier
                        .liquidGlassSurface(CircleShape, elevated = true)
                        .carFocusable(CircleShape, Color.White)
                        .bouncyClickable(onClick = onSwitchToLyrics)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(strings.carTabLyrics, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (segment == CarMusicSegment.FOLDERS && selectedFolderPath == null) {
            val folders = remember(audioItems) {
                audioItems.groupBy { it.folderPath }.entries
                    .map { (p, list) -> Triple(list.firstOrNull()?.folderName ?: p, p, list) }
                    .sortedBy { it.first.lowercase() }
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 14.dp),
                modifier = Modifier.weight(1f)
            ) {
                item { ScanFolderCard(onClick = onPickScanFolder) }
                items(folders, key = { it.second }) { (name, path, list) ->
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 62.dp)
                            .clip(shape)
                            .background(Color.White.copy(alpha = 0.06f))
                            .carFocusable(shape, Color.White)
                            .bouncyClickable { onSelectFolder(path) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(strings.trackCountFull(list.size), color = Color.White.copy(alpha = 0.58f), fontSize = 12.5.sp)
                        }
                    }
                }
            }
        } else {
            val activeList = remember(audioItems, selectedFolderPath) {
                if (selectedFolderPath == null) audioItems
                else audioItems.filter { it.folderPath == selectedFolderPath }
            }
            if (selectedFolderPath != null) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .liquidGlassSurface(CircleShape)
                        .bouncyClickable { onSelectFolder(null) }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text("← ${strings.back}", color = Color.White, fontSize = 12.5.sp)
                }
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(activeList, key = { it.id }) { item ->
                    val isCurrent = item.id == currentMediaId
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .then(
                                if (isCurrent) Modifier.liquidGlassSurface(shape, elevated = true)
                                else Modifier.clip(shape).background(Color.White.copy(alpha = 0.04f))
                            )
                            .carFocusable(shape, Color.White)
                            .bouncyClickable { onPlaySong(item, activeList) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LumenArtwork(item.artworkUri, isVideo = false, cornerRadius = 10.dp, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${item.artist.localizedTag()} · ${item.formatBadge}", color = Color.White.copy(alpha = 0.62f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isCurrent) {
                            Spacer(Modifier.width(8.dp))
                            WaveformIndicator(isPlaying = isPlaying, color = Color.White, barWidth = 2.5.dp, maxHeight = 14.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CarVideoGridView(
    videoItems: List<MediaItemModel>,
    currentMediaId: String?,
    isPlaying: Boolean,
    isScanning: Boolean,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onRefresh: () -> Unit,
    onPickScanFolder: () -> Unit
) {
    val strings = LocalAppStrings.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.videoTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .liquidGlassSurface(CircleShape)
                        .carFocusable(CircleShape, Color.White)
                        .bouncyClickable(onClick = onPickScanFolder)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(strings.scanDirectoryBtn, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            RefreshScanButton(isScanning = isScanning, onClick = onRefresh)
        }

        Spacer(Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 215.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(videoItems, key = { it.id }) { video ->
                val isCurrent = video.id == currentMediaId
                val shape = RoundedCornerShape(18.dp)
                Column(
                    modifier = Modifier
                        .liquidGlassSurface(shape, elevated = isCurrent)
                        .carFocusable(shape, Color.White)
                        .bouncyClickable { onPlayVideo(video, videoItems) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        LumenArtwork(video.artworkUri, isVideo = true, cornerRadius = 0.dp, modifier = Modifier.fillMaxSize())
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(video.formatBadge, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(formatTimeMs(video.durationMs), color = Color.White, fontSize = 11.5.sp)
                        }
                        if (isCurrent) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WaveformIndicator(isPlaying = isPlaying, color = Color(0xFF0A0C12), barWidth = 2.dp, maxHeight = 10.dp)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.nowPlayingTag, color = Color(0xFF0A0C12), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(video.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(video.folderName, color = Color.White.copy(alpha = 0.6f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/**
 * Full-width bottom music-reactive ambient wave + light bars that melt seamlessly upward into the background.
 * Uses Android [Visualizer] FFT data bound to [PlaybackSessionBridge.audioSessionId] when permitted,
 * with fast-attack / smooth-decay physics and graceful fallback if unsupported by the car head-unit ROM.
 */
@Composable
private fun BottomMeltedVisualizer(
    isPlaying: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    intensityScale: Float = 1f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val audioSessionId by PlaybackSessionBridge.audioSessionId.collectAsState()
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
    }

    LaunchedEffect(isPlaying, hasAudioPermission) {
        if (isPlaying && !hasAudioPermission && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val barCount = 44
    val targetBars = remember { FloatArray(barCount) }
    val smoothBars = remember { FloatArray(barCount) }
    var targetBass by remember { mutableFloatStateOf(0f) }
    var targetMid by remember { mutableFloatStateOf(0f) }
    var smoothBass by remember { mutableFloatStateOf(0f) }
    var smoothMid by remember { mutableFloatStateOf(0f) }
    var visualizerActive by remember { mutableStateOf(false) }
    var phase by remember { mutableFloatStateOf(0f) }

    val energy by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.08f,
        animationSpec = tween(550),
        label = "vizEnergy"
    )

    DisposableEffect(audioSessionId, isPlaying, hasAudioPermission) {
        var visualizer: Visualizer? = null
        if (isPlaying && hasAudioPermission && audioSessionId > 0) {
            runCatching {
                val viz = Visualizer(audioSessionId)
                val sizeRange = Visualizer.getCaptureSizeRange()
                val captureSize = 1024.coerceIn(sizeRange[0], sizeRange[1])
                viz.captureSize = captureSize
                viz.setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            v: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 8) return
                            val numBins = (fft.size / 2).coerceAtLeast(2)
                            var bassSum = 0f
                            var bassCount = 0
                            var midSum = 0f
                            var midCount = 0

                            for (bar in 0 until barCount) {
                                // Logarithmic mapping across music-relevant FFT bins
                                val t0 = bar.toDouble() / barCount
                                val t1 = (bar + 1).toDouble() / barCount
                                val maxUsefulBin = (numBins * 0.65).coerceAtLeast(16.0)
                                val binStart = (1.0 * maxUsefulBin.pow(t0)).toInt().coerceIn(1, numBins - 1)
                                val binEnd = (1.0 * maxUsefulBin.pow(t1)).toInt().coerceIn(binStart + 1, numBins)

                                var peakMag = 0f
                                for (k in binStart until binEnd) {
                                    val re = fft[2 * k].toFloat()
                                    val im = if (2 * k + 1 < fft.size) fft[2 * k + 1].toFloat() else 0f
                                    val mag = hypot(re, im)
                                    if (mag > peakMag) peakMag = mag
                                }
                                // Logarithmic perceptual scaling
                                val normalized = (ln(1f + peakMag) / 4.4f).coerceIn(0f, 1f)
                                targetBars[bar] = normalized
                                if (bar < 10) {
                                    bassSum += normalized
                                    bassCount++
                                } else if (bar in 10..28) {
                                    midSum += normalized
                                    midCount++
                                }
                            }
                            if (bassCount > 0) targetBass = (bassSum / bassCount).coerceIn(0f, 1f)
                            if (midCount > 0) targetMid = (midSum / midCount).coerceIn(0f, 1f)
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                viz.enabled = true
                visualizer = viz
                visualizerActive = true
            }.onFailure {
                visualizerActive = false
            }
        } else {
            visualizerActive = false
        }

        onDispose {
            visualizerActive = false
            runCatching {
                visualizer?.enabled = false
                visualizer?.release()
            }
        }
    }

    LaunchedEffect(isPlaying, visualizerActive) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    val speed = if (isPlaying) 2.6f + smoothBass * 2.4f else 0.4f
                    phase += dt * speed

                    if (!isPlaying) {
                        for (i in 0 until barCount) targetBars[i] = 0f
                        targetBass = 0f
                        targetMid = 0f
                    } else if (!visualizerActive) {
                        // Graceful dynamic fallback with simulated beat swell when ROM blocks Visualizer
                        val dynamicPulse = (0.45f + 0.55f * sin(phase * 0.72f) * cos(phase * 0.31f))
                            .coerceIn(0.18f, 1f)
                        targetBass = dynamicPulse * 0.85f
                        targetMid = (0.35f + 0.45f * sin(phase * 1.15f + 1.2f)).coerceIn(0.15f, 0.9f)
                        for (i in 0 until barCount) {
                            val nx = i.toFloat() / barCount
                            val env = sin(nx * Math.PI).toFloat()
                            val beat = (0.5f + 0.5f * sin(phase * 1.8f + i * 0.42f) * cos(phase * 1.1f - i * 0.27f))
                            targetBars[i] = (0.08f + 0.78f * env * beat * dynamicPulse).coerceIn(0f, 1f)
                        }
                    }

                    // Fast-attack / smooth-decay envelope physics
                    for (i in 0 until barCount) {
                        val t = targetBars[i]
                        val c = smoothBars[i]
                        val rate = if (t > c) 0.44f else 0.12f
                        smoothBars[i] = c + (t - c) * rate
                    }
                    smoothBass += (targetBass - smoothBass) * (if (targetBass > smoothBass) 0.42f else 0.10f)
                    smoothMid += (targetMid - smoothMid) * (if (targetMid > smoothMid) 0.35f else 0.11f)
                }
                lastNs = ns
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Trigger frame invalidation via phase
        val p = phase

        // 1. Two layered soft glowing waves rising from bottom edge driven by bass & mid energy
        for (layer in 0..1) {
            val bandEnergy = if (layer == 0) smoothBass else smoothMid
            val path = Path().apply {
                moveTo(0f, h)
                val amp = h * (if (layer == 0) 0.08f + 0.22f * bandEnergy else 0.06f + 0.16f * bandEnergy) * energy
                val base = h * (if (layer == 0) 0.72f - 0.12f * bandEnergy else 0.80f - 0.08f * bandEnergy)
                val stepX = (w / 36f).coerceAtLeast(10f)
                var x = 0f
                while (x <= w + stepX) {
                    val nx = x / w
                    val wave = sin(nx * 6.5f + p * (if (layer == 0) 1.0f else -1.35f)) * 0.55f +
                        cos(nx * 11f - p * 1.6f + layer) * 0.45f
                    lineTo(x, base + wave * amp)
                    x += stepX
                }
                lineTo(w, h)
                close()
            }
            val c = if (layer == 0) primaryColor else secondaryColor
            val glowAlpha = ((if (layer == 0) 0.14f + 0.24f * bandEnergy else 0.10f + 0.18f * bandEnergy) * energy * intensityScale)
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, c.copy(alpha = glowAlpha.coerceIn(0.02f, 0.42f))),
                    startY = h * 0.18f,
                    endY = h
                )
            )
        }

        // 2. Soft gradient vertical FFT light filaments melting into the aurora background
        val step = w / barCount
        val barW = (step * 0.28f).coerceAtLeast(3f)
        for (i in 0 until barCount) {
            val nx = i.toFloat() / barCount
            val edgeSoftener = 0.35f + 0.65f * sin(nx * Math.PI).toFloat()
            val normHeight = (0.03f + smoothBars[i] * edgeSoftener * 0.88f) * energy
            val bh = normHeight * h * 0.86f
            val x = i * step + (step - barW) * 0.5f
            val topY = h - bh

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        primaryColor.copy(alpha = ((0.14f + smoothBars[i] * 0.24f) * intensityScale).coerceAtMost(0.42f)),
                        secondaryColor.copy(alpha = ((0.22f + smoothBars[i] * 0.28f) * intensityScale).coerceAtMost(0.52f))
                    ),
                    startY = topY,
                    endY = h
                ),
                topLeft = Offset(x, topY),
                size = Size(barW, bh + 12f),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun CarGestureHudPill(
    kind: CarSwipeHudKind,
    volumePct: Int,
    accentColor: Color
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier
            .liquidGlassSurface(CircleShape, elevated = true)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (kind) {
            CarSwipeHudKind.VOLUME -> {
                Icon(
                    imageVector = if (volumePct == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "${strings.carVolumeLabel} $volumePct%",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            CarSwipeHudKind.PREV_TRACK -> {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
                Text(strings.islandPrev, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            CarSwipeHudKind.NEXT_TRACK -> {
                Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
                Text(strings.islandNext, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun formatCarClock(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
