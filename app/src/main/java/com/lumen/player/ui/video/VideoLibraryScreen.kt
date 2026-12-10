package com.lumen.player.ui.video

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.RefreshScanButton
import com.lumen.player.ui.components.ScanFolderCard
import com.lumen.player.ui.components.WaveformIndicator
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.theme.LocalLumenTokens

private enum class VideoTab { ALL, FOLDERS }

@Composable
fun VideoLibraryScreen(
    videos: List<MediaItemModel>,
    currentMediaId: String?,
    isPlaying: Boolean,
    isScanning: Boolean,
    isListView: Boolean,
    topPadding: Dp,
    bottomContentPadding: Dp,
    onToggleListView: () -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayVideoAsAudio: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onEditVideo: (MediaItemModel) -> Unit,
    onDeleteVideo: (MediaItemModel) -> Unit,
    onDeleteVideoFolder: (folderName: String, folderPath: String, items: List<MediaItemModel>) -> Unit,
    onRefresh: () -> Unit,
    onPickScanFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current

    var selectedTab by remember { mutableStateOf(VideoTab.ALL) }
    var selectedFolderPath by remember { mutableStateOf<String?>(null) }

    val folderGroups = remember(videos) {
        videos.groupBy { it.folderPath }
            .entries
            .map { (path, list) ->
                val name = list.firstOrNull()?.folderName ?: path
                Triple(name, path, list)
            }
            .sortedBy { it.first.lowercase() }
    }

    val activeFolderGroup = remember(selectedFolderPath, folderGroups) {
        selectedFolderPath?.let { path -> folderGroups.firstOrNull { it.second == path } }
    }

    BackHandler(enabled = selectedFolderPath != null) {
        selectedFolderPath = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPadding)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (activeFolderGroup != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = { selectedFolderPath = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = LocalLumenTokens.current.iconTint)
                    }
                    Text(
                        text = activeFolderGroup.first,
                        color = LocalLumenTokens.current.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = strings.videoTitle,
                    color = LocalLumenTokens.current.textPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeFolderGroup != null) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF5E6C).copy(alpha = 0.16f))
                            .bouncyClickable {
                                onDeleteVideoFolder(
                                    activeFolderGroup.first,
                                    activeFolderGroup.second,
                                    activeFolderGroup.third
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderDelete,
                            contentDescription = strings.deleteFolderDesc,
                            tint = Color(0xFFFF5E6C),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.09f))
                        .bouncyClickable(onClick = onToggleListView),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListView) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                        contentDescription = null,
                        tint = LocalLumenTokens.current.iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                RefreshScanButton(
                    isScanning = isScanning,
                    onClick = onRefresh
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.09f))
                        .bouncyClickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = strings.settings, tint = LocalLumenTokens.current.iconTint, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (activeFolderGroup == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(VideoTab.ALL to strings.videoTabAll, VideoTab.FOLDERS to strings.videoTabFolders).forEach { (tab, label) ->
                    val selected = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) tokens.accent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f))
                            .bouncyClickable { selectedTab = tab }
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) tokens.onAccent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.74f),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        val displayVideos = activeFolderGroup?.third ?: videos

        Text(
            text = strings.videoSummary(displayVideos.size),
            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.50f),
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )

        if (displayVideos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = strings.emptyVideoHint,
                    color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.5f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else if (activeFolderGroup == null && selectedTab == VideoTab.FOLDERS) {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    ScanFolderCard(onClick = onPickScanFolder)
                }
                items(folderGroups, key = { it.second }) { (folderName, folderPath, list) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardCornerRadius))
                            .background(tokens.surfaceCard)
                            .border(0.7.dp, tokens.cardBorderTop, RoundedCornerShape(tokens.cardCornerRadius))
                            .bouncyClickable { selectedFolderPath = folderPath }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val firstThumb = list.firstOrNull { it.artworkUri != null }?.artworkUri
                        if (firstThumb != null) {
                            LumenArtwork(firstThumb, isVideo = true, cornerRadius = 10.dp, modifier = Modifier.size(54.dp))
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = tokens.accent)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folderName,
                                color = LocalLumenTokens.current.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${strings.videoCountShort(list.size)} · $folderPath",
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.55f),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onDeleteVideoFolder(folderName, folderPath, list) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderDelete,
                                contentDescription = strings.deleteFolderDesc,
                                tint = Color(0xFFFF5E6C).copy(alpha = 0.85f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        } else if (isListView) {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayVideos, key = { it.id }) { video ->
                    val isCurrent = video.id == currentMediaId
                    var menuExpanded by remember(video.id) { mutableStateOf(false) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardCornerRadius))
                            .background(if (isCurrent) tokens.surfaceElevated else tokens.surfaceCard)
                            .border(
                                width = if (isCurrent) 1.2.dp else 0.6.dp,
                                color = if (isCurrent) tokens.accent else tokens.cardBorder,
                                shape = RoundedCornerShape(tokens.cardCornerRadius)
                            )
                            .clickable { onPlayVideo(video, displayVideos) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .height(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            LumenArtwork(
                                artworkUri = video.artworkUri,
                                isVideo = true,
                                cornerRadius = 10.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(formatTimeMs(video.durationMs), color = LocalLumenTokens.current.textPrimary, fontSize = 9.5.sp)
                            }
                        }

                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isCurrent) {
                                    WaveformIndicator(
                                        isPlaying = isPlaying,
                                        color = tokens.accent,
                                        barWidth = 2.dp,
                                        maxHeight = 10.dp
                                    )
                                }
                                Text(
                                    text = video.title,
                                    color = LocalLumenTokens.current.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${video.formatBadge} · ${video.folderName}",
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onPlayVideoAsAudio(video, displayVideos) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = strings.bgListenAudio,
                                tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box {
                            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = strings.more,
                                    tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.65f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = LocalLumenTokens.current.surfaceElevated
                            ) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Headphones, contentDescription = null, tint = tokens.accent) },
                                    text = { Text(strings.bgListenAudio, color = LocalLumenTokens.current.textPrimary) },
                                    onClick = {
                                        menuExpanded = false
                                        onPlayVideoAsAudio(video, displayVideos)
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, tint = tokens.accent) },
                                    text = { Text(strings.editRenameMenu, color = LocalLumenTokens.current.textPrimary) },
                                    onClick = {
                                        menuExpanded = false
                                        onEditVideo(video)
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFFF5E6C)) },
                                    text = { Text(strings.deleteVideoMenu, color = Color(0xFFFF5E6C)) },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteVideo(video)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomContentPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayVideos, key = { it.id }) { video ->
                    val isCurrent = video.id == currentMediaId
                    var menuExpanded by remember(video.id) { mutableStateOf(false) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardCornerRadius))
                            .background(if (isCurrent) tokens.surfaceElevated else tokens.surfaceCard)
                            .border(
                                width = if (isCurrent) 1.2.dp else 0.6.dp,
                                color = if (isCurrent) tokens.accent else tokens.cardBorder,
                                shape = RoundedCornerShape(tokens.cardCornerRadius)
                            )
                            .clickable { onPlayVideo(video, displayVideos) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        ) {
                            LumenArtwork(
                                artworkUri = video.artworkUri,
                                isVideo = true,
                                cornerRadius = 0.dp,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Quality badge top-left
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(video.formatBadge, color = tokens.accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }

                            // Quick "Listen in background" button top-right
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f))
                                    .clickable { onPlayVideoAsAudio(video, displayVideos) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Headphones, contentDescription = strings.bgListenAudio, tint = LocalLumenTokens.current.iconTint, modifier = Modifier.size(14.dp))
                            }

                            // Active playback indicator bottom-left
                            if (isCurrent) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.78f))
                                        .border(0.7.dp, tokens.accent.copy(alpha = 0.65f), CircleShape)
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    WaveformIndicator(isPlaying = isPlaying, color = tokens.accent, barWidth = 2.dp, maxHeight = 10.dp)
                                    Text(
                                        text = if (isPlaying) strings.nowPlayingTag else strings.pausedTag,
                                        color = tokens.accent,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Duration bottom-right
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.70f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(formatTimeMs(video.durationMs), color = LocalLumenTokens.current.textPrimary, fontSize = 10.sp)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    color = LocalLumenTokens.current.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = video.folderName,
                                    color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.55f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box {
                                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(28.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = strings.more,
                                        tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.6f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = LocalLumenTokens.current.surfaceElevated
                                ) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Headphones, contentDescription = null, tint = tokens.accent) },
                                        text = { Text(strings.bgListenAudio, color = LocalLumenTokens.current.textPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onPlayVideoAsAudio(video, displayVideos)
                                        }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, tint = tokens.accent) },
                                        text = { Text(strings.editRenameMenu, color = LocalLumenTokens.current.textPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onEditVideo(video)
                                        }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFFF5E6C)) },
                                        text = { Text(strings.deleteVideoMenu, color = Color(0xFFFF5E6C)) },
                                        onClick = {
                                            menuExpanded = false
                                            onDeleteVideo(video)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
