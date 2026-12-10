package com.lumen.player.data.repository

import android.content.Context
import com.lumen.player.ui.i18n.t
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.lumen.player.data.local.CachedMetadataEntity
import com.lumen.player.data.local.EmbeddedArtworkExtractor
import com.lumen.player.data.local.MetadataCacheDao
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.domain.parser.ColorExtractor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * 封面批量补全服务：
 * - 检测每首本地歌曲是否已有可解码封面（内嵌 / 缓存），缺的才联网补全
 * - 结果写入 metadataCacheDao，媒体库 Flow 会自动回填列表
 * - 支持手动一键补全与冷启动后台增量补全，带并发限流与节流
 */
class ArtworkBackfillService(
    private val context: Context,
    private val mediaRepository: MediaRepository,
    private val metadataCacheDao: MetadataCacheDao,
    private val lyricsRepository: LyricsRepository,
    private val colorExtractor: ColorExtractor,
    private val embeddedArtwork: EmbeddedArtworkExtractor,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    data class Progress(
        val running: Boolean = false,
        val total: Int = 0,
        val done: Int = 0,
        val filled: Int = 0,
        /** 从文件内嵌 APIC 直接提取成功的数量（零网络） */
        val localFilled: Int = 0,
        val skipped: Int = 0,
        val failed: Int = 0,
        val message: String = ""
    )

    private val _progress = MutableStateFlow(Progress())
    val progress: StateFlow<Progress> = _progress.asStateFlow()

    private var job: Job? = null

    /** 是否有可用网络（后台补全避免无网络时空跑）。 */
    private fun hasNetwork(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    /**
     * 批量补全封面。
     * @param ignoreCache 为 true 时忽略t("已有在线缓存")判断（手动全量重试）。
     * @param onlyMissing 为 true 时跳过本地已有内嵌封面的歌曲（后台增量默认只补缺的）。
     */
    fun start(
        ignoreCache: Boolean = false,
        onlyMissing: Boolean = true,
        onFinished: ((Progress) -> Unit)? = null
    ) {
        if (_progress.value.running) return
        job = kotlinx.coroutines.CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            runBackfill(ignoreCache, onlyMissing)
            onFinished?.invoke(_progress.value)
        }
    }

    private suspend fun runBackfill(ignoreCache: Boolean, onlyMissing: Boolean) = withContext(ioDispatcher) {
        if (!hasNetwork()) {
            _progress.value = Progress(message = t("无网络，跳过封面补全"))
            return@withContext
        }

        val all = mediaRepository.audioSnapshot().filter { !it.isVideo }
        // 已有在线封面缓存的跳过（除非强制重试）
        val cachedIds = if (ignoreCache) {
            emptySet()
        } else {
            metadataCacheDao.observeAll().first().map { it.mediaId }.toSet()
        }
        val candidates = all.filterNot { it.id in cachedIds }

        _progress.value = Progress(running = true, total = candidates.size)

        if (candidates.isEmpty()) {
            _progress.value = Progress(message = t("封面已全部补全"))
            return@withContext
        }

        val permit = Semaphore(3) // 并发上限，避免请求风暴
        var done = 0
        var filled = 0
        var localFilled = 0
        var skipped = 0
        var failed = 0

        supervisorScope {
            candidates.chunked(12).forEach { batch ->
                batch.map { item ->
                    async {
                        permit.withPermit {
                            when (val result = processOne(item, onlyMissing)) {
                                Result.LOCAL_FILLED -> {
                                    localFilled++
                                    filled++
                                }
                                Result.FILLED -> filled++
                                Result.SKIPPED -> skipped++
                                Result.FAILED -> failed++
                            }
                            done++
                            _progress.value = _progress.value.copy(
                                done = done,
                                filled = filled,
                                localFilled = localFilled,
                                skipped = skipped,
                                failed = failed,
                                message = t("补全中 %s/%s · 已补 %s（内嵌 %s）", done, candidates.size, filled, localFilled)
                            )
                        }
                    }
                }.awaitAll()
                // 批次间短暂间隔，降低对公开服务的压力
                delay(300L)
            }
        }

        _progress.value = _progress.value.copy(
            running = false,
            message = t("完成：新补 %s 张（内嵌 %s）· 跳过 %s · 失败 %s", filled, localFilled, skipped, failed)
        )
    }

    private enum class Result { LOCAL_FILLED, FILLED, SKIPPED, FAILED }

    private suspend fun processOne(item: MediaItemModel, onlyMissing: Boolean): Result {
        return try {
            // 1) 已有可解码封面（MediaStore 缩略图或上次补全结果）→ 跳过，不必联网
            if (onlyMissing && !item.artworkUri.isNullOrBlank()) {
                val (_, hasLocalArt) = colorExtractor.extractWithStatus(item.artworkUri, item.artworkUri)
                if (hasLocalArt) {
                    // 记录"已验证"状态，供修复中心统计使用（不改变封面来源）
                    metadataCacheDao.upsert(
                        CachedMetadataEntity(
                            mediaId = item.id,
                            artworkUrl = item.artworkUri,
                            albumName = null,
                            releaseYear = null,
                            genre = null
                        )
                    )
                    return Result.SKIPPED
                }
            }
            // 2) L0：直接读文件内嵌 APIC 封面（零网络、命中率最高）
            val embedded = embeddedArtwork.extract(item.id, item.uri, item.filePath)
            if (!embedded.isNullOrBlank()) {
                metadataCacheDao.upsert(
                    CachedMetadataEntity(
                        mediaId = item.id,
                        artworkUrl = embedded,
                        albumName = null,
                        releaseYear = null,
                        genre = null
                    )
                )
                return Result.LOCAL_FILLED
            }
            // 3) 联网补全（复用现有清洗 + iTunes/MusicBrainz 策略）
            val info = lyricsRepository.fetchTrackInfoFromRemote(item)
            if (info?.artworkUrl.isNullOrBlank()) return Result.FAILED
            metadataCacheDao.upsert(
                CachedMetadataEntity(
                    mediaId = item.id,
                    artworkUrl = info!!.artworkUrl,
                    albumName = info.albumName,
                    releaseYear = info.releaseYear,
                    genre = info.genre
                )
            )
            Result.FILLED
        } catch (_: Throwable) {
            Result.FAILED
        }
    }

    /** 取消当前补全任务。 */
    fun cancel() {
        job?.cancel()
        job = null
        _progress.value = _progress.value.copy(running = false, message = t("已取消"))
    }
}
