package com.lumen.player.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.BuildConfig
import com.lumen.player.data.local.CarCockpitStyle
import com.lumen.player.data.local.CarColorPalette
import com.lumen.player.data.local.CarUiMode
import com.lumen.player.data.local.TrackSwitchAnimationStyle
import com.lumen.player.data.local.UserPreferences
import com.lumen.player.data.local.VinylRhythmStyle
import com.lumen.player.domain.model.AppThemeStyle
import com.lumen.player.ui.components.bouncyClickable
import com.lumen.player.ui.i18n.AppLanguage
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.theme.LocalLumenTokens

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    topSafePadding: Dp,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (AppThemeStyle) -> Unit,
    onSelectTrackSwitchAnim: (TrackSwitchAnimationStyle) -> Unit,
    onTogglePlayerEffects: (Boolean) -> Unit,
    onSelectVinylRhythmStyle: (VinylRhythmStyle) -> Unit,
    onToggleMilestoneWhispers: (Boolean) -> Unit,
    onToggleLoveEasterEgg: (Boolean) -> Unit,
    onToggleHapticFeedback: (Boolean) -> Unit,
    onSelectCarUiMode: (CarUiMode) -> Unit,
    onSelectCarCockpitStyle: (CarCockpitStyle) -> Unit,
    onSelectCarColorPalette: (CarColorPalette) -> Unit,
    onToggleCarSteerChannelKeys: (Boolean) -> Unit,
    onToggleHideStatusBar: (Boolean) -> Unit,
    onToggleShowMiniBar: (Boolean) -> Unit,
    onToggleUseVinylMode: (Boolean) -> Unit,
    onSetMinDuration: (Int) -> Unit,
    onToggleTopMicroLyrics: (Boolean) -> Unit,
    onToggleGlobalIsland: (Boolean) -> Unit,
    onToggleAutoOnlineLyrics: (Boolean) -> Unit,
    onToggleAutoOnlineArtwork: (Boolean) -> Unit,
    onToggleShowTranslation: (Boolean) -> Unit,
    onAddSafFolder: (Uri) -> Unit,
    onRestoreHidden: () -> Unit,
    onClearCaches: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onAddSafFolder(uri)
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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = Color.White)
            }
            Text(strings.settingsTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Language Selector (中文 / EN / 日本語 / 한국어)
            item {
                SectionCard(title = strings.sectionLanguage) {
                    Text(
                        text = strings.languageSubtitle,
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = prefs.appLanguage == lang
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) tokens.accent else Color.White.copy(alpha = 0.08f))
                                    .border(
                                        width = if (selected) 1.dp else 0.5.dp,
                                        color = if (selected) tokens.accent else Color.White.copy(alpha = 0.12f),
                                        shape = CircleShape
                                    )
                                    .bouncyClickable { onSelectLanguage(lang) }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = lang.nativeLabel,
                                    color = if (selected) tokens.onAccent else Color.White.copy(alpha = 0.84f),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Theme Picker
            item {
                SectionCard(title = strings.sectionTheme) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeStyle.entries.forEach { style ->
                            val selected = style == prefs.themeStyle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) tokens.accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f))
                                    .border(
                                        width = if (selected) 1.dp else 0.5.dp,
                                        color = if (selected) tokens.accent else Color.White.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .bouncyClickable { onSelectTheme(style) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.themeName(style), color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text(strings.themeSubtitle(style), color = Color.White.copy(alpha = 0.58f), fontSize = 11.5.sp)
                                }
                                if (selected) {
                                    Text(strings.currentBadge, color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(strings.trackSwitchAnimTitle, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TrackSwitchAnimationStyle.entries.forEach { animStyle ->
                            val selected = animStyle == prefs.trackSwitchAnim
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) tokens.accent else Color.White.copy(alpha = 0.08f))
                                    .bouncyClickable { onSelectTrackSwitchAnim(animStyle) }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = strings.trackSwitchAnimName(animStyle),
                                    color = if (selected) tokens.onAccent else Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Player Effects & Interactive Feedback Toggles
            item {
                SectionCard(title = strings.sectionEffectsTitle) {
                    ToggleRow(
                        title = strings.toggleEffectsLabel,
                        subtitle = "4 套胶片律动特效 · 免权限驱动",
                        checked = prefs.enablePlayerEffects,
                        onCheckedChange = onTogglePlayerEffects
                    )
                    if (prefs.enablePlayerEffects) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VinylRhythmStyle.entries.forEach { style ->
                                val selected = style == prefs.vinylRhythmStyle
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) tokens.accent else Color.White.copy(alpha = 0.08f))
                                        .bouncyClickable { onSelectVinylRhythmStyle(style) }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = style.labelZh,
                                        color = if (selected) tokens.onAccent else Color.White.copy(alpha = 0.78f),
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(
                        title = strings.toggleWhispersLabel,
                        subtitle = "1 / 3 / 5 / 10 / 20 / 50 / 100",
                        checked = prefs.enableMilestoneWhispers,
                        onCheckedChange = onToggleMilestoneWhispers
                    )
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(
                        title = strings.toggleLoveEggLabel,
                        subtitle = "5x ≤ 300ms",
                        checked = prefs.enableLoveEasterEgg,
                        onCheckedChange = onToggleLoveEasterEgg
                    )
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(
                        title = strings.toggleHapticLabel,
                        subtitle = "HapticFeedback",
                        checked = prefs.enableHapticFeedback,
                        onCheckedChange = onToggleHapticFeedback
                    )
                }
            }

            // Display & Island Options
            item {
                SectionCard(title = strings.sectionDisplayIsland) {
                    ToggleRow(
                        title = strings.showMiniBarTitle,
                        subtitle = strings.showMiniBarDesc,
                        checked = prefs.showMiniPlayerBar,
                        onCheckedChange = onToggleShowMiniBar
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = strings.hideStatusBarTitle,
                        subtitle = strings.hideStatusBarDesc,
                        checked = prefs.hideStatusBar,
                        onCheckedChange = onToggleHideStatusBar
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = strings.vinylDefaultTitle,
                        subtitle = strings.vinylDefaultDesc,
                        checked = prefs.useVinylMode,
                        onCheckedChange = onToggleUseVinylMode
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = strings.topMicroLyricsTitle,
                        subtitle = strings.topMicroLyricsDesc,
                        checked = prefs.enableTopMicroLyrics,
                        onCheckedChange = onToggleTopMicroLyrics
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = strings.globalIslandTitle,
                        subtitle = if (Settings.canDrawOverlays(context)) {
                            strings.globalIslandGranted
                        } else {
                            strings.globalIslandNeedPerm
                        },
                        checked = prefs.enableGlobalIsland,
                        onCheckedChange = { enable ->
                            if (enable && !Settings.canDrawOverlays(context)) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            } else {
                                onToggleGlobalIsland(enable)
                            }
                        }
                    )
                }
            }

            // CarPlay Automotive Mode & Steering Wheel Keys
            item {
                SectionCard(title = strings.sectionCarMode) {
                    Text(strings.carUiModeTitle, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            CarUiMode.AUTO to strings.carUiModeAuto,
                            CarUiMode.ALWAYS_CAR to strings.carUiModeAlwaysCar,
                            CarUiMode.ALWAYS_PHONE to strings.carUiModeAlwaysPhone
                        ).forEach { (mode, label) ->
                            val selected = mode == prefs.carUiMode
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) tokens.accent else Color.White.copy(alpha = 0.08f))
                                    .bouncyClickable { onSelectCarUiMode(mode) }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) tokens.onAccent else Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(strings.carCockpitStyleTitle, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CarCockpitStyle.entries.forEach { style ->
                            val selected = style == prefs.carCockpitStyle
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) tokens.accent else Color.White.copy(alpha = 0.08f))
                                    .bouncyClickable { onSelectCarCockpitStyle(style) }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = strings.carStyleName(style),
                                    color = if (selected) tokens.onAccent else Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(strings.carPaletteTitle, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CarColorPalette.entries.forEach { palette ->
                            val selected = palette == prefs.carColorPalette
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) tokens.accent else Color.White.copy(alpha = 0.08f))
                                    .bouncyClickable { onSelectCarColorPalette(palette) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(Color(palette.primaryHex))
                                )
                                Text(
                                    text = strings.carPaletteName(palette),
                                    color = if (selected) tokens.onAccent else Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        title = strings.carSteerKeysTitle,
                        subtitle = strings.carSteerKeysDesc,
                        checked = prefs.carSteerChannelKeys,
                        onCheckedChange = onToggleCarSteerChannelKeys
                    )
                }
            }

            // Online Lyrics & Metadata
            item {
                SectionCard(title = strings.sectionOnlineMeta) {
                    ToggleRow(
                        title = strings.autoLyricsTitle,
                        subtitle = strings.autoLyricsDesc,
                        checked = prefs.autoFetchOnlineLyrics,
                        onCheckedChange = onToggleAutoOnlineLyrics
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = strings.autoArtworkTitle,
                        subtitle = strings.autoArtworkDesc,
                        checked = prefs.autoFetchOnlineArtwork,
                        onCheckedChange = onToggleAutoOnlineArtwork
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = strings.showTranslationTitle,
                        subtitle = strings.showTranslationDesc,
                        checked = prefs.showLyricsTranslation,
                        onCheckedChange = onToggleShowTranslation
                    )
                }
            }

            // Media Scan & Rare Formats
            item {
                SectionCard(title = strings.sectionScanFilter) {
                    Text(strings.minAudioDurTitle, color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0 to strings.filterNone,
                            15 to strings.secUnit(15),
                            30 to strings.secUnit(30),
                            60 to strings.secUnit(60)
                        ).forEach { (sec, label) ->
                            val selected = prefs.minAudioDurationSec == sec
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) tokens.accent else Color.White.copy(alpha = 0.08f))
                                    .clickable { onSetMinDuration(sec) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) tokens.onAccent else Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .bouncyClickable { folderPicker.launch(null) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = tokens.accent)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.addSafFolderTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = strings.safFolderSummary(prefs.safTreeUris.size),
                                color = Color.White.copy(alpha = 0.56f),
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    if (prefs.hiddenMediaIds.isNotEmpty() || prefs.excludedFolders.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(tokens.accent.copy(alpha = 0.12f))
                                .border(0.6.dp, tokens.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .bouncyClickable(onClick = onRestoreHidden)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, tint = tokens.accent)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.restoreHiddenTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(strings.restoreHiddenDesc, color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .bouncyClickable(onClick = onClearCaches)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = Color.White.copy(alpha = 0.8f))
                        Spacer(Modifier.width(10.dp))
                        Text(strings.clearCacheTitle, color = Color.White, fontSize = 14.sp)
                    }
                }
            }

            // About & GitHub Online Update Entry
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(tokens.surfaceCard)
                        .border(0.7.dp, tokens.cardBorderTop, RoundedCornerShape(18.dp))
                        .bouncyClickable(onClick = onOpenAbout)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = tokens.accent)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(strings.aboutEntryTitle, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "v${BuildConfig.VERSION_NAME} · ${prefs.authorName}",
                                color = Color.White.copy(alpha = 0.58f),
                                fontSize = 12.sp
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.55f))
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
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
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalLumenTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.White.copy(alpha = 0.56f), fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.onAccent,
                checkedTrackColor = tokens.accent,
                uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
            )
        )
    }
}
