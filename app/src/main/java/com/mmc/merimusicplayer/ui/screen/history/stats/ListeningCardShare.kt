package com.mmc.merimusicplayer.ui.screen.history.stats

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import com.mmc.merimusicplayer.R as AppR
import com.mmc.merimusicplayer.core.di.AppContainer
import com.mmc.merimusicplayer.data.model.stats.PlaybackStatsPeriod
import com.mmc.merimusicplayer.data.model.stats.TrackStat
import com.mmc.merimusicplayer.data.stats.PlaybackStatsQuery
import com.mmc.merimusicplayer.data.stats.PlaybackStatsSort
import com.mmc.merimusicplayer.data.stats.PlaybackStatsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.Locale

private const val ListeningCardWidthPx = 1080
private const val ListeningCardHeightPx = 1440
private const val ListeningCardCacheDir = "listening_cards"
private const val ListeningCardBrand = "MEMI 輕音"

/** 生成本月聆听名片并调起系统分享（可存入相册/发给好友） */
internal suspend fun createAndShareListeningCard(context: Context) {
    val appContext = context.applicationContext
    val file = withContext(Dispatchers.IO) {
        val repository = AppContainer.playbackStatsRepo
        val nowMs = System.currentTimeMillis()
        val query = PlaybackStatsQuery(
            period = PlaybackStatsPeriod.MONTH,
            sort = PlaybackStatsSort.PLAY_COUNT,
            nowMillis = nowMs,
        )
        val summary = repository.readSummary(query)
        val topTracks = repository.readPage(query, null, 3, false).tracks
        val bitmap = drawListeningCard(appContext, summary, topTracks, nowMs)
        try {
            saveListeningCardFile(appContext, bitmap)
        } finally {
            bitmap.recycle()
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TITLE, context.getString(AppR.string.stats_listening_card_title))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = ClipData.newUri(context.contentResolver, file.name, uri)
    }
    context.startActivity(Intent.createChooser(sendIntent, null))
}

private fun saveListeningCardFile(context: Context, bitmap: Bitmap): File {
    val dir = File(context.cacheDir, ListeningCardCacheDir).apply { if (!exists()) mkdirs() }
    val file = File(dir, "memiplayer-listening-${System.currentTimeMillis()}.png")
    file.outputStream().use { output -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, output) }
    // 只保留最近几张，避免缓存目录膨胀
    dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(6)?.forEach { it.delete() }
    return file
}

