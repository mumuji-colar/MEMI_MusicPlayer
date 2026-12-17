package com.mmc.merimusicplayer.ui.screen.history.stats

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.outlined.Share
import com.mmc.merimusicplayer.ui.component.overlay.DensityScaledAlertDialog as AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.core.di.AppContainer
import com.mmc.merimusicplayer.data.stats.PlaybackStatsSort
import com.mmc.merimusicplayer.data.model.stats.PlaybackStatsPeriod
import com.mmc.merimusicplayer.ui.navigation.LocalMiniPlayerHeight
import com.mmc.merimusicplayer.data.model.SongItem
import com.mmc.merimusicplayer.ui.haptic.HapticIconButton
import com.mmc.merimusicplayer.ui.haptic.HapticTextButton
import com.mmc.merimusicplayer.ui.util.currentWindowWidthDp
import com.mmc.merimusicplayer.R as AppR
import com.mmc.merimusicplayer.ui.component.navigation.MemiMochiTopBar
import kotlinx.coroutines.launch

internal enum class StatsSortMode(@param:StringRes val labelRes: Int) {
    PLAY_COUNT(AppR.string.stats_sort_play_count),
    LISTEN_TIME(AppR.string.stats_sort_listen_time),
    RECENT(AppR.string.stats_sort_recent),
    FIRST_PLAYED(AppR.string.stats_sort_first_played)
}

@Composable
fun PlaybackStatsScreen(
    onBack: () -> Unit = {},
    onSongClick: (List<SongItem>, Int) -> Unit = { _, _ -> },
    offlineMode: Boolean = false
) {
    val mini = LocalMiniPlayerHeight.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharingCard by remember { mutableStateOf(false) }
    var selectedPeriod by remember { mutableStateOf(PlaybackStatsPeriod.ALL) }
    var sortMode by remember { mutableStateOf(StatsSortMode.PLAY_COUNT) }
    var showClearDialog by remember { mutableStateOf(false) }
    val queryDay by rememberStatsQueryDay()
    val query = rememberPlaybackStatsQuery(selectedPeriod, PlaybackStatsSort.valueOf(sortMode.name), queryDay.nowMillis)
    val queryDayKey = queryDay.key.takeUnless { selectedPeriod == PlaybackStatsPeriod.ALL }
    val pageRequestState = remember(query, queryDayKey) { mutableStateOf(StatsPageRequest()) }
    var pageRequest by pageRequestState
    val pageState by rememberStatsPage(query, pageRequestState)
    val tablet = usePlaybackStatsTabletLayout(currentWindowWidthDp())

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(AppR.string.stats_clear_title)) },
            text = { Text(stringResource(AppR.string.stats_clear_message)) },
            confirmButton = {
                HapticTextButton(onClick = {
                    AppContainer.playbackStatsRepo.clearAll()
                    showClearDialog = false
                }) {
                    Text(stringResource(CoreCommonR.string.action_confirm))
                }
            },
            dismissButton = {
                HapticTextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(CoreCommonR.string.action_cancel))
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                PlaybackStatsTopBar(
                    sortMode = sortMode,
                    onSortModeChange = { sortMode = it },
                    onBack = onBack,
                    onClearRequest = { showClearDialog = true },
                    onShareCard = {
                        if (!sharingCard) {
                            sharingCard = true
                            scope.launch {
                                val result = runCatching { createAndShareListeningCard(context) }
                                sharingCard = false
                                if (result.isFailure) {
                                    Toast.makeText(
                                        context,
                                        AppR.string.stats_listening_card_share_failed,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            PlaybackStatsContent(
                state = if (!pageState.failed && (pageState.loadedQuery != query || pageState.loadedRequest != pageRequest))
                    pageState.copy(loading = true) else pageState,
                request = pageRequest,
                selectedPeriod = selectedPeriod,
                sortMode = sortMode,
                onPeriodSelected = { selectedPeriod = it },
                onPageRequest = { pageRequest = it },
                onSongClick = onSongClick,
                offlineMode = offlineMode,
                miniPlayerHeight = mini,
                tablet = tablet,
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackStatsTopBar(
    sortMode: StatsSortMode,
    onSortModeChange: (StatsSortMode) -> Unit,
    onBack: () -> Unit,
    onClearRequest: () -> Unit,
    onShareCard: () -> Unit = {}
) {
    var showSortMenu by remember { mutableStateOf(false) }
    MemiMochiTopBar(
        title = { Text(stringResource(AppR.string.stats_title)) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent
        ),
        navigationIcon = {
            HapticIconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(CoreCommonR.string.action_back)
                )
            }
        },
        actions = {
            Box {
                HapticIconButton(onClick = { showSortMenu = true }) {
                    Icon(
                        Icons.AutoMirrored.Filled.Sort,
                        contentDescription = stringResource(sortMode.labelRes)
                    )
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    StatsSortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(stringResource(mode.labelRes)) },
                            onClick = { onSortModeChange(mode); showSortMenu = false }
                        )
                    }
                }
            }
            HapticIconButton(onClick = onShareCard) {
                Icon(
                    Icons.Outlined.Share,
                    contentDescription = stringResource(AppR.string.stats_listening_card_action)
                )
            }
            HapticIconButton(onClick = onClearRequest) {
                Icon(
                    Icons.Filled.ClearAll,
                    contentDescription = stringResource(AppR.string.stats_clear_title)
                )
            }
        }
    )
}
