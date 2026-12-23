package com.mmc.merimusicplayer.ui.theme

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
 * File: com.mmc.merimusicplayer.ui.theme/MemiTheme
 * Created: 2025/8/8
 */

import android.os.Build
import androidx.compose.animation.core.AnimationConstants
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.mmc.merimusicplayer.data.model.settings.appearance.UiStyle
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.toColorInt
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.mmc.merimusicplayer.data.settings.appearance.ThemeDefaults

private val MemiTypography = Typography()
// popups and menus read extraSmall; 4dp reads as a hard rectangle at modern densities
// 全档位换成连续圆角（和 Clean 风格同一套轮廓），标准风格下输入框/卡片/菜单/弹层都跟着变，
// 圆角半径保持 material3 原值，只把「四分之一圆」换成「苹果那种连续曲率」
private val MemiShapes = Shapes(
    extraSmall = ContinuousRoundedCornerShape(12.dp),
    small = ContinuousRoundedCornerShape(12.dp),
    medium = ContinuousRoundedCornerShape(12.dp),
    large = ContinuousRoundedCornerShape(16.dp),
    extraLarge = ContinuousRoundedCornerShape(28.dp)
)
private const val ThemeColorTransitionDurationMs = 420

internal val LocalMemiTargetColorScheme = staticCompositionLocalOf {
    lightColorScheme()
}

/**
 * 当前**实际生效**的深浅色。
 *
 * 不要直接用 `isSystemInDarkTheme()`：App 支持手动「强制深色 / 跟随系统」，
 * 用户手选深色而系统是浅色（或反过来）时，系统值和真正在用的主题是相反的，
 * 取色就会取反——深色页面配白底黑字、或者浅色页面配白字。
 *
 * 这里直接看最终色板的表面色亮度，走的是 [MemiTheme] 解析后的结果，
 * 手动覆盖、动态取色、Clean 中性色都不会跑偏。
 */
@Composable
internal fun isMemiDarkTheme(): Boolean =
    LocalMemiTargetColorScheme.current.surface.luminance() < 0.5f

@Composable
fun MemiTheme(
    followSystemDark: Boolean,
    forceDark: Boolean,
    dynamicColor: Boolean,
    seedColorHex: String,
    paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    colorSpec: ColorSpec.SpecVersion = ColorSpec.SpecVersion.Default,
    systemDark: Boolean? = null,
    uiStyle: UiStyle = UiStyle.Material,
    liquidGlass: Boolean = false,
    animateColors: Boolean = true,
    neutralSurfaces: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val isDark = when {
        forceDark -> true
        followSystemDark -> systemDark ?: isSystemInDarkTheme()
        else -> false
    }

    // 兜底非法 hex: 解析前归一, 避免坏值使 toColorInt 在主题组合期抛异常崩溃
    val seed = remember(seedColorHex) {
        Color(("#${ThemeDefaults.sanitizeSeedColorHex(seedColorHex)}").toColorInt())
    }
    val accentColorScheme: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            remember(context, LocalConfiguration.current, isDark) {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
        }
        else -> {
            rememberDynamicColorScheme(
                seedColor = seed,
                isDark = isDark,
                // 黑白灰封面的色相不可信, 按调色风格硬补色度会染成紫色
                style = resolveSeedPaletteStyle(seed, paletteStyle),
                specVersion = colorSpec
            )
        }
    }
    val targetColorScheme = remember(accentColorScheme, uiStyle, isDark, neutralSurfaces) {
        if (uiStyle == UiStyle.Clean && neutralSurfaces) {
            cleanColorScheme(accentColorScheme, isDark)
        } else {
            accentColorScheme
        }
    }
    val colorScheme = if (animateColors) {
        animateColorScheme(targetColorScheme)
    } else {
        targetColorScheme
    }
    val baseTokens = neriDesignTokensFor(uiStyle)
    val designTokens = remember(baseTokens, liquidGlass) {
        // 简洁风格已下线，液态玻璃不再需要风格前置条件
        baseTokens.copy(liquidGlass = liquidGlass)
    }

    CompositionLocalProvider(
        LocalMemiTargetColorScheme provides targetColorScheme,
        LocalMemiDesign provides designTokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = if (uiStyle == UiStyle.Clean) CleanTypography else MemiTypography,
            shapes = if (uiStyle == UiStyle.Clean) CleanShapes else MemiShapes
        ) {
            // Mochi 组件（标签栏等）拿同一套配色，主题换色时跟着一起过渡
            MemiMochiTheme(colorScheme = colorScheme) {
                // one provider for both styles: branching around content() would remount the
                // whole app (and its NavController) whenever the style changes
                val materialIndication = LocalIndication.current
                val highlight = rememberUpdatedState(colorScheme.onSurface)
                val cleanIndication = remember { CleanPressIndication(highlight) }
                CompositionLocalProvider(
                    LocalIndication provides if (uiStyle == UiStyle.Clean) cleanIndication else materialIndication,
                    content = content
                )
            }
        }
    }
}

