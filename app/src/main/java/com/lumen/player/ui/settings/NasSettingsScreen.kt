package com.lumen.player.ui.settings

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import com.lumen.player.data.nas.NasMediaSource
import com.lumen.player.ui.island.AdaptiveTopHeader
import com.lumen.player.ui.island.CutoutIslandSpec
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
    var label by remember { mutableStateOf("家庭 NAS") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("5006") }
    var useHttps by remember { mutableStateOf(true) }
    var basePath by remember { mutableStateOf("/") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var noteIsError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val saved = configStore.snapshot()
        enabled = saved.enabled
        label = saved.label
        host = saved.host
        port = saved.port.toString()
        useHttps = saved.useHttps
        basePath = saved.basePath
        username = saved.username
        password = saved.password
    }

    fun currentConfig(forceEnabled: Boolean = false) = NasConfig(
        enabled = if (forceEnabled) true else enabled,
        host = host.trim(),
        port = port.toIntOrNull() ?: 5006,
        useHttps = useHttps,
        basePath = basePath,
        username = username.trim(),
        password = password,
        label = label
    )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = tokens.accent,
        focusedBorderColor = tokens.accent,
        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
        focusedLabelColor = tokens.accent,
        unfocusedLabelColor = Color.White.copy(alpha = 0.58f)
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
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
                    }
                    Text("家庭 NAS", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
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
                NasCard(title = "连接状态") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Cloud,
                            contentDescription = null,
                            tint = if (enabled && syncStatus.error == null) tokens.accent else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (!enabled) "未启用" else if (syncStatus.error != null) "同步异常" else "已连接",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "音频 ${syncStatus.audioCount} 首 · 视频 ${syncStatus.videoCount} 部",
                                color = Color.White.copy(alpha = 0.58f),
                                fontSize = 12.sp
                            )
                        }
                    }
                    if (syncStatus.lastSyncAt > 0L) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "上次同步：" + SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
                                .format(Date(syncStatus.lastSyncAt)),
                            color = Color.White.copy(alpha = 0.48f),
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
                NasCard(title = "连接参数") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("启用家庭 NAS", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("关闭后远端媒体不再出现在曲库中", color = Color.White.copy(alpha = 0.55f), fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = tokens.onAccent,
                                checkedTrackColor = tokens.accent,
                                uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
                                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                            )
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    NasField(label, { label = it }, "显示名称", fieldColors)
                    NasField(host, { host = it }, "NAS 地址（IP 或域名，不带 http://）", fieldColors)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NasField(
                            port, { port = it.filter { ch -> ch.isDigit() }.take(5) },
                            "端口", fieldColors, Modifier.weight(1f), KeyboardType.Number
                        )
                        NasField(
                            basePath, { basePath = it },
                            "共享目录路径", fieldColors, Modifier.weight(1.4f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("使用 HTTPS", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "常用端口 5006（HTTPS）/ 5005（HTTP）",
                                color = Color.White.copy(alpha = 0.55f),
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
                                uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
                                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                            )
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    NasField(username, { username = it }, "账号", fieldColors)
                    NasField(
                        password, { password = it }, "密码", fieldColors,
                        Modifier.fillMaxWidth(), KeyboardType.Password,
                        isPassword = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "密码由系统密钥库加密后保存，应用内不写入明文",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // 操作
            item {
                NasCard(title = "操作") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (busy) return@Button
                                scope.launch {
                                    busy = true
                                    note = null
                                    val error = runCatching {
                                        nasMediaSource.test(currentConfig(forceEnabled = true))
                                    }.getOrElse { it.message ?: "测试失败" }
                                    noteIsError = error != null
                                    note = error ?: "连接成功，账号与共享目录可用"
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.surfaceElevated,
                                contentColor = Color.White
                            )
                        ) { Text("测试连接", fontSize = 13.sp) }

                        Button(
                            onClick = {
                                if (busy) return@Button
                                scope.launch {
                                    busy = true
                                    note = null
                                    if (host.isBlank() || username.isBlank() || password.isBlank()) {
                                        noteIsError = true
                                        note = "请先填写地址、账号和密码"
                                        busy = false
                                        return@launch
                                    }
                                    configStore.save(currentConfig())
                                    nasMediaSource.invalidate()
                                    onRefreshLibrary(true)
                                    val status = nasMediaSource.status.value
                                    noteIsError = status.error != null
                                    note = status.error
                                        ?: "已保存并同步：音频 ${status.audioCount} 首 · 视频 ${status.videoCount} 部"
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.accent,
                                contentColor = tokens.onAccent
                            )
                        ) { Text("保存并同步", fontSize = 13.sp) }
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
                                    note = status.error ?: "列表已刷新"
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.surfaceElevated,
                                contentColor = Color.White
                            )
                        ) { Text("刷新列表", fontSize = 13.sp) }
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
                                    onRefreshLibrary(true)
                                    noteIsError = false
                                    note = "已断开并清除本机保存的连接信息与密码"
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF5E6C).copy(alpha = 0.18f),
                                contentColor = Color(0xFFFF8A93)
                            )
                        ) { Text("断开并清除", fontSize = 13.sp) }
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
                NasCard(title = "使用说明") {
                    NasHint("1. 在 NAS 的文件共享协议设置中启用 WebDAV，并只把媒体目录加入可见范围。")
                    NasHint("2. 建议单独创建只读账号；仅在内网使用，不要把 WebDAV 直接暴露到公网。")
                    NasHint("3. HTTPS 自签名证书会连接失败，可改用 HTTP 端口或在系统中安装证书。")
                    NasHint("4. 远端媒体会合并进曲库，在音乐 / 视频页的「文件夹」分组中以「NAS ·」开头显示。")
                    NasHint("5. 远端媒体不支持「从磁盘删除」；需要移除请使用「仅从列表移除」。")
                    NasHint("6. 若 NAS 升级后连接失败，请重新检查 WebDAV 服务是否被系统更新关闭。")
                }
            }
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
        color = Color.White.copy(alpha = 0.58f),
        fontSize = 11.8.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}
