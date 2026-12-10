package com.lumen.player

import android.app.Activity
import android.app.Application
import android.os.Bundle
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.lumen.player.data.local.LumenDatabase
import com.lumen.player.data.local.MediaFileManager
import com.lumen.player.data.local.MediaScanner
import com.lumen.player.data.local.PreferencesStore
import com.lumen.player.data.nas.NasConfigStore
import com.lumen.player.data.nas.NasMediaSource
import com.lumen.player.data.remote.DeviceHeartbeatManager
import com.lumen.player.data.remote.GitHubUpdater
import com.lumen.player.data.remote.OnlineMetadataClient
import com.lumen.player.data.local.EmbeddedArtworkExtractor
import com.lumen.player.data.repository.ArtworkBackfillService
import com.lumen.player.data.repository.LyricsBackfillService
import com.lumen.player.data.repository.LyricsRepository
import com.lumen.player.data.repository.MediaRepository
import com.lumen.player.domain.parser.ColorExtractor
import com.lumen.player.player.GlobalIslandBridge
import com.lumen.player.player.PlayerController
import com.lumen.player.plugin.PluginRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application, imageLoader: ImageLoader) {
    val database = LumenDatabase.build(app)
    val preferencesStore = PreferencesStore(app)
    val pluginRepository = PluginRepository(app)
    val mediaScanner = MediaScanner(app)
    val mediaFileManager = MediaFileManager(app)
    val onlineClient = OnlineMetadataClient()
    val gitHubUpdater = GitHubUpdater(app)
    val deviceHeartbeatManager = DeviceHeartbeatManager(app)
    val colorExtractor = ColorExtractor(app, imageLoader)
    val nasConfigStore = NasConfigStore(app)
    val nasMediaSource = NasMediaSource(nasConfigStore)

    init {
        // 冷启动时立即把 Keystore 解密后的凭据灌入播放链路，保证恢复上次播放可用
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            nasConfigStore.config.collect { /* 映射内部已同步 NasCredentialProvider */ }
        }
    }

    val mediaRepository = MediaRepository(
        scanner = mediaScanner,
        favoriteDao = database.favoriteDao(),
        playlistDao = database.playlistDao(),
        lyricsCacheDao = database.lyricsCacheDao(),
        metadataCacheDao = database.metadataCacheDao(),
        playHistoryDao = database.playHistoryDao(),
        mediaOverrideDao = database.mediaOverrideDao(),
        preferencesStore = preferencesStore,
        nasMediaSource = nasMediaSource
    )

    val lyricsRepository = LyricsRepository(
        mediaScanner = mediaScanner,
        lyricsCacheDao = database.lyricsCacheDao(),
        metadataCacheDao = database.metadataCacheDao(),
        remoteClient = onlineClient
    )

    val embeddedArtworkExtractor = EmbeddedArtworkExtractor(app)

    val artworkBackfillService = ArtworkBackfillService(
        context = app,
        mediaRepository = mediaRepository,
        metadataCacheDao = database.metadataCacheDao(),
        lyricsRepository = lyricsRepository,
        colorExtractor = colorExtractor,
        embeddedArtwork = embeddedArtworkExtractor
    )

    val lyricsBackfillService = LyricsBackfillService(
        mediaRepository = mediaRepository,
        lyricsRepository = lyricsRepository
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
        container.deviceHeartbeatManager.start()
        registerForegroundTracker()
    }

    /**
     * 通过 ActivityLifecycleCallbacks 精确统计前台 Activity 数量，
     * 可靠判断应用是否真正处于前台（避免单 Activity onStart/onStop 时序错乱
     * 导致灵动岛在应用打开时误显示）。
     */
    private fun registerForegroundTracker() {
        var startedActivities = 0
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivities++
                GlobalIslandBridge.setAppForeground(true)
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivities = (startedActivities - 1).coerceAtLeast(0)
                // 仅当没有任何 Activity 处于 started 状态时才视为真正进入后台
                GlobalIslandBridge.setAppForeground(startedActivities > 0)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {
                GlobalIslandBridge.setAppForeground(true)
            }
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    override fun newImageLoader(): ImageLoader = sharedImageLoader
}
