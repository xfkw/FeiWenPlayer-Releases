package com.lumen.player.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.lumen.player.data.local.CarCockpitStyle
import com.lumen.player.data.local.CarColorPalette
import com.lumen.player.data.local.TrackSwitchAnimationStyle
import com.lumen.player.domain.model.AppThemeStyle
import com.lumen.player.domain.model.LibraryLayoutMode
import com.lumen.player.domain.model.LibrarySortBy
import java.util.Locale

enum class AppLanguage(val nativeLabel: String) {
    SYSTEM("跟随系统 / Auto"),
    ZH("简体中文"),
    EN("English"),
    JA("日本語"),
    KO("한국어")
}

@Immutable
data class AppStrings(
    val lang: AppLanguage,
    val appName: String,
    val appTagline: String,
    // Root & Permission
    val tabMusic: String,
    val tabVideo: String,
    val tabPlaylist: String,
    val welcomeTitle: String,
    val welcomeDesc: String,
    val grantPermissionBtn: String,
    val back: String,
    val save: String,
    val cancel: String,
    val done: String,
    val close: String,
    val confirm: String,
    val refresh: String,
    val search: String,
    val settings: String,
    val clear: String,
    val more: String,
    val delete: String,

    // Music Library
    val libraryTitle: String,
    val searchPlaceholder: String,
    val tabSongs: String,
    val tabAlbums: String,
    val tabArtists: String,
    val tabFolders: String,
    val scanning: String,
    val shufflePlay: String,
    val switchLayout: String,
    val sortLabelTitle: String,
    val emptyAudioHint: String,
    val emptyAlbumsHint: String,
    val playNext: String,
    val toggleFavAdd: String,
    val toggleFavRemove: String,
    val addToPlaylistPrefix: String,
    val goToPlaylistHint: String,
    val editRenameMenu: String,
    val deleteSongMenu: String,
    val deleteVideoMenu: String,
    val deleteFolderDesc: String,
    val enqueuedNextToast: String,
    val addedToPlaylistToast: String,
    val addedSafFolderToast: String,
    val scanDirectoryBtn: String,
    val scanDirectoryHint: String,
    val scanningToast: String,
    val scanCompletedToast: (Int, Int) -> String,
    val sectionCarMode: String,
    val carUiModeTitle: String,
    val carUiModeAuto: String,
    val carUiModeAlwaysCar: String,
    val carUiModeAlwaysPhone: String,
    val carSteerKeysTitle: String,
    val carSteerKeysDesc: String,
    val carDashTitle: String,
    val carTabSongs: String,
    val carTabVideo: String,
    val carTabLyrics: String,
    val carUsbScanShort: String,
    val carNowPlayingPill: String,
    val carVolumeLabel: String,
    val clearedCachesToast: String,
    val restoredHiddenToast: String,
    val metadataSavedToast: String,
    val metadataAndFileRenamedToast: String,
    val removedFromListToast: String,
    val deletedFromDiskToast: String,

    // Sort & Layout Labels
    val sortTitle: String,
    val sortPlayCount: String,
    val sortDateAdded: String,
    val sortDuration: String,
    val sortArtist: String,
    val sortFolder: String,
    val layoutClassic: String,
    val layoutCompact: String,
    val layoutGrid: String,

    // Video Library & Video Player
    val videoTitle: String,
    val videoTabAll: String,
    val videoTabFolders: String,
    val emptyVideoHint: String,
    val bgListenShort: String,
    val bgListenAudio: String,
    val localVideoFallback: String,
    val fastForward2x: String,
    val aspectFit: String,
    val aspectZoom: String,
    val aspectFill: String,
    val aspectRatioLabel: String,
    val tracksAndSubtitles: String,
    val audioTrackTitle: String,
    val defaultAudioTrack: String,
    val subtitleTrackTitle: String,
    val disableSubtitles: String,
    val pipMode: String,
    val fullscreenEnter: String,
    val fullscreenExit: String,
    val lockScreen: String,
    val unlockScreen: String,
    val seekBack10s: String,
    val seekFwd10s: String,
    val playOrPause: String,
    val prevVideo: String,
    val nextVideo: String,
    val swipeReleaseNext: String,
    val swipeReleasePrev: String,

    // Now Playing Sheet & Island
    val playQueue: String,
    val songInfoAndLyrics: String,
    val timerAndEq: String,
    val switchToVideo: String,
    val vinylMode: String,
    val coverMode: String,
    val lyricsBtn: String,
    val searchLyricsPlaceholder: String,
    val searchBtn: String,
    val noLyricsCandidates: String,
    val loadingLyrics: String,
    val noLyricsYet: String,
    val offsetAhead: String,
    val offsetDelay: String,
    val offsetReset: String,
    val sleepTimerOff: String,
    val eqTitle: String,
    val islandPrev: String,
    val islandNext: String,
    val islandQueue: String,
    val islandLyrics: String,
    val nowPlayingTag: String,
    val pausedTag: String,
    val mediaTypeAudio: String,
    val mediaTypeVideo: String,
    val returnToVideoShort: String,

    // Playlists
    val playlistTitle: String,
    val createPlaylist: String,
    val playlistNameHint: String,
    val createBtn: String,
    val statTotalTracks: String,
    val statFavorites: String,
    val statTotalPlays: String,
    val favPlaylistTitle: String,
    val mostPlayedTitle: String,
    val recentPlayedTitle: String,
    val customPlaylistsSection: String,
    val emptyPlaylistHint: String,
    val noCustomPlaylistsHint: String,
    val removeFromPlaylist: String,

    // Settings
    val settingsTitle: String,
    val sectionLanguage: String,
    val languageSubtitle: String,
    val sectionTheme: String,
    val currentBadge: String,
    val sectionDisplayIsland: String,
    val hideStatusBarTitle: String,
    val hideStatusBarDesc: String,
    val vinylDefaultTitle: String,
    val vinylDefaultDesc: String,
    val topMicroLyricsTitle: String,
    val topMicroLyricsDesc: String,
    val showMiniBarTitle: String,
    val showMiniBarDesc: String,
    val globalIslandTitle: String,
    val globalIslandGranted: String,
    val globalIslandNeedPerm: String,
    val sectionOnlineMeta: String,
    val autoLyricsTitle: String,
    val autoLyricsDesc: String,
    val autoArtworkTitle: String,
    val autoArtworkDesc: String,
    val backfillArtworkTitle: String,
    val backfillArtworkDesc: String,
    val backfillArtworkBtn: String,
    val backfillArtworkRunning: String,
    val showTranslationTitle: String,
    val showTranslationDesc: String,
    val sectionScanFilter: String,
    val minAudioDurTitle: String,
    val filterNone: String,
    val addSafFolderTitle: String,
    val restoreHiddenTitle: String,
    val restoreHiddenDesc: String,
    val clearCacheTitle: String,
    val aboutEntryTitle: String,

    // About & GitHub Updater
    val aboutTitle: String,
    val heroSubtitle: String,
    val sectionAuthorRepo: String,
    val editInfoBtn: String,
    val githubRepoLabel: String,
    val openGithubDesc: String,
    val sectionUpdate: String,
    val updateIdleDesc: String,
    val upToDatePrefix: String,
    val newVersionFound: String,
    val downloadingApk: String,
    val installApkNow: String,
    val unknownAppInstallHint: String,
    val downloadUpdateBtn: String,
    val downloadFailedHint: String,
    val openReleaseBtn: String,
    val checkingUpdateBtn: String,
    val checkUpdateBtn: String,
    val openSourceCreditsTitle: String,
    val editAuthorDialogTitle: String,
    val authorNameLabel: String,
    val authorBioLabel: String,
    val githubSlugLabel: String,

    // Edit & Delete Dialogs
    val editMediaDialogTitleSong: String,
    val editMediaDialogTitleVideo: String,
    val fieldTitleLabel: String,
    val fieldArtistLabelSong: String,
    val fieldArtistLabelVideo: String,
    val fieldAlbumLabel: String,
    val fieldFileNameLabel: String,
    val renamePhysicalToggleTitle: String,
    val renamePhysicalToggleDesc: String,
    val deleteFileDialogTitle: String,
    val deleteFolderDialogTitle: String,
    val deleteOptionListTitle: String,
    val deleteOptionListSongDesc: String,
    val deleteOptionListFolderDesc: String,
    val deleteOptionDiskTitle: String,
    val deleteOptionDiskFileDesc: String,

    // Theme Display Names & Subtitles
    val themeIpodName: String,
    val themeIpodSub: String,
    val themeAppleName: String,
    val themeAppleSub: String,
    val themeGoogleName: String,
    val themeGoogleSub: String,
    val themeFluentName: String,
    val themeFluentSub: String,
    val themeSodaName: String,
    val themeSodaSub: String
) {
    fun songCount(n: Int): String = when (tabMusic) {
        "音乐" -> "$n 首"
        "Music" -> "$n tracks"
        "音楽" -> "$n 曲"
        else -> "$n 곡"
    }

    fun trackCountFull(n: Int): String = when (tabMusic) {
        "音乐" -> "$n 首曲目"
        "Music" -> "$n tracks"
        "音楽" -> "$n 曲"
        else -> "${n}곡"
    }

    fun playCountInline(n: Int): String = if (n <= 0) "" else when (tabMusic) {
        "音乐" -> " · 播${n}次"
        "Music" -> " · ${n} plays"
        "音楽" -> " · ${n}回再生"
        else -> " · ${n}회 재생"
    }

    fun playCountShort(n: Int): String = if (n <= 0) "" else when (tabMusic) {
        "音乐" -> " · ${n}次"
        "Music" -> " · $n"
        "音楽" -> " · ${n}回"
        else -> " · ${n}회"
    }

    fun videoSummary(n: Int): String = when (tabMusic) {
        "音乐" -> "共 $n 个本地视频 · 支持后台听歌与画中画"
        "Music" -> "$n local videos · Background audio & PiP"
        "音楽" -> "ローカル動画 $n 本 · バックグラウンド再生・PiP対応"
        else -> "로컬 동영상 ${n}개 · 백그라운드 오디오 및 PiP 지원"
    }

    fun videoCountShort(n: Int): String = when (tabMusic) {
        "音乐" -> "$n 个视频"
        "Music" -> "$n videos"
        "音楽" -> "$n 本"
        else -> "${n}개 동영상"
    }

    fun safFolderSummary(count: Int): String = when (tabMusic) {
        "音乐" -> "已挂载 $count 个目录 · 防漏扫 APE / DSF / RMVB / MKV"
        "Music" -> "$count mounted folders · Deep scan for APE / DSF / RMVB / MKV"
        "音楽" -> "$count 件のフォルダ · APE / DSF / RMVB / MKV を詳細スキャン"
        else -> "${count}개 폴더 연결됨 · APE / DSF / RMVB / MKV 정밀 스캔"
    }

    fun secUnit(sec: Int): String = when (tabMusic) {
        "音乐" -> "${sec}秒"
        "Music" -> "${sec}s"
        "音楽" -> "${sec}秒"
        else -> "${sec}초"
    }

    // 补充文案查表：以中文原文为键，未收录时回退中文
    fun ui(zh: String, vararg args: Any?): String = uiText(lang, zh, *args)

    fun sleepMinLabel(mins: Int): String = when (tabMusic) {
        "音乐" -> "${mins} 分钟"
        "Music" -> "${mins} min"
        "音楽" -> "${mins} 分"
        else -> "${mins}분"
    }

    fun deleteOptionDiskFolderDesc(count: Int): String = when (tabMusic) {
        "音乐" -> "将从手机存储中永久删除该文件夹内全部 $count 个媒体文件，不可恢复"
        "Music" -> "Permanently delete all $count media files in this folder from device storage"
        "音楽" -> "このフォルダ内の $count 件のファイルを端末ストレージから完全に削除します"
        else -> "이 폴더 내 미디어 파일 ${count}개를 기기 저장소에서 영구 삭제합니다"
    }

    fun sortLabel(sortBy: LibrarySortBy): String = when (sortBy) {
        LibrarySortBy.TITLE -> sortTitle
        LibrarySortBy.PLAY_COUNT -> sortPlayCount
        LibrarySortBy.DATE_ADDED -> sortDateAdded
        LibrarySortBy.DURATION -> sortDuration
        LibrarySortBy.ARTIST -> sortArtist
        LibrarySortBy.FOLDER -> sortFolder
    }

    fun layoutLabel(mode: LibraryLayoutMode): String = when (mode) {
        LibraryLayoutMode.CLASSIC -> layoutClassic
        LibraryLayoutMode.COMPACT -> layoutCompact
        LibraryLayoutMode.GRID -> layoutGrid
    }

    fun themeName(style: AppThemeStyle): String = when (style) {
        AppThemeStyle.LUXURY_LIGHT, AppThemeStyle.LUXURY_DARK -> ui(style.displayName)
        AppThemeStyle.IPOD_MINIMAL -> themeIpodName
        AppThemeStyle.APPLE_LIQUID_GLASS -> themeAppleName
        AppThemeStyle.GOOGLE_M3 -> themeGoogleName
        AppThemeStyle.MICROSOFT_FLUENT -> themeFluentName
        AppThemeStyle.BYTEDANCE_SODA -> themeSodaName
    }

    fun themeSubtitle(style: AppThemeStyle): String = when (style) {
        AppThemeStyle.LUXURY_LIGHT, AppThemeStyle.LUXURY_DARK -> ui(style.subtitle)
        AppThemeStyle.IPOD_MINIMAL -> themeIpodSub
        AppThemeStyle.APPLE_LIQUID_GLASS -> themeAppleSub
        AppThemeStyle.GOOGLE_M3 -> themeGoogleSub
        AppThemeStyle.MICROSOFT_FLUENT -> themeFluentSub
        AppThemeStyle.BYTEDANCE_SODA -> themeSodaSub
    }

    val carCockpitStyleTitle: String
        get() = when (tabMusic) {
            "音乐" -> "车机布局风格（2套）"
            "Music" -> "Cockpit Layout (2 Styles)"
            "音楽" -> "コックピットレイアウト (2種)"
            else -> "콕핏 레이아웃 (2종)"
        }

    val carPaletteTitle: String
        get() = when (tabMusic) {
            "音乐" -> "车机配色方案"
            "Music" -> "Cockpit Color Palette"
            "音楽" -> "コックピット配色テーマ"
            else -> "콕핏 컬러 테마"
        }

    fun carStyleName(style: CarCockpitStyle): String = when (style) {
        CarCockpitStyle.SU7_TESLA_SPLIT -> when (tabMusic) {
            "音乐" -> "流光双栏"
            "Music" -> "Aurora Split"
            "音楽" -> "オーロラ2画面"
            else -> "오로라 스플릿"
        }
        CarCockpitStyle.PORSCHE_OBSIDIAN -> when (tabMusic) {
            "音乐" -> "黑曜石夜驾"
            "Music" -> "Obsidian Night"
            "音楽" -> "オブシディアン・ナイト"
            else -> "옵시디언 나이트"
        }
    }

    fun carPaletteName(palette: CarColorPalette): String = when (palette) {
        CarColorPalette.ALBUM_ADAPTIVE -> when (tabMusic) {
            "音乐" -> "跟随封面极光"
            "Music" -> "Album Adaptive"
            "音楽" -> "ジャケット連動"
            else -> "앨범 커버 연동"
        }
        CarColorPalette.OCEAN_ICE -> when (tabMusic) {
            "音乐" -> "冰川极光蓝"
            "Music" -> "Glacier Blue"
            "音楽" -> "グレイシャーブルー"
            else -> "글레이셔 블루"
        }
        CarColorPalette.OBSIDIAN_AMBER -> when (tabMusic) {
            "音乐" -> "黑曜石琥珀金"
            "Music" -> "Obsidian Amber"
            "音楽" -> "オブシディアン・アンバー"
            else -> "옵시디언 앰버"
        }
        CarColorPalette.AURORA_EMERALD -> when (tabMusic) {
            "音乐" -> "森境翡翠青"
            "Music" -> "Aurora Emerald"
            "音楽" -> "エメラルドオーロラ"
            else -> "오로라 에메랄드"
        }
        CarColorPalette.CRIMSON_PULSE -> when (tabMusic) {
            "音乐" -> "赛道赤焰红"
            "Music" -> "Track Crimson"
            "音楽" -> "クリムゾンパルス"
            else -> "크림슨 펄스"
        }
        CarColorPalette.MONO_SILVER -> when (tabMusic) {
            "音乐" -> "纯境液态银"
            "Music" -> "Liquid Silver"
            "音楽" -> "リキッドシルバー"
            else -> "리퀴드 실버"
        }
    }

    fun currentVersionLabel(ver: String): String = when (tabMusic) {
        "音乐" -> "当前版本 v$ver"
        "Music" -> "Current Version v$ver"
        "音楽" -> "現在のバージョン v$ver"
        else -> "현재 버전 v$ver"
    }

    val updateNowBtn: String
        get() = when (tabMusic) {
            "音乐" -> "立即更新"
            "Music" -> "Update Now"
            "音楽" -> "今すぐ更新"
            else -> "지금 업데이트"
        }

    val skipVersionBtn: String
        get() = when (tabMusic) {
            "音乐" -> "跳过此版本"
            "Music" -> "Skip This Version"
            "音楽" -> "このバージョンをスキップ"
            else -> "이 버전 건너뛰기"
        }

    val trackSwitchAnimTitle: String
        get() = when (tabMusic) {
            "音乐" -> "切歌封面动效（2套可选）"
            "Music" -> "Track Switch Animation (2 Styles)"
            "音楽" -> "曲切り替えアニメーション (2種)"
            else -> "곡 전환 애니메이션 (2종)"
        }

    fun trackSwitchAnimName(style: TrackSwitchAnimationStyle): String = when (style) {
        TrackSwitchAnimationStyle.DIRECTIONAL_SLIDE -> when (tabMusic) {
            "音乐" -> "方向 3D 滑切"
            "Music" -> "Directional 3D Slide"
            "音楽" -> "方向 3D スライド"
            else -> "방향 3D 슬라이드"
        }
        TrackSwitchAnimationStyle.COVER_FLOW_3D -> when (tabMusic) {
            "音乐" -> "经典 3D 唱片流"
            "Music" -> "Classic 3D Flow"
            "音楽" -> "クラシック 3D フロー"
            else -> "클래식 3D 플로우"
        }
    }

    val aboutComplianceNotice: String
        get() = when (tabMusic) {
            "音乐" -> "AndroidX Media3 (Apache-2.0) · Jellyfin FFmpeg Decoder / FFmpeg (LGPL-2.1+, https://github.com/jellyfin/jellyfin-androidx-media) · Jetpack Compose · Coil · Room · OkHttp · LRCLIB\n\n隐私与版权说明：本应用仅在本地播放用户自有音视频文件；车机模式音频频谱仅读取播放会话 FFT 数据，不录制外部环境音。在线歌词与封面由第三方公开服务（LRCLIB / iTunes Search）提供，版权归原权利人所有。"
            "Music" -> "AndroidX Media3 (Apache-2.0) · Jellyfin FFmpeg Decoder / FFmpeg (LGPL-2.1+, https://github.com/jellyfin/jellyfin-androidx-media) · Jetpack Compose · Coil · Room · OkHttp · LRCLIB\n\nPrivacy & Copyright: Plays local user-owned media only. Cockpit FFT visualizer reads active playback session spectrum without recording microphone room audio. Online lyrics/artwork are sourced from LRCLIB / iTunes Search and remain the property of their respective copyright holders."
            "音楽" -> "AndroidX Media3 (Apache-2.0) · Jellyfin FFmpeg Decoder / FFmpeg (LGPL-2.1+, https://github.com/jellyfin/jellyfin-androidx-media) · Jetpack Compose · Coil · Room · OkHttp · LRCLIB\n\nプライバシーと著作権：ローカル保存された個人メディアのみを再生します。車載FFTビジュアライザーは再生セッションのスペクトルのみを取得し、マイク音声の録音は行いません。オンライン歌詞・ジャケットは LRCLIB / iTunes Search から取得され、権利は各著作権者に帰属します。"
            else -> "AndroidX Media3 (Apache-2.0) · Jellyfin FFmpeg Decoder / FFmpeg (LGPL-2.1+, https://github.com/jellyfin/jellyfin-androidx-media) · Jetpack Compose · Coil · Room · OkHttp · LRCLIB\n\n개인정보 및 저작권 안내: 기기 내 로컬 미디어만 재생합니다. 차량용 FFT 비주얼라이저는 재생 세션의 주파수만 읽으며 외부 마이크 녹음을 하지 않습니다. 온라인 가사 및 커버는 LRCLIB / iTunes Search에서 제공되며 저작권은 원저작권자에게 있습니다."
        }

    val sectionEffectsTitle: String
        get() = when (tabMusic) {
            "音乐" -> "播放页交互与动效开关"
            "Music" -> "Player Effects & Feedback"
            "音楽" -> "再生画面エフェクト設定"
            else -> "재생 화면 효과 및 피드백"
        }

    val toggleEffectsLabel: String
        get() = when (tabMusic) {
            "音乐" -> "胶片外层节奏呼吸光环"
            "Music" -> "Rhythm Halo Around Disc"
            "音楽" -> "ジャケット外周リズム光輪"
            else -> "디스크 외곽 리듬 헤일로"
        }

    val toggleWhispersLabel: String
        get() = when (tabMusic) {
            "音乐" -> "播放次数里程碑与陪伴话语"
            "Music" -> "Milestone & Companion Whispers"
            "音楽" -> "再生回数マイルストーンメッセージ"
            else -> "재생 횟수 마일스톤 메시지"
        }

    val toggleLoveEggLabel: String
        get() = when (tabMusic) {
            "音乐" -> "连点 5 次「飞月寻敏」LOVE 彩蛋"
            "Music" -> "5-Tap 「FeiYueXunMin」 LOVE Egg"
            "音楽" -> "5回連打「飛月尋敏」LOVE演出"
            else -> "5연타 「비월심민」 LOVE 이펙트"
        }

    val toggleHapticLabel: String
        get() = when (tabMusic) {
            "音乐" -> "按钮与手势轻触觉反馈"
            "Music" -> "Button & Gesture Haptic Feedback"
            "音楽" -> "ボタン・ジェスチャー触覚フィードバック"
            else -> "버튼 및 제스처 햅틱 피드백"
        }

    val queueNoMoreTracks: String
        get() = when (tabMusic) {
            "音乐" -> "队列中没有更多歌曲"
            "Music" -> "No more tracks in queue"
            "音楽" -> "キューにこれ以上曲がありません"
            else -> "대기열에 더 이상 곡이 없습니다"
        }

    val queueExitShuffleToSort: String
        get() = when (tabMusic) {
            "音乐" -> "退出随机播放后可排序"
            "Music" -> "Turn off shuffle to reorder queue"
            "音楽" -> "シャッフル解除後に並び替え可能"
            else -> "셔플 해제 후 순서를 변경할 수 있습니다"
        }
}

