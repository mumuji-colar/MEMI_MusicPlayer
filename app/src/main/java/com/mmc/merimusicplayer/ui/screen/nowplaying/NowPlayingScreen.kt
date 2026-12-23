package com.mmc.merimusicplayer.ui.screen.nowplaying

/*
 * NeriPlayer - A unified Android player for streaming music and videos from multiple online platforms.
 * Copyright (C) 2025-2025 NeriPlayer developers
 * https://github.com/cwuom/NeriPlayer
 *
 * This software is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this software.
 * If not, see <https://www.gnu.org/licenses/>.
 *
 * File: com.mmc.merimusicplayer.ui.screen.nowplaying/NowPlayingScreen
 * Updated: 2026/3/23
 */

import com.mmc.merimusicplayer.ui.haptic.performHapticFeedback
import com.mmc.merimusicplayer.data.identity.sameIdentityAs
import com.mmc.merimusicplayer.data.identity.stableKey
import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.mmc.merimusicplayer.ui.component.overlay.DensityScaledModalBottomSheet as ModalBottomSheet
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.data.model.youtube.music.YouTubeMusicCreatorSummary
import com.mmc.merimusicplayer.platform.comments.resolveCommentSource
import com.mmc.merimusicplayer.core.di.AppContainer
import com.mmc.merimusicplayer.data.model.settings.appearance.PerformanceMode
import com.mmc.merimusicplayer.core.download.GlobalDownloadManager
import com.mmc.merimusicplayer.core.download.ManagedDownloadStorage
import com.mmc.merimusicplayer.data.model.download.DownloadTask
import com.mmc.merimusicplayer.core.download.presentation.shouldHideRemoteDownloadAction
import com.mmc.merimusicplayer.core.player.PlayerManager
import com.mmc.merimusicplayer.data.model.playback.PlaybackAudioSource
import com.mmc.merimusicplayer.data.model.playback.queue.PlayerQueueDisplayState
import com.mmc.merimusicplayer.data.model.playback.forSource
import com.mmc.merimusicplayer.data.local.media.isLocalSong
import com.mmc.merimusicplayer.data.local.storage.LocalAssetInvalidationBus
import com.mmc.merimusicplayer.data.identity.isSyncableRemoteSong
import com.mmc.merimusicplayer.ui.screen.playback.shouldConfirmFavoriteSync
import com.mmc.merimusicplayer.data.local.playlist.system.FavoritesPlaylist
import com.mmc.merimusicplayer.data.local.playlist.system.LocalFilesPlaylist
import com.mmc.merimusicplayer.data.local.media.displayArtist
import com.mmc.merimusicplayer.data.local.media.displayName
import com.mmc.merimusicplayer.data.identity.playbackVisualKey
import com.mmc.merimusicplayer.data.identity.playbackVisualKeyAliases
import com.mmc.merimusicplayer.data.model.stableKey
import com.mmc.merimusicplayer.data.model.BiliUploaderSummary
import com.mmc.merimusicplayer.platform.youtube.media.isYouTubeMusicSong
import com.mmc.merimusicplayer.data.model.settings.lyrics.LyricFontScaleTarget
import com.mmc.merimusicplayer.data.model.settings.lyrics.LyricFontScales
import com.mmc.merimusicplayer.data.model.settings.lyrics.LyricLineAlignment
import com.mmc.merimusicplayer.data.settings.appearance.ThemeDefaults
import com.mmc.merimusicplayer.ui.component.local.LocalSongDetailsDialog
import com.mmc.merimusicplayer.ui.component.local.LocalSongSyncConfirmDialog
import com.mmc.merimusicplayer.data.model.lyrics.LyricEntry
import com.mmc.merimusicplayer.ui.component.lyrics.LyricShareSheet
import com.mmc.merimusicplayer.ui.component.comment.CommentSheet
import com.mmc.merimusicplayer.ui.component.playback.PlaybackControlIndicator
import com.mmc.merimusicplayer.ui.component.playback.scaleButtonSize
import com.mmc.merimusicplayer.ui.component.playback.scaleIconSize
import com.mmc.merimusicplayer.ui.component.playback.PlaybackSourceType
import com.mmc.merimusicplayer.ui.component.playback.SleepTimerDialog
import com.mmc.merimusicplayer.ui.component.playback.resolvePlaybackWaiting
import com.mmc.merimusicplayer.ui.component.sheet.bottomSheetScrollGuard
import com.mmc.merimusicplayer.ui.screen.nowplaying.actions.NeteaseCollectionFeedbackHost
import com.mmc.merimusicplayer.ui.feedback.showMemiSnackbar
import com.mmc.merimusicplayer.ui.theme.LocalMemiTargetColorScheme
import com.mmc.merimusicplayer.ui.component.lyrics.resolveLyricSeekPosition
import com.mmc.merimusicplayer.ui.viewmodel.NowPlayingViewModel
import com.mmc.merimusicplayer.data.model.NeteaseArtistSummary
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.ui.util.highResCoverUrl
import com.mmc.merimusicplayer.ui.util.hasKnownEmptyLocalCover
import com.mmc.merimusicplayer.ui.viewmodel.tab.AlbumSummary
import com.mmc.merimusicplayer.ui.viewmodel.tab.PlaylistSummary
import com.mmc.merimusicplayer.ui.haptic.HapticFilledIconButton
import com.mmc.merimusicplayer.ui.haptic.HapticIconButton
import com.mmc.merimusicplayer.ui.screen.lyrics.LyricsScreen
import com.mmc.merimusicplayer.ui.effect.rememberSystemPowerPressure
import com.mmc.merimusicplayer.ui.screen.lyrics.LyricsSecondaryLineMode
import com.mmc.merimusicplayer.ui.screen.lyrics.hasDisplayableLyricTranslation
import com.mmc.merimusicplayer.ui.screen.lyrics.resolveEffectivePhoneticLyrics
import com.mmc.merimusicplayer.ui.screen.lyrics.resolveLyricsSecondaryLineMode
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverActionToolbar
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverPanel
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingLyricsCoverFlightLayer
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.PassiveNowPlayingCoverImage
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.rememberNowPlayingLyricsCoverFlight
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverBitmapMaxDimensionPx
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.StableNowPlayingCoverImage
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverPreviewHost
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverToolbarActions
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.resolveNowPlayingCoverToolbarLayoutSpec
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.shouldAdjustNowPlayingLyricsBehavior
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverToolbarStatus
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverTopBar
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverBackButton
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverOverflowAction
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingCoverOverflowActions
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.resolveNowPlayingLyricsToolbarAction
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingEmbeddedLyricStyle
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingEmbeddedLyrics
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingEmbeddedLyricsContent
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingLeadingControls
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingLeadingProgress
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingSyncedLyricActions
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingSyncedLyricPlayback
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingTrailingControls
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.buildNowPlayingCoverSource
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.buildNowPlayingSyncedLyricContent
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.NowPlayingParentSizedCover
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.rememberNowPlayingCoverOwner
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.resolveNowPlayingCoverOwnerKey
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.resolveNowPlayingCoverRequestUrl
import com.mmc.merimusicplayer.ui.screen.nowplaying.cover.shouldShowNowPlayingEmbeddedLyrics
import com.mmc.merimusicplayer.ui.screen.nowplaying.lyrics.rememberNowPlayingLyricsLoadOwner
import com.mmc.merimusicplayer.ui.screen.nowplaying.lyrics.rememberNowPlayingLyricOffset
import com.mmc.merimusicplayer.ui.component.lyrics.LocalAdvancedLyricsPreparationCache
import com.mmc.merimusicplayer.ui.screen.nowplaying.lyrics.NowPlayingLyricsLoadRequest
import com.mmc.merimusicplayer.ui.screen.nowplaying.lyrics.NowPlayingLyricsRefreshVersions
import com.mmc.merimusicplayer.ui.screen.playback.nextFavoriteStateAfterTap
import com.mmc.merimusicplayer.ui.screen.playback.resolveListenTogetherProgressSeekEnabled
import com.mmc.merimusicplayer.util.media.saveCoverToPictures
import kotlin.time.Duration.Companion.milliseconds
import com.mmc.merimusicplayer.ui.screen.host.rememberHostPredictiveBackTransition
import com.mmc.merimusicplayer.R as AppR
import ui.feice.mochi.shape.MochiRoundedRectangle

private const val LyricsPageTransitionDurationMs = 300
private const val CoverSourceBadgeRevealBufferMs = 120
private const val LyricsBackCancelMinimumDurationMs = 160
private const val CoverSourceBadgeRevealDelayMs =
    LyricsPageTransitionDurationMs + CoverSourceBadgeRevealBufferMs
private const val HighUiDensityScaleThreshold = 1.1f
private const val CompactNowPlayingPortraitMaxHeightDp = 600f
private const val PlaybackActionToolbarItemCount = 5
private val PlaybackActionToolbarMinimumTouchTarget = 48.dp
private val PlaybackActionToolbarSmallSlotThreshold = 40.dp
private val NowPlayingMainControlsMinimumSpacing = 4.dp

internal enum class NowPlayingWideLyricsMode {
    NO_LYRICS,
    ADVANCED,
    SYNCED
}

internal fun resolveNowPlayingWideLyricsMode(
    hasLyrics: Boolean,
    advancedLyricsEnabled: Boolean
): NowPlayingWideLyricsMode = when {
    !hasLyrics -> NowPlayingWideLyricsMode.NO_LYRICS
    advancedLyricsEnabled -> NowPlayingWideLyricsMode.ADVANCED
    else -> NowPlayingWideLyricsMode.SYNCED
}

internal fun shouldUseCompactNowPlayingPortraitLayout(
    isLandscape: Boolean,
    availableHeightDp: Float,
    uiDensityScale: Float
): Boolean {
    if (isLandscape) {
        return false
    }
    return uiDensityScale >= HighUiDensityScaleThreshold ||
            (availableHeightDp > 0f && availableHeightDp <= CompactNowPlayingPortraitMaxHeightDp)
}

internal fun shouldShowNowPlayingCoverLyrics(
    coverLyricsEnabled: Boolean,
    useCompactPortraitLayout: Boolean
): Boolean = coverLyricsEnabled && !useCompactPortraitLayout

internal fun shouldUseNowPlayingToolbarDock(
    toolbarDockEnabled: Boolean,
    useCompactPortraitLayout: Boolean,
    controlsAtBottom: Boolean = false
): Boolean = toolbarDockEnabled && !useCompactPortraitLayout && !controlsAtBottom

internal data class NowPlayingCoverPagePresentation(
    val beforeCoverSpacing: Dp,
    val afterCoverSpacing: Dp,
    val preferredCoverSize: Dp?,
    val trackIdentityLayout: NowPlayingTrackIdentityLayout,
    val lyricsAdjustBehavior: Boolean
)

internal fun resolveNowPlayingCoverPagePresentation(
    immersiveMode: Boolean,
    lyricsAdjustBehavior: Boolean
): NowPlayingCoverPagePresentation = if (immersiveMode) {
    NowPlayingCoverPagePresentation(
        16.dp, 28.dp, NowPlayingImmersiveCoverSize, NowPlayingTrackIdentityLayout.LargeCover, false
    )
} else {
    NowPlayingCoverPagePresentation(
        8.dp, 16.dp, null, NowPlayingTrackIdentityLayout.Expanded, lyricsAdjustBehavior
    )
}

internal data class PlaybackActionToolbarLayout(
    val horizontalPadding: Dp,
    val minimumInteractiveComponentSize: Dp,
    val iconSize: Dp,
    val useEqualWidthSlots: Boolean
)

