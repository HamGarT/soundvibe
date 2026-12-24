package com.hamgar.soundvibe.feature.insight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.usecase.ai.GenerateDailyInsightUseCase
import com.hamgar.soundvibe.core.common.localDayIndex
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DailyInsightViewModel(
    private val generateDailyInsight: GenerateDailyInsightUseCase,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DailyInsightUiState())
    val uiState: StateFlow<DailyInsightUiState> = _uiState.asStateFlow()
    private var requestInFlight = false

    init {
        refresh()
    }

    fun refresh(forceNew: Boolean = false) {
        if (requestInFlight) return
        requestInFlight = true
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = generateDailyInsight(forceNew)
            val settings = settingsRepository.settings.value
            val used = if (settings.insightRequestDay == localDayIndex()) settings.insightRequestCount else 0
            val remaining = (GenerateDailyInsightUseCase.DAILY_INSIGHT_LIMIT - used).coerceAtLeast(0)
            _uiState.value = result.fold(
                onSuccess = { DailyInsightUiState(isLoading = false, message = it, remainingRequests = remaining) },
                onFailure = {
                    DailyInsightUiState(
                        isLoading = false,
                        message = _uiState.value.message,
                        error = it.message ?: "Could not generate insight",
                        remainingRequests = remaining,
                    )
                },
            )
            requestInFlight = false
        }
    }
}
