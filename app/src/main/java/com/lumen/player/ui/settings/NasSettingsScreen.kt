package com.lumen.player.ui.settings

import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.data.nas.NasConfig
import com.lumen.player.data.nas.NasConfigStore
import com.lumen.player.data.nas.NasDirectoryResult
import com.lumen.player.data.nas.NasMediaSource
import com.lumen.player.data.nas.normalizeWebDavPath
import com.lumen.player.ui.island.AdaptiveTopHeader
import com.lumen.player.ui.island.CutoutIslandSpec
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 家庭 NAS 配置：标准 WebDAV 接入，不绑定任何厂商私有接口。
 * 密码仅以 Android Keystore 密文形式落盘。
 */
@Composable
fun NasSettingsScreen(
    cutoutSpec: CutoutIslandSpec,
    configStore: NasConfigStore,
    nasMediaSource: NasMediaSource,
    onBack: () -> Unit,
    onRefreshLibrary: suspend (forceNas: Boolean) -> Unit
) {
    BackHandler(onBack = onBack)

    val tokens = LocalLumenTokens.current
    val scope = rememberCoroutineScope()
    val syncStatus by nasMediaSource.status.collectAsState()

    var enabled by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf(t("家庭 NAS")) }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("5006") }
    var useHttps by remember { mutableStateOf(true) }
    var basePath by remember { mutableStateOf("/") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var noteIsError by remember { mutableStateOf(false) }
    var subdirsEnabled by remember { mutableStateOf(true) }
    var scanDepth by remember { mutableStateOf(8) }
    var pickedPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var browseOpen by remember { mutableStateOf(false) }
    var browsePath by remember { mutableStateOf("/") }
    var browseResult by remember { mutableStateOf<NasDirectoryResult?>(null) }
    var browseBusy by remember { mutableStateOf(false) }
    var browseNote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val saved = configStore.snapshot()
        enabled = saved.enabled
        label = saved.label.ifBlank { t("家庭 NAS") }
        host = saved.host
        port = saved.port.toString()
        useHttps = saved.useHttps
        basePath = saved.basePath
        username = saved.username
        password = saved.password
        subdirsEnabled = saved.includeSubdirs
        scanDepth = saved.maxDepth
        pickedPaths = saved.selectedPaths
        browsePath = normalizeWebDavPath(saved.basePath)
    }

    fun currentConfig(forceEnabled: Boolean = false) = NasConfig(
        enabled = if (forceEnabled) true else enabled,
        host = host.trim(),
        port = port.toIntOrNull() ?: 5006,
        useHttps = useHttps,
        basePath = basePath,
        username = username.trim(),
        password = password,
        label = label,
        includeSubdirs = subdirsEnabled,
        maxDepth = scanDepth,
        selectedPaths = pickedPaths
    )

    fun loadBrowse(path: String) {
        scope.launch {
            browseBusy = true
            browseResult = null
            browseNote = null
            val result = runCatching {
                nasMediaSource.browseDirectory(currentConfig(forceEnabled = true), path)
            }.getOrElse {
                NasDirectoryResult(currentPath = path, errorMessage = it.message ?: t("读取目录失败"))
            }
            browseResult = result
            browsePath = result.currentPath
            browseBusy = false
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = LocalLumenTokens.current.textPrimary,
        unfocusedTextColor = LocalLumenTokens.current.textPrimary,
        cursorColor = tokens.accent,
        focusedBorderColor = tokens.accent,
        unfocusedBorderColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.22f),
        focusedLabelColor = tokens.accent,
        unfocusedLabelColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.58f)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .navigationBarsPadding()
    ) {
        AdaptiveTopHeader(
            spec = cutoutSpec,
            needsWideTrailing = false,
            leading = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("返回"), tint = LocalLumenTokens.current.iconTint)
                    }
                    Text(t("家庭 NAS"), color = LocalLumenTokens.current.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            },
            trailing = {}
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 状态总览
            item {
                NasCard(title = t("连接状态")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Cloud,
                            contentDescription = null,
                            tint = if (enabled && syncStatus.error == null) tokens.accent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.45f),
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (!enabled) t("未启用") else if (syncStatus.error != null) t("同步异常") else t("已连接"),
                                color = LocalLumenTokens.current.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = t("音频 %d 首 · 视频 %d 部", syncStatus.audioCount, syncStatus.videoCount),
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.58f),
                                fontSize = 12.sp
                            )
                        }
                    }
                    if (syncStatus.lastSyncAt > 0L) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = t("上次同步：") + SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
                                .format(Date(syncStatus.lastSyncAt)),
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.48f),
                            fontSize = 11.5.sp
                        )
                    }
                    syncStatus.error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = Color(0xFFFF7B84), fontSize = 12.sp)
                    }
                    note?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            color = if (noteIsError) Color(0xFFFF7B84) else Color(0xFF7BE0A8),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // 连接参数
            item {
                NasCard(title = t("连接参数")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t("启用家庭 NAS"), color = LocalLumenTokens.current.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(t("关闭后远端媒体不再出现在曲库中"), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.55f), fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = tokens.onAccent,
                                checkedTrackColor = tokens.accent,
                                uncheckedThumbColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f),
                                uncheckedTrackColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.14f)
                            )
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    NasField(label, { label = it }, t("显示名称"), fieldColors)
                    NasField(host, { host = it }, "NAS 地址（IP 或域名，不带 http://）", fieldColors)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NasField(
                            port, { port = it.filter { ch -> ch.isDigit() }.take(5) },
                            t("端口"), fieldColors, Modifier.weight(1f), KeyboardType.Number
                        )
                        NasField(
                            basePath, { basePath = it },
                            t("共享目录路径"), fieldColors, Modifier.weight(1.4f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t("使用 HTTPS"), color = LocalLumenTokens.current.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                t("常用端口 5006（HTTPS）/ 5005（HTTP）"),
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.55f),
                                fontSize = 11.5.sp
                            )
                        }
                        Switch(
                            checked = useHttps,
                            onCheckedChange = {
                                useHttps = it
                                port = if (it) "5006" else "5005"
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = tokens.onAccent,
                                checkedTrackColor = tokens.accent,
                                uncheckedThumbColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f),
                                uncheckedTrackColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.14f)
                            )
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    NasField(username, { username = it }, t("账号"), fieldColors)
                    NasField(
                        password, { password = it }, t("密码"), fieldColors,
                        Modifier.fillMaxWidth(), KeyboardType.Password,
                        isPassword = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            t("密码由系统密钥库加密后保存，应用内不写入明文"),
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.5f),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // 子目录读取 + 目录浏览
            item {
                NasCard(title = t("子目录读取")) {
                    Text(
                        text = if (pickedPaths.isEmpty()) {
                            t("扫描范围：整个共享目录（可在下方多选指定目录）")
                        } else {
                            t("扫描范围：已选 %d 个目录，仅扫描它们及其下级", pickedPaths.size)
                        },
                        color = if (pickedPaths.isEmpty()) LocalLumenTokens.current.textPrimary.copy(alpha = 0.6f) else tokens.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (pickedPaths.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        NasSelectedPaths(pickedPaths) { path ->
                            pickedPaths = pickedPaths - path
                            browseNote = null
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                t("递归读取子目录"),
                                color = LocalLumenTokens.current.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                t("开启后会自动进入共享目录下的所有子文件夹"),
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.55f),
                                fontSize = 11.5.sp
                            )
                        }
                        Switch(
                            checked = subdirsEnabled,
                            onCheckedChange = { subdirsEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = tokens.onAccent,
                                checkedTrackColor = tokens.accent,
                                uncheckedThumbColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f),
                                uncheckedTrackColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.14f)
                            )
                        )
                    }

                    if (subdirsEnabled) {
                        Spacer(Modifier.height(14.dp))
                        Text(t("扫描深度"), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.75f), fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 4, 8, 16).forEach { depth ->
                                Button(
                                    onClick = { scanDepth = depth },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 7.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (scanDepth == depth) tokens.accent else tokens.surfaceElevated,
                                        contentColor = if (scanDepth == depth) tokens.onAccent else LocalLumenTokens.current.textPrimary
                                    )
                                ) {
                                    Text(if (depth == 16) t("全部") else t("%d 层", depth), fontSize = 12.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            t("当前最多向下读取 %d 层；目录很多时建议指定更具体的共享目录", scanDepth),
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.5f),
                            fontSize = 11.sp
                        )
                    }

                    syncStatus.stats?.let { stats ->
                        Spacer(Modifier.height(14.dp))
                        Text(
                            t("上次扫描：%d 个目录 · %d 次请求 · ", stats.scannedDirs, stats.requests) +
                                t("%.1f 秒", String.format(Locale.getDefault(), "%.1f", stats.elapsedMs / 1000.0)),
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.62f),
                            fontSize = 11.5.sp
                        )
                        stats.truncated?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(it, color = Color(0xFFFFC46B), fontSize = 11.5.sp)
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            browseOpen = !browseOpen
                            if (browseOpen) loadBrowse(normalizeWebDavPath(basePath))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.surfaceElevated,
                            contentColor = LocalLumenTokens.current.textPrimary
                        )
                    ) {
                        Text(if (browseOpen) t("收起目录浏览") else t("浏览 NAS 子目录"), fontSize = 13.sp)
                    }

                    if (browseOpen) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            t("当前目录：") + Uri.decode(browsePath),
                            color = tokens.accent,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { browseResult?.parentPath?.let { loadBrowse(it) } },
                                enabled = browseResult?.parentPath != null && !browseBusy,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.surfaceElevated,
                                    contentColor = LocalLumenTokens.current.textPrimary
                                )
                            ) { Text(t("返回上级"), fontSize = 12.sp) }
                            Button(
                                onClick = {
                                    basePath = Uri.decode(browsePath)
                                    pickedPaths = emptyList()
                                    browseNote = t("已设为共享目录（多选已清空），请点击「保存并同步」生效")
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.accent,
                                    contentColor = tokens.onAccent
                                )
                            ) { Text(t("设为共享目录"), fontSize = 12.sp) }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (pickedPaths.isEmpty()) {
                                t("勾选目录可固定扫描范围；未勾选时保存后会扫描整个共享目录")
                            } else {
                                t("已勾选 %d 个目录，点击「保存并同步」后仅扫描这些目录及其下级", pickedPaths.size)
                            },
                            color = if (pickedPaths.isEmpty()) LocalLumenTokens.current.textPrimary.copy(alpha = 0.55f) else Color(0xFF7BE0A8),
                            fontSize = 11.5.sp,
                            lineHeight = 17.sp
                        )
                        if (pickedPaths.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            NasSelectedPaths(pickedPaths) { path ->
                                pickedPaths = pickedPaths - path
                                browseNote = null
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    pickedPaths = emptyList()
                                    browseNote = t("已清空所选目录，保存后将恢复扫描整个共享目录")
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.surfaceElevated,
                                    contentColor = LocalLumenTokens.current.textPrimary
                                )
                            ) { Text(t("清空所选目录（%d）", pickedPaths.size), fontSize = 12.sp) }
                        }
                        browseNote?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, color = Color(0xFF7BE0A8), fontSize = 11.5.sp)
                        }
                        if (browseBusy) {
                            Spacer(Modifier.height(12.dp))
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = tokens.accent,
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                        browseResult?.errorMessage?.let {
                            Spacer(Modifier.height(10.dp))
                            Text(it, color = Color(0xFFFF7B84), fontSize = 11.8.sp)
                        }
                        val listing = browseResult
                        if (listing != null && listing.errorMessage == null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                t("本层直属媒体 %d 个 · 子目录 %d 个", listing.mediaFileCount, listing.folders.size),
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.6f),
                                fontSize = 11.5.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            if (listing.folders.isEmpty()) {
                                Text(
                                    t("该目录下没有更多子目录"),
                                    color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.45f),
                                    fontSize = 11.5.sp
                                )
                            }
                            listing.folders.forEach { folder ->
                                val checked = pickedPaths.contains(folder.path)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (checked) tokens.accent.copy(alpha = 0.14f)
                                            else tokens.surfaceElevated
                                        )
                                        .clickable(enabled = !browseBusy) { loadBrowse(folder.path) }
                                        .padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            pickedPaths = if (isChecked) {
                                                (pickedPaths + folder.path).distinct()
                                            } else {
                                                pickedPaths - folder.path
                                            }
                                            browseNote = null
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = tokens.accent,
                                            uncheckedColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.5f),
                                            checkmarkColor = tokens.onAccent
                                        )
                                    )
                                    Text(
                                        folder.name,
                                        color = LocalLumenTokens.current.textPrimary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("›", color = tokens.accent, fontSize = 19.sp)
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }

            // 操作
            item {
                NasCard(title = t("操作")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (busy) return@Button
                                scope.launch {
                                    busy = true
                                    note = null
                                    val error = runCatching {
                                        nasMediaSource.test(currentConfig(forceEnabled = true))
                                    }.getOrElse { it.message ?: t("测试失败") }
                                    noteIsError = error != null
                                    note = error ?: t("连接成功，账号与共享目录可用")
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.surfaceElevated,
                                contentColor = LocalLumenTokens.current.textPrimary
                            )
                        ) { Text(t("测试连接"), fontSize = 13.sp) }

                        Button(
                            onClick = {
                                if (busy) return@Button
                                scope.launch {
                                    busy = true
                                    note = null
                                    if (host.isBlank() || username.isBlank() || password.isBlank()) {
                                        noteIsError = true
                                        note = t("请先填写地址、账号和密码")
                                        busy = false
                                        return@launch
                                    }
                                    configStore.save(currentConfig())
                                    nasMediaSource.invalidate()
                                    onRefreshLibrary(true)
                                    val status = nasMediaSource.status.value
                                    noteIsError = status.error != null
                                    note = status.error
                                        ?: t("已保存并同步：音频 %d 首 · 视频 %d 部", status.audioCount, status.videoCount)
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.accent,
                                contentColor = tokens.onAccent
                            )
                        ) { Text(t("保存并同步"), fontSize = 13.sp) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (busy) return@Button
                                scope.launch {
                                    busy = true
                                    nasMediaSource.invalidate()
                                    onRefreshLibrary(true)
                                    val status = nasMediaSource.status.value
                                    noteIsError = status.error != null
                                    note = status.error ?: t("列表已刷新")
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.surfaceElevated,
                                contentColor = LocalLumenTokens.current.textPrimary
                            )
                        ) { Text(t("刷新列表"), fontSize = 13.sp) }
                        Button(
                            onClick = {
                                if (busy) return@Button
                                scope.launch {
                                    busy = true
                                    configStore.clear()
                                    nasMediaSource.clear()
                                    enabled = false
                                    host = ""
                                    username = ""
                                    password = ""
                                    pickedPaths = emptyList()
                                    browseOpen = false
                                    onRefreshLibrary(true)
                                    noteIsError = false
                                    note = t("已断开并清除本机保存的连接信息与密码")
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF5E6C).copy(alpha = 0.18f),
                                contentColor = Color(0xFFFF8A93)
                            )
                        ) { Text(t("断开并清除"), fontSize = 13.sp) }
                    }
                    if (busy) {
                        Spacer(Modifier.height(14.dp))
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = tokens.accent,
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }
            }

            // 使用说明
            item {
                NasCard(title = t("使用说明")) {
                    NasHint(t("1. 在 NAS 的文件共享协议设置中启用 WebDAV，并只把媒体目录加入可见范围。"))
                    NasHint(t("2. 建议单独创建只读账号；仅在内网使用，不要把 WebDAV 直接暴露到公网。"))
                    NasHint(t("3. HTTPS 自签名证书会连接失败，可改用 HTTP 端口或在系统中安装证书。"))
                    NasHint(t("4. 「浏览 NAS 子目录」可逐级进入文件夹并勾选多个目录；已选目录会列出完整路径，可逐条移除。保存后后续同步只扫描这些目录及其下级。"))
                    NasHint(t("5. 也可以把当前目录「设为共享目录」来缩小范围；这一步会清空多选。"))
                    NasHint(t("6. 递归扫描默认开启，深度可调；目录极多时建议用多选固定扫描范围。"))
                    NasHint(t("7. 同步结果会缓存在本机，冷启动立即显示上次列表，后台再增量刷新。"))
                    NasHint(t("8. 远端媒体会合并进曲库，在音乐 / 视频页的「文件夹」分组中以「NAS ·」开头显示；不支持「从磁盘删除」，移除请用「仅从列表移除」。"))
                    NasHint(t("9. 若 NAS 升级后连接失败，请重新检查 WebDAV 服务是否被系统更新关闭。"))
                }
            }
        }
    }
}

/** 已选目录的完整路径清单，可逐条移除。 */
@Composable
private fun NasSelectedPaths(
    paths: List<String>,
    onRemove: (String) -> Unit
) {
    val tokens = LocalLumenTokens.current
    Column {
        Text(
            t("已选目录（%d）", paths.size),
            color = tokens.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(6.dp))
        paths.forEach { path ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(tokens.surfaceElevated)
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Uri.decode(path),
                    color = LocalLumenTokens.current.textPrimary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { onRemove(path) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) { Text(t("移除"), color = Color(0xFFFF8A93), fontSize = 11.5.sp) }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun NasCard(title: String, content: @Composable () -> Unit) {
    val tokens = LocalLumenTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tokens.surfaceCard)
            .border(0.7.dp, tokens.cardBorderTop, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Text(title, color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun NasField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    colors: androidx.compose.material3.TextFieldColors,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true,
        modifier = modifier,
        colors = colors,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None
    )
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun NasHint(text: String) {
    Text(
        text = text,
        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.58f),
        fontSize = 11.8.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}
