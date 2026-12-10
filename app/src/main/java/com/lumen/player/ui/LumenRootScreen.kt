package com.lumen.player.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.AppContainer
import com.lumen.player.BuildConfig
import com.lumen.player.data.local.CarUiMode
import com.lumen.player.data.local.FileOpResult
import com.lumen.player.data.remote.UpdateCheckResult
import com.lumen.player.domain.model.IslandState
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.ui.car.CarPlayCockpitScreen
import com.lumen.player.ui.components.DeleteMediaChoiceDialog
import com.lumen.player.ui.components.DeleteTarget
import com.lumen.player.ui.components.EditMediaDialog
import com.lumen.player.ui.components.FloatingMiniNowPlayingBar
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.i18n.resolveAppStrings
import com.lumen.player.ui.island.DynamicTopIsland
import com.lumen.player.ui.island.rememberCutoutIslandSpec
import com.lumen.player.ui.library.LibraryScreen
import com.lumen.player.ui.player.NowPlayingSheet
import com.lumen.player.ui.playlist.PlaylistScreen
import com.lumen.player.ui.settings.AboutScreen
import com.lumen.player.ui.settings.NasSettingsScreen
import com.lumen.player.ui.settings.PluginManagerScreen
import com.lumen.player.ui.settings.SettingsScreen
import com.lumen.player.ui.theme.LocalLumenTokens
import com.lumen.player.ui.theme.LumenTheme
import com.lumen.player.ui.tools.AudioToolsScreen
import com.lumen.player.ui.video.VideoLibraryScreen
import com.lumen.player.ui.video.VideoPlayerScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

enum class RootTab {
    MUSIC,
    VIDEO,
    PLAYLIST,
    TOOLS
}

