package com.lumen.player.plugin

import android.content.Context
import android.net.Uri
import com.lumen.player.domain.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class PluginRepository(
    private val context: Context,
    private val engine: QuickJsPluginEngine = QuickJsPluginEngine()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val pluginDir = File(context.filesDir, "lumen_plugins").apply { mkdirs() }
    private val metaFile = File(pluginDir, "plugins_meta.json")

    private val _plugins = MutableStateFlow<List<InstalledPlugin>>(loadSavedPlugins())
    val plugins: StateFlow<List<InstalledPlugin>> = _plugins.asStateFlow()

    private fun loadSavedPlugins(): List<InstalledPlugin> {
        return runCatching {
            if (!metaFile.exists()) return emptyList()
            json.decodeFromString<List<InstalledPlugin>>(metaFile.readText(Charsets.UTF_8))
                .sortedBy { it.priority }
        }.getOrDefault(emptyList())
    }

    private fun persistPlugins(list: List<InstalledPlugin>) {
        val sorted = list.mapIndexed { idx, item -> item.copy(priority = idx) }
        _plugins.value = sorted
        runCatching {
            metaFile.writeText(json.encodeToString(sorted), Charsets.UTF_8)
        }
    }

    private suspend fun fetchText(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "FeiWenPlayer/1.3.0")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("请求失败 (${resp.code})：$url")
            }
            resp.body?.string() ?: throw IllegalStateException("空响应内容")
        }
    }

    /**
     * Syncs plugins from server manifest (e.g. https://v.exdnd.com/feiwen/plugins.json)
     * or a direct .js plugin URL.
     */
    suspend fun syncFromServerManifest(manifestUrl: String): Int {
        val trimmed = manifestUrl.trim()
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "请输入有效的 http/https 链接"
        }
        val body = fetchText(trimmed)
        if (!trimmed.endsWith(".json", ignoreCase = true) && !body.trimStart().startsWith("{")) {
            installFromCode(body, sourceUrl = trimmed, customId = null, customName = null, enabled = true)
            return 1
        }
        val manifest = json.decodeFromString<ServerPluginManifest>(body)
        var synced = 0
        for (entry in manifest.plugins) {
            runCatching {
                installFromUrl(
                    url = entry.url,
                    customId = entry.id,
                    customName = entry.name,
                    enabled = entry.enabled
                )
                synced++
            }
        }
        return synced
    }

    suspend fun installFromUrl(
        url: String,
        customId: String? = null,
        customName: String? = null,
        enabled: Boolean = true
    ): InstalledPlugin {
        val code = fetchText(url.trim())
        return installFromCode(code, url.trim(), customId, customName, enabled)
    }

    suspend fun installFromLocalUri(uri: Uri): InstalledPlugin = withContext(Dispatchers.IO) {
        val code = context.contentResolver.openInputStream(uri)?.use {
            it.bufferedReader(Charsets.UTF_8).readText()
        } ?: throw IllegalStateException("无法读取所选插件文件")
        installFromCode(code, sourceUrl = uri.toString(), customId = null, customName = null, enabled = true)
    }

    private suspend fun installFromCode(
        code: String,
        sourceUrl: String,
        customId: String?,
        customName: String?,
        enabled: Boolean
    ): InstalledPlugin = withContext(Dispatchers.IO) {
        val fallbackName = customName?.takeIf { it.isNotBlank() } ?: "自定义音源"
        val (detectedName, version, author) = runCatching {
            engine.inspectPluginMetadata(code, fallbackName)
        }.getOrElse {
            Triple(fallbackName, "1.0.0", "")
        }

        val finalId = (customId?.takeIf { it.isNotBlank() }
            ?: detectedName.replace(Regex("[^a-zA-Z0-9_\\u4e00-\\u9fa5]"), "_")).lowercase()
        val fileName = "$finalId.js"
        File(pluginDir, fileName).writeText(code, Charsets.UTF_8)

        val current = _plugins.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.id == finalId }
        val plugin = InstalledPlugin(
            id = finalId,
            name = customName?.takeIf { it.isNotBlank() } ?: detectedName,
            version = version,
            author = author,
            sourceUrl = sourceUrl,
            localFileName = fileName,
            enabled = if (existingIdx >= 0) current[existingIdx].enabled else enabled,
            priority = if (existingIdx >= 0) current[existingIdx].priority else current.size
        )
        if (existingIdx >= 0) {
            current[existingIdx] = plugin
        } else {
            current.add(plugin)
        }
        persistPlugins(current)
        plugin
    }

    fun setPluginEnabled(id: String, enabled: Boolean) {
        persistPlugins(_plugins.value.map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    fun removePlugin(id: String) {
        val target = _plugins.value.firstOrNull { it.id == id }
        if (target != null) {
            runCatching { File(pluginDir, target.localFileName).delete() }
        }
        persistPlugins(_plugins.value.filterNot { it.id == id })
    }

    fun movePluginPriority(id: String, delta: Int) {
        val list = _plugins.value.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        val targetIdx = idx + delta
        if (idx in list.indices && targetIdx in list.indices) {
            val item = list.removeAt(idx)
            list.add(targetIdx, item)
            persistPlugins(list)
        }
    }

    private fun readPluginCode(plugin: InstalledPlugin): String? {
        val file = File(pluginDir, plugin.localFileName)
        if (!file.exists()) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    suspend fun searchAllEnabled(query: String): List<OnlineTrackItem> = coroutineScope {
        if (query.isBlank()) return@coroutineScope emptyList()
        val active = _plugins.value.filter { it.enabled }
        active.map { plugin ->
            async(Dispatchers.IO) {
                val code = readPluginCode(plugin) ?: return@async emptyList()
                runCatching { engine.searchTracks(plugin, code, query, page = 1) }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten()
    }

    suspend fun fetchTopListsFromEnabled(): List<OnlineTopList> = coroutineScope {
        val active = _plugins.value.filter { it.enabled }
        active.map { plugin ->
            async(Dispatchers.IO) {
                val code = readPluginCode(plugin) ?: return@async emptyList()
                runCatching { engine.fetchTopLists(plugin, code) }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten()
    }

    suspend fun fetchTopListDetail(topList: OnlineTopList): List<OnlineTrackItem> {
        val plugin = _plugins.value.firstOrNull { it.id == topList.pluginId } ?: return emptyList()
        val code = readPluginCode(plugin) ?: return emptyList()
        return runCatching { engine.fetchTopListDetail(plugin, code, topList) }.getOrDefault(emptyList())
    }

    suspend fun resolveOnlineTrack(track: OnlineTrackItem): Pair<MediaItemModel, OnlineLyricResult?> {
        val plugin = _plugins.value.firstOrNull { it.id == track.pluginId }
            ?: throw IllegalStateException("找不到对应插件：${track.pluginName}")
        val code = readPluginCode(plugin)
            ?: throw IllegalStateException("插件文件已丢失：${track.pluginName}")

        val source = engine.resolveMediaSource(code, track, quality = "standard")
        val lyric = runCatching { engine.fetchLyric(code, track) }.getOrNull()

        val mediaItem = MediaItemModel(
            id = "online_${track.pluginId}_${track.id}",
            uri = source.url,
            title = track.title,
            artist = track.artist,
            album = track.album.ifBlank { track.pluginName },
            durationMs = (track.durationSec * 1000L).coerceAtLeast(0L),
            folderName = track.pluginName,
            folderPath = "online://${track.pluginId}",
            mimeType = "audio/mpeg",
            formatBadge = "ONLINE",
            bitrateKbps = 192,
            sampleRateHz = 44100,
            isVideo = false,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            artworkUri = track.artwork
        )
        return mediaItem to lyric
    }
}
