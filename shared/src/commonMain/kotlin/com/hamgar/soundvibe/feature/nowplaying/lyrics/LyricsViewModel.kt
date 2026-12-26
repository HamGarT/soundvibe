package com.hamgar.soundvibe.feature.nowplaying.lyrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.usecase.lyrics.GetLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.lyrics.ObserveLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SeekToUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Lyric lines highlighted against the shared playback position, and kept current as they
 *  are edited. The document itself comes from the app's own store — see
 *  [com.hamgar.soundvibe.data.repository.LyricsRepositoryImpl], which is also where a `.lrc`
 *  sidecar reader would slot in. */
@OptIn(ExperimentalCoroutinesApi::class)
class LyricsViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    observeLyrics: ObserveLyricsUseCase,
    getLyrics: GetLyricsUseCase,
    private val seekTo: SeekToUseCase,
) : ViewModel() {

    private val playbackState = observePlaybackState()

    /**
     * Follows the track *and* the store.
     *
     * `flatMapLatest` swaps to a new query when the song changes and cancels the previous
     * one; within a song the query itself re-emits on every write, so saving in the editor
     * shows up here immediately. The previous version read once per song change, which meant
     * an edit was invisible until something happened to reload it — in practice, restarting
     * the app.
     */
    private val lyrics = playbackState
        .map { it.currentSong }
        .distinctUntilChanged { old, new -> old?.id == new?.id }
        .flatMapLatest { song ->
            if (song == null) {
                flowOf(Lyrics.empty(songId = ""))
            } else {
                flow {
                    // Runs the fingerprint repair before observing. getLyrics re-keys a
                    // document whose song id has changed, and observeLyrics only ever looks up
                    // by id — without this the stream would report no lyrics for a track whose
                    // id moved, even though they are sitting in the store.
                    getLyrics(song)
                    emitAll(observeLyrics(song.id))
                }
            }
        }

    val uiState: StateFlow<LyricsUiState> = combine(playbackState, lyrics) { playback, currentLyrics ->
        val songId = playback.currentSong?.id.orEmpty()
        val progress = if (playback.durationMs > 0L) {
            (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
        } else {
            0f
        }
        // A new song's position can arrive before its lyrics finish loading.
        if (currentLyrics.songId != songId) {
            return@combine LyricsUiState(songId = songId, progress = progress)
        }
        // Untimed lines are excluded rather than compared. NO_TIMESTAMP is negative, so an
        // unstamped line sits "before" every position — and indexOfLast searches from the
        // end, so a document with any unstamped lines after the timed ones would pin the
        // highlight to the last of them for the whole track.
        val activeIndex = currentLyrics.lines.indexOfLast {
            it.isTimed && it.timestampMs <= playback.positionMs
        }
        LyricsUiState(
            songId = songId,
            lines = currentLyrics.lines,
            activeLineIndex = activeIndex,
            progress = progress,
            source = currentLyrics.source,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LyricsUiState())

    /**
     * Jumps playback to a line's own timestamp.
     *
     * Ignores untimed lines rather than seeking to their `-1`, which the player would clamp
     * to zero — tapping a line nobody has stamped would otherwise restart the track.
     */
    fun onLineClick(index: Int) {
        val line = uiState.value.lines.getOrNull(index) ?: return
        if (line.isTimed) seekTo(line.timestampMs)
    }
}
