package com.lumen.player.data.nas

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 家庭 NAS（WebDAV）连接配置。
 *
 * password 只在内存中以明文存在；持久化时由 Android Keystore 中的 AES-GCM 密钥加密，
 * DataStore 里只保存密文，不会写入明文口令。
 */
data class NasConfig(
    val enabled: Boolean = false,
    val host: String = "",
    val port: Int = 5006,
    val useHttps: Boolean = true,
    val basePath: String = "/",
    val username: String = "",
    val password: String = "",
    val label: String = "家庭 NAS"
) {
    val isConfigured: Boolean
        get() = host.isNotBlank() && username.isNotBlank() && password.isNotBlank()

    val scheme: String get() = if (useHttps) "https" else "http"

    val hostKey: String get() = host.trim().lowercase()

    /** 不带路径的源点，形如 https://192.168.1.10:5006 */
    val origin: String get() = "$scheme://${host.trim()}:$port"

    val normalizedPath: String
        get() = basePath.trim().let {
            when {
                it.isBlank() -> "/"
                it.startsWith("/") -> it
                else -> "/$it"
            }
        }.trimEnd('/').ifEmpty { "/" }
}

/**
 * 播放链路使用的凭据提供者。
 *
 * 认证头只在请求目标与已配置 NAS 的主机 / 端口完全一致时才注入，
 * 避免把家庭 NAS 的账号口令发送给其它媒体地址。
 */
object NasCredentialProvider {
    @Volatile private var hostKey: String = ""
    @Volatile private var port: Int = -1
    @Volatile private var authHeader: String? = null

    fun update(config: NasConfig) {
        if (!config.enabled || !config.isConfigured) {
            clear()
            return
        }
        hostKey = config.hostKey
        port = config.port
        authHeader = runCatching { Credentials.basic(config.username, config.password) }.getOrNull()
    }

    fun clear() {
        hostKey = ""
        port = -1
        authHeader = null
    }

    fun headerFor(uri: Uri): String? {
        val header = authHeader ?: return null
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
        if (uri.host?.lowercase() != hostKey || hostKey.isBlank()) return null
        val uriPort = uri.port
        if (uriPort != -1 && uriPort != port) return null
        if (uriPort == -1 && port != 80 && port != 443) return null
        return header
    }
}

private val Context.nasDataStore by preferencesDataStore(name = "lumen_nas")

class NasConfigStore(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("nas_enabled")
        val HOST = stringPreferencesKey("nas_host")
        val PORT = intPreferencesKey("nas_port")
        val USE_HTTPS = booleanPreferencesKey("nas_use_https")
        val BASE_PATH = stringPreferencesKey("nas_base_path")
        val USERNAME = stringPreferencesKey("nas_username")
        val PASSWORD_CIPHER = stringPreferencesKey("nas_password_cipher")
        val LABEL = stringPreferencesKey("nas_label")
    }

    val config: Flow<NasConfig> = context.nasDataStore.data.map { prefs ->
        val cipher = prefs[Keys.PASSWORD_CIPHER].orEmpty()
        val password = if (cipher.isBlank()) "" else runCatching { NasCrypto.decrypt(cipher) }.getOrDefault("")
        NasConfig(
            enabled = prefs[Keys.ENABLED] ?: false,
            host = prefs[Keys.HOST].orEmpty(),
            port = prefs[Keys.PORT] ?: 5006,
            useHttps = prefs[Keys.USE_HTTPS] ?: true,
            basePath = prefs[Keys.BASE_PATH].orEmpty().ifBlank { "/" },
            username = prefs[Keys.USERNAME].orEmpty(),
            password = password,
            label = prefs[Keys.LABEL].orEmpty().ifBlank { "家庭 NAS" }
        ).also { NasCredentialProvider.update(it) }
    }.flowOn(Dispatchers.IO)

    suspend fun snapshot(): NasConfig = config.first()

    suspend fun save(config: NasConfig) {
        val normalized = config.copy(
            host = config.host.trim(),
            basePath = config.normalizedPath,
            port = config.port.coerceIn(1, 65535),
            label = config.label.trim().ifBlank { "家庭 NAS" }
        )
        val cipher = withContext(Dispatchers.IO) {
            if (normalized.password.isBlank()) "" else NasCrypto.encrypt(normalized.password)
        }
        context.nasDataStore.edit { prefs ->
            prefs[Keys.ENABLED] = normalized.enabled
            prefs[Keys.HOST] = normalized.host
            prefs[Keys.PORT] = normalized.port
            prefs[Keys.USE_HTTPS] = normalized.useHttps
            prefs[Keys.BASE_PATH] = normalized.basePath
            prefs[Keys.USERNAME] = normalized.username
            prefs[Keys.PASSWORD_CIPHER] = cipher
            prefs[Keys.LABEL] = normalized.label
        }
        NasCredentialProvider.update(normalized)
    }

    suspend fun clear() {
        context.nasDataStore.edit { it.clear() }
        NasCredentialProvider.clear()
    }
}

/** Android Keystore 保护的 AES-256-GCM 口令加解密。密钥永不导出。 */
private object NasCrypto {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "feiwen_nas_aes_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val payload = Base64.encodeToString(
            cipher.doFinal(plain.toByteArray(Charsets.UTF_8)),
            Base64.NO_WRAP
        )
        return "$iv:$payload"
    }

    fun decrypt(blob: String): String {
        val parts = blob.split(':', limit = 2)
        require(parts.size == 2) { "invalid cipher payload" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val payload = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(payload), Charsets.UTF_8)
    }
}