internal fun resolvePlaybackActionToolbarLayout(
    availableWidth: Dp,
    preferredHorizontalPadding: Dp,
    defaultIconSize: Dp,
    preferredMinimumTouchTarget: Dp = PlaybackActionToolbarMinimumTouchTarget
): PlaybackActionToolbarLayout {
    val minimumTouchTarget = preferredMinimumTouchTarget.coerceAtLeast(0.dp)
    val preferredSlotWidth = (
            (availableWidth - preferredHorizontalPadding * 2) / PlaybackActionToolbarItemCount
            ).coerceAtLeast(0.dp)
    if (preferredSlotWidth >= minimumTouchTarget) {
        return PlaybackActionToolbarLayout(
            horizontalPadding = preferredHorizontalPadding,
            minimumInteractiveComponentSize = minimumTouchTarget,
            iconSize = defaultIconSize,
            useEqualWidthSlots = false
        )
    }

    val compactSlotWidth = (availableWidth / PlaybackActionToolbarItemCount).coerceAtLeast(0.dp)
    return PlaybackActionToolbarLayout(
        horizontalPadding = 0.dp,
        minimumInteractiveComponentSize = minOf(
            minimumTouchTarget,
            compactSlotWidth
        ),
        iconSize = if (compactSlotWidth < PlaybackActionToolbarSmallSlotThreshold) {
            18.dp
        } else {
            defaultIconSize
        },
        useEqualWidthSlots = true
    )
}

internal data class NowPlayingMainControlsLayout(
    val secondaryButtonSize: Dp,
    val primaryButtonSize: Dp,
    val spacing: Dp
)

internal fun resolveNowPlayingMainControlsLayout(
    availableWidth: Dp,
    secondaryButtonSize: Dp,
    primaryButtonSize: Dp,
    preferredSpacing: Dp
): NowPlayingMainControlsLayout {
    val gapCount = PlaybackActionToolbarItemCount - 1
    val requestedButtonWidth = secondaryButtonSize * 4 + primaryButtonSize
    val minimumSpacing = minOf(
        NowPlayingMainControlsMinimumSpacing,
        availableWidth / gapCount
    )
    val availableButtonWidth = (availableWidth - minimumSpacing * gapCount)
        .coerceAtLeast(0.dp)
    val buttonScale = if (
        requestedButtonWidth.value > 0f && requestedButtonWidth > availableButtonWidth
    ) {
        (availableButtonWidth.value / requestedButtonWidth.value).coerceIn(0f, 1f)
    } else {
        1f
    }
    val resolvedSecondaryButtonSize = secondaryButtonSize * buttonScale
    val resolvedPrimaryButtonSize = primaryButtonSize * buttonScale
    val maximumSpacing = (
            (availableWidth - resolvedSecondaryButtonSize * 4 - resolvedPrimaryButtonSize) /
                    gapCount
            ).coerceAtLeast(0.dp)
    return NowPlayingMainControlsLayout(
        secondaryButtonSize = resolvedSecondaryButtonSize,
        primaryButtonSize = resolvedPrimaryButtonSize,
        spacing = minOf(preferredSpacing, maximumSpacing)
    )
}

internal fun shouldHideDownloadActionForSong(
    hasLocalDownload: Boolean,
    currentTask: DownloadTask?
): Boolean = shouldHideRemoteDownloadAction(hasLocalDownload, currentTask)

internal fun resolveNowPlayingPlaybackSourceType(
    isLocalSong: Boolean,
    isYouTubeMusicSong: Boolean,
    isFromNeteaseTag: Boolean,
    isFromBiliTag: Boolean,
    currentMediaUrl: String?,
    playbackAudioSource: PlaybackAudioSource?,
    isNeteaseLocalFallback: Boolean = false
): PlaybackSourceType? {
    if (isLocalSong || isNeteaseLocalFallback) return PlaybackSourceType.LOCAL

    when (playbackAudioSource) {
        PlaybackAudioSource.SUBSONIC -> return PlaybackSourceType.SUBSONIC
        PlaybackAudioSource.NETEASE -> return PlaybackSourceType.NETEASE
        PlaybackAudioSource.BILIBILI -> return PlaybackSourceType.BILIBILI
        PlaybackAudioSource.YOUTUBE_MUSIC -> return PlaybackSourceType.YOUTUBE_MUSIC
        PlaybackAudioSource.LOCAL,
        null -> Unit
    }

    if (isYouTubeMusicSong) return PlaybackSourceType.YOUTUBE_MUSIC

    val isFromNeteaseUrl = currentMediaUrl?.contains("music.126.net", ignoreCase = true) == true
    val isFromBiliUrl = currentMediaUrl?.contains("bilivideo.", ignoreCase = true) == true
    return when {
        isFromBiliTag || (!isFromNeteaseTag && isFromBiliUrl) -> PlaybackSourceType.BILIBILI
        isFromNeteaseTag || (!isFromBiliTag && isFromNeteaseUrl) -> PlaybackSourceType.NETEASE
        else -> null
    }
}

internal fun hasPublishedManagedDownload(
    song: SongItem,
    catalogLookup: (SongItem) -> Boolean = { candidate ->
        GlobalDownloadManager.hasDownloadedSongCached(candidate)
    }
): Boolean = catalogLookup(song)

internal fun hasCachedLocalDownload(song: SongItem): Boolean {
    return hasPublishedManagedDownload(song)
}

