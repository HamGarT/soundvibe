package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Composable
internal expect fun AnimatedShaderBackground(
    shaderSource: String,
    phase: () -> Float,
    fallback: Brush,
    modifier: Modifier = Modifier,
    tint: Color? = null,
)
