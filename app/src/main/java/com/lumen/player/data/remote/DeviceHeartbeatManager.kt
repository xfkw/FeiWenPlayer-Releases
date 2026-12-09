package com.lumen.player.data.remote

import android.content.Context
import android.os.Build
import com.lumen.player.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Reports device heartbeat to the admin server (HTTP polling model) and
 * fetches pushed holiday messages / disabled-device flag.
 *
 * Endpoints (relative to the server base, e.g. https://v.exdnd.com/feiwen/):
 *  - POST /api/device/heartbeat   -> report presence
 *  - GET  /api/device/messages    -> pending pushes for this device
 */
@Serializable
data class PushMessage(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "info",     // info | festival | notice
    val createdAt: String = ""
)

class DeviceHeartbeatManager(
    private val context: Context,
    private val serverBaseUrl: String = "https://v.exdnd.com/feiwen/"
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null

    // A stable per-install device id: persisted once in SharedPreferences,
    // derived from ANDROID_ID on first run, so it never changes across restarts.
    val deviceId: String by lazy {
        val prefs = context.getSharedPreferences("feiwen_device", Context.MODE_PRIVATE)
        prefs.getString("device_id", null)?.takeIf { it.isNotBlank() }?.let { return@lazy it }

        val androidId = runCatching {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            )
        }.getOrNull()
        val generated = if (!androidId.isNullOrBlank() && androidId != "9774d56d682e549c") {
            androidId
        } else {
            "dev_" + UUID.randomUUID().toString().replace("-", "")
        }
        prefs.edit().putString("device_id", generated).apply()
        generated
    }

    /** Public IP + region, lazily resolved via a public IP-info service. */
    @Volatile
    var lastIp: String = ""
        private set
    @Volatile
    var lastRegion: String = ""
        private set

    fun start(intervalMs: Long = 5 * 60_000L) {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            while (isActive) {
                runCatching { reportHeartbeat() }
                runCatching { fetchPendingMessages() }
                delay(intervalMs)
            }
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
    }

    /** Reports presence once immediately (call at app launch). */
    suspend fun reportHeartbeat() {
        if (serverBaseUrl.isBlank()) return
        withContext(Dispatchers.IO) {
            val payload = JSONObject().apply {
                put("deviceId", deviceId)
                put("appVersion", BuildConfig.VERSION_NAME)
                put("versionCode", BuildConfig.VERSION_CODE)
                put("deviceModel", Build.MODEL)
                put("manufacturer", Build.MANUFACTURER)
                put("androidVersion", Build.VERSION.RELEASE)
                put("sdkInt", Build.VERSION.SDK_INT)
                put("packageName", context.packageName)
            }.toString()

            val url = serverBaseUrl.trimEnd('/') + "/api/device.php?action=heartbeat"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FeiWenPlayer/${BuildConfig.VERSION_NAME}")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    val obj = runCatching { JSONObject(body) }.getOrNull() ?: return@use
                    lastIp = obj.optString("ip", lastIp)
                    lastRegion = obj.optString("region", lastRegion)
                }
            }
        }
    }

    /** Fetches pending pushed messages for this device. Returns empty on failure. */
    suspend fun fetchPendingMessages(): List<PushMessage> {
        if (serverBaseUrl.isBlank()) return emptyList()
        return withContext(Dispatchers.IO) {
            val url = serverBaseUrl.trimEnd('/') + "/api/device.php?action=messages&deviceId=" + deviceId
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FeiWenPlayer/${BuildConfig.VERSION_NAME}")
                .build()
            runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val body = resp.body?.string().orEmpty()
                    runCatching {
                        json.decodeFromString<List<PushMessage>>(body)
                    }.getOrDefault(emptyList())
                }
            }.getOrDefault(emptyList())
        }
    }

    /** Returns true when the server has flagged this device as disabled. */
    suspend fun isDeviceDisabled(): Boolean {
        if (serverBaseUrl.isBlank()) return false
        return withContext(Dispatchers.IO) {
            val url = serverBaseUrl.trimEnd('/') + "/api/device.php?action=status&deviceId=" + deviceId
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FeiWenPlayer/${BuildConfig.VERSION_NAME}")
                .build()
            runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val body = resp.body?.string().orEmpty()
                    val obj = runCatching { JSONObject(body) }.getOrNull() ?: return@use false
                    obj.optBoolean("disabled", false)
                }
            }.getOrDefault(false)
        }
    }
}
