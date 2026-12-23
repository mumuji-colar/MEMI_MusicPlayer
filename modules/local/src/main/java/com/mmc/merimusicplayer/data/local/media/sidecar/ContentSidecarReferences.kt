package com.mmc.merimusicplayer.data.local.media.sidecar

import com.mmc.merimusicplayer.data.local.media.NearbyLyricReferences
import com.mmc.merimusicplayer.data.local.media.document.DocumentChild

internal data class ContentSidecarReferences(
    val metadataReference: String?,
    val lyricReferences: NearbyLyricReferences,
    val mutationParentChildren: List<DocumentChild>? = null,
    val mutationParentChildrenFresh: Boolean = false
)
