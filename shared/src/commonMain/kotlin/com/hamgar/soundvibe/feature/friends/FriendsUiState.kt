package com.hamgar.soundvibe.feature.friends

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.ListeningSession

data class FriendsUiState(
    val activeSession: ListeningSession? = null,
    val online: List<Friend> = emptyList(),
    val offline: List<Friend> = emptyList(),
)
