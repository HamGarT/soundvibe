package com.hamgar.soundvibe.domain.usecase.social

import com.hamgar.soundvibe.domain.model.Friend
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
