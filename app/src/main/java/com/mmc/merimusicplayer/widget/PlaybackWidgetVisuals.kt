package com.mmc.merimusicplayer.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import kotlin.math.roundToInt

internal data class PlaybackWidgetVisuals(
    val artwork: Bitmap?,
    val compactArtwork: Bitmap?,
    /** 模糊封面铺满整块背景（4×2 / 4×1 / 2×2 均用），null 时退回纯色 */
    val backdropBitmap: Bitmap?,
    val primaryControl: Bitmap?,
    val backgroundColor: Int = 0xFFF4F7F4.toInt(),
    val textPrimary: Int = 0xFF1C2521.toInt(),
    val textSecondary: Int = 0xFF48534D.toInt(),
    val controlTint: Int = textPrimary,
    val primaryControlTint: Int = 0xFF142B20.toInt(),
    /**
     * 压在封面 / 磨砂底上的文字颜色。按封面下半部分的亮度自动选择：
     * 深色封面配白字 + 深色遮罩，浅色封面配近黑字 + 白色遮罩。
     */
    val onArtworkTextPrimary: Int = 0xFFFFFFFF.toInt(),
    val onArtworkTextSecondary: Int = 0xD9FFFFFF.toInt(),
    /** true 表示封面上半部偏暗，需要深色渐变遮罩才能压住白字 */
    val useDarkScrim: Boolean = true,
)

internal fun buildPlaybackWidgetVisuals(
    artwork: Bitmap?,
    isDarkTheme: Boolean = false,
): PlaybackWidgetVisuals {
    val squareArtwork = artwork?.takeIf { it.width > 0 && it.height > 0 }?.toSquareBitmap()
    val palette = playbackWidgetPalette(
        seedColor = squareArtwork?.sampleThemeSeed() ?: Color.rgb(106, 163, 134),
        isDarkTheme = isDarkTheme,
    )
    if (squareArtwork == null) {
        return PlaybackWidgetVisuals(
            artwork = null,
            compactArtwork = null,
            backdropBitmap = null,
            primaryControl = null,
            backgroundColor = palette.backgroundColor,
            textPrimary = palette.textPrimary,
            textSecondary = palette.textSecondary,
            controlTint = palette.textPrimary,
            primaryControlTint = palette.primaryControlTint,
        )
    }
    val roundedArtwork = squareArtwork.toRoundedArtworkBitmap()
    // 文字压在封面 / 磨砂底上时，颜色要跟封面下半部分的亮度走，
    // 否则浅色封面上白字、深色封面上黑字都会糊成一片。
    val bottomLuminance = squareArtwork.bottomRegionLuminance()
    val useDarkScrim = bottomLuminance < 0.46f
    return PlaybackWidgetVisuals(
        artwork = roundedArtwork,
        compactArtwork = squareArtwork,
        backdropBitmap = squareArtwork,  // 调用方按实际尺寸调用 playbackWidgetBackdrop()
        primaryControl = createPrimaryControl(palette.primaryControlColor),
        backgroundColor = palette.backgroundColor,
        textPrimary = palette.textPrimary,
        textSecondary = palette.textSecondary,
        controlTint = palette.textPrimary,
        primaryControlTint = palette.primaryControlTint,
        onArtworkTextPrimary = if (useDarkScrim) Color.WHITE else Color.rgb(24, 32, 27),
        onArtworkTextSecondary = if (useDarkScrim) 0xD9FFFFFF.toInt() else Color.rgb(62, 74, 68),
        useDarkScrim = useDarkScrim,
    )
}

/**
 * 取封面下半部分（文字所在区域）的平均亮度，0 = 全黑，1 = 全白。
 * 采样步长自适应，512px 封面也只走几百个点。
 */
private fun Bitmap.bottomRegionLuminance(): Float {
    if (width <= 0 || height <= 0) return 0.5f
    val startY = (height * 0.55f).toInt().coerceIn(0, height - 1)
    val stepX = (width / 24).coerceAtLeast(1)
    val stepY = ((height - startY) / 12).coerceAtLeast(1)
    var total = 0f
    var samples = 0
    var y = startY
    while (y < height) {
        var x = 0
        while (x < width) {
            val color = this[x, y]
            if ((color ushr 24) > 24) {
                val red = (color ushr 16 and 0xFF) / 255f
                val green = (color ushr 8 and 0xFF) / 255f
                val blue = (color and 0xFF) / 255f
                total += 0.2126f * red + 0.7152f * green + 0.0722f * blue
                samples++
            }
            x += stepX
        }
        y += stepY
    }
    return if (samples == 0) 0.5f else total / samples
}

private data class PlaybackWidgetPalette(
    val backgroundColor: Int,
    val primaryControlColor: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val primaryControlTint: Int,
)

