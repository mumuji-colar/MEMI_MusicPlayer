package com.mmc.merimusicplayer.ui.screen.tab.home

import androidx.annotation.StringRes
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.data.history.toSongItem
import com.mmc.merimusicplayer.data.identity.stableKey
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.data.model.history.PlayedEntry
import kotlin.random.Random

/** 首页「场景歌单」：按简单规则从听歌历史 + 本地歌曲里现场组一个队列 */
internal enum class HomeScenePlaylist(@StringRes val titleRes: Int) {
    COMMUTE_30MIN(CoreCommonR.string.home_scene_commute),
    NO_REPEAT(CoreCommonR.string.home_scene_no_repeat),
    DEEP_NIGHT(CoreCommonR.string.home_scene_deep_night),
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
        HomeScenePlaylist.COMMUTE_30MIN -> commuteSongs(pool, random)
        // 从最久没听的开始排，尽量避开最近循环的歌
        HomeScenePlaylist.NO_REPEAT -> historySongs
            .asReversed()
            .distinctBy { it.stableKey() }
            .take(15)
            .ifEmpty { pool.take(12) }
        // 没有 BPM 数据，用「长曲目」近似安静、慢节奏的深夜歌
        HomeScenePlaylist.DEEP_NIGHT -> pool
            .filter { it.durationMs >= 3 * 60_000L }
            .shuffled(random)
            .take(8)
            .ifEmpty { pool.shuffled(random).take(6) }
    }
}

private fun commuteSongs(pool: List<SongItem>, random: Random): List<SongItem> {
    val shuffled = pool.shuffled(random)
    val picked = mutableListOf<SongItem>()
    var totalMs = 0L
    val targetMs = 30 * 60_000L
    for (song in shuffled) {
        if (picked.size >= 12) break
        val duration = song.durationMs.takeIf { it > 0L } ?: 240_000L
        if (picked.isNotEmpty() && totalMs + duration > targetMs + 5 * 60_000L) continue
        picked += song
        totalMs += duration
        if (totalMs >= targetMs - 5 * 60_000L) break
    }
    return picked.ifEmpty { shuffled.take(10) }
}
