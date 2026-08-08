package com.hamgar.soundvibe.feature.songs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.core.common.currentTimeMillis
import com.hamgar.soundvibe.core.permissions.PermissionController
import com.hamgar.soundvibe.core.permissions.PermissionStatus
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ScanLibraryUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlaySongUseCase
import com.hamgar.soundvibe.domain.usecase.stats.RecordPlayUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Every song on the device — the flat "Songs" screen, as opposed to the 2-up album
 *  grid inside Now Playing's Library tab (see [com.hamgar.soundvibe.feature.nowplaying.library]). */
class SongsViewModel(
    observeSongs: ObserveSongsUseCase,
    private val scanLibrary: ScanLibraryUseCase,
    private val playSong: PlaySongUseCase,
    private val recordPlay: RecordPlayUseCase,
    private val permissionController: PermissionController,
) : ViewModel() {

    private val isLoading = MutableStateFlow(false)
    private val isRescanning = MutableStateFlow(false)
    private val permissionDenied = MutableStateFlow(false)
    private val formatFilter = MutableStateFlow<AudioFormat?>(null)
    private val sortOrder = MutableStateFlow(SongSortOrder.ADDED)

    private val filters = combine(formatFilter, sortOrder) { format, sort -> format to sort }
    private val flags = combine(isLoading, isRescanning, permissionDenied) { loading, rescanning, denied ->
        Triple(loading, rescanning, denied)
    }

    val uiState: StateFlow<SongsUiState> = combine(observeSongs(), filters, flags) { songs, filter, flag ->
        val (format, sort) = filter
        val (loading, rescanning, denied) = flag
        val filtered = if (format == null) songs else songs.filter { it.format == format }
        val sorted = when (sort) {
            SongSortOrder.TITLE -> filtered.sortedBy { it.title.lowercase() }
            SongSortOrder.SIZE -> filtered.sortedByDescending { it.sizeBytes }
            // Newest first. Files whose timestamp could not be read carry 0 and so land at
            // the bottom rather than masquerading as the oldest additions.
            SongSortOrder.ADDED -> filtered.sortedByDescending { it.dateAddedEpochMs }
        }
        SongsUiState(
            songs = sorted,
            isLoading = loading,
            isRescanning = rescanning,
            permissionDenied = denied,
            formatFilter = format,
            sortOrder = sort,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SongsUiState())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            if (permissionController.hasAudioLibraryAccess()) {
                loadLibrary()
                return@launch
            }
            isLoading.value = true
            val status = permissionController.requestAudioLibraryAccess()
            if (status == PermissionStatus.Granted) {
                loadLibrary()
            } else {
                isLoading.value = false
                permissionDenied.value = true
            }
        }
    }

    fun onRescanClick() {
        viewModelScope.launch {
            isRescanning.value = true
            scanLibrary()
            isRescanning.value = false
        }
    }

    fun onFormatFilterSelected(format: AudioFormat?) {
        formatFilter.value = format
    }

    /** The design exposes sorting as one cycling label rather than three separate controls. */
    fun onSortToggled() {
        val orders = SongSortOrder.entries
        sortOrder.value = orders[(orders.indexOf(sortOrder.value) + 1) % orders.size]
    }

    fun onSongClick(song: Song) {
        playSong(song)
        viewModelScope.launch { recordPlay(song.id, currentTimeMillis()) }
    }

    private suspend fun loadLibrary() {
        permissionDenied.value = false
        isLoading.value = true
        scanLibrary()
        isLoading.value = false
    }
}
