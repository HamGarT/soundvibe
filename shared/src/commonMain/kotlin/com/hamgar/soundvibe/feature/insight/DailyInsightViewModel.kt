package com.hamgar.soundvibe.feature.insight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.usecase.ai.GenerateDailyInsightUseCase
import com.hamgar.soundvibe.core.common.localDayIndex
import com.hamgar.soundvibe.domain.model.InsightLanguage
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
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
    private var refreshJob: Job? = null
    private var refreshLanguage: InsightLanguage? = null

    fun refresh() {
        val language = settingsRepository.settings.value.insightLanguage
        if (refreshJob?.isActive == true && refreshLanguage == language) return
        refreshJob?.cancel()
        refreshLanguage = language
        _uiState.value = DailyInsightUiState()
        refreshJob = viewModelScope.launch {
            val result = generateDailyInsight(forceNew = true)
            ensureActive()
            val settings = settingsRepository.settings.value
            if (settings.insightLanguage != language) return@launch
            val used = if (settings.insightRequestDay == localDayIndex()) settings.insightRequestCount else 0
            val remaining = (GenerateDailyInsightUseCase.DAILY_INSIGHT_LIMIT - used).coerceAtLeast(0)
            _uiState.value = result.fold(
                onSuccess = { DailyInsightUiState(isLoading = false, message = it, remainingRequests = remaining) },
                onFailure = { failure ->
                    DailyInsightUiState(
                        isLoading = false,
                        error = when (failure) {
                            is ConnectTimeoutException -> "Could not connect to Gemini. Check your connection and try again."
                            is SocketTimeoutException, is HttpRequestTimeoutException -> "Gemini took too long to respond. Try again."
                            else -> failure.message ?: "Could not generate insight"
                        },
                        remainingRequests = remaining,
                    )
                },
            )
        }
    }
}
