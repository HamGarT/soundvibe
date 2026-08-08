package com.hamgar.soundvibe.feature.nowplaying.lyrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.usecase.lyrics.GetLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Placeholder lyric lines highlighted against the shared playback position. Licensed
 *  lyric text arrives once [com.hamgar.soundvibe.domain.repository.LyricsRepository] has
 *  a real `.lrc` sidecar reader — see [com.hamgar.soundvibe.data.repository.LyricsRepositoryImpl]. */
class LyricsViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    private val getLyrics: GetLyricsUseCase,
) : ViewModel() {

    private val playbackState = observePlaybackState()
    private val lyrics = MutableStateFlow(Lyrics.empty(songId = ""))

    val uiState: StateFlow<LyricsUiState> = combine(playbackState, lyrics) { playback, currentLyrics ->
        val activeIndex = currentLyrics.lines.indexOfLast { it.timestampMs <= playback.positionMs }
        LyricsUiState(lines = currentLyrics.lines, activeLineIndex = activeIndex)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LyricsUiState())

    init {
        viewModelScope.launch {
            playbackState
                .map { it.currentSong }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { song ->
                    lyrics.value = if (song != null) getLyrics(song) else Lyrics.empty(songId = "")
                }
        }
    }
}
