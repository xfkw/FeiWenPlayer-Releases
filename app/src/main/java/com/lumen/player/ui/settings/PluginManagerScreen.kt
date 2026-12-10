package com.lumen.player.ui.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.plugin.InstalledPlugin
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlinx.coroutines.launch

@Composable
fun PluginManagerScreen(
    plugins: List<InstalledPlugin>,
    manifestUrl: String,
    topSafePadding: Dp,
    onBack: () -> Unit,
    onSyncManifest: suspend (String) -> Int,
    onSaveManifestUrl: (String) -> Unit,
    onInstallFromUrl: suspend (String) -> InstalledPlugin,
    onInstallFromLocalUri: suspend (Uri) -> InstalledPlugin,
    onTogglePlugin: (String, Boolean) -> Unit,
    onMovePlugin: (String, Int) -> Unit,
    onRemovePlugin: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val tokens = LocalLumenTokens.current
    val scope = rememberCoroutineScope()

    var currentManifestUrl by remember(manifestUrl) { mutableStateOf(manifestUrl) }
    var isSyncing by remember { mutableStateOf(false) }
    var showAddUrlDialog by remember { mutableStateOf(false) }
    var showEditManifestDialog by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }

    val localJsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isSyncing = true
                runCatching { onInstallFromLocalUri(uri) }
                    .onSuccess { p -> onShowMessage(t("已导入插件：%s", p.name)) }
                    .onFailure { e -> onShowMessage(t("导入失败：%s", e.message ?: t("未知错误"))) }
                isSyncing = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .padding(top = topSafePadding)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("返回"), tint = LocalLumenTokens.current.iconTint)
            }
            Text(
                text = t("音源与插件管理"),
                color = LocalLumenTokens.current.textPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (isSyncing) {
                CircularProgressIndicator(
                    color = tokens.accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp).padding(end = 8.dp)
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Server sync card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(tokens.surfaceCard)
                        .border(0.8.dp, tokens.cardBorder, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null, tint = tokens.accent)
                        Spacer(Modifier.width(8.dp))
                        Text(t("服务器音源下发（兼容 MusicFree 协议）"), color = LocalLumenTokens.current.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = t("清单地址：%s", currentManifestUrl),
                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.62f),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                scope.launch {
                                    isSyncing = true
                                    runCatching { onSyncManifest(currentManifestUrl) }
                                        .onSuccess { count -> onShowMessage(t("同步完成：共加载 %d 个音源", count)) }
                                        .onFailure { e -> onShowMessage(t("同步失败：%s", e.message ?: "请检查网络")) }
                                    isSyncing = false
                                }
                            },
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(t("立即同步音源"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { showEditManifestDialog = true },
                            shape = CircleShape
                        ) {
                            Text(t("改地址"), color = LocalLumenTokens.current.textPrimary, fontSize = 12.5.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                urlInput = ""
                                showAddUrlDialog = true
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AddLink, contentDescription = null, tint = LocalLumenTokens.current.iconTint, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(t("导入 .js 链接"), color = LocalLumenTokens.current.textPrimary, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = { localJsLauncher.launch(arrayOf("*/*")) },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = LocalLumenTokens.current.iconTint, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(t("本地导入 .js"), color = LocalLumenTokens.current.textPrimary, fontSize = 12.5.sp)
                        }
                    }
                }
            }

            if (plugins.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.04f))
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Extension, contentDescription = null, tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.35f), modifier = Modifier.size(38.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(t("尚未安装任何音源插件"), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f), fontSize = 14.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(t("请先在后台添加音源后点击上方“立即同步音源”，或直接导入 .js 插件"), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.48f), fontSize = 12.sp)
                        }
                    }
                }
            }

            itemsIndexed(plugins, key = { _, item -> item.id }) { idx, plugin ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.surfaceCard)
                        .border(0.8.dp, tokens.cardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(plugin.name, color = LocalLumenTokens.current.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(6.dp))
                            Text("v${plugin.version}", color = tokens.accent, fontSize = 11.5.sp)
                        }
                        if (plugin.author.isNotBlank()) {
                            Text(t("作者：%s", plugin.author), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.52f), fontSize = 11.5.sp)
                        }
                    }
                    if (idx > 0) {
                        IconButton(onClick = { onMovePlugin(plugin.id, -1) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = t("上移"), tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                        }
                    }
                    if (idx < plugins.lastIndex) {
                        IconButton(onClick = { onMovePlugin(plugin.id, 1) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = t("下移"), tint = LocalLumenTokens.current.iconTint.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                        }
                    }
                    Switch(
                        checked = plugin.enabled,
                        onCheckedChange = { onTogglePlugin(plugin.id, it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent)
                    )
                    IconButton(onClick = { onRemovePlugin(plugin.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = t("删除"), tint = Color(0xFFFF7A85), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    if (showAddUrlDialog) {
        AlertDialog(
            onDismissRequest = { showAddUrlDialog = false },
            containerColor = LocalLumenTokens.current.surfaceElevated,
            title = { Text(t("从 URL 导入插件"), color = LocalLumenTokens.current.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://.../plugin.js", color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.4f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = LocalLumenTokens.current.textPrimary, unfocusedTextColor = LocalLumenTokens.current.textPrimary)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val u = urlInput.trim()
                    showAddUrlDialog = false
                    if (u.isNotBlank()) {
                        scope.launch {
                            isSyncing = true
                            runCatching { onInstallFromUrl(u) }
                                .onSuccess { p -> onShowMessage(t("已安装插件：%s", p.name)) }
                                .onFailure { e -> onShowMessage(t("安装失败：%s", e.message ?: "无效链接")) }
                            isSyncing = false
                        }
                    }
                }) { Text(t("导入"), color = tokens.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showAddUrlDialog = false }) { Text("取消", color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.7f)) }
            }
        )
    }

    if (showEditManifestDialog) {
        var editManifest by remember { mutableStateOf(currentManifestUrl) }
        AlertDialog(
            onDismissRequest = { showEditManifestDialog = false },
            containerColor = LocalLumenTokens.current.surfaceElevated,
            title = { Text(t("设置服务器订阅地址"), color = LocalLumenTokens.current.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = editManifest,
                    onValueChange = { editManifest = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = LocalLumenTokens.current.textPrimary, unfocusedTextColor = LocalLumenTokens.current.textPrimary)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    currentManifestUrl = editManifest.trim()
                    onSaveManifestUrl(currentManifestUrl)
                    showEditManifestDialog = false
                }) { Text("保存", color = tokens.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showEditManifestDialog = false }) { Text("取消", color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.7f)) }
            }
        )
    }
}
