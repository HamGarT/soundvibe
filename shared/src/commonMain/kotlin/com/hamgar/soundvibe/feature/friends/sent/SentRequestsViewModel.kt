package com.hamgar.soundvibe.feature.friends.sent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.data.remote.friends.FriendsError
import com.hamgar.soundvibe.data.remote.friends.FriendsException
import com.hamgar.soundvibe.domain.usecase.social.CancelFriendRequestUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveSentRequestsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshFriendsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The requests this user sent and can still take back.
 *
 * Reads the same repository as the friends screen and refreshes through the same use case —
 * cancelling changes the roster's world too (the pair becomes free to try again), so a second
 * refresh path that only knew about this list would leave the other screen stale.
 */
class SentRequestsViewModel(
    observeSentRequests: ObserveSentRequestsUseCase,
    private val refreshFriends: RefreshFriendsUseCase,
    private val cancelRequest: CancelFriendRequestUseCase,
) : ViewModel() {

    /** State this screen owns: what is loading, what is being cancelled, what failed. */
    private val local = MutableStateFlow(SentRequestsUiState())

    val uiState: StateFlow<SentRequestsUiState> = combine(
        observeSentRequests(),
        local,
    ) { requests, own ->
        own.copy(requests = requests)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SentRequestsUiState())

    init {
        refresh()
    }

    fun refresh() {
        local.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val outcome = runCatching { refreshFriends() }
            local.update {
                it.copy(isLoading = false, error = outcome.exceptionOrNull()?.message())
            }
        }
    }

    /**
     * Takes back one request.
     *
     * The row stays put with its button disabled until the server answers, rather than
     * vanishing optimistically: this is the screen for undoing a mistake, and a row that
     * disappears and then comes back because the call failed is exactly the wrong feedback.
     */
    fun onCancel(friendshipId: String) {
        if (friendshipId in local.value.cancelling) return

        local.update { it.copy(cancelling = it.cancelling + friendshipId, error = null) }
        viewModelScope.launch {
            val outcome = runCatching { cancelRequest(friendshipId) }
            local.update {
                it.copy(
                    cancelling = it.cancelling - friendshipId,
                    error = outcome.exceptionOrNull()?.message(),
                )
            }
        }
    }
}

/**
 * What a failure says here.
 *
 * "Not found" gets its own sentence because it is the one that is not really an error: the
 * other person accepted or turned the request down while this screen was open, so the row was
 * already gone. The refresh that follows removes it, and the message explains why it moved.
 */
private fun Throwable.message(): String = when ((this as? FriendsException)?.error) {
    FriendsError.NotFound -> "That request was already answered."
    FriendsError.Unauthorized -> "Your session expired. Sign in again."
    else -> "Could not reach the server. Pull to try again."
}
