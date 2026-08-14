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
import com.hamgar.soundvibe.domain.usecase.social.ObserveLiveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObservePendingRequestsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RejectFriendRequestUseCase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * How often the roster is re-read while the friends screen is open.
 *
 * A fallback, not the main path: signaling pushes changes as they happen, so this only has to
 * catch the case where the socket is down and reconnecting. Slow on purpose — every poll costs
 * signaling a permission check per active friend against core, and the push already covers the
 * cases a user would notice.
 */
private const val PRESENCE_POLL_MS = 60_000L

class FriendsViewModel(
    observeFriends: ObserveFriendsUseCase,
    observeLiveFriends: ObserveLiveFriendsUseCase,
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

    /**
     * Keeps the roster current while the screen is on show.
     *
     * Presence changes on someone else's phone, so nothing local can announce it: without this
     * the roster was whatever it happened to be when the screen was first constructed, and
     * since the ViewModel outlives navigation, only killing the app refreshed it.
     *
     * Two mechanisms, and the slow one exists because the fast one can be down:
     *
     * - [liveFriends] is a socket signaling pushes to as things change. It is what makes a
     *   friend appear or vanish within a second or so of it actually happening.
     * - [presencePolls] re-reads everything once a minute regardless. It covers the socket
     *   being disconnected or mid-reconnect, and it is slow precisely because it is not the
     *   path that has to feel quick.
     *
     * Both live inside the combine so the sharing policy below governs them: the socket closes
     * and the timer stops a few seconds after the last subscriber leaves, and neither runs
     * while the user is elsewhere in the app.
     */
    private val liveFriends: Flow<Unit> = observeLiveFriends()
        // The combine cannot produce anything until every input has emitted, and the socket
        // emits nothing until the server has something to say — which, with no friends
        // listening, is never. Without this the screen would sit empty rather than showing an
        // empty roster.
        .onStart { emit(Unit) }
        // A socket that dies for good must not take the screen down with it. The poll below
        // keeps the roster fed either way.
        .catch { emit(Unit) }

    private val presencePolls: Flow<Unit> = flow {
        // Ahead of the first delay so the combine can produce a value immediately; the initial
        // load is `init`'s job, and this must not make the screen wait for a round trip.
        emit(Unit)
        while (true) {
            delay(PRESENCE_POLL_MS)
            // Silent, unlike the pull-to-refresh path: a background tick that failed should
            // leave the last good roster alone, not flash a spinner or an error over it.
            runCatching { refreshFriends() }
            emit(Unit)
        }
    }

    /** Merged, not combined: either mechanism producing is reason enough to re-read. */
    private val rosterUpdates: Flow<Unit> = merge(liveFriends, presencePolls)

    val uiState: StateFlow<FriendsUiState> = combine(
        observeFriends(),
        observeActiveSession(),
        observePendingRequests(),
        local,
        rosterUpdates,
    ) { friends, session, requests, own, _ ->
        own.copy(
            activeSession = session,
            // `isOnline` is "has something playing right now", which signaling reports and
            // expires on its own — a friend who paused half an hour ago drops to `offline`
            // without anyone having to say so.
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
