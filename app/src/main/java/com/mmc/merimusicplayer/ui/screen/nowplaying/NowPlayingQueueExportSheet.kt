package com.mmc.merimusicplayer.ui.screen.nowplaying

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CoroutineScope
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.data.local.playlist.LocalPlaylistRepository
import com.mmc.merimusicplayer.data.local.playlist.launchLocalPlaylistMutation
import com.mmc.merimusicplayer.data.local.playlist.system.LocalFilesPlaylist
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.data.model.playlist.LocalPlaylist
import com.mmc.merimusicplayer.ui.component.playlist.PlaylistExportSheet
import com.mmc.merimusicplayer.ui.component.playlist.showPlaylistBatchExportAddedResult
import com.mmc.merimusicplayer.ui.component.playlist.showPlaylistBatchExportCreatedResult

/** 播放列表后面那个页面的提示位置；确认导出后播放列表随即关闭，结果只能显示在这里 */
@Immutable
internal data class QueueExportFeedback(val scope: CoroutineScope, val snackbarHostState: SnackbarHostState)

/** [feedback] 为空时走全局反馈，只适合全局提示没有被挡住的页面 */
@Composable
internal fun NowPlayingQueueExportSheet(
    songs: List<SongItem>,
    playlists: List<LocalPlaylist>,
    repository: LocalPlaylistRepository,
    scope: CoroutineScope,
    feedback: QueueExportFeedback?,
    onDismissRequest: () -> Unit,
    onExported: () -> Unit
) {
    val context = LocalContext.current
    val feedbackScope = feedback?.scope ?: scope
    val feedbackHostState = feedback?.snackbarHostState
    PlaylistExportSheet(
        title = stringResource(CoreCommonR.string.playlist_export_to_local),
        playlists = playlists.filterNot { LocalFilesPlaylist.isSystemPlaylist(it, context) },
        selectedCount = songs.size,
        onDismissRequest = onDismissRequest,
        onCreateAndExport = { name ->
            scope.launchLocalPlaylistMutation(
                operation = "createPlaylistFromNowPlayingQueue",
                onResult = { result ->
                    feedbackScope.showPlaylistBatchExportCreatedResult(context, feedbackHostState, repository, result)
                }
            ) {
                repository.createPlaylistWithSongs(name, songs)
            }
            onExported()
        },
        onExportToPlaylist = { playlist ->
            scope.launchLocalPlaylistMutation(
                operation = "exportSongsFromNowPlayingQueue",
                onResult = { result ->
                    feedbackScope.showPlaylistBatchExportAddedResult(
                        context, feedbackHostState, repository, playlist.id, playlist.name, result
                    )
                }
            ) {
                repository.addSongsToPlaylistWithResult(playlist.id, songs)
            }
            onExported()
        }
    )
}
