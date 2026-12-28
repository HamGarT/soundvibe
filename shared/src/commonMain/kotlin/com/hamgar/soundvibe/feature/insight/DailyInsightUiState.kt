package com.hamgar.soundvibe.feature.insight

import com.hamgar.soundvibe.domain.usecase.ai.GenerateDailyInsightUseCase.Companion.DAILY_INSIGHT_LIMIT

data class DailyInsightUiState(
    val isLoading: Boolean = true,
    val message: String? = null,
    val error: String? = null,
    val remainingRequests: Int = DAILY_INSIGHT_LIMIT,
)
