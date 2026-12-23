package com.mmc.merimusicplayer.data.local.media.document

data class DocumentChild(
    val documentId: String,
    val displayName: String,
    val isDirectory: Boolean,
    val uri: String,
    val createdByCurrentMutation: Boolean = false
)
