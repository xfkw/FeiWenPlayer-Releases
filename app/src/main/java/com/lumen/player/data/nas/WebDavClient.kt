package com.lumen.player.data.nas

import android.net.Uri
import com.lumen.player.ui.i18n.t
import android.util.Log
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

private const val TAG = "FeiWenNas"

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

/** 一次递归扫描的可观测统计，用于界面提示是否读全了子目录。 */
data class NasScanStats(
    val scannedDirs: Int = 0,
    val requests: Int = 0,
    val failedDirs: Int = 0,
    val truncated: String? = null,
    val elapsedMs: Long = 0L
)

data class NasFetchResult(
    val entries: List<WebDavEntry> = emptyList(),
    val errorMessage: String? = null,
    val stats: NasScanStats = NasScanStats()
)

/** 目录浏览用的单层文件夹。path 为相对 origin 的 URL 安全路径，以 / 结尾。 */
data class WebDavFolder(
    val name: String,
    val path: String,
    val pathLabel: String
)

data class NasDirectoryResult(
    val currentPath: String = "/",
    val parentPath: String? = null,
    val folders: List<WebDavFolder> = emptyList(),
    val mediaFileCount: Int = 0,
    val errorMessage: String? = null
)

/**
 * 把用户填写的路径归一化成 URL 安全、且以 / 结尾的 WebDAV 目录路径。
 * 中文路径逐段编码，避免服务器返回 %E4%B8%AD 与本地中文混用导致重复扫描。
 */
