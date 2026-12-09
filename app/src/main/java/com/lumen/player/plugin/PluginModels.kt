package com.lumen.player.plugin

import kotlinx.serialization.Serializable

@Serializable
data class InstalledPlugin(
    val id: String,
    val name: String,
    val version: String = "1.0.0",
    val author: String = "",
    val sourceUrl: String = "",
    val localFileName: String,
    val enabled: Boolean = true,
    val priority: Int = 0
)

@Serializable
data class ServerPluginEntry(
    val id: String,
    val name: String,
    val version: String = "1.0.0",
    val author: String = "",
    val url: String,
    val enabled: Boolean = true
)

@Serializable
data class ServerPluginManifest(
    val updatedAt: String = "",
    val plugins: List<ServerPluginEntry> = emptyList()
)

@Serializable
data class OnlineTrackItem(
    val id: String,
    val pluginId: String,
    val pluginName: String,
    val title: String,
    val artist: String = "未知艺术家",
    val album: String = "",
    val artwork: String? = null,
    val durationSec: Long = 0L,
    val rawJson: String = "{}"
)

@Serializable
data class OnlineTopList(
    val id: String,
    val pluginId: String,
    val pluginName: String,
    val title: String,
    val coverImg: String? = null,
    val description: String = "",
    val rawJson: String = "{}"
)

@Serializable
data class ResolvedMediaSource(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val quality: String = "standard"
)

@Serializable
data class OnlineLyricResult(
    val rawLrc: String = "",
    val translation: String? = null
)
