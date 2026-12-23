package com.mmc.merimusicplayer.data.local.media.cover

import java.io.File

internal data class DirectoryFileIndex(
    val directoryLastModifiedMs: Long,
    val cachedAtElapsedMs: Long,
    val files: List<File>,
    val directories: List<File>
)
