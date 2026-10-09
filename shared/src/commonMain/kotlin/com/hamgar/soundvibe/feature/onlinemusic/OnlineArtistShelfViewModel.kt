package com.hamgar.soundvibe.feature.onlinemusic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadOnlineArtistSectionUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What an artist shelf's "See all" page is showing. */
data class OnlineArtistShelfUiState(
    val releases: List<OnlineSearchRow.Collection> = emptyList(),
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
)

/**
 * One artist shelf's full list — the albums or singles behind a "See all".
 *
 * The page draws its own header from navigation, not from here; this view model owns only the
 * releases and the three states they can be in, exactly as [OnlineTracksViewModel] does for a
 * page's tracks. There is no playback state to combine with: a release is a destination, not
 * something that plays on this page.
 */
class OnlineArtistShelfViewModel(
    private val source: OnlineArtistShelfSource,
    private val loadSection: LoadOnlineArtistSectionUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnlineArtistShelfUiState(isLoading = true))
    val uiState: StateFlow<OnlineArtistShelfUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** Fetches the section, reporting the three states rather than throwing at the UI. */
    private fun load() {
        _uiState.value = OnlineArtistShelfUiState(isLoading = true)
        viewModelScope.launch {
            _uiState.value = try {
                OnlineArtistShelfUiState(
                    releases = loadSection(source.browseId, source.params),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                OnlineArtistShelfUiState(hasError = true)
            }
        }
    }

    fun onRetry() = load()
}
