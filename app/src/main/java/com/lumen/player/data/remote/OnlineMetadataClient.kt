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

    suspend fun fetchItunesTrackInfo(title: String, artist: String): OnlineTrackInfo? =
        withContext(Dispatchers.IO) {
            val cleanTitle = cleanQuery(title)
            val cleanArtist = if (artist == "未知艺术家") "" else cleanQuery(artist)
            val term = listOf(cleanTitle, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")
            if (term.isBlank()) return@withContext null

            val countryCode = java.util.Locale.getDefault().country
                .takeIf { it.length == 2 && it.all(Char::isLetter) }
                ?: "US"
            val url = "https://itunes.apple.com/search?term=${encode(term)}&entity=song&limit=3&country=$countryCode"
            val body = executeGet(url)
            val hit = body?.let {
                runCatching { json.decodeFromString<ItunesSearchResponse>(it) }.getOrNull()?.results?.firstOrNull()
            }
            if (hit != null && !hit.artworkUrl100.isNullOrBlank()) {
                OnlineTrackInfo(
                    artworkUrl = hit.artworkUrl100.replace("100x100bb", "600x600bb"),
                    albumName = hit.collectionName,
                    releaseYear = hit.releaseDate?.take(4),
                    genre = hit.primaryGenreName
                )
            } else {
                null
            }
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

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")
}
