package com.hamgar.soundvibe.domain.usecase.social

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.ListeningSession
import com.hamgar.soundvibe.domain.repository.FriendsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class ObserveFriendsUseCase(private val repository: FriendsRepository) {
    operator fun invoke(): StateFlow<List<Friend>> = repository.friends
}

/**
 * Keeps the friend list marked up with who is listening, for as long as it is collected.
 *
 * Its worth is the subscription itself rather than anything it emits — the updates land in
 * [ObserveFriendsUseCase]'s flow. A screen collects this to say "keep me current while I am
 * open"; dropping it closes the socket.
 */
class ObserveLiveFriendsUseCase(private val repository: FriendsRepository) {
    operator fun invoke(): Flow<Unit> = repository.liveUpdates()
}

class ObserveActiveSessionUseCase(private val repository: FriendsRepository) {
    operator fun invoke(): StateFlow<ListeningSession?> = repository.activeSession
}

class JoinListeningSessionUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(sessionId: String) = repository.joinSession(sessionId)
}

class LeaveListeningSessionUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke() = repository.leaveSession()
}

class ObservePendingRequestsUseCase(private val repository: FriendsRepository) {
    operator fun invoke(): StateFlow<List<FriendRequest>> = repository.pendingRequests
}

class ObserveSentRequestsUseCase(private val repository: FriendsRepository) {
    operator fun invoke(): StateFlow<List<FriendRequest>> = repository.sentRequests
}

class RefreshFriendsUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke() = repository.refresh()
}

class RefreshPresenceUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke() = repository.refreshPresence()
}

/** Looks up a handle and sends a friend request to whoever owns it. */
class AddFriendByHandleUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(handle: String) = repository.addByHandle(handle)
}

class AcceptFriendRequestUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(friendshipId: String) = repository.acceptRequest(friendshipId)
}

class RejectFriendRequestUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(friendshipId: String) = repository.rejectRequest(friendshipId)
}

class CancelFriendRequestUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(friendshipId: String) = repository.cancelRequest(friendshipId)
}

class RemoveFriendUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(friendshipId: String) = repository.removeFriend(friendshipId)
}
