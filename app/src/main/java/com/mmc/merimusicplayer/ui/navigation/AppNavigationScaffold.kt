package com.mmc.merimusicplayer.ui.navigation

import com.mmc.merimusicplayer.ui.theme.MemiDesign
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.layout.boundsInWindow
import android.content.res.Resources
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import ui.feice.mochi.anim.mochiSpring
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.core.download.processing.ManagedLibraryProcessingCoordinator
import com.mmc.merimusicplayer.core.download.ManagedDownloadStorage
import com.mmc.merimusicplayer.core.player.PlayerManager
import com.mmc.merimusicplayer.data.local.media.displayArtist
import com.mmc.merimusicplayer.data.local.media.displayName
import com.mmc.merimusicplayer.navigation.Destinations
import com.mmc.merimusicplayer.ui.component.navigation.MemiBottomBar
import com.mmc.merimusicplayer.ui.component.navigation.resolveBottomBarSelectionAlpha
import com.mmc.merimusicplayer.ui.component.playback.MemiMiniPlayer
import com.mmc.merimusicplayer.ui.component.playback.MemiMiniPlayerDefaults
import com.mmc.merimusicplayer.ui.component.playback.MiniPlayerTabletControls
import com.mmc.merimusicplayer.ui.component.playback.resolvePlaybackWaiting
import com.mmc.merimusicplayer.util.platform.PHONE_SMALLEST_SCREEN_WIDTH_DP
import com.mmc.merimusicplayer.ui.effect.glass.LocalAdvancedGlassBackdrops
import com.mmc.merimusicplayer.ui.effect.glass.captureAdvancedGlassBackdrop
import com.mmc.merimusicplayer.ui.feedback.AppFeedbackHostEffect
import com.mmc.merimusicplayer.ui.feedback.MemiSnackbarHost
import com.mmc.merimusicplayer.ui.util.hasKnownEmptyLocalCover
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.ui.BottomBarLayoutInsets
import com.mmc.merimusicplayer.ui.banner.MANAGED_LIBRARY_PROCESSING_DRAG_THRESHOLD
import com.mmc.merimusicplayer.ui.banner.MANAGED_LIBRARY_PROCESSING_REVEAL_EDGE
import com.mmc.merimusicplayer.ui.banner.MANAGED_LIBRARY_PROCESSING_Z_INDEX
import com.mmc.merimusicplayer.ui.MINI_PLAYER_OVERLAY_Z_INDEX
import com.mmc.merimusicplayer.ui.banner.ManagedLibraryProcessingBanner
import com.mmc.merimusicplayer.ui.banner.OfflineModeBottomBanner
import com.mmc.merimusicplayer.ui.banner.AppManagedProcessingBannerOwner
import com.mmc.merimusicplayer.ui.banner.AppManagedProcessingBannerPresentation
import com.mmc.merimusicplayer.ui.banner.managedProcessingRevealGesture

internal data class AppBottomBarPresentation(
    val items: List<Pair<Destinations, ImageVector>>,
    val currentDestination: NavDestination?,
    val showNowPlaying: Boolean,
    val offlineMode: Boolean,
    val alwaysUseNewTabStyle: Boolean,
    val backgroundImageUri: String?,
    /** 底栏是否与迷你播放条同宽、左右齐边（设置里的「底栏与播放条对齐」） */
    val alignWithMiniPlayer: Boolean = true
) {
    val hasCustomBackground: Boolean get() = backgroundImageUri != null
}

internal data class AppMiniPlayerPresentation(
    val song: SongItem?,
    val coverUrl: String?,
    val visualCoverUrl: String?,
    val songVisualKey: String?,
    val visualCoverSongKey: String?,
    val enableBlur: Boolean
) {
    val hasSong: Boolean get() = song != null

    fun title(resources: Resources): String =
        if (song == null) resources.getString(CoreCommonR.string.nowplaying_no_playback) else song.displayName()

    fun artist(): String = if (song == null) "" else song.displayArtist()
}

internal fun shouldShowMiniPlayer(hasSong: Boolean, showNowPlaying: Boolean): Boolean =
    hasSong && !showNowPlaying

internal fun shouldSuppressPlaybackNavigation(
    playbackOpen: Boolean,
    backGestureRevealing: Boolean = false
): Boolean =
    // 底栏和迷你播放器与播放页退出同步恢复，避免两段动画串联等待
    !backGestureRevealing && playbackOpen

internal fun playbackSourceNavigationAction(
    sourceRoute: String?,
    navigate: (String) -> Unit
): (() -> Unit)? = sourceRoute?.let { route -> { navigate(route) } }