@Composable
fun LumenRootScreen(
    container: AppContainer,
    hasStoragePermission: Boolean,
    isInPipMode: Boolean,
    onRequestPermissions: () -> Unit,
    onEnterPip: () -> Unit
) {
    val prefsOrNull by container.preferencesStore.preferences.collectAsState(initial = null)
    val prefs = prefsOrNull ?: return
    val audioItems by container.mediaRepository.audioItems.collectAsState(initial = emptyList())
    val videoItems by container.mediaRepository.videoItems.collectAsState(initial = emptyList())
    val isScanning by container.mediaRepository.isScanning.collectAsState()
    val favoriteIds by container.mediaRepository.favoriteIds.collectAsState(initial = emptySet())
    val recentIds by container.mediaRepository.recentMediaIds.collectAsState(initial = emptyList())
    val mostPlayedIds by container.mediaRepository.mostPlayedIds.collectAsState(initial = emptyList())
    val playCountMap by container.mediaRepository.playCountMap.collectAsState(initial = emptyMap())
    val installedPlugins by container.pluginRepository.plugins.collectAsState()
    val playlists by container.mediaRepository.playlists.collectAsState(initial = emptyList())
    val playbackState by container.playerController.uiState.collectAsState()
    val playerControllerInstance by container.playerController.playerFlow.collectAsState()
    val nasConfig by container.nasConfigStore.config.collectAsState(
        initial = com.lumen.player.data.nas.NasConfig()
    )
    val nasStatus by container.nasMediaSource.status.collectAsState()

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = remember(prefs.appLanguage) { resolveAppStrings(prefs.appLanguage) }

    var activeTab by remember {
        mutableStateOf(
            RootTab.entries.firstOrNull { it.name == prefs.lastRootTab } ?: RootTab.MUSIC
        )
    }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showPluginManager by remember { mutableStateOf(false) }
    var showNasSettings by remember { mutableStateOf(false) }
    var startInLyricsMode by remember { mutableStateOf(false) }
    var startWithQueueOpen by remember { mutableStateOf(false) }

    var editingItem by remember { mutableStateOf<MediaItemModel?>(null) }
    var deleteTarget by remember { mutableStateOf<DeleteTarget?>(null) }
    var pendingFileOpAction by remember { mutableStateOf<(suspend () -> Unit)?>(null) }

    var startupUpdatePrompt by remember { mutableStateOf<UpdateCheckResult.UpdateAvailable?>(null) }
    var isStartupUpdating by remember { mutableStateOf(false) }
    var startupDownloadProgress by remember { mutableFloatStateOf(0f) }
    var startupDownloadedApk by remember { mutableStateOf<File?>(null) }
    var startupUpdateHint by remember { mutableStateOf<String?>(null) }
    val uriHandler = LocalUriHandler.current

    // Restore last played audio/video + position + queue once media library is available
    LaunchedEffect(hasStoragePermission, audioItems.size, videoItems.size) {
        if (hasStoragePermission && (audioItems.isNotEmpty() || videoItems.isNotEmpty())) {
            container.playerController.restoreLastPlaybackIfNeeded(audioItems + videoItems)
        }
    }

    // Silent startup version check (only for direct GitHub distribution): prompt if a newer non-skipped version exists
    LaunchedEffect(Unit) {
        if (!BuildConfig.ENABLE_SELF_UPDATE) return@LaunchedEffect
        delay(1200)
        val savedPrefs = container.preferencesStore.preferences.first()
        val result = container.gitHubUpdater.checkLatestRelease(
            repoSlug = savedPrefs.githubRepoSlug,
            customServerUrl = savedPrefs.customUpdateUrl
        )
        if (result is UpdateCheckResult.UpdateAvailable) {
            val normLatest = result.latestVersion.trim().removePrefix("v").removePrefix("V").lowercase()
            val normSkipped = savedPrefs.skippedUpdateVersion.trim().removePrefix("v").removePrefix("V").lowercase()
            if (normLatest.isNotBlank() && normLatest != normSkipped) {
                startupUpdatePrompt = result
            }
        }
    }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = pendingFileOpAction
        pendingFileOpAction = null
        if (result.resultCode == Activity.RESULT_OK && action != null) {
            scope.launch { action() }
        }
    }

    fun triggerManualScan() {
        scope.launch {
            val (aCount, vCount) = container.mediaRepository.refreshLibrary(forceSystemRescan = true)
            snackbarHostState.showSnackbar(strings.scanCompletedToast(aCount, vCount))
        }
    }

    val libraryFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            scope.launch {
                container.preferencesStore.addSafTreeUri(uri.toString())
                val (aCount, vCount) = container.mediaRepository.refreshLibrary(forceSystemRescan = true)
                snackbarHostState.showSnackbar("${strings.addedSafFolderToast} · ${strings.scanCompletedToast(aCount, vCount)}")
            }
        }
    }

    LaunchedEffect(playbackState.lastError) {
        val err = playbackState.lastError
        if (err != null) {
            snackbarHostState.showSnackbar(err)
            container.playerController.clearError()
        }
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        LumenTheme(themeStyle = prefs.themeStyle) {
            val tokens = LocalLumenTokens.current
            val config = LocalConfiguration.current
            val isAutomotiveOs = (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_CAR ||
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
            val isTabletOrLargeCarScreen = config.smallestScreenWidthDp >= 580
            val isNoSimCarOrPad = !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) &&
                config.screenWidthDp >= 600 && config.screenWidthDp > config.screenHeightDp
            val isCarMode = when (prefs.carUiMode) {
                CarUiMode.ALWAYS_CAR -> true
                CarUiMode.ALWAYS_PHONE -> false
                CarUiMode.AUTO -> isAutomotiveOs || isTabletOrLargeCarScreen || isNoSimCarOrPad
            }
            val isFullscreenPlayerOpen = !isCarMode && playbackState.islandState == IslandState.FULLSCREEN && playbackState.currentItem != null
            val isExpandedIsland = !isCarMode && playbackState.islandState == IslandState.EXPANDED && playbackState.currentItem != null
            // 由系统 DisplayCutout 真实矩形推导顶部安全区，所有机型/分辨率/挖孔尺寸自适应
            val cutoutSpec = rememberCutoutIslandSpec(statusBarVisible = !prefs.hideStatusBar)
            // 首页不再显示紧凑态顶部胶囊（应用内界面全屏），仅展开态保留顶部卡片
            val hasTopIsland = isExpandedIsland
            val contentTopPad = cutoutSpec.headerTotalTopDp + if (hasTopIsland) 6.dp else 0.dp
            val showFloatingMiniBar = !isCarMode &&
                prefs.showMiniPlayerBar &&
                playbackState.currentItem != null &&
                !isFullscreenPlayerOpen &&
                !playbackState.isVideoScreenVisible &&
                !showSettings &&
                !showAbout &&
                !showNasSettings
            val listBottomPadding = 16.dp

            // BackHandler hierarchy for fullscreen sheet & expanded top card
            BackHandler(enabled = isExpandedIsland && !isFullscreenPlayerOpen && !showSettings && !showAbout && !showNasSettings && !playbackState.isVideoScreenVisible) {
                container.playerController.setIslandState(IslandState.COMPACT)
            }
            BackHandler(enabled = isFullscreenPlayerOpen && !playbackState.isVideoScreenVisible) {
                container.playerController.setIslandState(IslandState.COMPACT)
            }

            val backdropScale by animateFloatAsState(
                targetValue = if (isFullscreenPlayerOpen) 0.93f else 1.0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "backdropScale"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.background)
            ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = if (showFloatingMiniBar) 116.dp else 68.dp)
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = backdropScale
                            scaleY = backdropScale
                        }
                ) { _ ->
                    if (isCarMode && hasStoragePermission) {
                        CarPlayCockpitScreen(
                            audioItems = audioItems,
                            videoItems = videoItems,
                            playbackState = playbackState,
                            isScanning = isScanning,
                            cockpitStyle = prefs.carCockpitStyle,
                            colorPalette = prefs.carColorPalette,
                            onSelectCockpitStyle = { style ->
                                scope.launch { container.preferencesStore.setCarCockpitStyle(style) }
                            },
                            onSelectColorPalette = { palette ->
                                scope.launch { container.preferencesStore.setCarColorPalette(palette) }
                            },
                            onPlaySong = { item, queue ->
                                container.playerController.playMedia(item, queue)
                            },
                            onPlayVideo = { video, list ->
                                container.playerController.playMedia(video, list)
                            },
                            onTogglePlayPause = { container.playerController.togglePlayPause() },
                            onNext = { container.playerController.seekToNext() },
                            onPrev = { container.playerController.skipToPreviousItem() },
                            onSeekTo = { container.playerController.seekTo(it) },
                            onRefresh = { triggerManualScan() },
                            onPickScanFolder = { libraryFolderPicker.launch(null) },
                            onOpenSettings = { showSettings = true }
                        )
                    } else {
                        // 全屏：内容从屏幕顶缘开始，状态栏/挖孔的安全区统一由 cutoutSpec 处理
                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            if (!hasStoragePermission) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(32.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(strings.welcomeTitle, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = strings.welcomeDesc,
                                        color = Color.White.copy(alpha = 0.68f),
                                        fontSize = 14.sp
                                    )
                                    Spacer(Modifier.height(22.dp))
                                    Button(
                                        onClick = onRequestPermissions,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                                    ) {
                                        Text(strings.grantPermissionBtn, color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            } else {
                                when (activeTab) {
                                    RootTab.MUSIC -> LibraryScreen(
                                        songs = audioItems,
                                        playlists = playlists,
                                        favoriteIds = favoriteIds,
                                        playCountMap = playCountMap,
                                        layoutMode = prefs.libraryLayoutMode,
                                        sortBy = prefs.librarySortBy,
                                        sortAsc = prefs.librarySortAsc,
                                        currentMediaId = playbackState.currentItem?.id,
                                        isPlaying = playbackState.isPlaying,
                                        isScanning = isScanning,
                                        cutoutSpec = cutoutSpec,
                                        bottomContentPadding = listBottomPadding,
                                        onPlaySong = { item, queue ->
                                            if (item.id == playbackState.currentItem?.id) {
                                                startInLyricsMode = false
                                                startWithQueueOpen = false
                                                container.playerController.setIslandState(IslandState.FULLSCREEN)
                                            } else {
                                                container.playerController.playMedia(item, queue)
                                            }
                                        },
                                        onEnqueueNext = { item ->
                                            container.playerController.enqueueNext(item)
                                            scope.launch { snackbarHostState.showSnackbar("${strings.enqueuedNextToast}: ${item.title}") }
                                        },
                                        onToggleFavorite = { mediaId ->
                                            scope.launch { container.mediaRepository.toggleFavorite(mediaId) }
                                        },
                                        onShuffleAll = { list ->
                                            if (list.isNotEmpty()) {
                                                val shuffled = list.shuffled()
                                                container.playerController.setShuffleEnabled(true)
                                                container.playerController.playMedia(shuffled.first(), shuffled)
                                            }
                                        },
                                        onRefresh = { triggerManualScan() },
                                        onPickScanFolder = { libraryFolderPicker.launch(null) },
                                        onOpenSettings = { showSettings = true },
                                        onAddToPlaylist = { pid, mid ->
                                            scope.launch {
                                                container.mediaRepository.addToPlaylist(pid, mid)
                                                snackbarHostState.showSnackbar(strings.addedToPlaylistToast)
                                            }
                                        },
                                        onEditMedia = { item -> editingItem = item },
                                        onDeleteMedia = { item -> deleteTarget = DeleteTarget.Single(item) },
                                        onDeleteFolder = { fName, fPath, items ->
                                            deleteTarget = DeleteTarget.Folder(fName, fPath, items)
                                        },
                                        onChangeLayout = { mode ->
                                            scope.launch { container.preferencesStore.setLibraryLayoutMode(mode) }
                                        },
                                        onChangeSort = { by, asc ->
                                            scope.launch { container.preferencesStore.setLibrarySort(by, asc) }
                                        },
                                        enabledPlugins = installedPlugins.filter { it.enabled },
                                        onOpenPluginManager = { showPluginManager = true },
                                        onSearchOnline = { q -> container.pluginRepository.searchAllEnabled(q) },
                                        onFetchTopLists = { container.pluginRepository.fetchTopListsFromEnabled() },
                                        onFetchTopListDetail = { chart -> container.pluginRepository.fetchTopListDetail(chart) },
                                        onPlayOnlineTrack = { track, _ ->
                                            try {
                                                val (mediaItem, onlineLyric) = container.pluginRepository.resolveOnlineTrack(track)
                                                if (onlineLyric != null && onlineLyric.rawLrc.isNotBlank()) {
                                                    container.database.lyricsCacheDao().upsert(
                                                        com.lumen.player.data.local.CachedLyricsEntity(
                                                            mediaId = mediaItem.id,
                                                            rawLrc = onlineLyric.rawLrc,
                                                            translatedLrc = onlineLyric.translation,
                                                            source = track.pluginName,
                                                            offsetMs = 0L,
                                                            updatedAt = System.currentTimeMillis()
                                                        )
                                                    )
                                                }
                                                container.playerController.playMedia(mediaItem, listOf(mediaItem))
                                            } catch (t: Throwable) {
                                                snackbarHostState.showSnackbar("在线播放失败：${t.message ?: "无法解析播放链接"}")
                                            }
                                        }
                                    )

                                    RootTab.VIDEO -> VideoLibraryScreen(
                                        videos = videoItems,
                                        currentMediaId = playbackState.currentItem?.id,
                                        isPlaying = playbackState.isPlaying,
                                        isScanning = isScanning,
                                        isListView = prefs.videoListView,
                                        topPadding = contentTopPad,
                                        bottomContentPadding = listBottomPadding,
                                        onToggleListView = {
                                            scope.launch { container.preferencesStore.setVideoListView(!prefs.videoListView) }
                                        },
                                        onPlayVideo = { video, list ->
                                            if (video.id == playbackState.currentItem?.id) {
                                                container.playerController.openVideoScreen()
                                                if (!playbackState.isPlaying) {
                                                    container.playerController.togglePlayPause()
                                                }
                                            } else {
                                                container.playerController.playMedia(video, list)
                                            }
                                        },
                                        onPlayVideoAsAudio = { video, list ->
                                            container.playerController.playMedia(video, list)
                                            container.playerController.switchVideoToBackgroundAudio()
                                        },
                                        onEditVideo = { video -> editingItem = video },
                                        onDeleteVideo = { video -> deleteTarget = DeleteTarget.Single(video) },
                                        onDeleteVideoFolder = { fName, fPath, items ->
                                            deleteTarget = DeleteTarget.Folder(fName, fPath, items)
                                        },
                                        onRefresh = { triggerManualScan() },
                                        onPickScanFolder = { libraryFolderPicker.launch(null) },
                                        onOpenSettings = { showSettings = true }
                                    )

                                    RootTab.PLAYLIST -> PlaylistScreen(
                                        allSongs = audioItems + videoItems,
                                        favoriteIds = favoriteIds,
                                        recentIds = recentIds,
                                        mostPlayedIds = mostPlayedIds,
                                        playCountMap = playCountMap,
                                        playlists = playlists,
                                        topPadding = contentTopPad,
                                        bottomContentPadding = listBottomPadding,
                                        onPlayMedia = { item, queue ->
                                            container.playerController.playMedia(item, queue)
                                        },
                                        onCreatePlaylist = { name ->
                                            scope.launch { container.mediaRepository.createPlaylist(name) }
                                        },
                                        onDeletePlaylist = { pid ->
                                            scope.launch { container.mediaRepository.deletePlaylist(pid) }
                                        },
                                        onRemoveFromPlaylist = { pid, mid ->
                                            scope.launch { container.mediaRepository.removeFromPlaylist(pid, mid) }
                                        }
                                    )

                                    RootTab.TOOLS -> AudioToolsScreen(
                                        videoItems = videoItems,
                                        audioItems = audioItems,
                                        topPadding = contentTopPad,
                                        bottomPadding = listBottomPadding,
                                        onPauseMainPlayback = {
                                            if (playbackState.isPlaying) {
                                                container.playerController.togglePlayPause()
                                            }
                                        },
                                        onRefreshLibrary = { triggerManualScan() },
                                        onShowMessage = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    )
                                }
                            }
                        }

                        // Docked 44dp single-line non-overlapping mini bar
                        AnimatedVisibility(
                            visible = showFloatingMiniBar,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            FloatingMiniNowPlayingBar(
                                state = playbackState,
                                onClickBar = {
                                    val cur = playbackState.currentItem ?: return@FloatingMiniNowPlayingBar
                                    if (cur.isVideo && !playbackState.isBackgroundVideoAudioMode) {
                                        container.playerController.openVideoScreen()
                                    } else {
                                        startInLyricsMode = false
                                        startWithQueueOpen = false
                                        container.playerController.setIslandState(IslandState.FULLSCREEN)
                                    }
                                },
                                onOpenVideoView = { container.playerController.openVideoScreen() },
                                onTogglePlayPause = { container.playerController.togglePlayPause() },
                                onNext = { container.playerController.seekToNext() },
                                onPrev = { container.playerController.seekToPrevious() }
                            )
                        }

                        // Compact 56dp 3-Tab Bottom Navigation Bar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(tokens.background)
                        ) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .height(56.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val tabs = listOf(
                                    Triple(RootTab.MUSIC, strings.tabMusic, Icons.Rounded.MusicNote),
                                    Triple(RootTab.VIDEO, strings.tabVideo, Icons.Rounded.Movie),
                                    Triple(RootTab.PLAYLIST, strings.tabPlaylist, Icons.AutoMirrored.Rounded.QueueMusic),
                                    Triple(RootTab.TOOLS, "工具", Icons.Rounded.ContentCut)
                                )
                                tabs.forEach { (tab, label, icon) ->
                                    val selected = tab == activeTab
                                    Column(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .bouncyClickable {
                                                activeTab = tab
                                                scope.launch { container.preferencesStore.setLastRootTab(tab.name) }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (selected) tokens.accent else Color.White.copy(alpha = 0.45f),
                                            modifier = Modifier.size(21.dp)
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = label,
                                            color = if (selected) tokens.accent else Color.White.copy(alpha = 0.45f),
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                // SETTINGS OVERLAY
                AnimatedVisibility(
                    visible = showSettings && !showAbout && !showNasSettings,
                    enter = slideInVertically { it / 6 } + fadeIn(),
                    exit = slideOutVertically { it / 6 } + fadeOut()
                ) {
                    SettingsScreen(
                        prefs = prefs,
                        cutoutSpec = cutoutSpec,
                        onBack = { showSettings = false },
                        onOpenAbout = { showAbout = true },
                        enabledPluginCount = installedPlugins.count { it.enabled },
                        onOpenPluginManager = { showPluginManager = true },
                        nasSummary = if (!nasConfig.enabled) {
                            "未启用"
                        } else if (nasStatus.error != null) {
                            "同步异常"
                        } else {
                            "音频 ${nasStatus.audioCount} 首 · 视频 ${nasStatus.videoCount} 部"
                        },
                        onOpenNas = { showNasSettings = true },
                        onSelectLanguage = { lang -> scope.launch { container.preferencesStore.setAppLanguage(lang) } },
                        onSelectTheme = { style -> scope.launch { container.preferencesStore.setThemeStyle(style) } },
                        onSelectTrackSwitchAnim = { anim -> scope.launch { container.preferencesStore.setTrackSwitchAnim(anim) } },
                        onTogglePlayerEffects = { en -> scope.launch { container.preferencesStore.setEnablePlayerEffects(en) } },
                        onSelectVinylRhythmStyle = { style -> scope.launch { container.preferencesStore.setVinylRhythmStyle(style) } },
                        onToggleMilestoneWhispers = { en -> scope.launch { container.preferencesStore.setEnableMilestoneWhispers(en) } },
                        onToggleLoveEasterEgg = { en -> scope.launch { container.preferencesStore.setEnableLoveEasterEgg(en) } },
                        onToggleHapticFeedback = { en -> scope.launch { container.preferencesStore.setEnableHapticFeedback(en) } },
                        onSelectCarUiMode = { mode -> scope.launch { container.preferencesStore.setCarUiMode(mode) } },
                        onSelectCarCockpitStyle = { style -> scope.launch { container.preferencesStore.setCarCockpitStyle(style) } },
                        onSelectCarColorPalette = { palette -> scope.launch { container.preferencesStore.setCarColorPalette(palette) } },
                        onToggleCarSteerChannelKeys = { en -> scope.launch { container.preferencesStore.setCarSteerChannelKeys(en) } },
                        onToggleHideStatusBar = { hide -> scope.launch { container.preferencesStore.setHideStatusBar(hide) } },
                        onToggleShowMiniBar = { show -> scope.launch { container.preferencesStore.setShowMiniPlayerBar(show) } },
                        onToggleUseVinylMode = { vinyl -> scope.launch { container.preferencesStore.setUseVinylMode(vinyl) } },
                        onSetMinDuration = { sec ->
                            scope.launch {
                                container.preferencesStore.setMinAudioDurationSec(sec)
                                container.mediaRepository.refreshLibrary()
                            }
                        },
                        onToggleAutoOnlineLyrics = { enabled ->
                            scope.launch { container.preferencesStore.setAutoOnlineLyrics(enabled) }
                        },
                        onToggleAutoOnlineArtwork = { enabled ->
                            scope.launch { container.preferencesStore.setAutoOnlineArtwork(enabled) }
                        },
                        onToggleShowTranslation = { show ->
                            scope.launch { container.preferencesStore.setShowTranslation(show) }
                        },
                        onAddSafFolder = { uri: Uri ->
                            scope.launch {
                                container.preferencesStore.addSafTreeUri(uri.toString())
                                container.mediaRepository.refreshLibrary()
                                snackbarHostState.showSnackbar(strings.addedSafFolderToast)
                            }
                        },
                        onRestoreHidden = {
                            scope.launch {
                                container.mediaRepository.restoreAllHiddenAndExcluded()
                                snackbarHostState.showSnackbar(strings.restoredHiddenToast)
                            }
                        },
                        onClearCaches = {
                            scope.launch {
                                container.lyricsRepository.clearOnlineCaches()
                                snackbarHostState.showSnackbar(strings.clearedCachesToast)
                            }
                        }
                    )
                }

                // PLUGIN MANAGER OVERLAY
                AnimatedVisibility(
                    visible = showPluginManager,
                    enter = slideInVertically { it / 6 } + fadeIn(),
                    exit = slideOutVertically { it / 6 } + fadeOut()
                ) {
                    PluginManagerScreen(
                        plugins = installedPlugins,
                        manifestUrl = prefs.pluginManifestUrl,
                        topSafePadding = cutoutSpec.safeTopDp,
                        onBack = { showPluginManager = false },
                        onSyncManifest = { url -> container.pluginRepository.syncFromServerManifest(url) },
                        onSaveManifestUrl = { url ->
                            scope.launch { container.preferencesStore.setPluginManifestUrl(url) }
                        },
                        onInstallFromUrl = { url -> container.pluginRepository.installFromUrl(url) },
                        onInstallFromLocalUri = { uri -> container.pluginRepository.installFromLocalUri(uri) },
                        onTogglePlugin = { id, en -> container.pluginRepository.setPluginEnabled(id, en) },
                        onMovePlugin = { id, delta -> container.pluginRepository.movePluginPriority(id, delta) },
                        onRemovePlugin = { id -> container.pluginRepository.removePlugin(id) },
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    )
                }

                // 家庭 NAS（WebDAV）配置
                AnimatedVisibility(
                    visible = showNasSettings,
                    enter = slideInVertically { it / 6 } + fadeIn(),
                    exit = slideOutVertically { it / 6 } + fadeOut()
                ) {
                    NasSettingsScreen(
                        cutoutSpec = cutoutSpec,
                        configStore = container.nasConfigStore,
                        nasMediaSource = container.nasMediaSource,
                        onBack = { showNasSettings = false },
                        onRefreshLibrary = { forceNas ->
                            container.mediaRepository.refreshLibrary(refreshNas = forceNas)
                            Unit
                        }
                    )
                }

                // ABOUT & GITHUB UPDATE OVERLAY
                AnimatedVisibility(
                    visible = showAbout,
                    enter = slideInVertically { it / 6 } + fadeIn(),
                    exit = slideOutVertically { it / 6 } + fadeOut()
                ) {
                    AboutScreen(
                        prefs = prefs,
                        updater = container.gitHubUpdater,
                        topSafePadding = cutoutSpec.safeTopDp,
                        onSaveCustomUpdateUrl = { url ->
                            scope.launch { container.preferencesStore.setCustomUpdateUrl(url) }
                        },
                        onBack = { showAbout = false }
                    )
                }

                // TOP DYNAMIC ISLAND (仅展开态显示，紧凑态胶囊已隐藏以保持首页全屏)
                if (isExpandedIsland && !playbackState.isVideoScreenVisible && !showSettings && !showAbout && !showNasSettings) {
                    DynamicTopIsland(
                        playbackState = playbackState,
                        isFavorite = playbackState.currentItem?.id in favoriteIds,
                        showMicroLyrics = false,
                        statusBarHidden = prefs.hideStatusBar,
                        onExpandCompactToCard = { container.playerController.setIslandState(IslandState.EXPANDED) },
                        onCollapseToCompact = { container.playerController.setIslandState(IslandState.COMPACT) },
                        onOpenFullscreen = {
                            startInLyricsMode = false
                            startWithQueueOpen = false
                            container.playerController.setIslandState(IslandState.FULLSCREEN)
                        },
                        onOpenLyricsFullscreen = {
                            startInLyricsMode = true
                            startWithQueueOpen = false
                            container.playerController.setIslandState(IslandState.FULLSCREEN)
                        },
                        onOpenVideoPlayer = { container.playerController.openVideoScreen() },
                        onOpenQueue = {
                            startInLyricsMode = false
                            startWithQueueOpen = true
                            container.playerController.setIslandState(IslandState.FULLSCREEN)
                        },
                        onTogglePlayPause = { container.playerController.togglePlayPause() },
                        onNext = { container.playerController.seekToNext() },
                        onPrev = { container.playerController.seekToPrevious() },
                        onSeekTo = { container.playerController.seekTo(it) },
                        onToggleFavorite = {
                            playbackState.currentItem?.id?.let { id ->
                                scope.launch { container.mediaRepository.toggleFavorite(id) }
                            }
                        }
                    )
                }

                // FULLSCREEN NOW PLAYING SHEET
                AnimatedVisibility(
                    visible = isFullscreenPlayerOpen && !playbackState.isVideoScreenVisible,
                    enter = slideInVertically(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    NowPlayingSheet(
                        state = playbackState,
                        isFavorite = playbackState.currentItem?.id in favoriteIds,
                        showTranslation = prefs.showLyricsTranslation,
                        lyricsFontScale = prefs.lyricsFontScale,
                        startInLyricsMode = startInLyricsMode,
                        startWithQueueOpen = startWithQueueOpen,
                        useVinylMode = prefs.useVinylMode,
                        trackSwitchAnim = prefs.trackSwitchAnim,
                        enableEffects = prefs.enablePlayerEffects,
                        rhythmStyle = prefs.vinylRhythmStyle,
                        onSelectRhythmStyle = { style -> scope.launch { container.preferencesStore.setVinylRhythmStyle(style) } },
                        enableWhispers = prefs.enableMilestoneWhispers,
                        enableLoveEgg = prefs.enableLoveEasterEgg,
                        enableHaptic = prefs.enableHapticFeedback,
                        announcedMilestones = prefs.announcedMilestones,
                        onMarkMilestoneAnnounced = { key ->
                            scope.launch { container.preferencesStore.markMilestoneAnnounced(key) }
                        },
                        playCount = playbackState.currentItem?.id?.let { playCountMap[it] } ?: 0,
                        topSafePadding = cutoutSpec.headerTotalTopDp,
                        onCollapse = {
                            startWithQueueOpen = false
                            container.playerController.setIslandState(IslandState.COMPACT)
                        },
                        onToggleVinylMode = {
                            scope.launch { container.preferencesStore.setUseVinylMode(!prefs.useVinylMode) }
                        },
                        onTogglePlayPause = { container.playerController.togglePlayPause() },
                        onResumePlaying = { container.playerController.resumePlaying() },
                        onNext = { container.playerController.seekToNext() },
                        onPrev = { container.playerController.seekToPrevious() },
                        onSeekTo = { container.playerController.seekTo(it) },
                        onToggleFavorite = {
                            playbackState.currentItem?.id?.let { id ->
                                scope.launch { container.mediaRepository.toggleFavorite(id) }
                            }
                        },
                        onToggleShuffle = {
                            container.playerController.setShuffleEnabled(!playbackState.shuffleEnabled)
                        },
                        onCycleRepeat = { container.playerController.cycleRepeatMode() },
                        onPlayQueueIndex = { idx -> container.playerController.playAtIndex(idx) },
                        onRemoveQueueItem = { idx -> container.playerController.removeQueueItem(idx) },
                        onMoveQueueItem = { from, to -> container.playerController.moveQueueItem(from, to) },
                        onUndoShuffle = { container.playerController.setShuffleEnabled(false) },
                        onSearchLyrics = { q -> container.playerController.searchLyricsCandidates(q) },
                        onApplyLyricCandidate = { cand -> container.playerController.applyLyricCandidate(cand) },
                        onShiftLyricsOffset = { delta -> container.playerController.shiftLyricsOffset(delta) },
                        onStartSleepTimer = { mins -> container.playerController.startSleepTimer(mins) },
                        onSelectEqPreset = { idx -> container.playerController.setEqualizerPreset(idx) },
                        onSwitchToVideo = { container.playerController.openVideoScreen() }
                    )
                }

                // VIDEO PLAYER SCREEN (FULLSCREEN & PIP)
                AnimatedVisibility(
                    visible = playbackState.isVideoScreenVisible,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    VideoPlayerScreen(
                        player = playerControllerInstance,
                        state = playbackState,
                        isInPipMode = isInPipMode,
                        isCarMode = isCarMode,
                        restoreHideStatusBar = prefs.hideStatusBar,
                        onBack = { container.playerController.switchVideoToBackgroundAudio() },
                        onSwitchToBackgroundAudio = { container.playerController.switchVideoToBackgroundAudio() },
                        onEnterPip = onEnterPip,
                        onTogglePlayPause = { container.playerController.togglePlayPause() },
                        onPrevVideo = { container.playerController.skipToPreviousItem() },
                        onNextVideo = { container.playerController.seekToNext() },
                        onSeekTo = { container.playerController.seekTo(it) },
                        onSetSpeed = { container.playerController.setPlaybackSpeed(it) },
                        onToggleShuffle = { container.playerController.setShuffleEnabled(!playbackState.shuffleEnabled) },
                        onCycleRepeat = { container.playerController.cycleRepeatMode() },
                        onSelectTrack = { type, opt -> container.playerController.selectTrackOption(type, opt) }
                    )
                }

                // EDIT / RENAME DIALOG
                editingItem?.let { targetItem ->
                    val (baseName, extWithDot) = remember(targetItem.id) {
                        container.mediaFileManager.extractBaseFileName(targetItem)
                    }
                    EditMediaDialog(
                        item = targetItem,
                        initialBaseFileName = baseName,
                        fileExtension = extWithDot,
                        onDismiss = { editingItem = null },
                        onSave = { newTitle, newArtist, newAlbum, newBaseFileName, renamePhysical ->
                            editingItem = null
                            scope.launch {
                                container.mediaRepository.saveMetadataOverride(
                                    mediaId = targetItem.id,
                                    title = newTitle,
                                    artist = newArtist,
                                    album = newAlbum
                                )
                                container.playerController.updateItemMetadata(
                                    mediaId = targetItem.id,
                                    title = newTitle,
                                    artist = newArtist,
                                    album = newAlbum
                                )

                                if (renamePhysical) {
                                    when (
                                        val res = container.mediaFileManager.renameMediaFile(
                                            item = targetItem,
                                            newBaseName = newBaseFileName,
                                            newTitle = newTitle,
                                            newArtist = newArtist,
                                            newAlbum = newAlbum
                                        )
                                    ) {
                                        is FileOpResult.Success -> {
                                            container.mediaRepository.refreshLibrary()
                                            snackbarHostState.showSnackbar(strings.metadataAndFileRenamedToast)
                                        }
                                        is FileOpResult.NeedsUserConsent -> {
                                            pendingFileOpAction = {
                                                val post = res.onApproved()
                                                if (post is FileOpResult.Success) {
                                                    container.mediaRepository.refreshLibrary()
                                                    snackbarHostState.showSnackbar(strings.metadataAndFileRenamedToast)
                                                } else if (post is FileOpResult.Error) {
                                                    snackbarHostState.showSnackbar(post.message)
                                                }
                                            }
                                            consentLauncher.launch(IntentSenderRequest.Builder(res.intentSender).build())
                                        }
                                        is FileOpResult.Error -> {
                                            snackbarHostState.showSnackbar(res.message)
                                        }
                                    }
                                } else {
                                    snackbarHostState.showSnackbar(strings.metadataSavedToast)
                                }
                            }
                        }
                    )
                }

                // DELETE FILE / FOLDER CHOICE DIALOG
                deleteTarget?.let { target ->
                    DeleteMediaChoiceDialog(
                        target = target,
                        onDismiss = { deleteTarget = null },
                        onDeleteFromListOnly = {
                            deleteTarget = null
                            scope.launch {
                                when (target) {
                                    is DeleteTarget.Single -> {
                                        container.mediaRepository.hideItemsFromLibrary(listOf(target.item.id))
                                        container.playerController.onMediaRemoved(setOf(target.item.id))
                                    }
                                    is DeleteTarget.Folder -> {
                                        container.mediaRepository.hideFolderFromLibrary(target.folderPath)
                                        container.playerController.onMediaRemoved(target.items.map { it.id }.toSet())
                                    }
                                }
                                snackbarHostState.showSnackbar(strings.removedFromListToast)
                            }
                        },
                        onDeleteFromDisk = {
                            deleteTarget = null
                            val itemsToDelete = when (target) {
                                is DeleteTarget.Single -> listOf(target.item)
                                is DeleteTarget.Folder -> target.items
                            }
                            val folderPath = (target as? DeleteTarget.Folder)?.folderPath
                            val idList = itemsToDelete.map { it.id }

                            scope.launch {
                                suspend fun finalizeCleanup() {
                                    container.playerController.onMediaRemoved(idList.toSet())
                                    container.mediaRepository.cleanupDeletedRecords(idList)
                                    snackbarHostState.showSnackbar(strings.deletedFromDiskToast)
                                }

                                when (val res = container.mediaFileManager.deleteMediaFiles(itemsToDelete, folderPath)) {
                                    is FileOpResult.Success -> finalizeCleanup()
                                    is FileOpResult.NeedsUserConsent -> {
                                        pendingFileOpAction = {
                                            val post = res.onApproved()
                                            if (post is FileOpResult.Success) {
                                                finalizeCleanup()
                                            } else if (post is FileOpResult.Error) {
                                                snackbarHostState.showSnackbar(post.message)
                                            }
                                        }
                                        consentLauncher.launch(IntentSenderRequest.Builder(res.intentSender).build())
                                    }
                                    is FileOpResult.Error -> {
                                        snackbarHostState.showSnackbar(res.message)
                                    }
                                }
                            }
                        }
                    )
                }

                // STARTUP UPDATE PROMPT (respects user-skipped version)
                startupUpdatePrompt?.let { update ->
                    AlertDialog(
                        onDismissRequest = {
                            if (!isStartupUpdating) startupUpdatePrompt = null
                        },
                        containerColor = Color(0xFF161922),
                        titleContentColor = Color.White,
                        textContentColor = Color.White.copy(alpha = 0.85f),
                        title = {
                            Text(
                                text = "${strings.newVersionFound} ${update.latestVersion}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column {
                                Text(
                                    text = strings.currentVersionLabel(BuildConfig.VERSION_NAME),
                                    color = Color.White.copy(alpha = 0.56f),
                                    fontSize = 12.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = update.releaseNotes,
                                    color = Color.White.copy(alpha = 0.82f),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                                if (isStartupUpdating) {
                                    Spacer(Modifier.height(12.dp))
                                    LinearProgressIndicator(
                                        progress = { startupDownloadProgress },
                                        color = LocalLumenTokens.current.accent,
                                        trackColor = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "${strings.downloadingApk} ${(startupDownloadProgress * 100).toInt()}%",
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 12.sp
                                    )
                                }
                                startupUpdateHint?.let { hint ->
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = hint,
                                        color = LocalLumenTokens.current.accent,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            val tokens = LocalLumenTokens.current
                            when {
                                isStartupUpdating -> Unit
                                startupDownloadedApk != null -> {
                                    Button(
                                        onClick = {
                                            val started = container.gitHubUpdater.installApk(startupDownloadedApk!!)
                                            if (!started) startupUpdateHint = strings.unknownAppInstallHint
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                        shape = CircleShape
                                    ) {
                                        Text(strings.installApkNow, color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                update.apkDownloadUrl != null -> {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                isStartupUpdating = true
                                                startupDownloadProgress = 0f
                                                startupUpdateHint = null
                                                val apk = container.gitHubUpdater.downloadApk(update.apkDownloadUrl) { p ->
                                                    startupDownloadProgress = p
                                                }
                                                isStartupUpdating = false
                                                startupDownloadedApk = apk
                                                if (apk != null) {
                                                    val started = container.gitHubUpdater.installApk(apk)
                                                    if (!started) startupUpdateHint = strings.unknownAppInstallHint
                                                } else {
                                                    startupUpdateHint = strings.downloadFailedHint
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                        shape = CircleShape
                                    ) {
                                        Text(strings.updateNowBtn, color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = { runCatching { uriHandler.openUri(update.htmlUrl) } },
                                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                        shape = CircleShape
                                    ) {
                                        Text(strings.openReleaseBtn, color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        },
                        dismissButton = {
                            if (!isStartupUpdating) {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            container.preferencesStore.setSkippedUpdateVersion(update.latestVersion)
                                            startupUpdatePrompt = null
                                        }
                                    }
                                ) {
                                    Text(strings.skipVersionBtn, color = Color.White.copy(alpha = 0.72f))
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
