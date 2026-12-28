package com.hamgar.soundvibe.feature.home.component

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork
import kotlin.math.PI
import kotlin.math.sin

private data class BubblePosition(val x: Float, val y: Int, val size: Float)

private val BubblePositions = listOf(
    BubblePosition(0.05f, 52, 0.35f),
    BubblePosition(0.66f, 32, 0.25f),
    BubblePosition(0.32f, 126, 0.46f),
    BubblePosition(0.02f, 226, 0.26f),
    BubblePosition(0.68f, 256, 0.25f),
    BubblePosition(0.25f, 314, 0.20f),
    BubblePosition(0.48f, 346, 0.28f),
    BubblePosition(0.02f, 390, 0.19f),
    BubblePosition(0.76f, 386, 0.20f),
    BubblePosition(0.30f, 442, 0.22f),
)

private const val TwoPi = (2 * PI).toFloat()

@Composable
fun MusicBubbles(
    songs: List<Song>,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    fullScreen: Boolean = false,
) {
    BoxWithConstraints(
        modifier = if (fullScreen) modifier.fillMaxSize() else modifier.fillMaxWidth().height(410.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF11101C), Color(0xFF050509)))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            listOf(
                Offset(size.width * 0.53f, size.height * 0.16f) to 15.dp.toPx(),
                Offset(size.width * 0.12f, size.height * 0.56f) to 21.dp.toPx(),
                Offset(size.width * 0.81f, size.height * 0.78f) to 12.dp.toPx(),
            ).forEach { (center, radius) ->
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0x665A4084), Color(0x225D7EC4), Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
                drawCircle(Color(0x667C83B8), radius, center, style = Stroke(1.dp.toPx()))
            }
        }
        if (!fullScreen) {
            Text(
                "YOUR MUSIC, IN ORBIT",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.74f),
                modifier = Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 18.dp),
            )
        }
        val positions = if (fullScreen && songs.isEmpty()) BubblePositions else BubblePositions.take(songs.size)
        positions.forEachIndexed { index, position ->
            MusicBubble(
                song = songs.getOrNull(index),
                onSongClick = onSongClick,
                // Each bubble gets its own offset so they don't move in sync
                phaseOffset = index * 1.3f,
                modifier = Modifier.offset(
                    x = maxWidth * position.x,
                    y = if (fullScreen) maxHeight * (0.25f + position.y / 1200f) else position.y.dp,
                )
                    .size(maxWidth * position.size),
            )
        }
    }
}

@Composable
private fun MusicBubble(
    song: Song?,
    onSongClick: (Song) -> Unit,
    phaseOffset: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "bubble")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = TwoPi,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
        label = "phase",
    )

    val tapModifier = if (song == null) Modifier else Modifier
        .semantics { contentDescription = "Play ${song.title} by ${song.artist}" }
        .clickable { onSongClick(song) }

    Box(
        modifier = modifier
            // Slow drift and an almost invisible wobble
            .graphicsLayer {
                val t = phase.value + phaseOffset
                translationY = sin(t) * 6.dp.toPx()
                scaleX = 1f + 0.008f * sin(t * 3f)
                scaleY = 1f - 0.008f * sin(t * 3f)
            }
            .clip(CircleShape)
            .then(tapModifier),
    ) {
        // Crisp round artwork; the shader on top adds its spherical shading
        if (song != null) {
            key(song.id) {
                Box(
                    modifier = Modifier.align(Alignment.Center).fillMaxSize(0.65f).clip(CircleShape),
                ) {
                    ArtworkFill(song.artwork, placeholder = {}, modifier = Modifier.fillMaxSize())
                }
            }
        }

        if (song != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            SoapFilm(phase, seed = phaseOffset)
        } else {
            SimpleFilm()
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun SoapFilm(phase: State<Float>, seed: Float) {
    val shader = remember { RuntimeShader(SoapShader) }
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(Modifier.fillMaxSize()) {
        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("time", phase.value)
        shader.setFloatUniform("seed", seed)
        drawRect(brush)
    }
}

// Android 12 and older: a quiet glass rim, no shader
@Composable
private fun SimpleFilm() {
    Canvas(Modifier.fillMaxSize()) {
        drawCircle(
            Brush.radialGradient(
                0.70f to Color.Transparent,
                0.92f to Color(0x225FC8E8),
                0.97f to Color(0x55D8A0E8),
                1.00f to Color(0x66FFFFFF),
            ),
        )
        val spot = Offset(size.width * 0.3f, size.height * 0.25f)
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.5f), Color.Transparent),
                center = spot,
                radius = size.width * 0.14f,
            ),
            radius = size.width * 0.14f,
            center = spot,
        )
    }
}

