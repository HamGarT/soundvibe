package com.hamgar.soundvibe.feature.insight

data class DailyInsightUiState(
    val isLoading: Boolean = true,
    val message: String? = null,
    val error: String? = null,
    val remainingRequests: Int = 24,
)
