package com.mmc.merimusicplayer.data.local.media.document

import com.mmc.merimusicplayer.data.local.media.LocalDocumentNavigation

internal data class DocumentNavigationCacheEntry(
    val navigation: LocalDocumentNavigation?,
    val cachedAtMs: Long
)