private fun playbackWidgetPalette(
    seedColor: Int,
    isDarkTheme: Boolean,
): PlaybackWidgetPalette {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seedColor, hsl)
    hsl[1] = (hsl[1] * 1.35f).coerceAtMost(1f)
    val saturatedSeed = ColorUtils.HSLToColor(hsl)
    // 4×2 是「白底卡片」：底色和文字保持中性，只让主色参与播放键点缀。
    // 之前把封面主色混进背景和文字（0.74 / 0.94 的混合比），陶喆那张蓝专辑会让整块
    // 卡片发蓝灰、字色也发蓝，和预览图里干净的 #FDFBFA + 近黑字差得很远。
    val surface = if (isDarkTheme) Color.rgb(22, 24, 26) else Color.rgb(253, 251, 250)
    val textBase = if (isDarkTheme) Color.rgb(244, 246, 245) else Color.rgb(28, 37, 33)
    val secondaryBase = if (isDarkTheme) Color.rgb(198, 206, 202) else Color.rgb(90, 102, 96)
    return PlaybackWidgetPalette(
        backgroundColor = surface,
        primaryControlColor = ColorUtils.blendARGB(saturatedSeed, Color.WHITE, 0.50f),
        textPrimary = textBase,
        textSecondary = secondaryBase,
        primaryControlTint = Color.rgb(12, 24, 18),
    )
}

/**
 * 封面解码上限。80dp 的封面在 3x 屏要 240px，192px 会被拉伸发糊；
 * 512px 给到 2x 余量，缩略图和桌面都够锐利。模糊底图也复用这份高质量源。
 */
private const val ARTWORK_MAX_DIMENSION_PX = 512
private const val SURFACE_MAX_DIMENSION_PX = 1024
/**
 * 磨砂底图先缩到这个尺寸再做盒式模糊。40px 太粗，放大后是「色块糊」；
 * 96px 配半径 3 得到接近毛玻璃的柔和过渡。
 */
private const val BACKDROP_BLUR_SOURCE_MAX_PX = 96
/** 模糊半径：数字越大越糊，5 比 3 明显更接近毛玻璃 */
private const val BACKDROP_BLUR_RADIUS_PX = 5
/** 磨砂底图饱和度补偿：模糊会拉低观感饱和度，补回来才不发灰 */
private const val BACKDROP_SATURATION_BOOST = 1.18f
private const val PRIMARY_CONTROL_SIZE_PX = 96
private const val MINI_SCRIM_START_COLOR = 0x99000000.toInt()
private const val MINI_SCRIM_END_COLOR = 0xB3000000.toInt()

internal fun playbackWidgetSurface(
    size: PlaybackWidgetSize,
    cornerRadiusDp: Float,
    color: Int,
    renderScale: Float = 1f,
): Bitmap {
    val scale = minOf(renderScale, SURFACE_MAX_DIMENSION_PX.toFloat() / maxOf(size.widthDp, size.heightDp))
    val width = (size.widthDp * scale).roundToInt().coerceAtLeast(1)
    val height = (size.heightDp * scale).roundToInt().coerceAtLeast(1)
    val path = playbackWidgetCornerPath(
        width = width.toFloat(),
        height = height.toFloat(),
        cornerRadius = cornerRadiusDp * scale,
    )
    return createBitmap(width, height).also { output ->
        Canvas(output).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }
}

internal fun playbackWidgetBackdrop(
    artwork: Bitmap,
    size: PlaybackWidgetSize,
    cornerRadiusDp: Float,
    applyScrim: Boolean = false,
    renderScale: Float = 1f,
): Bitmap {
    // bitmap clipping also works on launchers where XML cannot clip the root view
    val output = playbackWidgetSurface(size, cornerRadiusDp, Color.WHITE, renderScale)
    val width = output.width
    val height = output.height
    val blurSource = playbackWidgetBlurSource(artwork, width, height)
    val target = RectF(0f, 0f, width.toFloat(), height.toFloat())
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        // an opaque base keeps the scrim readable even when cover pixels are transparent
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    canvas.drawBitmap(blurSource, null, target, paint)
    blurSource.recycle()
    if (applyScrim) {
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        paint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            MINI_SCRIM_START_COLOR, MINI_SCRIM_END_COLOR,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(target, paint)
    }
    return output
}

/**
 * 按目标比例居中裁切封面并逐级缩到很小，放大时由双线性过滤得到柔和的模糊底图，
 * 避免 192px 封面被直接拉伸到整块小组件时显得发糊发虚
 */
