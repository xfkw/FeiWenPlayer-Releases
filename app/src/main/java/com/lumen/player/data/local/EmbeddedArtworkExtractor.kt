package com.lumen.player.data.local

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * L0 封面来源：直接读取音频文件内嵌的 APIC 图片。
 *
 * 背景：扫描走 MediaStore，封面 URI 是 content://media/external/audio/albumart/{albumId}。
 * 大量下载/转录/合并的歌曲虽然文件内部带有可用的内嵌封面，但 MediaProvider 并未为其生成
 * albumart 缩略图，导致列表里长期显示占位块。
 *
 * 这一层零网络、命中率最高，应在任何在线搜索之前执行。
 */
class EmbeddedArtworkExtractor(private val context: Context) {

    private val dir: File by lazy {
        File(context.cacheDir, "embedded_artwork").apply {
            if (!exists()) runCatching { mkdirs() }
        }
    }

    /**
     * 提取并落盘内嵌封面。
     * @return 可直接交给图片加载器的 file:// 地址；无内嵌封面时返回 null。
     */
    suspend fun extract(itemId: String, uri: String, filePath: String?): String? =
        withContext(Dispatchers.IO) {
            val target = File(dir, "${safeName(itemId)}.img")
            if (target.exists() && target.length() > MIN_BYTES) {
                return@withContext "file://${target.absolutePath}"
            }

            val bytes = readEmbeddedPicture(uri, filePath) ?: return@withContext null
            if (bytes.size < MIN_BYTES) return@withContext null

            val written = runCatching { target.writeBytes(bytes) }.isSuccess
            if (!written) return@withContext null
            "file://${target.absolutePath}"
        }

    private fun readEmbeddedPicture(uri: String, filePath: String?): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            val prepared = runCatching {
                val local = filePath?.takeIf { it.isNotBlank() }?.let { File(it) }
                if (local != null && local.exists() && local.canRead()) {
                    retriever.setDataSource(local.absolutePath)
                } else {
                    retriever.setDataSource(context, Uri.parse(uri))
                }
            }.isSuccess
            if (!prepared) return null
            retriever.embeddedPicture
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun safeName(raw: String): String = runCatching {
        MessageDigest.getInstance("MD5")
            .digest(raw.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }.getOrDefault(raw.hashCode().toString())

    /** 清理已提取的内嵌封面缓存。 */
    fun clear() {
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }

    private companion object {
        /** 小于 512 字节的图片基本是坏数据，直接视为无封面。 */
        const val MIN_BYTES = 512L
    }
}
