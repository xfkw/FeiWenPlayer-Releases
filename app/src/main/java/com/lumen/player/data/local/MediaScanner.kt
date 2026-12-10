package com.lumen.player.data.local

import android.content.ContentUris
import com.lumen.player.ui.i18n.t
import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.lumen.player.domain.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

class MediaScanner(private val context: Context) {

    private val audioExtensions = setOf(
        "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "alac", "ape",
        "wma", "dsf", "dff", "aiff", "aif", "wv", "mpc", "amr", "mka"
    )

    private val videoExtensions = setOf(
        "mp4", "mkv", "mov", "webm", "avi", "flv", "rmvb", "rm", "ts",
        "m2ts", "3gp", "wmv", "m4v", "mpg", "mpeg", "vob"
    )

    suspend fun scanAll(
        minAudioDurationSec: Int,
        excludedFolders: Set<String>,
        safTreeUris: Set<String>
    ): Pair<List<MediaItemModel>, List<MediaItemModel>> = withContext(Dispatchers.IO) {
        val audioMap = LinkedHashMap<String, MediaItemModel>()
        val videoMap = LinkedHashMap<String, MediaItemModel>()

        scanMediaStoreAudio(minAudioDurationSec, excludedFolders).forEach { item ->
            val dedupKey = item.filePath?.lowercase() ?: item.uri
            audioMap[dedupKey] = item
        }

        scanMediaStoreVideo(excludedFolders).forEach { item ->
            val dedupKey = item.filePath?.lowercase() ?: item.uri
            videoMap[dedupKey] = item
        }

        // Deep scan user-authorized SAF directories for rare/unindexed formats (.ape, .dsf, .rmvb, .mkv, etc.)
        for (treeUriStr in safTreeUris) {
            runCatching {
                val treeUri = Uri.parse(treeUriStr)
                val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching
                scanSafDirectory(rootDoc, rootDoc.name ?: "自定义目录", minAudioDurationSec, excludedFolders, audioMap, videoMap)
            }
        }

        val audioList = audioMap.values.sortedBy { it.title.lowercase() }
        val videoList = videoMap.values.sortedByDescending { it.dateAddedSec }
        audioList to videoList
    }

    /**
     * Proactively asks Android MediaStore to index newly copied/unindexed local media files
     * (e.g. USB-transferred folders like /sdcard/mv) before querying MediaStore.
     */
    suspend fun triggerMediaStoreRescan(maxWaitMs: Long = 6000L): Int = withContext(Dispatchers.IO) {
        val root = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
            ?: return@withContext 0
        if (!root.exists() || !root.isDirectory) return@withContext 0

        val skipTopDirs = setOf("android", "pictures", "notifications", "alarms", "ringtones", "dcim")
        val collectedPaths = ArrayList<String>(256)

        fun collectDir(dir: File, depth: Int) {
            if (depth > 4 || collectedPaths.size >= 2500) return
            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (child in children) {
                if (collectedPaths.size >= 2500) break
                val name = child.name
                if (name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (depth == 0 && name.lowercase() in skipTopDirs) continue
                    collectDir(child, depth + 1)
                } else if (child.isFile) {
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext in audioExtensions || ext in videoExtensions) {
                        collectedPaths += child.absolutePath
                    }
                }
            }
        }

        collectDir(root, 0)
        if (collectedPaths.isEmpty()) return@withContext 0

