package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

@Composable
internal actual fun AnimatedShaderBackground(
    shaderSource: String,
    phase: () -> Float,
    fallback: Brush,
    modifier: Modifier,
    tint: Color?,
) {
    val builder = remember(shaderSource) {
        RuntimeShaderBuilder(RuntimeEffect.makeForShader(shaderSource))
    }
    val paint = remember { Paint() }
    Box(modifier.drawBehind {
        builder.uniform("size", size.width, size.height)
        builder.uniform("phase", phase())
        if (tint != null) builder.uniform("tint", tint.red, tint.green, tint.blue)
        paint.shader = builder.makeShader()
        drawIntoCanvas { it.nativeCanvas.drawPaint(paint) }
    })
}
