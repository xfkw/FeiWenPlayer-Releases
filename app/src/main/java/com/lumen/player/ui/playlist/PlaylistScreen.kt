package com.lumen.player.ui.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.domain.model.PlaylistModel
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.theme.LocalLumenTokens

private enum class SmartPlaylistKind {
    FAVORITES,
    MOST_PLAYED,
    RECENT,
    CUSTOM
}

@Composable
fun PlaylistScreen(
    allSongs: List<MediaItemModel>,
    favoriteIds: Set<String>,
    recentIds: List<String>,
    mostPlayedIds: List<String>,
    playCountMap: Map<String, Int>,
    playlists: List<PlaylistModel>,
    topPadding: Dp,
    bottomContentPadding: Dp,
    onPlayMedia: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val mediaMap = remember(allSongs) { allSongs.associateBy { it.id } }
    val favSongs = remember(allSongs, favoriteIds) { allSongs.filter { it.id in favoriteIds } }
    val recentSongs = remember(mediaMap, recentIds) { recentIds.mapNotNull { mediaMap[it] } }
    val topPlayedSongs = remember(mediaMap, mostPlayedIds) { mostPlayedIds.mapNotNull { mediaMap[it] } }
    val totalPlayCount = remember(playCountMap) { playCountMap.values.sum() }

    var selectedKind by remember { mutableStateOf<SmartPlaylistKind?>(null) }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    BackHandler(enabled = selectedKind != null) {
        selectedKind = null
        selectedPlaylistId = null
    }

    val activeTitle = when (selectedKind) {
        SmartPlaylistKind.FAVORITES -> strings.favPlaylistTitle
        SmartPlaylistKind.MOST_PLAYED -> strings.mostPlayedTitle
        SmartPlaylistKind.RECENT -> strings.recentPlayedTitle
        SmartPlaylistKind.CUSTOM -> playlists.firstOrNull { it.id == selectedPlaylistId }?.name.orEmpty()
        null -> ""
    }

    val selectedTracks = remember(selectedKind, selectedPlaylistId, favSongs, recentSongs, topPlayedSongs, playlists, mediaMap) {
        when (selectedKind) {
            SmartPlaylistKind.FAVORITES -> favSongs
            SmartPlaylistKind.RECENT -> recentSongs
            SmartPlaylistKind.MOST_PLAYED -> topPlayedSongs
            SmartPlaylistKind.CUSTOM -> playlists.firstOrNull { it.id == selectedPlaylistId }?.itemIds?.mapNotNull { mediaMap[it] }.orEmpty()
            null -> emptyList()
        }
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
            if (selectedKind != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        selectedKind = null
                        selectedPlaylistId = null
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = LocalLumenTokens.current.iconTint)
                    }
                    Text(activeTitle, color = LocalLumenTokens.current.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = strings.playlistTitle,
                    color = LocalLumenTokens.current.textPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.09f))
                        .bouncyClickable { showCreateDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.createPlaylist, tint = LocalLumenTokens.current.iconTint)
                }
            }
        }

        if (selectedKind != null) {
            if (selectedTracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.emptyPlaylistHint, color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.5f))
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(selectedTracks, key = { it.id }) { item ->
                        val count = playCountMap[item.id] ?: 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .bouncyClickable { onPlayMedia(item, selectedTracks) }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LumenArtwork(item.artworkUri, item.isVideo, cornerRadius = 8.dp, modifier = Modifier.size(46.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = LocalLumenTokens.current.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${item.artist} · ${formatTimeMs(item.durationMs)}${strings.playCountInline(count)}",
                                    color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.58f),
                                    fontSize = 12.sp
                                )
                            }
                            if (selectedPlaylistId != null) {
                                IconButton(onClick = { onRemoveFromPlaylist(selectedPlaylistId!!, item.id) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = strings.removeFromPlaylist, tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Listening Stats Strip
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(tokens.surfaceCard)
                            .border(0.6.dp, tokens.cardBorder, RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatCell(strings.statTotalTracks, "${allSongs.size}")
                        StatCell(strings.statTotalPlays, "$totalPlayCount")
                        StatCell(strings.statFavorites, "${favSongs.size}")
                    }
                }

                // Hero Favorites Card
                item {
                    // 渐变随主题：浅色主题用"品牌色淡染 → 白卡片"，深色主题保留原深色渐变。
                    // 之前硬编码深色导致浅色下卡片是黑块、文字也是深色，完全看不清。
                    val heroGradient = if (tokens.isLight) {
                        listOf(tokens.accent.copy(alpha = 0.30f), tokens.surfaceCard, tokens.surfaceCard)
                    } else {
                        listOf(tokens.accent.copy(alpha = 0.36f), Color(0xFF1F1624), Color(0xFF11131A))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Brush.linearGradient(heroGradient))
                            .border(0.8.dp, LocalLumenTokens.current.textPrimary.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                            .bouncyClickable {
                                selectedPlaylistId = null
                                selectedKind = SmartPlaylistKind.FAVORITES
                            }
                            .padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tokens.accent.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                val firstArt = favSongs.firstOrNull { it.artworkUri != null }?.artworkUri
                                if (firstArt != null) {
                                    LumenArtwork(firstArt, cornerRadius = 14.dp, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(30.dp))
                                }
                            }
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text(strings.favPlaylistTitle, color = LocalLumenTokens.current.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(strings.trackCountFull(favSongs.size), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f), fontSize = 13.sp)
                            }
                        }
                    }
                }

                // Most Played TOP 30 Card
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardCornerRadius))
                            .background(tokens.surfaceCard)
                            .border(0.6.dp, tokens.cardBorder, RoundedCornerShape(tokens.cardCornerRadius))
                            .bouncyClickable {
                                selectedPlaylistId = null
                                selectedKind = SmartPlaylistKind.MOST_PLAYED
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tokens.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Whatshot, contentDescription = null, tint = tokens.accent)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.mostPlayedTitle, color = LocalLumenTokens.current.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(strings.songCount(topPlayedSongs.size), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f), fontSize = 12.5.sp)
                        }
                    }
                }

                // Recent Play Card
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardCornerRadius))
                            .background(tokens.surfaceCard)
                            .border(0.6.dp, tokens.cardBorder, RoundedCornerShape(tokens.cardCornerRadius))
                            .bouncyClickable {
                                selectedPlaylistId = null
                                selectedKind = SmartPlaylistKind.RECENT
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = LocalLumenTokens.current.iconTint)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.recentPlayedTitle, color = LocalLumenTokens.current.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(strings.trackCountFull(recentSongs.size), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f), fontSize = 12.5.sp)
                        }
                    }
                }

                // Custom Playlists
                items(playlists, key = { it.id }) { pl ->
                    val tracks = pl.itemIds.mapNotNull { mediaMap[it] }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.cardCornerRadius))
                            .background(tokens.surfaceCard)
                            .border(0.6.dp, tokens.cardBorder, RoundedCornerShape(tokens.cardCornerRadius))
                            .bouncyClickable {
                                selectedPlaylistId = pl.id
                                selectedKind = SmartPlaylistKind.CUSTOM
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = tokens.accent)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, color = LocalLumenTokens.current.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(strings.trackCountFull(tracks.size), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f), fontSize = 12.5.sp)
                        }
                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = strings.delete, tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.48f))
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = LocalLumenTokens.current.surfaceElevated,
            titleContentColor = LocalLumenTokens.current.textPrimary,
            title = { Text(strings.createPlaylist) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    placeholder = { Text(strings.playlistNameHint) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.accent,
                        unfocusedBorderColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.24f),
                        focusedTextColor = LocalLumenTokens.current.textPrimary,
                        unfocusedTextColor = LocalLumenTokens.current.textPrimary,
                        cursorColor = tokens.accent,
                        focusedPlaceholderColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.48f),
                        unfocusedPlaceholderColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.48f)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreatePlaylist(newName)
                            newName = ""
                            showCreateDialog = false
                        }
                    }
                ) {
                    Text(strings.createBtn, color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(strings.cancel, color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.7f))
                }
            }
        )
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = LocalLumenTokens.current.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.54f), fontSize = 11.sp)
    }
}