internal fun reservedMiniPlayerHeight(hasSong: Boolean, showNowPlaying: Boolean, smallestScreenWidthDp: Int) =
    if (shouldShowMiniPlayer(hasSong, showNowPlaying)) {
        if (smallestScreenWidthDp >= PHONE_SMALLEST_SCREEN_WIDTH_DP) {
            MemiMiniPlayerDefaults.TabletHeight
        } else MemiMiniPlayerDefaults.Height
    } else 0.dp

internal fun appSnackbarStartInset(useNavigationRail: Boolean, playbackOverlayVisible: Boolean) =
    if (useNavigationRail && !playbackOverlayVisible) AppNavigationRailWidth else 0.dp

private fun positiveBottomBarHeight(nextHeight: Int, previousHeight: Int): Int =
    if (nextHeight > 0) nextHeight else previousHeight

@Composable
internal fun AppNavigationScaffold(
    bottomBar: AppBottomBarPresentation,
    miniPlayer: AppMiniPlayerPresentation,
    baseBlurRequested: Boolean,
    snackbarHostState: SnackbarHostState,
    onMainTabSelected: (String) -> Unit,
    onExpandNowPlaying: () -> Unit,
    onOpenCurrentPlaybackSource: (() -> Unit)? = null,
    content: @Composable (BottomBarLayoutInsets) -> Unit
) {
    val configuration = LocalConfiguration.current
    val dragBoundsOwner = remember { AppDragBoundsOwner() }
    val yieldsToIme = cleanFloatingChromeYieldsToIme()
    val miniPlayerReservesSpace = miniPlayer.hasSong && !yieldsToIme
    val reservedMiniPlayerHeight = reservedMiniPlayerHeight(
        miniPlayerReservesSpace,
        bottomBar.showNowPlaying,
        configuration.smallestScreenWidthDp
    )
    CompositionLocalProvider(LocalMiniPlayerHeight provides reservedMiniPlayerHeight) {
        AppFeedbackHostEffect(snackbarHostState)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val useNavigationRail = shouldUseAppNavigationRail(configuration.smallestScreenWidthDp, maxWidth)
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                snackbarHost = {
                    MemiSnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(
                            start = appSnackbarStartInset(useNavigationRail, bottomBar.showNowPlaying)
                        ),
                        bottomPadding = LocalMiniPlayerHeight.current
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        AppScaffoldBottomBar(
                            bottomBar = bottomBar,
                            yieldsToIme = yieldsToIme,
                            onMainTabSelected = onMainTabSelected,
                            onTabBarBoundsChanged = dragBoundsOwner::updateTabBarBounds
                        )
                    }
                }
            ) { innerPadding ->
                // pages keep their bottom reserve while Now Playing covers them; dropping it made a
                // list scrolled to its end jump as the player opened
                val pageReservedMiniPlayerHeight = reservedMiniPlayerHeight(
                    miniPlayerReservesSpace,
                    showNowPlaying = false,
                    configuration.smallestScreenWidthDp
                )
                val layoutInsets = resolveAppNavigationLayoutInsets(
                    useNavigationRail = useNavigationRail,
                    baseBlurRequested = baseBlurRequested,
                    bottomBarInset = innerPadding.calculateBottomPadding().coerceAtLeast(0.dp),
                    reservedMiniPlayerHeight = pageReservedMiniPlayerHeight
                )
                // 让拖拽手势按需读取坐标，避免底栏进出场时逐帧重组歌单
                val hasSong by rememberUpdatedState(miniPlayer.hasSong)
                val controlsHidden by rememberUpdatedState(bottomBar.showNowPlaying || yieldsToIme)
                val dragBounds = remember(dragBoundsOwner, useNavigationRail) {
                    derivedStateOf {
                        val bounds = dragBoundsOwner.visibleBounds(hasSong, controlsHidden)
                        if (useNavigationRail) bounds.copy(bottomTabBar = null) else bounds
                    }
                }
                CompositionLocalProvider(
                    LocalMiniPlayerHeight provides layoutInsets.screenBottomInset,
                    LocalAppDragBounds provides dragBounds
                ) {
                    AppAdaptiveNavigationContent(
                        useNavigationRail = useNavigationRail,
                        showNowPlaying = bottomBar.showNowPlaying,
                        offlineMode = bottomBar.offlineMode,
                        railContent = { AppNavigationRail(bottomBar, onMainTabSelected) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        AppManagedProcessingLayer(
                            layoutInsets = layoutInsets,
                            miniPlayer = miniPlayer,
                            showNowPlaying = bottomBar.showNowPlaying,
                            offlineMode = bottomBar.offlineMode,
                            onExpandNowPlaying = onExpandNowPlaying,
                            onOpenCurrentPlaybackSource = onOpenCurrentPlaybackSource,
                            onMiniPlayerBoundsChanged = dragBoundsOwner::updateMiniPlayerBounds,
                            content = content
                        )
                    }
                }
            }
        }
    }
}

