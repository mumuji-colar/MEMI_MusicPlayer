package com.mmc.merimusicplayer.widget

import com.mmc.merimusicplayer.core.player.PlayerManager
import com.mmc.merimusicplayer.core.player.lyrics.setWidgetLyricSurfaceRequested
import com.mmc.merimusicplayer.core.player.presentation.widget.shouldRetainPlaybackWidgetVisuals
import com.mmc.merimusicplayer.core.player.presentation.widget.shouldUseCachedPlaybackWidgetArtwork
import com.mmc.merimusicplayer.core.player.presentation.widget.PlaybackWidgetState
import com.mmc.merimusicplayer.core.player.presentation.widget.PLAYBACK_WIDGET_PROGRESS_MAX
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.appcompat.content.res.AppCompatResources
import androidx.annotation.LayoutRes
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.R
import com.mmc.merimusicplayer.activity.MainActivity
import com.mmc.merimusicplayer.common.logging.NPLogger
import com.mmc.merimusicplayer.core.player.service.AudioPlayerService
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

internal object PlaybackWidgetUpdater {
    private const val PREFS_NAME = "memiplayer_playback_widget"
    private const val KEY_TITLE = "title"
    private const val KEY_SUBTITLE = "subtitle"
    private const val KEY_STATUS = "status"
    private const val KEY_POSITION_MS = "position_ms"
    private const val KEY_ELAPSED_TEXT = "elapsed_text"
    private const val KEY_DURATION_TEXT = "duration_text"
    private const val KEY_PROGRESS = "progress"
    private const val KEY_HAS_SONG = "has_song"
    private const val KEY_IS_PLAYING = "is_playing"
    private const val KEY_IS_FAVORITE = "is_favorite"
    private const val KEY_CAN_TOGGLE_FAVORITE = "can_toggle_favorite"
    private const val KEY_FLOATING_LYRICS_ENABLED = "floating_lyrics_enabled"
    private const val KEY_ARTWORK_READY = "artwork_ready"
    private const val KEY_LYRIC_LINE = "lyric_line"
    private const val ARTWORK_FILE_NAME = "playback_widget_artwork.png"
    private const val ARTWORK_TEMP_FILE_NAME = "playback_widget_artwork.tmp"
    /** 落盘缓存尺寸上限，和显示用的 512px 分开 */
    private const val CACHED_ARTWORK_MAX_PX = 192
    private const val APP_ICON_SIZE_PX = 256
    /** 没有封面时的兜底底色：毛玻璃布局上文字是白的，底必须是深色 */
    private const val FROSTED_FALLBACK_COLOR = 0xFF1B1F22.toInt()
    /** 超过这个高度就不再当作横条处理（HyperOS 没有 4×1 尺寸） */
    private const val STRIP_MAX_HEIGHT_DP = 90
    /**
     * HyperOS 要求内容距边缘 ≥ 42px（1080p），换算约 15.3dp，向上取 16dp。
     * 小于这个值的内容会被系统 55px 圆角的裁剪弧切到。
     */
    private const val WIDGET_SAFE_AREA_DP = 16
    private const val REQUEST_OPEN_APP = 6100
    private const val REQUEST_PREVIOUS = 6101
    private const val REQUEST_PLAY_PAUSE = 6102
    private const val REQUEST_NEXT = 6103
    private const val REQUEST_FAVORITE = 6104
    private const val REQUEST_FLOATING_LYRICS = 6105
    private const val REQUEST_FLIP = 6106
    private var lastArtworkInput: Bitmap? = null
    private var lastWidgetVisuals: PlaybackWidgetVisuals? = null
    private var lastDarkTheme: Boolean? = null
    private var cachedAppIconArtwork: Bitmap? = null
    private val installedWidgetIdCache = InstalledWidgetIdCache()

    fun updateFromPlaybackService(
        context: Context,
        state: PlaybackWidgetState,
        artwork: Bitmap?,
    ) {
        val visuals = prepareVisuals(context, state, artwork)
        saveState(context, state)
        updateAllInstalledWidgets(context, state, visuals)
    }

    fun refreshForConfigurationChange(context: Context) {
        if (!hasInstalledWidgets(context)) return
        if (AudioPlayerService.refreshPlaybackWidgetsFromActiveService("widget_configuration_changed")) return
        val state = readState(context)
        updateAllInstalledWidgets(
            context, state, buildPlaybackWidgetVisuals(readCachedArtwork(context, state), isDarkTheme(context)),
        )
    }

    fun updatePlaybackProgressFromPlaybackService(
        context: Context,
        state: PlaybackWidgetState,
    ) {
        if (!state.hasSong || !state.isPlaying) {
            return
        }
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val providers = listOf(
            Triple(MemiPlayerPlaybackWidgetProvider::class.java, R.layout.widget_playback_4x2, true),
            Triple(MemiPlayerStripWidgetProvider::class.java, R.layout.widget_playback_4x1, false),
            Triple(MemiPlayerCompactWidgetProvider::class.java, R.layout.widget_playback_2x2, false),
            Triple(MemiPlayerLyricWidgetProvider::class.java, R.layout.widget_playback_lyric, false),
        )
        try {
            providers.forEach { (provider, providerLayoutRes, hasProgress) ->
                val appWidgetIds = installedWidgetIds(context, appWidgetManager, provider)
                appWidgetIds.forEach { id ->
                    val sizes = playbackWidgetSizeVariantsFromOptions(
                        appWidgetManager.getAppWidgetOptions(id), hasProgress = hasProgress,
                    )
                    val resolvedLayoutRes = resolvePlaybackWidgetLayoutRes(providerLayoutRes, sizes.first())
                    if (hasProgress) {
                        if (sizes.size > 1 || lastDarkTheme != isDarkTheme(context)) {
                            // the host merges only root actions for partial RemoteViews updates
                            updateWidgetGroup(
                                context, appWidgetManager, intArrayOf(id), R.layout.widget_playback_4x2,
                                state, prepareVisuals(context, state, null), sizes,
                            )
                        } else {
                            val views = buildPlaybackWidgetProgressRemoteViews(
                                context, resolvedLayoutRes, state,
                            )
                            appWidgetManager.partiallyUpdateAppWidget(id, views)
                        }
                    }
                    // 歌词组件或翻面显示歌词时，只局部刷新文案，不重建底图
                    if (resolvedLayoutRes == R.layout.widget_playback_lyric ||
                        PlaybackWidgetPreferences.isFlipped(context)
                    ) {
                        val textViews = buildPlaybackWidgetTextPartialRemoteViews(context, resolvedLayoutRes, state)
                        appWidgetManager.partiallyUpdateAppWidget(id, textViews)
                    }
                }
            }
        } catch (error: RuntimeException) {
            NPLogger.w("NERI-Widget", "Widget progress update failed", error)
        }
    }

