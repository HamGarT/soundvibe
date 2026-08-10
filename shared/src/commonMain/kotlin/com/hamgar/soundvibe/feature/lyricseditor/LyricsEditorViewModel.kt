package com.hamgar.soundvibe.feature.lyricseditor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.LyricLine
import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.usecase.lyrics.GetLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.lyrics.SaveLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SeekToUseCase
import com.hamgar.soundvibe.domain.usecase.playback.TogglePlayPauseUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The lyrics editor's working copy.
 *
 * Edits are held here and only written on save, so backing out of the screen discards them —
 * an editor that committed every keystroke would have no way to abandon a mistake.
 *
 * The track is whatever is playing rather than a navigation argument: the editor is reached
 * from the player, and stamping lines means listening to them, so following the transport is
 * the behaviour that makes sense. Changing track reloads the document.
 */
class LyricsEditorViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    private val getLyrics: GetLyricsUseCase,
    private val saveLyrics: SaveLyricsUseCase,
    private val togglePlayPause: TogglePlayPauseUseCase,
    private val seekTo: SeekToUseCase,
) : ViewModel() {

    private val playbackState = observePlaybackState()
    private val mode = MutableStateFlow(LyricsEditorMode.SIMPLE)
    private val lines = MutableStateFlow<List<LyricLine>>(emptyList())
    private val isSaved = MutableStateFlow(true)

    private var song: Song? = null

    val uiState: StateFlow<LyricsEditorUiState> =
        combine(playbackState, mode, lines, isSaved) { playback, currentMode, currentLines, saved ->
            LyricsEditorUiState(
                songTitle = playback.currentSong?.title.orEmpty(),
                mode = currentMode,
                lines = currentLines,
                positionMs = playback.positionMs,
                durationMs = playback.durationMs,
                isPlaying = playback.isPlaying,
                isSaved = saved,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LyricsEditorUiState())

    init {
        viewModelScope.launch {
            playbackState
                .map { it.currentSong }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { current ->
                    song = current
                    lines.value = current?.let { getLyrics(it).lines }.orEmpty()
                    isSaved.value = true
                }
        }
    }

    fun onModeSelected(newMode: LyricsEditorMode) {
        mode.value = newMode
    }

    /**
     * Applies an edit to one line, splitting it across several if the incoming text contains
     * line breaks.
     *
     * The split is what makes pasting work. A paste arrives as a single value change carrying
     * the whole clipboard, newlines and all, so treating it as one line drops an entire lyric
     * sheet into row one. `lines()` handles `\n`, `\r\n` and `\r`, so text copied from any
     * platform expands correctly. Pressing Enter goes down the same path and splits the line
     * at the cursor, which is what a return key should do here anyway.
     */
    fun onLineChanged(index: Int, text: String) = edit { current ->
        val incoming = text.lines()

        // A line typed into the trailing placeholder does not exist yet, so it is appended
        // rather than replaced — that is what makes the placeholder row grow the document.
        if (incoming.size == 1) {
            return@edit when {
                index in current.indices ->
                    current.toMutableList().also { it[index] = it[index].copy(text = text) }
                // Appending nothing is not an edit. The placeholder reports itself empty
                // whenever it is rebuilt — after a paste, for one — and taking that literally
                // would tack a blank line onto the document every time.
                text.isEmpty() -> current
                else -> current + LyricLine(timestampMs = NO_TIMESTAMP, text = text)
            }
        }

        // Any timestamp the edited line already carried belongs to its first fragment — that
        // is still the line that was stamped; the rest are new and unstamped.
        val existingStamp = current.getOrNull(index)?.timestampMs ?: NO_TIMESTAMP
        val expanded = incoming
            .mapIndexed { offset, part ->
                LyricLine(
                    timestampMs = if (offset == 0) existingStamp else NO_TIMESTAMP,
                    text = part,
                )
            }
            // Text copied from an editor usually ends in a newline, which would otherwise
            // leave a blank row hanging off the end of every paste. Interior blanks stay —
            // they are the gaps between verses.
            .dropLastWhile { it.text.isBlank() }
            .ifEmpty { listOf(LyricLine(timestampMs = existingStamp, text = "")) }

        val before = current.take(index)
        val after = if (index in current.indices) current.drop(index + 1) else emptyList()
        before + expanded + after
    }

    /** Adds an empty line already stamped at the current position — the "+ Add line at" row. */
    fun onAddLineAtPosition() = edit { current ->
        current + LyricLine(timestampMs = uiState.value.positionMs, text = "")
    }

    fun onRemoveLine(index: Int) = edit { current ->
        if (index in current.indices) current.toMutableList().also { it.removeAt(index) } else current
    }

    /** Records the live playback position against a line — the clock button on each row. */
    fun onStampLine(index: Int) = edit { current ->
        if (index in current.indices) {
            current.toMutableList().also { it[index] = it[index].copy(timestampMs = uiState.value.positionMs) }
        } else {
            current
        }
    }

    /** Stamps the first line still without a time, then leaves the next one queued up. */
    fun onStampNextLine() {
        val index = uiState.value.nextUnstampedIndex
        if (index >= 0) onStampLine(index)
    }

    fun onTogglePlayPause() = togglePlayPause()

    /** Scrubbing the track from the editor's own bar — the way back to a line you mistimed. */
    fun onSeekTo(positionMs: Long) = seekTo(positionMs)

    /**
     * Empties the document — Simple mode's "clear all".
     *
     * Not a save: it leaves the working copy empty and unsaved, so backing out of the screen
     * still gets the stored lyrics back. Only the tick commits it.
     */
    fun onClearAll() = edit { emptyList() }

    /**
     * Drops every timestamp and keeps every word — Synced mode's "clear timings".
     *
     * The counterpart to [onClearAll] rather than the same action under another name: in a
     * mode that only shows timings, "clear all" that also deleted the lyrics would throw away
     * work the user cannot see from here.
     */
    fun onClearTimings() = edit { current ->
        current.map { it.copy(timestampMs = NO_TIMESTAMP) }
    }

    fun onSave() {
        val current = song ?: return
        // Blank lines are an artefact of editing — a row typed into and then cleared — rather
        // than something anyone meant to keep.
        val kept = lines.value.filter { it.text.isNotBlank() }
        viewModelScope.launch {
            saveLyrics(current, kept)
            lines.value = kept
            isSaved.value = true
        }
    }

    private fun edit(transform: (List<LyricLine>) -> List<LyricLine>) {
        lines.update(transform)
        isSaved.value = false
    }
}
