package com.mmc.merimusicplayer.ui.screen.nowplaying

/*
 * MEMI 輕音 - 平板竖屏「上下分区」播放页的三个基础组件
 *
 * 上半屏用唱片 + 歌词，下半屏是 Coverflow 封面流加一条迷你播放条。
 * 只在平板竖屏生效，横屏仍走原来的左右分栏布局。
 */

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.core.player.PlayerManager
import com.mmc.merimusicplayer.data.identity.sameIdentityAs
import com.mmc.merimusicplayer.data.identity.stableKey
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.ui.haptic.HapticIconButton
import com.mmc.merimusicplayer.ui.theme.MemiDesign
import com.mmc.merimusicplayer.ui.util.rememberSongDisplayCoverUrl
import com.mmc.merimusicplayer.util.media.fastScrollableImageRequest
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.shape.MochiRoundedRectangle
import com.mmc.merimusicplayer.ui.theme.neriRoundedShape

private val DiscGrooveColor = Color(0x1FFFFFFF)

/** 黑胶中心封面占整个唱片直径的比例 */
private const val VinylCoverFraction = 0.46f

/**
 * 黑胶唱片：外圈纹路 + 中心封面，播放时匀速旋转。
 *
 * 暂停时把动画协程取消，唱片停在当前角度，恢复播放从原角度继续，不会跳回 0。
 */