internal fun playbackWidgetBlurSource(artwork: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
    val cropWidth = minOf(artwork.width, (artwork.height * targetWidth.toFloat() / targetHeight).roundToInt())
        .coerceAtLeast(1)
    val cropHeight = minOf(artwork.height, (artwork.width * targetHeight.toFloat() / targetWidth).roundToInt())
        .coerceAtLeast(1)
    val left = (artwork.width - cropWidth) / 2
    val top = (artwork.height - cropHeight) / 2
    val scale = minOf(1f, BACKDROP_BLUR_SOURCE_MAX_PX.toFloat() / maxOf(cropWidth, cropHeight))
    val blurWidth = (cropWidth * scale).roundToInt().coerceAtLeast(1)
    val blurHeight = (cropHeight * scale).roundToInt().coerceAtLeast(1)
    var current = artwork
    var currentSource = Rect(left, top, left + cropWidth, top + cropHeight)
    // halving first keeps every bilinear step within 2x so cover details average instead of aliasing
    while (maxOf(currentSource.width(), currentSource.height()) / 2 >= maxOf(blurWidth, blurHeight)) {
        val halved = scaledBitmap(
            current,
            currentSource,
            (currentSource.width() / 2).coerceAtLeast(blurWidth),
            (currentSource.height() / 2).coerceAtLeast(blurHeight),
        )
        if (current !== artwork) current.recycle()
        current = halved
        currentSource = Rect(0, 0, halved.width, halved.height)
    }
    val blurSource = scaledBitmap(current, currentSource, blurWidth, blurHeight)
    if (current !== artwork) current.recycle()
    val pixels = IntArray(blurWidth * blurHeight)
    blurSource.getPixels(pixels, 0, blurWidth, 0, 0, blurWidth, blurHeight)
    val horizontal = boxBlurPass(pixels, blurWidth, blurHeight, BACKDROP_BLUR_RADIUS_PX, horizontal = true)
    val blurred = boxBlurPass(horizontal, blurWidth, blurHeight, BACKDROP_BLUR_RADIUS_PX, horizontal = false)
    // 模糊会把颜色揉向灰，补回一点饱和度，磨砂面才不发浑
    val saturated = boostSaturation(blurred, BACKDROP_SATURATION_BOOST)
    blurSource.setPixels(saturated, 0, blurWidth, 0, 0, blurWidth, blurHeight)
    return blurSource
}

/**
 * 逐像素提升 HSL 饱和度（保持亮度不变）。
 * 只作用于磨砂底图这种小尺寸位图，96×96 的像素量对切歌路径可以忽略。
 */
private fun boostSaturation(pixels: IntArray, factor: Float): IntArray {
    val out = IntArray(pixels.size)
    val hsl = FloatArray(3)
    for (index in pixels.indices) {
        val color = pixels[index]
        val alpha = color ushr 24
        if (alpha == 0) {
            out[index] = color
            continue
        }
        ColorUtils.colorToHSL(color or 0xFF000000.toInt(), hsl)
        hsl[1] = (hsl[1] * factor).coerceIn(0f, 1f)
        val boosted = ColorUtils.HSLToColor(hsl)
        out[index] = (alpha shl 24) or (boosted and 0x00FFFFFF)
    }
    return out
}

/** 单方向盒式模糊，边缘取最近像素；横竖各一次即可近似高斯模糊 */
internal fun boxBlurPass(
    source: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    horizontal: Boolean,
): IntArray {
    val output = IntArray(source.size)
    val lineCount = if (horizontal) height else width
    val lineLength = if (horizontal) width else height
    val taps = radius * 2 + 1
    for (line in 0 until lineCount) {
        for (position in 0 until lineLength) {
            var alpha = 0
            var red = 0
            var green = 0
            var blue = 0
            for (offset in -radius..radius) {
                val sample = (position + offset).coerceIn(0, lineLength - 1)
                val color = if (horizontal) source[line * width + sample] else source[sample * width + line]
                alpha += color ushr 24
                red += color ushr 16 and 0xFF
                green += color ushr 8 and 0xFF
                blue += color and 0xFF
            }
            val index = if (horizontal) line * width + position else position * width + line
            output[index] = (alpha / taps shl 24) or (red / taps shl 16) or (green / taps shl 8) or (blue / taps)
        }
    }
    return output
}

