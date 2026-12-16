@file:Suppress("DEPRECATION")

package com.mmc.merimusicplayer.ui.theme.background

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
 * File: com.mmc.merimusicplayer.ui.theme.background/CustomBackground
 * Created: 2025/8/19
 */

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.renderscript.Allocation
import android.renderscript.Element
import android.renderscript.RenderScript
import android.renderscript.ScriptIntrinsicBlur
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import coil.request.CachePolicy
import com.mmc.merimusicplayer.common.R as CoreCommonR
import coil.request.ImageRequest
import coil.size.Size
import coil.transform.Transformation
import androidx.compose.material3.MaterialTheme
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale


@Composable
fun CustomBackground(
    imageUri: String?,
    blur: Float,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    if (imageUri != null) {
        val context = LocalContext.current
        val composeResources = LocalResources.current
        val backgroundBaseColor = MaterialTheme.colorScheme.background
        val legacyBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0f else blur

        val imageRequest = remember(context, imageUri, legacyBlur) {
            ImageRequest.Builder(context)
                .data(imageUri.toUri())
                .crossfade(false)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .transformations(
                    if (legacyBlur > 0f) {
                        listOf(BlurTransformation(context, radius = legacyBlur))
                    } else {
                        emptyList()
                    }
                )
                .build()
        }

        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backgroundBaseColor)
            )
            AsyncImage(
                model = imageRequest,
                contentDescription = composeResources.getString(CoreCommonR.string.cd_app_background),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .let { base ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blur > 0f) {
                            base.blur(blur.dp)
                        } else {
                            base
                        }
                    }
                    .alpha(alpha)
            )
        }
    }
}

/**
 * 一个利用 RenderScript 实现高性能高斯模糊的 Coil Transformation
 *
 * @param context Context
 * @param radius 模糊强度, 建议范围 [0, 500]
 * 内部会根据强度调整半径与缩放
 */
class BlurTransformation(
    private val context: Context,
    private val radius: Float,
) : Transformation {

    /**
     * 为 Coil 缓存提供一个唯一的 Key
     * 这样不同模糊半径的图片缓存不会冲突
     */
    override val cacheKey: String = "${this::class.java.name}-$radius"

    override fun equals(other: Any?): Boolean {
        return other is BlurTransformation &&
            radius.toBits() == other.radius.toBits()
    }

    override fun hashCode(): Int = radius.toBits()

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val strength = radius.coerceAtLeast(0f)
        if (strength <= 0f) return input
        // 复用 RenderScript 实例：RenderScript.create() 会初始化整个 RS 运行时
        // （加载 native 库、建 context），单次就要几十毫秒。
        // 原来每张图都 create 一次再 destroy 一次，切歌时当前封面加前后两个邻居
        // 一共三张，光建上下文就要一两百毫秒，正好压在 Coverflow 的滚动上。
        val rs = sharedRenderScript(context)
        var inputAllocation: Allocation? = null
        var outputAllocation: Allocation? = null
        var script: ScriptIntrinsicBlur? = null
        try {
            val maxRadius = 25f
            val scaleFactor = (strength / maxRadius).coerceAtLeast(1f).coerceAtMost(20f)
            val targetBitmap = if (scaleFactor > 1f) {
                val targetWidth = (input.width / scaleFactor).toInt().coerceAtLeast(1)
                val targetHeight = (input.height / scaleFactor).toInt().coerceAtLeast(1)
                input.scale(targetWidth, targetHeight, true)
            } else {
                input
            }

            inputAllocation = Allocation.createFromBitmap(rs, targetBitmap)
            outputAllocation = Allocation.createTyped(rs, inputAllocation.type)

            script = ScriptIntrinsicBlur.create(rs, Element.U8_4(rs))

            script.setRadius(strength.coerceIn(0.1f, maxRadius))
            script.setInput(inputAllocation)
            script.forEach(outputAllocation) // 执行模糊处理

            val baseConfig = input.config ?: Bitmap.Config.ARGB_8888
            val intermediate = createBitmap(targetBitmap.width, targetBitmap.height, baseConfig)
            outputAllocation.copyTo(intermediate)

            return if (scaleFactor > 1f) {
                intermediate.scale(input.width, input.height, true)
            } else {
                intermediate
            }
        } finally {
            // allocation 和 script 是每次调用的临时对象，照常回收
            script?.destroy()
            outputAllocation?.destroy()
            inputAllocation?.destroy()
            // rs 故意不 destroy：它是跨调用复用的，销毁反而会丢掉已初始化的运行时
        }
    }

    private companion object {
        /**
         * Coil 的 transform 跑在后台线程，可能并发，所以按线程各留一份。
         * 线程池通常只有几个线程，内存代价可以忽略。
         */
        private val renderScriptByThread = object : ThreadLocal<RenderScript?>() {
            override fun initialValue(): RenderScript? = null
        }

        private fun sharedRenderScript(context: Context): RenderScript {
            renderScriptByThread.get()?.let { return it }
            return RenderScript.create(context.applicationContext).also {
                renderScriptByThread.set(it)
            }
        }
    }
}
