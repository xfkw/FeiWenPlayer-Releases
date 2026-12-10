package com.lumen.player.player

import android.content.ComponentName
import com.lumen.player.ui.i18n.t
import android.content.Context
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.lumen.player.data.local.MediaScanner
import com.lumen.player.data.local.PreferencesStore
import com.lumen.player.data.repository.LyricsRepository
import com.lumen.player.data.repository.MediaRepository
import com.lumen.player.domain.model.FluidPalette
import com.lumen.player.domain.model.IslandState
import com.lumen.player.domain.model.LyricCandidate
import com.lumen.player.domain.model.LyricsDocument
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.domain.model.OnlineTrackInfo
import com.lumen.player.domain.model.RepeatMode
import com.lumen.player.domain.parser.ColorExtractor
import com.lumen.player.domain.parser.LrcParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean
)

@Immutable
data class PlaybackUiState(
    val currentItem: MediaItemModel? = null,
    val queue: List<MediaItemModel> = emptyList(),
    val originalQueueBackup: List<MediaItemModel> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val shuffleEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val islandState: IslandState = IslandState.HIDDEN,
    val isVideoScreenVisible: Boolean = false,
    val isBackgroundVideoAudioMode: Boolean = false,
    val fluidPalette: FluidPalette = FluidPalette.Default,
    val lyricsDoc: LyricsDocument? = null,
    val activeLyricIndex: Int = -1,
    val isLoadingLyrics: Boolean = false,
    val onlineTrackInfo: OnlineTrackInfo? = null,
    val lyricCandidates: List<LyricCandidate> = emptyList(),
    val isSearchingLyrics: Boolean = false,
    val sleepTimerRemainingSec: Int = 0,
    val equalizerPresetIndex: Int = 0,
    val equalizerPresets: List<String> = listOf(t("关闭"), t("Hi-Fi 清晰"), t("人声增强"), t("重低音"), t("流行"), t("古典")),
    val audioTrackOptions: List<TrackOption> = emptyList(),
    val subtitleTrackOptions: List<TrackOption> = emptyList(),
    val lastError: String? = null
)

