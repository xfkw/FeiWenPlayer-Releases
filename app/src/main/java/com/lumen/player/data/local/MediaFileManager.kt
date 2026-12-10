package com.lumen.player.data.local

import android.app.RecoverableSecurityException
import com.lumen.player.ui.i18n.t
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.lumen.player.domain.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed interface FileOpResult {
    data class Success(val affectedCount: Int = 1) : FileOpResult
    data class NeedsUserConsent(
        val intentSender: IntentSender,
        val onApproved: suspend () -> FileOpResult
    ) : FileOpResult
    data class Error(val message: String) : FileOpResult
}

class MediaFileManager(private val context: Context) {

    fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim('.')
            .ifBlank { "media" }
    }

    fun extractBaseFileName(item: MediaItemModel): Pair<String, String> {
        val fileName = item.filePath?.let { File(it).name }
            ?: queryDisplayName(Uri.parse(item.uri))
            ?: "${item.title}.mp3"
        val dot = fileName.lastIndexOf('.')
        return if (dot > 0 && dot < fileName.length - 1) {
            fileName.substring(0, dot) to fileName.substring(dot)
        } else {
            fileName to ""
        }
    }

    suspend fun renameMediaFile(
        item: MediaItemModel,
        newBaseName: String,
        newTitle: String = newBaseName,
        newArtist: String = item.artist,
        newAlbum: String = item.album
    ): FileOpResult = withContext(Dispatchers.IO) {
        val (_, extWithDot) = extractBaseFileName(item)
        val cleanBase = sanitizeFileName(newBaseName)
        val newDisplayName = cleanBase + extWithDot
        val uri = Uri.parse(item.uri)

        if (item.id.startsWith("saf_")) {
            val ok = runCatching {
                DocumentFile.fromSingleUri(context, uri)?.renameTo(newDisplayName) == true
            }.getOrDefault(false)
            return@withContext if (ok) {
                FileOpResult.Success(1)
            } else {
                FileOpResult.Error("SAF directory rename failed or missing write permission")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return@withContext runCatching {
                val pendingIntent = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                FileOpResult.NeedsUserConsent(pendingIntent.intentSender) {
                    performMediaStoreRename(uri, newDisplayName, newTitle, newArtist, newAlbum, item.isVideo)
                }
            }.getOrElse { e ->
                FileOpResult.Error(e.message ?: "Failed to request file write permission")
            }
        }

        return@withContext try {
            performMediaStoreRename(uri, newDisplayName, newTitle, newArtist, newAlbum, item.isVideo)
        } catch (sec: RecoverableSecurityException) {
            FileOpResult.NeedsUserConsent(sec.userAction.actionIntent.intentSender) {
                performMediaStoreRename(uri, newDisplayName, newTitle, newArtist, newAlbum, item.isVideo)
            }
        } catch (t: Throwable) {
            FileOpResult.Error(t.message ?: "Rename failed")
        }
    }

    suspend fun deleteMediaFiles(
        items: List<MediaItemModel>,
        folderPathToClean: String? = null
    ): FileOpResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext FileOpResult.Success(0)
        // 远端媒体没有本地文件，交给 MediaStore.delete 会失败或产生误导性结果
        if (items.any { it.isRemote }) {
            return@withContext FileOpResult.Error(
                t("家庭 NAS 中的媒体无法从本机删除，请使用「仅从列表移除」")
            )
        }

        val (safItems, mediaStoreItems) = items.partition { it.id.startsWith("saf_") }
        val mediaUris = mediaStoreItems.map { Uri.parse(it.uri) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mediaUris.isNotEmpty()) {
            return@withContext runCatching {
                val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, mediaUris)
                FileOpResult.NeedsUserConsent(pendingIntent.intentSender) {
                    deleteRemainingSafAndFolder(safItems, folderPathToClean, items.size)
                }
            }.getOrElse { e ->
                FileOpResult.Error(e.message ?: "Failed to request file deletion")
            }
        }

        var deleted = 0
        for (idx in mediaStoreItems.indices) {
            val uri = Uri.parse(mediaStoreItems[idx].uri)
            try {
                val count = context.contentResolver.delete(uri, null, null)
                if (count > 0) deleted++
            } catch (sec: RecoverableSecurityException) {
                val remaining = mediaStoreItems.drop(idx) + safItems
                return@withContext FileOpResult.NeedsUserConsent(sec.userAction.actionIntent.intentSender) {
                    deleteMediaFilesApi29Sequential(remaining, folderPathToClean, deleted)
                }
            } catch (_: Throwable) {
            }
        }

        val safResult = deleteRemainingSafAndFolder(safItems, folderPathToClean, deleted)
        return@withContext when (safResult) {
            is FileOpResult.Success -> FileOpResult.Success(maxOf(deleted, safResult.affectedCount))
            else -> safResult
        }
    }

    private suspend fun deleteMediaFilesApi29Sequential(
        remaining: List<MediaItemModel>,
        folderPathToClean: String?,
        alreadyDeleted: Int
    ): FileOpResult = withContext(Dispatchers.IO) {
        var deleted = alreadyDeleted
        val (safItems, mediaItems) = remaining.partition { it.id.startsWith("saf_") }
        mediaItems.forEach { item ->
            runCatching {
                if (context.contentResolver.delete(Uri.parse(item.uri), null, null) > 0) deleted++
            }
        }
        safItems.forEach { item ->
            runCatching {
                if (DocumentFile.fromSingleUri(context, Uri.parse(item.uri))?.delete() == true) deleted++
            }
        }
        tryCleanEmptyFolder(folderPathToClean)
        FileOpResult.Success(deleted)
    }

    private suspend fun deleteRemainingSafAndFolder(
        safItems: List<MediaItemModel>,
        folderPathToClean: String?,
        expectedCount: Int
    ): FileOpResult = withContext(Dispatchers.IO) {
        safItems.forEach { item ->
            runCatching {
                DocumentFile.fromSingleUri(context, Uri.parse(item.uri))?.delete()
            }
        }
        tryCleanEmptyFolder(folderPathToClean)
        FileOpResult.Success(expectedCount)
    }

    private suspend fun performMediaStoreRename(
        uri: Uri,
        newDisplayName: String,
        newTitle: String,
        newArtist: String,
        newAlbum: String,
        isVideo: Boolean
    ): FileOpResult = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, newDisplayName)
            put(MediaStore.MediaColumns.TITLE, newTitle.ifBlank { newDisplayName.substringBeforeLast('.') })
            if (!isVideo) {
                if (newArtist.isNotBlank()) put(MediaStore.Audio.Media.ARTIST, newArtist)
                if (newAlbum.isNotBlank()) put(MediaStore.Audio.Media.ALBUM, newAlbum)
            }
        }
        val rows = runCatching { context.contentResolver.update(uri, values, null, null) }.getOrElse {
            // Some OEM MediaProviders reject editing TITLE/ARTIST alongside DISPLAY_NAME; retry DISPLAY_NAME only.
            val fallback = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, newDisplayName)
            }
            context.contentResolver.update(uri, fallback, null, null)
        }
        if (rows > 0) {
            FileOpResult.Success(rows)
        } else {
            FileOpResult.Error("MediaStore returned 0 updated rows")
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun tryCleanEmptyFolder(folderPath: String?) {
        if (folderPath.isNullOrBlank() || folderPath.startsWith("saf:")) return
        runCatching {
            val dir = File(folderPath)
            if (dir.isDirectory && (dir.list()?.isEmpty() == true)) {
                dir.delete()
            }
        }
    }
}
