package com.lumen.player.ui.tools

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.media.AudioToolsEngine
import com.lumen.player.media.SavedMp3Result
import com.lumen.player.ui.components.LumenArtwork
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.components.formatTimeMs
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ToolsSubTab {
    VIDEO_TO_MP3,
    RINGTONE_CLIP;

    // 文案在渲染时取，避免枚举初始化时锁定语言
    val label: String get() = t(
        when (this) {
            VIDEO_TO_MP3 -> t("视频转 MP3")
            RINGTONE_CLIP -> t("铃声剪辑")
        }
    )
}

private enum class PendingExportKind {
    VIDEO_TO_MP3,
    RINGTONE_CLIP
}

@Composable
fun AudioToolsScreen(
    videoItems: List<MediaItemModel>,
    audioItems: List<MediaItemModel>,
    topPadding: Dp,
    bottomPadding: Dp,
    onPauseMainPlayback: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenRepairCenter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLumenTokens.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(ToolsSubTab.VIDEO_TO_MP3) }

    // Video-to-MP3 state
    var isBatchMode by remember { mutableStateOf(false) }
    var selectedVideoIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingVideos by remember { mutableStateOf<List<MediaItemModel>>(emptyList()) }
    var selectedBitrate by remember { mutableIntStateOf(192) }

    // Ringtone clipper state
    var selectedAudioForClip by remember(audioItems) {
        mutableStateOf(audioItems.firstOrNull { it.title.endsWith(".mp3", true) || it.mimeType.contains("mpeg", true) } ?: audioItems.firstOrNull())
    }
    var showAudioPicker by remember { mutableStateOf(false) }
    var waveformBars by remember { mutableStateOf<List<Float>>(emptyList()) }
    var clipStartMs by remember { mutableLongStateOf(0L) }
    var clipEndMs by remember { mutableLongStateOf(30_000L) }
    var fadeInOut by remember { mutableStateOf(true) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var lastSavedRingtone by remember { mutableStateOf<SavedMp3Result?>(null) }

    // Shared folder picker & conversion task state
    var pendingExportKind by remember { mutableStateOf<PendingExportKind?>(null) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var lastTreeUri by remember { mutableStateOf<Uri?>(null) }
    var lastFolderName by remember { mutableStateOf<String?>(null) }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var currentFileTitle by remember { mutableStateOf("") }
    var currentIndex by remember { mutableIntStateOf(0) }
    var totalCount by remember { mutableIntStateOf(0) }
    var currentProgress by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { previewPlayer?.stop(); previewPlayer?.release() }
            previewPlayer = null
        }
    }

    LaunchedEffect(selectedAudioForClip?.id) {
        val item = selectedAudioForClip ?: return@LaunchedEffect
        runCatching { previewPlayer?.stop(); previewPlayer?.release() }
        previewPlayer = null
        isPreviewPlaying = false
        val dur = item.durationMs.coerceAtLeast(1000L)
        clipStartMs = 0L
        clipEndMs = dur.coerceAtMost(30_000L)
        waveformBars = AudioToolsEngine.extractWaveform(context, Uri.parse(item.uri), barCount = 72)
    }

    // Loop preview player within [clipStartMs .. clipEndMs]
    LaunchedEffect(isPreviewPlaying, clipStartMs, clipEndMs) {
        while (isPreviewPlaying) {
            val mp = previewPlayer
            if (mp != null && mp.isPlaying) {
                if (mp.currentPosition >= clipEndMs) {
                    mp.seekTo(clipStartMs.toInt())
                }
            }
            delay(120L)
        }
    }

    fun startVideoConversion(treeUri: Uri?) {
        val targets = pendingVideos
        if (targets.isEmpty() || isProcessing) return
        activeJob = scope.launch {
            isProcessing = true
            totalCount = targets.size
            val savedList = mutableListOf<SavedMp3Result>()
            try {
                targets.forEachIndexed { idx, video ->
                    currentIndex = idx + 1
                    currentFileTitle = video.title
                    currentProgress = 0f
                    val result = AudioToolsEngine.transcodeToMp3(
                        context = context,
                        sourceUri = Uri.parse(video.uri),
                        outputFileName = video.title,
                        targetTreeUri = treeUri,
                        isRingtone = false,
                        bitrateKbps = selectedBitrate,
                        onProgress = { p -> currentProgress = p }
                    )
                    savedList.add(result)
                }
                onRefreshLibrary()
                val dest = savedList.lastOrNull()?.displayPath ?: t("指定文件夹")
                onShowMessage(t("已转换 %d 个 MP3，保存至：%s", savedList.size, dest))
                if (isBatchMode) selectedVideoIds = emptySet()
            } catch (t: Throwable) {
                android.util.Log.e("AudioToolsScreen", "Video-to-MP3 failed", t)
                val detail = t.message?.takeIf { it.isNotBlank() } ?: t.cause?.message ?: t.javaClass.simpleName
                onShowMessage(t("转换失败：%s", detail))
            } finally {
                isProcessing = false
                pendingVideos = emptyList()
            }
        }
    }

    fun startRingtoneExport(treeUri: Uri?) {
        val audio = selectedAudioForClip ?: return
        if (isProcessing) return
        runCatching { previewPlayer?.stop(); previewPlayer?.release() }
        previewPlayer = null
        isPreviewPlaying = false

        activeJob = scope.launch {
            isProcessing = true
            totalCount = 1
            currentIndex = 1
            currentFileTitle = t("%s_铃声", audio.title)
            currentProgress = 0f
            try {
                val res = AudioToolsEngine.transcodeToMp3(
                    context = context,
                    sourceUri = Uri.parse(audio.uri),
                    outputFileName = t("%s_铃声", audio.title),
                    targetTreeUri = treeUri,
                    isRingtone = true,
                    bitrateKbps = 192,
                    startMs = clipStartMs,
                    endMs = clipEndMs,
                    fadeInOutMs = if (fadeInOut) 1000L else 0L,
                    onProgress = { p -> currentProgress = p }
                )
                lastSavedRingtone = res
                onRefreshLibrary()
                onShowMessage(t("铃声已保存至：%s", res.displayPath))
            } catch (t: Throwable) {
                android.util.Log.e("AudioToolsScreen", "Ringtone export failed", t)
                val detail = t.message?.takeIf { it.isNotBlank() } ?: t.cause?.message ?: t.javaClass.simpleName
                onShowMessage(t("铃声截取失败：%s", detail))
            } finally {
                isProcessing = false
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            lastTreeUri = uri
            lastFolderName = DocumentFile.fromTreeUri(context, uri)?.name ?: t("自定义文件夹")
            when (pendingExportKind) {
                PendingExportKind.VIDEO_TO_MP3 -> startVideoConversion(uri)
                PendingExportKind.RINGTONE_CLIP -> startRingtoneExport(uri)
                null -> Unit
            }
            pendingExportKind = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPadding)
    ) {
        // Header（标题与胶囊分两行，英文等长文案不会互相挤压溢出）
        Column {
            Text(
                text = t("音频工具"),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                color = LocalLumenTokens.current.textPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ToolsSubTab.entries.forEach { tab ->
                        val active = tab == activeTab
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) tokens.accent else Color.Transparent)
                                .bouncyClickable { activeTab = tab }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = tab.label,
                                color = if (active) tokens.onAccent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.78f),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // 本地音乐智能修复入口
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.surfaceCard)
                .bouncyClickable { onOpenRepairCenter() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tokens.subtleFill),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = tokens.brandTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = t("本地音乐智能修复"),
                    color = tokens.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = t("检测标签、封面与歌词，批量补全缺失资料"),
                    color = tokens.textTertiary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = tokens.iconTint,
                modifier = Modifier.size(18.dp)
            )
        }

        // Live Transcode Progress Banner
        if (isProcessing) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.accent.copy(alpha = 0.16f))
                    .border(0.8.dp, tokens.accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = t("正在编码 MP3 (%d/%d)：%s", currentIndex, totalCount, currentFileTitle),
                        color = LocalLumenTokens.current.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${(currentProgress * 100).toInt()}%",
                        color = tokens.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = t("取消"),
                        color = Color(0xFFFF7A85),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            activeJob?.cancel()
                            isProcessing = false
                            onShowMessage(t("已取消转换"))
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { currentProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = tokens.accent,
                    trackColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.16f)
                )
            }
        }

        when (activeTab) {
            ToolsSubTab.VIDEO_TO_MP3 -> {
                // Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isBatchMode) t("已选 %d / %d 个视频", selectedVideoIds.size, videoItems.size) else t("点击视频即可提取真 MP3"),
                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.62f),
                        fontSize = 12.5.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isBatchMode && videoItems.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f))
                                    .bouncyClickable {
                                        selectedVideoIds = if (selectedVideoIds.size == videoItems.size) {
                                            emptySet()
                                        } else {
                                            videoItems.map { it.id }.toSet()
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.SelectAll, contentDescription = null, tint = LocalLumenTokens.current.iconTint, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (selectedVideoIds.size == videoItems.size) t("全不选") else t("全选"),
                                        color = LocalLumenTokens.current.textPrimary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isBatchMode) tokens.accent.copy(alpha = 0.25f) else LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f))
                                .border(0.6.dp, if (isBatchMode) tokens.accent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.18f), CircleShape)
                                .bouncyClickable {
                                    isBatchMode = !isBatchMode
                                    if (!isBatchMode) selectedVideoIds = emptySet()
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (isBatchMode) t("退出批量") else t("批量多选"),
                                color = if (isBatchMode) tokens.accent else LocalLumenTokens.current.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (videoItems.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(t("暂无本地视频文件"), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.5f), fontSize = 14.sp)
                    }
                } else {
                    Box(modifier = Modifier.weight(1f)) {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 6.dp,
                                bottom = if (isBatchMode && selectedVideoIds.isNotEmpty()) 88.dp else bottomPadding + 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(videoItems, key = { it.id }) { video ->
                                val checked = video.id in selectedVideoIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (checked) tokens.accent.copy(alpha = 0.16f) else tokens.surfaceCard)
                                        .border(
                                            0.8.dp,
                                            if (checked) tokens.accent else tokens.cardBorder,
                                            RoundedCornerShape(16.dp)
                                        )
                                        .bouncyClickable(enabled = !isProcessing) {
                                            if (isBatchMode) {
                                                selectedVideoIds = if (checked) selectedVideoIds - video.id else selectedVideoIds + video.id
                                            } else {
                                                pendingVideos = listOf(video)
                                                pendingExportKind = PendingExportKind.VIDEO_TO_MP3
                                                showFolderDialog = true
                                            }
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isBatchMode) {
                                        Icon(
                                            imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (checked) tokens.accent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.45f),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    LumenArtwork(
                                        artworkUri = video.artworkUri,
                                        isVideo = true,
                                        cornerRadius = 10.dp,
                                        modifier = Modifier.size(54.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = video.title,
                                            color = LocalLumenTokens.current.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = "${formatTimeMs(video.durationMs)} · ${video.folderName}",
                                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!isBatchMode) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(tokens.accent.copy(alpha = 0.22f))
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(t("转 MP3"), color = tokens.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        if (isBatchMode && selectedVideoIds.isNotEmpty()) {
                            Button(
                                onClick = {
                                    pendingVideos = videoItems.filter { it.id in selectedVideoIds }
                                    pendingExportKind = PendingExportKind.VIDEO_TO_MP3
                                    showFolderDialog = true
                                },
                                enabled = !isProcessing,
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 24.dp, vertical = bottomPadding + 14.dp)
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(t("批量转为 MP3 (%d 个)", selectedVideoIds.size), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            ToolsSubTab.RINGTONE_CLIP -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPadding + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Selected audio card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(tokens.surfaceCard)
                            .border(0.8.dp, tokens.cardBorder, RoundedCornerShape(18.dp))
                            .bouncyClickable { showAudioPicker = true }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tokens.accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = tokens.accent)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedAudioForClip?.title ?: t("请先选择要截取的歌曲"),
                                color = LocalLumenTokens.current.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedAudioForClip?.let { t("%s · 总时长 %s", it.artist, formatTimeMs(it.durationMs)) } ?: t("点击从本地曲库选择"),
                                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f),
                                fontSize = 12.sp
                            )
                        }
                        Text(t("换歌"), color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }

                    val clipAudio = selectedAudioForClip
                    if (clipAudio != null) {
                        val totalDur = clipAudio.durationMs.coerceAtLeast(1000L)
                        val startFrac = (clipStartMs.toFloat() / totalDur).coerceIn(0f, 1f)
                        val endFrac = (clipEndMs.toFloat() / totalDur).coerceIn(startFrac, 1f)
                        val clipLenSec = ((clipEndMs - clipStartMs).coerceAtLeast(0L) / 1000f)

                        // Waveform + RangeSlider card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(tokens.surfaceCard)
                                .border(0.8.dp, tokens.cardBorder, RoundedCornerShape(20.dp))
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(t("截取片段（建议 15–45 秒）"), color = LocalLumenTokens.current.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = String.format("已选 %.1f 秒", clipLenSec),
                                    color = tokens.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            // Waveform visual
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                            ) {
                                val bars = if (waveformBars.isEmpty()) List(72) { 0.4f } else waveformBars
                                val step = size.width / bars.size
                                val barW = (step * 0.58f).coerceAtLeast(2f)
                                bars.forEachIndexed { idx, amp ->
                                    val posFrac = idx.toFloat() / bars.size
                                    val inRange = posFrac in startFrac..endFrac
                                    val h = (size.height * amp).coerceAtLeast(6f)
                                    val top = (size.height - h) / 2f
                                    drawRoundRect(
                                        color = if (inRange) tokens.accent else tokens.iconTint.copy(alpha = 0.35f),
                                        topLeft = Offset(idx * step, top),
                                        size = Size(barW, h),
                                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                    )
                                }
                            }

                            RangeSlider(
                                value = startFrac..endFrac,
                                onValueChange = { range ->
                                    val s = (range.start * totalDur).toLong()
                                    val e = (range.endInclusive * totalDur).toLong().coerceAtLeast(s + 1000L)
                                    clipStartMs = s
                                    clipEndMs = e.coerceAtMost(totalDur)
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.accent,
                                    activeTrackColor = tokens.accent,
                                    inactiveTrackColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.2f)
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(t("起点 %s", formatTimeMs(clipStartMs)), color = LocalLumenTokens.current.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        SmallAdjustPill("-0.5s") {
                                            clipStartMs = (clipStartMs - 500L).coerceAtLeast(0L)
                                        }
                                        SmallAdjustPill("+0.5s") {
                                            clipStartMs = (clipStartMs + 500L).coerceAtMost((clipEndMs - 1000L).coerceAtLeast(0L))
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(t("终点 %s", formatTimeMs(clipEndMs)), color = LocalLumenTokens.current.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        SmallAdjustPill("-0.5s") {
                                            clipEndMs = (clipEndMs - 500L).coerceAtLeast(clipStartMs + 1000L)
                                        }
                                        SmallAdjustPill("+0.5s") {
                                            clipEndMs = (clipEndMs + 500L).coerceAtMost(totalDur)
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(t("首尾 1 秒平滑淡入淡出"), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.85f), fontSize = 13.sp)
                                Switch(
                                    checked = fadeInOut,
                                    onCheckedChange = { fadeInOut = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent)
                                )
                            }
                        }

                        // Preview + Export buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (isPreviewPlaying) {
                                        runCatching { previewPlayer?.stop(); previewPlayer?.release() }
                                        previewPlayer = null
                                        isPreviewPlaying = false
                                    } else {
                                        onPauseMainPlayback()
                                        runCatching {
                                            previewPlayer?.release()
                                            val mp = MediaPlayer().apply {
                                                setDataSource(context, Uri.parse(clipAudio.uri))
                                                prepare()
                                                seekTo(clipStartMs.toInt())
                                                start()
                                            }
                                            previewPlayer = mp
                                            isPreviewPlaying = true
                                        }.onFailure {
                                            onShowMessage(t("无法试听该文件：%s", it.message))
                                        }
                                    }
                                },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = LocalLumenTokens.current.iconTint
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPreviewPlaying) t("停止试听") else t("试听片段"), color = LocalLumenTokens.current.textPrimary)
                            }

                            Button(
                                onClick = {
                                    pendingExportKind = PendingExportKind.RINGTONE_CLIP
                                    showFolderDialog = true
                                },
                                enabled = !isProcessing,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent),
                                modifier = Modifier.weight(1.2f).height(46.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(t("保存铃声片段"), fontWeight = FontWeight.Bold)
                            }
                        }

                        // Saved Ringtone quick-apply card
                        lastSavedRingtone?.let { saved ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF28D17C).copy(alpha = 0.14f))
                                    .border(0.8.dp, Color(0xFF28D17C).copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                    .padding(14.dp)
                            ) {
                                Text(t("已导出铃声：%s", saved.fileName), color = LocalLumenTokens.current.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(t("保存位置：%s", saved.displayPath), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f), fontSize = 12.sp)
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        if (!AudioToolsEngine.canWriteSystemSettings(context)) {
                                            onShowMessage(t("请在系统设置中允许修改系统设置，返回后再点一次即可"))
                                            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                        } else {
                                            val ok = AudioToolsEngine.setAsPhoneRingtone(context, saved.uri)
                                            onShowMessage(if (ok) t("已设为手机来电铃声") else t("设置铃声失败，请到系统声音设置中手动选择"))
                                        }
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28D17C), contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(t("一键设为手机来电铃声"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Folder + Quality Selection Dialog
    if (showFolderDialog) {
        val isVideoTask = pendingExportKind == PendingExportKind.VIDEO_TO_MP3
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            containerColor = LocalLumenTokens.current.surfaceElevated,
            title = {
                Text(
                    text = if (isVideoTask) t("选择 MP3 保存位置") else t("选择铃声保存位置"),
                    color = LocalLumenTokens.current.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (isVideoTask) {
                        Text(t("编码音质（真 MP3 · LAME）"), color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f), fontSize = 12.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(128, 192, 320).forEach { kbps ->
                                val active = selectedBitrate == kbps
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) tokens.accent else LocalLumenTokens.current.textPrimary.copy(alpha = 0.08f))
                                        .bouncyClickable { selectedBitrate = kbps }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "${kbps}k",
                                        color = if (active) tokens.onAccent else LocalLumenTokens.current.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = if (isVideoTask) {
                            t("请选择要将转换后的 MP3 保存到哪个文件夹：")
                        } else {
                            t("请选择要将截取的铃声 MP3 保存到哪个文件夹：")
                        },
                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )
                    if (lastTreeUri != null && lastFolderName != null) {
                        OutlinedButton(
                            onClick = {
                                showFolderDialog = false
                                if (isVideoTask) startVideoConversion(lastTreeUri) else startRingtoneExport(lastTreeUri)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(t("保存到上次文件夹（%s）", lastFolderName))
                        }
                    }
                    Button(
                        onClick = {
                            showFolderDialog = false
                            folderPickerLauncher.launch(null)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(t("选择自定义文件夹…"), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showFolderDialog = false
                            if (isVideoTask) startVideoConversion(null) else startRingtoneExport(null)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isVideoTask) t("保存到默认目录（Music/FeiWenMP3）") else t("保存到默认目录（Ringtones/FeiWen）"))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) {
                    Text("取消", color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.7f))
                }
            }
        )
    }

    // Audio Picker Dialog for Ringtone Clipping
    if (showAudioPicker) {
        AlertDialog(
            onDismissRequest = { showAudioPicker = false },
            containerColor = LocalLumenTokens.current.surfaceElevated,
            title = { Text(t("选择歌曲截取铃声"), color = LocalLumenTokens.current.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(audioItems, key = { it.id }) { song ->
                        val active = song.id == selectedAudioForClip?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) tokens.accent.copy(alpha = 0.18f) else LocalLumenTokens.current.textPrimary.copy(alpha = 0.05f))
                                .clickable {
                                    selectedAudioForClip = song
                                    showAudioPicker = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(song.title, color = LocalLumenTokens.current.textPrimary, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${song.artist} · ${formatTimeMs(song.durationMs)}", color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f), fontSize = 11.5.sp)
                            }
                            if (active) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioPicker = false }) {
                    Text("关闭", color = tokens.accent)
                }
            }
        )
    }
}

@Composable
private fun SmallAdjustPill(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.09f))
            .bouncyClickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(label, color = LocalLumenTokens.current.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
