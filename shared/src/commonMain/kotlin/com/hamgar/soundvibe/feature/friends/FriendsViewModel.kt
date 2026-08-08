package com.hamgar.soundvibe.feature.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.usecase.social.JoinListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.LeaveListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveActiveSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveFriendsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FriendsViewModel(
    observeFriends: ObserveFriendsUseCase,
    observeActiveSession: ObserveActiveSessionUseCase,
    private val joinSession: JoinListeningSessionUseCase,
    private val leaveSession: LeaveListeningSessionUseCase,
) : ViewModel() {

    val uiState: StateFlow<FriendsUiState> = combine(observeFriends(), observeActiveSession()) { friends, session ->
        FriendsUiState(
            activeSession = session,
            online = friends.filter { it.isOnline },
            offline = friends.filterNot { it.isOnline },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FriendsUiState())

    fun onListenInClick(friend: Friend) {
        viewModelScope.launch { joinSession(friend.id) }
    }

    fun onLeaveClick() {
        viewModelScope.launch { leaveSession() }
    }
}
