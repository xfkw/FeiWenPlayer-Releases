package com.lumen.player.data.nas

import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.ui.i18n.t
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

data class NasSyncStatus(
    val audioCount: Int = 0,
    val videoCount: Int = 0,
    val lastSyncAt: Long = 0L,
    val error: String? = null,
    val syncing: Boolean = false,
    val stats: NasScanStats? = null
)

/**
 * 把 WebDAV 目录条目映射成应用内的 MediaItemModel，并做缓存 / 节流。
 *
 * 设计原则：NAS 同步失败绝不阻塞本地媒体库；失败时保留上一次的列表，
 * 同时在状态里给出可展示的错误，避免外出（不在家庭网络）时列表反复闪烁。
 */
class NasMediaSource(private val configStore: NasConfigStore) {

    private val client = WebDavClient()
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _cachedItems = MutableStateFlow<List<MediaItemModel>>(emptyList())
    private val _status = MutableStateFlow(NasSyncStatus())
    val status: StateFlow<NasSyncStatus> = _status.asStateFlow()

    private var lastAttemptAt = 0L
    private var lastSuccessAt = 0L
    private var cacheRestored = false

    suspend fun test(config: NasConfig): String? = client.test(config)

    /** 逐级浏览 NAS 目录，供设置页选择共享目录；不写入任何配置。 */
    suspend fun browseDirectory(config: NasConfig, path: String): NasDirectoryResult =
        client.listDirectories(config, path)

    /** 冷启动用：立即返回磁盘缓存中的列表，不等待网络。 */
    suspend fun cached(): List<MediaItemModel> {
        if (!cacheRestored) restoreCache()
        return _cachedItems.value
    }

    /** 冷启动用：在后台做一次短超时的增量刷新，不阻塞本地曲库扫描。 */
    fun scheduleBackgroundRefresh() {
        backgroundScope.launch { runCatching { fetch(false) } }
    }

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
            cacheRestored = true
            withContext(Dispatchers.IO) {
                runCatching { configStore.mediaCacheFile.delete() }
            }
        }
    }

    /** 冷启动先从磁盘恢复上次结果，避免大媒体库每次启动都要完整递归一遍。 */
    private suspend fun restoreCache() = withContext(Dispatchers.IO) {
        cacheRestored = true
        val config = configStore.snapshot()
        if (!config.enabled || !config.isConfigured) return@withContext
        val file = configStore.mediaCacheFile
        if (!file.exists()) return@withContext
        val entries = runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { index ->
                val obj = array.optJSONObject(index) ?: return@mapNotNull null
                WebDavEntry(
                    url = obj.optString("u"),
                    name = obj.optString("n"),
                    relativeDir = obj.optString("r"),
                    isDirectory = obj.optBoolean("d"),
                    sizeBytes = obj.optLong("s"),
                    lastModifiedMs = obj.optLong("m"),
                    contentType = obj.optString("c").takeIf { it.isNotBlank() }
                )
            }.filter { it.url.isNotBlank() }
        }.getOrDefault(emptyList())
        if (entries.isEmpty()) return@withContext
        val items = entries.map { toMediaItem(it, config) }
        _cachedItems.value = items
        _status.value = NasSyncStatus(
            audioCount = items.count { !it.isVideo },
            videoCount = items.count { it.isVideo },
            lastSyncAt = file.lastModified()
        )
    }

    /** 只缓存目录条目，恢复时按当前配置重新映射，避免保存过期标题/分组。 */
    private suspend fun saveCache(entries: List<WebDavEntry>) = withContext(Dispatchers.IO) {
        runCatching {
            val array = JSONArray()
            entries.forEach { entry ->
                array.put(JSONObject().apply {
                    put("u", entry.url)
                    put("n", entry.name)
                    put("r", entry.relativeDir)
                    put("d", entry.isDirectory)
                    put("s", entry.sizeBytes)
                    put("m", entry.lastModifiedMs)
                    put("c", entry.contentType.orEmpty())
                })
            }
            val file = configStore.mediaCacheFile
            val tmp = java.io.File(file.parentFile, file.name + ".tmp")
            tmp.writeText(array.toString())
            if (!tmp.renameTo(file)) tmp.copyTo(file, overwrite = true)
        }
    }

    suspend fun fetch(force: Boolean = false): List<MediaItemModel> = mutex.withLock {
        if (!cacheRestored) restoreCache()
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
                // 手动「保存并同步 / 刷新」才允许完整递归扫描；
                // 后台自动刷新用短超时，避免外出时多个子目录请求拖慢本地曲库。
                val timeout = if (force) SYNC_TIMEOUT_FORCE_MS else SYNC_TIMEOUT_MS
                val result = withTimeoutOrNull(timeout) { client.listMedia(config) }
                if (result != null && result.errorMessage == null) {
                    // 空目录也是一次成功同步，不应被当成连接失败
                    val items = result.entries.map { toMediaItem(it, config) }
                    _cachedItems.value = items
                    lastSuccessAt = now
                    saveCache(result.entries)
                    _status.value = NasSyncStatus(
                        audioCount = items.count { !it.isVideo },
                        videoCount = items.count { it.isVideo },
                        lastSyncAt = now,
                        stats = result.stats
                    )
                } else if (!force && _cachedItems.value.isNotEmpty() && result == null) {
                    // 后台自动刷新没跑完：沿用上次列表，不打扰用户，也不清掉已同步的子目录媒体
                    lastSuccessAt = now
                    _status.value = _status.value.copy(syncing = false, error = null)
                } else {
                    val message = result?.errorMessage
                        ?: if (!force) {
                            t("后台扫描目录较多，请在「家庭 NAS」中点击「保存并同步」完成完整扫描")
                        } else t("同步超时，请检查 NAS 是否在线")
                    _status.value = _status.value.copy(syncing = false, error = message)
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
        private const val SYNC_TIMEOUT_MS = 12_000L
        private const val SYNC_TIMEOUT_FORCE_MS = 120_000L
    }
}
