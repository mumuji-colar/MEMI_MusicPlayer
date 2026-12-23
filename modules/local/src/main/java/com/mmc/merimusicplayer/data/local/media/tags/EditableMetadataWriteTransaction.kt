package com.mmc.merimusicplayer.data.local.media.tags

import com.mmc.merimusicplayer.data.local.media.LocalMediaMetadataWriteOutcome

internal data class EditableMetadataWriteTransaction(
    val outcome: LocalMediaMetadataWriteOutcome,
    val rollback: (() -> Unit)? = null,
    val commit: (() -> Unit)? = null
)
