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

internal const val LIGHT_SHADER = """
uniform float2 size;
uniform float phase;

const float2 PINCH = float2(0.51, 1.0);   // where the two lobes touch

float blob(float2 p, float2 c, float2 r, float deg) {
    float a = radians(deg);
    float2 d = p - c;
    float2 q = float2(d.x*cos(a) + d.y*sin(a), -d.x*sin(a) + d.y*cos(a)) / r;
    return exp(-pow(dot(q, q), 1.6));
}

// One lobe. Returns color + strength; 'd' is the distance inside the sharp edge.
float4 lobe(float2 p, float2 center, out float d) {
    d = 0.663 - length(p - float2(0.57, 0.34));
    float body = blob(p, center, float2(0.46, 0.32), 40.0);
    float hot  = blob(p, float2(0.34, 0.90), float2(0.33, 0.21), 35.0);
    float inside = max(d, 0.0);

    float3 c = mix(float3(0.19, 0.28, 0.75), float3(0.45, 0.71, 1.0), smoothstep(0.05, 0.9, body));
    c = mix(c, float3(0.46, 0.38, 0.88), blob(p, float2(0.46, 0.72), float2(0.22, 0.24), 0.0) * 0.5);
    c = mix(c, float3(1.0, 0.945, 0.91), hot * exp(-inside / 0.17));
    return float4(c, clamp(body * 0.96 + hot * exp(-inside / 0.16), 0.0, 1.0));
}

float band(float d, float pos, float width, float wid) {
    float x = (d - pos * wid) / (width * wid);
    return exp(-x * x);
}

float3 screenBlend(float3 a, float3 b) { return 1.0 - (1.0 - a) * (1.0 - b); }

float noise(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

half4 main(float2 fragCoord) {
    // Center-crop a 1:2 design onto any screen
    float scale = max(size.x, size.y / 2.0);
    float2 p = (fragCoord - size * 0.5) / scale + float2(0.5, 1.0);
    float2 m = 2.0 * PINCH - p;              // mirrored point = lower lobe
    float2 drift = float2(0.018 * sin(phase), 0.012 * cos(phase));

    float3 col = float3(0.035, 0.035, 0.047);

    // Upper lobe
    float d;
    float4 u = lobe(p, float2(0.19, 0.63) + drift, d);
    float x = (d - 0.012) / 0.022;
    float3 warm = mix(float3(0.62, 0.91, 0.88), float3(1.0, 0.77, 0.54), smoothstep(0.55, 0.9, p.y));
    float3 uc = mix(u.rgb, warm, exp(-x * x) * 0.85);
    col = screenBlend(col, uc * u.a * smoothstep(-0.012, 0.022, d));

    // Lower lobe with the rainbow edge
    float4 l = lobe(m, float2(0.27, 0.70) + drift, d);
    float along = smoothstep(1.0, 1.45, p.y);
    float wid = 0.3 + 1.3 * along;
    float3 lc = l.rgb;
    lc = mix(lc, float3(0.66, 0.94, 0.85), band(d, 0.10, 0.030, wid) * along);
    lc = mix(lc, float3(1.0, 0.83, 0.42), band(d, 0.065, 0.030, wid) * smoothstep(0.0, 0.5, along));
    lc = mix(lc, float3(1.0, 0.54, 0.24), band(d, 0.032, 0.028, wid) * smoothstep(0.05, 0.6, along));
    lc = mix(lc, float3(0.94, 0.25, 0.17), band(d, 0.0, 0.030, wid) * smoothstep(0.0, 0.5, along));
    float e = d / 0.09;
    float la = max(l.a, exp(-e * e) * blob(p, float2(0.91, 1.35), float2(0.22, 0.48), -25.0));
    col = screenBlend(col, lc * la * smoothstep(-0.012, 0.022, d));

    // Curved wisps at the pinch
    for (int i = 0; i < 2; i++) {
        float2 s = i == 0 ? p : m;
        float dx = PINCH.x - s.x;
        float arc = (s.y - (1.0 + 1.8 * dx * dx)) / (0.008 + 0.12 * clamp(dx, 0.0, 1.0));
        float t = (dx - 0.07) / 0.12;
        float w = exp(-arc * arc - t * t) * 0.85;
        col = screenBlend(col, float3(0.44, 0.66, 0.94) * w);
    }
    col = screenBlend(col, float3(1.0, 0.956, 0.925) * blob(p, PINCH, float2(0.09, 0.022), 20.0));

    // Breathing + film grain
    col *= 0.96 + 0.04 * cos(phase);
    col += (noise(floor(fragCoord / 1.5)) - 0.5) * 0.11;
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""