val ZhAppStrings = AppStrings(
    lang = AppLanguage.ZH,
    appName = "飞文",
    appTagline = "FeiWen · 极简影音乐库",
    tabMusic = "音乐",
    tabVideo = "视频",
    tabPlaylist = "歌单",
    welcomeTitle = "欢迎使用 飞文",
    welcomeDesc = "需要读取本地音频与视频权限，以扫描设备中的无损音乐与高清视频。",
    grantPermissionBtn = "授权本地音视频访问",
    back = "返回",
    save = "保存",
    cancel = "取消",
    done = "完成",
    close = "关闭",
    confirm = "确认",
    refresh = "扫描刷新",
    search = "搜索",
    settings = "设置",
    clear = "清除",
    more = "更多",
    delete = "删除",

    libraryTitle = "音乐库",
    searchPlaceholder = "搜索歌名 / 歌手 / 专辑",
    tabSongs = "歌曲",
    tabAlbums = "专辑",
    tabArtists = "歌手",
    tabFolders = "文件夹",
    scanning = "扫描中...",
    shufflePlay = "随机",
    switchLayout = "切换列表样式",
    sortLabelTitle = "排序",
    emptyAudioHint = "暂无本地音频\n请在设置中授予媒体权限或添加扫描目录",
    emptyAlbumsHint = "暂无专辑",
    playNext = "下一首播放",
    toggleFavAdd = "收藏到「我喜欢」",
    toggleFavRemove = "取消收藏",
    addToPlaylistPrefix = "添加到 ",
    goToPlaylistHint = "前往「歌单」页可新建歌单",
    editRenameMenu = "重命名 / 编辑信息",
    deleteSongMenu = "删除歌曲",
    deleteVideoMenu = "删除视频",
    deleteFolderDesc = "删除文件夹",
    enqueuedNextToast = "已加入下一首播放",
    addedToPlaylistToast = "已添加到歌单",
    addedSafFolderToast = "已挂载目录并完成深度扫描",
    scanDirectoryBtn = "扫描指定文件夹",
    scanDirectoryHint = "手动选择本地目录（如 mv / 下载目录）深度索引音频与视频",
    scanningToast = "正在全盘扫描本地音视频…",
    scanCompletedToast = { a, v -> "扫描完成：共 $a 首歌曲 · $v 个视频" },
    sectionCarMode = "车机驾驶舱与方控",
    carUiModeTitle = "车机模式切换",
    carUiModeAuto = "车机/平板自动",
    carUiModeAlwaysCar = "始终开启车机",
    carUiModeAlwaysPhone = "仅手机界面",
    carSteerKeysTitle = "方控频道键切歌兼容",
    carSteerKeysDesc = "将部分车机方向盘频道/翻页键映射为上一曲/下一曲",
    carDashTitle = "飞文 · 驾驶舱",
    carTabSongs = "音乐",
    carTabVideo = "视频",
    carTabLyrics = "歌词",
    carUsbScanShort = "扫 U 盘",
    carNowPlayingPill = "播放中",
    carVolumeLabel = "媒体音量",
    clearedCachesToast = "已清理在线歌词与封面缓存",
    restoredHiddenToast = "已恢复全部隐藏项并重新扫描",
    metadataSavedToast = "已更新媒体信息",
    metadataAndFileRenamedToast = "已更新信息并重命名本地文件",
    removedFromListToast = "已从列表移除",
    deletedFromDiskToast = "已从本地存储永久删除",

    sortTitle = "歌名",
    sortPlayCount = "播放次数",
    sortDateAdded = "最近添加",
    sortDuration = "时长",
    sortArtist = "歌手",
    sortFolder = "文件夹",
    layoutClassic = "经典列表",
    layoutCompact = "紧凑列表",
    layoutGrid = "双列封面",

    videoTitle = "视频",
    videoTabAll = "全部视频",
    videoTabFolders = "文件夹",
    emptyVideoHint = "暂无本地视频\n支持 MP4 / MKV / MOV / WebM / AVI / RMVB 等",
    bgListenShort = "后台听",
    bgListenAudio = "纯音频后台听",
    localVideoFallback = "本地视频",
    fastForward2x = "2.0x 快进中",
    aspectFit = "画面 · 适应",
    aspectZoom = "画面 · 铺满",
    aspectFill = "画面 · 拉伸",
    aspectRatioLabel = "画面比例",
    tracksAndSubtitles = "音轨与字幕",
    audioTrackTitle = "音轨",
    defaultAudioTrack = "默认音轨",
    subtitleTrackTitle = "字幕",
    disableSubtitles = "关闭字幕",
    pipMode = "画中画",
    fullscreenEnter = "全屏",
    fullscreenExit = "竖屏",
    lockScreen = "锁定屏幕",
    unlockScreen = "解锁屏幕",
    seekBack10s = "快退10秒",
    seekFwd10s = "快进10秒",
    playOrPause = "播放或暂停",
    prevVideo = "上一个视频",
    nextVideo = "下一个视频",
    swipeReleaseNext = "松手切换下一个",
    swipeReleasePrev = "松手切换上一个",

    playQueue = "播放队列",
    songInfoAndLyrics = "歌曲信息与在线歌词",
    timerAndEq = "定时与均衡器",
    switchToVideo = "切回视频",
    vinylMode = "黑胶模式",
    coverMode = "封面模式",
    lyricsBtn = "歌词",
    searchLyricsPlaceholder = "输入歌名或歌手搜索歌词",
    searchBtn = "搜索",
    noLyricsCandidates = "点击搜索获取匹配歌词",
    loadingLyrics = "正在匹配在线歌词...",
    noLyricsYet = "暂无歌词，点击上方搜索匹配",
    offsetAhead = "提前 0.5s",
    offsetDelay = "延后 0.5s",
    offsetReset = "归零",
    sleepTimerOff = "关闭定时",
    eqTitle = "均衡器预设",
    islandPrev = "上一首",
    islandNext = "下一首",
    islandQueue = "队列",
    islandLyrics = "歌词",
    nowPlayingTag = "正在播放",
    pausedTag = "已暂停",
    mediaTypeAudio = "音乐",
    mediaTypeVideo = "视频",
    returnToVideoShort = "画面",

    playlistTitle = "歌单",
    createPlaylist = "新建歌单",
    playlistNameHint = "例如：深夜循环 / 通勤歌单",
    createBtn = "创建",
    statTotalTracks = "媒体总数",
    statFavorites = "收藏",
    statTotalPlays = "累计播放",
    favPlaylistTitle = "我喜欢的音乐",
    mostPlayedTitle = "最常播放 TOP 30",
    recentPlayedTitle = "最近播放",
    customPlaylistsSection = "自建歌单",
    emptyPlaylistHint = "该列表暂无曲目",
    noCustomPlaylistsHint = "点击右上角 + 创建你的第一个自定义歌单",
    removeFromPlaylist = "移出歌单",

    settingsTitle = "设置",
    sectionLanguage = "界面语言 · Language / 言語 / 언어",
    languageSubtitle = "立即切换所有界面文字（支持中/英/日/韩四语）",
    sectionTheme = "界面主题风格",
    currentBadge = "当前",
    sectionDisplayIsland = "沉浸显示与播放控制",
    hideStatusBarTitle = "隐藏顶部系统状态栏",
    hideStatusBarDesc = "内容延伸至屏幕顶缘与挖孔区域，状态栏图标不再占用空间（顶缘下拉可临时查看）",
    vinylDefaultTitle = "全屏播放默认使用黑胶旋转唱片",
    vinylDefaultDesc = "黑胶唱片随播放平稳旋转并附带动态摆动唱臂（可在播放页随时切换）",
    topMicroLyricsTitle = "紧凑胶囊内显示单行微歌词",
    topMicroLyricsDesc = "切出全屏播放页时在顶部胶囊滚动当前歌词",
    showMiniBarTitle = "底部悬浮当前播放条",
    showMiniBarDesc = "缩小播放页或回到首页时，直观展示当前播放的音乐/视频名称与快捷控制",
    globalIslandTitle = "应用外全局顶部灵动胶囊",
    globalIslandGranted = "已授予悬浮窗权限，切到其他 App 也可控歌与看词",
    globalIslandNeedPerm = "点击开启后将跳转系统悬浮窗授权页（可选）",
    sectionOnlineMeta = "在线歌词与封面补全（LRCLIB + iTunes）",
    autoLyricsTitle = "自动在线匹配同步歌词",
    autoLyricsDesc = "本地无 .lrc 时自动从 LRCLIB 开放歌词库拉取并缓存",
    autoArtworkTitle = "自动补全高清封面与资料",
    autoArtworkDesc = "缺少内嵌封面时通过 iTunes / MusicBrainz 公开搜索获取高清封面",
    backfillArtworkTitle = "一键补全缺失封面",
    backfillArtworkDesc = "批量扫描本地歌曲，为没有封面的曲目在线匹配并缓存封面",
    backfillArtworkBtn = "开始补全",
    backfillArtworkRunning = "补全中…",
    showTranslationTitle = "显示双语翻译歌词",
    showTranslationDesc = "存在翻译轨时自动显示中英对照",
    sectionScanFilter = "本地全格式扫描与过滤",
    minAudioDurTitle = "音频最小时长过滤（屏蔽提示音与语音）",
    filterNone = "不过滤",
    addSafFolderTitle = "添加深度扫描文件夹（SAF）",
    restoreHiddenTitle = "恢复已从列表隐藏的曲目与文件夹",
    restoreHiddenDesc = "清除隐藏屏蔽规则并重新完整扫描本地存储",
    clearCacheTitle = "清理已缓存的在线歌词与封面索引",
    aboutEntryTitle = "关于 飞文 与在线更新",

    aboutTitle = "关于 飞文",
    heroSubtitle = "Media3 + FFmpeg 全格式本地音视频播放器",
    sectionAuthorRepo = "作者与开源仓库",
    editInfoBtn = "编辑信息",
    githubRepoLabel = "GitHub 仓库",
    openGithubDesc = "打开 GitHub",
    sectionUpdate = "GitHub Releases 在线更新",
    updateIdleDesc = "点击下方按钮检查 GitHub Release 最新版本并下载安装。",
    upToDatePrefix = "已是最新版本",
    newVersionFound = "发现新版本",
    downloadingApk = "正在下载安装包",
    installApkNow = "立即安装新版 APK",
    unknownAppInstallHint = "请在系统设置中允许「安装未知应用」后重试",
    downloadUpdateBtn = "下载更新",
    downloadFailedHint = "APK 下载失败，可点击在浏览器中打开 Release",
    openReleaseBtn = "前往 GitHub Release 下载",
    checkingUpdateBtn = "正在检查...",
    checkUpdateBtn = "检查更新",
    openSourceCreditsTitle = "开源组件致谢",
    editAuthorDialogTitle = "配置作者与 GitHub 更新源",
    authorNameLabel = "作者昵称",
    authorBioLabel = "个人简介",
    githubSlugLabel = "GitHub 仓库 (owner/repo)",

    editMediaDialogTitleSong = "编辑歌曲信息与重命名",
    editMediaDialogTitleVideo = "编辑视频信息与重命名",
    fieldTitleLabel = "标题 / 名称",
    fieldArtistLabelSong = "歌手 / 艺术家",
    fieldArtistLabelVideo = "作者 / 备注",
    fieldAlbumLabel = "专辑名称",
    fieldFileNameLabel = "本地文件名（不含扩展名）",
    renamePhysicalToggleTitle = "同步重命名本地磁盘文件",
    renamePhysicalToggleDesc = "关闭时仅修改播放器内显示信息，开启后将同步修改手机存储文件名",
    deleteFileDialogTitle = "选择删除方式",
    deleteFolderDialogTitle = "删除整个文件夹",
    deleteOptionListTitle = "仅从列表中移除",
    deleteOptionListSongDesc = "仅在飞文列表隐藏该条目，保留手机存储中的原文件（可在设置中恢复）",
    deleteOptionListFolderDesc = "仅从飞文媒体库屏蔽整个文件夹，保留手机内的所有原始文件",
    deleteOptionDiskTitle = "永久删除本地文件",
    deleteOptionDiskFileDesc = "从手机存储中永久删除该文件及播放记录，此操作不可撤销",

    themeIpodName = "经典随身听",
    themeIpodSub = "纯黑精工极简 · 玫瑰红",
    themeAppleName = "液态玻璃",
    themeAppleSub = "高折射悬浮胶囊 · 极光模糊",
    themeGoogleName = "动态暖调",
    themeGoogleSub = "自适应暖色 · 波浪几何",
    themeFluentName = "云母高光",
    themeFluentSub = "磨砂云母 · 1px 细腻高光",
    themeSodaName = "电光霓虹",
    themeSodaSub = "纯黑高对比 · 电光青律动"
)

