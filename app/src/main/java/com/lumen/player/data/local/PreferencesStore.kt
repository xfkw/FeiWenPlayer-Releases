package com.lumen.player.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lumen.player.domain.model.AppThemeStyle
import com.lumen.player.domain.model.LibraryLayoutMode
import com.lumen.player.domain.model.LibrarySortBy
import com.lumen.player.domain.model.RepeatMode
import com.lumen.player.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "lumen_settings")

enum class CarUiMode {
    AUTO,
    ALWAYS_CAR,
    ALWAYS_PHONE
}

enum class CarCockpitStyle(val labelZh: String) {
    SU7_TESLA_SPLIT("流光双栏"),
    PORSCHE_OBSIDIAN("黑曜石夜驾")
}

enum class TrackSwitchAnimationStyle {
    DIRECTIONAL_SLIDE,
    COVER_FLOW_3D
}

enum class VinylRhythmStyle(val labelZh: String, val labelEn: String) {
    PULSE_AURA("霓虹脉冲光环", "Pulse Aura"),
    RADIAL_BARS("360° 放射频谱柱", "Radial Bars"),
    LIQUID_RIBBON("流体声波丝带", "Liquid Ribbon"),
    BEAT_STARDUST("星尘脉冲粒子环", "Beat Stardust")
}

enum class CarColorPalette(
    val labelZh: String,
    val primaryHex: Long,
    val secondaryHex: Long
) {
    ALBUM_ADAPTIVE("跟随封面极光", 0xFF68B0FF, 0xFFA584FF),
    OCEAN_ICE("冰川极光蓝", 0xFF5BA8FF, 0xFF9D7EFF),
    OBSIDIAN_AMBER("黑曜石琥珀金", 0xFFF5B041, 0xFFD35400),
    AURORA_EMERALD("森境翡翠青", 0xFF38D9A9, 0xFF4DABF7),
    CRIMSON_PULSE("赛道赤焰红", 0xFFFF5E7E, 0xFFC056FF),
    MONO_SILVER("纯境液态银", 0xFFE2E8F0, 0xFF94A3B8)
}

