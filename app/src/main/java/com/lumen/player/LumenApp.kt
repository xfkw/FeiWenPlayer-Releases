package com.lumen.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.lumen.player.data.local.LumenDatabase
import com.lumen.player.data.local.MediaFileManager
import com.lumen.player.data.local.MediaScanner
import com.lumen.player.data.local.PreferencesStore
import com.lumen.player.data.remote.GitHubUpdater
import com.lumen.player.data.remote.OnlineMetadataClient
import com.lumen.player.data.repository.LyricsRepository
import com.lumen.player.data.repository.MediaRepository
import com.lumen.player.domain.parser.ColorExtractor
import com.lumen.player.player.GlobalIslandBridge
import com.lumen.player.player.PlayerController
import com.lumen.player.plugin.PluginRepository

class AppContainer(app: Application, imageLoader: ImageLoader) {
    val database = LumenDatabase.build(app)
    val preferencesStore = PreferencesStore(app)
    val pluginRepository = PluginRepository(app)
    val mediaScanner = MediaScanner(app)
    val mediaFileManager = MediaFileManager(app)
    val onlineClient = OnlineMetadataClient()
    val gitHubUpdater = GitHubUpdater(app)
    val colorExtractor = ColorExtractor(app, imageLoader)

    val mediaRepository = MediaRepository(
        scanner = mediaScanner,
        favoriteDao = database.favoriteDao(),
        playlistDao = database.playlistDao(),
        lyricsCacheDao = database.lyricsCacheDao(),
        metadataCacheDao = database.metadataCacheDao(),
        playHistoryDao = database.playHistoryDao(),
        mediaOverrideDao = database.mediaOverrideDao(),
        preferencesStore = preferencesStore
    )

    val lyricsRepository = LyricsRepository(
        mediaScanner = mediaScanner,
        lyricsCacheDao = database.lyricsCacheDao(),
        metadataCacheDao = database.metadataCacheDao(),
        remoteClient = onlineClient
    )

    val playerController = PlayerController(
        context = app,
        mediaScanner = mediaScanner,
        mediaRepository = mediaRepository,
        lyricsRepository = lyricsRepository,
        colorExtractor = colorExtractor,
        preferencesStore = preferencesStore
    ).also { pc ->
        GlobalIslandBridge.onSkipNext = { pc.seekToNext() }
        GlobalIslandBridge.onSkipPrev = { pc.seekToPrevious() }
    }
}

class LumenApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    private val sharedImageLoader: ImageLoader by lazy {
        ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, sharedImageLoader)
    }

    override fun newImageLoader(): ImageLoader = sharedImageLoader
}