@Composable
internal fun NowPlayingVinylDisc(
    song: SongItem?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val coverUrl = rememberSongDisplayCoverUrl(song)
    val angle = remember { Animatable(0f) }
    LaunchedEffect(isPlaying, song?.stableKey()) {
        if (!isPlaying) return@LaunchedEffect
        angle.animateTo(
            targetValue = angle.value + 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 26_000, easing = LinearEasing)
            )
        )
    }
    BoxWithConstraints(modifier = modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        // 封面只占黑胶直径的 46%，按整块宽度请求会把位图解码成 4.7 倍大小
        // （456dp 的黑胶请求 ~1250px，实际只显示 ~577px），每次切歌白白多解几 MB。
        val coverPx = with(LocalDensity.current) {
            (maxWidth * VinylCoverFraction).roundToPx().coerceAtLeast(1)
        }
        val context = LocalContext.current
        val coverModel = remember(context, coverUrl, coverPx) {
            coverUrl?.let {
                fastScrollableImageRequest(context, it, sizePx = coverPx, crossfade = false)
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            drawCircle(Color(0xFF101014), radius = radius)
            drawCircle(DiscGrooveColor, radius = radius * 0.97f, style = Stroke(1.5f))
            for (ring in 1..5) {
                drawCircle(
                    color = DiscGrooveColor,
                    radius = radius * (0.58f + ring * 0.075f),
                    style = Stroke(1f)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize(VinylCoverFraction)
                .graphicsLayer { rotationZ = angle.value }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            if (coverModel != null) {
                AsyncImage(
                    model = coverModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxSize(0.4f)
                )
            }
        }
    }
}

/**
 * 平板竖屏的封面流。不接收播放页传下来的参数，这样歌词、音质、收藏这些刷新
 * 不会把正在滑动的 Coverflow 再重组一遍。
 */
@Composable
internal fun ColumnScope.NowPlayingTabletCoverflow() {
    val sharedPlayback = LocalNowPlayingSharedPlayback.current
    val queue by (sharedPlayback?.queue ?: PlayerManager.currentQueueFlow.collectAsStateWithLifecycle())
    val currentSong by (sharedPlayback?.currentSong ?: PlayerManager.currentSongFlow.collectAsStateWithLifecycle())
    // songs 直接用队列 flow，不要经过 currentQueueDisplaySnapshot：
    // display snapshot 的 items 就是队列的恒等映射，但它把 queueDisplayRevision 当
    // 重算依据，而这个 revision 在每次切歌时都被 bump（播放器用它通知队列面板刷新），
    // 结果每次切歌 songs 都是新 List 实例，Pager 全量重组、所有可见页的封面 URL
    // 重新解析，主线程被占住 300ms——切歌滚动前半段的掉帧就是这么来的。
    // 队列 flow 本身只在队列真正变化（增删/重排）时才发新值。
    val songs = queue
    // 当前索引单独跟随 currentSong，只做一次线性查找
    val currentIndex = remember(currentSong, songs) {
        songs.indexOfFirst { it.sameIdentityAs(currentSong) }.coerceAtLeast(0)
    }
    val onSelect = remember<(Int) -> Unit> {
        { index -> PlayerManager.playFromQueue(index) }
    }
    NowPlayingCoverflow(
        songs = songs,
        currentIndex = currentIndex,
        onSelect = onSelect,
        modifier = Modifier.weight(1f).fillMaxWidth()
    )
}

/**
 * Coverflow 封面流：当前项居中放大，两侧按透视旋转后退。
 *
 * 点击非居中项先滚到中间，点居中项才真正切歌，避免误触。
 */
/** 浏览态空转多久后自动复位（毫秒） */
private const val BrowseIdleTimeoutMs = 4_000L

/** 切歌时 Coverflow 横向滑动的时长，黑胶和歌词要等它结束再换 */
internal const val CoverflowSwitchDurationMs = 480

/**
 * 切歌滚动的缓动。
 * 原来用 FastOutSlowInEasing，起步那一小段速度最快、每帧位移最大，
 * 在 120Hz（帧预算 8.33ms）上最容易在那几帧掉出去。
 * 换成慢起慢收，把峰值速度压下来。
 */
internal val CoverflowSwitchEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/** 等播放器把新曲装进主线程再开始滑，避免和 setMediaItem/prepare 挤在一起 */

@Composable
internal fun NowPlayingCoverflow(
    songs: List<SongItem>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    // 空队列时 coerceIn(0, -1) 会抛 IllegalArgumentException，先把起始页夹到合法下界
    val initialPage = if (songs.isEmpty()) 0 else currentIndex.coerceIn(0, songs.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { songs.size }
    )
    // 浏览态：手指拖过 Coverflow、但还没点中间那张确认播放。
    // 只认真正的拖拽（DragInteraction.Start），程序滚动到当前歌不算，
    // 否则外部切歌时整行会莫名上移一下。
    var browsing by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        pagerState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) browsing = true
        }
    }
    LaunchedEffect(currentIndex, songs.size) {
        if (currentIndex in songs.indices && pagerState.currentPage != currentIndex) {
            browsing = false
            pagerState.awaitStableFrameBeforeSwitch()
            if (currentIndex in songs.indices && pagerState.currentPage != currentIndex) {
                pagerState.animateScrollToPage(
                    page = currentIndex,
                    animationSpec = tween(durationMillis = CoverflowSwitchDurationMs, easing = CoverflowSwitchEasing)
                )
            }
        }
    }
    // 超时复位单独放在子组件里。若在这里读 currentPage，
    // 滚动每过一页都会把整个 Coverflow 重组一次，动画中途就会顿。
    CoverflowBrowseReset(
        browsing = browsing,
        pagerState = pagerState,
        currentIndex = currentIndex,
        onStopBrowsing = { browsing = false },
        onReturnToCurrent = {
            scope.launch { pagerState.animateScrollToPage(currentIndex) }
        }
    )
    // 浏览时整行上移，把底部让给歌名
    val rowShift by animateDpAsState(
        targetValue = if (browsing) 38.dp else 0.dp,
        animationSpec = tween(260),
        label = "coverflowRowShift"
    )
    BoxWithConstraints(modifier) {
        if (songs.isEmpty()) {
            // 队列还没就绪时也要占住高度，否则下半屏会整个塌陷、迷你条贴到顶部
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxSize(0.12f)
                )
            }
            return@BoxWithConstraints
        }
        // 27%：三个完整位 81%，两端各留 9.5% 给最外侧的半截。
        // 再大就会把两侧挤成一条看不见的边（30% 时只剩 26dp），
        // 尺寸和「两侧可见」在这个排布里是互斥的，27% 是两者的平衡点
        val itemWidth = maxWidth * 0.27f
        val sidePadding = (maxWidth - itemWidth) / 2
        // 封面固定正方形，否则窄页宽会被拉成竖条；高度不足时以高度为准
        val coverSize = minOf(itemWidth, maxHeight)
        // 默认的 PagerSnapDistance.atMost(1) 会让快速一扫也只翻一页，
        // 手感像被瞬间刹停。放宽到 6 页，快扫一次会顺着衰减惯性再冲几格，
        // 然后吸附到最近的封面。
        val flingBehavior = PagerDefaults.flingBehavior(
            state = pagerState,
            pagerSnapDistance = PagerSnapDistance.atMost(6)
        )
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = sidePadding),
            pageSpacing = 4.dp,
            // beyondViewportPageCount 保持默认 0：
            // 之前加 1 是想让切歌时新封面提前加载，但实际上增加了额外 2 张卡片的 GPU 层，
            // 而且快速滑动时更多页面同时进入视口，rememberSongDisplayCoverUrl 在组合阶段
            // 频繁跑订阅 / 缓存查询，导致每隔几帧就有 50ms+ 的尖刺（65% 掉帧）。
            // Coil 自己的磁盘 + 内存缓存足够快，不需要提前组合。
            flingBehavior = flingBehavior,
            modifier = Modifier
                .fillMaxSize()
                .offset(y = -rowShift)
        ) { page ->
            val song = songs[page]
            // 浏览态才读当前页。自动切歌时 browsing 为 false，这里不会跟着滚动重组。
            val centered = browsing && page == pagerState.currentPage
            val selectedBoost = animateFloatAsState(
                targetValue = if (centered) 1.1f else 1f,
                animationSpec = tween(240),
                label = "coverflowSelectedBoost"
            )
            val coverPx = with(LocalDensity.current) { coverSize.roundToPx() }
            val appliedBlur = remember { floatArrayOf(-1f) }
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(coverSize)
                        .coverflowCardMotion(pagerState, page, appliedBlur) { selectedBoost.value }
                        .clickable {
                            if (page != pagerState.currentPage) {
                                // 点两侧同样是「浏览」：滚到中间后要显示歌名
                                browsing = true
                                scope.launch { pagerState.animateScrollToPage(page) }
                            } else {
                                // 先复位：整行下移、封面缩回、歌名淡出，再交给播放
                                browsing = false
                                onSelect(page)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    NowPlayingCoverflowArtwork(song, coverPx)
                }
            }
        }
        CoverflowBrowsingCaption(
            songs = songs,
            pagerState = pagerState,
            browsing = browsing,
            rowShift = rowShift,
            maxHeight = maxHeight,
            coverSize = coverSize
        )
    }
}

