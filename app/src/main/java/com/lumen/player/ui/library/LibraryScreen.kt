package com.lumen.player.ui.library

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.lumen.player.ui.island.AdaptiveTopHeader
import com.lumen.player.ui.island.CutoutIslandSpec
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.domain.model.LibraryLayoutMode
import com.lumen.player.domain.model.LibrarySortBy
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.domain.model.PlaylistModel
import com.lumen.player.plugin.InstalledPlugin
import com.lumen.player.plugin.OnlineTopList
import com.lumen.player.plugin.OnlineTrackItem
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.RefreshScanButton
import com.lumen.player.ui.components.ScanFolderCard
import com.lumen.player.ui.components.WaveformIndicator
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.i18n.localizedTag
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class LibraryTab {
    SONGS,
    DISCOVER,
    ALBUMS,
    ARTISTS,
    FOLDERS
}

private enum class DrillKind {
    ALBUM,
    ARTIST,
    FOLDER
}

@Composable
fun LibraryScreen(
    songs: List<MediaItemModel>,
    playlists: List<PlaylistModel>,
    favoriteIds: Set<String>,
    playCountMap: Map<String, Int>,
    layoutMode: LibraryLayoutMode,
    sortBy: LibrarySortBy,
    sortAsc: Boolean,
    currentMediaId: String?,
    isPlaying: Boolean,
    isScanning: Boolean,
    cutoutSpec: CutoutIslandSpec,
    bottomContentPadding: Dp,
    onPlaySong: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onEnqueueNext: (MediaItemModel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onShuffleAll: (List<MediaItemModel>) -> Unit,
    onRefresh: () -> Unit,
    onPickScanFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Long, String) -> Unit,
    onEditMedia: (MediaItemModel) -> Unit,
    onDeleteMedia: (MediaItemModel) -> Unit,
    onDeleteFolder: (folderName: String, folderPath: String, items: List<MediaItemModel>) -> Unit,
    onChangeLayout: (LibraryLayoutMode) -> Unit,
    onChangeSort: (LibrarySortBy, Boolean) -> Unit,
    enabledPlugins: List<InstalledPlugin> = emptyList(),
    onOpenPluginManager: () -> Unit = {},
    onSearchOnline: suspend (String) -> List<OnlineTrackItem> = { emptyList() },
    onFetchTopLists: suspend () -> List<OnlineTopList> = { emptyList() },
    onFetchTopListDetail: suspend (OnlineTopList) -> List<OnlineTrackItem> = { emptyList() },
    onPlayOnlineTrack: suspend (OnlineTrackItem, List<OnlineTrackItem>) -> Unit = { _, _ -> },
    initialTab: LibraryTab = LibraryTab.SONGS,
    showBackToHome: Boolean = false,
    onBackToHome: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current

    var selectedTab by remember { mutableStateOf(initialTab) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var drillKind by remember { mutableStateOf<DrillKind?>(null) }
    var drillKey by remember { mutableStateOf<String?>(null) }
    var drillDisplayName by remember { mutableStateOf<String?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = drillKind != null || searchVisible) {
        if (drillKind != null) {
            drillKind = null
            drillKey = null
            drillDisplayName = null
        } else {
            searchVisible = false
            searchQuery = ""
        }
    }

    val filteredAndSorted = remember(songs, searchQuery, sortBy, sortAsc, playCountMap) {
        val base = if (searchQuery.isBlank()) {
            songs
        } else {
            val q = searchQuery.trim().lowercase()
            songs.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
        val sorted = when (sortBy) {
            LibrarySortBy.TITLE -> base.sortedBy { it.title.lowercase() }
            LibrarySortBy.PLAY_COUNT -> base.sortedBy { playCountMap[it.id] ?: 0 }
            LibrarySortBy.DATE_ADDED -> base.sortedBy { it.dateAddedSec }
            LibrarySortBy.DURATION -> base.sortedBy { it.durationMs }
            LibrarySortBy.ARTIST -> base.sortedBy { it.artist.lowercase() }
            LibrarySortBy.FOLDER -> base.sortedBy { it.folderName.lowercase() }
        }
        if (sortAsc) sorted else sorted.reversed()
    }

    val drillTracks = remember(drillKind, drillKey, filteredAndSorted) {
        val kind = drillKind
        val key = drillKey
        if (kind == null || key == null) {
            emptyList()
        } else {
            when (kind) {
                DrillKind.ALBUM -> filteredAndSorted.filter { it.album == key }
                DrillKind.ARTIST -> filteredAndSorted.filter { it.artist == key }
                DrillKind.FOLDER -> filteredAndSorted.filter { it.folderPath == key }
            }
        }
    }

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    var didStartupCenterScroll by rememberSaveable { mutableStateOf(false) }

    // 每次启动软件时，将上次最后播放的曲目在歌曲列表居中显示
    LaunchedEffect(filteredAndSorted, currentMediaId, layoutMode, didStartupCenterScroll) {
        if (didStartupCenterScroll || filteredAndSorted.isEmpty() || currentMediaId == null) return@LaunchedEffect
        val idx = filteredAndSorted.indexOfFirst { it.id == currentMediaId }
        if (idx < 0) return@LaunchedEffect
        kotlinx.coroutines.delay(100L)
        if (layoutMode == LibraryLayoutMode.GRID) {
            val viewportH = gridState.layoutInfo.viewportSize.height
            val itemH = gridState.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height ?: 360
            val centerOffset = -((viewportH - itemH) / 2).coerceAtLeast(0)
            gridState.scrollToItem(idx, scrollOffset = centerOffset)
        } else {
            val viewportH = listState.layoutInfo.viewportSize.height
            val itemH = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 180
            val centerOffset = -((viewportH - itemH) / 2).coerceAtLeast(0)
            listState.scrollToItem(idx, scrollOffset = centerOffset)
        }
        didStartupCenterScroll = true
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // Header：居中挖孔时标题/按钮分列挖孔两侧，其它机型自动退到挖孔下方
        AdaptiveTopHeader(
            spec = cutoutSpec,
            leading = {
            if (drillKind != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        drillKind = null
                        drillKey = null
                        drillDisplayName = null
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = LocalLumenTokens.current.iconTint)
                    }
                    Text(
                        text = drillDisplayName.orEmpty(),
                        color = LocalLumenTokens.current.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showBackToHome) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(tokens.subtleFill)
                                .bouncyClickable(onClick = onBackToHome),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.back,
                                tint = tokens.iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = strings.libraryTitle,
                        color = tokens.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                }
            }

            },
            trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (drillKind == DrillKind.FOLDER && drillKey != null && drillTracks.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF5E6C).copy(alpha = 0.16f))
                            .bouncyClickable {
                                onDeleteFolder(
                                    drillDisplayName ?: drillTracks.first().folderName,
                                    drillKey!!,
                                    drillTracks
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
                        .bouncyClickable { searchVisible = !searchVisible },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = strings.search, tint = LocalLumenTokens.current.iconTint, modifier = Modifier.size(18.dp))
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
        )

        if (searchVisible) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text(strings.searchPlaceholder, fontSize = 13.5.sp) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.clear, tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.6f))
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.accent,
                    unfocusedBorderColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.16f),
                    focusedTextColor = LocalLumenTokens.current.textPrimary,
                    unfocusedTextColor = LocalLumenTokens.current.textPrimary,
                    cursorColor = tokens.accent,
                    focusedPlaceholderColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.48f),
                    unfocusedPlaceholderColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.48f)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        if (drillKind == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val tabLabel = when (tab) {
                        LibraryTab.SONGS -> strings.tabSongs
                        LibraryTab.DISCOVER -> t("发现")
                        LibraryTab.ALBUMS -> strings.tabAlbums
                        LibraryTab.ARTISTS -> strings.tabArtists
                        LibraryTab.FOLDERS -> strings.tabFolders
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) tokens.accent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f))
                            .bouncyClickable { selectedTab = tab }
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = tabLabel,
                            color = if (selected) tokens.onAccent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.74f),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        val activeList = if (drillKind != null) drillTracks else filteredAndSorted

        if (drillKind == null && selectedTab != LibraryTab.SONGS) {
            when (selectedTab) {
                LibraryTab.DISCOVER -> OnlineDiscoverTab(
                    enabledPlugins = enabledPlugins,
                    bottomPadding = bottomContentPadding,
                    onOpenPluginManager = onOpenPluginManager,
                    onSearchOnline = onSearchOnline,
                    onFetchTopLists = onFetchTopLists,
                    onFetchTopListDetail = onFetchTopListDetail,
                    onPlayOnlineTrack = onPlayOnlineTrack
                )
                LibraryTab.ALBUMS -> {
                    val groups = remember(filteredAndSorted) {
                        filteredAndSorted.groupBy { it.album }.entries.sortedBy { it.key.lowercase() }
                            .map { it.key to it.value }
                    }
                    AlbumsCoverFlowView(
                        groups = groups,
                        bottomPadding = bottomContentPadding,
                        onClickAlbum = { name, _ ->
                            drillKind = DrillKind.ALBUM
                            drillKey = name
                            drillDisplayName = name
                        }
                    )
                }
                LibraryTab.ARTISTS -> {
                    val groups = remember(filteredAndSorted) {
                        filteredAndSorted.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() }
                    }
                    GroupListView(
                        groups = groups.map { it.key to it.value },
                        icon = Icons.Rounded.Person,
                        bottomPadding = bottomContentPadding,
                        onClickGroup = { name, _ ->
                            drillKind = DrillKind.ARTIST
                            drillKey = name
                            drillDisplayName = name
                        }
                    )
                }
                LibraryTab.FOLDERS -> {
                    val groups = remember(filteredAndSorted) {
                        filteredAndSorted.groupBy { it.folderPath }.entries
                            .map { (path, list) ->
                                val folderName = list.firstOrNull()?.folderName ?: path
                                Triple(folderName, path, list)
                            }
                            .sortedBy { it.first.lowercase() }
                    }
                    FolderGroupListView(
                        groups = groups,
                        bottomPadding = bottomContentPadding,
                        onPickScanFolder = onPickScanFolder,
                        onClickFolder = { name, path ->
                            drillKind = DrillKind.FOLDER
                            drillKey = path
                            drillDisplayName = name
                        },
                        onDeleteFolder = onDeleteFolder
                    )
                }
                LibraryTab.SONGS -> Unit
            }
        } else {
            // Toolbar: Count + Sort + Layout Switch + Shuffle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isScanning) strings.scanning else strings.songCount(activeList.size),
                    color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.50f),
                    fontSize = 12.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Sort Menu Trigger
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.07f))
                                .clickable { showSortMenu = true }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = strings.sortLabelTitle, tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${strings.sortLabel(sortBy)} ${if (sortAsc) "↑" else "↓"}",
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.85f),
                                fontSize = 11.5.sp
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            containerColor = LocalLumenTokens.current.surfaceElevated
                        ) {
                            LibrarySortBy.entries.forEach { option ->
                                val isCur = option == sortBy
                                DropdownMenuItem(
                                    text = {
                                        val arrow = if (isCur) (if (sortAsc) " ↑" else " ↓") else ""
                                        Text(
                                            text = "${strings.sortLabel(option)}$arrow",
                                            color = if (isCur) tokens.accent else LocalLumenTokens.current.textPrimary,
                                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        val nextAsc = if (isCur) !sortAsc else {
                                            option != LibrarySortBy.PLAY_COUNT && option != LibrarySortBy.DATE_ADDED
                                        }
                                        onChangeSort(option, nextAsc)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Layout Mode Switcher
                    val layoutIcon = when (layoutMode) {
                        LibraryLayoutMode.CLASSIC -> Icons.AutoMirrored.Rounded.ViewList
                        LibraryLayoutMode.COMPACT -> Icons.Rounded.ViewHeadline
                        LibraryLayoutMode.GRID -> Icons.Rounded.GridView
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.07f))
                            .bouncyClickable {
                                val next = when (layoutMode) {
                                    LibraryLayoutMode.CLASSIC -> LibraryLayoutMode.COMPACT
                                    LibraryLayoutMode.COMPACT -> LibraryLayoutMode.GRID
                                    LibraryLayoutMode.GRID -> LibraryLayoutMode.CLASSIC
                                }
                                onChangeLayout(next)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(layoutIcon, contentDescription = strings.switchLayout, tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                    }

                    if (activeList.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .bouncyClickable { onShuffleAll(activeList) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(strings.shufflePlay, color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (activeList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isScanning) strings.scanning else strings.emptyAudioHint,
                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.5f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (layoutMode == LibraryLayoutMode.GRID) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomContentPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(activeList, key = { it.id }) { item ->
                        val isCurrent = item.id == currentMediaId
                        val count = playCountMap[item.id] ?: 0
                        var gridMenuExpanded by remember(item.id) { mutableStateOf(false) }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(tokens.cardCornerRadius))
                                .background(if (isCurrent) tokens.surfaceElevated else tokens.surfaceCard)
                                .border(
                                    width = if (isCurrent) 1.dp else 0.6.dp,
                                    color = if (isCurrent) tokens.accent else tokens.cardBorder,
                                    shape = RoundedCornerShape(tokens.cardCornerRadius)
                                )
                                .bouncyClickable { onPlaySong(item, activeList) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            ) {
                                LumenArtwork(item.artworkUri, item.isVideo, cornerRadius = 0.dp, modifier = Modifier.fillMaxSize())
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(item.formatBadge, color = tokens.accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                }
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.7f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        WaveformIndicator(isPlaying = isPlaying, color = tokens.accent)
                                    }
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
                                        text = item.title,
                                        color = LocalLumenTokens.current.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.artist.localizedTag()}${strings.playCountShort(count)}",
                                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f),
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box {
                                    IconButton(onClick = { gridMenuExpanded = true }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = strings.more, tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.55f), modifier = Modifier.size(16.dp))
                                    }
                                    SongContextDropdownMenu(
                                        expanded = gridMenuExpanded,
                                        isFavorite = item.id in favoriteIds,
                                        playlists = playlists,
                                        onDismiss = { gridMenuExpanded = false },
                                        onEnqueueNext = { onEnqueueNext(item) },
                                        onToggleFavorite = { onToggleFavorite(item.id) },
                                        onAddToPlaylist = { pid -> onAddToPlaylist(pid, item.id) },
                                        onEditMedia = { onEditMedia(item) },
                                        onDeleteMedia = { onDeleteMedia(item) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 20.dp, end = 24.dp, bottom = bottomContentPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(activeList, key = { it.id }) { item ->
                            val isCurrent = item.id == currentMediaId
                            SongRowItem(
                                item = item,
                                isCompact = layoutMode == LibraryLayoutMode.COMPACT,
                                isCurrent = isCurrent,
                                isPlaying = isPlaying,
                                isFavorite = item.id in favoriteIds,
                                playCount = playCountMap[item.id] ?: 0,
                                playlists = playlists,
                                onClick = { onPlaySong(item, activeList) },
                                onEnqueueNext = { onEnqueueNext(item) },
                                onToggleFavorite = { onToggleFavorite(item.id) },
                                onAddToPlaylist = { pid -> onAddToPlaylist(pid, item.id) },
                                onEditMedia = { onEditMedia(item) },
                                onDeleteMedia = { onDeleteMedia(item) }
                            )
                        }
                    }

                    if (activeList.size > 14 && sortBy == LibrarySortBy.TITLE) {
                        val letters = remember(activeList) {
                            activeList.mapIndexedNotNull { idx, item ->
                                val c = item.title.firstOrNull()?.uppercaseChar()
                                if (c != null && c in 'A'..'Z') c to idx else null
                            }.distinctBy { it.first }
                        }
                        if (letters.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight(0.72f)
                                    .padding(end = 4.dp),
                                verticalArrangement = Arrangement.SpaceEvenly,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                letters.take(18).forEach { (ch, index) ->
                                    Text(
                                        text = ch.toString(),
                                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.42f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clickable {
                                                coroutineScope.launch { listState.scrollToItem(index) }
                                            }
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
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

@Composable
private fun AlbumsCoverFlowView(
    groups: List<Pair<String, List<MediaItemModel>>>,
    bottomPadding: Dp,
    onClickAlbum: (String, List<MediaItemModel>) -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    if (groups.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(strings.emptyAlbumsHint, color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.5f))
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { groups.size })

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomPadding),
        modifier = Modifier.fillMaxSize()
    ) {
        // 3D Cover Flow Gallery
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp)) {
                Text(
                    text = "COVER FLOW",
                    color = tokens.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 86.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) { page ->
                    val (albumName, tracks) = groups[page]
                    val art = tracks.firstOrNull { it.artworkUri != null }?.artworkUri
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                    .coerceIn(-1.5f, 1.5f)
                                rotationY = pageOffset * -28f
                                val sc = 1f - abs(pageOffset) * 0.16f
                                scaleX = sc
                                scaleY = sc
                                alpha = 1f - abs(pageOffset) * 0.36f
                                cameraDistance = 12f * density
                            }
                            .bouncyClickable { onClickAlbum(albumName, tracks) }
                    ) {
                        LumenArtwork(
                            artworkUri = art,
                            cornerRadius = 18.dp,
                            modifier = Modifier
                                .size(164.dp)
                                .shadow(18.dp, RoundedCornerShape(18.dp))
                                .border(0.8.dp, LocalLumenTokens.current.textPrimary.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = albumName,
                            color = LocalLumenTokens.current.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.songCount(tracks.size),
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Standard Album List below
        items(groups, key = { it.first }) { (name, items) ->
            val firstArt = items.firstOrNull { it.artworkUri != null }?.artworkUri
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 5.dp)
                    .clip(RoundedCornerShape(tokens.cardCornerRadius))
                    .background(tokens.surfaceCard)
                    .border(0.7.dp, tokens.cardBorderTop, RoundedCornerShape(tokens.cardCornerRadius))
                    .bouncyClickable { onClickAlbum(name, items) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (firstArt != null) {
                    LumenArtwork(firstArt, cornerRadius = 10.dp, modifier = Modifier.size(50.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Album, contentDescription = null, tint = tokens.accent)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, color = LocalLumenTokens.current.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(strings.trackCountFull(items.size), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f), fontSize = 12.5.sp)
                }
            }
        }
    }
}

@Composable
private fun SongRowItem(
    item: MediaItemModel,
    isCompact: Boolean,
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
    var menuExpanded by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(tokens.cardCornerRadius))
                .background(if (isCurrent) tokens.surfaceElevated else Color.Transparent)
                .bouncyClickable(pressedScale = 0.97f, onClick = onClick)
                .padding(vertical = if (isCompact) 6.dp else 9.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (tokens.useFluentAccentRail && isCurrent) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(if (isCompact) 18.dp else 24.dp)
                        .clip(CircleShape)
                        .background(tokens.accent)
                )
                Spacer(Modifier.width(8.dp))
            }

            if (!isCompact) {
                LumenArtwork(
                    artworkUri = item.artworkUri,
                    isVideo = item.isVideo,
                    cornerRadius = 9.dp,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = LocalLumenTokens.current.textPrimary,
                    fontSize = if (isCompact) 14.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val countTag = strings.playCountInline(playCount)
                    Text(
                        text = "${item.artist.localizedTag()} · ${formatTimeMs(item.durationMs)}$countTag",
                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.58f),
                        fontSize = if (isCompact) 11.sp else 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f))
                            .border(0.5.dp, LocalLumenTokens.current.textPrimary.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = item.formatBadge,
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.78f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (isCurrent) {
                WaveformIndicator(
                    isPlaying = isPlaying,
                    color = tokens.accent,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = strings.more, tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
                }
                SongContextDropdownMenu(
                    expanded = menuExpanded,
                    isFavorite = isFavorite,
                    playlists = playlists,
                    onDismiss = { menuExpanded = false },
                    onEnqueueNext = onEnqueueNext,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = onAddToPlaylist,
                    onEditMedia = onEditMedia,
                    onDeleteMedia = onDeleteMedia
                )
            }
        }
        HorizontalDivider(
            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.07f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = if (isCompact) 6.dp else 66.dp)
        )
    }
}

@Composable
private fun SongContextDropdownMenu(
    expanded: Boolean,
    isFavorite: Boolean,
    playlists: List<PlaylistModel>,
    onDismiss: () -> Unit,
    onEnqueueNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (Long) -> Unit,
    onEditMedia: () -> Unit,
    onDeleteMedia: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = LocalLumenTokens.current.surfaceElevated
    ) {
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = tokens.accent) },
            text = { Text(strings.playNext, color = LocalLumenTokens.current.textPrimary) },
            onClick = {
                onEnqueueNext()
                onDismiss()
            }
        )
        DropdownMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = tokens.accent
                )
            },
            text = { Text(if (isFavorite) strings.toggleFavRemove else strings.toggleFavAdd, color = LocalLumenTokens.current.textPrimary) },
            onClick = {
                onToggleFavorite()
                onDismiss()
            }
        )
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, tint = tokens.accent) },
            text = { Text(strings.editRenameMenu, color = LocalLumenTokens.current.textPrimary) },
            onClick = {
                onEditMedia()
                onDismiss()
            }
        )
        if (playlists.isEmpty()) {
            DropdownMenuItem(
                text = { Text(strings.goToPlaylistHint, color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.6f)) },
                onClick = onDismiss
            )
        } else {
            playlists.forEach { pl ->
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = tokens.accent) },
                    text = { Text("${strings.addToPlaylistPrefix}${pl.name}", color = LocalLumenTokens.current.textPrimary) },
                    onClick = {
                        onAddToPlaylist(pl.id)
                        onDismiss()
                    }
                )
            }
        }
        HorizontalDivider(color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.1f))
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFFF5E6C)) },
            text = { Text(strings.deleteSongMenu, color = Color(0xFFFF5E6C)) },
            onClick = {
                onDeleteMedia()
                onDismiss()
            }
        )
    }
}

