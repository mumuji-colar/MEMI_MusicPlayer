package com.mmc.merimusicplayer.widget

import android.content.Context
import androidx.core.content.edit

/** 桌面小组件的外观风格。默认沿用从封面取色的毛玻璃。 */
enum class PlaybackWidgetStyle(val storageKey: String) {
    FROSTED("frosted"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): PlaybackWidgetStyle =
            entries.firstOrNull { it.storageKey == key } ?: FROSTED
    }
}

/** 小组件外观偏好：样式 + 是否翻面显示歌词。和播放状态分开存，避免状态恢复时被覆盖。 */
object PlaybackWidgetPreferences {
    private const val PREFS_NAME = "memiplayer_widget_appearance"
    private const val KEY_STYLE = "widget_style"
    private const val KEY_FLIPPED = "widget_flipped"

    fun style(context: Context): PlaybackWidgetStyle {
        val key = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_STYLE, null)
        return PlaybackWidgetStyle.fromKey(key)
    }

    fun setStyle(context: Context, style: PlaybackWidgetStyle) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_STYLE, style.storageKey)
        }
    }

    fun isFlipped(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_FLIPPED, false)

    fun setFlipped(context: Context, flipped: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_FLIPPED, flipped)
        }
    }
}
