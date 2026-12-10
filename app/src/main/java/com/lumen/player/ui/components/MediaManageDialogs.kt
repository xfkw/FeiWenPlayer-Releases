package com.lumen.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.ui.i18n.LocalAppStrings
import com.lumen.player.ui.theme.LocalLumenTokens

sealed interface DeleteTarget {
    data class Single(val item: MediaItemModel) : DeleteTarget
    data class Folder(
        val folderName: String,
        val folderPath: String,
        val items: List<MediaItemModel>
    ) : DeleteTarget
}

@Composable
fun EditMediaDialog(
    item: MediaItemModel,
    initialBaseFileName: String,
    fileExtension: String,
    onDismiss: () -> Unit,
    onSave: (title: String, artist: String, album: String, newBaseFileName: String, renamePhysicalFile: Boolean) -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current

    var title by remember(item.id) { mutableStateOf(item.title) }
    var artist by remember(item.id) { mutableStateOf(item.artist) }
    var album by remember(item.id) { mutableStateOf(item.album) }
    var fileName by remember(item.id) { mutableStateOf(initialBaseFileName) }
    var renamePhysical by remember(item.id) { mutableStateOf(false) }

    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.accent,
        unfocusedBorderColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.22f),
        focusedTextColor = LocalLumenTokens.current.textPrimary,
        unfocusedTextColor = LocalLumenTokens.current.textPrimary,
        cursorColor = tokens.accent,
        focusedLabelColor = tokens.accent,
        unfocusedLabelColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.62f)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLumenTokens.current.surfaceElevated,
        titleContentColor = LocalLumenTokens.current.textPrimary,
        textContentColor = LocalLumenTokens.current.textPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.DriveFileRenameOutline,
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (item.isVideo) strings.editMediaDialogTitleVideo else strings.editMediaDialogTitleSong,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(strings.fieldTitleLabel) },
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    singleLine = true,
                    label = { Text(if (item.isVideo) strings.fieldArtistLabelVideo else strings.fieldArtistLabelSong) },
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!item.isVideo) {
                    OutlinedTextField(
                        value = album,
                        onValueChange = { album = it },
                        singleLine = true,
                        label = { Text(strings.fieldAlbumLabel) },
                        colors = tfColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { next ->
                        fileName = next
                        if (next.trim() != initialBaseFileName) {
                            renamePhysical = true
                        }
                    },
                    singleLine = true,
                    label = { Text(strings.fieldFileNameLabel) },
                    suffix = if (fileExtension.isNotBlank()) {
                        { Text(fileExtension, color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    } else null,
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.05f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = strings.renamePhysicalToggleTitle,
                            color = LocalLumenTokens.current.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = strings.renamePhysicalToggleDesc,
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f),
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                    Switch(
                        checked = renamePhysical,
                        onCheckedChange = { renamePhysical = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = tokens.onAccent,
                            checkedTrackColor = tokens.accent,
                            uncheckedThumbColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f),
                            uncheckedTrackColor = LocalLumenTokens.current.textPrimary.copy(alpha = 0.14f)
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val safeTitle = title.trim().ifBlank { item.title }
                    val safeArtist = artist.trim().ifBlank { item.artist }
                    val safeAlbum = album.trim().ifBlank { item.album }
                    val safeFileName = fileName.trim().ifBlank { initialBaseFileName }
                    onSave(safeTitle, safeArtist, safeAlbum, safeFileName, renamePhysical)
                }
            ) {
                Text(strings.save, color = tokens.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.72f))
            }
        }
    )
}

@Composable
fun DeleteMediaChoiceDialog(
    target: DeleteTarget,
    onDismiss: () -> Unit,
    onDeleteFromListOnly: () -> Unit,
    onDeleteFromDisk: () -> Unit
) {
    val tokens = LocalLumenTokens.current
    val strings = LocalAppStrings.current
    val dangerRed = Color(0xFFFF5E6C)

    val isFolder = target is DeleteTarget.Folder
    val displayTitle = when (target) {
        is DeleteTarget.Single -> target.item.title
        is DeleteTarget.Folder -> target.folderName
    }
    val displaySub = when (target) {
        is DeleteTarget.Single -> "${target.item.folderName} · ${target.item.formatBadge}"
        is DeleteTarget.Folder -> "${target.folderPath} (${target.items.size})"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLumenTokens.current.surfaceElevated,
        titleContentColor = LocalLumenTokens.current.textPrimary,
        textContentColor = LocalLumenTokens.current.textPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isFolder) Icons.Rounded.FolderDelete else Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = dangerRed,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isFolder) strings.deleteFolderDialogTitle else strings.deleteFileDialogTitle,
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.05f))
                        .padding(12.dp)
                ) {
                    Text(
                        text = displayTitle,
                        color = LocalLumenTokens.current.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = displaySub,
                        color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.56f),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Option 1: Remove from Player List Only
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LocalLumenTokens.current.textPrimary.copy(alpha = 0.07f))
                        .border(0.8.dp, tokens.cardBorderTop, RoundedCornerShape(14.dp))
                        .bouncyClickable { onDeleteFromListOnly() }
                        .padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(tokens.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAddCheck,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.deleteOptionListTitle,
                            color = LocalLumenTokens.current.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isFolder) strings.deleteOptionListFolderDesc else strings.deleteOptionListSongDesc,
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.62f),
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                // Option 2: Delete Local File(s) Permanently
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(dangerRed.copy(alpha = 0.11f))
                        .border(0.9.dp, dangerRed.copy(alpha = 0.52f), RoundedCornerShape(14.dp))
                        .bouncyClickable { onDeleteFromDisk() }
                        .padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(dangerRed.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            tint = dangerRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.deleteOptionDiskTitle,
                            color = dangerRed,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when (target) {
                                is DeleteTarget.Single -> strings.deleteOptionDiskFileDesc
                                is DeleteTarget.Folder -> strings.deleteOptionDiskFolderDesc(target.items.size)
                            },
                            color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.68f),
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.78f), fontWeight = FontWeight.Medium)
            }
        }
    )
}