/**
 * 旋转、缩放、透明度和模糊都在绘制阶段读滚动偏移。
 * 读在组合阶段的话，Coverflow 每一帧都会把可见页重组一遍。
 */
private fun Modifier.coverflowCardMotion(
    pagerState: PagerState,
    page: Int,
    appliedBlur: FloatArray,
    selectedBoost: () -> Float
): Modifier = graphicsLayer {
    val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
    val depth = abs(offset).coerceIn(0f, 2f)
    rotationY = offset * 24f
    cameraDistance = 16f * density
    transformOrigin = TransformOrigin.Center
    val scale = ((1f - depth * 0.05f) * selectedBoost()).coerceAtLeast(0.85f)
    scaleX = scale
    scaleY = scale
    alpha = (1f - depth * 0.26f).coerceIn(0.4f, 1f)
    // 滚动时模糊为 0；停稳后两侧按深度加边缘模糊。
    val edgeBlur = if (pagerState.isScrollInProgress) {
        0f
    } else {
        ((depth - 0.85f) * 7f).coerceIn(0f, 7f)
    }
    if (appliedBlur[0] != edgeBlur) {
        appliedBlur[0] = edgeBlur
        val blurPx = edgeBlur.dp.toPx()
        renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.5f) {
            BlurEffect(blurPx, blurPx, TileMode.Clamp)
        } else {
            null
        }
    }
}

/**
 * 切歌滚动前的稳定帧等待：切歌时 _currentSongFlow 发值，播放页内大量组件
 * （歌词、背景、歌名、收藏等）同时重组，重组批次可能跨 1-3 帧消化。
 * 等到 Choreographer 连续两帧间隔都正常（≤12ms），说明重组已经消化完，
 * 此时再开始 Coverflow 滑动，480ms 动画全程都能跑在 120fps。
 * 兜底：最多等 10 帧（83ms），避免异常情况下死等。
 */
internal suspend fun PagerState.awaitStableFrameBeforeSwitch() {
    var stableFrames = 0
    var waited = 0
    while (stableFrames < 2 && waited < 10) {
        var first = 0L
        withFrameNanos { first = it }
        var second = 0L
        withFrameNanos { second = it }
        waited += 2
        if ((second - first) / 1_000_000 <= 12L) stableFrames++ else stableFrames = 0
    }
}