@Composable
private fun NowPlayingImmersivePortraitLayout(
    modifier: Modifier,
    beforeCoverSpacing: Dp,
    topBar: @Composable () -> Unit,
    cover: @Composable () -> Unit,
    leadingContent: @Composable ColumnScope.() -> Unit,
    trailingContent: @Composable ColumnScope.() -> Unit
) {
    Layout(
        modifier = modifier,
        content = {
            Box { topBar() }
            Box { cover() }
            Column(horizontalAlignment = Alignment.CenterHorizontally, content = leadingContent)
            Column(horizontalAlignment = Alignment.CenterHorizontally, content = trailingContent)
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val (topBarMeasurable, coverMeasurable, leadingMeasurable, trailingMeasurable) = measurables
        val topBarPlaceable = topBarMeasurable.measure(childConstraints)
        val leadingPlaceable = leadingMeasurable.measure(childConstraints)
        val trailingPlaceable = trailingMeasurable.measure(childConstraints)
        val coverTop = topBarPlaceable.height + beforeCoverSpacing.roundToPx()
        // 先为真实文字和操作区留足高度，再让封面使用剩余空间
        val coverHeight = (height - coverTop - leadingPlaceable.height -
            trailingPlaceable.height).coerceAtLeast(0)
        val coverPlaceable = coverMeasurable.measure(childConstraints.copy(maxHeight = coverHeight))
        layout(width, height) {
            topBarPlaceable.placeRelative((width - topBarPlaceable.width) / 2, 0)
            coverPlaceable.placeRelative((width - coverPlaceable.width) / 2, coverTop)
            leadingPlaceable.placeRelative((width - leadingPlaceable.width) / 2,
                coverTop + coverPlaceable.height)
            trailingPlaceable.placeRelative((width - trailingPlaceable.width) / 2,
                height - trailingPlaceable.height)
        }
    }
}

@Composable
fun NowPlayingScreen(
    onNavigateUp: () -> Unit,
    onOpenCurrentPlaybackSource: (() -> Unit)? = null,
    showLyricsScreen: Boolean,
    onShowLyricsScreenChange: (Boolean) -> Unit,
    onEnterAlbum: (AlbumSummary) -> Unit,
    onEnterArtist: (NeteaseArtistSummary) -> Unit = {},
    onEnterBiliUploader: (BiliUploaderSummary) -> Unit = {},
    onEnterYouTubeCreator: (YouTubeMusicCreatorSummary) -> Unit = {},
    onEnterPlaylist: (PlaylistSummary) -> Unit = {},
    lyricBlurEnabled: Boolean,
    lyricBlurAmount: Float,
    lyricFontScales: LyricFontScales,
    onLyricFontScaleChange: (LyricFontScaleTarget, Float) -> Unit,
    advancedLyricsEnabled: Boolean = true,
    lyricLineAlignment: LyricLineAlignment = LyricLineAlignment.Follow,
    showCoverSourceBadge: Boolean = true,
    showLyricTranslation: Boolean = true,
    offlineMode: Boolean = false,
    resolvedCoverUrl: String? = null,
    visualCoverUrl: String? = null,
    playbackSongKey: String? = null,
    playbackSongKeyAliases: List<String> = emptyList(),
    visualCoverSongKey: String? = null,
    onPhoneLandscapeBack: (() -> Unit)? = null,
    readLyricsScreenState: (() -> Boolean)? = null
) {
    val sharedPlayback = rememberNowPlayingSharedPlayback()
    CompositionLocalProvider(LocalNowPlayingSharedPlayback provides sharedPlayback) {
        NowPlayingScreenContent(
            onNavigateUp = onNavigateUp,
            onOpenCurrentPlaybackSource = onOpenCurrentPlaybackSource,
            showLyricsScreen = showLyricsScreen,
            onShowLyricsScreenChange = onShowLyricsScreenChange,
            onEnterAlbum = onEnterAlbum,
            onEnterArtist = onEnterArtist,
            onEnterBiliUploader = onEnterBiliUploader,
            onEnterYouTubeCreator = onEnterYouTubeCreator,
            onEnterPlaylist = onEnterPlaylist,
            lyricBlurEnabled = lyricBlurEnabled,
            lyricBlurAmount = lyricBlurAmount,
            lyricFontScales = lyricFontScales,
            onLyricFontScaleChange = onLyricFontScaleChange,
            advancedLyricsEnabled = advancedLyricsEnabled,
            lyricLineAlignment = lyricLineAlignment,
            showCoverSourceBadge = showCoverSourceBadge,
            showLyricTranslation = showLyricTranslation,
            offlineMode = offlineMode,
            resolvedCoverUrl = resolvedCoverUrl,
            visualCoverUrl = visualCoverUrl,
            playbackSongKey = playbackSongKey,
            playbackSongKeyAliases = playbackSongKeyAliases,
            visualCoverSongKey = visualCoverSongKey,
            onPhoneLandscapeBack = onPhoneLandscapeBack,
            readLyricsScreenState = readLyricsScreenState
        )
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
private fun NowPlayingScreenContent(
    onNavigateUp: () -> Unit,
    onOpenCurrentPlaybackSource: (() -> Unit)? = null,
    showLyricsScreen: Boolean,
    onShowLyricsScreenChange: (Boolean) -> Unit,
    onEnterAlbum: (AlbumSummary) -> Unit,
    onEnterArtist: (NeteaseArtistSummary) -> Unit = {},
    onEnterBiliUploader: (BiliUploaderSummary) -> Unit = {},
    onEnterYouTubeCreator: (YouTubeMusicCreatorSummary) -> Unit = {},
    onEnterPlaylist: (PlaylistSummary) -> Unit = {},
    lyricBlurEnabled: Boolean,
    lyricBlurAmount: Float,
    lyricFontScales: LyricFontScales,
    onLyricFontScaleChange: (LyricFontScaleTarget, Float) -> Unit,
    advancedLyricsEnabled: Boolean = true,
    lyricLineAlignment: LyricLineAlignment = LyricLineAlignment.Follow,
    showCoverSourceBadge: Boolean = true,
    showLyricTranslation: Boolean = true,
    offlineMode: Boolean = false,
    resolvedCoverUrl: String? = null,
    visualCoverUrl: String? = null,
    playbackSongKey: String? = null,
    playbackSongKeyAliases: List<String> = emptyList(),
    visualCoverSongKey: String? = null,
    onPhoneLandscapeBack: (() -> Unit)? = null,
    readLyricsScreenState: (() -> Boolean)? = null,
) {
    val coverLyricFontScale = lyricFontScales.coverLyric
    val coverTranslationFontScale = lyricFontScales.coverTranslation
    val sharedPlayback = checkNotNull(LocalNowPlayingSharedPlayback.current)
    val currentSong by sharedPlayback.currentSong
    val isPlaying by sharedPlayback.isPlaying
    val isPlaybackControlPlaying by sharedPlayback.controlPlaying
    val lanControls = com.mmc.merimusicplayer.ui.component.playback.lan.rememberLanPlaybackControls()
    val isAudioRouteMuted by sharedPlayback.routeMuted
    val usbPlaybackPreparing by sharedPlayback.usbPreparing
    val isPlaybackWaiting = resolvePlaybackWaiting(
        playbackRequested = isPlaybackControlPlaying,
        isPlaying = isPlaying,
        usbPlaybackPreparing = usbPlaybackPreparing,
        lanPreparing = lanControls.preparing
    )
    val shuffleEnabled by PlayerManager.shuffleModeFlow.collectAsStateWithLifecycle()
    val repeatMode by PlayerManager.repeatModeFlow.collectAsStateWithLifecycle()
    val durationMs by PlayerManager.playbackDurationFlow.collectAsStateWithLifecycle()
    val sleepTimerState by PlayerManager.sleepTimerManager.timerState.collectAsStateWithLifecycle()
    val currentPlaybackAudioInfo by PlayerManager.currentPlaybackAudioInfoFlow.collectAsStateWithLifecycle()
    val preferredQualityKeys by PlayerManager.preferredQualityKeys.collectAsStateWithLifecycle()
    val playbackSoundState by sharedPlayback.playbackSound
    val settingsRepo = remember { AppContainer.settingsRepo }
    val themeSeedColorHex by settingsRepo.themeSeedColorFlow.collectAsStateWithLifecycle(
        initialValue = ThemeDefaults.DEFAULT_SEED_COLOR_HEX
    )
    val preferWordTimedLyrics by settingsRepo.preferWordTimedLyricsFlow
        .collectAsStateWithLifecycle(initialValue = PlayerManager.preferWordTimedLyrics)
    val defaultLyricSource by settingsRepo.defaultLyricSourceFlow
        .collectAsStateWithLifecycle(initialValue = PlayerManager.defaultLyricSource)
    val lyricsPreferenceRevision by PlayerManager.lyricsPreferenceRevisionFlow
        .collectAsStateWithLifecycle()
    val targetNowPlayingColorScheme = LocalMemiTargetColorScheme.current
    val targetNowPlayingActiveIconColor = resolveNowPlayingActiveIconColor(
        accentColor = targetNowPlayingColorScheme.primary,
        seedColor = resolveNowPlayingThemeSeedColor(themeSeedColorHex),
        inactiveContentColor = targetNowPlayingColorScheme.onSurface,
        backgroundColor = targetNowPlayingColorScheme.background
    )
    val nowPlayingActiveIconColor = rememberStableNowPlayingActiveContentColor(
        targetColor = targetNowPlayingActiveIconColor
    )
    val listenTogetherSessionManager = remember { AppContainer.listenTogetherSessionManager }
    val listenTogetherSessionState by listenTogetherSessionManager.sessionState.collectAsStateWithLifecycle()
    val listenTogetherRoomState by listenTogetherSessionManager.roomState.collectAsStateWithLifecycle()
    val playbackProgressSeekEnabled = lanControls.permissions.seek && resolveListenTogetherProgressSeekEnabled(
        sessionUserUuid = listenTogetherSessionState.userUuid,
        fallbackRole = listenTogetherSessionState.role,
        roomId = listenTogetherSessionState.roomId,
        controllerUserUuid = listenTogetherRoomState?.controllerUserUuid,
        controllerUserId = listenTogetherRoomState?.controllerUserId,
        allowMemberControl = listenTogetherRoomState?.settings?.allowMemberControl
    )
    val onLyricSeek: (Long) -> Unit = { positionMs ->
        if (lanControls.permissions.seek) {
            val knownDurationMs = maxOf(durationMs, currentSong?.durationMs ?: 0L)
            resolveLyricSeekPosition(positionMs, knownDurationMs)?.let(PlayerManager::seekTo)
        }
    }
    val showProgressQualitySwitch by settingsRepo
        .nowPlayingProgressShowQualitySwitchFlow
        .collectAsStateWithLifecycle(initialValue = true)
    val nowPlayingToolbarDockEnabled by settingsRepo
        .nowPlayingToolbarDockEnabledFlow
        .collectAsStateWithLifecycle(initialValue = true)
    val immersiveMode by settingsRepo
        .nowPlayingImmersiveModeFlow
        .collectAsStateWithLifecycle(initialValue = false)
    val playbackControlLayoutPreferences by sharedPlayback.controlLayout
    val nowPlayingCoverLyricsEnabled by settingsRepo
        .nowPlayingCoverLyricsEnabledFlow
        .collectAsStateWithLifecycle(initialValue = true)
    val nowPlayingSongTitleMarqueeEnabled by sharedPlayback.marqueeEnabled
    val uiDensityScale by settingsRepo
        .uiDensityScaleFlow
        .collectAsStateWithLifecycle(initialValue = 1.0f)
    val showProgressAudioCodec by settingsRepo
        .nowPlayingProgressShowAudioCodecFlow
        .collectAsStateWithLifecycle(initialValue = true)
    val showProgressAudioSpec by settingsRepo
        .nowPlayingProgressShowAudioSpecFlow
        .collectAsStateWithLifecycle(initialValue = true)
    val lyricTranslationUsePhonetic by settingsRepo
        .lyricTranslationUsePhoneticFlow
        .collectAsStateWithLifecycle(initialValue = false)

    // 订阅当前播放链接
    val currentMediaUrl by PlayerManager.currentMediaUrlFlow.collectAsStateWithLifecycle()
    val isFromNeteaseTag =
        currentSong?.album?.startsWith(PlayerManager.NETEASE_SOURCE_TAG) == true
    val isFromBiliTag =
        currentSong?.album?.startsWith(PlayerManager.BILI_SOURCE_TAG) == true
    val rawPlaybackSourceType = resolveNowPlayingPlaybackSourceType(
        isLocalSong = currentSong?.isLocalSong() == true,
        isYouTubeMusicSong = currentSong?.let { isYouTubeMusicSong(it) } == true,
        isFromNeteaseTag = isFromNeteaseTag,
        isFromBiliTag = isFromBiliTag,
        currentMediaUrl = currentMediaUrl,
        playbackAudioSource = currentPlaybackAudioInfo?.source,
        isNeteaseLocalFallback = currentPlaybackAudioInfo?.isNeteaseLocalFallback == true
    )
    val playbackSourceSongKey = currentSong?.let {
        listOf(it.id.toString(), it.album, it.mediaUri.orEmpty(), it.localFilePath.orEmpty())
            .joinToString(separator = "|")
    }
    var playbackSourceType by remember { mutableStateOf<PlaybackSourceType?>(null) }

    val playlists by PlayerManager.playlistsFlow.collectAsStateWithLifecycle()
    val localPlaylistsReady by PlayerManager.localPlaylistsReadyFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val composeResources = LocalResources.current
    val downloadPresenceVersion by GlobalDownloadManager.downloadPresenceVersion.collectAsStateWithLifecycle()
    val coverAssetRootGeneration by LocalAssetInvalidationBus.rootGenerationFlow
        .collectAsStateWithLifecycle()
    val coverAssetSongRevisionKey = remember(currentSong) {
        currentSong?.stableKey().orEmpty()
    }
    val coverAssetSongRevisionFlow = remember(coverAssetSongRevisionKey) {
        LocalAssetInvalidationBus.revisionFlow(coverAssetSongRevisionKey)
    }
    val coverAssetSongRevision by coverAssetSongRevisionFlow.collectAsStateWithLifecycle(
        initialValue = LocalAssetInvalidationBus.currentSongRevision(
            coverAssetSongRevisionKey
        )
    )
    val downloadedLyricsRefreshVersion by
    ManagedDownloadStorage.lyricsRefreshVersion.collectAsStateWithLifecycle()
    val currentSongVisualKey = currentSong?.playbackVisualKey()
    val coverSongKey = resolveNowPlayingCoverOwnerKey(
        currentSongKey = currentSongVisualKey,
        parentSongKey = playbackSongKey
    )
    val coverSongKeyAliases = if (currentSongVisualKey != null) {
        currentSong?.playbackVisualKeyAliases().orEmpty()
    } else {
        playbackSongKeyAliases
    }
    val currentCoverUrl = if (currentSong.hasKnownEmptyLocalCover()) null else resolveNowPlayingCoverRequestUrl(
        resolvedCoverUrl = resolvedCoverUrl,
        resolvedCoverSongKey = playbackSongKey,
        resolvedCoverOwnerRequired = playbackSongKey == null && currentSongVisualKey != null,
        visualCoverUrl = visualCoverUrl,
        visualCoverSongKey = visualCoverSongKey,
        currentSongKey = coverSongKey
    )
    // 平台给的地址常带 300×300 参数，播放页这张大图要按 1080 取，否则放大就糊
    val actualCoverUrl = currentCoverUrl?.let(::highResCoverUrl)
    val coverOwner = rememberNowPlayingCoverOwner()
    val coverSource = remember(
        currentCoverUrl, coverSongKey, coverSongKeyAliases,
        downloadPresenceVersion, coverAssetRootGeneration, coverAssetSongRevision, currentSong
    ) {
        buildNowPlayingCoverSource(
            currentCoverUrl, coverSongKey, coverSongKeyAliases,
            downloadPresenceVersion, coverAssetRootGeneration, coverAssetSongRevision, currentSong
        )
    }

    // 点击即切换, 回流后撤销覆盖
    var favOverride by remember(currentSong) { mutableStateOf<Boolean?>(null) }
    val isFavoriteComputed = remember(currentSong, playlists) {
        val song = currentSong ?: return@remember false
        playlists
            .firstOrNull { FavoritesPlaylist.isSystemPlaylist(it, context) }
            ?.songs
            ?.any { FavoritesPlaylist.matchesSong(it, song) } == true
    }
    LaunchedEffect(isFavoriteComputed) {
        if (favOverride == isFavoriteComputed) {
            favOverride = null
        }
    }
    val isFavorite = favOverride ?: isFavoriteComputed

    val queue by sharedPlayback.queue
    val queueDisplayRevision by sharedPlayback.queueDisplayRevision

    var showAddSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showCoverPageSourceBadge by remember { mutableStateOf(false) }
    var animateCoverPageSourceBadge by remember { mutableStateOf(true) }
    var previousLyricsScreenState by remember { mutableStateOf(false) }
    var showMoreOptions by remember { mutableStateOf(false) }
    var startMoreOptionsWithLyricBehavior by remember { mutableStateOf(false) }
    var showCommentSheet by remember { mutableStateOf(false) }
    var showQualitySwitchDialog by remember { mutableStateOf(false) }
    val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // 评论来源只由「逻辑音源」决定 (平台 + 原始资源 id), 与最终播放地址无关 (§3/§49.2)
    val commentSource = remember(currentSong) { resolveCommentSource(currentSong) }

    // 歌曲切到不支持评论的音源时一并收起面板标记, 否则后续歌曲又能取到评论时,
    // 面板会在没有任何点击的情况下自己重新弹出来 (§8/§48)
    LaunchedEffect(commentSource) {
        if (commentSource == null) {
            showCommentSheet = false
        }
    }

    // Snackbar状态
    val snackbarHostState = remember { SnackbarHostState() }
    var detailSong by remember { mutableStateOf<SongItem?>(null) }
    var pendingSyncConfirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingSyncConfirmLabel by remember { mutableIntStateOf(CoreCommonR.string.favorite_add) }

    val screenScope = rememberCoroutineScope()
    val toggleImmersiveMode: () -> Unit = {
        val enable = !immersiveMode
        context.performHapticFeedback()
        screenScope.launch {
            settingsRepo.setNowPlayingImmersiveMode(enable)
        }
    }

    val downloadCurrentCover: () -> Unit = {
        val song = currentSong
        if (song == null || actualCoverUrl.isNullOrBlank()) {
            screenScope.launch {
                snackbarHostState.showMemiSnackbar(
                    composeResources.getString(CoreCommonR.string.cover_download_unavailable)
                )
            }
        } else {
            screenScope.launch {
                saveCoverToPictures(
                    context = context,
                    imageUrl = actualCoverUrl,
                    suggestedName = composeResources.getString(
                        AppR.string.media_cover_file_name, song.displayArtist(), song.displayName()
                    )
                ).onSuccess { fileName ->
                    snackbarHostState.showMemiSnackbar(
                        composeResources.getString(CoreCommonR.string.cover_download_success, fileName)
                    )
                }.onFailure { error ->
                    val errorMessage =
                        error.message ?: composeResources.getString(CoreCommonR.string.download_failed)
                    snackbarHostState.showMemiSnackbar(
                        composeResources.getString(CoreCommonR.string.cover_download_failed, errorMessage)
                    )
                }
            }
        }
    }

    val coverPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            downloadCurrentCover()
        } else {
            screenScope.launch {
                snackbarHostState.showMemiSnackbar(
                    composeResources.getString(CoreCommonR.string.cover_download_permission_required)
                )
            }
        }
    }

    val requestCoverDownload: () -> Unit = {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                downloadCurrentCover()
            } else {
                coverPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        } else {
            downloadCurrentCover()
        }
    }

    // 内容的进入动画
    var contentVisible by remember { mutableStateOf(false) }

    // 控制音量弹窗的显示
    var showVolumeSheet by remember { mutableStateOf(false) }

    val currentLyricSourceKey = currentSong?.stableKey()
    val lyricsLoadOwner = rememberNowPlayingLyricsLoadOwner(
        request = NowPlayingLyricsLoadRequest(context, currentSong, currentMediaUrl,
            preferWordTimedLyrics, defaultLyricSource, cachedPreferredLyrics = null),
        versions = NowPlayingLyricsRefreshVersions(lyricsPreferenceRevision,
            downloadPresenceVersion, downloadedLyricsRefreshVersion)
    )
    val loadedLyricsState = lyricsLoadOwner.state
    val secondaryLyricsResolved = lyricsLoadOwner.secondaryResolved
    LaunchedEffect(lyricsLoadOwner, lyricsLoadOwner.errorMessage) {
        val message = lyricsLoadOwner.errorMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showMemiSnackbar(
            message = composeResources.getString(CoreCommonR.string.server_lyrics_error, message),
            actionLabel = composeResources.getString(CoreCommonR.string.server_retry),
            withDismissAction = true
        )
        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) lyricsLoadOwner.retry()
    }
    val lyrics = loadedLyricsState.lyrics
    val translatedLyrics = loadedLyricsState.translatedLyrics
    val rawLyricsText = loadedLyricsState.rawLyrics
    val rawTranslatedLyricsText = loadedLyricsState.rawTranslatedLyrics
    val rawPhoneticLyricsText = loadedLyricsState.rawPhoneticLyrics
    val remotePhoneticLyrics = loadedLyricsState.phoneticLyrics
    val plainLyrics = loadedLyricsState.plainLyrics
    val plainTranslatedLyrics = loadedLyricsState.plainTranslatedLyrics
    val embeddedPhoneticLyrics = loadedLyricsState.embeddedPhoneticLyrics
    val loadedPreferredLyricSource = loadedLyricsState.preferredSource
    val nowPlayingViewModel: NowPlayingViewModel = viewModel()
    var artistPickerCandidates by remember { mutableStateOf<List<NeteaseArtistSummary>>(emptyList()) }
    var youtubeCreatorPickerCandidates by remember {
        mutableStateOf<List<YouTubeMusicCreatorSummary>>(emptyList())
    }
    var resolvingArtistNavigation by remember { mutableStateOf(false) }
    var resolvingBiliUploader by remember { mutableStateOf(false) }
    var resolvingYouTubeCreator by remember { mutableStateOf(false) }

    fun openResolvedArtist(artist: NeteaseArtistSummary) {
        onEnterArtist(artist)
        onNavigateUp()
    }

    fun openResolvedBiliUploader(uploader: BiliUploaderSummary) {
        onEnterBiliUploader(uploader)
        onNavigateUp()
    }

    fun openResolvedYouTubeCreator(creator: YouTubeMusicCreatorSummary) {
        onEnterYouTubeCreator(creator)
        onNavigateUp()
    }

    fun openArtistCandidates(artists: List<NeteaseArtistSummary>) {
        val distinctArtists = artists.distinctBy { it.id }
        when (distinctArtists.size) {
            0 -> screenScope.launch {
                snackbarHostState.showMemiSnackbar(composeResources.getString(CoreCommonR.string.artist_not_available))
            }

            1 -> openResolvedArtist(distinctArtists.first())
            else -> artistPickerCandidates = distinctArtists
        }
    }

    fun openYouTubeCreatorCandidates(creators: List<YouTubeMusicCreatorSummary>) {
        val distinctCreators = creators
            .filter { it.browseId.isNotBlank() && it.title.isNotBlank() }
            .distinctBy(YouTubeMusicCreatorSummary::browseId)
        when (distinctCreators.size) {
            0 -> screenScope.launch {
                snackbarHostState.showMemiSnackbar(
                    composeResources.getString(CoreCommonR.string.youtube_creator_not_available)
                )
            }

            1 -> openResolvedYouTubeCreator(distinctCreators.first())
            else -> youtubeCreatorPickerCandidates = distinctCreators
        }
    }

    val openCurrentNeteaseArtist: () -> Unit = {
        val song = currentSong
        if (song != null && isNeteaseArtistNavigationSource(song) && !resolvingArtistNavigation) {
            resolvingArtistNavigation = true
            nowPlayingViewModel.resolveNeteaseArtists(
                song = song,
                onResult = { artists ->
                    resolvingArtistNavigation = false
                    openArtistCandidates(artists)
                },
                onError = {
                    resolvingArtistNavigation = false
                    screenScope.launch {
                        snackbarHostState.showMemiSnackbar(composeResources.getString(CoreCommonR.string.artist_not_available))
                    }
                }
            )
        }
    }

    val openCurrentBiliUploader: () -> Unit = {
        val song = currentSong
        if (song != null && isBiliUploaderNavigationSource(song) && !resolvingBiliUploader) {
            resolvingBiliUploader = true
            nowPlayingViewModel.resolveBiliUploader(
                song = song,
                onResult = { uploader ->
                    resolvingBiliUploader = false
                    if (currentSong?.sameIdentityAs(song) == true) {
                        openResolvedBiliUploader(uploader)
                    }
                },
                onUnavailable = {
                    resolvingBiliUploader = false
                    screenScope.launch {
                        snackbarHostState.showMemiSnackbar(
                            composeResources.getString(CoreCommonR.string.bili_uploader_owner_unavailable)
                        )
                    }
                },
                onError = { error ->
                    resolvingBiliUploader = false
                    screenScope.launch {
                        snackbarHostState.showMemiSnackbar(
                            composeResources.getString(
                                CoreCommonR.string.bili_uploader_open_failed,
                                error.message ?: error.javaClass.simpleName
                            )
                        )
                    }
                }
            )
        }
    }

    val openCurrentYouTubeCreator: () -> Unit = {
        val song = currentSong
        if (song != null && isYouTubeMusicArtistNavigationSource(song) && !resolvingYouTubeCreator) {
            resolvingYouTubeCreator = true
            nowPlayingViewModel.resolveYouTubeMusicCreators(
                song = song,
                onResult = { creators ->
                    resolvingYouTubeCreator = false
                    if (currentSong?.sameIdentityAs(song) == true) {
                        openYouTubeCreatorCandidates(creators)
                    }
                },
                onError = { error ->
                    resolvingYouTubeCreator = false
                    screenScope.launch {
                        snackbarHostState.showMemiSnackbar(
                            composeResources.getString(
                                CoreCommonR.string.youtube_creator_open_failed,
                                error.message ?: error.javaClass.simpleName
                            )
                        )
                    }
                }
            )
        }
    }

    val openCurrentArtist: () -> Unit = {
        when {
            currentSong?.let(::isBiliUploaderNavigationSource) == true -> {
                openCurrentBiliUploader()
            }

            currentSong?.let(::isYouTubeMusicArtistNavigationSource) == true -> {
                openCurrentYouTubeCreator()
            }

            else -> {
                openCurrentNeteaseArtist()
            }
        }
    }

    // 布局判定前置：队列快照、歌词页策略和后续自适应布局都要用
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val phoneLandscape = isNowPlayingPhoneLandscape(isLandscape, configuration.smallestScreenWidthDp)
    val tabletLandscape = isLandscape && !phoneLandscape
    val tabletPortrait = isNowPlayingTabletPortrait(isLandscape, configuration.smallestScreenWidthDp)

    val phoneticLyrics =
        remember(rawPhoneticLyricsText, remotePhoneticLyrics, embeddedPhoneticLyrics) {
            resolveEffectivePhoneticLyrics(rawPhoneticLyricsText, remotePhoneticLyrics, embeddedPhoneticLyrics)
        }
    val hasTranslation = remember(rawTranslatedLyricsText, translatedLyrics, lyrics) {
        hasDisplayableLyricTranslation(rawTranslatedLyricsText, translatedLyrics, lyrics)
    }
    val secondaryMode = resolveLyricsSecondaryLineMode(
        showSecondaryLine = showLyricTranslation,
        preferPhonetic = lyricTranslationUsePhonetic,
        hasTranslation = hasTranslation,
        hasPhonetic = phoneticLyrics.any { it.text.isNotBlank() }
    )
    val showSecondaryLyrics = secondaryMode != LyricsSecondaryLineMode.NONE
    val usePhoneticTranslation = secondaryMode == LyricsSecondaryLineMode.PHONETIC
    val secondaryPlainLyrics = if (usePhoneticTranslation) phoneticLyrics else plainTranslatedLyrics
    var previewPositionOverrideMs by remember(currentSong?.id) { mutableStateOf<Long?>(null) }
    var lyricShareInitialLine by remember(currentSong?.stableKey()) {
        mutableStateOf<LyricEntry?>(null)
    }
    // 队列快照只在弹层打开时算。平板 Coverflow 自己订阅队列，避免跟播放页的其它刷新绑在一起
    val queueDisplayState = if (
        showQueueSheet || showMoreOptions || lyricShareInitialLine != null
    ) {
        remember(queue, currentSong, shuffleEnabled, queueDisplayRevision) {
            PlayerManager.currentQueueDisplaySnapshot()
        }
    } else {
        PlayerQueueDisplayState.EMPTY
    }
    val displayedQueueItems = queueDisplayState.items
    val displayedQueue = remember(displayedQueueItems) { displayedQueueItems.map { it.song } }
    val currentIndexInDisplay = queueDisplayState.currentDisplayIndex

    // 平板横屏始终同时呈现封面与完整歌词；手机横屏只保留整屏歌词页；
    // 平板竖屏右侧已有内嵌歌词，不再提供整屏歌词页。
    // 三者都只改变当前朝向下的呈现，不改写用户原本停在封面页还是歌词页。
    val effectiveShowLyricsScreen = when {
        tabletLandscape -> false
        phoneLandscape -> true
        tabletPortrait -> false
        else -> showLyricsScreen
    }

    LaunchedEffect(Unit) { contentVisible = true }
    LaunchedEffect(currentSong?.id) { showQualitySwitchDialog = false }
    LaunchedEffect(effectiveShowLyricsScreen, showCoverSourceBadge) {
        val returningFromLyrics = previousLyricsScreenState && !effectiveShowLyricsScreen
        previousLyricsScreenState = effectiveShowLyricsScreen
        if (!showCoverSourceBadge) {
            showCoverPageSourceBadge = false
            animateCoverPageSourceBadge = false
            return@LaunchedEffect
        }
        if (effectiveShowLyricsScreen) {
            showCoverPageSourceBadge = false
            animateCoverPageSourceBadge = false
        } else {
            animateCoverPageSourceBadge = true
            if (returningFromLyrics) {
                delay((CoverSourceBadgeRevealDelayMs.toLong()).milliseconds)
            }
            showCoverPageSourceBadge = true
        }
    }
    LaunchedEffect(playbackSourceSongKey, rawPlaybackSourceType, showCoverSourceBadge) {
        when {
            !showCoverSourceBadge -> playbackSourceType = null
            rawPlaybackSourceType != null -> playbackSourceType = rawPlaybackSourceType
            playbackSourceSongKey == null -> playbackSourceType = null
            else -> {
                delay(250.milliseconds)
                playbackSourceType = null
            }
        }
    }

    // 当仓库回流或歌曲切换时, 撤销本地乐观覆盖, 用真实状态对齐
    LaunchedEffect(playlists, currentSong?.id) { favOverride = null }

    fun launchWithLocalSyncWarning(
        song: SongItem?,
        actionLabel: Int,
        warnForLocalSync: Boolean = true,
        action: () -> Unit
    ) {
        if (warnForLocalSync && song?.isSyncableRemoteSong(context) == false) {
            pendingSyncConfirmLabel = actionLabel
            pendingSyncConfirmAction = action
        } else {
            action()
        }
    }

    // 自适应布局判断
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val windowWidthDp = with(density) { windowInfo.containerSize.width.toDp() }
    val windowHeightDp = with(density) { windowInfo.containerSize.height.toDp() }
    val useWideLandscapeLayout = isLandscape
    val lyricsAdjustBehavior = shouldAdjustNowPlayingLyricsBehavior(isLandscape, phoneLandscape)
    val coverPagePresentation = resolveNowPlayingCoverPagePresentation(
        immersiveMode && !tabletLandscape, lyricsAdjustBehavior
    )
    val useCompactPortraitLayout = !tabletPortrait && shouldUseCompactNowPlayingPortraitLayout(
        isLandscape = isLandscape,
        availableHeightDp = windowHeightDp.value,
        uiDensityScale = uiDensityScale
    )
    val showCoverPageLyrics = shouldShowNowPlayingCoverLyrics(
        coverLyricsEnabled = nowPlayingCoverLyricsEnabled,
        useCompactPortraitLayout = useCompactPortraitLayout
    )
    val nowPlayingControlsAtBottom =
        playbackControlLayoutPreferences.nowPlayingPlacement.placesControlsAtBottom
    val nowPlayingProgressAtBottom =
        playbackControlLayoutPreferences.nowPlayingPlacement.placesProgressAtBottom
    val useNowPlayingToolbarDock = shouldUseNowPlayingToolbarDock(
        toolbarDockEnabled = nowPlayingToolbarDockEnabled,
        useCompactPortraitLayout = useCompactPortraitLayout,
        controlsAtBottom = nowPlayingControlsAtBottom
    )
    val controlBaseSizes = resolveNowPlayingControlBaseSizes(
        phoneLandscape = phoneLandscape,
        wideLandscape = useWideLandscapeLayout,
        compactWideLayout = windowWidthDp < 720.dp,
        compactPortrait = useCompactPortraitLayout
    )
    val lowPowerLyricsRendering = rememberSystemPowerPressure().reduceOptionalEffects

    // 歌词偏移 (平台 + 用户自定义)
    val totalOffset = rememberNowPlayingLyricOffset(
        repository = settingsRepo,
        song = currentSong,
        preferredSource = loadedPreferredLyricSource,
        isBiliCcSubtitleLyrics = PlayerManager.isBiliCcSubtitleLyricsActive(currentSong)
    )
    val progressInfoPresentation = remember(
        currentPlaybackAudioInfo,
        showProgressQualitySwitch,
        showProgressAudioCodec,
        showProgressAudioSpec,
        playbackSoundState.speed,
        phoneLandscape
    ) {
        buildNowPlayingProgressInfoPresentation(
            audioInfo = currentPlaybackAudioInfo,
            showQualitySwitch = showProgressQualitySwitch,
            showAudioCodec = showProgressAudioCodec,
            showAudioSpec = showProgressAudioSpec,
            playbackSpeed = playbackSoundState.speed,
            phoneLandscape = phoneLandscape
        )
    }

    lyricShareInitialLine?.let { initialLine ->
        val song = currentSong
        if (song != null) {
            LyricShareSheet(
                song = song,
                lyrics = plainLyrics,
                initialLine = initialLine,
                queue = displayedQueue,
                onDismiss = { lyricShareInitialLine = null },
                onShowMessage = { message ->
                    screenScope.launch {
                        snackbarHostState.showMemiSnackbar(message)
                    }
                }
            )
        }
    }

    NowPlayingCoverPreviewHost(
        owner = coverOwner,
        previewSessionKey = playbackSourceSongKey,
        coverUrl = actualCoverUrl,
        songName = currentSong?.displayName().orEmpty(),
        offlineMode = offlineMode,
        onDownload = requestCoverDownload
    )

    var lyricsPredictiveBackPreviewActive by remember { mutableStateOf(false) }
    NowPlayingLyricsSharedMotion(lyricsPredictiveBackPreviewActive) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            LocalAdvancedLyricsPreparationCache provides loadedLyricsState.advancedLyricsPreparation
        ) {
            // 歌词页和宽屏歌词共用一个可拖动的转场，返回手势按进度淡回播放页
            val standaloneLyricsLayout =
                !tabletLandscape && !phoneLandscape && !tabletPortrait
            val lyricsTransition = rememberHostPredictiveBackTransition(
                targetState = effectiveShowLyricsScreen,
                backEnabled = shouldUseStandaloneNowPlayingLyricsPage(
                    effectiveShowLyricsScreen, useWideLandscapeLayout
                ),
                backTargetState = false,
                onBack = {
                    // 横屏已将歌词放在双栏中，在途歌词手势也应直接退出播放页
                    if (useWideLandscapeLayout) onNavigateUp() else onShowLyricsScreenChange(false)
                },
                label = "lyrics_transition",
                cancelMinimumDurationMillis = LyricsBackCancelMinimumDurationMs,
                onPreviewAnimationActiveChanged = { lyricsPredictiveBackPreviewActive = it },
                primePreviewAtZero = true,
                readTargetState = if (standaloneLyricsLayout) readLyricsScreenState else null
            )
            val rememberedCoverFlight = rememberNowPlayingLyricsCoverFlight(
                lyricsTransition, predictiveBackPreviewActive = lyricsPredictiveBackPreviewActive
            )
            val coverFlight = if (useWideLandscapeLayout) null else rememberedCoverFlight
            SharedTransitionLayout {
                Box(modifier = Modifier.fillMaxSize()) {
                    lyricsTransition.AnimatedContent(
                        transitionSpec = {
                            (fadeIn(
                                animationSpec = tween(
                                    durationMillis = LyricsPageTransitionDurationMs,
                                    easing = LinearEasing
                                )
                            ) togetherWith fadeOut(
                                animationSpec = tween(
                                    durationMillis = LyricsPageTransitionDurationMs,
                                    easing = LinearEasing
                                )
                            )).using(nowPlayingLyricsSizeTransform(lyricsPredictiveBackPreviewActive))
                        }
                    ) { isLyricsMode ->
                        if (shouldUseStandaloneNowPlayingLyricsPage(isLyricsMode, useWideLandscapeLayout)) {
                            // 歌词全屏页面
                            LyricsScreen(
                                lyrics = lyrics,
                                rawLyrics = rawLyricsText,
                                rawTranslatedLyrics = rawTranslatedLyricsText,
                                rawPhoneticLyrics = rawPhoneticLyricsText,
                                lyricBlurEnabled = lyricBlurEnabled,
                                lyricBlurAmount = lyricBlurAmount,
                                lyricFontScales = lyricFontScales,
                                onEnterAlbum = onEnterAlbum,
                                onOpenCurrentArtist = openCurrentArtist,
                                onOpenCurrentPlaybackSource = onOpenCurrentPlaybackSource,
                                onLyricFontScaleChange = onLyricFontScaleChange,
                                onExitNowPlaying = onNavigateUp,
                                onNavigateBack = { onShowLyricsScreenChange(false) },
                                onSeekTo = onLyricSeek,
                                progressSeekEnabled = playbackProgressSeekEnabled,
                                advancedLyricsEnabled = advancedLyricsEnabled,
                                translatedLyrics = translatedLyrics,
                                phoneticLyrics = phoneticLyrics,
                                lyricSourceKey = currentLyricSourceKey,
                                secondaryLyricsResolved = secondaryLyricsResolved,
                                lyricOffsetMs = totalOffset,
                                showLyricTranslation = showLyricTranslation,
                                lyricTranslationUsePhonetic = lyricTranslationUsePhonetic,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedContentScope = this@AnimatedContent,
                                coverFlight = coverFlight,
                                offlineMode = offlineMode,
                                lyricsAdjustBehavior = lyricsAdjustBehavior,
                                coverArtwork = { modifier ->
                                    StableNowPlayingCoverImage(
                                        owner = coverOwner,
                                        coverUrl = coverSource.coverUrl,
                                        songKey = coverSource.songKey,
                                        context = context,
                                        coverRequestSizePx = NowPlayingCoverBitmapMaxDimensionPx,
                                        offlineMode = offlineMode,
                                        coverCacheKey = coverSource.cacheKey,
                                        contentDescription = coverSource.contentDescription,
                                        modifier = modifier,
                                        songKeyAliases = coverSource.songKeyAliases,
                                        clearCover = coverSource.clearCover
                                    )
                                }
                            )
                        } else {
                            // 播放页面
                            val lyricFontPage = resolveNowPlayingLyricFontPage(isLyricsMode || tabletLandscape)
                            val nowPlayingControlSize = resolveNowPlayingPageControlSize(
                                playbackControlLayoutPreferences, isLyricsMode
                            )
                            val nowPlayingTopActionButtonSize = nowPlayingControlSize.scaleButtonSize(48.dp)
                            val nowPlayingTopActionIconSize = nowPlayingControlSize.scaleIconSize(24.dp)
                            val nowPlayingTopBarHeight = maxOf(56.dp, nowPlayingTopActionButtonSize)
                            val secondaryControlButtonSize = nowPlayingControlSize.scaleButtonSize(
                                controlBaseSizes.secondaryButtonSize
                            )
                            val primaryControlButtonSize = nowPlayingControlSize.scaleButtonSize(
                                controlBaseSizes.primaryButtonSize
                            )
                            val controlButtonSpacing = controlBaseSizes.spacing * nowPlayingControlSize.scale
                            val nowPlayingToolbarIconSize = nowPlayingControlSize.scaleIconSize(
                                if (useWideLandscapeLayout) 22.dp else 20.dp
                            )
                            val nowPlayingMainControlIconSize = nowPlayingControlSize.scaleIconSize(controlBaseSizes.iconSize)
                            val nowPlayingToolbarMinimumTouchTarget = nowPlayingControlSize.scaleButtonSize(
                                PlaybackActionToolbarMinimumTouchTarget
                            )
                            val onTopBarNavigateUp: () -> Unit = when {
                                phoneLandscape -> onPhoneLandscapeBack ?: onNavigateUp
                                isLyricsMode -> { { onShowLyricsScreenChange(false) } }
                                else -> onNavigateUp
                            }
                            // 平板竖屏不再整页留左右边距：Coverflow 需要铺到屏幕边缘，
                            // 否则 Pager 比屏幕窄 40dp，封面滑到距边框 20dp 处就被裁，
                            // 看起来像两侧各压了一条遮挡。边距由顶栏/上半屏/迷你条各自补。
                            val horizontalPadding = when {
                                tabletPortrait -> 0.dp
                                isLandscape -> 16.dp
                                else -> 20.dp
                            }
                            val verticalPadding = if (isLandscape) 8.dp else 12.dp
                            // 手机横屏已隐藏状态栏（见 shouldHideNowPlayingStatusBar）：
                            // 顶部不再有可见系统栏，若继续吃 statusBars 内边距会把整页往下挤，
                            // 而且下滑唤出状态栏时内容还会跟着跳动，所以纵向只保留底部。
                            //
                            // 横向只吃「结束侧」：起始侧（挖孔在左时就是那一侧）不吃，
                            // 因为整页内缩会把固定宽度的封面列整体推开，看着就是「元素被向右挤」。
                            // 而封面本身离屏幕边缘还有 16dp 留白，实测已经越过挖孔安全区，
                            // 真正会压到挖孔的只有顶栏的返回键——那一处由顶栏自己单独避让
                            // （见 NowPlayingPhoneLandscape 里的 topBar）。挖孔在右时仍保留
                            // 结束侧内缩，右栏的时间轴/控件才不会钻到挖孔底下。
                            val contentWindowInsets = if (phoneLandscape) {
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.End + WindowInsetsSides.Bottom
                                )
                            } else {
                                WindowInsets.safeDrawing
                            }
                            var contentModifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(contentWindowInsets)
                                .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures { _, dragAmount -> if (dragAmount > 60) onNavigateUp() }
                                }
                            if (useWideLandscapeLayout) {
                                contentModifier = contentModifier.testTag(
                                    if (isLyricsMode) "nowPlayingLandscapeLyricsPage" else "nowPlayingLandscapeCoverPage"
                                )
                            }

                            // 手机横屏只剩整屏歌词页，不再提供左右滑动切页；
                            // 竖屏手机保留右滑进入歌词页；平板竖屏右侧已有内嵌歌词，不再切页
                            if (!useWideLandscapeLayout && !tabletPortrait && lyrics.isNotEmpty()) {
                                contentModifier = contentModifier.pointerInput(lyrics) {
                                    detectHorizontalDragGestures { _, dragAmount ->
                                        if (dragAmount < -20) onShowLyricsScreenChange(true)
                                    }
                                }
                            }

                            val mainPlaybackControls: @Composable () -> Unit = {
                                BoxWithConstraints(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val controlsLayout = resolveNowPlayingMainControlsLayout(
                                        availableWidth = maxWidth,
                                        secondaryButtonSize = secondaryControlButtonSize,
                                        primaryButtonSize = primaryControlButtonSize,
                                        preferredSpacing = controlButtonSpacing
                                    )
                                    val secondaryIconSize = (
                                            nowPlayingMainControlIconSize *
                                                    (controlsLayout.secondaryButtonSize.value /
                                                            secondaryControlButtonSize.value)
                                            ).coerceAtLeast(18.dp)
                                    val primaryIconSize = (
                                            nowPlayingMainControlIconSize *
                                                    (controlsLayout.primaryButtonSize.value /
                                                            primaryControlButtonSize.value)
                                            ).coerceAtLeast(18.dp)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(controlsLayout.spacing),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        HapticIconButton(
                                            onClick = { PlayerManager.setShuffle(!shuffleEnabled) },
                                            modifier = Modifier.size(controlsLayout.secondaryButtonSize)
                                        ) {
                                            Icon(
                                                Icons.Outlined.Shuffle,
                                                contentDescription = stringResource(CoreCommonR.string.player_shuffle),
                                                modifier = Modifier.size(secondaryIconSize),
                                                tint = if (shuffleEnabled) {
                                                    nowPlayingActiveIconColor.value
                                                } else {
                                                    LocalContentColor.current
                                                }
                                            )
                                        }

                                        HapticIconButton(
                                            onClick = { PlayerManager.previous() },
                                            enabled = lanControls.permissions.seek,
                                            modifier = Modifier
                                                .sharedElement(
                                                    rememberSharedContentState(
                                                        key = NowPlayingLyricsSharedTransitionElement.PREVIOUS.key
                                                    ),
                                                    animatedVisibilityScope = this@AnimatedContent,
                                                    boundsTransform = LocalNowPlayingLyricsBoundsTransform.current
                                                )
                                                .size(controlsLayout.secondaryButtonSize)
                                        ) {
                                            Icon(
                                                Icons.Outlined.SkipPrevious,
                                                contentDescription = stringResource(CoreCommonR.string.player_previous),
                                                modifier = Modifier.size(secondaryIconSize)
                                            )
                                        }

                                        HapticFilledIconButton(
                                            onClick = { PlayerManager.togglePlayPause() },
                                            enabled = !usbPlaybackPreparing && lanControls.permissions.playPause,
                                            modifier = Modifier
                                                .nowPlayingLongPress(toggleImmersiveMode)
                                                .sharedElement(
                                                    rememberSharedContentState(
                                                        key = NowPlayingLyricsSharedTransitionElement.PLAY.key
                                                    ),
                                                    animatedVisibilityScope = this@AnimatedContent,
                                                    boundsTransform = LocalNowPlayingLyricsBoundsTransform.current
                                                )
                                                .size(controlsLayout.primaryButtonSize)
                                        ) {
                                            PlaybackControlIndicator(
                                                isPlaying = isPlaybackControlPlaying,
                                                isPlaybackWaiting = isPlaybackWaiting,
                                                isAudioRouteMuted = isAudioRouteMuted,
                                                playContentDescription = stringResource(CoreCommonR.string.player_play),
                                                pauseContentDescription = stringResource(CoreCommonR.string.player_pause),
                                                restoreVolumeContentDescription = stringResource(CoreCommonR.string.player_restore_volume),
                                                waitingContentDescription = stringResource(CoreCommonR.string.player_waiting),
                                                modifier = Modifier.size(primaryIconSize),
                                                progressIndicatorSize = primaryIconSize
                                            )
                                        }

                                        HapticIconButton(
                                            onClick = { PlayerManager.next() },
                                            enabled = lanControls.permissions.seek,
                                            modifier = Modifier
                                                .sharedElement(
                                                    rememberSharedContentState(
                                                        key = NowPlayingLyricsSharedTransitionElement.NEXT.key
                                                    ),
                                                    animatedVisibilityScope = this@AnimatedContent,
                                                    boundsTransform = LocalNowPlayingLyricsBoundsTransform.current
                                                )
                                                .size(controlsLayout.secondaryButtonSize)
                                        ) {
                                            Icon(
                                                Icons.Outlined.SkipNext,
                                                contentDescription = stringResource(CoreCommonR.string.player_next),
                                                modifier = Modifier.size(secondaryIconSize)
                                            )
                                        }

                                        HapticIconButton(
                                            onClick = { PlayerManager.cycleRepeatMode() },
                                            modifier = Modifier.size(controlsLayout.secondaryButtonSize)
                                        ) {
                                            Icon(
                                                imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) {
                                                    Icons.Filled.RepeatOne
                                                } else {
                                                    Icons.Outlined.Repeat
                                                },
                                                contentDescription = stringResource(CoreCommonR.string.player_repeat),
                                                modifier = Modifier.size(secondaryIconSize),
                                                tint = if (repeatMode != Player.REPEAT_MODE_OFF) {
                                                    nowPlayingActiveIconColor.value
                                                } else {
                                                    LocalContentColor.current
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            val nowPlayingProgressSection: @Composable () -> Unit = {
                                NowPlayingProgressSection(
                                    songKey = currentSong?.stableKey(),
                                    durationMs = durationMs,
                                    lyrics = plainLyrics,
                                    lyricOffsetMs = totalOffset,
                                    isPlaying = isPlaying,
                                    isPlaybackWaiting = isPlaybackWaiting,
                                    playbackSpeed = playbackSoundState.speed,
                                    progressInfoPresentation = progressInfoPresentation,
                                    seekEnabled = playbackProgressSeekEnabled,
                                    activeContentColor = targetNowPlayingActiveIconColor,
                                    useWideLandscapeLayout = useWideLandscapeLayout,
                                    onPreviewPositionChange = { previewPositionOverrideMs = it },
                                    tabletLandscape = useWideLandscapeLayout && !phoneLandscape,
                                    progressRowModifier = Modifier
                                        .sharedBounds(
                                            rememberSharedContentState(
                                                key = NowPlayingLyricsSharedTransitionElement.PROGRESS.key
                                            ),
                                            animatedVisibilityScope = this@AnimatedContent,
                                            boundsTransform = LocalNowPlayingLyricsBoundsTransform.current,
                                            enter = LocalNowPlayingLyricsEnterTransition.current,
                                            exit = LocalNowPlayingLyricsExitTransition.current
                                        )
                                        .zIndex(1f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                )
                            }

                            val coverCommentAvailable = commentSource != null
                            val coverLyricsAvailable = lyrics.isNotEmpty()
                            val onFavoriteCover: () -> Unit = {
                                val song = currentSong
                                if (song != null) {
                                    val willFav = nextFavoriteStateAfterTap(isFavorite)
                                    launchWithLocalSyncWarning(
                                        song = song,
                                        actionLabel = CoreCommonR.string.favorite_add,
                                        warnForLocalSync = shouldConfirmFavoriteSync(song, willFav, context)
                                    ) {
                                        favOverride = willFav
                                        PlayerManager.toggleCurrentFavorite()
                                    }
                                }
                            }
                            val onCoverPreviewUnavailable: () -> Unit = {
                                screenScope.launch {
                                    snackbarHostState.showMemiSnackbar(
                                        composeResources.getString(CoreCommonR.string.cover_preview_unavailable)
                                    )
                                }
                            }
                            val onEmbeddedLyricClick: (LyricEntry) -> Unit = { entry ->
                                onLyricSeek(entry.startTimeMs)
                            }
                            val onEmbeddedLyricLongClick: (LyricEntry) -> Unit = { entry ->
                                lyricShareInitialLine = entry
                            }
                            val onCoverComment: () -> Unit = { showCommentSheet = true }
                            val onCoverMoreOptions: () -> Unit = {
                                startMoreOptionsWithLyricBehavior = false
                                showMoreOptions = true
                            }
                            val coverToolbarActions = NowPlayingCoverToolbarActions(
                                onQueue = { showQueueSheet = true },
                                onSleepTimer = { showSleepTimerDialog = true },
                                onVolume = { showVolumeSheet = true },
                                onLyrics = if (immersiveMode && !tabletLandscape) {
                                    { onShowLyricsScreenChange(!showLyricsScreen) }
                                } else resolveNowPlayingLyricsToolbarAction(
                                    lyricsAdjustBehavior = lyricsAdjustBehavior,
                                    onAdjust = {
                                        startMoreOptionsWithLyricBehavior = true
                                        showMoreOptions = true
                                    },
                                    onSwitchPage = { onShowLyricsScreenChange(!showLyricsScreen) }
                                ),
                                onAddToPlaylist = { showAddSheet = true },
                                lyricsVisible = !phoneLandscape && !tabletPortrait
                            )

                            val coverTopBar: @Composable () -> Unit = {
                                NowPlayingCoverTopBar(
                                    isFavorite = isFavorite,
                                    favoriteEnabled = localPlaylistsReady,
                                    commentAvailable = coverCommentAvailable,
                                    height = nowPlayingTopBarHeight,
                                    buttonSize = nowPlayingTopActionButtonSize,
                                    iconSize = nowPlayingTopActionIconSize,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this@AnimatedContent,
                                    onNavigateUp = onTopBarNavigateUp,
                                    onFavorite = onFavoriteCover,
                                    onComment = onCoverComment,
                                    onMoreOptions = onCoverMoreOptions,
                                    phoneLandscape = phoneLandscape
                                )
                            }
                            val coverBackBar: @Composable () -> Unit = {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(nowPlayingTopBarHeight),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    NowPlayingCoverBackButton(
                                        buttonSize = nowPlayingTopActionButtonSize,
                                        iconSize = nowPlayingTopActionIconSize,
                                        sharedTransitionScope = this@SharedTransitionLayout,
                                        animatedVisibilityScope = this@AnimatedContent,
                                        onNavigateUp = onPhoneLandscapeBack ?: onNavigateUp,
                                        phoneLandscape = true
                                    )
                                }
                            }
                            // 横屏顶栏只留一个「更多」，被撤掉的入口全部收进它的菜单里
                            val coverOverflowAction: @Composable () -> Unit = {
                                NowPlayingCoverOverflowAction(
                                    buttonSize = nowPlayingTopActionButtonSize,
                                    iconSize = nowPlayingTopActionIconSize,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this@AnimatedContent,
                                    actions = NowPlayingCoverOverflowActions(
                                        isFavorite = isFavorite,
                                        favoriteEnabled = localPlaylistsReady,
                                        commentAvailable = coverCommentAvailable,
                                        sleepTimerActive = sleepTimerState.isActive,
                                        lyricsAvailable = coverLyricsAvailable,
                                        lyricsShowing = isLyricsMode,
                                        onFavorite = onFavoriteCover,
                                        onComment = onCoverComment,
                                        onQueue = { showQueueSheet = true },
                                        onSleepTimer = { showSleepTimerDialog = true },
                                        onVolume = { showVolumeSheet = true },
                                        onLyrics = { onShowLyricsScreenChange(!showLyricsScreen) },
                                        onAddToPlaylist = { showAddSheet = true },
                                        onMoreOptions = onCoverMoreOptions,
                                        lyricsVisible = !phoneLandscape && !tabletPortrait
                                    )
                                )
                            }
                            val coverPanel: @Composable (Modifier, Dp?) -> Unit = { modifier, preferredSize ->
                                NowPlayingCoverPanel(
                                    owner = coverOwner,
                                    source = coverSource,
                                    song = currentSong,
                                    previewSessionKey = playbackSourceSongKey,
                                    offlineMode = offlineMode,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this@AnimatedContent,
                                    coverFlight = coverFlight,
                                    showSourceBadge = showCoverPageSourceBadge,
                                    animateSourceBadge = animateCoverPageSourceBadge,
                                    playbackSourceType = playbackSourceType,
                                    onPreviewUnavailable = onCoverPreviewUnavailable,
                                    modifier = modifier,
                                    preferredSize = preferredSize,
                                    // AUTO 档传 null，让封面自己按屏幕长宽比算；其余档是用户手动定的比例
                                    manualWidthFraction = playbackControlLayoutPreferences.coverScale.widthFraction
                                )
                            }
                            val portraitTrackIdentity: @Composable () -> Unit = {
                                NowPlayingTrackIdentity(
                                    display = resolveNowPlayingTrackDisplay(currentSong),
                                    visible = contentVisible,
                                    marqueeEnabled = nowPlayingSongTitleMarqueeEnabled,
                                    titleColor = targetNowPlayingColorScheme.onSurface,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this@AnimatedContent,
                                    onArtistClick = openCurrentArtist,
                                    layout = coverPagePresentation.trackIdentityLayout,
                                    mvSong = currentSong
                                )
                            }
                            val trackIdentity: @Composable (Boolean) -> Unit = { compact ->
                                NowPlayingTrackIdentity(
                                    display = resolveNowPlayingTrackDisplay(currentSong),
                                    visible = contentVisible,
                                    marqueeEnabled = nowPlayingSongTitleMarqueeEnabled,
                                    titleColor = targetNowPlayingColorScheme.onSurface,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this@AnimatedContent,
                                    onArtistClick = openCurrentArtist,
                                    layout = if (compact) {
                                        NowPlayingTrackIdentityLayout.Compact
                                    } else {
                                        NowPlayingTrackIdentityLayout.Expanded
                                    },
                                    mvSong = currentSong
                                )
                            }
                            val coverToolbar: @Composable (Boolean) -> Unit = { compactHeight ->
                                NowPlayingCoverActionToolbar(
                                    spec = resolveNowPlayingCoverToolbarLayoutSpec(
                                        wideLandscape = useWideLandscapeLayout,
                                        compactPortrait = useCompactPortraitLayout,
                                        dockEnabled = useNowPlayingToolbarDock,
                                        iconSize = nowPlayingToolbarIconSize,
                                        minimumTouchTarget = nowPlayingToolbarMinimumTouchTarget,
                                        compactHeight = compactHeight,
                                        lyricsAdjustBehavior = coverPagePresentation.lyricsAdjustBehavior
                                    ),
                                    status = NowPlayingCoverToolbarStatus(
                                        sleepTimerActive = sleepTimerState.isActive,
                                        lyricsAvailable = coverLyricsAvailable,
                                        lyricsShowing = isLyricsMode,
                                        activeColor = nowPlayingActiveIconColor.value
                                    ),
                                    actions = coverToolbarActions,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this@AnimatedContent
                                )
                            }
                            val embeddedLyricsVisible = shouldShowNowPlayingEmbeddedLyrics(
                                useWideLandscapeLayout, showCoverPageLyrics && !immersiveMode, coverLyricsAvailable
                            )
                            val embeddedLyricContent = buildNowPlayingSyncedLyricContent(
                                lyrics, secondaryPlainLyrics, showSecondaryLyrics,
                                usePhoneticTranslation, currentSong, totalOffset
                            )
                            val embeddedLyricStyle = NowPlayingEmbeddedLyricStyle(
                                fontScale = coverLyricFontScale,
                                translationFontScale = coverTranslationFontScale,
                                blurEnabled = lyricBlurEnabled,
                                blurAmount = lyricBlurAmount
                            )
                            val embeddedLyricPlayback = NowPlayingSyncedLyricPlayback(
                                positionFlow = PlayerManager.playbackPositionFlow,
                                previewPositionMs = previewPositionOverrideMs,
                                isPlaying = isPlaying,
                                speed = playbackSoundState.speed
                            )
                            val embeddedLyricActions = NowPlayingSyncedLyricActions(
                                onClick = onEmbeddedLyricClick,
                                onLongClick = onEmbeddedLyricLongClick
                            )

                            val portraitLeadingContent: @Composable ColumnScope.() -> Unit = {
                                Spacer(Modifier.height(coverPagePresentation.afterCoverSpacing))
                                key(coverPagePresentation.trackIdentityLayout) {
                                    portraitTrackIdentity()
                                }

                                NowPlayingLeadingProgress(
                                    nowPlayingProgressAtBottom,
                                    useWideLandscapeLayout,
                                    nowPlayingProgressSection
                                )
                                NowPlayingLeadingControls(
                                    nowPlayingControlsAtBottom,
                                    mainPlaybackControls
                                )
                            }
                            val portraitTrailingContent: @Composable ColumnScope.() -> Unit = {
                                NowPlayingTrailingControls(
                                    nowPlayingControlsAtBottom,
                                    nowPlayingProgressAtBottom,
                                    useWideLandscapeLayout,
                                    nowPlayingProgressSection,
                                    mainPlaybackControls
                                )
                                coverToolbar(false)
                            }

                            // 手机竖屏保留原来的控件顺序和封面歌词
                            val portraitMiddleContent: @Composable ColumnScope.() -> Unit = {
                                NowPlayingEmbeddedLyrics(
                                    visible = embeddedLyricsVisible,
                                    content = embeddedLyricContent,
                                    style = embeddedLyricStyle,
                                    playback = embeddedLyricPlayback,
                                    actions = embeddedLyricActions
                                )

                                // 置底偏好始终以可用内容区的底部为准
                                Spacer(modifier = Modifier.weight(1f))
                            }

                            if (useWideLandscapeLayout) {
                                val wideLyricsContent: @Composable (Boolean) -> Unit = { compactHeight ->
                                    NowPlayingWideLyrics(
                                        fullPage = isLyricsMode,
                                        compactHeight = compactHeight,
                                        phoneLandscape = phoneLandscape,
                                        availableWidth = windowWidthDp,
                                        content = NowPlayingWideLyricsContent(
                                            lyrics = lyrics,
                                            translatedLyrics = translatedLyrics,
                                            phoneticLyrics = phoneticLyrics,
                                            plainTranslatedLyrics = plainTranslatedLyrics,
                                            rawLyrics = rawLyricsText,
                                            rawTranslatedLyrics = rawTranslatedLyricsText,
                                            synced = embeddedLyricContent
                                        ),
                                        preferences = NowPlayingWideLyricsPreferences(
                                            advancedEnabled = advancedLyricsEnabled,
                                            showSecondary = showSecondaryLyrics,
                                            usePhonetic = usePhoneticTranslation,
                                            fontScales = lyricFontScales,
                                            blurEnabled = lyricBlurEnabled,
                                            blurAmount = lyricBlurAmount
                                        ),
                                        playback = embeddedLyricPlayback,
                                        lowPowerRendering = lowPowerLyricsRendering,
                                        actions = embeddedLyricActions,
                                        lyricLineAlignment = lyricLineAlignment,
                                        onSeekTo = onLyricSeek
                                    )
                                }
                                Box(modifier = contentModifier) {
                                    NowPlayingWideLayout(
                                        controlsAtBottom = nowPlayingControlsAtBottom,
                                        progressAtBottom = nowPlayingProgressAtBottom,
                                        topBar = if (phoneLandscape) coverBackBar else coverTopBar,
                                        cover = { modifier -> coverPanel(modifier, 420.dp) },
                                        identity = trackIdentity,
                                        progress = nowPlayingProgressSection,
                                        controls = mainPlaybackControls,
                                        toolbar = coverToolbar,
                                        lyrics = wideLyricsContent,
                                        modifier = Modifier.fillMaxSize(),
                                        phoneLandscape = phoneLandscape,
                                        phoneTopActions = coverOverflowAction
                                    )
                                }
                            } else if (tabletPortrait) {
                                // 平板竖屏：上半屏唱片 + 歌词，下半屏 Coverflow + 迷你播放条。
                                // 横屏仍走上面的 NowPlayingWideLayout 左右分栏。
                                Column(
                                    modifier = contentModifier
                                        .fillMaxSize()
                                        // 刻意不在外层留左右 padding：Coverflow 要一直铺到屏幕边缘。
                                        // 否则 Pager 比屏幕窄 40dp，封面滑到距边框 20dp 处就被裁，
                                        // 看上去像两侧各压了一条遮挡。
                                        // 需要边距的元素（顶栏、上半屏、迷你条）各自加 padding。
                                        // 沿用原平板竖屏布局的标签，UI 测试据此判定版式
                                        .testTag("nowPlayingTabletPortraitLayout")
                                ) {
                                    Box(Modifier.padding(horizontal = 20.dp)) { coverTopBar() }
                                    // 上半屏：黑胶放大贴左上、向左探出屏幕，歌词取与黑胶同高的范围。
                                    // 歌名、歌手和控件按钮按需求隐去，只留迷你条负责播放控制。
                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .weight(1.06f)
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp)
                                            // 整体略下移，与顶栏拉开一点呼吸感
                                            .padding(top = 8.dp)
                                    ) {
                                        // 直径取「可用高度」与「宽度的 60%」较小者：
                                        // 尽量大，又不至于把右侧歌词压住
                                        val discSize = minOf(maxHeight * 0.99f, maxWidth * 0.60f)
                                        NowPlayingVinylDisc(
                                            song = deferUntilCoverflowSettles(
                                                currentSong?.stableKey(),
                                                currentSong
                                            ),
                                            isPlaying = isPlaying,
                                            modifier = Modifier
                                                .size(discSize)
                                                .align(Alignment.TopStart)
                                                // 向左探出屏幕，超出部分由屏幕自然裁掉
                                                .offset(x = -discSize * 0.24f)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                // 55% 宽度让歌词起点越过上半屏中线，
                                                // 黑胶同步左移后两者右缘刚好不打架
                                                .fillMaxWidth(0.55f)
                                                .height(discSize)
                                        ) {
                                            if (embeddedLyricsVisible) {
                                                NowPlayingEmbeddedLyricsContent(
                                                    content = deferUntilCoverflowSettles(
                                                        currentSong?.stableKey(),
                                                        embeddedLyricContent
                                                    ),
                                                    style = embeddedLyricStyle,
                                                    playback = embeddedLyricPlayback,
                                                    actions = embeddedLyricActions,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(0.98f)
                                            .fillMaxWidth()
                                    ) {
                                        NowPlayingTabletCoverflow()
                                        Spacer(Modifier.height(10.dp))
                                        Box(Modifier.padding(horizontal = 20.dp)) {
                                            NowPlayingCompactTransportBar(
                                                title = currentSong?.name.orEmpty(),
                                                artist = currentSong?.artist.orEmpty(),
                                                isPlaying = isPlaying,
                                                onPrevious = { PlayerManager.previous() },
                                                onPlayPause = { PlayerManager.togglePlayPause() },
                                                onNext = { PlayerManager.next() }
                                            )
                                        }
                                        // 迷你条整体上移，底部留白
                                        Spacer(Modifier.height(32.dp))
                                    }
                                }
                            } else if (immersiveMode || useCompactPortraitLayout) {
                                NowPlayingImmersivePortraitLayout(
                                    modifier = contentModifier,
                                    beforeCoverSpacing = coverPagePresentation.beforeCoverSpacing,
                                    topBar = coverTopBar,
                                    cover = { coverPanel(Modifier, coverPagePresentation.preferredCoverSize) },
                                    leadingContent = portraitLeadingContent,
                                    trailingContent = portraitTrailingContent
                                )
                            } else {
                                NowPlayingPhonePortraitLayout(
                                    modifier = contentModifier,
                                    beforeCoverSpacing = coverPagePresentation.beforeCoverSpacing,
                                    topBar = coverTopBar,
                                    cover = { coverPanel(Modifier, NowPlayingParentSizedCover) },
                                    leadingContent = portraitLeadingContent,
                                    middleContent = portraitMiddleContent,
                                    trailingContent = portraitTrailingContent
                                )
                            }

                            if (showMoreOptions && currentSong != null) {
                                MoreOptionsSheet(
                                    viewModel = nowPlayingViewModel,
                                    originalSong = currentSong!!,
                                    queue = displayedQueue,
                                    lyricContent = MoreOptionsLyricContent(
                                        lyrics = lyrics,
                                        translatedLyrics = translatedLyrics,
                                        romanizedLyrics = phoneticLyrics,
                                        hasTranslation = hasTranslation,
                                        hasPhonetic = phoneticLyrics.any { it.text.isNotBlank() }
                                    ),
                                    navigation = MoreOptionsSheetNavigation(
                                        onDismiss = { showMoreOptions = false },
                                        onShowSongDetails = { detailSong = it },
                                        onEnterAlbum = onEnterAlbum,
                                        onNavigateUp = onNavigateUp,
                                        onShowQualitySwitch = { showQualitySwitchDialog = true },
                                        startWithLyricBehavior = startMoreOptionsWithLyricBehavior,
                                        onEnterArtist = onEnterArtist,
                                        onEnterPlaylist = onEnterPlaylist,
                                        // 更多面板已收起，这里直接打开原生评论面板。
                                        onOpenComments = { showCommentSheet = true }
                                    ),
                                    snackbarHostState = snackbarHostState,
                                    fontSettings = MoreOptionsFontSettings(
                                            page = lyricFontPage,
                                        scales = lyricFontScales,
                                        onChange = onLyricFontScaleChange
                                    ),
                                    biliClient = AppContainer.biliClient,
                                    currentPlaybackAudioInfo = currentPlaybackAudioInfo,
                                    offlineMode = offlineMode
                                )
                            }
                        }

                        if (showVolumeSheet) {
                            PlaybackOutputSheet(onDismiss = { showVolumeSheet = false })
                        }

                        if (artistPickerCandidates.isNotEmpty()) {
                            NeteaseArtistPickerSheet(
                                artists = artistPickerCandidates,
                                onDismiss = { artistPickerCandidates = emptyList() },
                                onSelect = { artist ->
                                    artistPickerCandidates = emptyList()
                                    openResolvedArtist(artist)
                                }
                            )
                        }

                        if (youtubeCreatorPickerCandidates.isNotEmpty()) {
                            YouTubeMusicCreatorPickerSheet(
                                creators = youtubeCreatorPickerCandidates,
                                onDismiss = { youtubeCreatorPickerCandidates = emptyList() },
                                onSelect = { creator ->
                                    youtubeCreatorPickerCandidates = emptyList()
                                    openResolvedYouTubeCreator(creator)
                                }
                            )
                        }

                        // 播放队列弹窗
                        if (showQueueSheet) {
                            NowPlayingQueueSheet(
                                displayedQueueItems = displayedQueueItems,
                                currentIndexInDisplay = currentIndexInDisplay,
                                offlineMode = offlineMode,
                                allowQueueReorder = playbackProgressSeekEnabled,
                                onDismissRequest = { showQueueSheet = false },
                                onOpenCurrentPlaybackSource = onOpenCurrentPlaybackSource,
                                exportFeedback = QueueExportFeedback(screenScope, snackbarHostState)
                            )
                        }

                        // 评论弹窗 (只新增入口与弹窗, 不改动原有播放 UI)
                        if (showCommentSheet && commentSource != null) {
                            CommentSheet(
                                source = commentSource,
                                offlineMode = offlineMode,
                                onDismissRequest = { showCommentSheet = false }
                            )
                        }

                        if (showQualitySwitchDialog && currentPlaybackAudioInfo != null) {
                            NowPlayingQualityOptionsDialog(
                                title = stringResource(CoreCommonR.string.nowplaying_quality_switch_title),
                                selectedKey = currentPlaybackAudioInfo
                                    ?.source
                                    ?.let(preferredQualityKeys::forSource)
                                    ?: currentPlaybackAudioInfo?.qualityKey,
                                options = currentPlaybackAudioInfo?.qualityOptions.orEmpty(),
                                onDismiss = { showQualitySwitchDialog = false },
                                onSelect = { option ->
                                    PlayerManager.changeCurrentPlaybackQuality(option.key)
                                    showQualitySwitchDialog = false
                                }
                            )
                        }

                        if (showAddSheet) {
                            val selectablePlaylists = remember(playlists, context) {
                                playlists.filterNot { LocalFilesPlaylist.isSystemPlaylist(it, context) }
                            }
                            ModalBottomSheet(
                                // Mochi 连续圆角，跟标签栏/对话框同一套轮廓
                                shape = MochiRoundedRectangle(28.dp),
                                onDismissRequest = { showAddSheet = false },
                                sheetState = addSheetState,
                                sheetGesturesEnabled = false
                            ) {
                                LazyColumn(modifier = Modifier.bottomSheetScrollGuard()) {
                                    itemsIndexed(
                                        items = selectablePlaylists,
                                        key = { _, pl -> pl.id },
                                        contentType = { _, _ -> "playlist_option" }
                                    ) { _, pl ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    launchWithLocalSyncWarning(
                                                        song = currentSong,
                                                        actionLabel = CoreCommonR.string.playlist_add_to,
                                                        warnForLocalSync = !FavoritesPlaylist.isSystemPlaylist(pl, context) ||
                                                            shouldConfirmFavoriteSync(currentSong, adding = true, context = context)
                                                    ) {
                                                        PlayerManager.addCurrentToPlaylist(pl.id)
                                                        showAddSheet = false
                                                    }
                                                }
                                                .padding(horizontal = 24.dp, vertical = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(pl.name, style = MaterialTheme.typography.bodyLarge)
                                            Spacer(modifier = Modifier.weight(1f))
                                            Text(
                                                pluralStringResource(
                                                    AppR.plurals.nowplaying_song_count_format,
                                                    pl.songs.size,
                                                    pl.songs.size
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                        }

                        // 睡眠定时器对话框
                        if (showSleepTimerDialog) {
                            SleepTimerDialog(
                                onDismiss = { showSleepTimerDialog = false }
                            )
                        }

                        detailSong?.let { song ->
                            LocalSongDetailsDialog(
                                song = song,
                                onDismiss = { detailSong = null }
                            )
                        }

                        pendingSyncConfirmAction?.let { action ->
                            LocalSongSyncConfirmDialog(
                                actionLabel = stringResource(pendingSyncConfirmLabel),
                                onConfirm = {
                                    pendingSyncConfirmAction = null
                                    action()
                                },
                                onDismiss = {
                                    pendingSyncConfirmAction = null
                                }
                            )
                        }
                    }
                    NeteaseCollectionFeedbackHost(nowPlayingViewModel.neteaseCollectionFeedback, snackbarHostState, showMoreOptions)
                    if (coverFlight != null) {
                        NowPlayingLyricsCoverFlightLayer(coverFlight) { modifier ->
                            PassiveNowPlayingCoverImage(coverOwner, coverSource, modifier, coverFlight)
                        }
                    }
                }
            }
        }
    }
}