class PlayerController(
    private val context: Context,
    private val mediaScanner: MediaScanner,
    private val mediaRepository: MediaRepository,
    private val lyricsRepository: LyricsRepository,
    private val colorExtractor: ColorExtractor,
    private val preferencesStore: PreferencesStore
) : PlaybackEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val _controllerFlow = MutableStateFlow<MediaController?>(null)
    val playerFlow: StateFlow<MediaController?> = _controllerFlow.asStateFlow()

    private var controller: MediaController? = null
    private var pendingPlay: Pair<MediaItemModel, List<MediaItemModel>>? = null
    private var trackEnhancementJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var equalizer: Equalizer? = null
    private var hasAttemptedRestore = false
    private var lastPositionPersistAtMs = 0L

    init {
        connectController()
        startProgressTicker()
        observeAudioSessionForEq()
    }

    private fun connectController() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                runCatching {
                    val mc = future.get()
                    controller = mc
                    _controllerFlow.value = mc
                    attachListener(mc)
                    scope.launch {
                        val saved = preferencesStore.preferences.first()
                        mc.repeatMode = when (saved.repeatMode) {
                            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
                            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                        }
                        mc.shuffleModeEnabled = saved.shuffleEnabled
                        mc.setPlaybackSpeed(saved.playbackSpeed.coerceIn(0.5f, 3.0f))
                        _uiState.update {
                            it.copy(
                                repeatMode = saved.repeatMode,
                                shuffleEnabled = saved.shuffleEnabled,
                                playbackSpeed = saved.playbackSpeed.coerceIn(0.5f, 3.0f),
                                equalizerPresetIndex = saved.equalizerPresetIndex
                            )
                        }
                    }
                    pendingPlay?.let { (pItem, pQueue) ->
                        pendingPlay = null
                        playMedia(pItem, pQueue)
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun attachListener(mc: MediaController) {
        mc.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
                syncGlobalIslandBridge()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = mc.currentMediaItemIndex
                val matched = _uiState.value.queue.getOrNull(idx)
                val duration = mc.duration.takeIf { it > 0 } ?: matched?.durationMs ?: 0L
                _uiState.update {
                    it.copy(
                        currentIndex = idx,
                        currentItem = matched,
                        positionMs = 0L,
                        durationMs = duration,
                        activeLyricIndex = -1
                    )
                }
                if (matched != null) {
                    onActiveTrackChanged(matched)
                    val queueIds = _uiState.value.queue.map { it.id }
                    scope.launch {
                        preferencesStore.savePlaybackState(matched.id, matched.isVideo, queueIds, 0L)
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = mc.duration
                if (dur > 0) {
                    _uiState.update { it.copy(durationMs = dur) }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                parseTracks(tracks)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                _uiState.update {
                    it.copy(lastError = t("无法解码此文件格式 (%s)", error.errorCodeName))
                }
            }
        })
    }

    private fun startProgressTicker() {
        scope.launch {
            while (true) {
                val mc = controller
                if (mc != null && _uiState.value.currentItem != null) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
                    val doc = _uiState.value.lyricsDoc
                    val lineIdx = if (doc != null) LrcParser.findActiveLineIndex(doc, pos) else -1
                    _uiState.update { state ->
                        if (state.positionMs == pos && state.durationMs == dur && state.activeLyricIndex == lineIdx) {
                            state
                        } else {
                            state.copy(positionMs = pos, durationMs = dur, activeLyricIndex = lineIdx)
                        }
                    }
                    syncGlobalIslandBridge()
                    if (_uiState.value.isPlaying) {
                        val now = System.currentTimeMillis()
                        if (now - lastPositionPersistAtMs >= 4000L) {
                            lastPositionPersistAtMs = now
                            scope.launch { preferencesStore.savePlaybackPosition(pos) }
                        }
                    }
                }
                delay(if (_uiState.value.isPlaying) 200L else 600L)
            }
        }
    }

    private fun observeAudioSessionForEq() {
        scope.launch {
            PlaybackSessionBridge.audioSessionId.collect { sessionId ->
                if (sessionId > 0) {
                    applyEqualizerPreset(_uiState.value.equalizerPresetIndex, sessionId)
                }
            }
        }
    }

    fun restoreLastPlaybackIfNeeded(allMedia: List<MediaItemModel>) {
        if (hasAttemptedRestore || _uiState.value.currentItem != null || allMedia.isEmpty()) return
        hasAttemptedRestore = true
        scope.launch {
            val saved = preferencesStore.preferences.first()
            if (saved.lastMediaId.isBlank()) return@launch
            val byId = allMedia.associateBy { it.id }
            val lastItem = byId[saved.lastMediaId] ?: return@launch
            val restoredQueue = saved.lastQueueIds.mapNotNull { byId[it] }
                .ifEmpty { listOf(lastItem) }
            val startIdx = restoredQueue.indexOfFirst { it.id == lastItem.id }.coerceAtLeast(0)
            val targetPos = saved.lastPositionMs.coerceIn(0L, (lastItem.durationMs - 1000L).coerceAtLeast(0L))

            val mc = controller ?: return@launch
            if (mc.mediaItemCount > 0 || _uiState.value.currentItem != null) return@launch

            mc.setMediaItems(restoredQueue.map { toMedia3Item(it) }, startIdx, targetPos)
            mc.prepare()
            mc.pause()

            _uiState.update {
                it.copy(
                    queue = restoredQueue,
                    currentIndex = startIdx,
                    currentItem = restoredQueue[startIdx],
                    positionMs = targetPos,
                    durationMs = restoredQueue[startIdx].durationMs,
                    isPlaying = false,
                    isVideoScreenVisible = false,
                    islandState = if (it.islandState == IslandState.HIDDEN) IslandState.COMPACT else it.islandState
                )
            }
            onActiveTrackChanged(restoredQueue[startIdx])
        }
    }

    override fun playMedia(item: MediaItemModel, queue: List<MediaItemModel>) {
        val mc = controller
        if (mc == null) {
            pendingPlay = item to queue
            return
        }
        // If user taps the exact restored paused video/item, resume from its saved breakpoint
        val current = _uiState.value.currentItem
        if (current != null && current.id == item.id && !mc.isPlaying && mc.mediaItemCount > 0 && item.isVideo && _uiState.value.positionMs > 1500L) {
            mc.play()
            openVideoScreen()
            return
        }
        val effectiveQueue = if (queue.isEmpty()) listOf(item) else queue
        val startIdx = effectiveQueue.indexOfFirst { it.id == item.id }.coerceAtLeast(0)

        val mediaItems = effectiveQueue.map { toMedia3Item(it) }
        mc.setMediaItems(mediaItems, startIdx, 0L)
        mc.prepare()
        mc.play()

        _uiState.update {
            it.copy(
                queue = effectiveQueue,
                currentIndex = startIdx,
                currentItem = effectiveQueue[startIdx],
                durationMs = effectiveQueue[startIdx].durationMs,
                isVideoScreenVisible = item.isVideo,
                isBackgroundVideoAudioMode = false,
                islandState = if (item.isVideo) IslandState.COMPACT else {
                    if (it.islandState == IslandState.HIDDEN) IslandState.COMPACT else it.islandState
                },
                lastError = null
            )
        }
        val active = effectiveQueue[startIdx]
        onActiveTrackChanged(active)
        scope.launch {
            preferencesStore.savePlaybackState(
                mediaId = active.id,
                isVideo = active.isVideo,
                queueIds = effectiveQueue.map { it.id },
                positionMs = 0L
            )
        }
    }

    private fun toMedia3Item(item: MediaItemModel): MediaItem {
        val extras = Bundle().apply {
            putString("lumen_id", item.id)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(item.title)
            .setArtist(item.artist)
            .setAlbumTitle(item.album)
            .setArtworkUri(item.artworkUri?.let { Uri.parse(it) })
            .setExtras(extras)
            .build()

        // 远端媒体没有本地文件路径，sidecar 字幕查找不适用
        val subtitleConfigs = if (item.isVideo && !item.isRemote) {
            mediaScanner.findSidecarSubtitles(item).map { (name, subUri) ->
                val mime = when {
                    name.endsWith(".vtt", true) -> androidx.media3.common.MimeTypes.TEXT_VTT
                    name.endsWith(".ass", true) -> androidx.media3.common.MimeTypes.TEXT_SSA
                    else -> androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
                }
                MediaItem.SubtitleConfiguration.Builder(subUri)
                    .setMimeType(mime)
                    .setLanguage("zh")
                    .setLabel(name)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
            }
        } else emptyList()

        return MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(Uri.parse(item.uri))
            .setMediaMetadata(metadata)
            .setSubtitleConfigurations(subtitleConfigs)
            .build()
    }

    private fun onActiveTrackChanged(item: MediaItemModel) {
        trackEnhancementJob?.cancel()
        trackEnhancementJob = scope.launch {
            mediaRepository.recordPlay(item.id)

            val prefs = preferencesStore.preferences.first()

            // Extract dynamic fluid palette immediately from local artwork and detect if local art actually decodes
            val (_, hasLocalArt) = colorExtractor.extractWithStatus(item.artworkUri, item.artworkUri).also { (pal, _) ->
                _uiState.update { it.copy(fluidPalette = pal) }
            }

            // Fetch online track info & high-res artwork if missing or unreadable
            launch {
                val info = lyricsRepository.fetchAndCacheTrackInfo(item, prefs.autoFetchOnlineArtwork)
                if (info != null) {
                    val onlineUrl = info.artworkUrl?.takeIf { it.isNotBlank() }
                    val shouldUseOnlineArt = (!hasLocalArt || item.artworkUri == null) && onlineUrl != null
                    _uiState.update { state ->
                        val updatedItem = if (state.currentItem?.id == item.id && shouldUseOnlineArt) {
                            state.currentItem.copy(
                                artworkUri = onlineUrl,
                                album = if (state.currentItem.album == t("未知专辑") && !info.albumName.isNullOrBlank()) {
                                    info.albumName
                                } else {
                                    state.currentItem.album
                                }
                            )
                        } else {
                            state.currentItem
                        }
                        state.copy(onlineTrackInfo = info, currentItem = updatedItem)
                    }
                    val paletteUrl = if (!hasLocalArt || item.artworkUri == null) onlineUrl else null
                    if (paletteUrl != null) {
                        val updatedPalette = colorExtractor.extract(paletteUrl, paletteUrl)
                        _uiState.update { it.copy(fluidPalette = updatedPalette) }
                    }
                } else {
                    _uiState.update { it.copy(onlineTrackInfo = null) }
                }
            }

            // Load lyrics through L0 -> L1 -> L2 pipeline
            _uiState.update { it.copy(isLoadingLyrics = true, lyricsDoc = null) }
            val doc = lyricsRepository.loadLyricsForTrack(item, prefs.autoFetchOnlineLyrics)
            _uiState.update {
                it.copy(
                    lyricsDoc = doc,
                    isLoadingLyrics = false,
                    activeLyricIndex = LrcParser.findActiveLineIndex(doc, it.positionMs)
                )
            }
            syncGlobalIslandBridge()
        }
    }

    override fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) {
            mc.pause()
            val pos = mc.currentPosition.coerceAtLeast(0L)
            scope.launch { preferencesStore.savePlaybackPosition(pos) }
        } else {
            mc.play()
        }
    }

    override fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        mc.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
        scope.launch { preferencesStore.savePlaybackPosition(clamped) }
    }

    override fun seekToNext() {
        val mc = controller ?: return
        if (mc.hasNextMediaItem()) {
            mc.seekToNextMediaItem()
        } else if (mc.mediaItemCount > 0) {
            mc.seekTo(0, 0L)
        }
    }

    override fun seekToPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 4000L) {
            mc.seekTo(0L)
        } else if (mc.hasPreviousMediaItem()) {
            mc.seekToPreviousMediaItem()
        } else if (mc.mediaItemCount > 0) {
            mc.seekTo(mc.mediaItemCount - 1, 0L)
        }
    }

    fun skipToPreviousItem() {
        val mc = controller ?: return
        if (mc.hasPreviousMediaItem()) {
            mc.seekToPreviousMediaItem()
        } else if (mc.mediaItemCount > 0) {
            mc.seekTo(mc.mediaItemCount - 1, 0L)
        }
    }

    override fun playAtIndex(index: Int) {
        val mc = controller ?: return
        if (index in 0 until mc.mediaItemCount) {
            mc.seekTo(index, 0L)
            mc.play()
        }
    }

    fun enqueueNext(item: MediaItemModel) {
        val mc = controller
        val currentQueue = _uiState.value.queue
        if (mc == null || currentQueue.isEmpty()) {
            playMedia(item, listOf(item))
            return
        }
        val insertIndex = (_uiState.value.currentIndex + 1).coerceIn(0, currentQueue.size)
        val newQueue = currentQueue.toMutableList().apply { add(insertIndex, item) }
        mc.addMediaItem(insertIndex, toMedia3Item(item))
        _uiState.update { it.copy(queue = newQueue) }
    }

    override fun setRepeatMode(mode: RepeatMode) {
        val mc = controller ?: return
        mc.repeatMode = when (mode) {
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        }
        _uiState.update { it.copy(repeatMode = mode) }
        scope.launch { preferencesStore.setRepeatModePref(mode) }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
            RepeatMode.OFF -> RepeatMode.ALL
        }
        setRepeatMode(next)
    }

    fun resumePlaying() {
        val mc = controller ?: return
        if (!mc.isPlaying) mc.play()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val mc = controller ?: return
        val q = _uiState.value.queue.toMutableList()
        if (fromIndex !in q.indices || toIndex !in q.indices || fromIndex == toIndex) return
        val moved = q.removeAt(fromIndex)
        q.add(toIndex, moved)
        mc.moveMediaItem(fromIndex, toIndex)
        val newCurIdx = mc.currentMediaItemIndex
        _uiState.update { it.copy(queue = q, currentIndex = newCurIdx) }
    }

    fun removeQueueItem(index: Int) {
        val mc = controller ?: return
        val q = _uiState.value.queue.toMutableList()
        if (index !in q.indices || q.size <= 1) return
        val removingCurrent = index == _uiState.value.currentIndex
        if (removingCurrent) {
            val nextIdx = if (index + 1 < q.size) index + 1 else 0
            mc.seekTo(nextIdx, 0L)
        }
        q.removeAt(index)
        mc.removeMediaItem(index)
        val newCurIdx = mc.currentMediaItemIndex.coerceIn(0, q.lastIndex.coerceAtLeast(0))
        _uiState.update {
            it.copy(
                queue = q,
                currentIndex = newCurIdx,
                currentItem = q.getOrNull(newCurIdx)
            )
        }
    }

    override fun setShuffleEnabled(enabled: Boolean) {
        val mc = controller ?: return
        val currentQueue = _uiState.value.queue
        val currentItem = _uiState.value.currentItem
        if (enabled && currentQueue.size > 1) {
            val backup = _uiState.value.originalQueueBackup.ifEmpty { currentQueue }
            val others = currentQueue.filter { it.id != currentItem?.id }.shuffled()
            val shuffledQueue = if (currentItem != null) listOf(currentItem) + others else currentQueue.shuffled()
            val pos = mc.currentPosition.coerceAtLeast(0L)
            val wasPlaying = mc.isPlaying
            mc.shuffleModeEnabled = false // We manage true visible shuffled order directly
            mc.setMediaItems(shuffledQueue.map { toMedia3Item(it) }, 0, pos)
            mc.prepare()
            if (wasPlaying) mc.play()
            _uiState.update {
                it.copy(
                    shuffleEnabled = true,
                    originalQueueBackup = backup,
                    queue = shuffledQueue,
                    currentIndex = 0
                )
            }
        } else if (!enabled && _uiState.value.originalQueueBackup.isNotEmpty()) {
            val restored = _uiState.value.originalQueueBackup
            val newIdx = restored.indexOfFirst { it.id == currentItem?.id }.coerceAtLeast(0)
            val pos = mc.currentPosition.coerceAtLeast(0L)
            val wasPlaying = mc.isPlaying
            mc.shuffleModeEnabled = false
            mc.setMediaItems(restored.map { toMedia3Item(it) }, newIdx, pos)
            mc.prepare()
            if (wasPlaying) mc.play()
            _uiState.update {
                it.copy(
                    shuffleEnabled = false,
                    originalQueueBackup = emptyList(),
                    queue = restored,
                    currentIndex = newIdx
                )
            }
        } else {
            mc.shuffleModeEnabled = enabled
            _uiState.update { it.copy(shuffleEnabled = enabled) }
        }
        scope.launch { preferencesStore.setShuffleEnabledPref(enabled) }
    }

    override fun setPlaybackSpeed(speed: Float) {
        val mc = controller ?: return
        mc.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
        scope.launch { preferencesStore.setPlaybackSpeedPref(speed) }
    }

    fun setIslandState(state: IslandState) {
        _uiState.update { it.copy(islandState = state) }
    }

    fun openVideoScreen() {
        _uiState.update {
            it.copy(
                isVideoScreenVisible = true,
                isBackgroundVideoAudioMode = false,
                islandState = IslandState.COMPACT
            )
        }
    }

    /**
     * 将正在播放的视频收起为「后台纯音频模式」，无缝接入顶部灵动胶囊与歌词视图
     */
    fun switchVideoToBackgroundAudio() {
        _uiState.update {
            it.copy(
                isVideoScreenVisible = false,
                isBackgroundVideoAudioMode = true,
                islandState = IslandState.COMPACT
            )
        }
    }

    fun closeVideoScreen() {
        _uiState.update { it.copy(isVideoScreenVisible = false) }
    }

    fun searchLyricsCandidates(query: String) {
        val item = _uiState.value.currentItem ?: return
        scope.launch {
            _uiState.update { it.copy(isSearchingLyrics = true) }
            val results = lyricsRepository.searchCandidates(query, item.durationMs)
            _uiState.update { it.copy(lyricCandidates = results, isSearchingLyrics = false) }
        }
    }

    fun applyLyricCandidate(candidate: LyricCandidate) {
        val item = _uiState.value.currentItem ?: return
        scope.launch {
            val doc = lyricsRepository.applyCandidate(item.id, candidate)
            _uiState.update {
                it.copy(
                    lyricsDoc = doc,
                    activeLyricIndex = LrcParser.findActiveLineIndex(doc, it.positionMs)
                )
            }
        }
    }

    fun shiftLyricsOffset(deltaMs: Long) {
        val item = _uiState.value.currentItem ?: return
        val doc = _uiState.value.lyricsDoc ?: return
        scope.launch {
            val updated = lyricsRepository.updateLyricsOffset(item.id, doc, doc.offsetMs + deltaMs)
            _uiState.update {
                it.copy(
                    lyricsDoc = updated,
                    activeLyricIndex = LrcParser.findActiveLineIndex(updated, it.positionMs)
                )
            }
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        sleepTimerJob = scope.launch {
            var remaining = minutes * 60
            while (remaining > 0) {
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
                delay(1000L)
                remaining -= 1
            }
            _uiState.update { it.copy(sleepTimerRemainingSec = 0) }
            controller?.pause()
        }
    }

    fun setEqualizerPreset(index: Int) {
        _uiState.update { it.copy(equalizerPresetIndex = index) }
        scope.launch { preferencesStore.setEqualizerPresetPref(index) }
        val sessionId = PlaybackSessionBridge.audioSessionId.value
        if (sessionId > 0) {
            applyEqualizerPreset(index, sessionId)
        }
    }

    private fun applyEqualizerPreset(index: Int, sessionId: Int) {
        runCatching {
            equalizer?.release()
            if (index == 0) {
                equalizer = null
                return
            }
            val eq = Equalizer(0, sessionId).apply { enabled = true }
            val numBands = eq.numberOfBands.toInt()
            val minLevel = eq.bandLevelRange[0].toInt()
            val maxLevel = eq.bandLevelRange[1].toInt()
            val span = (maxLevel - minLevel) / 2
            // 预设曲线: 1=Hi-Fi清晰, 2=人声增强, 3=重低音, 4=流行, 5=古典
            val gains = when (index) {
                1 -> listOf(0.2f, 0.0f, 0.1f, 0.25f, 0.35f)
                2 -> listOf(-0.15f, 0.1f, 0.4f, 0.3f, 0.05f)
                3 -> listOf(0.55f, 0.35f, 0.0f, -0.05f, 0.1f)
                4 -> listOf(0.25f, 0.1f, 0.2f, 0.25f, 0.2f)
                else -> listOf(0.2f, 0.15f, -0.1f, 0.2f, 0.3f)
            }
            for (band in 0 until numBands) {
                val ratio = gains.getOrElse(band) { 0f }
                val level = (ratio * span).toInt().coerceIn(minLevel, maxLevel).toShort()
                eq.setBandLevel(band.toShort(), level)
            }
            equalizer = eq
        }
    }

    private fun parseTracks(tracks: Tracks) {
        val audioOpts = mutableListOf<TrackOption>()
        val subOpts = mutableListOf<TrackOption>()
        tracks.groups.forEachIndexed { gIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (tIdx in 0 until group.length) {
                        val fmt = group.getTrackFormat(tIdx)
                        val lang = fmt.language ?: t("音轨 %s", audioOpts.size + 1)
                        val label = fmt.label ?: lang
                        audioOpts += TrackOption(gIdx, tIdx, label, group.isTrackSelected(tIdx))
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (tIdx in 0 until group.length) {
                        val fmt = group.getTrackFormat(tIdx)
                        val label = fmt.label ?: fmt.language ?: t("字幕 %s", subOpts.size + 1)
                        subOpts += TrackOption(gIdx, tIdx, label, group.isTrackSelected(tIdx))
                    }
                }
            }
        }
        _uiState.update { it.copy(audioTrackOptions = audioOpts, subtitleTrackOptions = subOpts) }
    }

    fun selectTrackOption(trackType: Int, option: TrackOption?) {
        val mc = controller ?: return
        val paramsBuilder = mc.trackSelectionParameters.buildUpon()
        if (option == null) {
            paramsBuilder.setTrackTypeDisabled(trackType, true)
        } else {
            paramsBuilder.setTrackTypeDisabled(trackType, false)
            val group = mc.currentTracks.groups.getOrNull(option.groupIndex)?.mediaTrackGroup ?: return
            paramsBuilder.setOverrideForType(TrackSelectionOverride(group, option.trackIndex))
        }
        mc.trackSelectionParameters = paramsBuilder.build()
    }

    fun clearError() {
        _uiState.update { it.copy(lastError = null) }
    }

    fun updateItemMetadata(mediaId: String, title: String, artist: String, album: String) {
        _uiState.update { state ->
            val updatedQueue = state.queue.map { q ->
                if (q.id == mediaId) {
                    q.copy(
                        title = title.ifBlank { q.title },
                        artist = artist.ifBlank { q.artist },
                        album = album.ifBlank { q.album }
                    )
                } else {
                    q
                }
            }
            val updatedCur = state.currentItem?.let { cur ->
                if (cur.id == mediaId) {
                    cur.copy(
                        title = title.ifBlank { cur.title },
                        artist = artist.ifBlank { cur.artist },
                        album = album.ifBlank { cur.album }
                    )
                } else {
                    cur
                }
            }
            state.copy(currentItem = updatedCur, queue = updatedQueue)
        }
        syncGlobalIslandBridge()
    }

    fun onMediaRemoved(removedIds: Set<String>) {
        if (removedIds.isEmpty()) return
        val current = _uiState.value.currentItem
        val remainingQueue = _uiState.value.queue.filterNot { it.id in removedIds }
        if (current != null && current.id in removedIds) {
            controller?.stop()
            controller?.clearMediaItems()
            _uiState.update {
                it.copy(
                    currentItem = null,
                    queue = remainingQueue,
                    currentIndex = -1,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    islandState = IslandState.HIDDEN,
                    isVideoScreenVisible = false,
                    isBackgroundVideoAudioMode = false,
                    lyricsDoc = null
                )
            }
            syncGlobalIslandBridge()
        } else if (remainingQueue.size != _uiState.value.queue.size) {
            val newIdx = remainingQueue.indexOfFirst { it.id == current?.id }
            _uiState.update { it.copy(queue = remainingQueue, currentIndex = newIdx) }
        }
    }

    private fun syncGlobalIslandBridge() {
        val s = _uiState.value
        val activeLine = s.lyricsDoc?.lines?.getOrNull(s.activeLyricIndex)?.text
        GlobalIslandBridge.update(
            GlobalIslandSnapshot(
                title = s.currentItem?.title,
                artist = s.currentItem?.artist,
                artworkUri = s.currentItem?.artworkUri,
                isPlaying = s.isPlaying,
                isVideo = s.currentItem?.isVideo == true,
                activeLyric = activeLine
            )
        )
    }

    fun release() {
        equalizer?.release()
        controller?.release()
    }
}