private fun drawListeningCard(
    context: Context,
    summary: PlaybackStatsSummary,
    topTracks: List<TrackStat>,
    nowMs: Long,
): Bitmap {
    val width = ListeningCardWidthPx.toFloat()
    val height = ListeningCardHeightPx.toFloat()
    val padding = 88f
    val bitmap = createBitmap(ListeningCardWidthPx, ListeningCardHeightPx)
    val canvas = Canvas(bitmap)

    // 深蓝到墨黑的纵向渐变背景
    canvas.drawRect(
        0f,
        0f,
        width,
        height,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width, height,
                intArrayOf(0xFF1D2638.toInt(), 0xFF121621.toInt(), 0xFF0B0D14.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        },
    )
    // 右上角柔和的色块点缀
    canvas.drawCircle(
        width * 0.88f,
        height * 0.04f,
        360f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 124, 155, 255) },
    )
    canvas.drawCircle(
        width * 0.12f,
        height * 0.78f,
        420f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 255, 176, 120) },
    )

    val accentColor = 0xFF8FB0FF.toInt()
    val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(160, 255, 255, 255)
        textSize = 38f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.08f
    }
    canvas.drawText(ListeningCardBrand, padding, 150f, brandPaint)

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 104f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(context.getString(AppR.string.stats_listening_card_title), padding, 286f, titlePaint)

    val periodLabel = formatListeningCardDateRange(nowMs)
    val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(
        "$periodLabel  ·  ${context.getString(AppR.string.stats_listening_card_subtitle)}",
        padding, 372f, subtitlePaint,
    )

    // 三项统计卡片
    val statsTop = 448f
    val statsHeight = 300f
    canvas.drawRoundRect(
        RectF(padding, statsTop, width - padding, statsTop + statsHeight),
        40f, 40f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 255, 255, 255) },
    )
    val columns = listOf(
        formatListenTime(summary.totalListenMs) to context.getString(AppR.string.stats_listening_card_listen_time),
        summary.totalPlayCount.toString() to context.getString(AppR.string.stats_listening_card_play_count),
        summary.trackCount.toString() to context.getString(AppR.string.stats_listening_card_track_count),
    )
    val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 76f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(170, 255, 255, 255)
        textSize = 34f
        textAlign = Paint.Align.CENTER
    }
    val columnWidth = (width - padding * 2) / 3f
    columns.forEachIndexed { index, (value, label) ->
        val centerX = padding + columnWidth * index + columnWidth / 2f
        canvas.drawText(value, centerX, statsTop + 152f, valuePaint)
        canvas.drawText(label, centerX, statsTop + 216f, labelPaint)
    }

    // 本月最常听
    val topTracksTitleY = statsTop + statsHeight + 124f
    canvas.drawText(
        context.getString(AppR.string.stats_listening_card_top_tracks),
        padding, topTracksTitleY,
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 255, 255, 255)
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        },
    )

    if (topTracks.isEmpty()) {
        canvas.drawText(
            context.getString(AppR.string.stats_listening_card_empty),
            padding, topTracksTitleY + 110f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(150, 255, 255, 255)
                textSize = 42f
            },
        )
    } else {
        val rankPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(160, 255, 255, 255)
            textSize = 34f
        }
        val countPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
            textSize = 38f
            textAlign = Paint.Align.RIGHT
        }
        topTracks.take(3).forEachIndexed { index, track ->
            val rowTop = topTracksTitleY + 60f + index * 142f
            val baseline = rowTop + 70f
            canvas.drawText("${index + 1}", padding, baseline + 4f, rankPaint)
            val textLeft = padding + 74f
            val maxTextWidth = width - padding - textLeft - 120f
            val name = TextUtils.ellipsize(track.name, namePaint, maxTextWidth, TextUtils.TruncateAt.END).toString()
            canvas.drawText(name, textLeft, baseline, namePaint)
            val artist = TextUtils.ellipsize(track.artist, artistPaint, maxTextWidth, TextUtils.TruncateAt.END).toString()
            canvas.drawText(artist, textLeft, baseline + 44f, artistPaint)
            canvas.drawText("×${track.playCount}", width - padding, baseline, countPaint)
        }
    }

    // 页脚
    canvas.drawText(
        "$ListeningCardBrand · $periodLabel",
        padding,
        height - 84f,
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 255, 255, 255)
            textSize = 32f
        },
    )
    return bitmap
}

private fun formatListenTime(totalMs: Long): String {
    val minutes = (totalMs.coerceAtLeast(0L) / 60_000L)
    return if (minutes >= 60) {
        String.format(Locale.US, "%.1fh", minutes / 60f)
    } else {
        "${minutes}min"
    }
}

/** 近 30 天窗口：今天及之前 29 天，例如 11.18–12.17 */
private fun formatListeningCardDateRange(nowMs: Long): String {
    val end = Calendar.getInstance().apply { timeInMillis = nowMs }
    val endLabel = String.format(
        Locale.US, "%02d.%02d",
        end.get(Calendar.MONTH) + 1, end.get(Calendar.DAY_OF_MONTH),
    )
    val start = (end.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -29) }
    val startLabel = String.format(
        Locale.US, "%02d.%02d",
        start.get(Calendar.MONTH) + 1, start.get(Calendar.DAY_OF_MONTH),
    )
    return "$startLabel–$endLabel"
}
