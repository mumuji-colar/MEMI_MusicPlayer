package com.mmc.merimusicplayer.ui.screen.tab.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.core.di.AppContainer
import com.mmc.merimusicplayer.data.history.toSongItem
import com.mmc.merimusicplayer.data.identity.stableKey
import com.mmc.merimusicplayer.data.local.media.displayArtist
import com.mmc.merimusicplayer.data.local.media.displayName
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.data.model.history.PlayedEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.shape.MochiRoundedRectangle
import java.util.Calendar

/**
 * 「那年今日」：把往年的今天听过的歌找出来，一键组成歌单播放。
 * 没有匹配记录时整张卡片不显示，不占首页空间。
 */
@Composable
internal fun HomeOnThisDayCard(
    onPlay: (List<SongItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    var matched by remember { mutableStateOf<List<PlayedEntry>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(appContext) {
        val entries = withContext(Dispatchers.IO) {
            runCatching { AppContainer.playHistoryRepo.syncSnapshot() }.getOrDefault(emptyList())
        }
        val today = Calendar.getInstance()
        val thisYear = today.get(Calendar.YEAR)
        val month = today.get(Calendar.MONTH)
        val day = today.get(Calendar.DAY_OF_MONTH)
        val seen = mutableSetOf<String>()
        val picked = entries
            .asSequence()
            .filter { entry ->
                val cal = Calendar.getInstance().apply { timeInMillis = entry.playedAt }
                cal.get(Calendar.YEAR) < thisYear &&
                    cal.get(Calendar.MONTH) == month &&
                    cal.get(Calendar.DAY_OF_MONTH) == day
            }
            .sortedByDescending { it.playedAt }
            .filter { entry ->
                val song = runCatching { entry.toSongItem() }.getOrNull() ?: return@filter false
                seen.add(song.stableKey())
            }
            .toList()
        withContext(Dispatchers.Main) {
            matched = picked
            loaded = true
        }
    }

    if (!loaded || matched.isEmpty()) return
    val songs = remember(matched) {
        matched.mapNotNull { entry -> runCatching { entry.toSongItem() }.getOrNull() }
    }
    if (songs.isEmpty()) return
    val preview = remember(songs) {
        val head = songs.take(3).joinToString(" · ") { "${it.displayName()} - ${it.displayArtist()}" }
        if (songs.size > 3) "$head …" else head
    }

    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MochiRoundedRectangle(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(CoreCommonR.string.home_on_this_day_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(CoreCommonR.string.home_on_this_day_subtitle, songs.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = { onPlay(songs) }) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(2.dp))
                Text(stringResource(CoreCommonR.string.home_on_this_day_play, songs.size))
            }
        }
    }
}
