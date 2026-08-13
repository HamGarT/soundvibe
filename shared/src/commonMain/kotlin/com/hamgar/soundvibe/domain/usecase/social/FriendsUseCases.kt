package com.hamgar.soundvibe.domain.usecase.social

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.ListeningSession
import com.hamgar.soundvibe.domain.repository.FriendsRepository
import kotlinx.coroutines.flow.StateFlow

class ObserveFriendsUseCase(private val repository: FriendsRepository) {
    operator fun invoke(): StateFlow<List<Friend>> = repository.friends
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

class RefreshFriendsUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke() = repository.refresh()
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

class RemoveFriendUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(friendshipId: String) = repository.removeFriend(friendshipId)
}
