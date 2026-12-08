package com.lumen.player.player

import com.lumen.player.domain.model.MediaItemModel
import com.lumen.player.domain.model.RepeatMode

/**
 * 统一的音视频播放内核抽象。
 * 当前由 Media3 ExoPlayer + Jellyfin FFmpeg 音频扩展驱动，预留未来接入 libmpv 等双核引擎的扩展能力。
 */
interface PlaybackEngine {
    fun playMedia(item: MediaItemModel, queue: List<MediaItemModel>)
    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun seekToNext()
    fun seekToPrevious()
    fun setRepeatMode(mode: RepeatMode)
    fun setShuffleEnabled(enabled: Boolean)
    fun setPlaybackSpeed(speed: Float)
    fun playAtIndex(index: Int)
}
