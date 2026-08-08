package com.hamgar.soundvibe.feature.nowplaying

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.feature.nowplaying.library.NowPlayingLibraryTab
import com.hamgar.soundvibe.feature.nowplaying.lyrics.LyricsTab
import com.hamgar.soundvibe.feature.nowplaying.song.SongTab
import com.hamgar.soundvibe.feature.queue.QueueSheet
import org.koin.compose.viewmodel.koinViewModel

/** The turntable screen. Hosts the Library · Song · Lyrics tabs described in the design
 *  spec and, on top of everything, the queue sheet — a modal overlay rather than a
 *  route (see [com.hamgar.soundvibe.core.navigation.Route]). */
@Composable
fun NowPlayingScreen(
    modifier: Modifier = Modifier,
    viewModel: NowPlayingViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = NowPlayingTab.entries.indexOf(uiState.selectedTab)) {
                NowPlayingTab.entries.forEach { tab ->
                    Tab(
                        selected = tab == uiState.selectedTab,
                        onClick = { viewModel.onTabSelected(tab) },
                        text = { Text(tab.name.lowercase().replaceFirstChar(Char::uppercase)) },
                    )
                }
            }

            when (uiState.selectedTab) {
                NowPlayingTab.LIBRARY -> NowPlayingLibraryTab(modifier = Modifier.fillMaxSize())
                NowPlayingTab.SONG -> SongTab(
                    playback = uiState.playback,
                    isHiRes = uiState.isHiRes,
                    queue = uiState.queue,
                    onTogglePlayPause = viewModel::onTogglePlayPause,
                    onSeekTo = viewModel::onSeekTo,
                    onSkipNext = viewModel::onSkipNext,
                    onSkipPrevious = viewModel::onSkipPrevious,
                    onShuffleToggled = viewModel::onShuffleToggled,
                    onRepeatModeCycled = viewModel::onRepeatModeCycled,
                    onQueueClick = viewModel::onQueueClick,
                    modifier = Modifier.fillMaxSize(),
                )
                NowPlayingTab.LYRICS -> LyricsTab(modifier = Modifier.fillMaxSize())
            }
        }

        if (uiState.isQueueSheetVisible) {
            QueueSheet(
                queue = uiState.queue,
                onItemClick = viewModel::onQueueItemSelected,
                onDismiss = viewModel::onQueueDismiss,
            )
        }
    }
}
