package com.lumen.player.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.lumen.player.domain.model.LibraryLayoutMode
import com.lumen.player.domain.model.LibrarySortBy
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.domain.model.PlaylistModel
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.RefreshScanButton
import com.lumen.player.ui.components.WaveformIndicator
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.i18n.localizedTag
import com.lumen.player.ui.island.AdaptiveTopHeader
import com.lumen.player.ui.island.CutoutIslandSpec
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens

/**
 * 飞文音乐首页（轻奢浅 / 轻奢深双主题）。
 *
 * 布局严格对齐设计图：品牌顶栏 → 推荐 Banner → 四个快捷入口（第 4 个为 NAS）
 * → 最近播放 → 歌单推荐 → 歌曲列表。全部颜色取自语义 Token，保证浅色主题无白字白底。
 * 数据、播放、扫描逻辑完全复用上层回调，本组件只负责呈现。
 */
@Composable
fun HomeScreen(
    songs: List<MediaItemModel>,
    playlists: List<PlaylistModel>,
    favoriteIds: Set<String>,
    playCountMap: Map<String, Int>,
    recentIds: List<String>,
    currentMediaId: String?,
    isPlaying: Boolean,
    isScanning: Boolean,
    layoutMode: LibraryLayoutMode,
    sortBy: LibrarySortBy,
    sortAsc: Boolean,
    cutoutSpec: CutoutIslandSpec,
    bottomContentPadding: Dp,
    onPlaySong: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onEnqueueNext: (MediaItemModel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onShuffleAll: (List<MediaItemModel>) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onCycleTheme: () -> Unit = {},
    onOpenSearch: () -> Unit,
    onOpenNas: () -> Unit,
    onOpenAllSongs: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenArtists: () -> Unit,
    onOpenPlaylist: (PlaylistModel) -> Unit,
    onChangeLayout: (LibraryLayoutMode) -> Unit,
    onChangeSort: (LibrarySortBy, Boolean) -> Unit,
    onAddToPlaylist: (Long, String) -> Unit,
    onEditMedia: (MediaItemModel) -> Unit,
    onDeleteMedia: (MediaItemModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current

    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val mediaMap = remember(songs) { songs.associateBy { it.id } }
    val recentSongs = remember(mediaMap, recentIds) { recentIds.mapNotNull { mediaMap[it] } }
    val bannerSong = remember(songs, recentSongs) {
        recentSongs.firstOrNull { it.artworkUri != null } ?: songs.firstOrNull { it.artworkUri != null }
    }

    val filtered = remember(songs, searchQuery) {
        if (searchQuery.isBlank()) songs else {
            val q = searchQuery.trim().lowercase()
            songs.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
    }
    val displaySongs = remember(filtered, sortBy, sortAsc) {
        val base = when (sortBy) {
            LibrarySortBy.TITLE -> filtered.sortedBy { it.title.lowercase() }
            LibrarySortBy.PLAY_COUNT -> filtered.sortedByDescending { playCountMap[it.id] ?: 0 }
            LibrarySortBy.DATE_ADDED -> filtered.sortedByDescending { it.dateAddedSec }
            LibrarySortBy.DURATION -> filtered.sortedBy { it.durationMs }
            LibrarySortBy.ARTIST -> filtered.sortedBy { it.artist.lowercase() }
            LibrarySortBy.FOLDER -> filtered.sortedBy { it.folderName.lowercase() }
        }
        if (sortAsc && sortBy != LibrarySortBy.PLAY_COUNT && sortBy != LibrarySortBy.DATE_ADDED) base.reversed() else base
    }

    // 沉浸卡片布局 A 展示最近播放与歌单推荐；高效列表布局 B 收敛模块，突出歌曲列表
    val immersive = layoutMode == LibraryLayoutMode.CLASSIC

    Column(modifier = modifier.fillMaxSize()) {
        // ---- 顶部品牌区域（增加顶部留白，避免文字/按钮贴顶）----
        Box(modifier = Modifier.padding(top = 12.dp)) {
        AdaptiveTopHeader(
            spec = cutoutSpec,
            leading = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(tokens.brandTint.copy(alpha = if (tokens.isLight) 0.14f else 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = tokens.brandTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = t("飞文音乐"),
                            color = tokens.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = t("让音乐，拥有自己的空间"),
                            color = tokens.textTertiary,
                            fontSize = 10.5.sp
                        )
                    }
                }
            },
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeIconButton(icon = Icons.Rounded.Search, onClick = { searchVisible = !searchVisible })
                    RefreshScanButton(isScanning = isScanning, onClick = onRefresh)
                    // 极简主题轮换按钮：点一次切到下一套主题（顺序循环）
                    HomeTinyIconButton(icon = Icons.Rounded.Palette, onClick = onCycleTheme)
                    HomeIconButton(icon = Icons.Rounded.Settings, onClick = onOpenSettings)
                }
            }
        )
        }

        if (searchVisible) {
            androidx.compose.material3.OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text(strings.searchPlaceholder, fontSize = 13.sp, color = tokens.textTertiary) },
                shape = RoundedCornerShape(14.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.accent,
                    unfocusedBorderColor = tokens.divider,
                    focusedTextColor = tokens.textPrimary,
                    unfocusedTextColor = tokens.textPrimary,
                    cursorColor = tokens.accent,
                    focusedPlaceholderColor = tokens.textTertiary,
                    unfocusedPlaceholderColor = tokens.textTertiary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item { Spacer(Modifier.height(12.dp)) }

            // ---- 推荐 Banner ----
            item {
                HomeBanner(
                    artworkUri = bannerSong?.artworkUri,
                    onPlay = {
                        val queue = if (recentSongs.isNotEmpty()) recentSongs else songs
                        if (queue.isNotEmpty()) onPlaySong(queue.first(), queue)
                    }
                )
            }

            item { Spacer(Modifier.height(20.dp)) }

            // ---- 快捷功能入口 ----
            item {
                HomeQuickActions(
                    onAllSongs = onOpenAllSongs,
                    onAlbums = onOpenAlbums,
                    onArtists = onOpenArtists,
                    onNas = onOpenNas
                )
            }

            if (immersive) {
                item { Spacer(Modifier.height(26.dp)) }
                // ---- 最近播放 ----
                if (recentSongs.isNotEmpty()) {
                    item {
                        SectionHeader(title = strings.recentPlayedTitle, onViewAll = onOpenAllSongs)
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            recentSongs.take(8).forEach { song ->
                                RecentCard(song = song, onClick = { onPlaySong(song, recentSongs) })
                            }
                        }
                    }
                    item { Spacer(Modifier.height(26.dp)) }
                }

                // ---- 歌单推荐 ----
                if (playlists.isNotEmpty()) {
                    item {
                        SectionHeader(title = strings.customPlaylistsSection, onViewAll = onOpenAllSongs)
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            playlists.take(8).forEach { pl ->
                                PlaylistCard(playlist = pl, songs = mediaMap, onClick = { onOpenPlaylist(pl) })
                            }
                        }
                    }
                    item { Spacer(Modifier.height(26.dp)) }
                }
            } else {
                item { Spacer(Modifier.height(22.dp)) }
            }

            // ---- 歌曲列表 ----
            item {
                HomeSongListHeader(
                    count = displaySongs.size,
                    sortBy = sortBy,
                    sortAsc = sortAsc,
                    layoutMode = layoutMode,
                    onChangeSort = onChangeSort,
                    onChangeLayout = onChangeLayout,
                    onShuffle = { if (displaySongs.isNotEmpty()) onShuffleAll(displaySongs) }
                )
            }
            item { Spacer(Modifier.height(6.dp)) }

            if (displaySongs.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isScanning) strings.scanning else strings.emptyAudioHint,
                            color = tokens.textTertiary,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                items(displaySongs, key = { it.id }) { song ->
                    HomeSongRow(
                        song = song,
                        isCurrent = song.id == currentMediaId,
                        isPlaying = isPlaying,
                        isFavorite = song.id in favoriteIds,
                        playCount = playCountMap[song.id] ?: 0,
                        playlists = playlists,
                        onClick = { onPlaySong(song, displaySongs) },
                        onEnqueueNext = { onEnqueueNext(song) },
                        onToggleFavorite = { onToggleFavorite(song.id) },
                        onAddToPlaylist = { pid -> onAddToPlaylist(pid, song.id) },
                        onEditMedia = { onEditMedia(song) },
                        onDeleteMedia = { onDeleteMedia(song) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeIconButton(icon: ImageVector, onClick: () -> Unit) {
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
private fun HomeTinyIconButton(icon: ImageVector, onClick: () -> Unit) {
    val tokens = LocalLumenTokens.current
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(tokens.subtleFill.copy(alpha = if (tokens.isLight) 0.9f else 0.55f))
            .bouncyClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = t("切换主题"),
            tint = tokens.iconTint.copy(alpha = 0.75f),
            modifier = Modifier.size(13.dp)
        )
    }
}

@Composable
private fun HomeBanner(artworkUri: String?, onPlay: () -> Unit) {
    val tokens = LocalLumenTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(168.dp)
            .clip(RoundedCornerShape(tokens.cardCornerRadius + 4.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        tokens.brandTint.copy(alpha = if (tokens.isLight) 0.32f else 0.5f),
                        tokens.accentSecondary.copy(alpha = if (tokens.isLight) 0.28f else 0.42f)
                    )
                )
            )
    ) {
        if (!artworkUri.isNullOrBlank()) {
            Image(
                painter = rememberAsyncImagePainter(artworkUri),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        // 遮罩保证文字在任意封面 / 浅色主题下都清晰可读（图片上始终用白字）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xCC14121A),
                            Color(0x8014121A),
                            Color(0x1A14121A)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 20.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = t("在音乐里"),
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = t("遇见更好的自己"),
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f))
                    .bouncyClickable(onClick = onPlay)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(t("立即播放"), color = Color(0xFF29282B), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF29282B), modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun HomeQuickActions(
    onAllSongs: () -> Unit,
    onAlbums: () -> Unit,
    onArtists: () -> Unit,
    onNas: () -> Unit
) {
    val items: List<Pair<String, ImageVector>> = listOf(
        t("全部歌曲") to Icons.Rounded.MusicNote,
        t("专辑") to Icons.Rounded.Album,
        t("歌手") to Icons.Rounded.Person,
        "NAS" to Icons.Rounded.Folder
    )
    val actions = listOf(onAllSongs, onAlbums, onArtists, onNas)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        items.forEachIndexed { index, (label, icon) ->
            HomeQuickActionItem(
                label = label,
                icon = icon,
                modifier = Modifier.weight(1f),
                onClick = actions[index]
            )
        }
    }
}

@Composable
private fun HomeQuickActionItem(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.surfaceCard)
            .border(0.6.dp, tokens.divider, RoundedCornerShape(16.dp))
            .bouncyClickable(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(tokens.brandTint.copy(alpha = if (tokens.isLight) 0.13f else 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tokens.brandTint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(label, color = tokens.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SectionHeader(title: String, onViewAll: () -> Unit) {
    val tokens = LocalLumenTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(tokens.brandTint)
            )
            Spacer(Modifier.width(8.dp))
            Text(title, color = tokens.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            t("查看全部 ›"),
            color = tokens.textTertiary,
            fontSize = 12.sp,
            modifier = Modifier.clickable(onClick = onViewAll)
        )
    }
}

@Composable
private fun RecentCard(song: MediaItemModel, onClick: () -> Unit) {
    val tokens = LocalLumenTokens.current
    Column(modifier = Modifier.width(128.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.surfaceElevated)
                .bouncyClickable(onClick = onClick)
        ) {
            LumenArtwork(song.artworkUri, song.isVideo, cornerRadius = 14.dp, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF29282B), modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            song.title,
            color = tokens.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(t("最近播放"), color = tokens.textTertiary, fontSize = 11.sp)
    }
}

@Composable
private fun PlaylistCard(playlist: PlaylistModel, songs: Map<String, MediaItemModel>, onClick: () -> Unit) {
    val tokens = LocalLumenTokens.current
    val cover = playlist.itemIds.firstNotNullOfOrNull { songs[it]?.artworkUri }
    Column(modifier = Modifier.width(128.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.surfaceElevated)
                .bouncyClickable(onClick = onClick)
        ) {
            if (!cover.isNullOrBlank()) {
                androidx.compose.foundation.Image(
                    painter = rememberAsyncImagePainter(cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x99000000))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(t("%d 首", playlist.itemIds.size), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            playlist.name,
            color = tokens.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeSongListHeader(
    count: Int,
    sortBy: LibrarySortBy,
    sortAsc: Boolean,
    layoutMode: LibraryLayoutMode,
    onChangeSort: (LibrarySortBy, Boolean) -> Unit,
    onChangeLayout: (LibraryLayoutMode) -> Unit,
    onShuffle: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    var sortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(tokens.brandTint)
            )
            Spacer(Modifier.width(8.dp))
            Text(t("歌曲列表"), color = tokens.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t("%d 首", count), color = tokens.textTertiary, fontSize = 12.sp)
            Box {
                Icon(
                    Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = strings.sortLabelTitle,
                    tint = tokens.iconTint,
                    modifier = Modifier
                        .size(18.dp)
                        .bouncyClickable { sortMenu = true }
                )
                DropdownMenu(
                    expanded = sortMenu,
                    onDismissRequest = { sortMenu = false },
                    containerColor = tokens.surfaceElevated
                ) {
                    LibrarySortBy.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    strings.sortLabel(option) + if (option == sortBy) (if (sortAsc) " ↑" else " ↓") else "",
                                    color = if (option == sortBy) tokens.accent else tokens.textPrimary
                                )
                            },
                            onClick = {
                                val nextAsc = if (option == sortBy) !sortAsc else option != LibrarySortBy.PLAY_COUNT
                                onChangeSort(option, nextAsc)
                                sortMenu = false
                            }
                        )
                    }
                }
            }
            val layoutIcon: ImageVector = when (layoutMode) {
                LibraryLayoutMode.CLASSIC -> Icons.Rounded.MusicNote
                LibraryLayoutMode.COMPACT -> Icons.AutoMirrored.Rounded.PlaylistPlay
                LibraryLayoutMode.GRID -> Icons.Rounded.Album
            }
            Icon(
                layoutIcon,
                contentDescription = strings.switchLayout,
                tint = tokens.iconTint,
                modifier = Modifier
                    .size(18.dp)
                    .bouncyClickable {
                        onChangeLayout(
                            when (layoutMode) {
                                LibraryLayoutMode.CLASSIC -> LibraryLayoutMode.COMPACT
                                LibraryLayoutMode.COMPACT -> LibraryLayoutMode.GRID
                                LibraryLayoutMode.GRID -> LibraryLayoutMode.CLASSIC
                            }
                        )
                    }
            )
        }
    }
}

@Composable
private fun HomeSongRow(
    song: MediaItemModel,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    playCount: Int,
    playlists: List<PlaylistModel>,
    onClick: () -> Unit,
    onEnqueueNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (Long) -> Unit,
    onEditMedia: () -> Unit,
    onDeleteMedia: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    var menu by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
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
                    fontSize = 14.5.sp,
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
            Box {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = strings.more,
                    tint = tokens.iconTint,
                    modifier = Modifier
                        .size(24.dp)
                        .bouncyClickable { menu = true }
                )
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    containerColor = tokens.surfaceElevated
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = tokens.accent) },
                        text = { Text(strings.playNext, color = tokens.textPrimary) },
                        onClick = { onEnqueueNext(); menu = false }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = tokens.accent
                            )
                        },
                        text = { Text(if (isFavorite) strings.toggleFavRemove else strings.toggleFavAdd, color = tokens.textPrimary) },
                        onClick = { onToggleFavorite(); menu = false }
                    )
                }
            }
        }
        HorizontalDivider(color = tokens.divider, thickness = 0.6.dp)
    }
}
