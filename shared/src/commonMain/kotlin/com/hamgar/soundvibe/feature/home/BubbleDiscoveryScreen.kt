package com.hamgar.soundvibe.feature.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.AnimatedShaderBackground
import com.hamgar.soundvibe.core.designsystem.theme.posterBodyFont
import com.hamgar.soundvibe.core.designsystem.theme.posterDisplayFont
import com.hamgar.soundvibe.feature.home.component.MusicBubbles
import com.hamgar.soundvibe.feature.insight.CAT_SHADER
import org.koin.compose.viewmodel.koinViewModel

/** A quick music discovery screen shown when the app launches. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun BubbleDiscoveryScreen(
    onContinue: () -> Unit,
    initialLibraryScanComplete: Boolean,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = koinViewModel(),
) {
    BackHandler(onBack = onContinue)
    val songs by viewModel.bubbleSongs.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, initialLibraryScanComplete) {
        if (initialLibraryScanComplete) viewModel.loadBubbleSongs()
    }
    val transition = rememberInfiniteTransition(label = "greeting gradient")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
        label = "gradient phase",
    )

    Box(
        modifier = modifier.fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        AnimatedShaderBackground(
            shaderSource = CAT_SHADER,
            phase = { phase },
            fallback = Brush.linearGradient(
                listOf(Color(0xFF020207), Color(0xFF526ACA), Color(0xFF020207)),
            ),
            modifier = Modifier.fillMaxSize(),
        )

        MusicBubbles(
            songs = songs,
            onSongClick = { song ->
                viewModel.onBubbleClick(song)
                onContinue()
            },
            fullScreen = true,
        )

        Column(
            modifier = Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 28.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "PICK YOUR NEXT SOUND",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = posterBodyFont()),
                    color = Color.White.copy(alpha = 0.78f),
                )
                Text(
                    text = "Hear something\ndifferent.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = posterDisplayFont(),
                        fontSize = 42.sp,
                        lineHeight = 46.sp,
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            Column {
                if (songs.isNotEmpty()) {
                    Text(
                        text = "Tap a bubble to play a surprise.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = posterBodyFont()),
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                Button(
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF191329),
                    ),
                ) {
                    Text(
                        "Go to Home",
                        modifier = Modifier.padding(vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = posterBodyFont()),
                    )
                }
            }
        }
    }
}
