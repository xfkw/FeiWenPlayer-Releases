package com.lumen.player.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.BuildConfig
import com.lumen.player.data.local.UserPreferences
import com.lumen.player.data.remote.GitHubUpdater
import com.lumen.player.data.remote.UpdateCheckResult
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.theme.LocalLumenTokens
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AboutScreen(
    prefs: UserPreferences,
    updater: GitHubUpdater,
    topSafePadding: Dp,
    onBack: () -> Unit,
    onSaveAuthorAndRepo: (String, String, String) -> Unit
) {
    BackHandler(onBack = onBack)

    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    var isChecking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var installHint by remember { mutableStateOf<String?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }

    val spin = rememberInfiniteTransition(label = "logoGlow")
    val glowAngle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "glowSpin"
    )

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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = Color.White)
            }
            Text(strings.aboutTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // App Identity Hero
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(tokens.accent.copy(alpha = 0.22f), tokens.surfaceCard, tokens.surfaceElevated)
                            )
                        )
                        .border(0.8.dp, tokens.cardBorderTop, RoundedCornerShape(22.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .rotate(glowAngle)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.sweepGradient(
                                        listOf(tokens.accent, tokens.accentSecondary, Color(0xFF284D85), tokens.accent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(RoundedCornerShape(21.dp))
                                .background(Color(0xFF0E111A)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("飞文 · FeiWen", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} · ${strings.heroSubtitle}",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.5.sp
                    )
                }
            }

            // Author & GitHub Repository Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(tokens.surfaceCard)
                        .border(0.7.dp, tokens.cardBorderTop, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.sectionAuthorRepo, color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .bouncyClickable { showEditDialog = true }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.editInfoBtn, color = Color.White, fontSize = 11.5.sp)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(tokens.accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = tokens.accent)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(prefs.authorName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(prefs.authorBio, color = Color.White.copy(alpha = 0.65f), fontSize = 12.5.sp)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .bouncyClickable {
                                runCatching { uriHandler.openUri("https://github.com/${prefs.githubRepoSlug}") }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Code, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(strings.githubRepoLabel, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                Text(prefs.githubRepoSlug, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = strings.openGithubDesc, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                    }
                }
            }

            // GitHub Online Update Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(tokens.surfaceCard)
                        .border(0.7.dp, tokens.cardBorderTop, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.sectionUpdate, color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(Modifier.height(12.dp))

                    when (val result = checkResult) {
                        null -> Text(
                            text = strings.updateIdleDesc,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 13.sp
                        )

                        is UpdateCheckResult.UpToDate -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("${strings.upToDatePrefix} v${result.currentVersion}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        is UpdateCheckResult.Error -> {
                            Text(result.message, color = Color(0xFFFF8A80), fontSize = 13.sp)
                        }

                        is UpdateCheckResult.UpdateAvailable -> {
                            Text("${strings.newVersionFound}: ${result.latestVersion}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(result.releaseNotes, color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp)
                            Spacer(Modifier.height(12.dp))

                            if (isDownloading) {
                                LinearProgressIndicator(
                                    progress = { downloadProgress },
                                    color = tokens.accent,
                                    trackColor = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                Text("${strings.downloadingApk} ${(downloadProgress * 100).toInt()}%", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            } else if (downloadedApk != null) {
                                Button(
                                    onClick = {
                                        val started = updater.installApk(downloadedApk!!)
                                        installHint = if (started) null else strings.unknownAppInstallHint
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(strings.installApkNow, color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                                }
                            } else if (result.apkDownloadUrl != null) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            isDownloading = true
                                            downloadProgress = 0f
                                            downloadedApk = updater.downloadApk(result.apkDownloadUrl) { p ->
                                                downloadProgress = p
                                            }
                                            isDownloading = false
                                            if (downloadedApk == null) {
                                                installHint = strings.downloadFailedHint
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    val mb = if (result.apkSizeBytes > 0) " (${String.format("%.1f MB", result.apkSizeBytes / 1048576f)})" else ""
                                    Text("${strings.downloadUpdateBtn}$mb", color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Button(
                                    onClick = { runCatching { uriHandler.openUri(result.htmlUrl) } },
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(strings.openReleaseBtn, color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            installHint?.let { hint ->
                                Spacer(Modifier.height(6.dp))
                                Text(hint, color = tokens.accent, fontSize = 12.sp)
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            if (!isChecking) {
                                scope.launch {
                                    isChecking = true
                                    downloadedApk = null
                                    installHint = null
                                    checkResult = updater.checkLatestRelease(prefs.githubRepoSlug)
                                    isChecking = false
                                }
                            }
                        },
                        enabled = !isChecking && !isDownloading,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                color = tokens.onAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.checkingUpdateBtn, color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.checkUpdateBtn, color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Open Source Credits
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(tokens.surfaceCard)
                        .border(0.7.dp, tokens.cardBorderTop, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Text(strings.openSourceCreditsTitle, color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "AndroidX Media3 · Jellyfin FFmpeg Decoder · Jetpack Compose · Coil · Room · LRCLIB · OkHttp",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }

    if (showEditDialog) {
        var nameInput by remember { mutableStateOf(prefs.authorName) }
        var bioInput by remember { mutableStateOf(prefs.authorBio) }
        var repoInput by remember { mutableStateOf(prefs.githubRepoSlug) }

        val tfColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = tokens.accent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = tokens.accent,
            focusedLabelColor = tokens.accent,
            unfocusedLabelColor = Color.White.copy(alpha = 0.6f)
        )

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = Color(0xFF151820),
            titleContentColor = Color.White,
            title = { Text(strings.editAuthorDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        label = { Text(strings.authorNameLabel) },
                        colors = tfColors
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it },
                        singleLine = true,
                        label = { Text(strings.authorBioLabel) },
                        colors = tfColors
                    )
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        singleLine = true,
                        label = { Text(strings.githubSlugLabel) },
                        colors = tfColors
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveAuthorAndRepo(nameInput, bioInput, repoInput)
                        checkResult = null
                        showEditDialog = false
                    }
                ) {
                    Text(strings.save, color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(strings.cancel, color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }
}
