package com.hamgar.soundvibe.feature.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.data.remote.friends.FriendsError
import com.hamgar.soundvibe.data.remote.friends.FriendsException
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.AuthState
import com.hamgar.soundvibe.domain.usecase.auth.ObserveAuthStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.social.AcceptFriendRequestUseCase
import com.hamgar.soundvibe.domain.usecase.social.AddFriendByHandleUseCase
import com.hamgar.soundvibe.domain.usecase.social.JoinListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveActiveSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveLiveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObservePendingRequestsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveSentRequestsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RejectFriendRequestUseCase
import com.hamgar.soundvibe.domain.usecase.social.RemoveFriendUseCase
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
    private val observeActiveSession: ObserveActiveSessionUseCase,
    observePendingRequests: ObservePendingRequestsUseCase,
    observeSentRequests: ObserveSentRequestsUseCase,
    private val refreshFriends: RefreshFriendsUseCase,
    private val addFriendByHandle: AddFriendByHandleUseCase,
    private val acceptRequest: AcceptFriendRequestUseCase,
    private val rejectRequest: RejectFriendRequestUseCase,
    private val removeFriend: RemoveFriendUseCase,
    private val joinSession: JoinListeningSessionUseCase,
    observeAuthState: ObserveAuthStateUseCase,
    observePlaybackState: ObservePlaybackStateUseCase,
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
            // Quieter than the pull-to-refresh path: a background tick that failed should leave
            // the last good roster alone rather than raising a notice the user did not ask for.
            // It does clear one, though — if the connection came back on its own, the warning
            // from the last manual pull is no longer true.
            runCatching { refreshFriends() }
                .onSuccess { local.update { it.copy(refreshError = null) } }
            emit(Unit)
        }
    }

    /** Merged, not combined: either mechanism producing is reason enough to re-read. */
    private val rosterUpdates: Flow<Unit> = merge(liveFriends, presencePolls)

    /**
     * The two request lists as one input, because `combine` only types up to five flows and
     * this screen now watches six things. Paired here rather than folded into `local`, which
     * is state this screen owns — these come from the repository.
     */
    private val requestState: Flow<Pair<List<FriendRequest>, Int>> = combine(
        observePendingRequests(),
        observeSentRequests(),
    ) { received, sent -> received to sent.size }

    private val requestAndSelfState = combine(
        requestState,
        observeAuthState(),
        observePlaybackState(),
    ) { requests, auth, playback ->
        Triple(requests, (auth as? AuthState.SignedIn)?.account, playback)
    }

    val uiState: StateFlow<FriendsUiState> = combine(
        observeFriends(),
        observeActiveSession(),
        requestAndSelfState,
        local,
        rosterUpdates,
    ) { friends, session, (requestCounts, account, playback), own, _ ->
        val (requests, sentCount) = requestCounts
        own.copy(
            activeSession = session,
            selfAccount = account,
            selfPlayback = playback,
            // Only the count: the rows themselves live on their own screen, and this page
            // needs no more than a reason to offer the way there.
            sentRequestCount = sentCount,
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

    /**
     * Re-reads the roster, presence and pending requests.
     *
     * A failure leaves the previous list on screen and says so above it, rather than blanking
     * the page: an empty roster and a failed refresh look identical otherwise, and the pull
     * gesture made that ambiguity easy to hit — before it, a refresh only happened on a timer
     * nobody was watching.
     */
    fun refresh() {
        local.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val outcome = runCatching { refreshFriends() }
            local.update {
                it.copy(isLoading = false, refreshError = outcome.exceptionOrNull()?.refreshMessage())
            }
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

    /**
     * Long-pressing a friend offers to remove them.
     *
     * Behind a long press and a confirmation rather than a button on the row: unfriending is
     * not undoable from here — getting back means one of them asking again and the other
     * accepting — and it sits next to Tune in, which people tap in a hurry.
     */
    fun onFriendLongPress(friend: Friend) {
        // No friendship row, nothing to delete. It should not happen — the roster comes from
        // core with the id on every entry — but offering a removal that cannot be carried out
        // is worse than the gesture doing nothing.
        if (friend.friendshipId == null) return
        local.update { it.copy(pendingRemoval = friend) }
    }

    fun onRemoveDismiss() {
        local.update { it.copy(pendingRemoval = null) }
    }

    /**
     * Removes the friendship. Either side can, and the row is the same either way — core
     * deletes one row per pair and tells signaling, so anyone listening to the other right
     * now is dropped from the room instead of hearing on after the friendship ended.
     */
    fun onRemoveConfirm() {
        val friendshipId = local.value.pendingRemoval?.friendshipId ?: return
        local.update { it.copy(pendingRemoval = null) }
        viewModelScope.launch {
            // The repository refreshes on success, so the row leaves on its own. A failure
            // leaves it there, which is the truth: they are still friends.
            val outcome = runCatching { removeFriend(friendshipId) }
            local.update { it.copy(refreshError = outcome.exceptionOrNull()?.refreshMessage()) }
        }
    }

    fun onListenInClick(friend: Friend, onJoined: () -> Unit) {
        viewModelScope.launch {
            runCatching { joinSession(friend.id) }
            if (observeActiveSession().value?.id == friend.id) onJoined()
        }
    }

}

/**
 * Turns a failure into something the user can act on.
 *
 * "Not found" is the one that matters: handles are typed from memory or read aloud, so a typo
 * is the likeliest outcome of the whole flow and deserves to say so plainly.
 */
/**
 * What a failed *refresh* says, as opposed to a failed add.
 *
 * Separate from [message] because the two fail for different reasons and only the add has a
 * handle to talk about: "No account with the handle @x" makes sense when the user just typed
 * one, and none at all when the roster simply could not be fetched.
 *
 * Anything that is not a recognised API error — a socket closing mid-read, a serialisation
 * failure — falls into the same sentence as an unreachable server, since from the user's side
 * it is the same fact: the list on screen might be out of date.
 */
private fun Throwable.refreshMessage(): String = when ((this as? FriendsException)?.error) {
    is FriendsError.Unauthorized -> "Your session expired. Sign in again."
    else -> "Couldn't reach SoundVibe. This list may be out of date."
}

private fun FriendsError.message(handle: String): String = when (this) {
    is FriendsError.NotFound -> "No account with the handle @$handle."
    is FriendsError.AlreadyExists -> message.ifBlank { "You're already friends, or a request is pending." }
    is FriendsError.Invalid -> message.ifBlank { "That handle can't be added." }
    is FriendsError.Unauthorized -> "Your session expired. Sign in again."
    is FriendsError.Unavailable -> "Couldn't reach SoundVibe. Check your connection."
}
