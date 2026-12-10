package com.lumen.player.domain.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class MediaItemModel(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val folderName: String,
    val folderPath: String,
    val mimeType: String,
    val formatBadge: String,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val isVideo: Boolean = false,
    val dateAddedSec: Long = 0L,
    val artworkUri: String? = null,
    val filePath: String? = null,
    /** 远端（家庭 NAS / WebDAV）媒体：无本地文件，禁止本地文件删除与 sidecar 字幕查找 */
    val isRemote: Boolean = false
) {
    val audioSpecLabel: String
        get() = buildString {
            append(formatBadge)
            if (!isVideo && sampleRateHz > 0) {
                val khz = if (sampleRateHz % 1000 == 0) {
                    "${sampleRateHz / 1000}kHz"
                } else {
                    String.format("%.1fkHz", sampleRateHz / 1000f)
                }
                append(" · ")
                append(khz)
            } else if (isVideo && width > 0 && height > 0) {
                append(" · ${width}×${height}")
            }
        }
}

@Immutable
data class WordToken(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val text: String
)

@Immutable
data class LyricsLine(
    val startTimeMs: Long,
    val text: String,
    val translation: String? = null,
    val wordTokens: List<WordToken> = emptyList()
)

@Immutable
data class LyricsDocument(
    val mediaId: String,
    val lines: List<LyricsLine>,
    val isSynced: Boolean,
    val source: String,
    val offsetMs: Long = 0L,
    val rawLrc: String = ""
) {
    val hasTranslation: Boolean
        get() = lines.any { !it.translation.isNullOrBlank() }
}

@Immutable
data class LyricCandidate(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Double,
    val source: String,
    val syncedLrc: String?,
    val plainLyrics: String?,
    val translatedLrc: String? = null
) {
    val isSynced: Boolean get() = !syncedLrc.isNullOrBlank()
}

@Immutable
data class OnlineTrackInfo(
    val artworkUrl: String? = null,
    val albumName: String? = null,
    val releaseYear: String? = null,
    val genre: String? = null
)

@Immutable
data class FluidPalette(
    val primary: Color = Color(0xFF284D85),
    val accent: Color = Color(0xFFF5A65B),
    val secondary: Color = Color(0xFF7B4B7A),
    val deepBase: Color = Color(0xFF0A0E17)
) {
    companion object {
        val Default = FluidPalette()
    }
}

enum class AppThemeStyle(val displayName: String, val subtitle: String) {
    /** 轻奢浅色（默认）：暖雾白 + 低饱和灰紫，明亮通透 */
    LUXURY_LIGHT("轻奢浅色", "暖雾白 · 低饱和灰紫"),
    /** 轻奢深色：石墨灰 + 柔雾紫，克制通透 */
    LUXURY_DARK("轻奢深色", "石墨灰 · 柔雾紫"),
    IPOD_MINIMAL("经典随身听", "纯黑精工极简 · 玫瑰红"),
    APPLE_LIQUID_GLASS("液态玻璃", "高折射悬浮胶囊 · 极光模糊"),
    GOOGLE_M3("动态暖调", "自适应暖色 · 波浪几何"),
    MICROSOFT_FLUENT("云母高光", "磨砂云母 · 1px 细腻高光"),
    BYTEDANCE_SODA("电光霓虹", "纯黑高对比 · 电光青律动")
}

enum class IslandState {
    HIDDEN,
    COMPACT,
    EXPANDED,
    FULLSCREEN
}

enum class RepeatMode {
    ALL,
    ONE,
    OFF
}

enum class LibraryLayoutMode(val label: String) {
    CLASSIC("经典列表"),
    COMPACT("紧凑列表"),
    GRID("双列封面")
}

enum class LibrarySortBy(val label: String) {
    TITLE("歌名"),
    PLAY_COUNT("播放次数"),
    DATE_ADDED("最近添加"),
    DURATION("时长"),
    ARTIST("歌手"),
    FOLDER("文件夹")
}

@Immutable
data class PlaylistModel(
    val id: Long,
    val name: String,
    val itemIds: List<String> = emptyList(),
    val createdAt: Long = 0L
)