private const val SoapShader = """
uniform float2 resolution;
uniform float time;
uniform float seed;

float angleDiff(float a, float b) { return atan(sin(a - b), cos(a - b)); }

float glow(float x, float w) { float t = x / w; return exp(-t * t); }

// Curved reflection that follows the sphere and gets thin at the tips
float streak(float r, float a, float r0, float a0, float len, float w) {
    float taper = 1.0 - smoothstep(0.2, 1.0, abs(angleDiff(a, a0)) / len);
    return taper * glow(r - r0, w * (0.35 + 0.65 * taper));
}

// Soft patch of color on the bubble wall
float patchAt(float r, float a, float r0, float rw, float a0, float aw) {
    return glow(r - r0, rw) * glow(angleDiff(a, a0), aw);
}

half4 main(float2 fragCoord) {
    float2 p = fragCoord / resolution * 2.0 - 1.0;
    float r = length(p);
    if (r > 1.0) return half4(0.0);
    float a = atan(p.y, p.x);
    float d = 0.10 * sin(time + seed);
    float3 lavender = float3(0.58, 0.48, 0.74);

    // Glass wall and its two edges
    float wall = smoothstep(0.68, 0.99, r);
    float3 color = lavender * wall * wall * (0.26 + 0.08 * sin(2.0 * a));
    color += float3(0.70, 0.64, 0.82) * glow(r - 0.972, 0.012) * (0.34 + 0.14 * cos(a + 2.2));
    color += lavender * glow(r - 0.895, 0.010) * 0.10;
    // Faint haze inside
    color += lavender * patchAt(r, a, 0.74, 0.16, -2.17, 1.3) * 0.07;

    // Iridescence
    color += float3(0.75, 0.15, 0.65) * patchAt(r, a, 0.90, 0.07, 2.60 + d, 0.40) * 0.55;
    color += float3(0.45, 0.70, 0.25) * patchAt(r, a, 0.86, 0.06, -0.25 - d, 0.35) * 0.45;
    color += float3(0.15, 0.45, 0.75) * patchAt(r, a, 0.93, 0.05, 3.35 + d, 0.35) * 0.40;
    color += float3(0.85, 0.40, 0.45) * patchAt(r, a, 0.91, 0.05, 1.95 - d, 0.30) * 0.35;
    color += float3(0.80, 0.45, 0.20) * patchAt(r, a, 0.83, 0.05, -0.50 - d, 0.22) * 0.40;
    color += float3(0.20, 0.65, 0.60) * streak(r, a, 0.82, 0.80 + d, 0.45, 0.045) * 0.28;
    color += float3(0.55, 0.20, 0.75) * streak(r, a, 0.80, 2.55 + d, 0.40, 0.050) * 0.30;

    // Light reflections: main one at the top right
    float top = -0.92 + d * 0.4;
    float left = -2.50 - d * 0.4;
    color += float3(0.50, 0.32, 0.95) * streak(r, a, 0.845, top, 0.50, 0.085) * 0.55;
    color += float3(1.00, 0.97, 1.00) * streak(r, a, 0.845, top, 0.36, 0.038);
    color += float3(0.72, 0.62, 1.00) * streak(r, a, 0.86, left, 0.38, 0.028) * 0.85;
    color += float3(1.00, 0.78, 0.45) * streak(r, a, 0.91, left, 0.30, 0.020) * 0.65;
    color += float3(0.70, 0.72, 0.90) * streak(r, a, 0.91, 0.85, 0.55, 0.016) * 0.35;
    color += lavender * streak(r, a, 0.93, 1.90, 0.60, 0.014) * 0.40;

    color *= 1.0 - smoothstep(0.985, 1.0, r);
    color = clamp(color, 0.0, 1.0);

    // Darken the outer part of the artwork so it looks spherical
    float art = r / 0.65;
    float shade = 0.45 * smoothstep(0.65, 1.0, art) * (1.0 - smoothstep(1.0, 1.02, art));

    float alpha = max(shade, max(color.r, max(color.g, color.b)));
    return half4(color, alpha);
}
"""
