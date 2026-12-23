package com.mmc.merimusicplayer.data.local.media.lyrics

import com.mmc.merimusicplayer.data.local.media.LocalLyricsScanMetadata

internal data class LocalLyricsCacheEntry(
    val value: LocalLyricsScanMetadata,
    val cachedAtMs: Long
)
