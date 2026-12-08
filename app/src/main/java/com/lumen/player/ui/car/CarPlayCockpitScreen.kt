package com.lumen.player.ui.car

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lyrics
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.player.PlaybackUiState
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.RefreshScanButton
import com.lumen.player.ui.components.ScanFolderCard
import com.lumen.player.ui.components.WaveformIndicator
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CarPlayView {
    DASHBOARD,
    MUSIC,
    VIDEO,
    LYRICS
}

private enum class CarMusicSegment {
    SONGS,
    FOLDERS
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
            if (focused) {
                Modifier.border(2.2.dp, focusColor, shape)
            } else {
                Modifier
            }
        )
}

@Composable
fun CarPlayCockpitScreen(
    audioItems: List<MediaItemModel>,
    videoItems: List<MediaItemModel>,
    playbackState: PlaybackUiState,
    isScanning: Boolean,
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

    var currentView by remember { mutableStateOf(CarPlayView.DASHBOARD) }
    var musicSegment by remember { mutableStateOf(CarMusicSegment.SONGS) }
    var selectedFolderPath by remember { mutableStateOf<String?>(null) }

    // Live CarPlay dock clock
    var clockText by remember { mutableStateOf(formatCarClock()) }
    LaunchedEffect(Unit) {
        while (true) {
            clockText = formatCarClock()
            delay(15_000L)
        }
    }

    // Bidirectional system media volume sync for steering wheel +/- and touchscreen slider
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var currentVolume by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var volumeBeforeMute by remember { mutableIntStateOf(currentVolume.coerceAtLeast(1)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun updateMediaVolume(newVol: Int) {
        val clamped = newVol.coerceIn(0, maxVolume)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
        currentVolume = clamped
        if (clamped > 0) volumeBeforeMute = clamped
    }

    val palette = playbackState.fluidPalette
    val ambientBrush = Brush.radialGradient(
        colors = listOf(
            palette.primary.copy(alpha = 0.28f),
            palette.secondary.copy(alpha = 0.16f),
            tokens.background
        )
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .background(ambientBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val isWidescreen = maxWidth >= 580.dp
        val isShortScreen = maxHeight < 460.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // 1. Apple CarPlay Left Translucent Vertical Dock
            Column(
                modifier = Modifier
                    .width(74.dp)
                    .fillMaxHeight()
                    .background(Color(0xB810131C))
                    .border(0.6.dp, Color.White.copy(alpha = 0.10f))
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = clockText,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "CarPlay",
                        color = tokens.accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CarDockIcon(
                        icon = Icons.Rounded.Dashboard,
                        label = strings.carTabSongs,
                        gradient = listOf(Color(0xFFFA243C), Color(0xFFFF6B81)),
                        selected = currentView == CarPlayView.DASHBOARD,
                        onClick = { currentView = CarPlayView.DASHBOARD }
                    )
                    CarDockIcon(
                        icon = Icons.Rounded.MusicNote,
                        label = strings.carTabSongs,
                        gradient = listOf(Color(0xFF2563EB), Color(0xFF38BDF8)),
                        selected = currentView == CarPlayView.MUSIC,
                        onClick = { currentView = CarPlayView.MUSIC }
                    )
                    CarDockIcon(
                        icon = Icons.Rounded.Movie,
                        label = strings.carTabVideo,
                        gradient = listOf(Color(0xFF7C3AED), Color(0xFFC084FC)),
                        selected = currentView == CarPlayView.VIDEO,
                        onClick = { currentView = CarPlayView.VIDEO }
                    )
                    CarDockIcon(
                        icon = Icons.Rounded.Lyrics,
                        label = strings.carTabLyrics,
                        gradient = listOf(Color(0xFF059669), Color(0xFF34D399)),
                        selected = currentView == CarPlayView.LYRICS,
                        onClick = { currentView = CarPlayView.LYRICS }
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.09f))
                            .carFocusable(CircleShape, Color.White)
                            .bouncyClickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = strings.settings,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .carFocusable(CircleShape, Color.White)
                            .bouncyClickable { currentView = CarPlayView.DASHBOARD },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = strings.carDashTitle,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 2. Main CarPlay Content Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(14.dp)
            ) {
                when (currentView) {
                    CarPlayView.DASHBOARD -> CarDashboardView(
                        isWidescreen = isWidescreen,
                        isShortScreen = isShortScreen,
                        audioItems = audioItems,
                        videoCount = videoItems.size,
                        playbackState = playbackState,
                        isScanning = isScanning,
                        currentVolume = currentVolume,
                        maxVolume = maxVolume,
                        onVolumeChange = ::updateMediaVolume,
                        onToggleMute = {
                            if (currentVolume > 0) updateMediaVolume(0) else updateMediaVolume(volumeBeforeMute)
                        },
                        onPlaySong = onPlaySong,
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNext,
                        onPrev = onPrev,
                        onSeekTo = onSeekTo,
                        onRefresh = onRefresh,
                        onPickScanFolder = onPickScanFolder,
                        onOpenMusic = { currentView = CarPlayView.MUSIC },
                        onOpenVideo = { currentView = CarPlayView.VIDEO },
                        onOpenLyrics = { currentView = CarPlayView.LYRICS }
                    )

                    CarPlayView.MUSIC -> CarMusicLibraryView(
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
                        onOpenNowPlaying = { currentView = CarPlayView.LYRICS }
                    )

                    CarPlayView.VIDEO -> CarVideoLibraryView(
                        videoItems = videoItems,
                        currentMediaId = playbackState.currentItem?.id,
                        isPlaying = playbackState.isPlaying,
                        isScanning = isScanning,
                        onPlayVideo = onPlayVideo,
                        onRefresh = onRefresh,
                        onPickScanFolder = onPickScanFolder,
                        onOpenNowPlaying = { currentView = CarPlayView.LYRICS }
                    )

                    CarPlayView.LYRICS -> CarLyricsStageView(
                        isWidescreen = isWidescreen,
                        isShortScreen = isShortScreen,
                        playbackState = playbackState,
                        currentVolume = currentVolume,
                        maxVolume = maxVolume,
                        onVolumeChange = ::updateMediaVolume,
                        onToggleMute = {
                            if (currentVolume > 0) updateMediaVolume(0) else updateMediaVolume(volumeBeforeMute)
                        },
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNext,
                        onPrev = onPrev,
                        onSeekTo = onSeekTo
                    )
                }
            }
        }
    }
}

@Composable
private fun CarDockIcon(
    icon: ImageVector,
    label: String,
    gradient: List<Color>,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(Brush.linearGradient(gradient))
            .then(
                if (selected) Modifier.border(2.2.dp, Color.White, shape)
                else Modifier.border(0.7.dp, Color.White.copy(alpha = 0.22f), shape)
            )
            .carFocusable(shape, Color(0xFFFFD54F))
            .bouncyClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CarDashboardView(
    isWidescreen: Boolean,
    isShortScreen: Boolean,
    audioItems: List<MediaItemModel>,
    videoCount: Int,
    playbackState: PlaybackUiState,
    isScanning: Boolean,
    currentVolume: Int,
    maxVolume: Int,
    onVolumeChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onPlaySong: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRefresh: () -> Unit,
    onPickScanFolder: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenLyrics: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val cardShape = RoundedCornerShape(22.dp)

    val leftPanel: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod
                .clip(cardShape)
                .background(Color(0xAA161A26))
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), cardShape)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.carDashTitle,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.accent.copy(alpha = 0.2f))
                            .carFocusable(CircleShape, Color.White)
                            .bouncyClickable(onClick = onPickScanFolder)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = strings.carUsbScanShort,
                            color = tokens.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    RefreshScanButton(isScanning = isScanning, onClick = onRefresh)
                }
            }

            Spacer(Modifier.height(10.dp))

            // Quick CarPlay Shortcut Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CarShortcutTile(
                    title = strings.carTabSongs,
                    subtitle = "${audioItems.size}",
                    accent = tokens.accent,
                    onClick = onOpenMusic,
                    modifier = Modifier.weight(1f)
                )
                CarShortcutTile(
                    title = strings.carTabVideo,
                    subtitle = "$videoCount",
                    accent = Color(0xFFA78BFA),
                    onClick = onOpenVideo,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(audioItems.take(40), key = { it.id }) { item ->
                    val isCurrent = item.id == playbackState.currentItem?.id
                    val rowShape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clip(rowShape)
                            .background(if (isCurrent) tokens.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                            .then(
                                if (isCurrent) Modifier.border(1.dp, tokens.accent.copy(alpha = 0.7f), rowShape)
                                else Modifier
                            )
                            .carFocusable(rowShape, Color.White)
                            .bouncyClickable { onPlaySong(item, audioItems) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LumenArtwork(
                            artworkUri = item.artworkUri,
                            isVideo = item.isVideo,
                            cornerRadius = 10.dp,
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${item.artist} · ${item.formatBadge}",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isCurrent) {
                            Spacer(Modifier.width(8.dp))
                            WaveformIndicator(
                                isPlaying = playbackState.isPlaying,
                                color = tokens.accent,
                                barWidth = 3.dp,
                                maxHeight = 16.dp
                            )
                        }
                    }
                }
            }
        }
    }

    val rightPanel: @Composable (Modifier) -> Unit = { mod ->
        val item = playbackState.currentItem
        val activeLyric = playbackState.lyricsDoc?.lines
            ?.getOrNull(playbackState.activeLyricIndex)?.text
        val coverMaxDp: Dp = if (isShortScreen) 120.dp else 188.dp

        Column(
            modifier = mod
                .clip(cardShape)
                .background(Color(0xC2141724))
                .border(0.8.dp, Color.White.copy(alpha = 0.16f), cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.carNowPlayingPill,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .carFocusable(CircleShape, Color.White)
                        .bouncyClickable(onClick = onOpenLyrics)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = strings.carTabLyrics,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                LumenArtwork(
                    artworkUri = item?.artworkUri,
                    isVideo = item?.isVideo ?: false,
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .sizeIn(minWidth = 88.dp, minHeight = 88.dp, maxWidth = coverMaxDp, maxHeight = coverMaxDp)
                        .aspectRatio(1f)
                )
                Spacer(Modifier.height(if (isShortScreen) 6.dp else 12.dp))
                Text(
                    text = item?.title ?: "飞文 · FeiWen",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item?.let { "${it.artist} · ${it.album}" } ?: strings.heroSubtitle,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!activeLyric.isNullOrBlank() && !isShortScreen) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = activeLyric,
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                val dur = playbackState.durationMs.coerceAtLeast(1L)
                val pos = playbackState.positionMs.coerceIn(0L, dur)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(formatTimeMs(pos), color = Color.White.copy(alpha = 0.65f), fontSize = 12.5.sp)
                    Slider(
                        value = pos.toFloat() / dur.toFloat(),
                        onValueChange = { onSeekTo((it * dur).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = tokens.accent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    Text(formatTimeMs(dur), color = Color.White.copy(alpha = 0.65f), fontSize = 12.5.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CarTransportButton(
                        icon = Icons.Rounded.SkipPrevious,
                        size = 56.dp,
                        containerColor = Color.White.copy(alpha = 0.12f),
                        iconColor = Color.White,
                        onClick = onPrev
                    )
                    CarTransportButton(
                        icon = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        size = 68.dp,
                        containerColor = Color.White,
                        iconColor = Color(0xFF0B0D14),
                        onClick = onTogglePlayPause
                    )
                    CarTransportButton(
                        icon = Icons.Rounded.SkipNext,
                        size = 56.dp,
                        containerColor = Color.White.copy(alpha = 0.12f),
                        iconColor = Color.White,
                        onClick = onNext
                    )
                }

                Spacer(Modifier.height(6.dp))
                CarVolumeBar(
                    currentVolume = currentVolume,
                    maxVolume = maxVolume,
                    onVolumeChange = onVolumeChange,
                    onToggleMute = onToggleMute
                )
            }
        }
    }

    if (isWidescreen) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            leftPanel(Modifier.weight(0.50f).fillMaxHeight())
            rightPanel(Modifier.weight(0.50f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rightPanel(Modifier.fillMaxWidth().weight(0.52f))
            leftPanel(Modifier.fillMaxWidth().weight(0.48f))
        }
    }
}

@Composable
private fun CarShortcutTile(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .carFocusable(shape, Color.White)
            .bouncyClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = subtitle,
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CarTransportButton(
    icon: ImageVector,
    size: Dp,
    containerColor: Color,
    iconColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .carFocusable(CircleShape, Color(0xFFFFD54F))
            .bouncyClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

@Composable
private fun CarVolumeBar(
    currentVolume: Int,
    maxVolume: Int,
    onVolumeChange: (Int) -> Unit,
    onToggleMute: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .carFocusable(CircleShape, Color.White)
                .bouncyClickable(onClick = onToggleMute),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (currentVolume == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = strings.carVolumeLabel,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
        Slider(
            value = currentVolume.toFloat() / maxVolume.toFloat(),
            onValueChange = { frac -> onVolumeChange((frac * maxVolume).toInt()) },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
        )
        Text(
            text = "${(currentVolume * 100 / maxVolume)}%",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun CarMusicLibraryView(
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
    onOpenNowPlaying: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(strings.libraryTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)

            // Apple CarPlay Segmented Control
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(CarMusicSegment.SONGS to strings.tabSongs, CarMusicSegment.FOLDERS to strings.tabFolders).forEach { (seg, label) ->
                    val selected = seg == segment
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color.Transparent)
                            .carFocusable(CircleShape, tokens.accent)
                            .bouncyClickable { onSelectSegment(seg) }
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color(0xFF0B0D14) else Color.White.copy(alpha = 0.85f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RefreshScanButton(isScanning = isScanning, onClick = onRefresh)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.accent)
                        .carFocusable(CircleShape, Color.White)
                        .bouncyClickable(onClick = onOpenNowPlaying)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = strings.carNowPlayingPill,
                        color = tokens.onAccent,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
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
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 230.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    ScanFolderCard(onClick = onPickScanFolder)
                }
                items(folders, key = { it.second }) { (name, path, list) ->
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .clip(shape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.7.dp, Color.White.copy(alpha = 0.14f), shape)
                            .carFocusable(shape, Color.White)
                            .bouncyClickable { onSelectFolder(path) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(strings.trackCountFull(list.size), color = Color.White.copy(alpha = 0.62f), fontSize = 13.sp)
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
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .bouncyClickable { onSelectFolder(null) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("← ${strings.back}", color = Color.White, fontSize = 13.sp)
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 230.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(activeList, key = { it.id }) { item ->
                    val isCurrent = item.id == currentMediaId
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .clip(shape)
                            .background(if (isCurrent) tokens.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                            .border(
                                width = if (isCurrent) 1.4.dp else 0.7.dp,
                                color = if (isCurrent) tokens.accent else Color.White.copy(alpha = 0.14f),
                                shape = shape
                            )
                            .carFocusable(shape, Color.White)
                            .bouncyClickable { onPlaySong(item, activeList) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LumenArtwork(item.artworkUri, isVideo = false, cornerRadius = 10.dp, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${item.artist} · ${item.formatBadge}", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isCurrent) {
                            Spacer(Modifier.width(6.dp))
                            WaveformIndicator(isPlaying = isPlaying, color = tokens.accent, barWidth = 3.dp, maxHeight = 14.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CarVideoLibraryView(
    videoItems: List<MediaItemModel>,
    currentMediaId: String?,
    isPlaying: Boolean,
    isScanning: Boolean,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onRefresh: () -> Unit,
    onPickScanFolder: () -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    val tokens = LocalLumenTokens.current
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
                        .clip(CircleShape)
                        .background(tokens.accent.copy(alpha = 0.2f))
                        .carFocusable(CircleShape, Color.White)
                        .bouncyClickable(onClick = onPickScanFolder)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(strings.scanDirectoryBtn, color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RefreshScanButton(isScanning = isScanning, onClick = onRefresh)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.accent)
                        .carFocusable(CircleShape, Color.White)
                        .bouncyClickable(onClick = onOpenNowPlaying)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(strings.carNowPlayingPill, color = tokens.onAccent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 210.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(videoItems, key = { it.id }) { video ->
                val isCurrent = video.id == currentMediaId
                val shape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .clip(shape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(
                            width = if (isCurrent) 1.6.dp else 0.7.dp,
                            color = if (isCurrent) tokens.accent else Color.White.copy(alpha = 0.14f),
                            shape = shape
                        )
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
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(video.formatBadge, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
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
                                    .background(tokens.accent)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WaveformIndicator(isPlaying = isPlaying, color = tokens.onAccent, barWidth = 2.dp, maxHeight = 10.dp)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.nowPlayingTag, color = tokens.onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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

@Composable
private fun CarLyricsStageView(
    isWidescreen: Boolean,
    isShortScreen: Boolean,
    playbackState: PlaybackUiState,
    currentVolume: Int,
    maxVolume: Int,
    onVolumeChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val item = playbackState.currentItem
    val lines = playbackState.lyricsDoc?.lines.orEmpty()
    val activeIdx = playbackState.activeLyricIndex.coerceIn(0, (lines.size - 1).coerceAtLeast(0))
    val prevLine = if (activeIdx > 0) lines.getOrNull(activeIdx - 1)?.text else null
    val curLine = lines.getOrNull(activeIdx)?.text ?: strings.noLyricsYet
    val nextLine = if (activeIdx + 1 < lines.size) lines.getOrNull(activeIdx + 1)?.text else null

    val cardShape = RoundedCornerShape(22.dp)
    val dur = playbackState.durationMs.coerceAtLeast(1L)
    val pos = playbackState.positionMs.coerceIn(0L, dur)
    val artMax: Dp = if (isShortScreen) 110.dp else 184.dp

    val leftControls: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            LumenArtwork(
                artworkUri = item?.artworkUri,
                isVideo = item?.isVideo ?: false,
                cornerRadius = 20.dp,
                modifier = Modifier
                    .sizeIn(minWidth = 88.dp, minHeight = 88.dp, maxWidth = artMax, maxHeight = artMax)
                    .aspectRatio(1f)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = item?.title ?: "飞文 · FeiWen",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item?.artist ?: "",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CarTransportButton(Icons.Rounded.SkipPrevious, 52.dp, Color.White.copy(alpha = 0.14f), Color.White, onPrev)
                CarTransportButton(if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 62.dp, Color.White, Color(0xFF0B0D14), onTogglePlayPause)
                CarTransportButton(Icons.Rounded.SkipNext, 52.dp, Color.White.copy(alpha = 0.14f), Color.White, onNext)
            }
        }
    }

    val lyricsPanel: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.Center
        ) {
            if (!prevLine.isNullOrBlank()) {
                Text(prevLine, color = Color.White.copy(alpha = 0.45f), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
            }
            Text(
                text = curLine,
                color = Color.White,
                fontSize = if (isShortScreen) 21.sp else 25.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 32.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (!nextLine.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(nextLine, color = Color.White.copy(alpha = 0.45f), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatTimeMs(pos), color = Color.White.copy(alpha = 0.65f), fontSize = 12.5.sp)
                Slider(
                    value = pos.toFloat() / dur.toFloat(),
                    onValueChange = { onSeekTo((it * dur).toLong()) },
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = tokens.accent, inactiveTrackColor = Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                Text(formatTimeMs(dur), color = Color.White.copy(alpha = 0.65f), fontSize = 12.5.sp)
            }
            CarVolumeBar(currentVolume, maxVolume, onVolumeChange, onToggleMute)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(cardShape)
            .background(Color(0xC2141724))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), cardShape)
            .padding(16.dp)
    ) {
        if (isWidescreen) {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                leftControls(Modifier.weight(0.38f))
                lyricsPanel(Modifier.weight(0.62f))
            }
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                leftControls(Modifier.fillMaxWidth())
                lyricsPanel(Modifier.fillMaxWidth())
            }
        }
    }
}

private fun formatCarClock(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
