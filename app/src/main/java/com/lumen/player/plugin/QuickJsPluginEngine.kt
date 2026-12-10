package com.lumen.player.plugin

import android.annotation.SuppressLint
import com.lumen.player.ui.i18n.t
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.annotation.Keep
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Dual-protocol JS plugin sandbox backed by headless Android WebView (full ES2022+ async/await & Promise support).
 * Supports BOTH:
 * 1) MusicFree CommonJS plugins (`module.exports = { platform, search, getMediaSource, getLyric, getTopLists }`)
 * 2) LX Music Mobile custom sources (`globalThis.lx`: `EVENT_NAMES`, `on`, `send`, `request`, `utils`)
 */
class QuickJsPluginEngine(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nextTaskId = AtomicLong(1L)

    private val sandboxPrelude = """
        var global = globalThis;
        var module = { exports: {} };
        var exports = module.exports;
        function __lumenB64Encode(s) {
            return __host.b64Encode(String(s));
        }
        function __lumenB64Decode(s) {
            return __host.b64Decode(String(s));
        }

        globalThis.__lumenHttpCallbacks = {};
        globalThis.__lumenHttpSeq = 1;
        globalThis.__lumenHttpDone = function(callId, rawJson) {
            var cb = globalThis.__lumenHttpCallbacks[callId];
            if (!cb) return;
            delete globalThis.__lumenHttpCallbacks[callId];
            try {
                var raw = JSON.parse(rawJson);
                cb(raw);
            } catch (e) {
                cb({ status: 0, error: String(e), dataText: '' });
            }
        };

        function __lumenHttp(cfgOrUrl, extraCfg) {
            var cfg = (typeof cfgOrUrl === 'string') ? Object.assign({ url: cfgOrUrl }, extraCfg || {}) : Object.assign({}, cfgOrUrl || {});
            if (cfg.params && typeof cfg.params === 'object') {
                var q = Object.keys(cfg.params).map(function(k) {
                    return encodeURIComponent(k) + '=' + encodeURIComponent(cfg.params[k]);
                }).join('&');
                if (q) cfg.url += (cfg.url.indexOf('?') >= 0 ? '&' : '?') + q;
            }
            return new Promise(function(resolve, reject) {
                var callId = globalThis.__lumenHttpSeq++;
                globalThis.__lumenHttpCallbacks[callId] = function(raw) {
                    if (raw.status === 0 && raw.error) {
                        reject(new Error(raw.error));
                        return;
                    }
                    var parsed = raw.dataText;
                    try { parsed = JSON.parse(raw.dataText); } catch (_) {}
                    resolve({
                        status: raw.status,
                        statusCode: raw.status,
                        headers: raw.headers || {},
                        data: parsed,
                        body: parsed,
                        rawText: raw.dataText
                    });
                };
                __host.httpRequestAsync(callId, JSON.stringify(cfg));
            });
        }
        var axios = __lumenHttp;
        axios.get = function(url, cfg) { return __lumenHttp(Object.assign({ method: 'GET', url: url }, cfg || {})); };
        axios.post = function(url, data, cfg) { return __lumenHttp(Object.assign({ method: 'POST', url: url, data: data }, cfg || {})); };
        axios.request = function(cfg) { return __lumenHttp(cfg); };
        var CryptoJS = {
            MD5: function(s) { return { toString: function() { return __host.md5(String(s)); } }; },
            SHA256: function(s) { return { toString: function() { return __host.sha256(String(s)); } }; },
            HmacSHA256: function(s, k) { return { toString: function() { return __host.hmacSha256(String(k), String(s)); } }; }
        };
        function require(name) {
            if (name === 'axios') return axios;
            if (name === 'crypto-js') return CryptoJS;
            return {};
        }

        // LX Music Mobile custom source shim
        globalThis.__lxHandlers = {};
        globalThis.__lxInitedInfo = null;
        globalThis.lx = {
            EVENT_NAMES: {
                inited: 'inited',
                request: 'request',
                updateAlert: 'updateAlert'
            },
            env: 'mobile',
            version: '1.7.0',
            currentScriptInfo: { name: '', description: '', version: '1.0.0', author: '' },
            request: function(url, options, callback) {
                __lumenHttp(Object.assign({ url: url }, options || {})).then(function(resp) {
                    if (typeof callback === 'function') callback(null, resp, resp.body);
                }, function(err) {
                    if (typeof callback === 'function') callback(err, null, null);
                });
                return function() {};
            },
            on: function(eventName, handler) {
                globalThis.__lxHandlers[eventName] = handler;
            },
            send: function(eventName, data) {
                if (eventName === 'inited') {
                    globalThis.__lxInitedInfo = data;
                }
            },
            utils: {
                crypto: {
                    md5: function(s) { return __host.md5(String(s)); },
                    sha256: function(s) { return __host.sha256(String(s)); },
                    randomBytes: function(n) { return String(Math.random()).slice(2, 2 + (n || 8)); }
                },
                buffer: {
                    from: function(s) { return String(s); },
                    bufToString: function(b, enc) {
                        if (enc === 'base64') return __lumenB64Encode(String(b));
                        return String(b);
                    }
                }
            }
        };
    """.trimIndent()

    fun isLxSourceCode(code: String): Boolean {
        // 部分音源脚本（野花、六音等）经过混淆，用 globalThis['lx'] / globalThis['\x6c\x78'] 访问，
        // 但都会解构 LX 特有的 EVENT_NAMES 常量。若误判为 MusicFree 插件，它们会完全不参与解析。
        return code.contains("EVENT_NAMES") ||
            code.contains("globalThis.lx") ||
            code.contains("lx.on(") ||
            (code.contains("musicUrl") && code.contains("globalThis"))
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun <T> withPluginRuntime(
        pluginCode: String,
        invokeJs: String,
        parseResult: (String) -> T
    ): T {
        val taskId = nextTaskId.getAndIncrement()
        val deferred = CompletableDeferred<String>()
        var webView: WebView? = null

        val bridge = object {
            @Keep
            @JavascriptInterface
            fun httpRequestAsync(callId: Long, requestJson: String) {
                ioScope.launch {
                    val respJson = executeHttpRequest(requestJson)
                    val js = "if (globalThis.__lumenHttpDone) globalThis.__lumenHttpDone($callId, ${JSONObject.quote(respJson)});"
                    mainHandler.post {
                        runCatching { webView?.evaluateJavascript(js, null) }
                    }
                }
            }

            @Keep
            @JavascriptInterface
            fun onInvokeDone(id: Long, resultJson: String) {
                if (id == taskId && !deferred.isCompleted) {
                    deferred.complete(resultJson)
                }
            }

            @Keep
            @JavascriptInterface
            fun md5(input: String): String {
                val md = MessageDigest.getInstance("MD5")
                return md.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            }

            @Keep
            @JavascriptInterface
            fun sha256(input: String): String {
                val md = MessageDigest.getInstance("SHA-256")
                return md.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            }

            @Keep
            @JavascriptInterface
            fun hmacSha256(key: String, input: String): String {
                val mac = Mac.getInstance("HmacSHA256")
                mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
                return mac.doFinal(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            }

            @Keep
            @JavascriptInterface
            fun b64Encode(input: String): String =
                Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

            @Keep
            @JavascriptInterface
            fun b64Decode(input: String): String =
                String(Base64.decode(input, Base64.DEFAULT), Charsets.UTF_8)
        }

        try {
            withContext(Dispatchers.Main) {
                val wv = WebView(context.applicationContext).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    addJavascriptInterface(bridge, "__host")
                }
                webView = wv
                val fullScript = """
                    $sandboxPrelude
                    try {
                        $pluginCode
                        Promise.resolve((function() {
                            var __plugin = (module && module.exports && (module.exports.default || module.exports)) || {};
                            $invokeJs
                        })()).then(function(res) {
                            __host.onInvokeDone($taskId, JSON.stringify({ ok: true, data: res }));
                        }, function(err) {
                            __host.onInvokeDone($taskId, JSON.stringify({ ok: false, error: (err && err.message) ? err.message : String(err) }));
                        });
                    } catch (syncErr) {
                        __host.onInvokeDone($taskId, JSON.stringify({ ok: false, error: (syncErr && syncErr.message) ? syncErr.message : String(syncErr) }));
                    }
                """.trimIndent()
                wv.evaluateJavascript(fullScript, null)
            }

            val rawOut = withTimeout(16_000L) { deferred.await() }
            val envelope = JSONObject(rawOut)
            if (!envelope.optBoolean("ok", false)) {
                throw IllegalStateException(envelope.optString("error", t("插件执行失败")))
            }
            return parseResult(envelope.opt("data")?.toString() ?: "null")
        } finally {
            mainHandler.post {
                runCatching {
                    webView?.stopLoading()
                    webView?.removeJavascriptInterface("__host")
                    webView?.destroy()
                }
                webView = null
            }
        }
    }

    private fun executeHttpRequest(requestJson: String): String {
        return runCatching {
            val reqObj = JSONObject(requestJson)
            val url = reqObj.optString("url")
            val method = reqObj.optString("method", "GET").uppercase()
            val headersMap = mutableMapOf<String, String>()
            reqObj.optJSONObject("headers")?.let { hdr ->
                hdr.keys().forEach { k ->
                    headersMap[k] = hdr.optString(k)
                }
            }
            if (!headersMap.containsKey("User-Agent") && !headersMap.containsKey("user-agent")) {
                headersMap["User-Agent"] = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36"
            }

            val bodyStr = when {
                reqObj.has("data") && !reqObj.isNull("data") -> {
                    val d = reqObj.get("data")
                    if (d is JSONObject || d is JSONArray) d.toString() else d.toString()
                }
                reqObj.has("body") && !reqObj.isNull("body") -> reqObj.optString("body")
                else -> null
            }

            val contentType = headersMap.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
                ?: "application/json; charset=utf-8"

            val builder = Request.Builder()
                .url(url)
                .headers(headersMap.toHeaders())

            if (method == "POST" || method == "PUT" || method == "PATCH") {
                val reqBody = (bodyStr ?: "").toRequestBody(contentType.toMediaTypeOrNull())
                builder.method(method, reqBody)
            } else {
                builder.method(method, null)
            }

            httpClient.newCall(builder.build()).execute().use { resp ->
                val respText = resp.body?.string().orEmpty()
                val respHeaders = JSONObject()
                resp.headers.forEach { (k, v) -> respHeaders.put(k.lowercase(), v) }
                JSONObject().apply {
                    put("status", resp.code)
                    put("headers", respHeaders)
                    put("dataText", respText)
                }.toString()
            }
        }.getOrElse { err ->
            JSONObject().apply {
                put("status", 0)
                put("error", err.message ?: "http error")
                put("dataText", "")
            }.toString()
        }
    }

    suspend fun inspectPluginMetadata(pluginCode: String, fallbackName: String): Triple<String, String, String> {
        if (isLxSourceCode(pluginCode)) {
            val nameMatch = Regex("""@name\s+([^\r\n]+)""").find(pluginCode)?.groupValues?.getOrNull(1)?.trim()
            val verMatch = Regex("""@version\s+([^\r\n]+)""").find(pluginCode)?.groupValues?.getOrNull(1)?.trim()
            val authorMatch = Regex("""@author\s+([^\r\n]+)""").find(pluginCode)?.groupValues?.getOrNull(1)?.trim()
            return Triple(
                nameMatch?.ifBlank { null } ?: fallbackName,
                verMatch?.ifBlank { null } ?: "1.0.0",
                authorMatch.orEmpty()
            )
        }
        return withPluginRuntime(
            pluginCode = pluginCode,
            invokeJs = """
                return {
                    platform: __plugin.platform || __plugin.name || "",
                    version: __plugin.version || "1.0.0",
                    author: __plugin.author || ""
                };
            """.trimIndent()
        ) { raw ->
            val obj = JSONObject(raw)
            val name = obj.optString("platform").ifBlank { fallbackName }
            val ver = obj.optString("version", "1.0.0").ifBlank { "1.0.0" }
            val author = obj.optString("author", "")
            Triple(name, ver, author)
        }
    }

    suspend fun searchTracks(
        plugin: InstalledPlugin,
        pluginCode: String,
        query: String,
        page: Int = 1
    ): List<OnlineTrackItem> {
        if (isLxSourceCode(pluginCode)) return emptyList()
        val escapedQuery = JSONObject.quote(query)
        return withPluginRuntime(
            pluginCode = pluginCode,
            invokeJs = """
                if (typeof __plugin.search !== 'function') return { data: [] };
                return __plugin.search($escapedQuery, $page, 'music');
            """.trimIndent()
        ) { raw ->
            parseTrackListFromResult(raw, plugin)
        }
    }

    suspend fun resolveMediaSource(
        pluginCode: String,
        track: OnlineTrackItem,
        quality: String = "standard"
    ): ResolvedMediaSource {
        if (isLxSourceCode(pluginCode)) {
            return resolveLxMediaSource(pluginCode, track, quality)
        }
        val escapedQuality = JSONObject.quote(quality)
        val itemJson = track.rawJson.ifBlank {
            JSONObject().apply {
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
                put("album", track.album)
            }.toString()
        }
        return withPluginRuntime(
            pluginCode = pluginCode,
            invokeJs = """
                if (typeof __plugin.getMediaSource !== 'function') {
                    throw new Error('插件不支持 getMediaSource');
                }
                return __plugin.getMediaSource($itemJson, $escapedQuality);
            """.trimIndent()
        ) { raw ->
            val obj = JSONObject(raw)
            val url = obj.optString("url").ifBlank {
                throw IllegalStateException(t("插件未返回播放链接"))
            }
            val headers = mutableMapOf<String, String>()
            obj.optJSONObject("headers")?.let { h ->
                h.keys().forEach { k -> headers[k] = h.optString(k) }
            }
            ResolvedMediaSource(
                url = url,
                headers = headers,
                quality = obj.optString("quality", quality)
            )
        }
    }

    private suspend fun resolveLxMediaSource(
        pluginCode: String,
        track: OnlineTrackItem,
        quality: String
    ): ResolvedMediaSource {
        val rawObj = runCatching { JSONObject(track.rawJson) }.getOrElse { JSONObject() }
        val source = rawObj.optString("lxSource", "kw")
        val songmid = rawObj.optString("songmid", track.id)
        val lxQuality = when (quality.lowercase()) {
            "high", "320k" -> "320k"
            "super", "flac" -> "flac"
            else -> "128k"
        }
        val musicInfoJson = JSONObject().apply {
            put("songmid", songmid)
            put("hash", rawObj.optString("hash", songmid))
            put("name", track.title)
            put("singer", track.artist)
            put("albumName", track.album)
            put("source", source)
            put("interval", track.durationSec)
        }.toString()

        return withPluginRuntime(
            pluginCode = pluginCode,
            invokeJs = """
                var handler = globalThis.__lxHandlers['request'];
                if (typeof handler !== 'function') {
                    throw new Error('LX 音源未注册 request 处理函数');
                }
                return handler({
                    source: ${JSONObject.quote(source)},
                    action: 'musicUrl',
                    info: {
                        musicInfo: $musicInfoJson,
                        type: ${JSONObject.quote(lxQuality)}
                    }
                });
            """.trimIndent()
        ) { raw ->
            val url = raw.trim().trim('"')
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                throw IllegalStateException(t("LX 音源返回无效链接：%s", url))
            }
            ResolvedMediaSource(url = url, headers = emptyMap(), quality = lxQuality)
        }
    }

    suspend fun fetchLyric(
        pluginCode: String,
        track: OnlineTrackItem
    ): OnlineLyricResult {
        if (isLxSourceCode(pluginCode)) return OnlineLyricResult()
        val itemJson = track.rawJson.ifBlank {
            JSONObject().apply {
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
            }.toString()
        }
        return withPluginRuntime(
            pluginCode = pluginCode,
            invokeJs = """
                if (typeof __plugin.getLyric !== 'function') return { rawLrc: '' };
                return __plugin.getLyric($itemJson);
            """.trimIndent()
        ) { raw ->
            val obj = JSONObject(raw)
            OnlineLyricResult(
                rawLrc = obj.optString("rawLrc").ifBlank { obj.optString("lyric", "") },
                translation = obj.optString("translation").ifBlank { null }
            )
        }
    }

    suspend fun fetchTopLists(plugin: InstalledPlugin, pluginCode: String): List<OnlineTopList> {
        if (isLxSourceCode(pluginCode)) return emptyList()
        return withPluginRuntime(
            pluginCode = pluginCode,
            invokeJs = """
                if (typeof __plugin.getTopLists !== 'function') return [];
                return __plugin.getTopLists();
            """.trimIndent()
        ) { raw ->
            val result = mutableListOf<OnlineTopList>()
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return@withPluginRuntime emptyList()
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                val groupData = entry.optJSONArray("data")
                if (groupData != null) {
                    for (j in 0 until groupData.length()) {
                        val item = groupData.optJSONObject(j) ?: continue
                        result.add(
                            OnlineTopList(
                                id = item.optString("id", "$i-$j"),
                                pluginId = plugin.id,
                                pluginName = plugin.name,
                                title = item.optString("title", t("热门榜单")),
                                coverImg = item.optString("coverImg").ifBlank { null },
                                description = item.optString("description", ""),
                                rawJson = item.toString()
                            )
                        )
                    }
                } else {
                    result.add(
                        OnlineTopList(
                            id = entry.optString("id", "$i"),
                            pluginId = plugin.id,
                            pluginName = plugin.name,
                            title = entry.optString("title", t("热门榜单")),
                            coverImg = entry.optString("coverImg").ifBlank { null },
                            description = entry.optString("description", ""),
                            rawJson = entry.toString()
                        )
                    )
                }
            }
            result
        }
    }

    suspend fun fetchTopListDetail(
        plugin: InstalledPlugin,
        pluginCode: String,
        topList: OnlineTopList
    ): List<OnlineTrackItem> {
        if (isLxSourceCode(pluginCode)) return emptyList()
        val rawItem = topList.rawJson.ifBlank {
            JSONObject().apply {
                put("id", topList.id)
                put("title", topList.title)
            }.toString()
        }
        return withPluginRuntime(
            pluginCode = pluginCode,
            invokeJs = """
                if (typeof __plugin.getTopListDetail !== 'function') return { musicList: [] };
                return __plugin.getTopListDetail($rawItem, 1);
            """.trimIndent()
        ) { raw ->
            parseTrackListFromResult(raw, plugin)
        }
    }

    private fun parseTrackListFromResult(raw: String, plugin: InstalledPlugin): List<OnlineTrackItem> {
        val arr: JSONArray? = when {
            raw.trim().startsWith("[") -> runCatching { JSONArray(raw) }.getOrNull()
            raw.trim().startsWith("{") -> {
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                obj?.optJSONArray("data") ?: obj?.optJSONArray("musicList")
            }
            else -> null
        }
        if (arr == null) return emptyList()
        val list = mutableListOf<OnlineTrackItem>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val title = item.optString("title").ifBlank { item.optString("name", "") }
            if (title.isBlank()) continue
            list.add(
                OnlineTrackItem(
                    id = item.optString("id", "${plugin.id}_$i"),
                    pluginId = plugin.id,
                    pluginName = plugin.name,
                    title = title,
                    artist = item.optString("artist").ifBlank { item.optString("singer", t("未知艺术家")) },
                    album = item.optString("album", ""),
                    artwork = item.optString("artwork").ifBlank { item.optString("coverImg").ifBlank { null } },
                    durationSec = item.optLong("duration", 0L),
                    rawJson = item.toString()
                )
            )
        }
        return list
    }
}
