package com.lumen.player.plugin

import android.util.Base64
import app.cash.quickjs.QuickJs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Sandboxed QuickJS runtime supporting MusicFree-compatible CommonJS plugins
 * (`module.exports = { platform, version, search, getMediaSource, getLyric, getTopLists, getTopListDetail }`)
 * as well as basic axios / crypto / base64 shims backed by OkHttp.
 */
class QuickJsPluginEngine(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {

    interface HostBridge {
        fun httpRequestJson(requestJson: String): String
        fun md5(input: String): String
        fun sha256(input: String): String
        fun hmacSha256(key: String, input: String): String
        fun b64Encode(input: String): String
        fun b64Decode(input: String): String
        fun log(msg: String)
    }

    private fun createBridge(): HostBridge = object : HostBridge {
        override fun httpRequestJson(requestJson: String): String {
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

        override fun md5(input: String): String {
            val md = MessageDigest.getInstance("MD5")
            return md.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }

        override fun sha256(input: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            return md.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }

        override fun hmacSha256(key: String, input: String): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            return mac.doFinal(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }

        override fun b64Encode(input: String): String =
            Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

        override fun b64Decode(input: String): String =
            String(Base64.decode(input, Base64.DEFAULT), Charsets.UTF_8)

        override fun log(msg: String) {
            android.util.Log.d("LumenPluginJS", msg)
        }
    }

    private val sandboxPrelude = """
        var global = globalThis;
        var module = { exports: {} };
        var exports = module.exports;
        var console = {
            log: function() { __host.log(Array.prototype.slice.call(arguments).join(' ')); },
            warn: function() { __host.log('WARN: ' + Array.prototype.slice.call(arguments).join(' ')); },
            error: function() { __host.log('ERR: ' + Array.prototype.slice.call(arguments).join(' ')); }
        };
        function btoa(s) { return __host.b64Encode(String(s)); }
        function atob(s) { return __host.b64Decode(String(s)); }

        function __lumenHttp(cfgOrUrl, extraCfg) {
            var cfg = (typeof cfgOrUrl === 'string') ? Object.assign({ url: cfgOrUrl }, extraCfg || {}) : Object.assign({}, cfgOrUrl || {});
            if (cfg.params && typeof cfg.params === 'object') {
                var q = Object.keys(cfg.params).map(function(k) {
                    return encodeURIComponent(k) + '=' + encodeURIComponent(cfg.params[k]);
                }).join('&');
                if (q) cfg.url += (cfg.url.indexOf('?') >= 0 ? '&' : '?') + q;
            }
            var raw = JSON.parse(__host.httpRequestJson(JSON.stringify(cfg)));
            if (raw.status === 0 && raw.error) {
                return Promise.reject(new Error(raw.error));
            }
            var parsed = raw.dataText;
            try { parsed = JSON.parse(raw.dataText); } catch (_) {}
            return Promise.resolve({
                status: raw.status,
                headers: raw.headers || {},
                data: parsed,
                rawText: raw.dataText
            });
        }
        var axios = __lumenHttp;
        axios.get = function(url, cfg) { return __lumenHttp(Object.assign({ method: 'GET', url: url }, cfg || {})); };
        axios.post = function(url, data, cfg) { return __lumenHttp(Object.assign({ method: 'POST', url: url, data: data }, cfg || {})); };
        axios.request = function(cfg) { return __lumenHttp(cfg); };
        var fetch = function(url, opts) {
            return __lumenHttp(Object.assign({ url: url }, opts || {})).then(function(r) {
                return {
                    ok: r.status >= 200 && r.status < 300,
                    status: r.status,
                    text: function() { return Promise.resolve(r.rawText); },
                    json: function() { return Promise.resolve(typeof r.data === 'string' ? JSON.parse(r.data) : r.data); }
                };
            });
        };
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
    """.trimIndent()

    private suspend fun <T> withPluginRuntime(
        pluginCode: String,
        invokeJs: String,
        parseResult: (String) -> T
    ): T = withContext(Dispatchers.IO) {
        val qjs = QuickJs.create()
        try {
            qjs.set("__host", HostBridge::class.java, createBridge())
            qjs.evaluate(sandboxPrelude, "lumen_prelude.js")
            qjs.evaluate(pluginCode, "plugin.js")
            qjs.evaluate(
                """
                globalThis.__lumenOut = "";
                Promise.resolve((function() {
                    var __plugin = (module && module.exports && (module.exports.default || module.exports)) || {};
                    $invokeJs
                })()).then(function(res) {
                    globalThis.__lumenOut = JSON.stringify({ ok: true, data: res });
                }, function(err) {
                    globalThis.__lumenOut = JSON.stringify({ ok: false, error: (err && err.message) ? err.message : String(err) });
                });
                """.trimIndent(),
                "invoke.js"
            )
            // QuickJS flushes microtasks at evaluate end, evaluate a no-op if still pending
            var rawOut = qjs.evaluate("globalThis.__lumenOut", "read.js") as? String ?: ""
            if (rawOut.isBlank()) {
                rawOut = qjs.evaluate("globalThis.__lumenOut", "read2.js") as? String ?: ""
            }
            if (rawOut.isBlank()) {
                throw IllegalStateException("插件未返回结果")
            }
            val envelope = JSONObject(rawOut)
            if (!envelope.optBoolean("ok", false)) {
                throw IllegalStateException(envelope.optString("error", "插件执行失败"))
            }
            parseResult(envelope.opt("data")?.toString() ?: "null")
        } finally {
            runCatching { qjs.close() }
        }
    }

    suspend fun inspectPluginMetadata(pluginCode: String, fallbackName: String): Triple<String, String, String> {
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
                throw IllegalStateException("插件未返回播放链接")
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

    suspend fun fetchLyric(
        pluginCode: String,
        track: OnlineTrackItem
    ): OnlineLyricResult {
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
                // MusicFree getTopLists returns groups: [{ title, data: [{ id, title, coverImg, description }] }]
                val groupData = entry.optJSONArray("data")
                if (groupData != null) {
                    for (j in 0 until groupData.length()) {
                        val item = groupData.optJSONObject(j) ?: continue
                        result.add(
                            OnlineTopList(
                                id = item.optString("id", "$i-$j"),
                                pluginId = plugin.id,
                                pluginName = plugin.name,
                                title = item.optString("title", "热门榜单"),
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
                            title = entry.optString("title", "热门榜单"),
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
                    artist = item.optString("artist").ifBlank { item.optString("singer", "未知艺术家") },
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
