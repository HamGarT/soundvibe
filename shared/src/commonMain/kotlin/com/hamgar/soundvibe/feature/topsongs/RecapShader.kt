package com.hamgar.soundvibe.feature.topsongs


internal const val SIDE_GLOW_SHADER = """
uniform float2 size;
// Animate from 0 to 2*PI and restart. The loop is seamless.
uniform float phase;

const float GRAIN = 0.08;
// How much the light moves. 0.0 is still, 1.5 is lively.
const float MOTION = 1.0;
// How much darker the dark areas are than the reference. 0.0 matches it, 0.1 is pure black.
const float DARKNESS = 0.07;
const float3 BG = float3(0.102, 0.102, 0.110);

float noise(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float smoothNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(noise(i), noise(i + float2(1.0, 0.0)), f.x),
               mix(noise(i + float2(0.0, 1.0)), noise(i + float2(1.0, 1.0)), f.x), f.y);
}

// Five colors spread from the top of the screen to the bottom.
float3 keys(float y, float3 a, float3 b, float3 c, float3 d, float3 e) {
    float t = clamp(y, 0.0, 1.0) * 4.0;
    float3 col = mix(a, b, clamp(t, 0.0, 1.0));
    col = mix(col, c, clamp(t - 1.0, 0.0, 1.0));
    col = mix(col, d, clamp(t - 2.0, 0.0, 1.0));
    return mix(col, e, clamp(t - 3.0, 0.0, 1.0));
}

// Fade from the screen edge (d = 0) into the background.
float3 fade(float d, float3 c0, float3 c1, float3 c2) {
    float3 col = mix(c0, c1, clamp(d / 0.085, 0.0, 1.0));
    col = mix(col, c2, clamp((d - 0.085) / 0.1, 0.0, 1.0));
    return mix(col, BG, smoothstep(0.17, 0.30, d));
}

float3 leftGlow(float d, float y) {
    float3 c0 = keys(y,
        float3(0.106, 0.106, 0.114),
        float3(0.388, 0.125, 0.357),
        float3(0.306, 0.200, 0.161),
        float3(0.749, 0.545, 0.361),
        float3(0.902, 0.871, 0.510));
    float3 c1 = keys(y,
        float3(0.102, 0.102, 0.110),
        float3(0.114, 0.102, 0.125),
        float3(0.129, 0.098, 0.125),
        float3(0.322, 0.204, 0.227),
        float3(0.886, 0.733, 0.541));
    float3 c2 = keys(y,
        float3(0.102, 0.102, 0.110),
        float3(0.102, 0.102, 0.110),
        float3(0.102, 0.102, 0.110),
        float3(0.122, 0.098, 0.176),
        float3(0.341, 0.161, 0.475));
    return fade(d, c0, c1, c2);
}

float3 rightGlow(float d, float y) {
    float3 c0 = keys(y,
        float3(0.894, 0.765, 0.604),
        float3(0.882, 0.686, 0.537),
        float3(0.420, 0.255, 0.314),
        float3(0.208, 0.149, 0.294),
        float3(0.118, 0.102, 0.161));
    float3 c1 = keys(y,
        float3(0.839, 0.580, 0.541),
        float3(0.663, 0.396, 0.416),
        float3(0.180, 0.118, 0.176),
        float3(0.137, 0.098, 0.149),
        float3(0.110, 0.098, 0.118));
    float3 c2 = keys(y,
        float3(0.341, 0.176, 0.282),
        float3(0.145, 0.102, 0.133),
        float3(0.110, 0.102, 0.114),
        float3(0.102, 0.102, 0.110),
        float3(0.102, 0.102, 0.110));
    return fade(d, c0, c1, c2);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / size;

    // Soft vertical streaks that drift in a circle, so the loop has no jump
    float2 drift = float2(cos(phase), sin(phase)) * MOTION;
    float streak = smoothNoise(float2(uv.x * 45.0, uv.y * 3.0) + drift) - 0.5;
    streak += 0.5 * (smoothNoise(float2(uv.x * 110.0, uv.y * 5.0) - drift) - 0.5);

    float3 col;
    if (uv.x < 0.5) {
        float sway = 0.22 * sin(uv.y * 5.0 + phase) + 0.12 * sin(uv.y * 11.0 - 2.0 * phase);
        float d = uv.x * (1.0 + sway * MOTION) + streak * 0.03;
        col = leftGlow(d, uv.y + 0.14 * sin(phase) * MOTION);
    } else {
        float sway = 0.22 * sin(uv.y * 4.0 - phase + 2.0) + 0.12 * sin(uv.y * 9.0 + 2.0 * phase);
        float d = (1.0 - uv.x) * (1.0 + sway * MOTION) + streak * 0.03;
        col = rightGlow(d, uv.y - 0.14 * sin(phase + 1.0) * MOTION);
    }

    // Deepen the shadows and leave the bright light as it is
    float lum = dot(col, float3(0.299, 0.587, 0.114));
    col = max(col - DARKNESS * (1.0 - smoothstep(0.10, 0.50, lum)), 0.0);

    // Film grain
    col += (noise(floor(fragCoord / 1.5)) - 0.5) * GRAIN;
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""