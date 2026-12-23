package com.mmc.merimusicplayer.ui.screen.nowplaying

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmc.merimusicplayer.core.di.AppContainer
import com.mmc.merimusicplayer.core.player.PlayerManager
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.data.model.playback.PlaybackSoundState
import com.mmc.merimusicplayer.data.model.settings.playback.PlaybackControlLayoutPreferences

/**
 * 播放页与歌词页在转场期间会同时存在，宿主只订阅一份播放状态，页面只读取各自用到的值。
 */
@Stable
internal class NowPlayingSharedPlayback(
    val currentSong: State<SongItem?>,
    val isPlaying: State<Boolean>,
    val controlPlaying: State<Boolean>,
    val routeMuted: State<Boolean>,
    val usbPreparing: State<Boolean>,
    val playbackSound: State<PlaybackSoundState>,
    val queue: State<List<SongItem>>,
    val queueDisplayRevision: State<Long>,
    val marqueeEnabled: State<Boolean>,
    val controlLayout: State<PlaybackControlLayoutPreferences>
)

internal val LocalNowPlayingSharedPlayback =
    staticCompositionLocalOf<NowPlayingSharedPlayback?> { null }

@Composable
internal fun rememberNowPlayingSharedPlayback(): NowPlayingSharedPlayback {
    val settingsRepo = remember { AppContainer.settingsRepo }
    val currentSong = PlayerManager.currentSongFlow.collectAsStateWithLifecycle()
    val isPlaying = PlayerManager.isPlayingFlow.collectAsStateWithLifecycle()
    val controlPlaying = PlayerManager.playbackControlPlayingFlow.collectAsStateWithLifecycle()
    val routeMuted = PlayerManager.audioRouteMuteSuppressedFlow.collectAsStateWithLifecycle()
    val usbPreparing = PlayerManager.usbExclusivePlaybackPreparingFlow.collectAsStateWithLifecycle()
    val playbackSound = PlayerManager.playbackSoundStateFlow.collectAsStateWithLifecycle()
    val queue = PlayerManager.currentQueueFlow.collectAsStateWithLifecycle()
    val queueDisplayRevision = PlayerManager.currentQueueDisplayRevisionFlow.collectAsStateWithLifecycle()
    val marqueeEnabled = settingsRepo.nowPlayingSongTitleMarqueeEnabledFlow
        .collectAsStateWithLifecycle(initialValue = true)
    val controlLayout = settingsRepo.playbackControlLayoutPreferencesFlow
        .collectAsStateWithLifecycle(initialValue = settingsRepo.defaultPlaybackControlLayoutPreferences)
    return remember(
        currentSong, isPlaying, controlPlaying, routeMuted, usbPreparing, playbackSound,
        queue, queueDisplayRevision, marqueeEnabled, controlLayout
    ) {
        NowPlayingSharedPlayback(
            currentSong = currentSong,
            isPlaying = isPlaying,
            controlPlaying = controlPlaying,
            routeMuted = routeMuted,
            usbPreparing = usbPreparing,
            playbackSound = playbackSound,
            queue = queue,
            queueDisplayRevision = queueDisplayRevision,
            marqueeEnabled = marqueeEnabled,
            controlLayout = controlLayout
        )
    }
}