val EnAppStrings = AppStrings(
    lang = AppLanguage.EN,
    appName = "FeiWen",
    appTagline = "FeiWen · Minimalist Cinema & Audio",
    tabMusic = "Music",
    tabVideo = "Videos",
    tabPlaylist = "Playlists",
    welcomeTitle = "Welcome to FeiWen",
    welcomeDesc = "Storage access is required to scan your local lossless audio and HD videos.",
    grantPermissionBtn = "Grant Media Access",
    back = "Back",
    save = "Save",
    cancel = "Cancel",
    done = "Done",
    close = "Close",
    confirm = "Confirm",
    refresh = "Refresh",
    search = "Search",
    settings = "Settings",
    clear = "Clear",
    more = "More",
    delete = "Delete",

    libraryTitle = "Library",
    searchPlaceholder = "Search title / artist / album",
    tabSongs = "Tracks",
    tabAlbums = "Albums",
    tabArtists = "Artists",
    tabFolders = "Folders",
    scanning = "Scanning...",
    shufflePlay = "Shuffle",
    switchLayout = "Switch layout",
    sortLabelTitle = "Sort",
    emptyAudioHint = "No local audio found\nGrant permission or add a folder in Settings",
    emptyAlbumsHint = "No albums",
    playNext = "Play Next",
    toggleFavAdd = "Add to Favorites",
    toggleFavRemove = "Remove Favorite",
    addToPlaylistPrefix = "Add to ",
    goToPlaylistHint = "Create a playlist in Playlists tab",
    editRenameMenu = "Rename / Edit Info",
    deleteSongMenu = "Delete Track",
    deleteVideoMenu = "Delete Video",
    deleteFolderDesc = "Delete Folder",
    enqueuedNextToast = "Added to Up Next",
    addedToPlaylistToast = "Added to playlist",
    addedSafFolderToast = "Folder mounted and scanned",
    scanDirectoryBtn = "Scan Folder",
    scanDirectoryHint = "Pick any local directory (e.g. mv / Downloads) to deep-index media",
    scanningToast = "Scanning local audio & video…",
    scanCompletedToast = { a, v -> "Scan complete: $a songs · $v videos" },
    sectionCarMode = "Car Cockpit & Steering Controls",
    carUiModeTitle = "Automotive Cockpit UI",
    carUiModeAuto = "Auto (Car / Tablet)",
    carUiModeAlwaysCar = "Always Car Mode",
    carUiModeAlwaysPhone = "Phone Only",
    carSteerKeysTitle = "Channel Keys Track Switch",
    carSteerKeysDesc = "Map car steering-wheel Channel/Page keys to Prev/Next track",
    carDashTitle = "FeiWen · Car",
    carTabSongs = "Music",
    carTabVideo = "Video",
    carTabLyrics = "Lyrics",
    carUsbScanShort = "Scan USB",
    carNowPlayingPill = "Playing",
    carVolumeLabel = "Volume",
    clearedCachesToast = "Cleared online lyrics & cover cache",
    restoredHiddenToast = "Restored all hidden items and rescanned",
    metadataSavedToast = "Media info updated",
    metadataAndFileRenamedToast = "Updated info and renamed local file",
    removedFromListToast = "Removed from library list",
    deletedFromDiskToast = "Permanently deleted from device",

    sortTitle = "Title",
    sortPlayCount = "Plays",
    sortDateAdded = "Recent",
    sortDuration = "Duration",
    sortArtist = "Artist",
    sortFolder = "Folder",
    layoutClassic = "Classic",
    layoutCompact = "Compact",
    layoutGrid = "Grid",

    videoTitle = "Videos",
    videoTabAll = "All Videos",
    videoTabFolders = "Folders",
    emptyVideoHint = "No local videos\nSupports MP4 / MKV / MOV / WebM / AVI / RMVB",
    bgListenShort = "Audio",
    bgListenAudio = "Background Audio",
    localVideoFallback = "Local Video",
    fastForward2x = "2.0x Speed",
    aspectFit = "Aspect · Fit",
    aspectZoom = "Aspect · Fill",
    aspectFill = "Aspect · Stretch",
    aspectRatioLabel = "Aspect Ratio",
    tracksAndSubtitles = "Audio & Subtitles",
    audioTrackTitle = "Audio Track",
    defaultAudioTrack = "Default Audio",
    subtitleTrackTitle = "Subtitles",
    disableSubtitles = "Off",
    pipMode = "PiP",
    fullscreenEnter = "Full",
    fullscreenExit = "Exit",
    lockScreen = "Lock Screen",
    unlockScreen = "Unlock Screen",
    seekBack10s = "Back 10s",
    seekFwd10s = "Forward 10s",
    playOrPause = "Play or Pause",
    prevVideo = "Previous Video",
    nextVideo = "Next Video",
    swipeReleaseNext = "Release for next",
    swipeReleasePrev = "Release for previous",

    playQueue = "Queue",
    songInfoAndLyrics = "Track Info & Lyrics",
    timerAndEq = "Timer & EQ",
    switchToVideo = "Video View",
    vinylMode = "Vinyl",
    coverMode = "Artwork",
    lyricsBtn = "Lyrics",
    searchLyricsPlaceholder = "Search lyrics by title or artist",
    searchBtn = "Search",
    noLyricsCandidates = "Search to find synced lyrics",
    loadingLyrics = "Matching synced lyrics...",
    noLyricsYet = "No lyrics yet. Tap search above",
    offsetAhead = "-0.5s",
    offsetDelay = "+0.5s",
    offsetReset = "Reset",
    sleepTimerOff = "Off",
    eqTitle = "Equalizer Presets",
    islandPrev = "Previous",
    islandNext = "Next",
    islandQueue = "Queue",
    islandLyrics = "Lyrics",
    nowPlayingTag = "Playing",
    pausedTag = "Paused",
    mediaTypeAudio = "Audio",
    mediaTypeVideo = "Video",
    returnToVideoShort = "Video",

    playlistTitle = "Playlists",
    createPlaylist = "New Playlist",
    playlistNameHint = "e.g. Late Night / Commute",
    createBtn = "Create",
    statTotalTracks = "Library",
    statFavorites = "Favorites",
    statTotalPlays = "Total Plays",
    favPlaylistTitle = "Favorites",
    mostPlayedTitle = "Most Played TOP 30",
    recentPlayedTitle = "Recently Played",
    customPlaylistsSection = "Your Playlists",
    emptyPlaylistHint = "No tracks in this playlist",
    noCustomPlaylistsHint = "Tap + above to create your first playlist",
    removeFromPlaylist = "Remove from playlist",

    settingsTitle = "Settings",
    sectionLanguage = "Language · 语言 / 言語 / 언어",
    languageSubtitle = "Switch interface language immediately across all screens",
    sectionTheme = "Appearance Theme",
    currentBadge = "Active",
    sectionDisplayIsland = "Immersive Display & Playback",
    hideStatusBarTitle = "Hide Top Status Bar",
    hideStatusBarDesc = "Content extends to the top edge and around the cutout, with no status bar icons (swipe down to peek)",
    vinylDefaultTitle = "Default to Vinyl Turntable",
    vinylDefaultDesc = "Rotating vinyl disc with animated tonearm on Now Playing",
    topMicroLyricsTitle = "Micro Lyrics in Compact Pill",
    topMicroLyricsDesc = "Scroll live lyrics inside the top Dynamic Island",
    showMiniBarTitle = "Floating Mini Now-Playing Bar",
    showMiniBarDesc = "Always show current track or video title & quick controls above the bottom bar",
    globalIslandTitle = "System-Wide Floating Island",
    globalIslandGranted = "Overlay granted · Control playback over any app",
    globalIslandNeedPerm = "Tap to open Android overlay permission settings",
    sectionOnlineMeta = "Online Lyrics & Artwork (LRCLIB + iTunes)",
    autoLyricsTitle = "Auto-Fetch Synced Lyrics",
    autoLyricsDesc = "Fetch and cache lyrics from LRCLIB when no local .lrc exists",
    autoArtworkTitle = "Auto-Fetch HD Cover Art",
    autoArtworkDesc = "Fetch missing cover art via public iTunes / MusicBrainz search",
    backfillArtworkTitle = "Backfill missing covers",
    backfillArtworkDesc = "Scan local songs in bulk and cache online matches for tracks without covers",
    backfillArtworkBtn = "Start backfill",
    backfillArtworkRunning = "Backfilling…",
    showTranslationTitle = "Show Bilingual Lyrics",
    showTranslationDesc = "Display translated line below original lyric when available",
    sectionScanFilter = "Media Scan & Library Management",
    minAudioDurTitle = "Minimum Audio Duration Filter",
    filterNone = "None",
    addSafFolderTitle = "Add Deep Scan Folder (SAF)",
    restoreHiddenTitle = "Restore Hidden Tracks & Folders",
    restoreHiddenDesc = "Clear list-removal rules and run a full rescan",
    clearCacheTitle = "Clear Cached Online Lyrics & Covers",
    aboutEntryTitle = "About FeiWen & Updates",

    aboutTitle = "About FeiWen",
    heroSubtitle = "Media3 + FFmpeg All-Format Local Media Player",
    sectionAuthorRepo = "Author & Open Source",
    editInfoBtn = "Edit Info",
    githubRepoLabel = "GitHub Repository",
    openGithubDesc = "Open GitHub",
    sectionUpdate = "GitHub Releases Update",
    updateIdleDesc = "Check GitHub Releases for the latest APK build.",
    upToDatePrefix = "Up to date",
    newVersionFound = "Update available",
    downloadingApk = "Downloading APK",
    installApkNow = "Install Update Now",
    unknownAppInstallHint = "Please allow 'Install unknown apps' in System Settings",
    downloadUpdateBtn = "Download APK",
    downloadFailedHint = "Download failed. Open the Release page in browser instead",
    openReleaseBtn = "Open GitHub Release",
    checkingUpdateBtn = "Checking...",
    checkUpdateBtn = "Check for Updates",
    openSourceCreditsTitle = "Open Source Credits",
    editAuthorDialogTitle = "Author & GitHub Update Source",
    authorNameLabel = "Author Name",
    authorBioLabel = "Bio",
    githubSlugLabel = "GitHub Repo (owner/repo)",

    editMediaDialogTitleSong = "Edit Track & Rename",
    editMediaDialogTitleVideo = "Edit Video & Rename",
    fieldTitleLabel = "Title / Name",
    fieldArtistLabelSong = "Artist",
    fieldArtistLabelVideo = "Creator / Notes",
    fieldAlbumLabel = "Album",
    fieldFileNameLabel = "File Name (without extension)",
    renamePhysicalToggleTitle = "Also Rename Local Disk File",
    renamePhysicalToggleDesc = "When off, only edits metadata in FeiWen; when on, renames the file on storage",
    deleteFileDialogTitle = "Delete Options",
    deleteFolderDialogTitle = "Delete Entire Folder",
    deleteOptionListTitle = "Remove from List Only",
    deleteOptionListSongDesc = "Hide from FeiWen library while keeping the original file on your device",
    deleteOptionListFolderDesc = "Exclude this folder from FeiWen library without deleting any files on disk",
    deleteOptionDiskTitle = "Delete Local File Permanently",
    deleteOptionDiskFileDesc = "Permanently delete this file from device storage. This cannot be undone",

    themeIpodName = "Classic Pocket",
    themeIpodSub = "Pure black anodized craft · Rose Coral",
    themeAppleName = "Liquid Glass",
    themeAppleSub = "Refractive frosted glass · Aurora blur",
    themeGoogleName = "Dynamic Amber",
    themeGoogleSub = "Warm adaptive tone · Expressive waves",
    themeFluentName = "Mica Acrylic",
    themeFluentSub = "Mica surface · 1px specular edge",
    themeSodaName = "Electric Neon",
    themeSodaSub = "High contrast obsidian · Electric cyan"
)