@Composable
private fun GroupListView(
    groups: List<Pair<String, List<MediaItemModel>>>,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bottomPadding: Dp,
    onClickGroup: (String, List<MediaItemModel>) -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(groups, key = { it.first }) { (name, items) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.cardCornerRadius))
                    .background(tokens.surfaceCard)
                    .border(0.7.dp, tokens.cardBorderTop, RoundedCornerShape(tokens.cardCornerRadius))
                    .bouncyClickable { onClickGroup(name, items) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val firstArt = items.firstOrNull { it.artworkUri != null }?.artworkUri
                if (firstArt != null) {
                    LumenArtwork(firstArt, cornerRadius = 10.dp, modifier = Modifier.size(50.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = tokens.accent)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, color = LocalLumenTokens.current.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(strings.trackCountFull(items.size), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f), fontSize = 12.5.sp)
                }
            }
        }
    }
}

@Composable
private fun FolderGroupListView(
    groups: List<Triple<String, String, List<MediaItemModel>>>,
    bottomPadding: Dp,
    onPickScanFolder: () -> Unit,
    onClickFolder: (String, String) -> Unit,
    onDeleteFolder: (String, String, List<MediaItemModel>) -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ScanFolderCard(onClick = onPickScanFolder)
        }
        items(groups, key = { it.second }) { (folderName, folderPath, items) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.cardCornerRadius))
                    .background(tokens.surfaceCard)
                    .border(0.7.dp, tokens.cardBorderTop, RoundedCornerShape(tokens.cardCornerRadius))
                    .bouncyClickable { onClickFolder(folderName, folderPath) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val firstArt = items.firstOrNull { it.artworkUri != null }?.artworkUri
                if (firstArt != null) {
                    LumenArtwork(firstArt, cornerRadius = 10.dp, modifier = Modifier.size(50.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = tokens.accent)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(folderName, color = LocalLumenTokens.current.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${strings.trackCountFull(items.size)} · $folderPath",
                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { onDeleteFolder(folderName, folderPath, items) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderDelete,
                        contentDescription = strings.deleteFolderDesc,
                        tint = Color(0xFFFF5E6C).copy(alpha = 0.86f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
