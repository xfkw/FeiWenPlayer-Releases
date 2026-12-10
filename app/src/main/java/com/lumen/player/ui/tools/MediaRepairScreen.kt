package com.lumen.player.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.data.repository.ArtworkBackfillService
import com.lumen.player.data.repository.LyricsBackfillService
import com.lumen.player.domain.analyzer.MediaHealthAnalyzer
import com.lumen.player.domain.analyzer.MediaHealthState
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.island.AdaptiveTopHeader
import com.lumen.player.ui.island.CutoutIslandSpec
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens

private enum class RepairFilter {
    ALL,
    ABNORMAL,
    NO_ART,
    NO_LYRIC;

    // 文案在渲染时取，避免枚举初始化时锁定语言
    val label: String get() = t(
        when (this) {
            ALL -> t("全部")
            ABNORMAL -> t("标签异常")
            NO_ART -> t("缺封面")
            NO_LYRIC -> t("缺歌词")
        }
    )
}

/**
 * 本地音乐智能修复中心。
 *
 * 设计原则：
 * - 只读展示 + 触发补全，绝不修改原始文件，也不干预 Media3 播放
 * - 统计与列表均为实时计算，不写入数据库
 * - 状态色只做小面积语义色，不铺大面积鲜艳色
 */
@Composable
fun MediaRepairScreen(
    cutoutSpec: CutoutIslandSpec,
    audioItems: List<MediaItemModel>,
    artworkVerifiedIds: Set<String>,
    lyricCachedIds: Set<String>,
    artworkProgress: ArtworkBackfillService.Progress,
    lyricsProgress: LyricsBackfillService.Progress,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onRepairArtwork: () -> Unit,
    onRepairLyrics: () -> Unit,
    onPlay: (MediaItemModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    var filter by remember { mutableStateOf(RepairFilter.ALL) }

    val report = remember(audioItems, artworkVerifiedIds, lyricCachedIds) {
        MediaHealthAnalyzer.analyze(audioItems, artworkVerifiedIds, lyricCachedIds)
    }

    val visibleEntries = remember(report, filter) {
        when (filter) {
            RepairFilter.ALL -> report.entries
            RepairFilter.ABNORMAL -> report.entries.filter { it.state == MediaHealthState.ABNORMAL_TAGS }
            RepairFilter.NO_ART -> report.entries.filter { it.state == MediaHealthState.MISSING_ARTWORK }
            RepairFilter.NO_LYRIC -> report.entries.filter { it.state == MediaHealthState.MISSING_LYRICS }
        }
    }

    val busy = artworkProgress.running || lyricsProgress.running

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
    ) {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AdaptiveTopHeader(
                spec = cutoutSpec,
                leading = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(tokens.subtleFill)
                                .bouncyClickable { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = t("返回"),
                                tint = tokens.iconTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = t("本地音乐智能修复"),
                                color = tokens.textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = t("检测标签、封面与歌词，不改动原始文件"),
                                color = tokens.textTertiary,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                },
                trailing = {},
                needsWideTrailing = false
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = bottomPadding + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { StatGrid(report.total, report.complete, report.missingArtwork, report.abnormalTags) }

                item {
                    DetectCard(
                        missingLyrics = report.missingLyrics,
                        needsAttention = report.needsAttention
                    )
                }

                item {
                    RepairActionCard(
                        busy = busy,
                        artworkProgress = artworkProgress,
                        lyricsProgress = lyricsProgress,
                        onRepairArtwork = onRepairArtwork,
                        onRepairLyrics = onRepairLyrics
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RepairFilter.entries.forEach { entry ->
                            val active = entry == filter
                            val count = when (entry) {
                                RepairFilter.ALL -> report.entries.size
                                RepairFilter.ABNORMAL -> report.abnormalTags
                                RepairFilter.NO_ART -> report.missingArtwork
                                RepairFilter.NO_LYRIC -> report.missingLyrics
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) tokens.accent else tokens.subtleFill)
                                    .bouncyClickable { filter = entry }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "${entry.label} $count",
                                    color = if (active) tokens.onAccent else tokens.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                if (visibleEntries.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(tokens.surfaceCard)
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (report.entries.isEmpty()) t("全部歌曲资料完整") else t("该分类下没有待处理歌曲"),
                                color = tokens.textTertiary,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                } else {
                    items(visibleEntries, key = { it.item.id }) { entry ->
                        RepairRow(
                            entry = entry,
                            onPlay = { onPlay(entry.item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatGrid(total: Int, complete: Int, missingArtwork: Int, abnormal: Int) {
    val tokens = LocalLumenTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCell(t("本地歌曲"), total, tokens.textPrimary, Modifier.weight(1f))
            StatCell(t("资料正常"), complete, tokens.brandTint, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCell(t("缺少封面"), missingArtwork, tokens.textPrimary, Modifier.weight(1f))
            StatCell(t("标签异常"), abnormal, tokens.textPrimary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: Int,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.surfaceCard)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = value.toString(),
            color = valueColor,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(2.dp))
        Text(text = label, color = tokens.textTertiary, fontSize = 11.5.sp)
    }
}

@Composable
private fun DetectCard(missingLyrics: Int, needsAttention: Int) {
    val tokens = LocalLumenTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tokens.surfaceCard)
            .padding(16.dp)
    ) {
        Text(
            text = t("自动检测项目"),
            color = tokens.textPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        DetectRow(t("MP3 / ID3 标签检查"), t("自动"))
        DetectRow(t("乱码与数字编号检测"), t("自动"))
        DetectRow(t("内嵌封面（APIC）提取"), t("自动"))
        DetectRow(t("音频指纹识别"), t("未启用"))
        DetectRow(t("封面与歌词补全"), t("按需执行"))
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (needsAttention == 0) {
                t("全部歌曲资料完整，无需处理")
            } else {
                t("共 %d 首待处理，其中 %d 首缺歌词", needsAttention, missingLyrics)
            },
            color = tokens.textTertiary,
            fontSize = 11.5.sp
        )
    }
}

@Composable
private fun DetectRow(label: String, badge: String) {
    val tokens = LocalLumenTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = tokens.textSecondary, fontSize = 12.5.sp)
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(tokens.subtleFill)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(text = badge, color = tokens.textTertiary, fontSize = 10.5.sp)
        }
    }
}

@Composable
private fun RepairActionCard(
    busy: Boolean,
    artworkProgress: ArtworkBackfillService.Progress,
    lyricsProgress: LyricsBackfillService.Progress,
    onRepairArtwork: () -> Unit,
    onRepairLyrics: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tokens.surfaceCard)
            .padding(16.dp)
    ) {
        Text(
            text = t("批量补全"),
            color = tokens.textPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = t("先读取文件内嵌封面，无结果再联网搜索；歌词使用清洗后的歌名匹配"),
            color = tokens.textTertiary,
            fontSize = 11.5.sp
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionButton(
                text = t("补全封面"),
                enabled = !busy,
                onClick = onRepairArtwork,
                modifier = Modifier.weight(1f)
            )
            ActionButton(
                text = t("补全歌词"),
                enabled = !busy,
                onClick = onRepairLyrics,
                modifier = Modifier.weight(1f)
            )
        }

        if (artworkProgress.running || artworkProgress.message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            ProgressLine(
                title = t("封面"),
                message = artworkProgress.message.ifBlank { t("准备中") },
                progress = if (artworkProgress.total > 0) {
                    artworkProgress.done.toFloat() / artworkProgress.total
                } else 0f,
                running = artworkProgress.running
            )
        }
        if (lyricsProgress.running || lyricsProgress.message.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            ProgressLine(
                title = t("歌词"),
                message = lyricsProgress.message.ifBlank { t("准备中") },
                progress = if (lyricsProgress.total > 0) {
                    lyricsProgress.done.toFloat() / lyricsProgress.total
                } else 0f,
                running = lyricsProgress.running
            )
        }
    }
}

@Composable
private fun ActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) tokens.accent else tokens.subtleFill)
            .bouncyClickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) tokens.onAccent else tokens.textTertiary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ProgressLine(title: String, message: String, progress: Float, running: Boolean) {
    val tokens = LocalLumenTokens.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, color = tokens.textSecondary, fontSize = 11.5.sp)
            Text(
                text = message,
                color = tokens.textTertiary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (running) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = tokens.accent,
                trackColor = tokens.subtleFill
            )
        }
    }
}

@Composable
private fun RepairRow(
    entry: com.lumen.player.domain.analyzer.MediaHealthEntry,
    onPlay: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    val item = entry.item
    val (badgeText, badgeColor) = when (entry.state) {
        MediaHealthState.ABNORMAL_TAGS -> t("标签异常") to tokens.brandTint
        MediaHealthState.MISSING_ARTWORK -> t("缺封面") to tokens.textSecondary
        MediaHealthState.MISSING_LYRICS -> t("缺歌词") to tokens.textSecondary
        MediaHealthState.COMPLETE -> t("正常") to tokens.textTertiary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.surfaceCard)
            .bouncyClickable { onPlay() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LumenArtwork(
            artworkUri = item.artworkUri,
            isVideo = false,
            cornerRadius = 9.dp,
            modifier = Modifier.size(46.dp)
        )
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = tokens.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${item.artist} · ${formatTimeMs(item.durationMs)}",
                color = tokens.textTertiary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(tokens.subtleFill)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(text = badgeText, color = badgeColor, fontSize = 9.5.sp)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = entry.reasons.firstOrNull().orEmpty(),
                    color = tokens.textTertiary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = tokens.iconTint,
            modifier = Modifier.size(18.dp)
        )
    }
}
