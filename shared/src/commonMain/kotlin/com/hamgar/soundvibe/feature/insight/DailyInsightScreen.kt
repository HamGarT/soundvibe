package com.hamgar.soundvibe.feature.insight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.AnimatedShaderBackground
import com.hamgar.soundvibe.core.designsystem.theme.posterBodyFont
import com.hamgar.soundvibe.core.designsystem.theme.posterDisplayFont
import com.hamgar.soundvibe.domain.usecase.ai.GenerateDailyInsightUseCase.Companion.DAILY_INSIGHT_LIMIT
import com.hamgar.soundvibe.feature.insight.CAT_SHADER
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween

@Composable
fun DailyInsightScreen(
    onClose: () -> Unit,
    initialLibraryScanComplete: Boolean,
    modifier: Modifier = Modifier,
    viewModel: DailyInsightViewModel = koinViewModel(),
) {
    val uiState by produceState(DailyInsightUiState(), viewModel, initialLibraryScanComplete) {
        if (initialLibraryScanComplete) {
            viewModel.refresh()
            viewModel.uiState.collect { value = it }
        }
    }
    val transition = rememberInfiniteTransition(label = "insight gradient")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
        label = "gradient phase",
    )

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedShaderBackground(
            shaderSource = CAT_SHADER,
            phase = { phase },
            fallback = Brush.linearGradient(
                listOf(Color(0xFF02060C), Color(0xFF12304F), Color(0xFF02060C)),
            ),
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 28.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "SOUNDVIBE SAYS",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = posterBodyFont()),
                color = Color.White.copy(alpha = 0.78f),
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
            ) {
                when {
                    uiState.isLoading -> CircularProgressIndicator(color = Color.White)
                    uiState.error != null -> Text(
                        text = uiState.error ?: "Something went wrong.",
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = posterBodyFont()),
                        color = Color.White,
                    )
                    else -> InsightMessage(
                        message = uiState.message.orEmpty(),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }

                if (!uiState.isLoading) {
                    Text(
                        text = "${uiState.remainingRequests} of $DAILY_INSIGHT_LIMIT insights left today",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = posterBodyFont()),
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 18.dp),
                    )
                    if (uiState.remainingRequests > 0) {
                        Button(
                            onClick = viewModel::refresh,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.18f),
                                contentColor = Color.White,
                            ),
                        ) {
                            Text(
                                if (uiState.error != null) "Try again" else "Another one",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = posterBodyFont()),
                            )
                        }
                    }
                }

                Button(
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF191329),
                    ),
                ) {
                    Text("Close", modifier = Modifier.padding(vertical = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun InsightMessage(message: String, modifier: Modifier = Modifier) {
    val scrollState = key(message) { rememberScrollState() }
    Column(modifier = modifier) {
        Text(
            text = message,
            modifier = Modifier.weight(1f, fill = false)
                .verticalScroll(scrollState),
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = posterDisplayFont(),
                fontSize = 30.sp,
                lineHeight = 36.sp,
            ),
            color = Color.White,
        )
        if (scrollState.canScrollForward || scrollState.canScrollBackward) {
            Text(
                text = "Scroll to read the full insight",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = posterBodyFont()),
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
