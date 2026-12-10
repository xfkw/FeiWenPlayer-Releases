package com.lumen.player.plugin

import android.content.Context
import com.lumen.player.ui.i18n.t
import android.net.Uri
import com.lumen.player.domain.model.MediaItemModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class PluginRepository(
    private val context: Context,
    private val engine: QuickJsPluginEngine = QuickJsPluginEngine(context)
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36"
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // 仅用于「直链是否可播」的探测：第三方音源 API 经常整体失联，短超时避免长时间卡住
    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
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

    private suspend fun fetchText(url: String, extraHeaders: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
            extraHeaders.forEach { (k, v) -> builder.header(k, v) }
            httpClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException(t("请求失败 (%s)：%s", resp.code, url))
                }
                resp.body?.string() ?: throw IllegalStateException(t("空响应内容"))
            }
        }

    /**
     * Syncs plugins from server manifest (e.g. https://v.exdnd.com/feiwen/plugins.json)
     * or a direct .js plugin URL.
     */
    suspend fun syncFromServerManifest(manifestUrl: String): Int {
        val trimmed = manifestUrl.trim()
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            t("请输入有效的 http/https 链接")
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
        } ?: throw IllegalStateException(t("无法读取所选插件文件"))
        installFromCode(code, sourceUrl = uri.toString(), customId = null, customName = null, enabled = true)
    }

    private suspend fun installFromCode(
        code: String,
        sourceUrl: String,
        customId: String?,
        customName: String?,
        enabled: Boolean
    ): InstalledPlugin = withContext(Dispatchers.IO) {
        val fallbackName = customName?.takeIf { it.isNotBlank() } ?: t("自定义音源")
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

    private fun enabledLxPlugins(): List<Pair<InstalledPlugin, String>> {
        return _plugins.value.filter { it.enabled }.mapNotNull { plugin ->
            val code = readPluginCode(plugin) ?: return@mapNotNull null
            if (engine.isLxSourceCode(code)) plugin to code else null
        }
    }

    suspend fun searchAllEnabled(query: String): List<OnlineTrackItem> = coroutineScope {
        if (query.isBlank()) return@coroutineScope emptyList()
        val active = _plugins.value.filter { it.enabled }
        val mfJob = async(Dispatchers.IO) {
            active.map { plugin ->
                async(Dispatchers.IO) {
                    val code = readPluginCode(plugin) ?: return@async emptyList()
                    if (engine.isLxSourceCode(code)) return@async emptyList()
                    runCatching { engine.searchTracks(plugin, code, query, page = 1) }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }

        val lxPlugins = enabledLxPlugins()
        val lxJob = async(Dispatchers.IO) {
            if (lxPlugins.isEmpty()) emptyList()
            else searchPublicCatalogForLx(query, lxPlugins.first().first)
        }

        mfJob.await() + lxJob.await()
    }

    private suspend fun searchPublicCatalogForLx(
        query: String,
        primaryLxPlugin: InstalledPlugin
    ): List<OnlineTrackItem> = coroutineScope {
        val encoded = withContext(Dispatchers.IO) { URLEncoder.encode(query, "UTF-8") }

        val kuwoTask = async(Dispatchers.IO) {
            runCatching {
                val url = "https://search.kuwo.cn/r.s?all=$encoded&ft=music&itemset=web_2013&client=kt&pn=0&rn=50&rformat=json&encoding=utf8"
                val raw = fetchText(url)
                val obj = parseKuwoSearchBody(raw)
                val arr = obj.optJSONArray("abslist") ?: return@runCatching emptyList<OnlineTrackItem>()
                val out = mutableListOf<OnlineTrackItem>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val rid = item.optString("DC_TARGETID").ifBlank {
                        item.optString("MUSICRID").removePrefix("MUSIC_")
                    }
                    val title = item.optString("SONGNAME").ifBlank { item.optString("NAME") }
                        .replace("&nbsp;", " ")
                    if (rid.isBlank() || title.isBlank()) continue
                    val artist = item.optString("ARTIST", t("未知艺术家")).replace("&nbsp;", " ")
                    val album = item.optString("ALBUM", "").replace("&nbsp;", " ")
                    val dur = item.optString("DURATION", "0").toLongOrNull() ?: 0L
                    val picShort = item.optString("web_albumpic_short")
                    val artwork = if (picShort.isNotBlank()) "https://img2.kuwo.cn/star/albumcover/$picShort" else null
                    val rawMeta = JSONObject().apply {
                        put("lxSource", "kw")
                        put("songmid", rid)
                        put("hash", rid)
                        put("name", title)
                        put("singer", artist)
                        put("albumName", album)
                    }.toString()
                    out.add(
                        OnlineTrackItem(
                            id = "kw_$rid",
                            pluginId = primaryLxPlugin.id,
                            pluginName = "酷我 · ${primaryLxPlugin.name}",
                            title = title,
                            artist = artist,
                            album = album,
                            artwork = artwork,
                            durationSec = dur,
                            rawJson = rawMeta
                        )
                    )
                }
                out
            }.getOrDefault(emptyList())
        }

        val wyTask = async(Dispatchers.IO) {
            runCatching {
                val url = "https://music.163.com/api/search/get/web?s=$encoded&type=1&offset=0&total=true&limit=30"
                val raw = fetchText(url, mapOf("Referer" to "https://music.163.com/"))
                val obj = JSONObject(raw)
                val arr = obj.optJSONObject("result")?.optJSONArray("songs")
                    ?: return@runCatching emptyList<OnlineTrackItem>()
                val out = mutableListOf<OnlineTrackItem>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = item.optLong("id", 0L).takeIf { it > 0L }?.toString() ?: continue
                    val title = item.optString("name", "")
                    if (title.isBlank()) continue
                    val artistsArr = item.optJSONArray("artists")
                    val artist = buildString {
                        if (artistsArr != null) {
                            for (a in 0 until artistsArr.length()) {
                                if (a > 0) append(" / ")
                                append(artistsArr.optJSONObject(a)?.optString("name").orEmpty())
                            }
                        }
                    }.ifBlank { t("未知艺术家") }
                    val albumObj = item.optJSONObject("album")
                    val album = albumObj?.optString("name").orEmpty()
                    val dur = item.optLong("duration", 0L) / 1000L
                    // 封面：优先专辑封面，其次歌手头像
                    val picUrl = albumObj?.optString("picUrl").orEmpty()
                        .ifBlank {
                            item.optJSONArray("artists")?.optJSONObject(0)?.optString("picUrl").orEmpty()
                        }
                    val artwork = if (picUrl.isNotBlank()) "$picUrl?param=300y300" else null
                    val rawMeta = JSONObject().apply {
                        put("lxSource", "wy")
                        put("songmid", id)
                        put("hash", id)
                        put("name", title)
                        put("singer", artist)
                        put("albumName", album)
                    }.toString()
                    out.add(
                        OnlineTrackItem(
                            id = "wy_$id",
                            pluginId = primaryLxPlugin.id,
                            pluginName = "网易云 · ${primaryLxPlugin.name}",
                            title = title,
                            artist = artist,
                            album = album,
                            artwork = artwork,
                            durationSec = dur,
                            rawJson = rawMeta
                        )
                    )
                }
                out
            }.getOrDefault(emptyList())
        }

        kuwoTask.await() + wyTask.await()
    }

    /**
     * Fetches synced LRC lyrics for an LX-source online track by calling the
     * corresponding official lyric API (kuwo / netease) directly.
     */
    private suspend fun fetchLxLyric(track: OnlineTrackItem): OnlineLyricResult? = withContext(Dispatchers.IO) {
        val rawMeta = runCatching { JSONObject(track.rawJson) }.getOrElse { JSONObject() }
        val lxSource = rawMeta.optString("lxSource", "")
        val songmid = rawMeta.optString("songmid").ifBlank { track.id.removePrefix("kw_").removePrefix("wy_") }
        val songId = rawMeta.optString("hash").ifBlank { songmid }
        if (songmid.isBlank() && songId.isBlank()) return@withContext null

        when (lxSource) {
            "kw" -> runCatching { fetchKuwoLyric(songmid.ifBlank { songId }) }.getOrNull()
            "wy" -> runCatching { fetchNetEaseLyric(songId.ifBlank { songmid }) }.getOrNull()
            else -> null
        }.also { result ->
            android.util.Log.i("PluginRepo", "LX歌词获取 source=$lxSource songmid=$songmid -> ${if (result != null && result.rawLrc.isNotBlank()) "成功(${result.rawLrc.length}字)" else "无歌词"}")
        }
    }

    private suspend fun fetchKuwoLyric(rid: String): OnlineLyricResult? = withContext(Dispatchers.IO) {
        val url = "https://www.kuwo.cn/openapi/v1/www/lyric/getlyric?musicId=$rid"
        val raw = fetchText(url, mapOf(
            "Referer" to "https://www.kuwo.cn/",
            "Accept" to "application/json"
        ))
        val obj = JSONObject(raw)
        val data = obj.optJSONObject("data") ?: return@withContext null
        val lrcList = data.optJSONArray("lrclist") ?: return@withContext null
        if (lrcList.length() == 0) return@withContext null
        val sb = StringBuilder()
        for (i in 0 until lrcList.length()) {
            val line = lrcList.optJSONObject(i) ?: continue
            val timeSec = line.optString("time", "").toDoubleOrNull() ?: continue
            val text = line.optString("lineLyric", "").ifBlank { line.optString("text", "") }
            if (text.isBlank()) continue
            val totalMs = (timeSec * 1000).toLong()
            val mm = totalMs / 60_000
            val ss = (totalMs % 60_000) / 1000
            val cs = (totalMs % 1000) / 10
            sb.append('[')
                .append(mm.toString().padStart(2, '0'))
                .append(':')
                .append(ss.toString().padStart(2, '0'))
                .append('.')
                .append(cs.toString().padStart(2, '0'))
                .append(']')
                .append(text)
                .append('\n')
        }
        val lrc = sb.toString().trim()
        if (lrc.isBlank()) return@withContext null
        OnlineLyricResult(rawLrc = lrc, translation = null)
    }

    private suspend fun fetchNetEaseLyric(id: String): OnlineLyricResult? = withContext(Dispatchers.IO) {
        val url = "https://music.163.com/api/song/lyric?os=pc&id=$id&lv=-1&tv=-1"
        val raw = fetchText(url, mapOf(
            "Referer" to "https://music.163.com/",
            "Accept" to "application/json"
        ))
        val obj = JSONObject(raw)
        if (obj.optInt("code", -1) != 200) return@withContext null
        val lrcObj = obj.optJSONObject("lrc") ?: return@withContext null
        val lrc = lrcObj.optString("lyric", "").trim()
        if (lrc.isBlank()) return@withContext null
        val tlyric = obj.optJSONObject("tlyric")?.optString("lyric", "")?.trim()
        OnlineLyricResult(rawLrc = lrc, translation = tlyric?.takeIf { it.isNotBlank() })
    }

    suspend fun fetchTopListsFromEnabled(): List<OnlineTopList> = coroutineScope {
        val active = _plugins.value.filter { it.enabled }
        val mfCharts = active.map { plugin ->
            async(Dispatchers.IO) {
                val code = readPluginCode(plugin) ?: return@async emptyList()
                if (engine.isLxSourceCode(code)) return@async emptyList()
                runCatching { engine.fetchTopLists(plugin, code) }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten()

        val lxPlugins = enabledLxPlugins()
        val lxCharts = if (lxPlugins.isNotEmpty()) {
            val first = lxPlugins.first().first
            // 多类型真实榜单：每个榜单详情通过搜索关键词获取真实歌曲（自带封面）
            listOf(
                OnlineTopList("lx_chart_hot", first.id, first.name, t("热门流行"), null, t("当下最热流行歌曲")),
                OnlineTopList("lx_chart_douyin", first.id, first.name, t("抖音热歌"), null, t("短视频热门 BGM")),
                OnlineTopList("lx_chart_classic", first.id, first.name, t("经典老歌"), null, t("传唱多年的经典金曲")),
                OnlineTopList("lx_chart_cantonese", first.id, first.name, t("粤语经典"), null, t("经典粤语歌曲")),
                OnlineTopList("lx_chart_film", first.id, first.name, t("影视金曲"), null, t("影视剧主题曲精选")),
                OnlineTopList("lx_chart_euro", first.id, first.name, t("欧美流行"), null, t("欧美热门流行")),
                OnlineTopList("lx_chart_guofeng", first.id, first.name, t("国风古风"), null, t("国风古风歌曲")),
                OnlineTopList("lx_chart_rock", first.id, first.name, t("摇滚经典"), null, t("摇滚与乐队经典"))
            )
        } else {
            emptyList()
        }

        mfCharts + lxCharts
    }

    suspend fun fetchTopListDetail(topList: OnlineTopList): List<OnlineTrackItem> {
        val lxKeywords = mapOf(
            "lx_chart_hot" to t("热门流行"),
            "lx_chart_douyin" to t("抖音热歌"),
            "lx_chart_classic" to t("经典老歌"),
            "lx_chart_cantonese" to t("粤语经典"),
            "lx_chart_film" to t("影视金曲"),
            "lx_chart_euro" to t("欧美流行"),
            "lx_chart_guofeng" to t("国风古风"),
            "lx_chart_rock" to t("摇滚经典")
        )
        if (topList.id in lxKeywords) {
            val lx = enabledLxPlugins().firstOrNull()?.first ?: return emptyList()
            return searchPublicCatalogForLx(lxKeywords.getValue(topList.id), lx)
        }
        val plugin = _plugins.value.firstOrNull { it.id == topList.pluginId } ?: return emptyList()
        val code = readPluginCode(plugin) ?: return emptyList()
        return runCatching { engine.fetchTopListDetail(plugin, code, topList) }.getOrDefault(emptyList())
    }

    suspend fun resolveOnlineTrack(track: OnlineTrackItem): Pair<MediaItemModel, OnlineLyricResult?> {
        val isLxTrack = runCatching { JSONObject(track.rawJson).has("lxSource") }.getOrDefault(false)

        val source: ResolvedMediaSource
        val lyric: OnlineLyricResult?
        if (isLxTrack) {
            // 优先走平台公开直连接口：后台下发的第三方音源脚本依赖的外部 API 经常整体失效，
            // 逐个回退会造成几十秒等待甚至全部失败。官方直连 1~2 秒即可返回可播地址。
            val direct = runCatching { resolveOfficialDirectUrl(track) }.getOrNull()
            source = direct ?: resolveFromLxPlugins(track)
            // Auto-fetch synced lyrics from the source's official lyric API
            lyric = runCatching { fetchLxLyric(track) }.getOrNull()
        } else {
            val plugin = _plugins.value.firstOrNull { it.id == track.pluginId }
                ?: throw IllegalStateException(t("找不到对应插件：%s", track.pluginName))
            val code = readPluginCode(plugin)
                ?: throw IllegalStateException(t("插件文件已丢失：%s", track.pluginName))

            source = engine.resolveMediaSource(code, track, quality = "standard")
            lyric = runCatching { engine.fetchLyric(code, track) }.getOrNull()
        }

        android.util.Log.e("PluginRepo", "Resolved online URL=${source.url}")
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

    /**
     * 直接调用音乐平台公开的播放地址接口（不依赖后台下发的第三方音源脚本）。
     * 跟随重定向后拿到最终 CDN 直链再交给 ExoPlayer，避免播放器二次跳转丢失请求头。
     */
    private suspend fun resolveOfficialDirectUrl(track: OnlineTrackItem): ResolvedMediaSource =
        withContext(Dispatchers.IO) {
            val meta = runCatching { JSONObject(track.rawJson) }.getOrElse { JSONObject() }
            val origin = meta.optString("lxSource").ifBlank {
                if (track.id.startsWith("wy_")) "wy" else "kw"
            }
            val songId = meta.optString("songmid")
                .ifBlank { meta.optString("hash") }
                .ifBlank { track.id.removePrefix("kw_").removePrefix("wy_") }
            if (songId.isBlank()) throw IllegalStateException(t("缺少歌曲 ID"))

            val candidates = when (origin) {
                "wy" -> listOf("https://music.163.com/song/media/outer/url?id=$songId.mp3")
                else -> listOf(
                    "http://antiserver.kuwo.cn/anti.s?rid=MUSIC_$songId&response=res&format=mp3&type=convert_url&br=320kmp3",
                    "http://antiserver.kuwo.cn/anti.s?rid=MUSIC_$songId&response=res&format=mp3&type=convert_url&br=128kmp3",
                    "http://antiserver.kuwo.cn/anti.s?rid=$songId&response=res&format=mp3&type=convert_url&br=128kmp3"
                )
            }

            var lastError: String? = null
            for (url in candidates) {
                val attempt = runCatching {
                    val referer = if (origin == "wy") "https://music.163.com/" else "https://www.kuwo.cn/"
                    probeClient.newCall(
                        Request.Builder()
                            .url(url)
                            .header("User-Agent", USER_AGENT)
                            .header("Referer", referer)
                            .header("Range", "bytes=0-128")
                            .build()
                    ).execute().use { resp ->
                        val ct = resp.header("Content-Type").orEmpty().lowercase()
                        val audioLike = ct.contains("audio") || ct.contains("mpeg") ||
                            ct.contains("octet-stream") || ct.contains("mp3")
                        if (!resp.isSuccessful || !audioLike) {
                            throw IllegalStateException(t("直链不可用 (HTTP %d, %s)", resp.code, ct))
                        }
                        resp.request.url.toString()
                    }
                }
                if (attempt.isSuccess) {
                    val finalUrl = attempt.getOrThrow()
                    android.util.Log.e("PluginRepo", "Official direct URL=$finalUrl")
                    return@withContext ResolvedMediaSource(url = finalUrl, headers = emptyMap(), quality = "128k")
                }
                lastError = attempt.exceptionOrNull()?.message
            }
            throw IllegalStateException(lastError ?: t("官方直连不可用"))
        }

    /** 官方直连失败时的兜底：按优先级逐个尝试已启用的 LX 音源脚本，并限制总耗时。 */
    private suspend fun resolveFromLxPlugins(track: OnlineTrackItem): ResolvedMediaSource {
        val candidates = enabledLxPlugins()
        if (candidates.isEmpty()) {
            throw IllegalStateException(t("官方直连不可用，且未启用任何可用音源"))
        }
        val ordered = candidates.sortedBy { if (it.first.id == track.pluginId) 0 else 1 }
        var lastErr: Throwable? = null

        val found = withTimeoutOrNull(20_000L) {
            var resolved: ResolvedMediaSource? = null
            for ((plugin, code) in ordered) {
                for (q in listOf("320k", "128k")) {
                    val attempt = runCatching {
                        val candidate = engine.resolveMediaSource(code, track, quality = q)
                        verifyPlayableAudioUrl(candidate.url, candidate.headers)
                        candidate
                    }
                    val err = attempt.exceptionOrNull()
                    if (err is CancellationException) throw err
                    if (attempt.isSuccess) {
                        resolved = attempt.getOrThrow()
                        break
                    } else {
                        lastErr = err
                        android.util.Log.e("PluginRepo", "Source ${plugin.name}($q) failed: ${err?.message}")
                    }
                }
                if (resolved != null) break
            }
            resolved
        }
        return found ?: throw IllegalStateException(
            t("所有已启用音源均无法解析：%s", lastErr?.message ?: t("音源服务暂不可用"))
        )
    }

    /**
     * 酷我搜索接口在部分节点返回单引号伪 JSON（'KEY':'VALUE'），org.json 无法直接解析。
     * 仅当标准解析失败时做结构性单引号 -> 双引号转换，字符串内部的单引号保留。
     */
    private fun parseKuwoSearchBody(raw: String): JSONObject {
        runCatching { JSONObject(raw) }.getOrNull()?.let { return it }
        val sb = StringBuilder(raw.length + 32)
        var i = 0
        var inString = false
        while (i < raw.length) {
            val c = raw[i]
            when {
                !inString && c == '\'' -> {
                    sb.append('"')
                    inString = true
                }
                inString && c == '\'' -> {
                    val next = raw.getOrNull(i + 1)
                    if (next == null || next == ',' || next == '}' || next == ']' || next == ':' ||
                        next == ' ' || next == '\r' || next == '\n' || next == '\t'
                    ) {
                        sb.append('"')
                        inString = false
                    } else {
                        sb.append('\'')
                    }
                }
                inString && c == '"' -> sb.append("\\\"")
                else -> sb.append(c)
            }
            i++
        }
        return JSONObject(sb.toString())
    }

    private suspend fun verifyPlayableAudioUrl(url: String, headers: Map<String, String>) =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Range", "bytes=0-128")
            headers.forEach { (k, v) -> builder.header(k, v) }
            probeClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException(t("直链不可用 (HTTP %s)", resp.code))
                }
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                if (ct.contains("text/html")) {
                    throw IllegalStateException(t("直链返回网页而非音频"))
                }
            }
        }
}
