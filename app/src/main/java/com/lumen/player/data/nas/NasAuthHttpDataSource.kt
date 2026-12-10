package com.lumen.player.data.nas

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource

/**
 * 为 Media3 的 HTTP 数据源加上「按主机精确匹配」的 WebDAV Basic 认证。
 *
 * 只有请求目标与配置中的 NAS 主机 / 端口一致时才注入 Authorization，
 * 因此其它在线媒体地址不会收到家庭 NAS 的账号口令。
 * 凭据从内存中的 NasCredentialProvider 实时读取，修改配置后无需重建播放器。
 */
@UnstableApi
class NasAuthHttpDataSourceFactory(userAgent: String) : HttpDataSource.Factory {

    private val delegate: DefaultHttpDataSource.Factory = DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(20_000)
        .setUserAgent(userAgent)

    override fun createDataSource(): HttpDataSource = NasAuthDataSource(delegate.createDataSource())

    override fun setDefaultRequestProperties(
        defaultRequestProperties: Map<String, String>
    ): HttpDataSource.Factory {
        delegate.setDefaultRequestProperties(defaultRequestProperties)
        return this
    }
}

@UnstableApi
private class NasAuthDataSource(
    private val delegate: HttpDataSource
) : HttpDataSource by delegate {

    override fun open(dataSpec: DataSpec): Long {
        val auth = NasCredentialProvider.headerFor(dataSpec.uri)
        val effectiveSpec = if (auth == null) {
            dataSpec
        } else {
            val headers = HashMap(dataSpec.httpRequestHeaders)
            headers["Authorization"] = auth
            dataSpec.buildUpon().setHttpRequestHeaders(headers).build()
        }
        return delegate.open(effectiveSpec)
    }
}