    internal fun buildPlaybackWidgetTextPartialRemoteViews(
        context: Context,
        @LayoutRes layoutRes: Int,
        state: PlaybackWidgetState,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutRes)
        val (displayTitle, displaySubtitle) = widgetDisplayTexts(context, layoutRes, state)
        views.setTextViewText(R.id.widget_title, displayTitle)
        views.setTextViewText(R.id.widget_subtitle, displaySubtitle)
        return views
    }

    /** 小组件上要显示的标题/副标题：歌词组件或翻面时显示当前歌词行 + 歌曲信息 */
    private fun widgetDisplayTexts(
        context: Context,
        @LayoutRes layoutRes: Int,
        state: PlaybackWidgetState,
    ): Pair<String, String> {
        val lyricLayout = layoutRes == R.layout.widget_playback_lyric
        val showLyric = lyricLayout || PlaybackWidgetPreferences.isFlipped(context)
        if (showLyric && state.hasSong) {
            val lyric = state.lyricLine.trim()
            if (lyric.isNotEmpty()) {
                val songInfo = listOf(state.title, state.subtitle)
                    .filter(String::isNotBlank)
                    .joinToString(" · ")
                return lyric to songInfo
            }
        }
        return state.title to state.subtitle
    }

    fun updateStoredWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        @LayoutRes layoutRes: Int,
        widgetOptions: Bundle? = null,
    ) {
        val state = readState(context)
        updateWidgets(
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetIds = appWidgetIds,
            layoutRes = layoutRes,
            state = state,
            visuals = buildPlaybackWidgetVisuals(readCachedArtwork(context, state), isDarkTheme(context)),
            widgetOptions = widgetOptions,
        )
    }

    internal fun hasInstalledWidgets(context: Context): Boolean {
        val installed = hasInstalledWidgetsCached(context)
        // 桌面上有小组件时保持歌词行可用（歌词组件与翻面显示歌词都需要）
        runCatching { PlayerManager.setWidgetLyricSurfaceRequested(installed) }
        return installed
    }

    /** 小组件增删后调用：重新确认是否还需要播放器继续计算歌词行 */
    internal fun updateLyricSurfaceDemand(context: Context) {
        val installed = hasInstalledWidgetsCached(context)
        runCatching { PlayerManager.setWidgetLyricSurfaceRequested(installed) }
    }

    private fun hasInstalledWidgetsCached(context: Context): Boolean {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        return installedWidgetIds(
            context, appWidgetManager, MemiPlayerPlaybackWidgetProvider::class.java,
        ).isNotEmpty() || installedWidgetIds(
            context, appWidgetManager, MemiPlayerCompactWidgetProvider::class.java,
        ).isNotEmpty() || installedWidgetIds(
            context, appWidgetManager, MemiPlayerStripWidgetProvider::class.java,
        ).isNotEmpty() || installedWidgetIds(
            context, appWidgetManager, MemiPlayerLyricWidgetProvider::class.java,
        ).isNotEmpty()
    }

    internal fun invalidateInstalledWidgetIds(provider: Class<*>) =
        installedWidgetIdCache.invalidate(provider)

    private fun installedWidgetIds(
        context: Context,
        appWidgetManager: AppWidgetManager,
        provider: Class<*>,
    ): IntArray = installedWidgetIdCache.ids(provider) {
        appWidgetManager.getAppWidgetIds(ComponentName(context, provider))
    }

    private fun updateAllInstalledWidgets(
        context: Context,
        state: PlaybackWidgetState,
        visuals: PlaybackWidgetVisuals,
    ) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        updateProvider(
            context = context,
            appWidgetManager = appWidgetManager,
            provider = MemiPlayerPlaybackWidgetProvider::class.java,
            layoutRes = R.layout.widget_playback_4x2,
            state = state,
            visuals = visuals,
        )
        updateProvider(
            context = context,
            appWidgetManager = appWidgetManager,
            provider = MemiPlayerStripWidgetProvider::class.java,
            layoutRes = R.layout.widget_playback_4x1,
            state = state,
            visuals = visuals,
        )
        updateProvider(
            context = context,
            appWidgetManager = appWidgetManager,
            provider = MemiPlayerCompactWidgetProvider::class.java,
            layoutRes = R.layout.widget_playback_2x2,
            state = state,
            visuals = visuals,
        )
        updateProvider(
            context = context,
            appWidgetManager = appWidgetManager,
            provider = MemiPlayerLyricWidgetProvider::class.java,
            layoutRes = R.layout.widget_playback_lyric,
            state = state,
            visuals = visuals,
        )
    }

    private fun updateProvider(
        context: Context,
        appWidgetManager: AppWidgetManager,
        provider: Class<*>,
        @LayoutRes layoutRes: Int,
        state: PlaybackWidgetState,
        visuals: PlaybackWidgetVisuals,
    ) {
        val ids = installedWidgetIds(context, appWidgetManager, provider)
        updateWidgets(
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetIds = ids,
            layoutRes = layoutRes,
            state = state,
            visuals = visuals,
        )
    }

    private fun updateWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        @LayoutRes layoutRes: Int,
        state: PlaybackWidgetState,
        visuals: PlaybackWidgetVisuals,
        widgetOptions: Bundle? = null,
    ) {
        if (appWidgetIds.isEmpty()) {
            return
        }
        val hasProgress = isPlaybackWidgetWithProgress(layoutRes)
        val sizeVariantsByWidgetId = appWidgetIds.asList().associateWith { appWidgetId ->
            playbackWidgetSizeVariantsFromOptions(
                options = widgetOptions ?: appWidgetManager.getAppWidgetOptions(appWidgetId),
                hasProgress = hasProgress,
                isStrip = layoutRes == R.layout.widget_playback_4x1,
            )
        }
        sizeVariantsByWidgetId.entries.groupBy { it.value }.forEach { (sizes, entries) ->
            updateWidgetGroup(
                context = context,
                appWidgetManager = appWidgetManager,
                appWidgetIds = entries.map { it.key }.toIntArray(),
                layoutRes = layoutRes,
                state = state,
                visuals = visuals,
                sizes = sizes,
            )
        }
    }

    private fun updateWidgetGroup(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        @LayoutRes layoutRes: Int,
        state: PlaybackWidgetState,
        visuals: PlaybackWidgetVisuals,
        sizes: List<PlaybackWidgetSize>,
    ) {
        val views = buildRemoteViewsForSizes(context, layoutRes, state, visuals, sizes)
        try {
            appWidgetManager.updateAppWidget(appWidgetIds, views)
        } catch (error: RuntimeException) {
            NPLogger.w(
                "NERI-Widget",
                "Widget update failed with artwork; retrying without bitmap payload",
                error,
            )
            val fallbackViews = buildRemoteViewsForSizes(
                context = context,
                layoutRes = layoutRes,
                state = state,
                visuals = buildPlaybackWidgetVisuals(null, isDarkTheme(context)),
                sizes = sizes,
                includeBitmapPayload = false,
            )
            try {
                appWidgetManager.updateAppWidget(appWidgetIds, fallbackViews)
            } catch (fallbackError: RuntimeException) {
                NPLogger.w(
                    "NERI-Widget",
                    "Widget update failed without bitmap payload",
                    fallbackError,
                )
            }
        }
    }

    internal fun buildRemoteViews(
        context: Context,
        @LayoutRes layoutRes: Int,
        state: PlaybackWidgetState,
        visuals: PlaybackWidgetVisuals,
        size: PlaybackWidgetSize,
        includeBitmapPayload: Boolean = true,
    ): RemoteViews {
        val resolvedLayoutRes = resolvePlaybackWidgetLayoutRes(layoutRes, size)
        val views = RemoteViews(context.packageName, resolvedLayoutRes)
        val hasProgress = isPlaybackWidgetWithProgress(resolvedLayoutRes)
        val compact = resolvedLayoutRes == R.layout.widget_playback_2x2
        applyPlaybackWidgetLayout(
            context = context,
            views = views,
            layoutRes = resolvedLayoutRes,
            size = size,
            hasProgress = hasProgress,
        )
        val controlReceiver = when (layoutRes) {
            R.layout.widget_playback_4x1 -> MemiPlayerStripWidgetProvider::class.java
            R.layout.widget_playback_2x2 -> MemiPlayerCompactWidgetProvider::class.java
            R.layout.widget_playback_lyric -> MemiPlayerLyricWidgetProvider::class.java
            else -> MemiPlayerPlaybackWidgetProvider::class.java
        }
        val (displayTitle, displaySubtitle) = widgetDisplayTexts(context, resolvedLayoutRes, state)
        views.setTextViewText(R.id.widget_title, displayTitle)
        views.setTextViewText(R.id.widget_subtitle, displaySubtitle)
        views.setTextViewText(R.id.widget_status, state.status)
        if (hasProgress) {
            applyPlaybackWidgetProgress(views, state)
            views.setTextViewText(R.id.widget_duration, state.durationText)
        }
        // 播放/暂停用和预览图一致的手绘图标：Material 那套线条细、转角尖，
        // 放在大按钮里显单薄，和预览里圆角的粗图标差一截。
        views.setImageViewResource(
            R.id.widget_play_pause,
            if (state.showPauseAction) R.drawable.widget_icon_pause else R.drawable.widget_icon_play,
        )
        if (hasProgress) {
            views.setImageViewResource(
                R.id.widget_favorite,
                if (state.isFavorite) {
                    R.drawable.widget_icon_favorite_filled
                } else {
                    R.drawable.widget_icon_favorite
                },
            )
        }
        val cornerRadiusDp = context.resources.getDimension(R.dimen.widget_background_radius) /
            context.resources.displayMetrics.density
        val density = context.resources.displayMetrics.density
        val strip = resolvedLayoutRes == R.layout.widget_playback_4x1 ||
            resolvedLayoutRes == R.layout.widget_playback_lyric
        views.setInt(R.id.widget_root, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
        views.setViewVisibility(R.id.widget_fallback_background, android.view.View.GONE)

        when {
            // ═══ 2×2：封面铺满整格 + 自适应遮罩 + 自适应文字 ═══
            compact -> {
                // 从纯色样式切回毛玻璃时，被隐藏的封面要恢复显示
                views.setViewVisibility(R.id.widget_album_art, android.view.View.VISIBLE)
                // 不再强行裁成 1:1：格子不是正方形时留白会让下半部分像被裁掉，
                // 和同屏原生小部件也不一致。改为按格子实际比例生成底图，
                // 圆角交给底图 + 遮罩自带的 radius 处理，四角曲率一致。
                val coverBitmap = if (includeBitmapPayload) visuals.compactArtwork else null
                if (coverBitmap != null) {
                    val coverBackdrop = playbackWidgetBackdrop(
                        artwork = coverBitmap,
                        size = size,
                        cornerRadiusDp = cornerRadiusDp,
                        applyScrim = false,
                        renderScale = density,
                    )
                    views.setImageViewBitmap(R.id.widget_album_art, coverBackdrop)
                    views.setInt(R.id.widget_album_shell, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
                } else {
                    views.setImageViewBitmap(R.id.widget_album_art, appIconArtwork(context))
                }
                if (coverBitmap != null) {
                    views.setViewVisibility(R.id.widget_theme_background, android.view.View.GONE)
                    views.setViewVisibility(R.id.widget_album_scrim, android.view.View.VISIBLE)
                    // 和 4×1 / 4×2 统一用深色遮罩，白字白图标，三个组件观感一致
                    views.setImageViewResource(R.id.widget_album_scrim, R.drawable.widget_scrim_bottom)
                } else {
                    // 没有封面时铺深色底（白字才看得见），不需要遮罩
                    views.setImageViewResource(R.id.widget_theme_background, R.drawable.widget_playback_clip)
                    views.setInt(R.id.widget_theme_background, "setColorFilter", FROSTED_FALLBACK_COLOR)
                    views.setViewVisibility(R.id.widget_theme_background, android.view.View.VISIBLE)
                    views.setViewVisibility(R.id.widget_album_scrim, android.view.View.GONE)
                }
                views.setTextColor(R.id.widget_title, android.graphics.Color.WHITE)
                views.setTextColor(R.id.widget_subtitle, 0xD9FFFFFF.toInt())
                views.setTextColor(R.id.widget_status, 0xD9FFFFFF.toInt())
                views.setInt(R.id.widget_play_pause, "setColorFilter", android.graphics.Color.WHITE)
                views.setImageViewResource(R.id.widget_play_pause_background, R.drawable.widget_control_circle_translucent)
            }

            // ═══ 4×1：封面毛玻璃铺满 + 深色压暗 + 白色文字 + 播放键 ═══
            strip -> {
                val backdropSource = if (includeBitmapPayload) visuals.backdropBitmap else null
                if (backdropSource != null) {
                    val backdrop = playbackWidgetBackdrop(
                        artwork = backdropSource,
                        size = size,
                        cornerRadiusDp = cornerRadiusDp,
                        applyScrim = true,
                        renderScale = density,
                    )
                    views.setImageViewBitmap(R.id.widget_theme_background, backdrop)
                    views.setInt(R.id.widget_theme_background, "setColorFilter", android.graphics.Color.TRANSPARENT)
                } else {
                    views.setImageViewResource(R.id.widget_theme_background, R.drawable.widget_playback_clip)
                    views.setInt(R.id.widget_theme_background, "setColorFilter", FROSTED_FALLBACK_COLOR)
                }
                views.setViewVisibility(R.id.widget_theme_background, android.view.View.VISIBLE)
                views.setViewVisibility(R.id.widget_album_scrim, android.view.View.GONE)
                views.setTextColor(R.id.widget_title, android.graphics.Color.WHITE)
                views.setTextColor(R.id.widget_subtitle, 0xD9FFFFFF.toInt())
                views.setTextColor(R.id.widget_status, 0xD9FFFFFF.toInt())
                // 白色三角叠在毛玻璃圆底上
                views.setInt(R.id.widget_play_pause, "setColorFilter", android.graphics.Color.WHITE)
                views.setImageViewResource(R.id.widget_play_pause_background, R.drawable.widget_control_circle_translucent)
            }

            // ═══ 4×2：白底卡片 + 大封面 + 文字 + 三键 ═══
            else -> {
                // ═══ 4×2：毛玻璃封面底（和 4×1 一致）+ 白色文字 + 大封面 ═══
                val backdropSource = if (includeBitmapPayload) visuals.backdropBitmap else null
                if (backdropSource != null) {
                    views.setImageViewBitmap(
                        R.id.widget_theme_background,
                        playbackWidgetBackdrop(
                            artwork = backdropSource,
                            size = size,
                            cornerRadiusDp = cornerRadiusDp,
                            applyScrim = true,   // 深色压暗直接烘进位图，白字在任何封面上都够对比
                            renderScale = density,
                        ),
                    )
                    views.setInt(R.id.widget_theme_background, "setColorFilter", android.graphics.Color.TRANSPARENT)
                } else {
                    views.setImageViewResource(R.id.widget_theme_background, R.drawable.widget_playback_clip)
                    views.setInt(R.id.widget_theme_background, "setColorFilter", FROSTED_FALLBACK_COLOR)
                }
                views.setViewVisibility(R.id.widget_theme_background, android.view.View.VISIBLE)
                views.setViewVisibility(R.id.widget_album_scrim, android.view.View.GONE)
                // 只在真正播放时露出进度条：暂停 / 空闲时和预览图一样干净
                views.setViewVisibility(
                    R.id.widget_progress_row,
                    if (state.isPlaying && state.hasSong) android.view.View.VISIBLE else android.view.View.GONE,
                )
                views.setTextColor(R.id.widget_title, android.graphics.Color.WHITE)
                views.setTextColor(R.id.widget_subtitle, 0xD9FFFFFF.toInt())
                views.setTextColor(R.id.widget_status, 0xD9FFFFFF.toInt())
                // 毛玻璃上用白色图标，播放键也不要圆底（保持清简）
                views.setInt(R.id.widget_play_pause, "setColorFilter", android.graphics.Color.WHITE)
                views.setImageViewResource(R.id.widget_play_pause_background, R.drawable.widget_control_circle_translucent)
                views.setViewVisibility(R.id.widget_play_pause_background, android.view.View.GONE)
                listOf(R.id.widget_previous, R.id.widget_next).forEach { id ->
                    views.setInt(id, "setColorFilter", android.graphics.Color.WHITE)
                }
                if (hasProgress) {
                    views.setTextColor(R.id.widget_elapsed, 0xD9FFFFFF.toInt())
                    views.setTextColor(R.id.widget_duration, 0xD9FFFFFF.toInt())
                    views.setInt(R.id.widget_favorite, "setColorFilter", android.graphics.Color.WHITE)
                    views.setInt(R.id.widget_floating_lyrics, "setColorFilter", android.graphics.Color.WHITE)
                }
                // 封面圆角缩略图
                if (includeBitmapPayload && visuals.artwork != null) {
                    views.setImageViewBitmap(R.id.widget_album_art, visuals.artwork)
                    views.setInt(R.id.widget_album_shell, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
                } else {
                    views.setImageViewBitmap(R.id.widget_album_art, appIconArtwork(context))
                    views.setInt(R.id.widget_album_shell, "setBackgroundResource", R.drawable.widget_album_background)
                }
            }
        }

        // 外观样式：毛玻璃（默认）之外还有纯白卡片 / 纯黑 OLED 两套
        when (PlaybackWidgetPreferences.style(context)) {
            PlaybackWidgetStyle.LIGHT -> applyWidgetFlatStyle(
                views = views, light = true, layoutRes = resolvedLayoutRes,
                hasProgress = hasProgress, state = state,
            )
            PlaybackWidgetStyle.DARK -> applyWidgetFlatStyle(
                views = views, light = false, layoutRes = resolvedLayoutRes,
                hasProgress = hasProgress, state = state,
            )
            PlaybackWidgetStyle.FROSTED -> Unit
        }

        val openAppIntent = openAppPendingIntent(context)
        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)
        // 点标题/副标题翻面：播放信息 <-> 歌词行
        val flipIntent = flipPendingIntent(context, controlReceiver)
        views.setOnClickPendingIntent(R.id.widget_title, flipIntent)
        views.setOnClickPendingIntent(R.id.widget_subtitle, flipIntent)
        views.setContentDescription(
            R.id.widget_root,
            listOf(state.title, state.subtitle, state.status)
                .filter(String::isNotBlank)
                .joinToString(", "),
        )
        views.setOnClickPendingIntent(
            R.id.widget_previous_touch,
            enabledPlaybackPendingIntent(
                context = context,
                action = AudioPlayerService.ACTION_PREV,
                requestCode = REQUEST_PREVIOUS,
                enabled = state.hasSong,
                fallback = openAppIntent,
                receiver = controlReceiver,
            ),
        )
        views.setOnClickPendingIntent(
            R.id.widget_play_pause_touch,
            enabledPlaybackPendingIntent(
                context = context,
                action = if (state.showPauseAction) AudioPlayerService.ACTION_PAUSE else AudioPlayerService.ACTION_PLAY,
                requestCode = REQUEST_PLAY_PAUSE,
                enabled = state.hasSong,
                fallback = openAppIntent,
                receiver = controlReceiver,
            ),
        )
        views.setOnClickPendingIntent(
            R.id.widget_next_touch,
            enabledPlaybackPendingIntent(
                context = context,
                action = AudioPlayerService.ACTION_NEXT,
                requestCode = REQUEST_NEXT,
                enabled = state.hasSong,
                fallback = openAppIntent,
                receiver = controlReceiver,
            ),
        )
        if (hasProgress) {
            views.setOnClickPendingIntent(
                R.id.widget_favorite_touch,
                enabledPlaybackPendingIntent(
                    context = context,
                    action = AudioPlayerService.ACTION_TOGGLE_FAV,
                    requestCode = REQUEST_FAVORITE,
                    enabled = state.hasSong && state.canToggleFavorite,
                    fallback = openAppIntent,
                    receiver = controlReceiver,
                ),
            )
            views.setOnClickPendingIntent(
                R.id.widget_floating_lyrics_touch,
                enabledPlaybackPendingIntent(
                    context = context,
                    action = AudioPlayerService.ACTION_TOGGLE_FLOATING_LYRICS,
                    requestCode = REQUEST_FLOATING_LYRICS,
                    enabled = state.hasSong,
                    fallback = openAppIntent,
                    receiver = controlReceiver,
                ),
            )
        }
        views.setContentDescription(
            R.id.widget_play_pause_touch,
            context.getString(if (state.showPauseAction) CoreCommonR.string.player_pause else CoreCommonR.string.player_play),
        )
        views.setContentDescription(
            R.id.widget_previous_touch,
            context.getString(CoreCommonR.string.player_previous),
        )
        views.setContentDescription(R.id.widget_next_touch, context.getString(CoreCommonR.string.player_next))
        if (hasProgress) {
            views.setContentDescription(
                R.id.widget_favorite_touch,
                context.getString(
                    if (state.isFavorite) CoreCommonR.string.favorite_remove else CoreCommonR.string.favorite_add,
                ),
            )
            views.setContentDescription(
                R.id.widget_floating_lyrics_touch,
                context.getString(
                    if (state.isFloatingLyricsEnabled) {
                        CoreCommonR.string.notification_hide_floating_lyrics
                    } else {
                        CoreCommonR.string.notification_show_floating_lyrics
                    },
                ),
            )
        }
        setControlEnabled(views, R.id.widget_previous_touch, state.hasSong)
        setControlEnabled(views, R.id.widget_play_pause_touch, state.hasSong)
        setControlEnabled(views, R.id.widget_next_touch, state.hasSong)
        if (hasProgress) {
            setControlEnabled(
                views,
                R.id.widget_favorite_touch,
                state.hasSong && state.canToggleFavorite,
            )
            setControlEnabled(views, R.id.widget_floating_lyrics_touch, state.hasSong)
            views.setImageViewResource(
                R.id.widget_floating_lyrics,
                if (state.isFloatingLyricsEnabled) {
                    CoreCommonR.drawable.ic_lyrics_off_24
                } else {
                    R.drawable.widget_icon_lyrics
                },
            )
        }
        return views
    }

    /**
     * 纯白 / 纯黑两套扁平样式：去掉封面底图，用纯色底 + 深/浅文字。
     * 纯白卡片下进度条是不可见的浅色，直接隐藏；纯黑下保留白色进度条。
     */
    private fun applyWidgetFlatStyle(
        views: RemoteViews,
        light: Boolean,
        @LayoutRes layoutRes: Int,
        hasProgress: Boolean,
        state: PlaybackWidgetState,
    ) {
        val background = if (light) 0xFFFDFBFA.toInt() else 0xFF000000.toInt()
        val titleColor = if (light) 0xFF1C2521.toInt() else android.graphics.Color.WHITE
        val secondaryColor = if (light) 0xFF5A6660.toInt() else 0xD9FFFFFF.toInt()
        views.setImageViewResource(R.id.widget_theme_background, R.drawable.widget_playback_clip)
        views.setInt(R.id.widget_theme_background, "setColorFilter", background)
        views.setViewVisibility(R.id.widget_theme_background, android.view.View.VISIBLE)
        views.setViewVisibility(R.id.widget_album_scrim, android.view.View.GONE)
        if (layoutRes == R.layout.widget_playback_2x2) {
            views.setViewVisibility(R.id.widget_album_art, android.view.View.GONE)
        }
        views.setTextColor(R.id.widget_title, titleColor)
        views.setTextColor(R.id.widget_subtitle, secondaryColor)
        views.setTextColor(R.id.widget_status, secondaryColor)
        views.setInt(R.id.widget_play_pause, "setColorFilter", titleColor)
        views.setImageViewResource(
            R.id.widget_play_pause_background,
            if (light) R.drawable.widget_control_circle_dark_translucent else R.drawable.widget_control_circle_translucent,
        )
        views.setViewVisibility(R.id.widget_play_pause_background, android.view.View.VISIBLE)
        listOf(R.id.widget_previous, R.id.widget_next).forEach { id ->
            views.setInt(id, "setColorFilter", titleColor)
        }
        if (hasProgress) {
            views.setTextColor(R.id.widget_elapsed, secondaryColor)
            views.setTextColor(R.id.widget_duration, secondaryColor)
            views.setInt(R.id.widget_favorite, "setColorFilter", titleColor)
            views.setInt(R.id.widget_floating_lyrics, "setColorFilter", titleColor)
            views.setViewVisibility(
                R.id.widget_progress_row,
                if (!light && state.isPlaying && state.hasSong) android.view.View.VISIBLE else android.view.View.GONE,
            )
        }
    }

    private fun flipPendingIntent(
        context: Context,
        receiver: Class<out MemiPlayerBaseWidgetProvider>,
    ): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            REQUEST_FLIP,
            Intent(context, receiver).apply { action = ACTION_PLAYBACK_WIDGET_FLIP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    internal fun buildPlaybackWidgetProgressRemoteViews(
        context: Context,
        @LayoutRes layoutRes: Int,
        state: PlaybackWidgetState,
    ): RemoteViews {
        return RemoteViews(context.packageName, layoutRes).also { views ->
            if (isPlaybackWidgetWithProgress(layoutRes)) applyPlaybackWidgetProgress(views, state)
        }
    }

    private fun applyPlaybackWidgetProgress(
        views: RemoteViews,
        state: PlaybackWidgetState,
    ) {
        views.setChronometer(
            R.id.widget_elapsed,
            SystemClock.elapsedRealtime() - state.positionMs.coerceAtLeast(0L),
            null,
            state.hasSong && state.isPlaying,
        )
        // reset the base before the text so a seek is visible before the next tick
        views.setTextViewText(R.id.widget_elapsed, state.elapsedText)
        views.setProgressBar(
            R.id.widget_progress,
            PLAYBACK_WIDGET_PROGRESS_MAX,
            state.progress,
            false,
        )
    }

    internal fun buildRemoteViewsForSizes(
        context: Context,
        @LayoutRes layoutRes: Int,
        state: PlaybackWidgetState,
        visuals: PlaybackWidgetVisuals,
        sizes: List<PlaybackWidgetSize>,
        includeBitmapPayload: Boolean = true,
    ): RemoteViews {
        val normalizedSizes = sizes.ifEmpty {
            listOf(
                PlaybackWidgetSize(
                    widthDp = if (isPlaybackWidgetWithProgress(layoutRes) || layoutRes == R.layout.widget_playback_4x1) {
                        PLAYBACK_WIDGET_DEFAULT_FULL_WIDTH_DP
                    } else {
                        PLAYBACK_WIDGET_DEFAULT_COMPACT_WIDTH_DP
                    },
                    heightDp = if (layoutRes == R.layout.widget_playback_4x1) {
                        PLAYBACK_WIDGET_DEFAULT_STRIP_HEIGHT_DP
                    } else {
                        PLAYBACK_WIDGET_DEFAULT_HEIGHT_DP
                    },
                ),
            )
        }
        return combinePlaybackWidgetSizes(normalizedSizes) { size ->
            buildRemoteViews(context, layoutRes, state, visuals, size, includeBitmapPayload)
        }
    }

    private fun combinePlaybackWidgetSizes(
        sizes: List<PlaybackWidgetSize>,
        build: (PlaybackWidgetSize) -> RemoteViews,
    ): RemoteViews {
        if (sizes.size == 1) return build(sizes.first())
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return RemoteViews(build(sizes.last()), build(sizes.first()))
        }
        return RemoteViews(sizes.associate { size ->
            SizeF(size.widthDp.toFloat(), size.heightDp.toFloat()) to build(size)
        })
    }

    private fun applyPlaybackWidgetLayout(
        context: Context,
        views: RemoteViews,
        @LayoutRes layoutRes: Int,
        size: PlaybackWidgetSize,
        hasProgress: Boolean,
    ) {
        val strip = layoutRes == R.layout.widget_playback_4x1 ||
            layoutRes == R.layout.widget_playback_lyric
        val compact = layoutRes == R.layout.widget_playback_2x2
        val density = context.resources.displayMetrics.density
        // 内边距跟布局 XML 对齐（setViewPadding 会覆盖 XML 值，所以这里写成同一套数字）
        //
        // HyperOS 规范要求内容距边缘至少 42px（1080p），换算约 15.3dp。
        // 之前横条用的 10dp、4×2 用的 14dp 都小于这个安全区，
        // 内容正好落进系统 55px 圆角的裁剪弧里——按钮被切角、边缘图标显示异常都是这个原因。
        val safe = WIDGET_SAFE_AREA_DP
        val paddingStart = when {
            strip -> safe + 2
            compact -> safe
            else -> safe + 2
        }
        val paddingEnd = when {
            strip -> safe + 2
            compact -> safe
            else -> safe
        }
        val paddingTop = safe
        val paddingBottom = safe
        views.setViewPadding(
            R.id.widget_main_content,
            (paddingStart * density).roundToInt(), (paddingTop * density).roundToInt(),
            (paddingEnd * density).roundToInt(), (paddingBottom * density).roundToInt(),
        )
        val largeText = context.resources.configuration.fontScale >= 1.3f
        views.setViewVisibility(R.id.widget_status, android.view.View.GONE)
        views.setViewVisibility(
            R.id.widget_subtitle,
            if (largeText && size.heightDp < 130 && !strip) {
                android.view.View.GONE
            } else {
                android.view.View.VISIBLE
            },
        )
        // 4×2 / 2×2 没有收藏和歌词按钮（参考设计的布局只有三键 / 单键）
        views.setViewVisibility(R.id.widget_favorite_touch, android.view.View.GONE)
        views.setViewVisibility(R.id.widget_floating_lyrics_touch, android.view.View.GONE)
        views.setViewVisibility(R.id.widget_elapsed, android.view.View.GONE)
        views.setViewVisibility(R.id.widget_duration, android.view.View.GONE)
        // 进度条默认隐藏，只在 buildRemoteViews 里按播放状态打开（这里拿不到 state）
        views.setViewVisibility(R.id.widget_progress_row, android.view.View.GONE)

        when {
            strip -> {
                // 横条的高度差别很大（56dp 到 90dp 都可能），按钮尺寸按可用高度算，
                // 固定 44dp 在矮格子里会顶破上下安全区被裁掉。
                val availableDp = (size.heightDp - safe * 2).coerceAtLeast(24)
                val buttonDp = availableDp.coerceIn(28, 44)
                views.setTextViewTextSize(
                    R.id.widget_title, TypedValue.COMPLEX_UNIT_SP,
                    if (layoutRes == R.layout.widget_playback_lyric) 18f else 17f,
                )
                views.setTextViewTextSize(
                    R.id.widget_subtitle, TypedValue.COMPLEX_UNIT_SP,
                    if (layoutRes == R.layout.widget_playback_lyric) 12f else 13f,
                )
                applyViewSize(views, R.id.widget_play_pause_touch, buttonDp, buttonDp)
                applyViewSize(views, R.id.widget_play_pause_background, buttonDp - 4, buttonDp - 4)
                val iconDp = (buttonDp - 14).coerceIn(14, 22)
                applyViewSize(views, R.id.widget_play_pause, iconDp, iconDp)
            }
            compact -> {
                // 2×2：文字 14/11，播放键 36dp（原来 40dp 在 2×2 里偏大）
                views.setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_SP, 14f)
                views.setTextViewTextSize(R.id.widget_subtitle, TypedValue.COMPLEX_UNIT_SP, 11f)
                applyViewSize(views, R.id.widget_play_pause_touch, 36, 36)
                applyViewSize(views, R.id.widget_play_pause_background, 36, 36)
                applyViewSize(views, R.id.widget_play_pause, 18, 18)
            }
            else -> {
                // 4×2：封面 80dp，文字 19/14，三键
                views.setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_SP, 19f)
                views.setTextViewTextSize(R.id.widget_subtitle, TypedValue.COMPLEX_UNIT_SP, 14f)
                applyViewSize(views, R.id.widget_album_shell, 80, 80)
                applyViewSize(views, R.id.widget_controls, null, 40)
                applyViewSize(views, R.id.widget_previous, 26, 26)
                applyViewSize(views, R.id.widget_next, 26, 26)
                applyViewSize(views, R.id.widget_play_pause, 30, 30)
            }
        }
    }

    private fun isPlaybackWidgetWithProgress(@LayoutRes layoutRes: Int): Boolean {
        return layoutRes == R.layout.widget_playback_4x2 ||
            layoutRes == R.layout.widget_playback_4x2_expanded
    }

    @LayoutRes
    private fun resolvePlaybackWidgetLayoutRes(
        @LayoutRes layoutRes: Int,
        size: PlaybackWidgetSize,
    ): Int {
        // 歌词组件始终保留歌词布局；其它组件在格子偏矮时退回横条
        if (layoutRes == R.layout.widget_playback_lyric) return layoutRes
        // HyperOS 的标准小部件尺寸只有 2×2 / 4×2 / 4×4，没有 4×1。
        // 之前对 4×1 无条件返回横条布局，被放进 2 行高的格子时，
        // 整个横向布局被纵向拉伸，播放键变得巨大、图标被裁掉两侧。
        // 只有格子确实矮（≤ 90dp）才用横条，否则退到 4×2 正常排版。
        if (layoutRes == R.layout.widget_playback_4x1) {
            return if (size.heightDp <= STRIP_MAX_HEIGHT_DP) {
                R.layout.widget_playback_4x1
            } else {
                resolveFullPlaybackLayoutRes(size)
            }
        }
        if (size.heightDp < PLAYBACK_WIDGET_DEFAULT_HEIGHT_DP && size.widthDp >= 240) {
            return R.layout.widget_playback_4x1
        }
        if (layoutRes == R.layout.widget_playback_2x2) return layoutRes
        return resolveFullPlaybackLayoutRes(size)
    }

    @LayoutRes
    private fun resolveFullPlaybackLayoutRes(size: PlaybackWidgetSize): Int {
        return if (shouldUseExpandedFullPlaybackWidgetLayout(size)) {
            R.layout.widget_playback_4x2_expanded
        } else {
            R.layout.widget_playback_4x2
        }
    }

    private fun applyWidgetControlSizes(
        views: RemoteViews,
        spec: PlaybackWidgetLayoutSpec,
        hasProgress: Boolean,
    ) {
        val regularControls = buildList {
            if (hasProgress) {
                add(R.id.widget_favorite)
            }
            add(R.id.widget_previous)
            add(R.id.widget_next)
            if (hasProgress) {
                add(R.id.widget_floating_lyrics)
            }
        }
        regularControls.forEach { viewId ->
            applyViewSize(
                views = views,
                viewId = viewId,
                widthDp = spec.controlSizeDp,
                heightDp = spec.controlSizeDp,
            )
        }
        applyViewSize(
            views = views,
            viewId = R.id.widget_play_pause_background,
            widthDp = spec.primaryControlSizeDp,
            heightDp = spec.primaryControlSizeDp,
        )
        applyViewSize(
            views = views,
            viewId = R.id.widget_play_pause,
            widthDp = if (hasProgress) 22 else 24,
            heightDp = if (hasProgress) 22 else 24,
        )
    }

    private fun applyViewSize(
        views: RemoteViews,
        viewId: Int,
        widthDp: Int?,
        heightDp: Int?,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return
        }
        widthDp?.let {
            views.setViewLayoutWidth(viewId, it.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
        }
        heightDp?.let {
            views.setViewLayoutHeight(viewId, it.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        return PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    internal fun enabledPlaybackPendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
        enabled: Boolean,
        fallback: PendingIntent,
        receiver: Class<out MemiPlayerBaseWidgetProvider>,
    ): PendingIntent {
        if (!enabled) {
            return fallback
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, receiver).apply {
                this.action = ACTION_PLAYBACK_WIDGET_CONTROL
                data = Uri.Builder()
                    .scheme("memiplayer")
                    .authority("playback-widget")
                    .appendPath(requestCode.toString())
                    .appendPath(action)
                    .build()
                putExtra(EXTRA_PLAYBACK_WIDGET_SERVICE_ACTION, action)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun setControlEnabled(
        views: RemoteViews,
        viewId: Int,
        enabled: Boolean,
    ) {
        views.setBoolean(viewId, "setEnabled", enabled)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setFloat(viewId, "setAlpha", if (enabled) 1f else 0.5f)
        }
    }

    private fun saveState(context: Context, state: PlaybackWidgetState) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_TITLE, state.title)
            putString(KEY_SUBTITLE, state.subtitle)
            putString(KEY_STATUS, state.status)
            putLong(KEY_POSITION_MS, state.positionMs)
            putString(KEY_ELAPSED_TEXT, state.elapsedText)
            putString(KEY_DURATION_TEXT, state.durationText)
            putInt(KEY_PROGRESS, state.progress)
            putBoolean(KEY_HAS_SONG, state.hasSong)
            putBoolean(KEY_IS_PLAYING, state.isPlaying)
            putBoolean(KEY_IS_FAVORITE, state.isFavorite)
            putBoolean(KEY_CAN_TOGGLE_FAVORITE, state.canToggleFavorite)
            putBoolean(KEY_FLOATING_LYRICS_ENABLED, state.isFloatingLyricsEnabled)
            putBoolean(KEY_ARTWORK_READY, state.artworkReady)
            putString(KEY_LYRIC_LINE, state.lyricLine)
        }
    }

    internal fun readState(context: Context): PlaybackWidgetState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_TITLE)) {
            return PlaybackWidgetState.idle(context)
        }
        return PlaybackWidgetState(
            title = prefs.getString(KEY_TITLE, null) ?: context.getString(CoreCommonR.string.app_name),
            subtitle = prefs.getString(KEY_SUBTITLE, null)
                ?: context.getString(CoreCommonR.string.widget_playback_idle_subtitle),
            status = context.getString(
                if (prefs.getBoolean(KEY_HAS_SONG, false)) CoreCommonR.string.widget_playback_paused
                else CoreCommonR.string.widget_playback_ready,
            ),
            positionMs = prefs.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L),
            elapsedText = prefs.getString(KEY_ELAPSED_TEXT, null) ?: "0:00",
            durationText = prefs.getString(KEY_DURATION_TEXT, null) ?: "0:00",
            progress = prefs.getInt(KEY_PROGRESS, 0)
                .coerceIn(0, PLAYBACK_WIDGET_PROGRESS_MAX),
            hasSong = prefs.getBoolean(KEY_HAS_SONG, false),
            // cached metadata cannot prove that a playback service is still running
            isPlaying = false,
            isFavorite = prefs.getBoolean(KEY_IS_FAVORITE, false),
            canToggleFavorite = prefs.getBoolean(KEY_CAN_TOGGLE_FAVORITE, false),
            isFloatingLyricsEnabled = prefs.getBoolean(KEY_FLOATING_LYRICS_ENABLED, false),
            artworkReady = prefs.getBoolean(KEY_ARTWORK_READY, false),
            lyricLine = prefs.getString(KEY_LYRIC_LINE, null).orEmpty(),
        )
    }

    private fun cachedArtworkFile(context: Context): File {
        return File(context.filesDir, ARTWORK_FILE_NAME)
    }

    private fun cachedArtworkTempFile(context: Context): File {
        return File(context.filesDir, ARTWORK_TEMP_FILE_NAME)
    }

    private fun prepareVisuals(
        context: Context,
        state: PlaybackWidgetState,
        artwork: Bitmap?,
    ): PlaybackWidgetVisuals {
        val darkTheme = isDarkTheme(context)
        if (lastDarkTheme != darkTheme) {
            lastArtworkInput = null
            lastWidgetVisuals = null
            lastDarkTheme = darkTheme
        }
        if (!shouldUseCachedPlaybackWidgetArtwork(state)) {
            val retainedVisuals = lastWidgetVisuals
            if (shouldRetainPlaybackWidgetVisuals(state) && retainedVisuals != null) {
                return retainedVisuals
            }
            lastArtworkInput = null
            lastWidgetVisuals = null
            return buildPlaybackWidgetVisuals(null, darkTheme)
        }
        if (artwork == null) {
            return lastWidgetVisuals ?: buildPlaybackWidgetVisuals(
                readCachedArtwork(context, state), darkTheme,
            ).also { lastWidgetVisuals = it }
        }
        if (artwork === lastArtworkInput) {
            return lastWidgetVisuals ?: buildPlaybackWidgetVisuals(artwork, darkTheme).also {
                lastWidgetVisuals = it
            }
        }
        val visuals = buildPlaybackWidgetVisuals(artwork, darkTheme)
        lastArtworkInput = artwork
        lastWidgetVisuals = visuals
        visuals.compactArtwork?.let { saveCachedArtwork(context, it) }
        return visuals
    }

    /**
     * 没有封面时用应用自己的启动图标兜底。
     * 之前用的是 ic_memiplayer_round（那个蓝底 MEMI 文字标），和 App 现在的图标不是一个，
     * 小组件左侧就会显示成"别的应用"的图标。
     */
    private fun appIconArtwork(context: Context): Bitmap {
        cachedAppIconArtwork?.let { return it }
        val icon = runCatching {
            context.packageManager.getApplicationIcon(context.packageName)
        }.getOrNull()
        val bitmap = icon?.toBitmap(APP_ICON_SIZE_PX, APP_ICON_SIZE_PX)
            ?: requireNotNull(
                AppCompatResources.getDrawable(context, R.drawable.ic_memiplayer_round),
            ).toBitmap(APP_ICON_SIZE_PX, APP_ICON_SIZE_PX)
        val rounded = Bitmap.createBitmap(APP_ICON_SIZE_PX, APP_ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(rounded)
        val radius = APP_ICON_SIZE_PX / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawCircle(radius, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        cachedAppIconArtwork = rounded
        return rounded
    }
    private fun saveCachedArtwork(context: Context, artwork: Bitmap) {
        // 落盘只存 192px：这份缓存只在恢复态 / 小组件重建时兜底用，
        // 而写 PNG 是在切歌主线程上跑的，直接存 512px 会多花几十毫秒，
        // 正好压在 Coverflow 滑动上。
        val cached = if (maxOf(artwork.width, artwork.height) > CACHED_ARTWORK_MAX_PX) {
            Bitmap.createScaledBitmap(artwork, CACHED_ARTWORK_MAX_PX, CACHED_ARTWORK_MAX_PX, true)
        } else {
            artwork
        }
        val temporaryFile = cachedArtworkTempFile(context)
        runCatching {
            FileOutputStream(temporaryFile).use { output ->
                check(cached.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
            val targetFile = cachedArtworkFile(context)
            if (!temporaryFile.renameTo(targetFile)) {
                check(!targetFile.exists() || targetFile.delete())
                check(temporaryFile.renameTo(targetFile))
            }
        }.onFailure {
            temporaryFile.delete()
        }
        if (cached !== artwork) cached.recycle()
    }

    private fun readCachedArtwork(
        context: Context,
        state: PlaybackWidgetState,
    ): Bitmap? {
        if (!shouldUseCachedPlaybackWidgetArtwork(state)) {
            return null
        }
        return runCatching {
            BitmapFactory.decodeFile(cachedArtworkFile(context).absolutePath)
        }.getOrNull()
    }

    private fun isDarkTheme(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES

}