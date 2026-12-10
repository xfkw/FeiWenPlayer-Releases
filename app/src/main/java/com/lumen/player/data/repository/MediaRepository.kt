package com.lumen.player.data.repository

import com.lumen.player.data.local.CustomMediaOverrideEntity
import com.lumen.player.data.local.FavoriteDao
import com.lumen.player.data.local.FavoriteEntity
import com.lumen.player.data.local.LyricsCacheDao
import com.lumen.player.data.local.MediaOverrideDao
import com.lumen.player.data.local.MediaScanner
import com.lumen.player.data.local.MetadataCacheDao
import com.lumen.player.data.local.PlayHistoryDao
import com.lumen.player.data.local.PlayHistoryEntity
import com.lumen.player.data.local.PlaylistDao
import com.lumen.player.data.local.PlaylistEntity
import com.lumen.player.data.local.PlaylistItemEntity
import com.lumen.player.data.local.PreferencesStore
import com.lumen.player.data.nas.NasMediaSource
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.domain.model.PlaylistModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class MediaRepository(
    private val scanner: MediaScanner,
    private val favoriteDao: FavoriteDao,
    private val playlistDao: PlaylistDao,
    private val lyricsCacheDao: LyricsCacheDao,
    private val metadataCacheDao: MetadataCacheDao,
    private val playHistoryDao: PlayHistoryDao,
    private val mediaOverrideDao: MediaOverrideDao,
    private val preferencesStore: PreferencesStore,
    private val nasMediaSource: NasMediaSource
) {
    private val _rawAudioItems = MutableStateFlow<List<MediaItemModel>>(emptyList())
    private val _rawVideoItems = MutableStateFlow<List<MediaItemModel>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    val audioItems: Flow<List<MediaItemModel>> = combine(
        _rawAudioItems,
        metadataCacheDao.observeAll(),
        mediaOverrideDao.observeAll(),
        preferencesStore.preferences
    ) { items, cachedMeta, overrides, prefs ->
        val metaMap = cachedMeta.associateBy { it.mediaId }
        val overrideMap = overrides.associateBy { it.mediaId }
        val hiddenIds = prefs.hiddenMediaIds
        val excluded = prefs.excludedFolders

        items.filter { it.id !in hiddenIds && it.folderPath !in excluded }
            .map { item ->
                val cached = metaMap[item.id]
                // 缓存里的封面都是"已验证可用"的（内嵌 APIC 已落盘 / 在线链接已探测），
                // 因此优先于 MediaStore 的 albumart URI —— 后者经常是失效链接，
                // 之前优先取它会吃掉刚补全成功的封面，导致列表始终显示占位块。
                val withArt = if (!cached?.artworkUrl.isNullOrBlank()) {
                    item.copy(
                        artworkUri = cached!!.artworkUrl,
                        album = if (item.album == "未知专辑" && !cached.albumName.isNullOrBlank()) {
                            cached.albumName
                        } else {
                            item.album
                        }
                    )
                } else {
                    item
                }
                val ov = overrideMap[item.id]
                if (ov != null) {
                    withArt.copy(
                        title = ov.title.ifBlank { withArt.title },
                        artist = ov.artist.ifBlank { withArt.artist },
                        album = ov.album.ifBlank { withArt.album }
                    )
                } else {
                    withArt
                }
            }
    }

    val videoItems: Flow<List<MediaItemModel>> = combine(
        _rawVideoItems,
        mediaOverrideDao.observeAll(),
        preferencesStore.preferences
    ) { items, overrides, prefs ->
        val overrideMap = overrides.associateBy { it.mediaId }
        val hiddenIds = prefs.hiddenMediaIds
        val excluded = prefs.excludedFolders

        items.filter { it.id !in hiddenIds && it.folderPath !in excluded }
            .map { item ->
                val ov = overrideMap[item.id]
                if (ov != null) {
                    item.copy(
                        title = ov.title.ifBlank { item.title },
                        artist = ov.artist.ifBlank { item.artist },
                        album = ov.album.ifBlank { item.album }
                    )
                } else {
                    item
                }
            }
    }

    val favoriteIds: Flow<Set<String>> = combine(favoriteDao.observeFavoriteIds()) { array ->
        array[0].toSet()
    }

    val recentMediaIds: Flow<List<String>> = combine(playHistoryDao.observeRecent()) { array ->
        array[0].map { it.mediaId }
    }

    val mostPlayedIds: Flow<List<String>> = combine(playHistoryDao.observeMostPlayed()) { array ->
        array[0].map { it.mediaId }
    }

    val playCountMap: Flow<Map<String, Int>> = combine(playHistoryDao.observeAllHistory()) { array ->
        array[0].associate { it.mediaId to it.playCount }
    }

    val playlists: Flow<List<PlaylistModel>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistItems()
    ) { lists, items ->
        val grouped = items.groupBy { it.playlistId }
        lists.map { entity ->
            PlaylistModel(
                id = entity.id,
                name = entity.name,
                itemIds = grouped[entity.id]?.map { it.mediaId }.orEmpty(),
                createdAt = entity.createdAt
            )
        }
    }

    /** 封面"已验证可用"的媒体 ID 集合（缓存里存了非空封面地址即视为已验证）。 */
    val verifiedArtworkIds: Flow<Set<String>> = metadataCacheDao.observeAll().map { list ->
        list.filter { !it.artworkUrl.isNullOrBlank() }.map { it.mediaId }.toSet()
    }

    /** 当前原始音频列表快照（未过滤隐藏/排除项），供封面批量补全使用。 */
    fun audioSnapshot(): List<MediaItemModel> = _rawAudioItems.value

    suspend fun refreshLibrary(
        forceSystemRescan: Boolean = false,
        refreshNas: Boolean = false
    ): Pair<Int, Int> {
        if (_isScanning.value) {
            return _rawAudioItems.value.size to _rawVideoItems.value.size
        }
        _isScanning.value = true
        try {
            if (forceSystemRescan) {
                scanner.triggerMediaStoreRescan()
            }
            val prefs = preferencesStore.preferences.first()
            val (audio, video) = scanner.scanAll(
                minAudioDurationSec = prefs.minAudioDurationSec,
                excludedFolders = prefs.excludedFolders,
                safTreeUris = prefs.safTreeUris
            )

            // 家庭 NAS 同步失败不影响本地媒体库；内部有缓存、节流与超时
            // 手动刷新同步等待完整递归；普通刷新只读磁盘缓存并把网络扫描放到后台，
            // 避免大媒体库拖慢冷启动与本地曲库。
            val nasItems = if (refreshNas) {
                withTimeoutOrNull(130_000L) {
                    runCatching { nasMediaSource.fetch(true) }.getOrDefault(emptyList())
                }.orEmpty()
            } else {
                nasMediaSource.scheduleBackgroundRefresh()
                runCatching { nasMediaSource.cached() }.getOrDefault(emptyList())
            }
            val mergedAudio = audio + nasItems.filterNot { it.isVideo }
            val mergedVideo = video + nasItems.filter { it.isVideo }

            _rawAudioItems.value = mergedAudio
            _rawVideoItems.value = mergedVideo
            val visibleAudio = mergedAudio.count {
                it.id !in prefs.hiddenMediaIds && it.folderPath !in prefs.excludedFolders
            }
            val visibleVideo = mergedVideo.count {
                it.id !in prefs.hiddenMediaIds && it.folderPath !in prefs.excludedFolders
            }
            return visibleAudio to visibleVideo
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun saveMetadataOverride(
        mediaId: String,
        title: String,
        artist: String,
        album: String
    ) {
        mediaOverrideDao.upsert(
            CustomMediaOverrideEntity(
                mediaId = mediaId,
                title = title.trim(),
                artist = artist.trim(),
                album = album.trim()
            )
        )
    }

    suspend fun hideItemsFromLibrary(ids: Collection<String>) {
        preferencesStore.addHiddenMediaIds(ids)
    }

    suspend fun hideFolderFromLibrary(folderPath: String) {
        preferencesStore.addExcludedFolder(folderPath)
    }

    suspend fun cleanupDeletedRecords(ids: List<String>) {
        if (ids.isEmpty()) return
        val idSet = ids.toSet()
        _rawAudioItems.value = _rawAudioItems.value.filterNot { it.id in idSet }
        _rawVideoItems.value = _rawVideoItems.value.filterNot { it.id in idSet }
        favoriteDao.deleteByIds(ids)
        playlistDao.removeMediaFromAllPlaylists(ids)
        lyricsCacheDao.deleteByIds(ids)
        metadataCacheDao.deleteByIds(ids)
        playHistoryDao.deleteByIds(ids)
        mediaOverrideDao.deleteByIds(ids)
    }

    suspend fun restoreAllHiddenAndExcluded() {
        preferencesStore.clearHiddenAndExcluded()
        refreshLibrary()
    }

    suspend fun toggleFavorite(mediaId: String) {
        if (favoriteDao.isFavorite(mediaId)) {
            favoriteDao.delete(mediaId)
        } else {
            favoriteDao.insert(FavoriteEntity(mediaId = mediaId))
        }
    }

    suspend fun recordPlay(mediaId: String) {
        val prev = playHistoryDao.get(mediaId)
        playHistoryDao.upsert(
            PlayHistoryEntity(
                mediaId = mediaId,
                playedAt = System.currentTimeMillis(),
                playCount = (prev?.playCount ?: 0) + 1
            )
        )
    }

    suspend fun createPlaylist(name: String): Long {
        return playlistDao.createPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.clearPlaylistItems(playlistId)
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addToPlaylist(playlistId: Long, mediaId: String) {
        playlistDao.addItemToPlaylist(PlaylistItemEntity(playlistId = playlistId, mediaId = mediaId))
    }

    suspend fun removeFromPlaylist(playlistId: Long, mediaId: String) {
        playlistDao.removeItemFromPlaylist(playlistId = playlistId, mediaId = mediaId)
    }
}