data class UserPreferences(
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeStyle: AppThemeStyle = AppThemeStyle.IPOD_MINIMAL,
    val carUiMode: CarUiMode = CarUiMode.AUTO,
    val carCockpitStyle: CarCockpitStyle = CarCockpitStyle.SU7_TESLA_SPLIT,
    val carColorPalette: CarColorPalette = CarColorPalette.ALBUM_ADAPTIVE,
    val trackSwitchAnim: TrackSwitchAnimationStyle = TrackSwitchAnimationStyle.DIRECTIONAL_SLIDE,
    val carSteerChannelKeys: Boolean = false,
    val hideStatusBar: Boolean = true,
    val showMiniPlayerBar: Boolean = true,
    val libraryLayoutMode: LibraryLayoutMode = LibraryLayoutMode.CLASSIC,
    val librarySortBy: LibrarySortBy = LibrarySortBy.TITLE,
    val librarySortAsc: Boolean = true,
    val useVinylMode: Boolean = false,
    val minAudioDurationSec: Int = 30,
    val excludedFolders: Set<String> = emptySet(),
    val hiddenMediaIds: Set<String> = emptySet(),
    val safTreeUris: Set<String> = emptySet(),
    val enableTopMicroLyrics: Boolean = false,
    val enableGlobalIsland: Boolean = false,
    val autoFetchOnlineLyrics: Boolean = true,
    val autoFetchOnlineArtwork: Boolean = true,
    val showLyricsTranslation: Boolean = true,
    val lyricsFontScale: Float = 1.0f,
    val githubRepoSlug: String = "xfkw/FeiWenPlayer-Releases",
    val customUpdateUrl: String = "https://v.exdnd.com/feiwen/version.json",
    val pluginManifestUrl: String = "https://v.exdnd.com/feiwen/plugins.json",
    val skippedUpdateVersion: String = "",
    val videoListView: Boolean = false,
    val lastRootTab: String = "MUSIC",
    val lastMediaId: String = "",
    val lastMediaIsVideo: Boolean = false,
    val lastQueueIds: List<String> = emptyList(),
    val lastPositionMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val shuffleEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val equalizerPresetIndex: Int = 0,
    val enablePlayerEffects: Boolean = true,
    val vinylRhythmStyle: VinylRhythmStyle = VinylRhythmStyle.PULSE_AURA,
    val enableMilestoneWhispers: Boolean = true,
    val enableLoveEasterEgg: Boolean = true,
    val enableHapticFeedback: Boolean = true,
    val announcedMilestones: Set<String> = emptySet(),
    val authorName: String = "叮咚哥",
    val authorBio: String = "独立开发者 · 专注极简高颜值本地音视频体验"
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val CAR_UI_MODE = stringPreferencesKey("car_ui_mode")
        val CAR_COCKPIT_STYLE = stringPreferencesKey("car_cockpit_style")
        val CAR_COLOR_PALETTE = stringPreferencesKey("car_color_palette")
        val TRACK_SWITCH_ANIM = stringPreferencesKey("track_switch_anim")
        val CAR_STEER_CHANNEL_KEYS = booleanPreferencesKey("car_steer_channel_keys")
        val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        val SHOW_MINI_PLAYER_BAR = booleanPreferencesKey("show_mini_player_bar")
        val LIBRARY_LAYOUT = stringPreferencesKey("library_layout")
        val LIBRARY_SORT_BY = stringPreferencesKey("library_sort_by")
        val LIBRARY_SORT_ASC = booleanPreferencesKey("library_sort_asc")
        val USE_VINYL_MODE = booleanPreferencesKey("use_vinyl_mode")
        val MIN_AUDIO_DURATION_SEC = intPreferencesKey("min_audio_duration_sec")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val HIDDEN_MEDIA_IDS = stringSetPreferencesKey("hidden_media_ids")
        val SAF_TREE_URIS = stringSetPreferencesKey("saf_tree_uris")
        val TOP_MICRO_LYRICS = booleanPreferencesKey("top_micro_lyrics")
        val GLOBAL_ISLAND = booleanPreferencesKey("global_island")
        val AUTO_ONLINE_LYRICS = booleanPreferencesKey("auto_online_lyrics")
        val AUTO_ONLINE_ARTWORK = booleanPreferencesKey("auto_online_artwork")
        val SHOW_TRANSLATION = booleanPreferencesKey("show_translation")
        val LYRICS_FONT_SCALE = floatPreferencesKey("lyrics_font_scale")
        val SKIPPED_UPDATE_VERSION = stringPreferencesKey("skipped_update_version")
        val CUSTOM_UPDATE_URL = stringPreferencesKey("custom_update_url")
        val PLUGIN_MANIFEST_URL = stringPreferencesKey("plugin_manifest_url")
        val VIDEO_LIST_VIEW = booleanPreferencesKey("video_list_view")
        val LAST_ROOT_TAB = stringPreferencesKey("last_root_tab")
        val LAST_MEDIA_ID = stringPreferencesKey("last_media_id")
        val LAST_MEDIA_IS_VIDEO = booleanPreferencesKey("last_media_is_video")
        val LAST_QUEUE_IDS = stringPreferencesKey("last_queue_ids")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val EQUALIZER_PRESET = intPreferencesKey("equalizer_preset")
        val ENABLE_PLAYER_EFFECTS = booleanPreferencesKey("enable_player_effects")
        val VINYL_RHYTHM_STYLE = stringPreferencesKey("vinyl_rhythm_style")
        val ENABLE_MILESTONE_WHISPERS = booleanPreferencesKey("enable_milestone_whispers")
        val ENABLE_LOVE_EASTER_EGG = booleanPreferencesKey("enable_love_easter_egg")
        val ENABLE_HAPTIC_FEEDBACK = booleanPreferencesKey("enable_haptic_feedback")
        val ANNOUNCED_MILESTONES = stringSetPreferencesKey("announced_milestones")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val language = AppLanguage.entries.firstOrNull { it.name == prefs[Keys.APP_LANGUAGE] }
            ?: AppLanguage.SYSTEM
        val theme = AppThemeStyle.entries.firstOrNull { it.name == prefs[Keys.THEME_STYLE] }
            ?: AppThemeStyle.IPOD_MINIMAL
        val layout = LibraryLayoutMode.entries.firstOrNull { it.name == prefs[Keys.LIBRARY_LAYOUT] }
            ?: LibraryLayoutMode.CLASSIC
        val sortBy = LibrarySortBy.entries.firstOrNull { it.name == prefs[Keys.LIBRARY_SORT_BY] }
            ?: LibrarySortBy.TITLE
        val carMode = CarUiMode.entries.firstOrNull { it.name == prefs[Keys.CAR_UI_MODE] }
            ?: CarUiMode.AUTO
        val cockpitStyle = CarCockpitStyle.entries.firstOrNull { it.name == prefs[Keys.CAR_COCKPIT_STYLE] }
            ?: CarCockpitStyle.SU7_TESLA_SPLIT
        val carPalette = CarColorPalette.entries.firstOrNull { it.name == prefs[Keys.CAR_COLOR_PALETTE] }
            ?: CarColorPalette.ALBUM_ADAPTIVE
        val trackSwitchAnim = TrackSwitchAnimationStyle.entries.firstOrNull { it.name == prefs[Keys.TRACK_SWITCH_ANIM] }
            ?: TrackSwitchAnimationStyle.DIRECTIONAL_SLIDE
        val vinylRhythmStyle = VinylRhythmStyle.entries.firstOrNull { it.name == prefs[Keys.VINYL_RHYTHM_STYLE] }
            ?: VinylRhythmStyle.PULSE_AURA
        val repeatMode = RepeatMode.entries.firstOrNull { it.name == prefs[Keys.REPEAT_MODE] }
            ?: RepeatMode.ALL
        val queueIdsRaw = prefs[Keys.LAST_QUEUE_IDS].orEmpty()
        val queueIds = if (queueIdsRaw.isBlank()) emptyList() else queueIdsRaw.split('\n').filter { it.isNotBlank() }

        UserPreferences(
            appLanguage = language,
            themeStyle = theme,
            carUiMode = carMode,
            carCockpitStyle = cockpitStyle,
            carColorPalette = carPalette,
            trackSwitchAnim = trackSwitchAnim,
            carSteerChannelKeys = prefs[Keys.CAR_STEER_CHANNEL_KEYS] ?: false,
            hideStatusBar = prefs[Keys.HIDE_STATUS_BAR] ?: true,
            showMiniPlayerBar = prefs[Keys.SHOW_MINI_PLAYER_BAR] ?: true,
            libraryLayoutMode = layout,
            librarySortBy = sortBy,
            librarySortAsc = prefs[Keys.LIBRARY_SORT_ASC] ?: true,
            useVinylMode = prefs[Keys.USE_VINYL_MODE] ?: false,
            minAudioDurationSec = prefs[Keys.MIN_AUDIO_DURATION_SEC] ?: 30,
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            hiddenMediaIds = prefs[Keys.HIDDEN_MEDIA_IDS] ?: emptySet(),
            safTreeUris = prefs[Keys.SAF_TREE_URIS] ?: emptySet(),
            enableTopMicroLyrics = prefs[Keys.TOP_MICRO_LYRICS] ?: false,
            enableGlobalIsland = prefs[Keys.GLOBAL_ISLAND] ?: false,
            autoFetchOnlineLyrics = prefs[Keys.AUTO_ONLINE_LYRICS] ?: true,
            autoFetchOnlineArtwork = prefs[Keys.AUTO_ONLINE_ARTWORK] ?: true,
            showLyricsTranslation = prefs[Keys.SHOW_TRANSLATION] ?: true,
            lyricsFontScale = prefs[Keys.LYRICS_FONT_SCALE] ?: 1.0f,
            githubRepoSlug = "xfkw/FeiWenPlayer-Releases",
            customUpdateUrl = prefs[Keys.CUSTOM_UPDATE_URL]?.ifBlank { null }
                ?: "https://v.exdnd.com/feiwen/version.json",
            pluginManifestUrl = prefs[Keys.PLUGIN_MANIFEST_URL]?.ifBlank { null }
                ?: "https://v.exdnd.com/feiwen/plugins.json",
            skippedUpdateVersion = prefs[Keys.SKIPPED_UPDATE_VERSION] ?: "",
            videoListView = prefs[Keys.VIDEO_LIST_VIEW] ?: false,
            lastRootTab = prefs[Keys.LAST_ROOT_TAB] ?: "MUSIC",
            lastMediaId = prefs[Keys.LAST_MEDIA_ID] ?: "",
            lastMediaIsVideo = prefs[Keys.LAST_MEDIA_IS_VIDEO] ?: false,
            lastQueueIds = queueIds,
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            repeatMode = repeatMode,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            equalizerPresetIndex = prefs[Keys.EQUALIZER_PRESET] ?: 0,
            enablePlayerEffects = prefs[Keys.ENABLE_PLAYER_EFFECTS] ?: true,
            vinylRhythmStyle = vinylRhythmStyle,
            enableMilestoneWhispers = prefs[Keys.ENABLE_MILESTONE_WHISPERS] ?: true,
            enableLoveEasterEgg = prefs[Keys.ENABLE_LOVE_EASTER_EGG] ?: true,
            enableHapticFeedback = prefs[Keys.ENABLE_HAPTIC_FEEDBACK] ?: true,
            announcedMilestones = prefs[Keys.ANNOUNCED_MILESTONES] ?: emptySet(),
            authorName = "叮咚哥",
            authorBio = "独立开发者 · 专注极简高颜值本地音视频体验"
        )
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setThemeStyle(style: AppThemeStyle) {
        context.dataStore.edit { it[Keys.THEME_STYLE] = style.name }
    }

    suspend fun setCarUiMode(mode: CarUiMode) {
        context.dataStore.edit { it[Keys.CAR_UI_MODE] = mode.name }
    }

    suspend fun setCarCockpitStyle(style: CarCockpitStyle) {
        context.dataStore.edit { it[Keys.CAR_COCKPIT_STYLE] = style.name }
    }

    suspend fun setCarColorPalette(palette: CarColorPalette) {
        context.dataStore.edit { it[Keys.CAR_COLOR_PALETTE] = palette.name }
    }

    suspend fun setTrackSwitchAnim(style: TrackSwitchAnimationStyle) {
        context.dataStore.edit { it[Keys.TRACK_SWITCH_ANIM] = style.name }
    }

    suspend fun setCarSteerChannelKeys(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CAR_STEER_CHANNEL_KEYS] = enabled }
    }

    suspend fun setHideStatusBar(hide: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_STATUS_BAR] = hide }
    }

    suspend fun setShowMiniPlayerBar(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_MINI_PLAYER_BAR] = show }
    }

    suspend fun setLibraryLayoutMode(mode: LibraryLayoutMode) {
        context.dataStore.edit { it[Keys.LIBRARY_LAYOUT] = mode.name }
    }

    suspend fun setLibrarySort(sortBy: LibrarySortBy, ascending: Boolean) {
        context.dataStore.edit {
            it[Keys.LIBRARY_SORT_BY] = sortBy.name
            it[Keys.LIBRARY_SORT_ASC] = ascending
        }
    }

    suspend fun setUseVinylMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_VINYL_MODE] = enabled }
    }

    suspend fun setMinAudioDurationSec(seconds: Int) {
        context.dataStore.edit { it[Keys.MIN_AUDIO_DURATION_SEC] = seconds }
    }

    suspend fun toggleExcludedFolder(folderPath: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
            prefs[Keys.EXCLUDED_FOLDERS] = if (folderPath in current) current - folderPath else current + folderPath
        }
    }

    suspend fun addExcludedFolder(folderPath: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
            prefs[Keys.EXCLUDED_FOLDERS] = current + folderPath
        }
    }

    suspend fun addHiddenMediaIds(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_MEDIA_IDS] ?: emptySet()
            prefs[Keys.HIDDEN_MEDIA_IDS] = current + ids
        }
    }

    suspend fun clearHiddenAndExcluded() {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDDEN_MEDIA_IDS] = emptySet()
            prefs[Keys.EXCLUDED_FOLDERS] = emptySet()
        }
    }

    suspend fun addSafTreeUri(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS] ?: emptySet()
            prefs[Keys.SAF_TREE_URIS] = current + uriString
        }
    }

    suspend fun removeSafTreeUri(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS] ?: emptySet()
            prefs[Keys.SAF_TREE_URIS] = current - uriString
        }
    }

    suspend fun setTopMicroLyrics(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TOP_MICRO_LYRICS] = enabled }
    }

    suspend fun setGlobalIsland(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GLOBAL_ISLAND] = enabled }
    }

    suspend fun setAutoOnlineLyrics(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ONLINE_LYRICS] = enabled }
    }

    suspend fun setAutoOnlineArtwork(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ONLINE_ARTWORK] = enabled }
    }

    suspend fun setShowTranslation(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_TRANSLATION] = show }
    }

    suspend fun setLyricsFontScale(scale: Float) {
        context.dataStore.edit { it[Keys.LYRICS_FONT_SCALE] = scale }
    }

    suspend fun setSkippedUpdateVersion(version: String) {
        context.dataStore.edit { it[Keys.SKIPPED_UPDATE_VERSION] = version }
    }

    suspend fun setCustomUpdateUrl(url: String) {
        context.dataStore.edit { it[Keys.CUSTOM_UPDATE_URL] = url.trim() }
    }

    suspend fun setPluginManifestUrl(url: String) {
        context.dataStore.edit { it[Keys.PLUGIN_MANIFEST_URL] = url.trim() }
    }

    suspend fun setVideoListView(listView: Boolean) {
        context.dataStore.edit { it[Keys.VIDEO_LIST_VIEW] = listView }
    }

    suspend fun setLastRootTab(tab: String) {
        context.dataStore.edit { it[Keys.LAST_ROOT_TAB] = tab }
    }

    suspend fun savePlaybackState(
        mediaId: String,
        isVideo: Boolean,
        queueIds: List<String>,
        positionMs: Long
    ) {
        context.dataStore.edit {
            it[Keys.LAST_MEDIA_ID] = mediaId
            it[Keys.LAST_MEDIA_IS_VIDEO] = isVideo
            it[Keys.LAST_QUEUE_IDS] = queueIds.take(500).joinToString("\n")
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun savePlaybackPosition(positionMs: Long) {
        context.dataStore.edit { it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L) }
    }

    suspend fun setRepeatModePref(mode: RepeatMode) {
        context.dataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setShuffleEnabledPref(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setPlaybackSpeedPref(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun setEqualizerPresetPref(index: Int) {
        context.dataStore.edit { it[Keys.EQUALIZER_PRESET] = index }
    }

    suspend fun setEnablePlayerEffects(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENABLE_PLAYER_EFFECTS] = enabled }
    }

    suspend fun setVinylRhythmStyle(style: VinylRhythmStyle) {
        context.dataStore.edit { it[Keys.VINYL_RHYTHM_STYLE] = style.name }
    }

    suspend fun setEnableMilestoneWhispers(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENABLE_MILESTONE_WHISPERS] = enabled }
    }

    suspend fun setEnableLoveEasterEgg(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENABLE_LOVE_EASTER_EGG] = enabled }
    }

    suspend fun setEnableHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENABLE_HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun markMilestoneAnnounced(key: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.ANNOUNCED_MILESTONES] ?: emptySet()
            prefs[Keys.ANNOUNCED_MILESTONES] = current + key
        }
    }
}