val JaAppStrings = AppStrings(
    lang = AppLanguage.JA,
    appName = "FeiWen",
    appTagline = "FeiWen · ミニマルメディアプレーヤー",
    tabMusic = "音楽",
    tabVideo = "動画",
    tabPlaylist = "プレイリスト",
    welcomeTitle = "FeiWen へようこそ",
    welcomeDesc = "ローカルのロスレス音源や高画質動画をスキャンするため、メディア権限が必要です。",
    grantPermissionBtn = "メディアアクセスを許可",
    back = "戻る",
    save = "保存",
    cancel = "キャンセル",
    done = "完了",
    close = "閉じる",
    confirm = "確定",
    refresh = "再スキャン",
    search = "検索",
    settings = "設定",
    clear = "クリア",
    more = "その他",
    delete = "削除",

    libraryTitle = "ライブラリ",
    searchPlaceholder = "曲名・アーティスト・アルバム検索",
    tabSongs = "曲",
    tabAlbums = "アルバム",
    tabArtists = "アーティスト",
    tabFolders = "フォルダ",
    scanning = "スキャン中...",
    shufflePlay = "シャッフル",
    switchLayout = "表示切替",
    sortLabelTitle = "並び替え",
    emptyAudioHint = "ローカル音楽がありません\n設定から権限許可またはフォルダを追加してください",
    emptyAlbumsHint = "アルバムがありません",
    playNext = "次に再生",
    toggleFavAdd = "お気に入りに追加",
    toggleFavRemove = "お気に入り解除",
    addToPlaylistPrefix = "追加：",
    goToPlaylistHint = "「プレイリスト」タブで新規作成できます",
    editRenameMenu = "名前変更 / 情報編集",
    deleteSongMenu = "曲を削除",
    deleteVideoMenu = "動画を削除",
    deleteFolderDesc = "フォルダを削除",
    enqueuedNextToast = "次に再生に追加しました",
    addedToPlaylistToast = "プレイリストに追加しました",
    addedSafFolderToast = "フォルダをマウントしスキャンしました",
    scanDirectoryBtn = "フォルダをスキャン",
    scanDirectoryHint = "任意のローカルフォルダを選択して音声と動画を深層スキャン",
    scanningToast = "ローカルメディアをスキャン中…",
    scanCompletedToast = { a, v -> "スキャン完了：${a}曲 · ${v}本の動画" },
    sectionCarMode = "車載コックピットとステアリング操作",
    carUiModeTitle = "車載コックピット UI",
    carUiModeAuto = "車載/タブレット自動",
    carUiModeAlwaysCar = "常に車載モード",
    carUiModeAlwaysPhone = "スマホのみ",
    carSteerKeysTitle = "チャンネルキーで曲送り",
    carSteerKeysDesc = "車載ハンドルの CH/Page キーを前後の曲に割り当て",
    carDashTitle = "FeiWen · 車載",
    carTabSongs = "音楽",
    carTabVideo = "動画",
    carTabLyrics = "歌詞",
    carUsbScanShort = "USB検索",
    carNowPlayingPill = "再生中",
    carVolumeLabel = "音量",
    clearedCachesToast = "歌詞とカバーキャッシュを消去しました",
    restoredHiddenToast = "非表示項目をすべて復元しました",
    metadataSavedToast = "メディア情報を更新しました",
    metadataAndFileRenamedToast = "情報更新とファイル名変更が完了しました",
    removedFromListToast = "リストから削除しました",
    deletedFromDiskToast = "端末から完全に削除しました",

    sortTitle = "曲名",
    sortPlayCount = "再生回数",
    sortDateAdded = "追加日",
    sortDuration = "再生時間",
    sortArtist = "アーティスト",
    sortFolder = "フォルダ",
    layoutClassic = "リスト",
    layoutCompact = "コンパクト",
    layoutGrid = "グリッド",

    videoTitle = "動画",
    videoTabAll = "すべて",
    videoTabFolders = "フォルダ",
    emptyVideoHint = "ローカル動画がありません\nMP4 / MKV / MOV / WebM / AVI / RMVB 対応",
    bgListenShort = "音声のみ",
    bgListenAudio = "バックグラウンド再生",
    localVideoFallback = "ローカル動画",
    fastForward2x = "2.0x 早送り中",
    aspectFit = "画面 · フィット",
    aspectZoom = "画面 · 全体表示",
    aspectFill = "画面 · 引き伸ばし",
    aspectRatioLabel = "画面比率",
    tracksAndSubtitles = "音声と字幕",
    audioTrackTitle = "音声トラック",
    defaultAudioTrack = "デフォルト音声",
    subtitleTrackTitle = "字幕",
    disableSubtitles = "字幕オフ",
    pipMode = "PiP",
    fullscreenEnter = "全画面",
    fullscreenExit = "縦画面",
    lockScreen = "画面ロック",
    unlockScreen = "ロック解除",
    seekBack10s = "10秒戻す",
    seekFwd10s = "10秒送る",
    playOrPause = "再生/一時停止",
    prevVideo = "前の動画",
    nextVideo = "次の動画",
    swipeReleaseNext = "離して次の動画へ",
    swipeReleasePrev = "離して前の動画へ",

    playQueue = "再生キュー",
    songInfoAndLyrics = "楽曲情報とオンライン歌詞",
    timerAndEq = "タイマーとEQ",
    switchToVideo = "動画に戻る",
    vinylMode = "レコード",
    coverMode = "ジャケット",
    lyricsBtn = "歌詞",
    searchLyricsPlaceholder = "曲名やアーティスト名で検索",
    searchBtn = "検索",
    noLyricsCandidates = "検索して同期歌詞を取得",
    loadingLyrics = "オンライン歌詞を検索中...",
    noLyricsYet = "歌詞がありません。上から検索してください",
    offsetAhead = "-0.5秒",
    offsetDelay = "+0.5秒",
    offsetReset = "リセット",
    sleepTimerOff = "オフ",
    eqTitle = "イコライザー",
    islandPrev = "前へ",
    islandNext = "次へ",
    islandQueue = "キュー",
    islandLyrics = "歌詞",
    nowPlayingTag = "再生中",
    pausedTag = "一時停止",
    mediaTypeAudio = "音楽",
    mediaTypeVideo = "動画",
    returnToVideoShort = "映像",

    playlistTitle = "プレイリスト",
    createPlaylist = "新規作成",
    playlistNameHint = "例：深夜ドライブ / 通勤用",
    createBtn = "作成",
    statTotalTracks = "総メディア数",
    statFavorites = "お気に入り",
    statTotalPlays = "累計再生",
    favPlaylistTitle = "お気に入り",
    mostPlayedTitle = "よく再生する曲 TOP 30",
    recentPlayedTitle = "最近再生した項目",
    customPlaylistsSection = "マイプレイリスト",
    emptyPlaylistHint = "曲がありません",
    noCustomPlaylistsHint = "右上の + からプレイリストを作成できます",
    removeFromPlaylist = "リストから外す",

    settingsTitle = "設定",
    sectionLanguage = "表示言語 · Language / 言語 / 언어",
    languageSubtitle = "アプリ全体の言語を即時切り替え（中/英/日/韓対応）",
    sectionTheme = "テーマスタイル",
    currentBadge = "使用中",
    sectionDisplayIsland = "全画面表示と再生設定",
    hideStatusBarTitle = "上部ステータスバーを非表示",
    hideStatusBarDesc = "画面を上端・パンチホール領域まで広げ、ステータスバーアイコンを非表示にします（上端スワイプで表示）",
    vinylDefaultTitle = "再生画面をデフォルトでレコード表示",
    vinylDefaultDesc = "回転するレコードとトーンアームを表示します",
    topMicroLyricsTitle = "コンパクトピルに1行歌詞を表示",
    topMicroLyricsDesc = "最小化時も上部アイランドに現在の歌詞をスクロール表示",
    showMiniBarTitle = "下部ミニ再生バーを表示",
    showMiniBarDesc = "最小化時やホーム画面で再生中の曲・動画名を常に見やすく表示",
    globalIslandTitle = "アプリ外フローティングアイランド",
    globalIslandGranted = "オーバーレイ許可済み · 他アプリ上でも操作可能",
    globalIslandNeedPerm = "タップしてオーバーレイ権限設定を開く",
    sectionOnlineMeta = "オンライン歌詞とジャケット補完",
    autoLyricsTitle = "同期歌詞を自動取得",
    autoLyricsDesc = "ローカルに .lrc がない場合 LRCLIB から取得",
    autoArtworkTitle = "高画質ジャケットを自動取得",
    autoArtworkDesc = "カバー画像がない曲に iTunes / MusicBrainz 公開検索から補完",
    backfillArtworkTitle = "不足しているカバーを一括補完",
    backfillArtworkDesc = "ローカル曲を一括スキャンし、カバーがない曲にオンライン画像をキャッシュ",
    backfillArtworkBtn = "補完を開始",
    backfillArtworkRunning = "補完中…",
    showTranslationTitle = "対訳歌詞を表示",
    showTranslationDesc = "翻訳トラックがある場合に自動表示",
    sectionScanFilter = "スキャンとライブラリ管理",
    minAudioDurTitle = "最小音声時間フィルター（通知音除外）",
    filterNone = "なし",
    addSafFolderTitle = "詳細スキャンフォルダを追加 (SAF)",
    restoreHiddenTitle = "非表示にした曲・フォルダを復元",
    restoreHiddenDesc = "除外リストを解除し再スキャンを実行します",
    clearCacheTitle = "オンライン歌詞・画像キャッシュを消去",
    aboutEntryTitle = "FeiWen について・オンライン更新",

    aboutTitle = "FeiWen について",
    heroSubtitle = "Media3 + FFmpeg 全フォーマット対応ローカルプレーヤー",
    sectionAuthorRepo = "作者とリポジトリ",
    editInfoBtn = "編集",
    githubRepoLabel = "GitHub リポジトリ",
    openGithubDesc = "GitHub を開く",
    sectionUpdate = "GitHub Releases 更新チェック",
    updateIdleDesc = "下のボタンから最新リリースの確認とダウンロードができます。",
    upToDatePrefix = "最新バージョンです",
    newVersionFound = "新しいバージョン",
    downloadingApk = "ダウンロード中",
    installApkNow = "今すぐインストール",
    unknownAppInstallHint = "システム設定で「不明なアプリのインストール」を許可してください",
    downloadUpdateBtn = "アップデートを保存",
    downloadFailedHint = "ダウンロードに失敗しました。ブラウザから開いてください",
    openReleaseBtn = "GitHub Release を開く",
    checkingUpdateBtn = "確認中...",
    checkUpdateBtn = "アップデートを確認",
    openSourceCreditsTitle = "オープンソース謝辞",
    editAuthorDialogTitle = "作者と GitHub 更新元の設定",
    authorNameLabel = "作者名",
    authorBioLabel = "自己紹介",
    githubSlugLabel = "GitHub リポジトリ (owner/repo)",

    editMediaDialogTitleSong = "楽曲情報の編集・名前変更",
    editMediaDialogTitleVideo = "動画情報の編集・名前変更",
    fieldTitleLabel = "タイトル",
    fieldArtistLabelSong = "アーティスト",
    fieldArtistLabelVideo = "作成者 / メモ",
    fieldAlbumLabel = "アルバム",
    fieldFileNameLabel = "ファイル名（拡張子なし）",
    renamePhysicalToggleTitle = "端末内の実ファイル名も変更する",
    renamePhysicalToggleDesc = "オフ時はアプリ内の表示のみ更新、オン時はストレージのファイル名も変更",
    deleteFileDialogTitle = "削除方法を選択",
    deleteFolderDialogTitle = "フォルダ全体を削除",
    deleteOptionListTitle = "リストから非表示にするだけ",
    deleteOptionListSongDesc = "アプリの一覧から除外し、端末の元ファイルはそのまま残します",
    deleteOptionListFolderDesc = "このフォルダをスキャン対象から除外し、端末のファイルは削除しません",
    deleteOptionDiskTitle = "端末からファイルを完全削除",
    deleteOptionDiskFileDesc = "端末ストレージからファイルを完全に削除します。元に戻せません",

    themeIpodName = "クラシック極簡",
    themeIpodSub = "純黒クラシック · ローズコーラル",
    themeAppleName = "リキッドグラス",
    themeAppleSub = "高屈折ガラスカプセル · オーロラ",
    themeGoogleName = "ダイナミックアンバー",
    themeGoogleSub = "暖色アダプティブ · ウェーブ波形",
    themeFluentName = "マイカ・アクリル",
    themeFluentSub = "Mica 質感 · 1px ハイライト",
    themeSodaName = "エレクトリックネオン",
    themeSodaSub = "高コントラスト黒 · シアングロー"
)