internal fun normalizeWebDavPath(raw: String): String {
    var path = raw.trim()
    if (path.isBlank()) return "/"
    if (!path.startsWith("/")) path = "/$path"
    if (!path.endsWith("/")) path = "$path/"
    while (path.contains("//")) path = path.replace("//", "/")
    if (path.any { it.code > 127 }) {
        path = path.split('/').joinToString("/") { segment ->
            if (segment.any { it.code > 127 }) Uri.encode(segment) else segment
        }
    }
    return path
}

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
        if (!config.isConfigured) return@withContext t("请先填写地址、账号和密码")
        runCatching {
            val (code, _) = propfind(config, directoryUrl(config, config.urlPath), "0")
            when (code) {
                200, 207 -> null
                401, 403 -> t("账号或密码不正确，或该账号没有共享目录权限")
                404 -> t("目录不存在，请检查共享路径与 NAS 的可见文件夹范围")
                405, 501 -> t("服务器未开启 WebDAV 服务，请在 NAS 的文件共享协议设置中启用")
                else -> t("NAS 返回 HTTP %s，请检查 WebDAV 端口与协议（HTTP / HTTPS）", code)
            }
        }.getOrElse { friendlyError(it) }
    }

    /**
     * 浏览单层目录：返回该目录下的子文件夹与直属媒体文件数。
     * 供设置页逐级进入并选择共享目录使用，不递归、不下载文件内容。
     */
    suspend fun listDirectories(
        config: NasConfig,
        path: String = config.urlPath
    ): NasDirectoryResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext NasDirectoryResult(errorMessage = t("请先填写地址、账号和密码"))
        }
        val current = normalizeWebDavPath(path)
        val url = directoryUrl(config, current)
        val (code, entries) = runCatching { propfindAndParse(config, url) }
            .getOrElse { return@withContext NasDirectoryResult(currentPath = current, errorMessage = friendlyError(it)) }
        if (code !in setOf(200, 207)) {
            return@withContext NasDirectoryResult(currentPath = current, errorMessage = httpError(code))
        }
        val self = url.trimEnd('/')
        val folders = entries.asSequence()
            .filter { it.isDirectory && it.url.trimEnd('/') != self }
            .map { entry ->
                val encoded = entry.url.removePrefix(config.origin).let {
                    if (it.endsWith("/")) it else "$it/"
                }
                val leaf = encoded.trimEnd('/').substringAfterLast('/')
                WebDavFolder(
                    name = Uri.decode(leaf).ifBlank { config.label },
                    path = encoded,
                    pathLabel = Uri.decode(encoded)
                )
            }
            .distinctBy { it.path }
            .sortedBy { it.name }
            .toList()
        val mediaCount = entries.count { entry ->
            !entry.isDirectory && entry.url.trimEnd('/') != self &&
                entry.name.substringAfterLast('.', "").lowercase() in MEDIA_EXTENSIONS
        }
        val parent = if (current == "/") null else {
            val trimmed = current.trimEnd('/')
            val up = trimmed.substringBeforeLast('/')
            normalizeWebDavPath(if (up.isEmpty()) "/" else up)
        }
        NasDirectoryResult(
            currentPath = current,
            parentPath = parent,
            folders = folders,
            mediaFileCount = mediaCount
        )
    }

    /**
     * 递归列出共享目录下的音视频文件。
     * 深度由配置控制；同时限制请求数 / 文件数 / 总耗时，避免超大媒体库阻塞扫描。
     */
    suspend fun listMedia(config: NasConfig): NasFetchResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured || !config.enabled) return@withContext NasFetchResult()
        val root = directoryUrl(config, config.urlPath)
        // 用户多选了目录时，只把这些目录作为扫描起点，各自连同下级一起遍历
        val seeds = if (config.selectedPaths.isEmpty()) {
            listOf(root)
        } else {
            config.selectedPaths
                .map { config.origin + normalizeWebDavPath(it) }
                .distinct()
        }
        val maxDepth = if (config.includeSubdirs) {
            config.maxDepth.coerceIn(1, HARD_MAX_DEPTH)
        } else 1
        val startedAt = System.currentTimeMillis()
        val collected = ArrayList<WebDavEntry>(512)
        val visitedDirs = HashSet<String>()
        seeds.forEach { visitedDirs.add(it.trimEnd('/')) }
        var currentLayer = seeds
        var depth = 0
        var requests = 0
        var scannedDirs = 0
        var failedDirs = 0
        var truncated: String? = null
        var lastError: String? = null

        // 按层广度优先，层内并发请求：NAS 目录多时比逐个 PROPFIND 快一个数量级
        while (currentLayer.isNotEmpty() && truncated == null) {
            val nextLayer = ArrayList<String>()
            for (chunk in currentLayer.chunked(CONCURRENCY)) {
                if (requests + chunk.size > MAX_REQUESTS) {
                    truncated = t("已扫描 %s 个目录，达到单次请求上限（%s）；", scannedDirs, MAX_REQUESTS) +
                        t("请用「浏览 NAS 子目录」把共享目录设得更具体")
                    break
                }
                if (System.currentTimeMillis() - startedAt > SCAN_BUDGET_MS) {
                    truncated = t("扫描超过 %s 秒，已保留当前结果；", SCAN_BUDGET_MS / 1000) +
                        t("建议指定更具体的共享目录或减小扫描深度")
                    break
                }
                val results = coroutineScope {
                    chunk.map { url -> async { fetchDirectory(config, url) } }.awaitAll()
                }
                requests += chunk.size
                for (result in results) {
                    if (result.error != null) {
                        failedDirs++
                        if (lastError == null) lastError = result.error
                        continue
                    }
                    scannedDirs++
                    for (entry in result.entries) {
                        // PROPFIND Depth:1 会包含目录自身，跳过
                        if (entry.url.trimEnd('/') == result.url.trimEnd('/')) continue
                        if (entry.isDirectory) {
                            if (depth < maxDepth && visitedDirs.add(entry.url.trimEnd('/'))) {
                                nextLayer += entry.url
                            }
                            continue
                        }
                        val ext = entry.name.substringAfterLast('.', "").lowercase()
                        if (ext !in MEDIA_EXTENSIONS) continue
                        collected += entry
                        if (collected.size >= MAX_FILES) {
                            truncated = t("已找到 %s 个媒体文件，达到单次数量上限", MAX_FILES)
                            break
                        }
                    }
                    if (truncated != null) break
                }
                if (truncated != null) break
            }
            currentLayer = nextLayer
            depth++
        }
        val stats = NasScanStats(
            scannedDirs = scannedDirs,
            requests = requests,
            failedDirs = failedDirs,
            truncated = truncated,
            elapsedMs = System.currentTimeMillis() - startedAt
        )
        Log.d(TAG, "scan done: dirs=$scannedDirs requests=$requests files=${collected.size} " +
            "failed=$failedDirs truncated=${truncated != null} ${stats.elapsedMs}ms depth=$maxDepth")
        NasFetchResult(
            entries = collected,
            errorMessage = if (collected.isEmpty()) lastError else null,
            stats = stats
        )
    }

    private data class DirFetch(
        val url: String,
        val entries: List<WebDavEntry>,
        val error: String?
    )

    private fun fetchDirectory(config: NasConfig, dirUrl: String): DirFetch = try {
        val (code, entries) = propfindAndParse(config, dirUrl)
        if (code in setOf(200, 207)) DirFetch(dirUrl, entries, null)
        else DirFetch(dirUrl, emptyList(), httpError(code))
    } catch (t: Throwable) {
        DirFetch(dirUrl, emptyList(), friendlyError(t))
    }

    private fun propfindAndParse(config: NasConfig, dirUrl: String): Pair<Int, List<WebDavEntry>> {
        val (code, body) = propfind(config, dirUrl, "1")
        if (code !in setOf(200, 207)) return code to emptyList()
        val rootDecodedPath = Uri.parse(directoryUrl(config, config.urlPath)).path.orEmpty().trimEnd('/')
        val entries = runCatching {
            parseMultiStatus(body, dirUrl, rootDecodedPath, config.label)
        }.getOrDefault(emptyList())
        return code to entries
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

    private fun directoryUrl(config: NasConfig, normalizedPath: String): String =
        config.origin + normalizedPath

    private fun parseMultiStatus(
        xml: String,
        requestUrl: String,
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
                    val url = buildEntryUrl(requestUrl, rawHref)
                    val decodedPath = Uri.parse(url).path.orEmpty()
                    val parentPath = decodedPath.substringBeforeLast('/')
                    val relative = parentPath.removePrefix(rootDecodedPath).trim('/')
                    val name = decodedPath.substringAfterLast('/')
                    val displayName = if (name.isBlank()) label else name
                    val typeLooksLikeDir = contentType?.lowercase()?.let {
                        it.contains("directory") || it == "httpd/unix-directory"
                    } == true
                    result += WebDavEntry(
                        url = url,
                        name = displayName,
                        relativeDir = relative.ifBlank { label },
                        isDirectory = isCollection || rawHref.trimEnd().endsWith('/') || typeLooksLikeDir,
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

    /**
     * 统一把服务器返回的 href 收敛到用户配置的 origin，保证认证头能匹配主机与端口。
     * 相对 href（不含前导 /）必须相对「当前请求目录」解析，否则子目录会被拼到根目录。
     */
    private fun buildEntryUrl(requestUrl: String, href: String): String {
        val encodedRequestPath = Uri.parse(requestUrl).encodedPath.orEmpty()
        val requestDir = if (encodedRequestPath.endsWith("/")) encodedRequestPath
        else encodedRequestPath.substringBeforeLast('/') + "/"
        val path = when {
            href.startsWith("http://", true) || href.startsWith("https://", true) ->
                Uri.parse(href).encodedPath.orEmpty()
            href.startsWith("/") -> href
            else -> requestDir + href
        }
        val encoded = encodeNonAscii(path)
        val normalized = if (isDirectoryHref(href) && !encoded.endsWith("/")) "$encoded/" else encoded
        return configuredOrigin(requestUrl) + normalized
    }

    /** 只编码含非 ASCII 的路径段，避免把已经编码好的 %XX 二次编码。 */
    private fun encodeNonAscii(path: String): String {
        if (path.all { it.code < 128 }) return path
        return path.split('/').joinToString("/") { segment ->
            if (segment.any { it.code > 127 }) Uri.encode(segment) else segment
        }
    }

    private fun configuredOrigin(url: String): String {
        val scheme = url.substringBefore("://")
        val authority = url.substringAfter("://").substringBefore('/')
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
        401, 403 -> t("账号或密码不正确，或该账号没有共享目录权限（HTTP %s）", code)
        404 -> t("共享目录不存在（HTTP 404）")
        405, 501 -> t("服务器未开启 WebDAV 服务（HTTP %s）", code)
        else -> t("NAS 返回 HTTP %s", code)
    }

    private fun friendlyError(t: Throwable): String {
        val cause = generateSequence(t) { it.cause }.firstOrNull {
            it is UnknownHostException || it is ConnectException ||
                it is SocketTimeoutException || it is SSLException
        } ?: t
        return when (cause) {
            is UnknownHostException -> t("找不到主机，请检查 NAS 地址与手机网络")
            is ConnectException -> t("无法连接，请确认端口正确、WebDAV 已开启且手机与 NAS 在同一网络")
            is SocketTimeoutException -> t("连接超时，请检查 NAS 是否在线或网络是否通畅")
            is SSLException -> t("HTTPS 证书不受信任，可改用 HTTP 端口或在系统中安装证书")
            else -> t("连接失败：%s", cause.message ?: cause.javaClass.simpleName)
        }
    }

    companion object {
        private const val MAX_REQUESTS = 3000
        private const val HARD_MAX_DEPTH = 16
        private const val MAX_FILES = 15000
        private const val SCAN_BUDGET_MS = 90_000L
        private const val CONCURRENCY = 8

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
