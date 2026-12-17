package com.mmc.merimusicplayer.ui.screen.tab.home

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.core.di.AppContainer
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.data.model.history.PlayedEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.shape.MochiRoundedRectangle

/** 首页「场景歌单」卡片：四张场景小卡，点一下直接生成播放队列 */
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

    val scenes = HomeScenePlaylist.entries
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
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                scenes.chunked(2).forEach { rowScenes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowScenes.forEach { scene ->
                            SceneTile(
                                scene = scene,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val songs = buildScenePlaylist(scene, history, localSongs)
                                    if (songs.isNotEmpty()) {
                                        val title = context.getString(scene.titleRes)
                                        val durationText = formatSceneDuration(context, songs)
                                        Toast.makeText(
                                            context,
                                            context.getString(
                                                CoreCommonR.string.home_scene_generated,
                                                title,
                                                songs.size,
                                                durationText,
                                            ),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        onPlay(songs)
                                    }
                                },
                            )
                        }
                        // 奇数个场景时补一个占位，保持最后一行卡片宽度一致
                        if (rowScenes.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneTile(
    scene: HomeScenePlaylist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MochiRoundedRectangle(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Icon(
                imageVector = scene.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(scene.titleRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(scene.descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun HomeScenePlaylist.icon(): ImageVector = when (this) {
    HomeScenePlaylist.COMMUTE_30MIN -> Icons.Outlined.Timer
    HomeScenePlaylist.NO_REPEAT -> Icons.Outlined.Shuffle
    HomeScenePlaylist.DEEP_NIGHT -> Icons.Outlined.Headphones
    HomeScenePlaylist.FOCUS_60MIN -> Icons.Outlined.AccessTime
}

private fun formatSceneDuration(context: android.content.Context, songs: List<SongItem>): String {
    val totalMinutes = (songs.sumOf { it.durationMs.coerceAtLeast(0L) } / 60_000L).coerceAtLeast(1L).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) {
        context.getString(CoreCommonR.string.home_scene_duration_hours, hours, minutes)
    } else {
        context.getString(CoreCommonR.string.home_scene_duration_minutes, minutes)
    }
}
