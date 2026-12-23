package com.mmc.merimusicplayer.data.local.media.document

import com.mmc.merimusicplayer.data.local.media.NearbyLyricReferences

internal data class DocumentLyricReferenceResolution(
    val references: NearbyLyricReferences,
    val createdReferences: Map<String, DocumentChild>,
    val lookupSucceeded: Boolean = true
)
