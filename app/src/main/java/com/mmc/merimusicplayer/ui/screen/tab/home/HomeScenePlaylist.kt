package com.mmc.merimusicplayer.ui.screen.tab.home

import androidx.annotation.StringRes
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.data.history.toSongItem
import com.mmc.merimusicplayer.data.identity.stableKey
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.data.model.history.PlayedEntry
import kotlin.random.Random

/** 首页「场景歌单」：按简单规则从听歌历史 + 本地歌曲里现场组一个队列 */
internal enum class HomeScenePlaylist(
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
) {
    COMMUTE_30MIN(
        CoreCommonR.string.home_scene_commute,
        CoreCommonR.string.home_scene_commute_desc,
    ),
    NO_REPEAT(
        CoreCommonR.string.home_scene_no_repeat,
        CoreCommonR.string.home_scene_no_repeat_desc,
    ),
    DEEP_NIGHT(
        CoreCommonR.string.home_scene_deep_night,
        CoreCommonR.string.home_scene_deep_night_desc,
    ),
    FOCUS_60MIN(
        CoreCommonR.string.home_scene_focus,
        CoreCommonR.string.home_scene_focus_desc,
    ),
}

internal fun buildScenePlaylist(
    scene: HomeScenePlaylist,
    history: List<PlayedEntry>,
    localSongs: List<SongItem>,
    random: Random = Random.Default,
): List<SongItem> {
    val byKey = LinkedHashMap<String, SongItem>()
    localSongs.forEach { byKey.putIfAbsent(it.stableKey(), it) }
    val historySongs = history
        .sortedByDescending { it.playedAt }
        .mapNotNull { entry -> runCatching { entry.toSongItem() }.getOrNull() }
    historySongs.forEach { byKey.putIfAbsent(it.stableKey(), it) }
    val pool = byKey.values.toList()
    if (pool.isEmpty()) return emptyList()
    return when (scene) {
        HomeScenePlaylist.COMMUTE_30MIN -> durationTargetedSongs(
            pool = pool,
            targetMs = 30 * 60_000L,
            toleranceMs = 5 * 60_000L,
            maxSongs = 12,
            random = random,
        )
        // 最久没听过的排前面（从没听过的本地歌排最前），避开最近的循环
        HomeScenePlaylist.NO_REPEAT -> {
            val lastPlayedAt = HashMap<String, Long>()
            history.forEach { entry ->
                val song = runCatching { entry.toSongItem() }.getOrNull() ?: return@forEach
                val key = song.stableKey()
                lastPlayedAt[key] = maxOf(lastPlayedAt[key] ?: 0L, entry.playedAt)
            }
            pool.sortedBy { lastPlayedAt[it.stableKey()] ?: 0L }.take(15)
        }
        // 没有 BPM 数据，用「长曲目」近似安静、慢节奏的深夜歌
        HomeScenePlaylist.DEEP_NIGHT -> pool
            .filter { it.durationMs >= 3 * 60_000L }
            .shuffled(random)
            .take(8)
            .ifEmpty { pool.shuffled(random).take(6) }
        // 专注：避免一两分钟的短曲频繁切歌，尽量填满一小时
        HomeScenePlaylist.FOCUS_60MIN -> durationTargetedSongs(
            pool = pool.filter { it.durationMs >= 2 * 60_000L }.ifEmpty { pool },
            targetMs = 60 * 60_000L,
            toleranceMs = 5 * 60_000L,
            maxSongs = 20,
            random = random,
        )
    }
}

private fun durationTargetedSongs(
    pool: List<SongItem>,
    targetMs: Long,
    toleranceMs: Long,
    maxSongs: Int,
    random: Random,
): List<SongItem> {
    val shuffled = pool.shuffled(random)
    val picked = mutableListOf<SongItem>()
    var totalMs = 0L
    for (song in shuffled) {
        if (picked.size >= maxSongs) break
        val duration = song.durationMs.takeIf { it > 0L } ?: 240_000L
        if (picked.isNotEmpty() && totalMs + duration > targetMs + toleranceMs) continue
        picked += song
        totalMs += duration
        if (totalMs >= targetMs - toleranceMs) break
    }
    return picked.ifEmpty { shuffled.take(maxSongs.coerceAtMost(10)) }
}
