package com.lumen.player.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.data.nas.NasSyncStatus
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.RefreshScanButton
import com.lumen.player.ui.components.WaveformIndicator
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.island.AdaptiveTopHeader
import com.lumen.player.ui.island.CutoutIslandSpec
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.i18n.localizedTag
import com.lumen.player.ui.theme.LocalLumenTokens

/**
 * NAS 媒体库浏览页：展示已同步的家庭 NAS 远端媒体，按目录分组，可进入目录并播放。
 * 全部使用语义色 Token，浅色主题下同样清晰。
 */
@Composable
fun NasBrowserScreen(
    remoteItems: List<MediaItemModel>,
    status: NasSyncStatus,
    isConfigured: Boolean,
    isScanning: Boolean,
    currentMediaId: String?,
    isPlaying: Boolean,
    cutoutSpec: CutoutIslandSpec,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onPlaySong: (MediaItemModel, List<MediaItemModel>) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    val audioItems = remember(remoteItems) { remoteItems.filter { !it.isVideo } }
    val videoItems = remember(remoteItems) { remoteItems.filter { it.isVideo } }
    var tab by remember { mutableStateOf(0) } // 0 音频 1 视频
    val currentList = if (tab == 0) audioItems else videoItems

    val grouped = remember(currentList) {
        currentList.groupBy { it.folderPath }
            .toSortedMap { a, b -> a.compareTo(b) }
    }
    var openFolder by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        AdaptiveTopHeader(
            spec = cutoutSpec,
            leading = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(tokens.subtleFill)
                            .bouncyClickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = tokens.iconTint, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(t("NAS 媒体库"), color = tokens.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (status.error != null) t("同步异常") else t("家庭 NAS · %d 音频 / %d 视频", status.audioCount, status.videoCount),
                            color = tokens.textTertiary,
                            fontSize = 10.5.sp
                        )
                    }
                }
            },
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RefreshScanButton(isScanning = isScanning || status.syncing, onClick = onRefresh)
                    NasIconButton(icon = Icons.Rounded.Settings, onClick = onOpenSettings)
                }
            }
        )

        Spacer(Modifier.height(12.dp))

        if (!isConfigured) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = tokens.brandTint, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(t("尚未配置家庭 NAS"), color = tokens.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        t("前往设置开启 WebDAV 连接，即可在此浏览并播放 NAS 中的音乐与视频。"),
                        color = tokens.textSecondary, fontSize = 13.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        t("去配置 NAS ›"),
                        color = tokens.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onOpenSettings)
                    )
                }
            }
            return@Column
        }

        // 音频 / 视频 切换
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NasTab(label = t("音频 (%d)", audioItems.size), selected = tab == 0, onClick = { tab = 0; openFolder = null })
            NasTab(label = t("视频 (%d)", videoItems.size), selected = tab == 1, onClick = { tab = 1; openFolder = null })
        }

        Spacer(Modifier.height(12.dp))

        val folder = openFolder
        if (folder != null) {
            val tracks = grouped[folder].orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openFolder = null }
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(t("‹ 返回目录"), color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(10.dp))
                Text(
                    folder.trimEnd('/').substringAfterLast('/').ifBlank { "/" },
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomContentPadding),
                modifier = Modifier.fillMaxSize()
            ) {
                items(tracks, key = { it.id }) { song ->
                    NasTrackRow(
                        song = song,
                        isCurrent = song.id == currentMediaId,
                        isPlaying = isPlaying,
                        onClick = { onPlaySong(song, tracks) }
                    )
                }
            }
        } else {
            if (grouped.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (status.syncing) t("正在同步 NAS…") else t("暂无%s文件", if (tab == 0) "音频" else "视频"),
                            color = tokens.textSecondary, fontSize = 14.sp
                        )
                        status.error?.let { Text(it, color = tokens.accent, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(grouped.keys.toList()) { path ->
                        val tracks = grouped[path].orEmpty()
                        NasFolderRow(
                            path = path,
                            count = tracks.size,
                            cover = tracks.firstOrNull { it.artworkUri != null }?.artworkUri,
                            onClick = { openFolder = path }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NasIconButton(icon: ImageVector, onClick: () -> Unit) {
    val tokens = LocalLumenTokens.current
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(tokens.subtleFill)
            .bouncyClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tokens.iconTint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun NasTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val tokens = LocalLumenTokens.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) tokens.accent else tokens.subtleFill)
            .bouncyClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            color = if (selected) tokens.onAccent else tokens.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun NasFolderRow(path: String, count: Int, cover: String?, onClick: () -> Unit) {
    val tokens = LocalLumenTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.surfaceCard)
            .border(0.6.dp, tokens.divider, RoundedCornerShape(14.dp))
            .bouncyClickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tokens.brandTint.copy(alpha = if (tokens.isLight) 0.14f else 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            if (!cover.isNullOrBlank()) {
                LumenArtwork(cover, cornerRadius = 12.dp, modifier = Modifier.size(46.dp))
            } else {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = tokens.brandTint, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                path.trimEnd('/').substringAfterLast('/').ifBlank { t("根目录") },
                color = tokens.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(t("%d 首 · %s", count, path), color = tokens.textTertiary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = tokens.iconTint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun NasTrackRow(song: MediaItemModel, isCurrent: Boolean, isPlaying: Boolean, onClick: () -> Unit) {
    val tokens = LocalLumenTokens.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isCurrent) tokens.surfaceElevated else Color.Transparent)
                .bouncyClickable(onClick = onClick)
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LumenArtwork(song.artworkUri, song.isVideo, cornerRadius = 10.dp, modifier = Modifier.size(46.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = tokens.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "${song.artist.localizedTag()} · ${formatTimeMs(song.durationMs)}",
                    color = tokens.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isCurrent) {
                WaveformIndicator(isPlaying = isPlaying, color = tokens.accent, modifier = Modifier.padding(horizontal = 6.dp))
            }
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = tokens.iconTint, modifier = Modifier.size(18.dp))
        }
        HorizontalDivider(color = tokens.divider, thickness = 0.6.dp)
    }
}
