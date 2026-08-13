package com.hamgar.soundvibe.feature.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.data.remote.friends.FriendsError
import com.hamgar.soundvibe.data.remote.friends.FriendsException
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.usecase.social.AcceptFriendRequestUseCase
import com.hamgar.soundvibe.domain.usecase.social.AddFriendByHandleUseCase
import com.hamgar.soundvibe.domain.usecase.social.JoinListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.LeaveListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveActiveSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObservePendingRequestsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RejectFriendRequestUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FriendsViewModel(
    observeFriends: ObserveFriendsUseCase,
    observeActiveSession: ObserveActiveSessionUseCase,
    observePendingRequests: ObservePendingRequestsUseCase,
    private val refreshFriends: RefreshFriendsUseCase,
    private val addFriendByHandle: AddFriendByHandleUseCase,
    private val acceptRequest: AcceptFriendRequestUseCase,
    private val rejectRequest: RejectFriendRequestUseCase,
    private val joinSession: JoinListeningSessionUseCase,
    private val leaveSession: LeaveListeningSessionUseCase,
) : ViewModel() {

    /** State the screen owns rather than the repository: sheet visibility, the typed handle. */
    private val local = MutableStateFlow(FriendsUiState())

    val uiState: StateFlow<FriendsUiState> = combine(
        observeFriends(),
        observeActiveSession(),
        observePendingRequests(),
        local,
    ) { friends, session, requests, own ->
        own.copy(
            activeSession = session,
            // Everyone lands in `offline` for now: nothing on the server reports what people
            // are playing yet, so `nowPlaying` is always null. The split stays because the
            // screen is built around it and presence is the next thing to land.
            online = friends.filter { it.isOnline },
            offline = friends.filterNot { it.isOnline },
            requests = requests,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FriendsUiState())

    init {
        refresh()
    }

    fun refresh() {
        local.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            // A failure here leaves the previous list on screen rather than blanking it: an
            // empty roster and a failed refresh look identical to the user otherwise.
            runCatching { refreshFriends() }
            local.update { it.copy(isLoading = false) }
        }
    }

    fun onAddFriendClick() {
        local.update { it.copy(addSheetOpen = true, handleInput = "", addMessage = null, addFailed = false) }
    }

    fun onAddSheetDismiss() {
        local.update { it.copy(addSheetOpen = false, isSubmitting = false) }
    }

    fun onHandleChange(value: String) {
        // Dropped as typed, so the field shows the handle exactly as it will be looked up.
        local.update { it.copy(handleInput = value.removePrefix("@"), addMessage = null, addFailed = false) }
    }

    fun onSubmitHandle() {
        val handle = local.value.handleInput.removePrefix("").trim()
        if (!local.value.canSubmitHandle) return

        local.update { it.copy(isSubmitting = true, addMessage = null, addFailed = false) }
        viewModelScope.launch {
            try {
                addFriendByHandle(handle)
                local.update {
                    it.copy(
                        isSubmitting = false,
                        handleInput = "",
                        addFailed = false,
                        addMessage = "Request sent to @$handle.",
                    )
                }
                // The roster does not change until they accept, but a request they had already
                // sent us turns into a friendship immediately — so it is worth re-reading.
                refresh()
            } catch (e: FriendsException) {
                local.update {
                    it.copy(isSubmitting = false, addFailed = true, addMessage = e.error.message(handle))
                }
            }
        }
    }

    fun onAcceptRequest(friendshipId: String) {
        viewModelScope.launch { runCatching { acceptRequest(friendshipId) } }
    }

    fun onRejectRequest(friendshipId: String) {
        viewModelScope.launch { runCatching { rejectRequest(friendshipId) } }
    }

    fun onListenInClick(friend: Friend) {
        viewModelScope.launch { joinSession(friend.id) }
    }

    fun onLeaveClick() {
        viewModelScope.launch { leaveSession() }
    }
}

/**
 * Turns a failure into something the user can act on.
 *
 * "Not found" is the one that matters: handles are typed from memory or read aloud, so a typo
 * is the likeliest outcome of the whole flow and deserves to say so plainly.
 */
private fun FriendsError.message(handle: String): String = when (this) {
    is FriendsError.NotFound -> "No account with the handle @$handle."
    is FriendsError.AlreadyExists -> message.ifBlank { "You're already friends, or a request is pending." }
    is FriendsError.Invalid -> message.ifBlank { "That handle can't be added." }
    is FriendsError.Unauthorized -> "Your session expired. Sign in again."
    is FriendsError.Unavailable -> "Couldn't reach SoundVibe. Check your connection."
}
