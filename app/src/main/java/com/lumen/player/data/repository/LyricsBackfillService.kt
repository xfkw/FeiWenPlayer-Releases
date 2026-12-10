package com.lumen.player.data.repository

import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.ui.i18n.t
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
 * 歌词批量补全服务：
 * - 只处理t("尚无歌词缓存")的本地歌曲
 * - 复用 LyricsRepository 的四级策略，但搜索词使用清洗后的歌曲身份
 * - 带命中校验，匹配不到不会写入缓存，避免错误歌词被永久保存
 */
class LyricsBackfillService(
    private val mediaRepository: MediaRepository,
    private val lyricsRepository: LyricsRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    data class Progress(
        val running: Boolean = false,
        val total: Int = 0,
        val done: Int = 0,
        val filled: Int = 0,
        val failed: Int = 0,
        val message: String = ""
    )

    private val _progress = MutableStateFlow(Progress())
    val progress: StateFlow<Progress> = _progress.asStateFlow()

    private var job: Job? = null

    /**
     * 开始批量补全歌词。
     * @param limit 单次最多处理多少首，避免一次跑太久。
     */
    fun start(limit: Int = 300, onFinished: ((Progress) -> Unit)? = null) {
        if (_progress.value.running) return
        job = kotlinx.coroutines.CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            runBackfill(limit)
            onFinished?.invoke(_progress.value)
        }
    }

    private suspend fun runBackfill(limit: Int) = withContext(ioDispatcher) {
        val cachedIds = runCatching { lyricsRepository.cachedLyricIds.first() }.getOrDefault(emptySet())
        val candidates = mediaRepository.audioSnapshot()
            .filter { !it.isVideo && !it.isRemote && it.id !in cachedIds }
            .take(limit.coerceAtLeast(1))

        if (candidates.isEmpty()) {
            _progress.value = Progress(message = t("歌词已全部补全"))
            return@withContext
        }

        _progress.value = Progress(running = true, total = candidates.size)

        val permit = Semaphore(2) // LRCLIB 友好并发
        var done = 0
        var filled = 0
        var failed = 0

        supervisorScope {
            candidates.chunked(10).forEach { batch ->
                batch.map { item ->
                    async {
                        permit.withPermit {
                            val ok = runCatching { lyricsRepository.backfillLyrics(item) }.getOrDefault(false)
                            if (ok) filled++ else failed++
                            done++
                            _progress.value = _progress.value.copy(
                                done = done,
                                filled = filled,
                                failed = failed,
                                message = t("匹配歌词中 %s/%s · 已补 %s", done, candidates.size, filled)
                            )
                        }
                    }
                }.awaitAll()
                delay(400L)
            }
        }

        _progress.value = _progress.value.copy(
            running = false,
            message = t("完成：新补 %s 首 · 未匹配 %s 首", filled, failed)
        )
    }

    fun cancel() {
        job?.cancel()
        job = null
        _progress.value = _progress.value.copy(running = false, message = t("已取消"))
    }
}
