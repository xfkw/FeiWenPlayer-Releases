package com.lumen.player.domain.analyzer

import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.ui.i18n.t

/** 单曲资料健康状态（对应智能识别方案的 A/B/C/D 分类）。 */
enum class MediaHealthState {
    /** A 资料完整 */
    COMPLETE,

    /** B 缺少封面 */
    MISSING_ARTWORK,

    /** C 缺少歌词 */
    MISSING_LYRICS,

    /** D 标签异常（乱码 / 纯数字 / 合集长名 / 空标签） */
    ABNORMAL_TAGS
}

data class MediaHealthEntry(
    val item: MediaItemModel,
    val state: MediaHealthState,
    val reasons: List<String>
)

data class MediaHealthReport(
    val total: Int = 0,
    val complete: Int = 0,
    val missingArtwork: Int = 0,
    val missingLyrics: Int = 0,
    val abnormalTags: Int = 0,
    /** 需要处理的歌曲（不含资料完整的），按严重程度排序 */
    val entries: List<MediaHealthEntry> = emptyList()
) {
    val needsAttention: Int get() = missingArtwork + missingLyrics + abnormalTags
}

/**
 * 资料健康度分析器。
 *
 * 设计说明：本版为"实时计算版"，直接基于当前媒体库列表推导状态，不写入数据库，
 * 因此不涉及 Room 迁移，也不会改动任何原始文件。后续若需要跨会话保留检测记录，
 * 再补 ScanRecord 表即可。
 */
object MediaHealthAnalyzer {

    /** 合集 / 音质 / 来源类噪声词，命中且标题较长时判定为t("标签不可靠")。 */
    private val noiseWords = Regex(
        "精选|合集|串烧|金曲|无损|高品质|高音质|车载|抖音|热门|网络歌曲|歌单|BGM|bgm|Best\\s*Songs|Playlist|Full\\s*Album|DJ|dj"
    )

    private val hexIdPattern = Regex("^[0-9a-fA-F]{6,}$")

    fun analyze(
        items: List<MediaItemModel>,
        artworkVerifiedIds: Set<String>,
        lyricCachedIds: Set<String>
    ): MediaHealthReport {
        var complete = 0
        var missingArtwork = 0
        var missingLyrics = 0
        var abnormalTags = 0
        val entries = ArrayList<MediaHealthEntry>()

        for (item in items) {
            if (item.isVideo) continue

            val reasons = tagAnomalyReasons(item)
            // 只有"已验证可用"（内嵌已提取 / 在线已探测 / 本地缩略图已确认可解码）
            // 才算有封面；MediaStore 的 albumart URI 经常是失效链接，不能作为依据。
            val hasArtwork = item.id in artworkVerifiedIds
            val hasLyrics = item.id in lyricCachedIds

            val state = when {
                reasons.isNotEmpty() -> MediaHealthState.ABNORMAL_TAGS
                !hasArtwork -> MediaHealthState.MISSING_ARTWORK
                !hasLyrics -> MediaHealthState.MISSING_LYRICS
                else -> MediaHealthState.COMPLETE
            }

            when (state) {
                MediaHealthState.COMPLETE -> complete++
                MediaHealthState.MISSING_ARTWORK -> {
                    missingArtwork++
                    entries += MediaHealthEntry(item, state, listOf(t("无可用封面")))
                }
                MediaHealthState.MISSING_LYRICS -> {
                    missingLyrics++
                    entries += MediaHealthEntry(item, state, listOf(t("无歌词")))
                }
                MediaHealthState.ABNORMAL_TAGS -> {
                    abnormalTags++
                    entries += MediaHealthEntry(item, state, reasons)
                }
            }
        }

        // 严重程度：标签异常 > 缺封面 > 缺歌词
        val sorted = entries.sortedBy { entry ->
            when (entry.state) {
                MediaHealthState.ABNORMAL_TAGS -> 0
                MediaHealthState.MISSING_ARTWORK -> 1
                MediaHealthState.MISSING_LYRICS -> 2
                MediaHealthState.COMPLETE -> 3
            }
        }

        return MediaHealthReport(
            total = items.count { !it.isVideo },
            complete = complete,
            missingArtwork = missingArtwork,
            missingLyrics = missingLyrics,
            abnormalTags = abnormalTags,
            entries = sorted
        )
    }

    /** 返回标签异常原因；为空表示标签可用。 */
    private fun tagAnomalyReasons(item: MediaItemModel): List<String> {
        val title = item.title.trim()
        val reasons = ArrayList<String>(2)

        when {
            title.isBlank() || title == t("未知曲目") || title == t("本地视频") -> reasons += t("标题缺失")
            title.all { it.isDigit() } -> reasons += t("标题为纯数字编号")
            hexIdPattern.matches(title) -> reasons += t("标题为无意义编号")
            title.contains('\uFFFD') -> reasons += t("标题含乱码字符")
            title.any { it.code in 0x80..0x9F } -> reasons += t("标题疑似编码错误")
            title.length > 42 -> reasons += t("标题为合集长名")
            noiseWords.containsMatchIn(title) && title.length > 14 -> reasons += t("标题含合集/音质噪声词")
        }

        if (item.artist == t("未知艺术家") && reasons.isEmpty()) {
            reasons += t("歌手信息缺失")
        }

        return reasons
    }
}
