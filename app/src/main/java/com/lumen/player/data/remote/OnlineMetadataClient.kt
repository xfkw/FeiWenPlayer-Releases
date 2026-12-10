package com.lumen.player.data.remote

import com.lumen.player.domain.model.LyricCandidate
import com.lumen.player.domain.model.OnlineTrackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class OnlineMetadataClient {

    companion object {
        // MusicBrainz 官方限速约 1 请求/秒，用快照锁串行化并间隔
        private val musicBrainzLock = Any()
        private var lastMusicBrainzRequestMs = 0L
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Serializable
    private data class LrcLibItem(
        val id: Long = 0L,
        val trackName: String = "",
        val artistName: String = "",
        val albumName: String = "",
        val duration: Double = 0.0,
        val instrumental: Boolean = false,
        val plainLyrics: String? = null,
        val syncedLyrics: String? = null
    )

    @Serializable
    private data class ItunesSearchResponse(
        val results: List<ItunesItem> = emptyList()
    )

    @Serializable
    private data class ItunesItem(
        val trackName: String? = null,
        val artistName: String? = null,
        val collectionName: String? = null,
        val artworkUrl100: String? = null,
        val releaseDate: String? = null,
        val primaryGenreName: String? = null
    )

    @Serializable
    private data class MusicBrainzResponse(
        val recordings: List<MusicBrainzRecording> = emptyList()
    )

    @Serializable
    private data class MusicBrainzRecording(
        val title: String? = null,
        val id: String? = null,
        val releases: List<MusicBrainzRelease>? = null,
        @SerialName("artist-credit") val artistCredit: List<MusicBrainzArtistCredit>? = null
    )

    @Serializable
    private data class MusicBrainzRelease(
        val id: String? = null,
        val title: String? = null,
        val date: String? = null
    )

    @Serializable
    private data class MusicBrainzArtistCredit(
        val name: String? = null,
        val artist: MusicBrainzArtist? = null
    )

    @Serializable
    private data class MusicBrainzArtist(
        val name: String? = null
    )

    @Serializable
    private data class NetEaseSearchResponse(
        val result: NetEaseSearchResult? = null
    )

    @Serializable
    private data class NetEaseSearchResult(
        val songs: List<NetEaseSong> = emptyList()
    )

    @Serializable
    private data class NetEaseSong(
        val id: Long = 0L,
        val name: String = "",
        val duration: Long = 0L,
        val artists: List<NetEaseArtist> = emptyList(),
        val album: NetEaseAlbum? = null
    )

    @Serializable
    private data class NetEaseArtist(
        val name: String = ""
    )

    @Serializable
    private data class NetEaseAlbum(
        val name: String = ""
    )

    @Serializable
    private data class NetEaseLyricResponse(
        val lrc: NetEaseLyricContent? = null,
        val tlyric: NetEaseLyricContent? = null
    )

    @Serializable
    private data class NetEaseLyricContent(
        val lyric: String? = null
    )

    suspend fun fetchLrcLibExact(
        title: String,
        artist: String,
        album: String,
        durationSec: Int
    ): LyricCandidate? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQuery(title)
        val cleanArtist = if (artist == "未知艺术家") "" else cleanQuery(artist)
        if (cleanTitle.isBlank()) return@withContext null

        val url = buildString {
            append("https://lrclib.net/api/get?")
            append("track_name=").append(encode(cleanTitle))
            if (cleanArtist.isNotBlank()) {
                append("&artist_name=").append(encode(cleanArtist))
            }
            if (album.isNotBlank() && album != "未知专辑" && album != "本地视频") {
                append("&album_name=").append(encode(cleanQuery(album)))
            }
            if (durationSec > 0) {
                append("&duration=").append(durationSec)
            }
        }

        val body = executeGet(url) ?: return@withContext null
        val item = runCatching { json.decodeFromString<LrcLibItem>(body) }.getOrNull() ?: return@withContext null
        if (item.syncedLyrics.isNullOrBlank() && item.plainLyrics.isNullOrBlank()) return@withContext null
        item.toCandidate()
    }

    suspend fun searchLrcLib(query: String): List<LyricCandidate> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val url = "https://lrclib.net/api/search?q=${encode(query.trim())}"
        val body = executeGet(url) ?: return@withContext emptyList()
        val items = runCatching { json.decodeFromString<List<LrcLibItem>>(body) }.getOrDefault(emptyList())
        items.filter { !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() }
            .take(12)
            .map { it.toCandidate() }
    }

    /**
     * 获取在线曲目资料（封面/专辑/年份/流派）。
     * 策略：iTunes 优先 → MusicBrainz + Cover Art Archive 兜底。
     * 搜索词使用清洗后的歌名/歌手，避免"精选/合集/[ID]"等噪声导致匹配失败。
     */
    suspend fun fetchItunesTrackInfo(title: String, artist: String): OnlineTrackInfo? =
        withContext(Dispatchers.IO) {
            val cleanTitle = cleanTrackName(title)
            val cleanArtist = cleanArtistName(artist)
            if (cleanTitle.isBlank()) return@withContext null

            // ---- 源 1：iTunes Search（严格清洗后的歌名）----
            fetchFromItunes(cleanTitle, cleanArtist)?.let { return@withContext it }

            // ---- 源 2：MusicBrainz + Cover Art Archive ----
            fetchFromMusicBrainz(cleanTitle, cleanArtist)?.let { return@withContext it }

            // ---- 源 3：兜底，用"轻度清洗"的原名再试一次 ----
            // 严格清洗会把"精选/合集/金曲"等词连同可检索词一起删掉，
            // 对这类标题用保留噪声词的轻清洗版本重试，命中率明显更高。
            val looseTitle = looseTrackName(title)
            if (looseTitle.isNotBlank() && !looseTitle.equals(cleanTitle, ignoreCase = true)) {
                fetchFromItunes(looseTitle, cleanArtist)?.let { return@withContext it }
            }
            null
        }

    private fun fetchFromItunes(cleanTitle: String, cleanArtist: String): OnlineTrackInfo? {
        val term = listOf(cleanTitle, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")
        if (term.isBlank()) return null

        // 注意：iTunes 中国区(CN)对中文流行乐收录极少，实测"张信哲/周杰伦"均返回 0，
        // 而美国区(US)反而能搜到中文歌曲。因此优先用歌名+歌手原文在 US 区搜索，
        // 并对"本地地区 → US"做回退，兼顾外文与中文曲目。
        val localCode = java.util.Locale.getDefault().country
            .takeIf { it.length == 2 && it.all(Char::isLetter) }
        val countries = listOfNotNull(localCode, "US").distinct()

        var candidates: List<ItunesItem> = emptyList()
        for (country in countries) {
            val url = "https://itunes.apple.com/search?term=${encode(term)}&entity=song&limit=5&country=$country"
            val body = executeGet(url) ?: continue
            candidates = runCatching { json.decodeFromString<ItunesSearchResponse>(body) }
                .getOrNull()?.results.orEmpty()
            if (candidates.isNotEmpty()) break
        }
        if (candidates.isEmpty()) return null

        // 命中校验：歌名需与清洗后的标题有一定重合，避免"王菲精选合集"搜出无关曲目
        val hit = candidates.firstOrNull { result ->
            val candidate = result.trackName?.let { cleanTrackName(it) }.orEmpty()
            candidate.isNotBlank() && (candidate.equals(cleanTitle, ignoreCase = true) ||
                candidate.contains(cleanTitle, ignoreCase = true) ||
                cleanTitle.contains(candidate, ignoreCase = true))
        } ?: candidates.firstOrNull()
        if (hit?.artworkUrl100.isNullOrBlank()) return null

        return OnlineTrackInfo(
            artworkUrl = hit!!.artworkUrl100!!.replace("100x100bb", "600x600bb"),
            albumName = hit.collectionName,
            releaseYear = hit.releaseDate?.take(4),
            genre = hit.primaryGenreName
        )
    }

    /**
     * MusicBrainz 录音搜索 → 取第一条带 release 的封面（Cover Art Archive）。
     * MusicBrainz 要求 User-Agent 含联系方式与版本号，且限速约 1 请求/秒。
     */
    private fun fetchFromMusicBrainz(cleanTitle: String, cleanArtist: String): OnlineTrackInfo? {
        return synchronized(musicBrainzLock) {
            // 遵守 MusicBrainz 约 1 req/s 的限速
            val waitMs = 1100L - (System.currentTimeMillis() - lastMusicBrainzRequestMs)
            if (waitMs > 0) Thread.sleep(waitMs)
            lastMusicBrainzRequestMs = System.currentTimeMillis()

            val term = buildString {
                append("recording:").append('"').append(cleanTitle).append('"')
                if (cleanArtist.isNotBlank()) {
                    append(" AND artist:").append('"').append(cleanArtist).append('"')
                }
            }
            val url = "https://musicbrainz.org/ws/2/recording/?query=${encode(term)}&fmt=json&limit=5"
            val headers = mapOf(
                "User-Agent" to "LumenPlayer/1.3.1 ( https://v.exdnd.com/feiwen/ )"
            )
            val body = executeGet(url, headers) ?: return@synchronized null
            val recordings = runCatching { json.decodeFromString<MusicBrainzResponse>(body) }
                .getOrNull()?.recordings.orEmpty()

            for (recording in recordings) {
                val release = recording.releases?.firstOrNull { it.id?.isNotBlank() == true } ?: continue
                val releaseId = release.id ?: continue
                // Cover Art Archive 提供 500x500 封面；若返回 404 则跳过该 release
                val coverUrl = "https://coverartarchive.org/release/$releaseId/front-500"
                if (!remoteResourceExists(coverUrl, headers)) continue
                return@synchronized OnlineTrackInfo(
                    artworkUrl = coverUrl,
                    albumName = release.title?.takeIf { it.isNotBlank() } ?: recording.title,
                    releaseYear = release.date?.take(4),
                    genre = null
                )
            }
            null
        }
    }

    /** 探测远程封面是否可用（HEAD 请求），避免把 404 链接写进缓存。 */
    private fun remoteResourceExists(url: String, headers: Map<String, String>): Boolean {
        return runCatching {
            val builder = Request.Builder().url(url).head()
            headers.forEach { (k, v) -> builder.header(k, v) }
            client.newCall(builder.build()).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun LrcLibItem.toCandidate() = LyricCandidate(
        id = "lrclib_$id",
        title = trackName,
        artist = artistName,
        album = albumName,
        durationSec = duration,
        source = "LRCLIB",
        syncedLrc = syncedLyrics,
        plainLyrics = plainLyrics,
        translatedLrc = null
    )

    private fun executeGet(url: String, headers: Map<String, String> = emptyMap()): String? {
        return runCatching {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", "LumenPlayer/1.0 (Android)")
            headers.forEach { (k, v) -> builder.header(k, v) }
            client.newCall(builder.build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    private fun cleanQuery(raw: String): String {
        return raw.replace(Regex("""\[[^\]]*]|\([^)]*\)|【[^】]*】"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * 清洗歌名：去除音质/合集/编号等噪声，尽可能还原真实曲名。
     * 对无法还原的合集名（如"精选【王菲】经典合集"），宁可返回较完整的原始片段，
     * 也不要过度清洗成单字导致搜索失败。
     */
    fun cleanTrackName(raw: String): String {
        var s = raw.trim()
        // 去文件扩展名
        s = s.replace(Regex("""\.(mp3|m4a|flac|wav|aac|ogg|wma|opus)$""", RegexOption.IGNORE_CASE), "")
        // 去 emoji 与其他符号（保留中日韩文字、字母、数字、空白）
        s = s.replace(Regex("""[^\p{L}\p{N}\s\-—–_]"""), " ")
        // 去方括号/圆括号/书名号内容（编号、音质、来源）
        s = s.replace(Regex("""\[[^\]]*]|\([^)]*\)|【[^】]*】|（[^）]*）|〔[^〕]*〕"""), " ")
        // 若含 "歌手 - 歌名" 结构，取右侧（歌名通常在连字符之后）
        val parts = s.split(Regex("""\s*[-—–_]\s*""")).filter { it.isNotBlank() }
        if (parts.size >= 2) {
            s = parts.last()
        }
        // 去常见噪声词（中英文）
        s = s.replace(Regex("""高品质|高音质|无损|精选|合集|经典|好听|音乐|歌曲|资源|下载|独家|珍藏|最新版|全集的?|怀旧|金曲|串烧|全网|最|的|dj|DJ|纯音乐|伴奏|现场版|live|Live|现场|remix|Remix|翻唱|cover|Cover|mp3|flac|320k?bps?|128k?bps?|BGM|bgm|Best|Songs|of|OF"""), " ")
        s = s.replace(Regex("""\s+"""), " ").trim()
        // 过度清洗保护：结果过短（≤1 字符）时回退到去括号+去emoji的原始片段
        if (s.length <= 1) {
            val fallback = raw.trim()
                .replace(Regex("""\.(mp3|m4a|flac|wav)$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
                .replace(Regex("""\[[^\]]*]|\([^)]*\)|【[^】]*】"""), " ")
                .replace(Regex("""\s+"""), " ").trim()
            if (fallback.length > s.length) s = fallback
        }
        return s
    }

    /**
     * 轻度清洗：只去扩展名、符号与括号内容，保留"精选/合集"等词。
     * 用于严格清洗失败后的兜底搜索。
     */
    fun looseTrackName(raw: String): String {
        var s = raw.trim()
        s = s.replace(Regex("""\.(mp3|m4a|flac|wav|aac|ogg|wma|opus)$""", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
        s = s.replace(Regex("""\[[^\]]*]|\([^)]*\)|【[^】]*】|（[^）]*）"""), " ")
        return s.replace(Regex("""\s+"""), " ").trim()
    }

    /** 清洗歌手名：去除"未知艺术家"、噪声词与括号内容。 */
    fun cleanArtistName(raw: String): String {
        if (raw.isBlank() || raw == "未知艺术家") return ""
        var s = cleanQuery(raw)
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
        s = s.replace(Regex("""高品质|精选|合集|音乐|官方|official|Official"""), " ").trim()
        return s.replace(Regex("""\s+"""), " ").trim()
    }

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")
}
