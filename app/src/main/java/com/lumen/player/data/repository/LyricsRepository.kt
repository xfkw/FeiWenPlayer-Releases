package com.lumen.player.data.repository

import com.lumen.player.data.local.CachedLyricsEntity
import com.lumen.player.ui.i18n.t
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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
                source = t("本地 LRC"),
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

        // L2: 从开放歌词库 LRCLIB 匹配同步或纯文本歌词
        // 关键改动：用"清洗后的身份"搜索，而不是原始合集名/乱码名。
        // 例如「张信哲金曲精选🎤张信哲最好听的歌」直接用原名查询永远 0 结果，
        // 清洗成「张信哲 / Jeff Chang」后才有机会命中。
        val searchTitle = remoteClient.cleanTrackName(item.title).ifBlank { item.title }
        val searchArtist = remoteClient.cleanArtistName(item.artist)
        val durationSec = (item.durationMs / 1000L).toInt()
        val lrcLibHit = remoteClient.fetchLrcLibExact(
            title = searchTitle,
            artist = searchArtist,
            album = item.album,
            durationSec = durationSec
        )

        var chosen: LyricCandidate? = if (lrcLibHit != null && isAcceptable(lrcLibHit, item)) {
            lrcLibHit
        } else {
            remoteClient.searchLrcLib(buildSearchQuery(searchTitle, searchArtist))
                .firstOrNull { isAcceptable(it, item) }
        }

        // 兜底：严格清洗失败时，用保留噪声词的轻清洗歌名再搜一次
        if (chosen == null) {
            val looseTitle = remoteClient.looseTrackName(item.title)
            if (looseTitle.isNotBlank() && !looseTitle.equals(searchTitle, ignoreCase = true)) {
                chosen = remoteClient.searchLrcLib(buildSearchQuery(looseTitle, searchArtist))
                    .firstOrNull { isAcceptable(it, item) }
            }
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
        return remoteClient.searchLrcLib(query)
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

        val fetched = fetchTrackInfoFromRemote(item) ?: return null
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

    /** 纯联网获取曲目资料（iTunes → MusicBrainz），不读写缓存。供批量补全服务调用。 */
    suspend fun fetchTrackInfoFromRemote(item: MediaItemModel): OnlineTrackInfo? {
        if (item.isVideo) return null
        return remoteClient.fetchItunesTrackInfo(item.title, item.artist)
    }

    /** 已有歌词缓存的媒体 ID 集合，供"资料健康度"统计使用。 */
    val cachedLyricIds: Flow<Set<String>> = lyricsCacheDao.observeCachedIds()
        .map { it.toSet() }

    /**
     * 为单曲补全歌词（已有缓存则跳过）。
     * 返回是否新补到了歌词。供批量修复服务与修复中心调用。
     */
    suspend fun backfillLyrics(item: MediaItemModel): Boolean {
        if (item.isVideo || item.isRemote) return false
        val cached = lyricsCacheDao.getByMediaId(item.id)
        if (cached != null && cached.rawLrc.isNotBlank()) return false
        val doc = loadLyricsForTrack(item, allowOnlineFetch = true)
        return doc.lines.isNotEmpty()
    }

    suspend fun clearOnlineCaches() {
        lyricsCacheDao.clearAll()
        metadataCacheDao.clearAll()
    }

    /**
     * 命中校验：避免把错误歌词写进永久缓存。
     *
     * 注意：本地曲库常见"剪辑版/试听片段"（十几秒），时长与正式版差很多，
     * 因此不能用时长做唯一硬门槛——歌名完全一致时直接认为可信，
     * 只有歌名不完全一致时才用时长相符或歌名互相包含来兜底。
     */
    private fun isAcceptable(candidate: LyricCandidate, item: MediaItemModel): Boolean {
        if (candidate.syncedLrc.isNullOrBlank() && candidate.plainLyrics.isNullOrBlank()) return false

        val candidateTitle = remoteClient.cleanTrackName(candidate.title)
        val itemTitle = remoteClient.cleanTrackName(item.title)

        // 1) 歌名完全一致：可信（即使本地是剪辑片段、时长对不上）
        if (candidateTitle.isNotBlank() && candidateTitle.equals(itemTitle, ignoreCase = true)) {
            return true
        }

        // 2) 时长接近（相差 6 秒内）：可信
        val itemSec = item.durationMs / 1000L
        val candSec = candidate.durationSec
        if (itemSec > 0L && candSec > 0.0) {
            if (kotlin.math.abs(candSec - itemSec.toDouble()) <= 6.0) return true
        }

        // 3) 歌名互相包含（如"晴天(女版)"对"晴天"）
        if (candidateTitle.isBlank() || itemTitle.isBlank()) return false
        return candidateTitle.contains(itemTitle, ignoreCase = true) ||
            itemTitle.contains(candidateTitle, ignoreCase = true)
    }

    private fun buildSearchQuery(title: String, artist: String): String {
        return listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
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
        source = t("未匹配")
    )
}
