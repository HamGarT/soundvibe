package com.hamgar.soundvibe.core.designsystem.component

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush

@Composable
internal actual fun AnimatedShaderBackground(
    shaderSource: String,
    phase: () -> Float,
    fallback: Brush,
    modifier: Modifier,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ShaderBackground(shaderSource, phase, modifier)
    } else {
        Box(modifier.background(fallback))
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun ShaderBackground(shaderSource: String, phase: () -> Float, modifier: Modifier) {
    val shader = remember(shaderSource) { RuntimeShader(shaderSource) }
    val brush = remember(shader) { ShaderBrush(shader) }
    Box(modifier.drawBehind {
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("phase", phase())
        drawRect(brush)
    })
}