@Composable
private fun CoverflowBrowseReset(
    browsing: Boolean,
    pagerState: PagerState,
    currentIndex: Int,
    onStopBrowsing: () -> Unit,
    onReturnToCurrent: () -> Unit
) {
    LaunchedEffect(browsing, pagerState.currentPage) {
        if (!browsing) return@LaunchedEffect
        delay(BrowseIdleTimeoutMs)
        onStopBrowsing()
        // 必须另开协程：animateScrollToPage 会改 currentPage（本 effect 的 key），
        // 在这里直接等待会被自己触发的重启取消掉。
        if (pagerState.currentPage != currentIndex) onReturnToCurrent()
    }
}

@Composable
private fun BoxWithConstraintsScope.CoverflowBrowsingCaption(
    songs: List<SongItem>,
    pagerState: PagerState,
    browsing: Boolean,
    rowShift: Dp,
    maxHeight: Dp,
    coverSize: Dp
) {
    val selected = songs.getOrNull(pagerState.currentPage) ?: return
    AnimatedVisibility(
        visible = browsing,
        enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 3 },
        exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 3 },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = (maxHeight - coverSize) / 2 + coverSize - rowShift + 12.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .padding(horizontal = 8.dp)
        ) {
            Text(
                text = selected.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = selected.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NowPlayingCoverflowArtwork(song: SongItem, sizePx: Int) {
    val context = LocalContext.current
    val coverUrl = rememberSongDisplayCoverUrl(song)
    val model = remember(context, coverUrl, sizePx) {
        coverUrl?.let {
            fastScrollableImageRequest(
                context,
                it,
                sizePx = sizePx.coerceAtLeast(1),
                crossfade = false
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(3.dp)
            // 这里必须用分析式圆角（RoundedCornerShape），不能用 MochiRoundedRectangle。
            // 后者是连续曲率的自定义 Path 轮廓，Skia 会走 saveLayer + 重算 mask；
            // Coverflow 同时有 5~7 张卡片在 3D 变换下滚动，每帧每张都要重做一次遮罩，
            // 120Hz 屏上这点开销足以把帧预算吃穿。12dp 半径下两种圆角肉眼区别极小。
            .clip(neriRoundedShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxSize(0.28f)
            )
        }
    }
}

/**
 * 切歌后的黑胶和歌词先留着上一首，等 Coverflow 滑完再换。
 * 同一首歌里的偏移、翻译变化仍然当帧生效。
 */
@Composable
internal fun <T> deferUntilCoverflowSettles(songKey: Any?, value: T): T {
    var shownKey by remember { mutableStateOf(songKey) }
    var shown by remember { mutableStateOf(value) }
    LaunchedEffect(songKey) {
        if (shownKey == songKey) return@LaunchedEffect
        // 加一帧等待：和 Coverflow 滚动的 withFrameNanos 对齐，
        // 确保黑胶和歌词在滚动完成的同一帧切换，不会比封面流提前。
        withFrameNanos { }
        delay(CoverflowSwitchDurationMs + 40L)
        shownKey = songKey
        shown = value
    }
    return if (shownKey == songKey) value else shown
}

/**
 * 底部迷你播放条：歌名 + 上一首 / 播放暂停 / 下一首。
 *
 * 刻意不复用导航层那套 [com.mmc.merimusicplayer.ui.component.playback.MemiMiniPlayer]：
 * 它带共享元素飞行和容器 morph，在播放页内部会和页面自身的转场打架。
 */
@Composable
internal fun NowPlayingCompactTransportBar(
    title: String,
    artist: String,
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = if (MemiDesign.isClean) {
        MemiDesign.tokens.miniPlayerShape
    } else {
        MochiRoundedRectangle(26.dp)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HapticIconButton(onClick = onPrevious) {
            Icon(
                imageVector = Icons.Outlined.SkipPrevious,
                contentDescription = stringResource(CoreCommonR.string.player_previous)
            )
        }
        HapticIconButton(onClick = onPlayPause) {
            Icon(
                imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = stringResource(
                    if (isPlaying) CoreCommonR.string.player_pause else CoreCommonR.string.player_play
                )
            )
        }
        HapticIconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.Outlined.SkipNext,
                contentDescription = stringResource(CoreCommonR.string.player_next)
            )
        }
    }
}