val KoAppStrings = AppStrings(
    lang = AppLanguage.KO,
    appName = "FeiWen",
    appTagline = "FeiWen · 미니멀 시네마 & 오디오",
    tabMusic = "음악",
    tabVideo = "비디오",
    tabPlaylist = "재생목록",
    welcomeTitle = "FeiWen에 오신 것을 환영합니다",
    welcomeDesc = "기기의 무손실 음악과 고화질 동영상을 스캔하려면 미디어 접근 권한이 필요합니다.",
    grantPermissionBtn = "미디어 접근 허용",
    back = "뒤로",
    save = "저장",
    cancel = "취소",
    done = "완료",
    close = "닫기",
    confirm = "확인",
    refresh = "새로고침",
    search = "검색",
    settings = "설정",
    clear = "지우기",
    more = "더보기",
    delete = "삭제",

    libraryTitle = "라이브러리",
    searchPlaceholder = "곡명 / 아티스트 / 앨범 검색",
    tabSongs = "곡",
    tabAlbums = "앨범",
    tabArtists = "아티스트",
    tabFolders = "폴더",
    scanning = "스캔 중...",
    shufflePlay = "셔플",
    switchLayout = "보기 전환",
    sortLabelTitle = "정렬",
    emptyAudioHint = "로컬 음악이 없습니다\n설정에서 권한을 허용하거나 폴더를 추가하세요",
    emptyAlbumsHint = "앨범 없음",
    playNext = "다음 곡 재생",
    toggleFavAdd = "즐겨찾기 추가",
    toggleFavRemove = "즐겨찾기 해제",
    addToPlaylistPrefix = "추가: ",
    goToPlaylistHint = "재생목록 탭에서 새 목록을 만드세요",
    editRenameMenu = "이름 변경 / 정보 편집",
    deleteSongMenu = "곡 삭제",
    deleteVideoMenu = "비디오 삭제",
    deleteFolderDesc = "폴더 삭제",
    enqueuedNextToast = "다음 재생 대기열에 추가됨",
    addedToPlaylistToast = "재생목록에 추가됨",
    addedSafFolderToast = "폴더 연결 및 스캔 완료",
    scanDirectoryBtn = "폴더 지정 스캔",
    scanDirectoryHint = "로컬 디렉터리를 선택하여 음악 및 동영상을 정밀 스캔합니다",
    scanningToast = "로컬 미디어를 스캔하는 중…",
    scanCompletedToast = { a, v -> "스캔 완료: 음악 ${a}곡 · 동영상 ${v}개" },
    sectionCarMode = "차량 콕핏 및 핸들 리모컨",
    carUiModeTitle = "차량용 콕핏 UI",
    carUiModeAuto = "차량/태블릿 자동",
    carUiModeAlwaysCar = "항상 차량 모드",
    carUiModeAlwaysPhone = "모바일 전용",
    carSteerKeysTitle = "채널 키로 트랙 이동",
    carSteerKeysDesc = "차량 핸들의 CH/Page 키를 이전/다음 곡으로 매핑",
    carDashTitle = "FeiWen · 차량",
    carTabSongs = "음악",
    carTabVideo = "동영상",
    carTabLyrics = "가사",
    carUsbScanShort = "USB 스캔",
    carNowPlayingPill = "재생 중",
    carVolumeLabel = "음량",
    clearedCachesToast = "온라인 가사 및 커버 캐시 삭제됨",
    restoredHiddenToast = "숨긴 항목을 모두 복원했습니다",
    metadataSavedToast = "미디어 정보가 업데이트됨",
    metadataAndFileRenamedToast = "정보 수정 및 로컬 파일 이름 변경 완료",
    removedFromListToast = "목록에서 제거됨",
    deletedFromDiskToast = "기기 저장소에서 영구 삭제됨",

    sortTitle = "제목",
    sortPlayCount = "재생 횟수",
    sortDateAdded = "최근 추가",
    sortDuration = "길이",
    sortArtist = "아티스트",
    sortFolder = "폴더",
    layoutClassic = "기본 목록",
    layoutCompact = "컴팩트",
    layoutGrid = "그리드",

    videoTitle = "비디오",
    videoTabAll = "전체 비디오",
    videoTabFolders = "폴더",
    emptyVideoHint = "로컬 비디오가 없습니다\nMP4 / MKV / MOV / WebM / AVI / RMVB 지원",
    bgListenShort = "백그라운드",
    bgListenAudio = "오디오만 듣기",
    localVideoFallback = "로컬 비디오",
    fastForward2x = "2.0x 배속 재생",
    aspectFit = "화면 · 맞춤",
    aspectZoom = "화면 · 채우기",
    aspectFill = "화면 · 늘리기",
    aspectRatioLabel = "화면 비율",
    tracksAndSubtitles = "오디오 및 자막",
    audioTrackTitle = "오디오 트랙",
    defaultAudioTrack = "기본 오디오",
    subtitleTrackTitle = "자막",
    disableSubtitles = "자막 끄기",
    pipMode = "PiP",
    fullscreenEnter = "전체화면",
    fullscreenExit = "세로모드",
    lockScreen = "화면 잠금",
    unlockScreen = "잠금 해제",
    seekBack10s = "10초 뒤로",
    seekFwd10s = "10초 앞으로",
    playOrPause = "재생/일시정지",
    prevVideo = "이전 비디오",
    nextVideo = "다음 비디오",
    swipeReleaseNext = "놓으면 다음 비디오",
    swipeReleasePrev = "놓으면 이전 비디오",

    playQueue = "재생 대기열",
    songInfoAndLyrics = "곡 정보 및 온라인 가사",
    timerAndEq = "타이머 및 EQ",
    switchToVideo = "비디오 보기",
    vinylMode = "바이닐",
    coverMode = "앨범 커버",
    lyricsBtn = "가사",
    searchLyricsPlaceholder = "곡명 또는 아티스트로 가사 검색",
    searchBtn = "검색",
    noLyricsCandidates = "검색하여 싱크 가사 찾기",
    loadingLyrics = "온라인 가사 매칭 중...",
    noLyricsYet = "가사가 없습니다. 위에서 검색하세요",
    offsetAhead = "-0.5초",
    offsetDelay = "+0.5초",
    offsetReset = "초기화",
    sleepTimerOff = "끄기",
    eqTitle = "이퀄라이저 프리셋",
    islandPrev = "이전 곡",
    islandNext = "다음 곡",
    islandQueue = "대기열",
    islandLyrics = "가사",
    nowPlayingTag = "재생 중",
    pausedTag = "일시정지",
    mediaTypeAudio = "음악",
    mediaTypeVideo = "비디오",
    returnToVideoShort = "화면",

    playlistTitle = "재생목록",
    createPlaylist = "새 재생목록",
    playlistNameHint = "예: 밤 산책 / 출퇴근",
    createBtn = "만들기",
    statTotalTracks = "전체 미디어",
    statFavorites = "즐겨찾기",
    statTotalPlays = "누적 재생",
    favPlaylistTitle = "좋아하는 음악",
    mostPlayedTitle = "자주 들은 곡 TOP 30",
    recentPlayedTitle = "최근 재생",
    customPlaylistsSection = "내 재생목록",
    emptyPlaylistHint = "이 목록에 곡이 없습니다",
    noCustomPlaylistsHint = "오른쪽 위 + 를 눌러 첫 재생목록을 만들어보세요",
    removeFromPlaylist = "목록에서 제거",

    settingsTitle = "설정",
    sectionLanguage = "언어 · Language / 言語 / 언어",
    languageSubtitle = "앱 전체 UI 언어를 즉시 전환 (중/영/일/한 지원)",
    sectionTheme = "테마 스타일",
    currentBadge = "적용 중",
    sectionDisplayIsland = "몰입 화면 및 재생 설정",
    hideStatusBarTitle = "상단 상태바 숨기기",
    hideStatusBarDesc = "화면 상단과 펀치홀 영역까지 콘텐츠를 확장하고 상태 표시줄 아이콘을 숨깁니다 (위에서 아래로 쓸어 확인)",
    vinylDefaultTitle = "바이닐 턴테이블 기본 사용",
    vinylDefaultDesc = "재생 화면에서 회전하는 LP판과 톤암 애니메이션 표시",
    topMicroLyricsTitle = "상단 캡슐에 한 줄 가사 표시",
    topMicroLyricsDesc = "축소 상태에서도 상단 다이나믹 아일랜드에 실시간 가사 표시",
    showMiniBarTitle = "하단 플로팅 재생 바 표시",
    showMiniBarDesc = "최소화하거나 홈으로 돌아올 때 재생 중인 음악/비디오 제목과 컨트롤 표시",
    globalIslandTitle = "앱 외부 플로팅 아일랜드",
    globalIslandGranted = "오버레이 허용됨 · 다른 앱 위에서도 제어 가능",
    globalIslandNeedPerm = "눌러서 시스템 오버레이 권한 설정 열기",
    sectionOnlineMeta = "온라인 가사 및 앨범 아트 보완",
    autoLyricsTitle = "싱크 가사 자동 검색",
    autoLyricsDesc = "로컬 .lrc 파일이 없을 때 LRCLIB에서 자동 불러오기",
    autoArtworkTitle = "고화질 커버 아트 자동 보완",
    autoArtworkDesc = "커버가 없는 곡에 iTunes / MusicBrainz 공개 검색 이미지 적용",
    backfillArtworkTitle = "누락된 커버 일괄 보완",
    backfillArtworkDesc = "로컬 곡을 일괄 스캔해 커버가 없는 곡에 온라인 이미지를 캐시",
    backfillArtworkBtn = "보완 시작",
    backfillArtworkRunning = "보완 중…",
    showTranslationTitle = "번역 가사 함께 보기",
    showTranslationDesc = "번역 데이터가 있을 때 원문 아래에 표시",
    sectionScanFilter = "미디어 스캔 및 목록 관리",
    minAudioDurTitle = "최소 오디오 길이 필터 (알림음 제외)",
    filterNone = "제한 없음",
    addSafFolderTitle = "정밀 스캔 폴더 추가 (SAF)",
    restoreHiddenTitle = "숨긴 곡 및 폴더 모두 복원",
    restoreHiddenDesc = "목록 제외 설정을 초기화하고 전체 다시 스캔",
    clearCacheTitle = "온라인 가사 및 커버 캐시 비우기",
    aboutEntryTitle = "FeiWen 정보 및 온라인 업데이트",

    aboutTitle = "FeiWen 정보",
    heroSubtitle = "Media3 + FFmpeg 올포맷 로컬 미디어 플레이어",
    sectionAuthorRepo = "제작자 및 오픈소스",
    editInfoBtn = "정보 수정",
    githubRepoLabel = "GitHub 저장소",
    openGithubDesc = "GitHub 열기",
    sectionUpdate = "GitHub Releases 업데이트",
    updateIdleDesc = "아래 버튼을 눌러 최신 버전 확인 및 설치를 진행하세요.",
    upToDatePrefix = "최신 버전입니다",
    newVersionFound = "새 버전 발견",
    downloadingApk = "APK 다운로드 중",
    installApkNow = "지금 업데이트 설치",
    unknownAppInstallHint = "시스템 설정에서 '출처를 알 수 없는 앱 설치'를 허용해 주세요",
    downloadUpdateBtn = "업데이트 다운로드",
    downloadFailedHint = "다운로드 실패. 브라우저에서 릴리스 페이지를 열어보세요",
    openReleaseBtn = "GitHub Release 열기",
    checkingUpdateBtn = "확인 중...",
    checkUpdateBtn = "업데이트 확인",
    openSourceCreditsTitle = "오픈소스 라이선스",
    editAuthorDialogTitle = "제작자 및 GitHub 저장소 설정",
    authorNameLabel = "제작자 닉네임",
    authorBioLabel = "소개",
    githubSlugLabel = "GitHub 저장소 (owner/repo)",

    editMediaDialogTitleSong = "곡 정보 편집 및 이름 변경",
    editMediaDialogTitleVideo = "비디오 정보 편집 및 이름 변경",
    fieldTitleLabel = "제목",
    fieldArtistLabelSong = "아티스트",
    fieldArtistLabelVideo = "제작자 / 메모",
    fieldAlbumLabel = "앨범",
    fieldFileNameLabel = "로컬 파일 이름 (확장자 제외)",
    renamePhysicalToggleTitle = "기기의 실제 파일 이름도 변경",
    renamePhysicalToggleDesc = "끄면 플레이어 내부 정보만 수정되며, 켜면 저장소의 실제 파일명도 바뀝니다",
    deleteFileDialogTitle = "삭제 방식 선택",
    deleteFolderDialogTitle = "폴더 전체 삭제",
    deleteOptionListTitle = "목록에서만 제거",
    deleteOptionListSongDesc = "FeiWen 목록에서만 숨기고 기기 저장소의 원본 파일은 유지합니다",
    deleteOptionListFolderDesc = "이 폴더를 라이브러리에서만 제외하며 디스크 파일은 지우지 않습니다",
    deleteOptionDiskTitle = "로컬 파일 영구 삭제",
    deleteOptionDiskFileDesc = "기기 저장소에서 이 파일을 영구 삭제합니다. 복구할 수 없습니다",

    themeIpodName = "클래식 미니멀",
    themeIpodSub = "퓨어 블랙 클래식 · 로즈 코랄",
    themeAppleName = "리퀴드 글래스",
    themeAppleSub = "고굴절 유리 캡슐 · 오로라 블러",
    themeGoogleName = "다이나믹 앰버",
    themeGoogleSub = "웜 어댑티브 컬러 · 웨이브",
    themeFluentName = "마이카 아크릴",
    themeFluentSub = "Mica 질감 · 1px 하이라이트",
    themeSodaName = "일렉트릭 네온",
    themeSodaSub = "고대비 블랙 · 일렉트릭 시안"
)

