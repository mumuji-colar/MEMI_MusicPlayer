package com.mmc.merimusicplayer.ui.screen.tab.home

import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.data.model.history.PlayedEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ScenePlaylistTest {
    private fun song(id: Long, durationMs: Long = 240_000L) =
        SongItem(id, "Song $id", "Artist", "netease", 0, durationMs, null)

    private fun played(id: Long, playedAt: Long, durationMs: Long = 240_000L) = PlayedEntry(
        id = id,
        name = "Song $id",
        artist = "Artist",
        album = "Album",
        durationMs = durationMs,
        coverUrl = null,
        playedAt = playedAt,
    )

    @Test
    fun `commute playlist stays near thirty minutes and never exceeds twelve songs`() {
        val songs = List(30) { song(it.toLong()) }
        val picked = buildScenePlaylist(
            HomeScenePlaylist.COMMUTE_30MIN,
            history = emptyList(),
            localSongs = songs,
            random = Random(7),
        )
        val totalMs = picked.sumOf { it.durationMs }
        assertTrue(picked.isNotEmpty())
        assertTrue(picked.size <= 12)
        assertTrue("total=$totalMs", totalMs <= 35 * 60_000L)
        assertTrue("total=$totalMs", totalMs >= 25 * 60_000L)
    }

    @Test
    fun `no repeat starts from the songs listened least recently`() {
        val history = listOf(
            played(1, playedAt = 100L),
            played(2, playedAt = 500L),
            played(3, playedAt = 200L),
            played(2, playedAt = 900L),
        )
        val picked = buildScenePlaylist(HomeScenePlaylist.NO_REPEAT, history, emptyList())
        assertEquals(listOf(1L, 3L, 2L), picked.map { it.id })
    }

    @Test
    fun `deep night prefers long tracks`() {
        val songs = listOf(
            song(1, 120_000L),
            song(2, 260_000L),
            song(3, 300_000L),
        )
        val picked = buildScenePlaylist(HomeScenePlaylist.DEEP_NIGHT, emptyList(), songs, Random(3))
        assertEquals(setOf(2L, 3L), picked.map { it.id }.toSet())
    }

    @Test
    fun `focus playlist fills close to an hour`() {
        val songs = List(30) { song(it.toLong(), 240_000L) }
        val picked = buildScenePlaylist(HomeScenePlaylist.FOCUS_60MIN, emptyList(), songs, Random(5))
        val totalMs = picked.sumOf { it.durationMs }
        assertTrue(picked.size <= 20)
        assertTrue("total=$totalMs", totalMs in 55 * 60_000L..65 * 60_000L)
    }
}