private const val AchromaticSeedChromaThreshold = 0.06f

internal fun isAchromaticSeed(seed: Color): Boolean {
    val maxChannel = maxOf(seed.red, seed.green, seed.blue)
    val minChannel = minOf(seed.red, seed.green, seed.blue)
    return maxChannel - minChannel < AchromaticSeedChromaThreshold
}

internal fun resolveSeedPaletteStyle(seed: Color, requested: PaletteStyle): PaletteStyle =
    if (isAchromaticSeed(seed)) PaletteStyle.Monochrome else requested

private const val CoverSeedBlueHue = 218f
private const val CoverSeedDarkLightness = 0.28f
private const val CoverSeedDarkFloor = 0.06f
private const val CoverSeedGreyChroma = 0.12f

/**
 * Near-black or grey covers have no trustworthy hue; tinting from them yields a muddy pink or
 * purple accent with poor contrast. Such seeds are steered toward blue in proportion to how
 * dark or grey they are, so colourful covers keep their own accent untouched.
 */
internal fun biasCoverSeedTowardBlue(hex: String): String {
    val rgb = ThemeDefaults.sanitizeSeedColorHex(hex).toInt(16)
    val r = (rgb shr 16 and 0xFF) / 255f
    val g = (rgb shr 8 and 0xFF) / 255f
    val b = (rgb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val chroma = max - min
    val lightness = (max + min) / 2f
    val hue = when {
        chroma == 0f -> CoverSeedBlueHue
        max == r -> 60f * (((g - b) / chroma) % 6f)
        max == g -> 60f * ((b - r) / chroma + 2f)
        else -> 60f * ((r - g) / chroma + 4f)
    }.let { (it + 360f) % 360f }
    val saturation = if (chroma == 0f) 0f else chroma / (1f - kotlin.math.abs(2f * lightness - 1f))
    val darkWeight = ((CoverSeedDarkLightness - lightness) /
        (CoverSeedDarkLightness - CoverSeedDarkFloor)).coerceIn(0f, 1f)
    val greyWeight = ((CoverSeedGreyChroma - chroma) / CoverSeedGreyChroma).coerceIn(0f, 1f)
    val weight = maxOf(darkWeight, greyWeight)
    if (weight <= 0f) return hex
    val hueDelta = ((CoverSeedBlueHue - hue) % 360f + 540f) % 360f - 180f
    val biased = Color.hsl(
        hue = (hue + hueDelta * weight + 360f) % 360f,
        saturation = (saturation + (0.62f - saturation) * weight).coerceIn(0f, 1f),
        lightness = (lightness + (0.52f - lightness) * weight).coerceIn(0f, 1f)
    )
    return String.format(java.util.Locale.ROOT, "%06X", biased.toArgb() and 0xFFFFFF)
}

/** 所有色值共用同一条时间曲线；快速切歌时从上一帧显示的颜色接着过渡 */
@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    var previousFrame by remember { mutableLongStateOf(AnimationConstants.UnspecifiedTime) }
    val shown by produceState(initialValue = target, key1 = target) {
        val start = value
        if (start === target) {
            previousFrame = AnimationConstants.UnspecifiedTime
            return@produceState
        }
        val progress = AnimationState(initialValue = 0f, lastFrameTimeNanos = previousFrame)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(ThemeColorTransitionDurationMs, easing = FastOutSlowInEasing),
            sequentialAnimation = true
        ) {
            previousFrame = lastFrameTimeNanos
            this@produceState.value = when (val fraction = value) {
                0f -> start
                1f -> target
                else -> interpolateScheme(start, target, fraction)
            }
        }
        previousFrame = AnimationConstants.UnspecifiedTime
    }
    return shown
}