private fun scaledBitmap(source: Bitmap, sourceRect: Rect, width: Int, height: Int): Bitmap {
    return createBitmap(width, height).also { output ->
        Canvas(output).drawBitmap(
            source,
            sourceRect,
            Rect(0, 0, width, height),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
    }
}

private fun Bitmap.toSquareBitmap(): Bitmap {
    val sourceSize = minOf(width, height)
    val left = (width - sourceSize) / 2
    val top = (height - sourceSize) / 2
    val targetSize = sourceSize.coerceAtMost(ARTWORK_MAX_DIMENSION_PX)
    return createBitmap(targetSize, targetSize).also { output ->
        Canvas(output).drawBitmap(
            this,
            Rect(left, top, left + sourceSize, top + sourceSize),
            Rect(0, 0, targetSize, targetSize),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )
    }
}

/**
 * 封面圆角化，并叠一层顶部高光和 1px 内描边。
 *
 * 刻意不预留投影边距：小组件里这张图是铺满 80dp 容器的缩略图，
 * 一旦四周留透明边，封面就会缩在中间显得比容器的框小一圈。
 * 投影改为画在内部边缘（内阴影），既有厚度感又不吃掉封面面积。
 */
private fun Bitmap.toRoundedArtworkBitmap(cornerFraction: Float = 0.155f): Bitmap {
    val output = createBitmap(width, height)
    val canvas = Canvas(output)
    val left = 0f
    val top = 0f
    val right = width.toFloat()
    val bottom = height.toFloat()
    val radius = (width * cornerFraction).coerceIn(0f, minOf(width, height) / 2f)

    // 1) 封面本体（圆角裁切，铺满整块）
    val coverPath = playbackWidgetCornerPath(width.toFloat(), height.toFloat(), radius)
    canvas.save()
    canvas.clipPath(coverPath)
    canvas.drawBitmap(this, null, RectF(left, top, right, bottom), Paint(Paint.FILTER_BITMAP_FLAG))
    // 2) 顶部下滑的高光，模拟玻璃表面
    canvas.drawRect(
        left,
        top,
        right,
        bottom,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left, top + height * 0.5f,
                Color.argb(38, 255, 255, 255), Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        },
    )
    // 3) 底部内阴影，给一点厚度
    canvas.drawRect(
        left,
        top + height * 0.72f,
        right,
        bottom,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top + height * 0.72f, left, bottom,
                Color.TRANSPARENT, Color.argb(40, 0, 0, 0),
                Shader.TileMode.CLAMP,
            )
        },
    )
    canvas.restore()

    // 4) 内描边，边缘利落
    val strokeWidth = (width * 0.006f).coerceAtLeast(1f)
    canvas.drawPath(
        playbackWidgetCornerPath(
            width = width - strokeWidth * 2,
            height = height - strokeWidth * 2,
            cornerRadius = radius - strokeWidth / 2,
        ).apply {
            offset(strokeWidth / 2, strokeWidth / 2)
        },
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = Color.argb(52, 255, 255, 255)
        },
    )
    return output
}

private fun playbackWidgetCornerPath(
    width: Float,
    height: Float,
    cornerRadius: Float,
): Path {
    val radius = cornerRadius.coerceIn(0f, minOf(width, height) / 2f)
    return Path().apply {
        addRoundRect(0f, 0f, width, height, radius, radius, Path.Direction.CW)
    }
}

private fun Bitmap.sampleThemeSeed(): Int {
    val stepX = (width / 48).coerceAtLeast(1)
    val stepY = (height / 48).coerceAtLeast(1)
    var red = 0f
    var green = 0f
    var blue = 0f
    var weightTotal = 0f
    var y = 0
    while (y < height) {
        var x = 0
        while (x < width) {
            val color = this[x, y]
            val alpha = color ushr 24 and 0xFF
            if (alpha > 24) {
                val sampleRed = color ushr 16 and 0xFF
                val sampleGreen = color ushr 8 and 0xFF
                val sampleBlue = color and 0xFF
                val maximum = maxOf(sampleRed, sampleGreen, sampleBlue)
                val minimum = minOf(sampleRed, sampleGreen, sampleBlue)
                val saturation = if (maximum == 0) 0f else {
                    (maximum - minimum).toFloat() / maximum
                }
                val brightness = maximum / 255f
                val weight = 0.25f + saturation * 1.4f +
                    if (brightness in 0.12f..0.95f) 0.25f else 0f
                red += sampleRed * weight
                green += sampleGreen * weight
                blue += sampleBlue * weight
                weightTotal += weight
            }
            x += stepX
        }
        y += stepY
    }
    if (weightTotal <= 0f) {
        return Color.rgb(112, 112, 112)
    }
    return Color.rgb(
        (red / weightTotal).toInt().coerceIn(0, 255),
        (green / weightTotal).toInt().coerceIn(0, 255),
        (blue / weightTotal).toInt().coerceIn(0, 255),
    )
}

private fun createPrimaryControl(color: Int): Bitmap {
    val output = createBitmap(PRIMARY_CONTROL_SIZE_PX, PRIMARY_CONTROL_SIZE_PX)
    val center = PRIMARY_CONTROL_SIZE_PX / 2f
    val radius = center - 4f
    Canvas(output).drawCircle(
        center,
        center,
        radius,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color },
    )
    return output
}
