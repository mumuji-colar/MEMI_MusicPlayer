package com.mmc.merimusicplayer.ui.screen.tab.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.core.di.AppContainer
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.data.model.history.PlayedEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.shape.MochiRoundedRectangle

/** 首页「场景歌单」卡片：通勤 / 不想听重复 / 深夜长曲，点一下直接生成播放队列 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeScenePlaylistsCard(
    localSongs: List<SongItem>,
    onPlay: (List<SongItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    var history by remember { mutableStateOf<List<PlayedEntry>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(appContext) {
        val entries = withContext(Dispatchers.IO) {
            runCatching { AppContainer.playHistoryRepo.syncSnapshot() }.getOrDefault(emptyList())
        }
        history = entries
        loaded = true
    }
    if (!loaded) return
    if (history.isEmpty() && localSongs.isEmpty()) return

    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MochiRoundedRectangle(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = stringResource(CoreCommonR.string.home_scene_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(CoreCommonR.string.home_scene_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeScenePlaylist.entries.forEach { scene ->
                    FilledTonalButton(
                        onClick = {
                            val songs = buildScenePlaylist(scene, history, localSongs)
                            if (songs.isNotEmpty()) onPlay(songs)
                        },
                    ) {
                        Text(stringResource(scene.titleRes))
                    }
                }
            }
        }
    }
}