fun resolveAppStrings(language: AppLanguage, locale: Locale = Locale.getDefault()): AppStrings {
    val resolved = when (language) {
        AppLanguage.ZH -> ZhAppStrings
        AppLanguage.EN -> EnAppStrings
        AppLanguage.JA -> JaAppStrings
        AppLanguage.KO -> KoAppStrings
        AppLanguage.SYSTEM -> when (locale.language.lowercase()) {
            "zh" -> ZhAppStrings
            "ja" -> JaAppStrings
            "ko" -> KoAppStrings
            else -> EnAppStrings
        }
    }
    // 同步全局语言，供事件回调/非组合代码里的 t() 取到同一语言
    UiLanguage.current = resolved.lang
    return resolved
}

val LocalAppStrings = staticCompositionLocalOf { ZhAppStrings }

/** 当前界面语言（由 resolveAppStrings 在解析语言时同步写入，供非组合代码取文案）。 */
object UiLanguage {
    @Volatile
    var current: AppLanguage = AppLanguage.ZH
}

/** 按指定语言取补充文案：键为中文原文，缺失时回退中文。 */
fun uiText(lang: AppLanguage, zh: String, vararg args: Any?): String {
    val table = when (lang) {
        AppLanguage.EN -> EN_UI
        AppLanguage.JA -> JA_UI
        AppLanguage.KO -> KO_UI
        else -> null
    }
    val text = table?.get(zh) ?: zh
    if (args.isEmpty()) return text
    return runCatching { String.format(text, *args) }.getOrDefault(text)
}

/** 取当前语言的补充文案，可在任意位置（含事件回调、非组合函数）调用。 */
fun t(zh: String, vararg args: Any?): String = uiText(UiLanguage.current, zh, *args)

/** 曲库里的哨兵值（未知艺术家/未知专辑等）按当前语言显示，其它值原样返回。 */
fun String.localizedTag(): String = when (this) {
    "未知曲目", "未知艺术家", "未知专辑", "本地视频", "内部存储", "自定义目录", "自定义音源" -> t(this)
    else -> this
}