/**
 * The clean floating tab bar and mini player sit over a fullscreen glass backdrop; when the IME
 * resizes the window they would ride above the keyboard with a stale blur region, so they step
 * aside until it closes, like iOS does.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun cleanFloatingChromeYieldsToIme(): Boolean =
    MemiDesign.isClean && WindowInsets.isImeVisible

@Composable
private fun floatingPlaybackChromeVisible(requested: Boolean): Boolean =
    shouldShowFloatingPlaybackChrome(requested, cleanFloatingChromeYieldsToIme())

internal fun shouldShowFloatingPlaybackChrome(requested: Boolean, yieldsToIme: Boolean): Boolean =
    requested && !yieldsToIme

private fun bottomBarVisibilityTarget(visible: Boolean): Float =
    if (visible) 1f else 0f

private fun bottomBarVisibilityDuration(visible: Boolean): Int =
    // 隐藏(打开播放页)原来只有 220ms, 比播放页入场(350/400)快太多, tab 会先"飞"走;
    // 拉到 300ms 让它跟画面主体一起收
    if (visible) 280 else 300

private fun Modifier.collapseBottomBarSlot(collapsed: Boolean): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    // 保留自然测量和动画实例，只释放隐藏chrome占用的Scaffold槽位
    layout(placeable.width, if (collapsed) 0 else placeable.height) {
        placeable.placeRelative(0, 0)
    }
}

@Composable
private fun AppScaffoldBottomBar(
    bottomBar: AppBottomBarPresentation,
    yieldsToIme: Boolean,
    onMainTabSelected: (String) -> Unit,
    onTabBarBoundsChanged: (Rect) -> Unit
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val tabInsets = NavigationBarDefaults.windowInsets
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    var navigationBarHeightPx by remember { mutableIntStateOf(0) }
    val barVisible = shouldShowFloatingPlaybackChrome(!bottomBar.showNowPlaying, yieldsToIme)
    val visibilityProgress by animateFloatAsState(
        targetValue = bottomBarVisibilityTarget(barVisible),
        animationSpec = tween(
            durationMillis = bottomBarVisibilityDuration(barVisible),
            easing = FastOutSlowInEasing
        ),
        label = "bottom_bar_visibility"
    )
    val selectAlpha = resolveBottomBarSelectionAlpha(
        hasCustomBackground = bottomBar.hasCustomBackground,
        alwaysUseNewTabStyle = bottomBar.alwaysUseNewTabStyle
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .collapseBottomBarSlot(yieldsToIme)
            .onGloballyPositioned { coordinates ->
                if (!yieldsToIme) {
                    // 拖拽目标使用未位移的槽位，避免IME关闭时入场动画的空边界覆盖目标
                    val slotBounds = coordinates.boundsInRoot()
                    val navigationBounds = slotBounds.copy(
                        top = (slotBounds.bottom - navigationBarHeightPx).coerceAtLeast(slotBounds.top)
                    )
                    onTabBarBoundsChanged(
                        resolveBottomTabDragBounds(
                            navigationBounds,
                            tabInsets.getLeft(density, layoutDirection),
                            tabInsets.getRight(density, layoutDirection),
                            tabInsets.getBottom(density)
                        )
                    )
                }
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { size ->
                    bottomBarHeightPx = positiveBottomBarHeight(size.height, bottomBarHeightPx)
                }
                .graphicsLayer {
                    translationY = (1f - visibilityProgress) * bottomBarHeightPx.toFloat()
                    alpha = visibilityProgress
                }
        ) {
            AnimatedVisibility(visible = bottomBar.offlineMode) {
                OfflineModeBottomBanner()
            }
            MemiBottomBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appBottomNavigation")
                    .onSizeChanged { navigationBarHeightPx = it.height },
                selectAlpha = selectAlpha,
                alignWithMiniPlayer = bottomBar.alignWithMiniPlayer,
                items = bottomBar.items,
                currentDestination = bottomBar.currentDestination,
                onItemSelected = { onMainTabSelected(it.route) }
            )
        }
    }
}

@Composable
private fun rememberManagedProcessingBannerSession(): Pair<
        AppManagedProcessingBannerOwner,
        AppManagedProcessingBannerPresentation
> {
    val currentState by ManagedLibraryProcessingCoordinator.state.collectAsStateWithLifecycle()
    val currentProgress by ManagedDownloadStorage.migrationProgressFlow.collectAsStateWithLifecycle()
    val collapsedState = rememberSaveable { mutableStateOf(false) }
    val owner = remember(collapsedState) { AppManagedProcessingBannerOwner(collapsedState) }
    LaunchedEffect(currentState, currentProgress) {
        owner.observe(currentState, currentProgress)
    }
    LaunchedEffect(currentState.operationId) {
        owner.onOperationChanged(currentState)
    }
    return owner to owner.presentation(currentState, currentProgress)
}

@Composable
private fun AppManagedProcessingLayer(
    layoutInsets: BottomBarLayoutInsets,
    miniPlayer: AppMiniPlayerPresentation,
    showNowPlaying: Boolean,
    offlineMode: Boolean,
    onExpandNowPlaying: () -> Unit,
    onOpenCurrentPlaybackSource: (() -> Unit)?,
    onMiniPlayerBoundsChanged: (Rect) -> Unit,
    content: @Composable (BottomBarLayoutInsets) -> Unit
) {
    val (owner, presentation) = rememberManagedProcessingBannerSession()
    val backdrops = LocalAdvancedGlassBackdrops.current
    val contentCaptureModifier = if (backdrops == null) {
        Modifier
    } else {
        Modifier.captureAdvancedGlassBackdrop(backdrops.content)
    }
    val edgePx = with(LocalDensity.current) { MANAGED_LIBRARY_PROCESSING_REVEAL_EDGE.toPx() }
    val thresholdPx = with(LocalDensity.current) { MANAGED_LIBRARY_PROCESSING_DRAG_THRESHOLD.toPx() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = layoutInsets.navContentBottomPadding)
            .clipToBounds()
            .managedProcessingRevealGesture(
                collapsed = presentation.revealGestureEnabled,
                edgePx = edgePx,
                thresholdPx = thresholdPx,
                onExpand = owner::expand
            )
    ) {
        AppManagedProcessingBanner(presentation, owner::collapse)
        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
            // 页面和拖拽歌曲一起进入底栏模糊取样，播放器自身保持在取样层外
            AppDragOverlayHost(modifier = Modifier.fillMaxSize().then(contentCaptureModifier)) {
                content(layoutInsets)
            }
            AppMiniPlayerOverlay(
                miniPlayer = miniPlayer,
                showNowPlaying = showNowPlaying,
                offlineMode = offlineMode,
                bottomPadding = layoutInsets.miniPlayerBottomPadding,
                onExpandNowPlaying = onExpandNowPlaying,
                onOpenCurrentPlaybackSource = onOpenCurrentPlaybackSource,
                onBoundsChanged = onMiniPlayerBoundsChanged
            )
        }
    }
}

private fun managedProcessingBannerEnterTransition() =
    fadeIn(animationSpec = tween(durationMillis = 180)) +
        slideInVertically(
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            initialOffsetY = { -it / 2 }
        ) +
        expandVertically(
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Top
        )

private fun managedProcessingBannerExitTransition() =
    fadeOut(animationSpec = tween(durationMillis = 160)) +
        slideOutVertically(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            targetOffsetY = { -it / 2 }
        ) +
        shrinkVertically(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Top
        )

@Composable
private fun BoxScope.AppManagedProcessingBanner(
    presentation: AppManagedProcessingBannerPresentation,
    onCollapsedChange: (Boolean) -> Unit
) {
    AnimatedVisibility(
        visible = presentation.visible,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .zIndex(MANAGED_LIBRARY_PROCESSING_Z_INDEX),
        enter = managedProcessingBannerEnterTransition(),
        exit = managedProcessingBannerExitTransition()
    ) {
        ManagedLibraryProcessingBanner(
            state = presentation.state,
            migrationProgress = presentation.progress,
            modifier = Modifier,
            interactive = presentation.visible,
            onCollapsedChange = onCollapsedChange
        )
    }
}

private data class AppMiniPlayerPlaybackControls(
    val playbackRequested: Boolean,
    val playing: Boolean,
    val usbPreparing: Boolean,
    val routeMuted: Boolean
)

@Composable
private fun rememberMiniPlayerPlaybackControls(): AppMiniPlayerPlaybackControls {
    val playbackRequested by PlayerManager.playbackControlPlayingFlow.collectAsStateWithLifecycle()
    val playing by PlayerManager.isPlayingFlow.collectAsStateWithLifecycle()
    val usbPreparing by PlayerManager.usbExclusivePlaybackPreparingFlow.collectAsStateWithLifecycle()
    val routeMuted by PlayerManager.audioRouteMuteSuppressedFlow.collectAsStateWithLifecycle()
    return AppMiniPlayerPlaybackControls(
        playbackRequested = playbackRequested,
        playing = playing,
        usbPreparing = usbPreparing,
        routeMuted = routeMuted
    )
}

@Composable
private fun rememberAdaptiveMiniPlayerActions(
    visible: Boolean,
    offlineMode: Boolean,
    onOpenCurrentPlaybackSource: (() -> Unit)?
): MiniPlayerTabletControls? {
    if (LocalConfiguration.current.smallestScreenWidthDp < PHONE_SMALLEST_SCREEN_WIDTH_DP) {
        return null
    }
    return rememberMiniPlayerTabletActions(
        visible = visible,
        offlineMode = offlineMode,
        onOpenCurrentPlaybackSource = onOpenCurrentPlaybackSource
    )
}

@Composable
private fun AppMiniPlayerOverlay(
    miniPlayer: AppMiniPlayerPresentation,
    showNowPlaying: Boolean,
    offlineMode: Boolean,
    bottomPadding: Dp,
    onExpandNowPlaying: () -> Unit,
    onOpenCurrentPlaybackSource: (() -> Unit)?,
    onBoundsChanged: (Rect) -> Unit
) {
    val controls = rememberMiniPlayerPlaybackControls()
    val lanControls = com.mmc.merimusicplayer.ui.component.playback.lan.rememberLanPlaybackControls()
    val resources = LocalResources.current
    val miniPlayerVisible = floatingPlaybackChromeVisible(
        requested = shouldShowMiniPlayer(miniPlayer.hasSong, showNowPlaying)
    )
    val tabletControls = rememberAdaptiveMiniPlayerActions(
        visible = miniPlayerVisible,
        offlineMode = offlineMode,
        onOpenCurrentPlaybackSource = onOpenCurrentPlaybackSource
    )
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = miniPlayerVisible,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = bottomPadding)
                .zIndex(MINI_PLAYER_OVERLAY_Z_INDEX),
            // 迷你播放器是「一放歌就跳出来」的东西，用 Mochi 弹簧替掉线性 tween：
            // 上来时轻微过冲一下再落定，收起时临界阻尼不弹（收的时候再弹会显得零件在晃）
            enter = slideInVertically(
                animationSpec = mochiSpring<IntOffset>(
                    durationMillis = 420,
                    bounce = 0.22
                ),
                initialOffsetY = { it / 2 }
            ) + fadeIn(animationSpec = tween(durationMillis = 160)),
            exit = slideOutVertically(
                animationSpec = mochiSpring<IntOffset>(
                    durationMillis = 300,
                    bounce = 0.0
                ),
                targetOffsetY = { it / 2 }
            ) + fadeOut(animationSpec = tween(durationMillis = 120))
        ) {
            MemiMiniPlayer(
                title = miniPlayer.title(resources),
                artist = miniPlayer.artist(),
                coverUrl = miniPlayer.coverUrl,
                visualCoverUrl = miniPlayer.visualCoverUrl,
                coverIdentityKey = miniPlayer.songVisualKey,
                visualCoverIdentityKey = miniPlayer.visualCoverSongKey,
                hasCurrentSong = miniPlayer.hasSong,
                clearCover = miniPlayer.song.hasKnownEmptyLocalCover(),
                isPlaying = controls.playbackRequested,
                playPauseEnabled = !controls.usbPreparing && lanControls.permissions.playPause,
                skipEnabled = lanControls.permissions.seek,
                modifier = Modifier.testTag("appMiniPlayer")
                    .onGloballyPositioned { coordinates ->
                        onBoundsChanged(coordinates.boundsInRoot())
                    },
                onPlayPause = { PlayerManager.togglePlayPause() },
                onPrevious = { PlayerManager.previous() },
                onNext = { PlayerManager.next() },
                onExpand = onExpandNowPlaying,
                enableBlur = miniPlayer.enableBlur,
                offlineMode = offlineMode,
                isPlaybackWaiting = resolvePlaybackWaiting(
                    playbackRequested = controls.playbackRequested,
                    isPlaying = controls.playing,
                    usbPlaybackPreparing = controls.usbPreparing,
                    lanPreparing = lanControls.preparing
                ),
                isAudioRouteMuted = controls.routeMuted,
                tabletControls = tabletControls
            )
        }
    }
}
