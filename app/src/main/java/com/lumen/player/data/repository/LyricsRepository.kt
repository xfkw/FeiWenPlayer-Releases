package com.lumen.player.data.repository

import com.lumen.player.data.local.CachedLyricsEntity
import com.lumen.player.data.local.CachedMetadataEntity
import com.lumen.player.data.local.LyricsCacheDao
import com.lumen.player.data.local.MediaScanner
import com.lumen.player.data.local.MetadataCacheDao
import com.lumen.player.data.remote.OnlineMetadataClient
import com.lumen.player.domain.model.LyricCandidate
import com.lumen.player.domain.model.LyricsDocument
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.domain.model.OnlineTrackInfo
import com.lumen.player.domain.parser.LrcParser

class LyricsRepository(
    private val mediaScanner: MediaScanner,
    private val lyricsCacheDao: LyricsCacheDao,
    private val metadataCacheDao: MetadataCacheDao,
    private val remoteClient: OnlineMetadataClient
) {
    /**
     * 四级歌词获取策略：L0 本地 .lrc -> L1 Room 缓存 -> L2 LRCLIB + 网易云异步补全
     */
    suspend fun loadLyricsForTrack(
        item: MediaItemModel,
        allowOnlineFetch: Boolean
    ): LyricsDocument {
        // L0: 本地同目录同名 .lrc
        val localLrc = mediaScanner.findSidecarLrc(item)
        if (!localLrc.isNullOrBlank()) {
            val cachedOffset = lyricsCacheDao.getByMediaId(item.id)?.offsetMs ?: 0L
            return LrcParser.parse(
                mediaId = item.id,
                rawLrc = localLrc,
                source = "本地 LRC",
                persistedOffsetMs = cachedOffset
            )
        }

        // L1: Room 本地缓存
        val cached = lyricsCacheDao.getByMediaId(item.id)
        if (cached != null && cached.rawLrc.isNotBlank()) {
            return LrcParser.parse(
                mediaId = item.id,
                rawLrc = cached.rawLrc,
                translatedLrc = cached.translatedLrc,
                source = cached.source,
                persistedOffsetMs = cached.offsetMs
            )
        }

        if (!allowOnlineFetch) {
            return emptyDoc(item.id)
        }

        // L2a: 优先 LRCLIB 精准匹配
        val durationSec = (item.durationMs / 1000L).toInt()
        val lrcLibHit = remoteClient.fetchLrcLibExact(
            title = item.title,
            artist = item.artist,
            album = item.album,
            durationSec = durationSec
        )

        val likelyCjk = containsCjk(item.title) || containsCjk(item.artist)

        // 若是中文/日韩曲目或 LRCLIB 未命中，回退或补充查询网易云（含翻译）
        val netEaseHit = if (lrcLibHit == null || !lrcLibHit.isSynced || likelyCjk) {
            val q = buildSearchQuery(item)
            remoteClient.searchNetEaseLyrics(q, item.durationMs).firstOrNull()
        } else null

        val chosen: LyricCandidate? = when {
            netEaseHit != null && !netEaseHit.translatedLrc.isNullOrBlank() -> netEaseHit
            lrcLibHit != null && lrcLibHit.isSynced -> lrcLibHit
            netEaseHit != null -> netEaseHit
            lrcLibHit != null -> lrcLibHit
            else -> remoteClient.searchLrcLib(buildSearchQuery(item)).firstOrNull()
        }

        if (chosen != null) {
            val raw = chosen.syncedLrc ?: chosen.plainLyrics.orEmpty()
            if (raw.isNotBlank()) {
                lyricsCacheDao.upsert(
                    CachedLyricsEntity(
                        mediaId = item.id,
                        rawLrc = raw,
                        translatedLrc = chosen.translatedLrc,
                        source = chosen.source,
                        offsetMs = 0L
                    )
                )
                return LrcParser.parse(
                    mediaId = item.id,
                    rawLrc = raw,
                    translatedLrc = chosen.translatedLrc,
                    source = chosen.source
                )
            }
        }

        return emptyDoc(item.id)
    }

    suspend fun searchCandidates(query: String, durationMs: Long): List<LyricCandidate> {
        val lrcLib = remoteClient.searchLrcLib(query)
        val netEase = remoteClient.searchNetEaseLyrics(query, durationMs)
        return netEase + lrcLib
    }

    suspend fun applyCandidate(mediaId: String, candidate: LyricCandidate): LyricsDocument {
        val raw = candidate.syncedLrc ?: candidate.plainLyrics.orEmpty()
        lyricsCacheDao.upsert(
            CachedLyricsEntity(
                mediaId = mediaId,
                rawLrc = raw,
                translatedLrc = candidate.translatedLrc,
                source = candidate.source,
                offsetMs = 0L
            )
        )
        return LrcParser.parse(
            mediaId = mediaId,
            rawLrc = raw,
            translatedLrc = candidate.translatedLrc,
            source = candidate.source
        )
    }

    suspend fun updateLyricsOffset(mediaId: String, currentDoc: LyricsDocument, newOffsetMs: Long): LyricsDocument {
        val existing = lyricsCacheDao.getByMediaId(mediaId)
        if (existing != null) {
            lyricsCacheDao.updateOffset(mediaId, newOffsetMs)
        } else if (currentDoc.rawLrc.isNotBlank()) {
            lyricsCacheDao.upsert(
                CachedLyricsEntity(
                    mediaId = mediaId,
                    rawLrc = currentDoc.rawLrc,
                    translatedLrc = null,
                    source = currentDoc.source,
                    offsetMs = newOffsetMs
                )
            )
        }
        return currentDoc.copy(offsetMs = newOffsetMs)
    }

    suspend fun fetchAndCacheTrackInfo(
        item: MediaItemModel,
        allowOnlineFetch: Boolean
    ): OnlineTrackInfo? {
        val cached = metadataCacheDao.getByMediaId(item.id)
        if (cached != null) {
            return OnlineTrackInfo(
                artworkUrl = cached.artworkUrl,
                albumName = cached.albumName,
                releaseYear = cached.releaseYear,
                genre = cached.genre
            )
        }
        if (!allowOnlineFetch || item.isVideo) return null

        val fetched = remoteClient.fetchItunesTrackInfo(item.title, item.artist) ?: return null
        metadataCacheDao.upsert(
            CachedMetadataEntity(
                mediaId = item.id,
                artworkUrl = fetched.artworkUrl,
                albumName = fetched.albumName,
                releaseYear = fetched.releaseYear,
                genre = fetched.genre
            )
        )
        return fetched
    }

    suspend fun clearOnlineCaches() {
        lyricsCacheDao.clearAll()
        metadataCacheDao.clearAll()
    }

    private fun buildSearchQuery(item: MediaItemModel): String {
        val artist = if (item.artist == "未知艺术家") "" else item.artist
        return listOf(item.title, artist).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun containsCjk(text: String): Boolean {
        return text.any { ch ->
            ch in '\u4E00'..'\u9FFF' || ch in '\u3040'..'\u30FF' || ch in '\uAC00'..'\uD7AF'
        }
    }

    private fun emptyDoc(mediaId: String) = LyricsDocument(
        mediaId = mediaId,
        lines = emptyList(),
        isSynced = false,
        source = "未匹配"
    )
}
