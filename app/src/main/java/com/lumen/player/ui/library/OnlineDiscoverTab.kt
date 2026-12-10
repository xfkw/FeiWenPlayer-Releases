package com.lumen.player.ui.library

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.plugin.InstalledPlugin
import com.lumen.player.plugin.OnlineTopList
import com.lumen.player.plugin.OnlineTrackItem
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlinx.coroutines.launch

@Composable
fun OnlineDiscoverTab(
    enabledPlugins: List<InstalledPlugin>,
    bottomPadding: Dp,
    onOpenPluginManager: () -> Unit,
    onSearchOnline: suspend (String) -> List<OnlineTrackItem>,
    onFetchTopLists: suspend () -> List<OnlineTopList>,
    onFetchTopListDetail: suspend (OnlineTopList) -> List<OnlineTrackItem>,
    onPlayOnlineTrack: suspend (OnlineTrackItem, List<OnlineTrackItem>) -> Unit
) {
    val tokens = LocalLumenTokens.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<OnlineTrackItem>?>(null) }
    var topLists by remember { mutableStateOf<List<OnlineTopList>>(emptyList()) }
    var selectedTopList by remember { mutableStateOf<OnlineTopList?>(null) }
    var topListTracks by remember { mutableStateOf<List<OnlineTrackItem>>(emptyList()) }
    var isLoadingCharts by remember { mutableStateOf(false) }
    var resolvingId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(enabledPlugins.size) {
        if (enabledPlugins.isNotEmpty() && topLists.isEmpty()) {
            isLoadingCharts = true
            val fetched = runCatching { onFetchTopLists() }.getOrDefault(emptyList())
            topLists = fetched
            // 默认加载第一个榜单的歌曲作为首页「推荐」，让首页即有封面图又有内容
            if (fetched.isNotEmpty() && selectedTopList == null && topListTracks.isEmpty()) {
                topListTracks = runCatching { onFetchTopListDetail(fetched.first()) }.getOrDefault(emptyList())
            }
            isLoadingCharts = false
        }
    }

    if (enabledPlugins.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(tokens.surfaceCard)
                    .border(0.8.dp, tokens.cardBorder, RoundedCornerShape(22.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Extension, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(12.dp))
                Text(t("暂无启用的在线音源插件"), color = LocalLumenTokens.current.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = t("飞文播放器保持纯中立架构，支持从你的服务器一键下发或本地导入兼容 MusicFree 协议的 .js 音源插件。"),
                    color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.65f),
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onOpenPluginManager,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent),
                    shape = CircleShape
                ) {
                    Text(t("打开音源与插件管理"), fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Online search box
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(t("搜全网歌曲 / 歌手（%d 个音源）", enabledPlugins.size), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.45f), fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = tokens.accent) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    val q = query.trim()
                    if (q.isNotBlank()) {
                        scope.launch {
                            isSearching = true
                            selectedTopList = null
                            searchResults = runCatching { onSearchOnline(q) }.getOrDefault(emptyList())
                            isSearching = false
                        }
                    }
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.accent,
                    unfocusedBorderColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.16f),
                    focusedTextColor = LocalLumenTokens.current.textPrimary,
                    unfocusedTextColor = LocalLumenTokens.current.textPrimary
                ),
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tokens.accent)
                    .bouncyClickable {
                        val q = query.trim()
                        if (q.isNotBlank()) {
                            scope.launch {
                                isSearching = true
                                selectedTopList = null
                                searchResults = runCatching { onSearchOnline(q) }.getOrDefault(emptyList())
                                isSearching = false
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Text("搜索", color = tokens.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (isSearching || isLoadingCharts) {
            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.accent, modifier = Modifier.size(28.dp))
            }
        }

        val activeTracks = when {
            searchResults != null -> searchResults!!
            selectedTopList != null -> topListTracks
            else -> topListTracks // 首页默认展示「热门推荐」歌曲
        }

        if (selectedTopList != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedTopList = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("返回榜单"), tint = LocalLumenTokens.current.iconTint)
                }
                Text(selectedTopList!!.title, color = LocalLumenTokens.current.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        } else if (searchResults != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(t("搜索结果 (%d)", activeTracks.size), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f), fontSize = 13.sp)
                Text(
                    text = t("返回榜单"),
                    color = tokens.accent,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable { searchResults = null }
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (searchResults == null && selectedTopList == null && topLists.isNotEmpty()) {
                item {
                    Text(t("热门榜单"), color = LocalLumenTokens.current.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(topLists, key = { "${it.pluginId}_${it.id}" }) { chart ->
                            Column(
                                modifier = Modifier
                                    .width(128.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(tokens.surfaceCard)
                                    .border(0.7.dp, tokens.cardBorder, RoundedCornerShape(16.dp))
                                    .bouncyClickable {
                                        selectedTopList = chart
                                        scope.launch {
                                            isLoadingCharts = true
                                            topListTracks = runCatching { onFetchTopListDetail(chart) }.getOrDefault(emptyList())
                                            isLoadingCharts = false
                                        }
                                    }
                                    .padding(10.dp)
                            ) {
                                LumenArtwork(
                                    artworkUri = chart.coverImg,
                                    isVideo = false,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.size(108.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(chart.title, color = LocalLumenTokens.current.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(chart.pluginName, color = tokens.accent, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 首页默认推荐区：无搜索、无选中榜单时展示「热门推荐」标题
            if (searchResults == null && selectedTopList == null && activeTracks.isNotEmpty()) {
                item {
                    Text(t("热门推荐"), color = LocalLumenTokens.current.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
                }
            }

            items(activeTracks, key = { "${it.pluginId}_${it.id}_${it.title}" }) { track ->
                val isResolving = resolvingId == track.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.surfaceCard)
                        .border(0.6.dp, tokens.cardBorder, RoundedCornerShape(14.dp))
                        .bouncyClickable(enabled = !isResolving) {
                            resolvingId = track.id
                            scope.launch {
                                runCatching { onPlayOnlineTrack(track, activeTracks) }
                                resolvingId = null
                            }
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LumenArtwork(
                        artworkUri = track.artwork,
                        isVideo = false,
                        cornerRadius = 8.dp,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, color = LocalLumenTokens.current.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${track.artist} · ${track.pluginName}" + if (track.durationSec > 0) " · ${formatTimeMs(track.durationSec * 1000L)}" else "",
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isResolving) {
                        CircularProgressIndicator(color = tokens.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = t("播放"), tint = tokens.accent)
                    }
                }
            }
        }
    }
}
