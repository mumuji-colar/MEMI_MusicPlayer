package com.mmc.merimusicplayer.data.local.media

import com.mmc.merimusicplayer.data.local.media.cover.CoverLookupCache
import com.mmc.merimusicplayer.data.local.media.cover.DirectoryFileIndexCache
import com.mmc.merimusicplayer.data.local.media.cover.EmbeddedCoverCache
import com.mmc.merimusicplayer.data.local.media.cover.FileCoverLookup
import com.mmc.merimusicplayer.data.local.media.cover.LocalCoverResolver
import com.mmc.merimusicplayer.data.local.media.document.DocumentTree
import com.mmc.merimusicplayer.data.local.media.document.DocumentTreeCache
import com.mmc.merimusicplayer.data.local.media.document.LocalAssetCacheInvalidation
import com.mmc.merimusicplayer.data.local.media.inspection.LocalMediaScanner
import com.mmc.merimusicplayer.data.local.media.lyrics.AndroidEmbeddedLyricsProbe
import com.mmc.merimusicplayer.data.local.media.lyrics.EmbeddedLyricsProbe
import com.mmc.merimusicplayer.data.local.media.lyrics.LocalLyricsReader
import com.mmc.merimusicplayer.data.local.media.lyrics.LyricsInspectionLog
import com.mmc.merimusicplayer.data.local.media.lyrics.LyricsLookupCache
import com.mmc.merimusicplayer.data.local.media.metadata.DocumentSidecarWriter
import com.mmc.merimusicplayer.data.local.media.metadata.EditableMediaTargets
import com.mmc.merimusicplayer.data.local.media.metadata.LocalSidecarWriter
import com.mmc.merimusicplayer.data.local.media.sidecar.ContentSidecarLookup
import com.mmc.merimusicplayer.data.local.media.tags.EditableMetadataWriter
import com.mmc.merimusicplayer.data.local.media.tags.EmbeddedTagTransaction

internal class LocalMediaTestGraph {
    val documentCache = DocumentTreeCache()
    val documentTree = DocumentTree(documentCache)
    val embeddedCoverCache = EmbeddedCoverCache()
    val coverCache = CoverLookupCache(embeddedCoverCache)
    val directoryIndex = DirectoryFileIndexCache()
    val fileCoverLookup = FileCoverLookup(coverCache, directoryIndex)
    private val lyricsCache = LyricsLookupCache()
    private val lyricsLog = LyricsInspectionLog()
    val cacheInvalidation = LocalAssetCacheInvalidation(coverCache, directoryIndex, documentCache, lyricsCache)
    val sidecarLookup = ContentSidecarLookup(documentTree, documentCache, fileCoverLookup, embeddedCoverCache)
    val coverResolver = LocalCoverResolver(sidecarLookup, coverCache, documentCache, embeddedCoverCache)
    val editableTargets = EditableMediaTargets(documentTree)
    val documentSidecarWriter = DocumentSidecarWriter(sidecarLookup, documentTree, documentCache, cacheInvalidation)
    val sidecarWriter = LocalSidecarWriter(
        sidecarLookup, documentSidecarWriter, documentTree, editableTargets, fileCoverLookup, cacheInvalidation
    )
    val lyricsReader = lyricsReader(AndroidEmbeddedLyricsProbe)
    val scanner = scanner(AndroidEmbeddedLyricsProbe)

    fun lyricsReader(probe: EmbeddedLyricsProbe): LocalLyricsReader =
        LocalLyricsReader(sidecarLookup, cacheInvalidation, lyricsLog, lyricsCache, probe)

    fun scanner(probe: EmbeddedLyricsProbe): LocalMediaScanner =
        LocalMediaScanner(sidecarLookup, embeddedCoverCache, coverResolver, probe)

    fun metadataWriter(embeddedTags: EmbeddedTagTransaction): EditableMetadataWriter =
        EditableMetadataWriter(
            sidecarLookup, documentSidecarWriter, editableTargets, embeddedTags, cacheInvalidation, sidecarWriter
        )
}