private fun interpolateScheme(start: ColorScheme, target: ColorScheme, fraction: Float): ColorScheme {
    fun blend(from: Color, to: Color): Color =
        if (from == to || from == Color.Unspecified || to == Color.Unspecified) to
        else lerp(from, to, fraction)

    return target.copy(
        primary = blend(start.primary, target.primary),
        onPrimary = blend(start.onPrimary, target.onPrimary),
        primaryContainer = blend(start.primaryContainer, target.primaryContainer),
        onPrimaryContainer = blend(start.onPrimaryContainer, target.onPrimaryContainer),
        inversePrimary = blend(start.inversePrimary, target.inversePrimary),
        secondary = blend(start.secondary, target.secondary),
        onSecondary = blend(start.onSecondary, target.onSecondary),
        secondaryContainer = blend(start.secondaryContainer, target.secondaryContainer),
        onSecondaryContainer = blend(start.onSecondaryContainer, target.onSecondaryContainer),
        tertiary = blend(start.tertiary, target.tertiary),
        onTertiary = blend(start.onTertiary, target.onTertiary),
        tertiaryContainer = blend(start.tertiaryContainer, target.tertiaryContainer),
        onTertiaryContainer = blend(start.onTertiaryContainer, target.onTertiaryContainer),
        background = blend(start.background, target.background),
        onBackground = blend(start.onBackground, target.onBackground),
        surface = blend(start.surface, target.surface),
        onSurface = blend(start.onSurface, target.onSurface),
        surfaceVariant = blend(start.surfaceVariant, target.surfaceVariant),
        onSurfaceVariant = blend(start.onSurfaceVariant, target.onSurfaceVariant),
        surfaceTint = blend(start.surfaceTint, target.surfaceTint),
        inverseSurface = blend(start.inverseSurface, target.inverseSurface),
        inverseOnSurface = blend(start.inverseOnSurface, target.inverseOnSurface),
        error = blend(start.error, target.error),
        onError = blend(start.onError, target.onError),
        errorContainer = blend(start.errorContainer, target.errorContainer),
        onErrorContainer = blend(start.onErrorContainer, target.onErrorContainer),
        outline = blend(start.outline, target.outline),
        outlineVariant = blend(start.outlineVariant, target.outlineVariant),
        scrim = blend(start.scrim, target.scrim),
        surfaceBright = blend(start.surfaceBright, target.surfaceBright),
        surfaceDim = blend(start.surfaceDim, target.surfaceDim),
        surfaceContainer = blend(start.surfaceContainer, target.surfaceContainer),
        surfaceContainerHigh = blend(start.surfaceContainerHigh, target.surfaceContainerHigh),
        surfaceContainerHighest = blend(start.surfaceContainerHighest, target.surfaceContainerHighest),
        surfaceContainerLow = blend(start.surfaceContainerLow, target.surfaceContainerLow),
        surfaceContainerLowest = blend(start.surfaceContainerLowest, target.surfaceContainerLowest),
        primaryFixed = blend(start.primaryFixed, target.primaryFixed),
        primaryFixedDim = blend(start.primaryFixedDim, target.primaryFixedDim),
        onPrimaryFixed = blend(start.onPrimaryFixed, target.onPrimaryFixed),
        onPrimaryFixedVariant = blend(start.onPrimaryFixedVariant, target.onPrimaryFixedVariant),
        secondaryFixed = blend(start.secondaryFixed, target.secondaryFixed),
        secondaryFixedDim = blend(start.secondaryFixedDim, target.secondaryFixedDim),
        onSecondaryFixed = blend(start.onSecondaryFixed, target.onSecondaryFixed),
        onSecondaryFixedVariant = blend(start.onSecondaryFixedVariant, target.onSecondaryFixedVariant),
        tertiaryFixed = blend(start.tertiaryFixed, target.tertiaryFixed),
        tertiaryFixedDim = blend(start.tertiaryFixedDim, target.tertiaryFixedDim),
        onTertiaryFixed = blend(start.onTertiaryFixed, target.onTertiaryFixed),
        onTertiaryFixedVariant = blend(start.onTertiaryFixedVariant, target.onTertiaryFixedVariant)
    )
}