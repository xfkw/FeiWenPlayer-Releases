package com.lumen.player.data.nas

import android.net.Uri
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/** PROPFIND 返回的目录条目。url 为可直接播放的完整地址。 */
data class WebDavEntry(
    val url: String,
    val name: String,
    val relativeDir: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val contentType: String?
)

data class NasFetchResult(
    val entries: List<WebDavEntry> = emptyList(),
    val errorMessage: String? = null
)

/**
 * 标准 WebDAV 客户端：只依赖 PROPFIND / Basic Auth，
 * 不依赖任何 NAS 厂商私有接口。
 */
class WebDavClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private val propfindBody = """<?xml version="1.0" encoding="utf-8"?>
<D:propfind xmlns:D="DAV:"><D:prop><D:resourcetype/><D:getcontentlength/><D:getlastmodified/><D:getcontenttype/><D:displayname/></D:prop></D:propfind>"""

    /** 测试连接：对根目录做 Depth:0 探测，返回人类可读的错误或 null 表示成功。 */
    suspend fun test(config: NasConfig): String? = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext "请先填写地址、账号和密码"
        runCatching {
            val (code, _) = propfind(config, rootUrl(config), "0")
            when (code) {
                200, 207 -> null
                401, 403 -> "账号或密码不正确，或该账号没有共享目录权限"
                404 -> "目录不存在，请检查共享路径与 NAS 的可见文件夹范围"
                405, 501 -> "服务器未开启 WebDAV 服务，请在 NAS 的文件共享协议设置中启用"
                else -> "NAS 返回 HTTP $code，请检查 WebDAV 端口与协议（HTTP / HTTPS）"
            }
        }.getOrElse { friendlyError(it) }
    }

    /**
     * 递归列出共享目录下的音视频文件。
     * 限制请求数 / 深度 / 文件数，避免超大媒体库阻塞扫描。
     */
    suspend fun listMedia(config: NasConfig): NasFetchResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured || !config.enabled) return@withContext NasFetchResult()
        val root = rootUrl(config)
        val rootDecodedPath = Uri.parse(root).path.orEmpty().trimEnd('/')
        val collected = ArrayList<WebDavEntry>(256)
        val visitedDirs = HashSet<String>()
        val pending = ArrayDeque<Pair<String, Int>>()
        pending.add(root to 0)
        var requests = 0
        var lastError: String? = null

        while (pending.isNotEmpty() && requests < MAX_REQUESTS && collected.size < MAX_FILES) {
            val (dirUrl, depth) = pending.removeFirst()
            if (!visitedDirs.add(dirUrl.trimEnd('/'))) continue
            requests++
            val response = runCatching { propfind(config, dirUrl, "1") }
                .getOrElse {
                    lastError = friendlyError(it)
                    null
                }
            if (response == null) continue
            val (code, body) = response
            if (code !in setOf(200, 207)) {
                lastError = if (lastError == null) httpError(code) else lastError
                continue
            }
            val entries = runCatching { parseMultiStatus(body, root, rootDecodedPath, config.label) }
                .getOrDefault(emptyList())

            for (entry in entries) {
                // PROPFIND Depth:1 会包含目录自身，跳过
                if (entry.url.trimEnd('/') == dirUrl.trimEnd('/')) continue
                if (entry.isDirectory) {
                    if (depth < MAX_DEPTH) pending.add(entry.url to depth + 1)
                    continue
                }
                val ext = entry.name.substringAfterLast('.', "").lowercase()
                if (ext !in MEDIA_EXTENSIONS) continue
                collected += entry
                if (collected.size >= MAX_FILES) break
            }
        }
        NasFetchResult(entries = collected, errorMessage = if (collected.isEmpty()) lastError else null)
    }

    private fun propfind(config: NasConfig, url: String, depth: String): Pair<Int, String> {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", Credentials.basic(config.username, config.password))
            .header("Depth", depth)
            .header("Accept", "application/xml, text/xml")
            .method(
                "PROPFIND",
                propfindBody.toRequestBody("application/xml; charset=utf-8".toMediaType())
            )
            .build()
        client.newCall(request).execute().use { response ->
            return response.code to (response.body?.string().orEmpty())
        }
    }

    private fun rootUrl(config: NasConfig): String {
        val builder = StringBuilder(config.origin)
        val path = config.normalizedPath
        if (path != "/") builder.append(path)
        if (!builder.endsWith("/")) builder.append('/')
        return builder.toString()
    }

    private fun parseMultiStatus(
        xml: String,
        rootUrl: String,
        rootDecodedPath: String,
        label: String
    ): List<WebDavEntry> {
        if (xml.isBlank()) return emptyList()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        val result = mutableListOf<WebDavEntry>()

        var href: String? = null
        var isCollection = false
        var contentLength = 0L
        var lastModified: String? = null
        var contentType: String? = null

        fun reset() {
            href = null; isCollection = false; contentLength = 0L
            lastModified = null; contentType = null
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (localName(parser.name)) {
                    "response" -> reset()
                    "href" -> href = runCatching { parser.nextText() }.getOrNull()
                    "collection" -> isCollection = true
                    "getcontentlength" -> contentLength =
                        runCatching { parser.nextText()?.toLongOrNull() ?: 0L }.getOrDefault(0L)
                    "getlastmodified" -> lastModified = runCatching { parser.nextText() }.getOrNull()
                    "getcontenttype" -> contentType = runCatching { parser.nextText() }.getOrNull()
                }
            } else if (event == XmlPullParser.END_TAG && localName(parser.name) == "response") {
                val rawHref = href
                if (!rawHref.isNullOrBlank()) {
                    val url = buildEntryUrl(rootUrl, rawHref)
                    val decodedPath = Uri.parse(url).path.orEmpty()
                    val parentPath = decodedPath.substringBeforeLast('/')
                    val relative = parentPath.removePrefix(rootDecodedPath).trim('/')
                    val name = decodedPath.substringAfterLast('/')
                    val displayName = if (name.isBlank()) label else name
                    result += WebDavEntry(
                        url = url,
                        name = displayName,
                        relativeDir = relative.ifBlank { label },
                        isDirectory = isCollection || rawHref.trimEnd().endsWith('/'),
                        sizeBytes = contentLength,
                        lastModifiedMs = parseHttpDate(lastModified),
                        contentType = contentType
                    )
                }
            }
            event = runCatching { parser.next() }.getOrDefault(XmlPullParser.END_DOCUMENT)
        }
        return result
    }

    /** 统一把服务器返回的 href 收敛到用户配置的 origin，保证认证头能匹配主机与端口。 */
    private fun buildEntryUrl(rootUrl: String, href: String): String {
        val path = if (href.startsWith("http://", true) || href.startsWith("https://", true)) {
            Uri.parse(href).encodedPath.orEmpty()
        } else {
            if (href.startsWith("/")) href else "/$href"
        }
        val normalized = if (isDirectoryHref(href) && !path.endsWith("/")) "$path/" else path
        return configuredOrigin(rootUrl) + normalized
    }

    private fun configuredOrigin(rootUrl: String): String {
        val scheme = rootUrl.substringBefore("://")
        val authority = rootUrl.substringAfter("://").substringBefore('/')
        return "$scheme://$authority"
    }

    private fun isDirectoryHref(href: String): Boolean = href.trimEnd().endsWith('/')

    private fun localName(name: String?): String = name?.substringAfterLast(':') ?: ""

    private fun parseHttpDate(value: String?): Long {
        if (value.isNullOrBlank()) return 0L
        return runCatching {
            SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US).parse(value)?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun httpError(code: Int): String = when (code) {
        401, 403 -> "账号或密码不正确，或该账号没有共享目录权限（HTTP $code）"
        404 -> "共享目录不存在（HTTP 404）"
        405, 501 -> "服务器未开启 WebDAV 服务（HTTP $code）"
        else -> "NAS 返回 HTTP $code"
    }

    private fun friendlyError(t: Throwable): String {
        val cause = generateSequence(t) { it.cause }.firstOrNull {
            it is UnknownHostException || it is ConnectException ||
                it is SocketTimeoutException || it is SSLException
        } ?: t
        return when (cause) {
            is UnknownHostException -> "找不到主机，请检查 NAS 地址与手机网络"
            is ConnectException -> "无法连接，请确认端口正确、WebDAV 已开启且手机与 NAS 在同一网络"
            is SocketTimeoutException -> "连接超时，请检查 NAS 是否在线或网络是否通畅"
            is SSLException -> "HTTPS 证书不受信任，可改用 HTTP 端口或在系统中安装证书"
            else -> "连接失败：${cause.message ?: cause.javaClass.simpleName}"
        }
    }

    companion object {
        private const val MAX_REQUESTS = 60
        private const val MAX_DEPTH = 3
        private const val MAX_FILES = 1200

        val MEDIA_EXTENSIONS = setOf(
            "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "alac", "ape",
            "wma", "dsf", "dff", "aiff", "aif", "wv", "mpc", "amr", "mka",
            "mp4", "mkv", "mov", "webm", "avi", "flv", "rmvb", "rm", "ts",
            "m2ts", "3gp", "wmv", "m4v", "mpg", "mpeg", "vob"
        )

        val AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "alac", "ape",
            "wma", "dsf", "dff", "aiff", "aif", "wv", "mpc", "amr", "mka"
        )
    }
}