        withTimeoutOrNull(maxWaitMs) {
            suspendCancellableCoroutine<Int> { cont ->
                val remaining = AtomicInteger(collectedPaths.size)
                MediaScannerConnection.scanFile(
                    context,
                    collectedPaths.toTypedArray(),
                    null
                ) { _, _ ->
                    if (remaining.decrementAndGet() <= 0 && cont.isActive) {
                        cont.resume(collectedPaths.size)
                    }
                }
            }
        } ?: collectedPaths.size
    }

    private fun scanMediaStoreAudio(
        minDurationSec: Int,
        excludedFolders: Set<String>
    ): List<MediaItemModel> {
        val result = mutableListOf<MediaItemModel>()
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.RELATIVE_PATH)
            add(MediaStore.Audio.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val minDurationMs = minDurationSec * 1000L
        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(minDurationMs.toString())

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                val addedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val relPath = if (relCol >= 0) cursor.getString(relCol) else null
                    val folderPath = extractFolderPath(filePath, relPath)
                    if (folderPath in excludedFolders) continue

                    val lowerPath = (filePath ?: relPath ?: "").lowercase()
                    if (lowerPath.contains("whatsapp") || lowerPath.contains("micromsg/voice") || lowerPath.contains("/ringtones")) {
                        continue
                    }

                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val albumId = cursor.getLong(albumIdCol)
                    val artUri = if (albumId > 0) {
                        ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId).toString()
                    } else null

                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: filePath?.let { File(it).nameWithoutExtension }
                        ?: "未知曲目"
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "未知艺术家" else rawArtist
                    val rawAlbum = cursor.getString(albumCol)
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") "未知专辑" else rawAlbum
                    val mime = cursor.getString(mimeCol) ?: "audio/*"
                    val durationMs = cursor.getLong(durCol)
                    val bitrateKbps = if (bitrateCol >= 0) (cursor.getInt(bitrateCol) / 1000) else 0
                    val dateAdded = if (addedCol >= 0) cursor.getLong(addedCol) else 0L

                    val ext = filePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
                    val badge = resolveAudioBadge(ext, mime, bitrateKbps)

                    result += MediaItemModel(
                        id = "audio_$id",
                        uri = contentUri.toString(),
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationMs,
                        folderName = extractFolderName(folderPath),
                        folderPath = folderPath,
                        mimeType = mime,
                        formatBadge = badge,
                        bitrateKbps = bitrateKbps,
                        isVideo = false,
                        dateAddedSec = dateAdded,
                        artworkUri = artUri,
                        filePath = filePath
                    )
                }
            }
        }
        return result
    }

    private fun scanMediaStoreVideo(excludedFolders: Set<String>): List<MediaItemModel> {
        val result = mutableListOf<MediaItemModel>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.RELATIVE_PATH,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Video.Media.DURATION} > 1000",
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val relCol = cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                val addedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val wCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val relPath = if (relCol >= 0) cursor.getString(relCol) else null
                    val folderPath = extractFolderPath(filePath, relPath)
                    if (folderPath in excludedFolders) continue

                    val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol) else null
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) else null
                    val title = rawTitle?.takeIf { it.isNotBlank() }
                        ?: displayName?.substringBeforeLast('.')
                        ?: "本地视频"

                    val width = if (wCol >= 0) cursor.getInt(wCol) else 0
                    val height = if (hCol >= 0) cursor.getInt(hCol) else 0
                    val mime = cursor.getString(mimeCol) ?: "video/*"
                    val ext = (filePath ?: displayName ?: "").substringAfterLast('.', "").lowercase()
                    val badge = resolveVideoBadge(ext, width, height)

                    result += MediaItemModel(
                        id = "video_$id",
                        uri = contentUri.toString(),
                        title = title,
                        artist = extractFolderName(folderPath),
                        album = "本地视频",
                        durationMs = cursor.getLong(durCol),
                        folderName = extractFolderName(folderPath),
                        folderPath = folderPath,
                        mimeType = mime,
                        formatBadge = badge,
                        width = width,
                        height = height,
                        isVideo = true,
                        dateAddedSec = if (addedCol >= 0) cursor.getLong(addedCol) else 0L,
                        artworkUri = contentUri.toString(),
                        filePath = filePath
                    )
                }
            }
        }
        return result
    }

    private fun scanSafDirectory(
        dir: DocumentFile,
        folderLabel: String,
        minAudioDurationSec: Int,
        excludedFolders: Set<String>,
        audioMap: MutableMap<String, MediaItemModel>,
        videoMap: MutableMap<String, MediaItemModel>,
        depth: Int = 0
    ) {
        if (depth > 4) return
        val folderKey = "saf:$folderLabel"
        if (folderKey in excludedFolders) return

        for (child in dir.listFiles()) {
            if (child.isDirectory) {
                scanSafDirectory(
                    child,
                    child.name ?: folderLabel,
                    minAudioDurationSec,
                    excludedFolders,
                    audioMap,
                    videoMap,
                    depth + 1
                )
            } else if (child.isFile) {
                val name = child.name ?: continue
                val ext = name.substringAfterLast('.', "").lowercase()
                val isAudio = ext in audioExtensions
                val isVideo = ext in videoExtensions
                if (!isAudio && !isVideo) continue

                val uriStr = child.uri.toString()
                val alreadyPresent = audioMap.values.any { it.filePath?.endsWith("/$name", true) == true || it.uri == uriStr } ||
                    videoMap.values.any { it.filePath?.endsWith("/$name", true) == true || it.uri == uriStr }
                if (alreadyPresent) continue

                val meta = extractSafMetadata(child.uri)
                val duration = meta.durationMs
                if (isAudio && duration in 1L until (minAudioDurationSec * 1000L)) continue

                val baseTitle = meta.title?.takeIf { it.isNotBlank() } ?: name.substringBeforeLast('.')
                val model = MediaItemModel(
                    id = "saf_${uriStr.hashCode()}",
                    uri = uriStr,
                    title = baseTitle,
                    artist = meta.artist?.takeIf { it.isNotBlank() } ?: if (isVideo) folderLabel else t("未知艺术家"),
                    album = meta.album?.takeIf { it.isNotBlank() } ?: if (isVideo) "本地视频" else folderLabel,
                    durationMs = duration,
                    folderName = folderLabel,
                    folderPath = folderKey,
                    mimeType = child.type ?: if (isVideo) "video/$ext" else "audio/$ext",
                    formatBadge = if (isVideo) {
                        resolveVideoBadge(ext, meta.width, meta.height)
                    } else {
                        resolveAudioBadge(ext, child.type.orEmpty(), meta.bitrateKbps)
                    },
                    bitrateKbps = meta.bitrateKbps,
                    width = meta.width,
                    height = meta.height,
                    isVideo = isVideo,
                    dateAddedSec = child.lastModified() / 1000L,
                    artworkUri = if (isVideo) uriStr else null,
                    filePath = null
                )

                if (isVideo) {
                    videoMap[uriStr] = model
                } else {
                    audioMap[uriStr] = model
                }
            }
        }
    }

    private data class SafMeta(
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val durationMs: Long = 0L,
        val bitrateKbps: Int = 0,
        val width: Int = 0,
        val height: Int = 0
    )

    private fun extractSafMetadata(uri: Uri): SafMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            SafMeta(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                bitrateKbps = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0) / 1000,
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0,
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            )
        } catch (_: Throwable) {
            SafMeta()
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun findSidecarLrc(item: MediaItemModel): String? {
        val path = item.filePath ?: return null
        val dot = path.lastIndexOf('.')
        if (dot <= 0) return null
        val lrcFile = File(path.substring(0, dot) + ".lrc")
        if (lrcFile.exists() && lrcFile.canRead()) {
            return runCatching { lrcFile.readText(Charsets.UTF_8) }.getOrNull()
        }
        return null
    }

    fun findSidecarSubtitles(item: MediaItemModel): List<Pair<String, Uri>> {
        val path = item.filePath ?: return emptyList()
        val dot = path.lastIndexOf('.')
        if (dot <= 0) return emptyList()
        val base = path.substring(0, dot)
        val result = mutableListOf<Pair<String, Uri>>()
        for (ext in listOf("srt", "vtt", "ass")) {
            val file = File("$base.$ext")
            if (file.exists() && file.canRead()) {
                result += file.name to Uri.fromFile(file)
            }
        }
        return result
    }

    private fun extractFolderPath(filePath: String?, relativePath: String?): String {
        if (!filePath.isNullOrBlank()) {
            return File(filePath).parent ?: "内部存储"
        }
        if (!relativePath.isNullOrBlank()) {
            return relativePath.trimEnd('/')
        }
        return "内部存储"
    }

    private fun extractFolderName(folderPath: String): String {
        if (folderPath.startsWith("saf:")) return folderPath.removePrefix("saf:")
        return folderPath.substringAfterLast('/').ifBlank { "内部存储" }
    }

    private fun resolveAudioBadge(ext: String, mime: String, bitrateKbps: Int): String {
        val lowerMime = mime.lowercase()
        return when {
            ext == "dsf" || ext == "dff" -> "DSD"
            ext == "flac" || lowerMime.contains("flac") -> if (bitrateKbps > 1100) "Hi-Res" else "FLAC"
            ext == "alac" -> "ALAC"
            ext == "ape" -> "APE"
            ext == "wav" || lowerMime.contains("wav") -> "WAV"
            ext == "opus" -> "OPUS"
            ext == "ogg" -> "OGG"
            ext == "wma" -> "WMA"
            ext == "m4a" || ext == "aac" -> "AAC"
            bitrateKbps >= 320 -> "320K"
            ext.isNotBlank() -> ext.uppercase()
            else -> "AUDIO"
        }
    }

    private fun resolveVideoBadge(ext: String, width: Int, height: Int): String {
        val maxDim = maxOf(width, height)
        val resLabel = when {
            maxDim >= 3800 -> "4K"
            maxDim >= 2500 -> "2K"
            maxDim >= 1900 -> "1080P"
            maxDim >= 1200 -> "720P"
            else -> ext.uppercase().ifBlank { "VIDEO" }
        }
        return if (ext == "mkv" || ext == "rmvb" || ext == "avi") {
            if (resLabel == ext.uppercase()) ext.uppercase() else "${ext.uppercase()} · $resLabel"
        } else {
            resLabel
        }
    }
}
