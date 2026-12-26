package com.hamgar.soundvibe.core.shaders

internal const val CHROMA_SHADER = """
uniform float2 size;
// Animate from 0 to 2*PI and restart. The loop is seamless.
uniform float phase;
uniform float3 tint;

const float GRAIN = 0.13;
// How much the colors move. 0.0 is still, 1.5 is lively.
const float MOTION = 0.7;
// Anything darker than this is pure black
const float BLACK_POINT = 0.12;
// Anything brighter than this keeps its original color
const float SHADOW_END = 0.28;

float noise(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

// Five colors spread from the left of the screen to the right.
float3 row(float x, float3 a, float3 b, float3 c, float3 d, float3 e) {
    float t = x * 4.0;
    float3 col = mix(a, b, clamp(t, 0.0, 1.0));
    col = mix(col, c, clamp(t - 1.0, 0.0, 1.0));
    col = mix(col, d, clamp(t - 2.0, 0.0, 1.0));
    return mix(col, e, clamp(t - 3.0, 0.0, 1.0));
}

// Nine rows of colors, sampled from the top of the poster to the bottom.
float3 gradient(float x, float y) {
    float3 r0 = row(x,
        float3(0.810, 0.693, 0.872),
        float3(0.755, 0.680, 0.866),
        float3(0.363, 0.389, 0.811),
        float3(0.252, 0.262, 0.508),
        float3(0.312, 0.333, 0.704));
    float3 r1 = row(x,
        float3(0.807, 0.697, 0.867),
        float3(0.802, 0.690, 0.871),
        float3(0.483, 0.503, 0.862),
        float3(0.139, 0.137, 0.180),
        float3(0.154, 0.157, 0.219));
    float3 r2 = row(x,
        float3(0.787, 0.690, 0.869),
        float3(0.823, 0.694, 0.870),
        float3(0.705, 0.656, 0.870),
        float3(0.192, 0.195, 0.307),
        float3(0.169, 0.174, 0.255));
    float3 r3 = row(x,
        float3(0.736, 0.674, 0.869),
        float3(0.730, 0.669, 0.868),
        float3(0.540, 0.555, 0.867),
        float3(0.407, 0.428, 0.843),
        float3(0.319, 0.337, 0.722));
    float3 r4 = row(x,
        float3(0.429, 0.433, 0.655),
        float3(0.354, 0.367, 0.605),
        float3(0.255, 0.269, 0.509),
        float3(0.387, 0.405, 0.794),
        float3(0.349, 0.367, 0.748));
    float3 r5 = row(x,
        float3(0.124, 0.125, 0.157),
        float3(0.142, 0.143, 0.190),
        float3(0.154, 0.162, 0.223),
        float3(0.264, 0.275, 0.543),
        float3(0.210, 0.216, 0.367));
    float3 r6 = row(x,
        float3(0.102, 0.101, 0.128),
        float3(0.120, 0.116, 0.148),
        float3(0.139, 0.138, 0.178),
        float3(0.172, 0.179, 0.270),
        float3(0.143, 0.141, 0.192));
    float3 r7 = row(x,
        float3(0.097, 0.095, 0.126),
        float3(0.106, 0.102, 0.134),
        float3(0.125, 0.121, 0.152),
        float3(0.140, 0.138, 0.183),
        float3(0.135, 0.129, 0.171));
    float3 r8 = row(x,
        float3(0.096, 0.094, 0.121),
        float3(0.102, 0.100, 0.129),
        float3(0.117, 0.113, 0.144),
        float3(0.122, 0.118, 0.151),
        float3(0.132, 0.135, 0.173));

    float t = y * 8.0;
    float3 col = mix(r0, r1, clamp(t, 0.0, 1.0));
    col = mix(col, r2, clamp(t - 1.0, 0.0, 1.0));
    col = mix(col, r3, clamp(t - 2.0, 0.0, 1.0));
    col = mix(col, r4, clamp(t - 3.0, 0.0, 1.0));
    col = mix(col, r5, clamp(t - 4.0, 0.0, 1.0));
    col = mix(col, r6, clamp(t - 5.0, 0.0, 1.0));
    col = mix(col, r7, clamp(t - 6.0, 0.0, 1.0));
    col = mix(col, r8, clamp(t - 7.0, 0.0, 1.0));
    return col;
}

// Change hue without moving the gradient's luminance thresholds.
float3 recolor(float3 col, float3 t) {
    float3 w = float3(0.299, 0.587, 0.114);
    float l = dot(col, w);
    float tl = dot(t, w);
    if (l < tl) {
        return t * (l / max(tl, 0.001));
    }
    return mix(t, float3(1.0), (l - tl) / max(1.0 - tl, 0.001));
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / size;

    // Bend the coordinates so the colors flow. Whole multiples of phase keep the loop seamless.
    float2 warp;
    warp.x = 0.11 * sin(uv.y * 5.0 + phase) + 0.05 * sin((uv.x + uv.y) * 7.0 - 2.0 * phase);
    warp.y = 0.09 * cos(uv.x * 4.0 - phase) + 0.04 * sin((uv.x - uv.y) * 8.0 + 2.0 * phase);
    float2 p = clamp(uv + warp * MOTION, 0.0, 1.0);

    float3 col = gradient(p.x, p.y);
    col = recolor(col, tint);

    // Crush the dark areas to black, leaving the brighter colors untouched
    float luma = dot(col, float3(0.299, 0.587, 0.114));
    float mask = smoothstep(BLACK_POINT, SHADOW_END, luma);
    col *= mask;

    // Film grain, faded out in the blacks
    col += (noise(floor(fragCoord / 1.5)) - 0.5) * GRAIN * mask;
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""
