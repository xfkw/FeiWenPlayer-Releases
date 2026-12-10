package com.lumen.player.data.remote

import android.content.Context
import com.lumen.player.ui.i18n.t
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lumen.player.BuildConfig
import com.lumen.player.security.AppIntegrityGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

@Serializable
data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L
)

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAsset> = emptyList()
)

@Serializable
data class CustomServerReleaseManifest(
    val version: String = "",
    val releaseNotes: String = "",
    val apkUrl: String = "",
    val apkSizeBytes: Long = 0L,
    val htmlUrl: String = ""
)

sealed interface UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val sourceInfo: String = ""
    ) : UpdateCheckResult
    data class UpdateAvailable(
        val latestVersion: String,
        val releaseNotes: String,
        val htmlUrl: String,
        val apkDownloadUrl: String?,
        val apkSizeBytes: Long,
        val sourceInfo: String = ""
    ) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

class GitHubUpdater(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Races GitHub Releases and [customServerUrl] concurrently and picks whichever valid source
     * responds with the lowest latency ("哪个延迟低就用哪个").
     */
    suspend fun checkLatestRelease(
        repoSlug: String,
        customServerUrl: String = ""
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanCustom = customServerUrl.trim()
        if (cleanCustom.isBlank()) {
            return@withContext checkGitHubOnly(repoSlug)
        }

        val customHost = runCatching { Uri.parse(cleanCustom).host }.getOrNull().orEmpty().ifBlank { t("备用服务器") }

        coroutineScope {
            val channel = Channel<UpdateCheckResult>(capacity = 2)

            val ghJob = launch {
                val startNs = System.nanoTime()
                val res = checkGitHubOnly(repoSlug)
                val ms = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                channel.send(tagSource(res, "GitHub · ${ms}ms"))
            }

            val customJob = launch {
                val startNs = System.nanoTime()
                val res = checkCustomServer(cleanCustom)
                val ms = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                channel.send(tagSource(res, "$customHost · ${ms}ms"))
            }

            val first = channel.receive()
            if (first is UpdateCheckResult.UpdateAvailable || first is UpdateCheckResult.UpToDate) {
                ghJob.cancel()
                customJob.cancel()
                return@coroutineScope first
            }

            val second = channel.receive()
            if (second is UpdateCheckResult.UpdateAvailable || second is UpdateCheckResult.UpToDate) {
                return@coroutineScope second
            }
            second
        }
    }

    private fun tagSource(result: UpdateCheckResult, sourceInfo: String): UpdateCheckResult = when (result) {
        is UpdateCheckResult.UpToDate -> result.copy(sourceInfo = sourceInfo)
        is UpdateCheckResult.UpdateAvailable -> result.copy(sourceInfo = sourceInfo)
        is UpdateCheckResult.Error -> result
    }

    private fun checkCustomServer(manifestUrl: String): UpdateCheckResult {
        if (!manifestUrl.startsWith("https://", ignoreCase = true) &&
            !manifestUrl.startsWith("http://", ignoreCase = true)
        ) {
            return UpdateCheckResult.Error("自定义服务器地址需以 http:// 或 https:// 开头")
        }
        val req = Request.Builder()
            .url(manifestUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "FeiWenPlayer/${BuildConfig.VERSION_NAME}")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@runCatching UpdateCheckResult.Error(t("备用服务器响应异常 (%s)", resp.code))
                }
                val body = resp.body?.string().orEmpty()
                val manifest = json.decodeFromString<CustomServerReleaseManifest>(body)
                if (manifest.version.isBlank()) {
                    return@runCatching UpdateCheckResult.Error(t("备用服务器返回缺少 version 字段"))
                }
                if (isNewerVersion(manifest.version, BuildConfig.VERSION_NAME)) {
                    UpdateCheckResult.UpdateAvailable(
                        latestVersion = manifest.version,
                        releaseNotes = manifest.releaseNotes.ifBlank { t("来自备用服务器的新版本 %s", manifest.version) },
                        htmlUrl = manifest.htmlUrl.ifBlank { manifest.apkUrl },
                        apkDownloadUrl = manifest.apkUrl.takeIf { it.isNotBlank() },
                        apkSizeBytes = manifest.apkSizeBytes
                    )
                } else {
                    UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
                }
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(t("备用服务器连接失败：%s", err.localizedMessage ?: t("未知错误")))
        }
    }

    private fun checkGitHubOnly(repoSlug: String): UpdateCheckResult {
        val cleanSlug = repoSlug.trim().trim('/')
        if (!cleanSlug.contains("/")) {
            return UpdateCheckResult.Error(t("仓库格式应为 owner/repo"))
        }
        val url = "https://api.github.com/repos/$cleanSlug/releases/latest"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "FeiWenPlayer/${BuildConfig.VERSION_NAME}")
            .build()

        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val release = json.decodeFromString<GitHubRelease>(body)
                    val latestTag = release.tagName.ifBlank { release.name }
                    return@runCatching if (isNewerVersion(latestTag, BuildConfig.VERSION_NAME)) {
                        val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                        UpdateCheckResult.UpdateAvailable(
                            latestVersion = latestTag,
                            releaseNotes = release.body.ifBlank { t("包含体验优化与问题修复") },
                            htmlUrl = release.htmlUrl,
                            apkDownloadUrl = apkAsset?.browserDownloadUrl,
                            apkSizeBytes = apkAsset?.size ?: 0L
                        )
                    } else {
                        UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
                    }
                }
                if (resp.code == 404) {
                    return@runCatching UpdateCheckResult.Error(t("未找到 Release（请先在 GitHub 发布版本）"))
                }
                // api.github.com unauthenticated 403 rate limit or 429: fall back to github.com web release redirect
                checkLatestViaWeb(cleanSlug)
            }
        }.getOrElse {
            checkLatestViaWeb(cleanSlug)
        }
    }

    private fun checkLatestViaWeb(cleanSlug: String): UpdateCheckResult {
        val webUrl = "https://github.com/$cleanSlug/releases/latest"
        val req = Request.Builder()
            .url(webUrl)
            .header("Accept", "text/html")
            .header("User-Agent", "FeiWenPlayer/${BuildConfig.VERSION_NAME}")
            .build()

        return runCatching {
            noRedirectClient.newCall(req).execute().use { resp ->
                val location = resp.header("Location").orEmpty()
                if (location.contains("/releases/tag/")) {
                    val latestTag = Uri.decode(
                        location.substringAfter("/releases/tag/")
                            .substringBefore("?")
                            .substringBefore("#")
                            .trim()
                    )
                    if (latestTag.isBlank()) {
                        return@runCatching UpdateCheckResult.Error(t("GitHub 检查更新失败 (%s)", resp.code))
                    }
                    if (!isNewerVersion(latestTag, BuildConfig.VERSION_NAME)) {
                        return@runCatching UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
                    }
                    val apkUrl = fetchApkUrlFromExpandedAssets(cleanSlug, latestTag)
                    return@runCatching UpdateCheckResult.UpdateAvailable(
                        latestVersion = latestTag,
                        releaseNotes = t("发现新版本 %s，点击下方按钮下载安装包更新", latestTag),
                        htmlUrl = "https://github.com/$cleanSlug/releases/tag/$latestTag",
                        apkDownloadUrl = apkUrl,
                        apkSizeBytes = 0L
                    )
                }
                if (resp.code == 404 || location.endsWith("/releases")) {
                    UpdateCheckResult.Error(t("未找到 Release（请先在 GitHub 发布版本）"))
                } else {
                    UpdateCheckResult.Error(t("GitHub 检查更新失败 (%s)", resp.code))
                }
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(t("网络连接异常：%s", err.localizedMessage ?: "请稍后重试"))
        }
    }

    private fun fetchApkUrlFromExpandedAssets(cleanSlug: String, tag: String): String? {
        val assetsUrl = "https://github.com/$cleanSlug/releases/expanded_assets/${Uri.encode(tag)}"
        val req = Request.Builder()
            .url(assetsUrl)
            .header("Accept", "text/html")
            .header("User-Agent", "FeiWenPlayer/${BuildConfig.VERSION_NAME}")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val html = resp.body?.string().orEmpty()
                val regex = Regex("""href="(/[^"]+/releases/download/[^"]+\.apk)"""", RegexOption.IGNORE_CASE)
                val match = regex.find(html) ?: return@runCatching null
                "https://github.com${match.groupValues[1]}"
            }
        }.getOrNull()
    }

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val targetFile = File(updatesDir, "lumen-update.apk")
            val req = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "FeiWenPlayer/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body ?: return@withContext null
                val total = body.contentLength()
                body.byteStream().use { input ->
                    targetFile.outputStream().use { output ->
                        val buf = ByteArray(8192)
                        var copied = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            copied += read
                            if (total > 0L) {
                                onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                onProgress(1f)
                targetFile
            }
        }.getOrNull()
    }

    fun installApk(apkFile: File): Boolean {
        if (!AppIntegrityGuard.verifyUpdateApkMatchesApp(context, apkFile)) {
            runCatching { apkFile.delete() }
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    private fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val lParts = local.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}
