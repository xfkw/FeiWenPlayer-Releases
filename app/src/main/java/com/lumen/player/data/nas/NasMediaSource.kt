package com.lumen.player.data.nas

import com.lumen.player.domain.model.MediaItemModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

data class NasSyncStatus(
    val audioCount: Int = 0,
    val videoCount: Int = 0,
    val lastSyncAt: Long = 0L,
    val error: String? = null,
    val syncing: Boolean = false
)

/**
 * 把 WebDAV 目录条目映射成应用内的 MediaItemModel，并做缓存 / 节流。
 *
 * 设计原则：NAS 同步失败绝不阻塞本地媒体库；失败时保留上一次的列表，
 * 同时在状态里给出可展示的错误，避免外出（不在家庭网络）时列表反复闪烁。
 */
class NasMediaSource(private val configStore: NasConfigStore) {

    private val client = WebDavClient()
    private val mutex = Mutex()
    private val _cachedItems = MutableStateFlow<List<MediaItemModel>>(emptyList())
    private val _status = MutableStateFlow(NasSyncStatus())
    val status: StateFlow<NasSyncStatus> = _status.asStateFlow()

    private var lastAttemptAt = 0L
    private var lastSuccessAt = 0L

    suspend fun test(config: NasConfig): String? = client.test(config)

    /** 配置变更后调用，让下一次 refresh 立即重新拉取。 */
    fun invalidate() {
        lastSuccessAt = 0L
        lastAttemptAt = 0L
    }

    suspend fun clear() {
        mutex.withLock {
            _cachedItems.value = emptyList()
            _status.value = NasSyncStatus()
            lastAttemptAt = 0L
            lastSuccessAt = 0L
        }
    }

    suspend fun fetch(force: Boolean = false): List<MediaItemModel> = mutex.withLock {
        val now = System.currentTimeMillis()
        val cacheValid = now - lastSuccessAt < CACHE_TTL_MS
        val recentlyAttempted = now - lastAttemptAt < RETRY_INTERVAL_MS
        if (force || (!cacheValid && !recentlyAttempted)) {
            lastAttemptAt = now
            _status.value = _status.value.copy(syncing = true, error = null)
            val config = configStore.snapshot()
            if (!config.enabled || !config.isConfigured) {
                _cachedItems.value = emptyList()
                _status.value = NasSyncStatus()
                lastSuccessAt = now
            } else {
                val result = withTimeoutOrNull(SYNC_TIMEOUT_MS) { client.listMedia(config) }
                if (result != null && result.errorMessage == null) {
                    // 空目录也是一次成功同步，不应被当成连接失败
                    val items = result.entries.map { toMediaItem(it, config) }
                    _cachedItems.value = items
                    lastSuccessAt = now
                    _status.value = NasSyncStatus(
                        audioCount = items.count { !it.isVideo },
                        videoCount = items.count { it.isVideo },
                        lastSyncAt = now
                    )
                } else {
                    _status.value = _status.value.copy(
                        syncing = false,
                        error = result?.errorMessage ?: "同步超时，请检查 NAS 是否在线"
                    )
                }
            }
        }
        _cachedItems.value
    }

    private fun toMediaItem(entry: WebDavEntry, config: NasConfig): MediaItemModel {
        val ext = entry.name.substringAfterLast('.', "").lowercase()
        val isVideo = ext !in WebDavClient.AUDIO_EXTENSIONS
        val title = entry.name.substringBeforeLast('.').ifBlank { entry.name }
        val folder = entry.relativeDir.ifBlank { config.label }
        val mime = entry.contentType?.takeIf { it.contains('/') }
            ?: if (isVideo) "video/$ext" else "audio/$ext"

        return MediaItemModel(
            id = "nas_" + entry.url.hashCode().toString().replace('-', 'n'),
            uri = entry.url,
            title = title,
            artist = folder,
            album = folder,
            durationMs = 0L,
            folderName = "NAS · $folder",
            folderPath = "nas:/$folder",
            mimeType = mime,
            formatBadge = ext.uppercase().ifBlank { if (isVideo) "VIDEO" else "AUDIO" },
            isVideo = isVideo,
            dateAddedSec = entry.lastModifiedMs / 1000L,
            artworkUri = null,
            filePath = null,
            isRemote = true
        )
    }

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private const val RETRY_INTERVAL_MS = 60 * 1000L
        private const val SYNC_TIMEOUT_MS = 25_000L
    }
}
