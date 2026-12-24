package com.hamgar.soundvibe.feature.topsongs.component

internal const val TOP_SONG_SHADER = """
uniform float2 size;
// Animate from 0 to 2*PI and restart. The loop is seamless.
uniform float phase;
// The color the background should match
layout(color) uniform half4 tint;

const float GRAIN = 0.08;
// Strength of the woven dot texture on the edges. 0.0 is smooth.
const float HALFTONE = 0.028;
// How far the shapes travel. 0.0 is still, 1.5 is lively.
const float MOTION = 1.0;
// 0.0 = one color family, 1.9 = colorful like the original
const float HUE_SPREAD = 0.7;

float noise(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

// Soft tapered stroke from a to b: 1 along the middle, fading to 0.
// a, b and r are in pixels of the 1080x1920 reference.
float blob(float2 p, float2 a, float2 b, float2 r, float offset) {
    a /= 1080.0;
    b /= 1080.0;
    r /= 1080.0;
    float2 drift = float2(0.035 * sin(phase + offset), 0.055 * cos(phase + offset)) * MOTION;
    float2 c = p - drift - a;
    float2 d = b - a;
    float h = clamp(dot(c, d) / dot(d, d), 0.0, 1.0);
    float2 q = (c - d * h) / mix(r.x, r.y, h);
    return exp(-dot(q, q));
}

// max() with a rounded join, so neighbouring shapes melt together.
float merge(float v, float f) {
    float m = max(0.08 - abs(v - f), 0.0) / 0.08;
    return max(v, f) + m * m * 0.02 * min(1.0, min(v, f) * 10.0);
}

float3 lch(float L, float C, float h) {
    return float3(L, C * cos(h), C * sin(h));
}

// Black > dark shade > mid shade > your color's hue > near white
float3 ramp(float v) {
    // Read the hue and strength of the tint (OKLab)
    float3 rgb = pow(max(float3(tint.rgb), float3(0.0)), float3(2.2));
    float3 t = pow(float3(
        dot(rgb, float3(0.4122, 0.5363, 0.0514)),
        dot(rgb, float3(0.2119, 0.6807, 0.1074)),
        dot(rgb, float3(0.0883, 0.2817, 0.6300))), float3(1.0 / 3.0));
    float a = dot(t, float3(1.9780, -2.4286, 0.4506));
    float b = dot(t, float3(0.0259, 0.7828, -0.8087));
    float h = atan(b, a + 0.00001);
    float k = min(length(float2(a, b)) / 0.15, 1.2);

    // Brightness is fixed, so the shapes stay visible with any tint
    float3 c = lch(0.08, 0.02 * k, h - HUE_SPREAD);
    c = mix(c, lch(0.50, 0.16 * k, h - HUE_SPREAD), smoothstep(0.30, 0.50, v));
    c = mix(c, lch(0.62, 0.13 * k, h - HUE_SPREAD * 0.5), smoothstep(0.54, 0.64, v));
    c = mix(c, lch(0.77, 0.18 * k, h), smoothstep(0.61, 0.72, v));
    c = mix(c, lch(0.97, 0.05 * k, h), smoothstep(0.83, 0.97, v));

    // OKLab back to RGB
    float3 m = float3(
        c.x + 0.3963 * c.y + 0.2158 * c.z,
        c.x - 0.1056 * c.y - 0.0639 * c.z,
        c.x - 0.0895 * c.y - 1.2915 * c.z);
    m = m * m * m;
    float3 o = float3(
        dot(m, float3(4.0767, -3.3077, 0.2310)),
        dot(m, float3(-1.2684, 2.6098, -0.3413)),
        dot(m, float3(-0.0042, -0.7034, 1.7076)));
    return pow(clamp(o, 0.0, 1.0), float3(1.0 / 2.2));
}

half4 main(float2 fragCoord) {
    float2 p = fragCoord / size * float2(1.0, 1.78);

    // Liquid distortion
    float2 q = p;
    q.x += 0.050 * sin(p.y * 4.5 + MOTION * sin(phase)) + 0.018 * sin(p.y * 11.0 + 2.0 * MOTION * cos(phase));
    q.y += 0.045 * cos(p.x * 5.5 + MOTION * cos(phase)) + 0.015 * sin(p.x * 9.0 + 2.0 * MOTION * sin(phase));

    float v = 0.0;
    // lime wedge
    v = merge(v, blob(q, float2(500.0, 360.0), float2(850.0, 480.0), float2(205.0, 85.0), 0.0) * 0.77);
    // lime wedge, upper tip
    v = merge(v, blob(q, float2(500.0, 240.0), float2(490.0, 370.0), float2(150.0, 190.0), 1.0) * 0.74);
    // red arm, top left
    v = merge(v, blob(q, float2(170.0, -60.0), float2(380.0, 410.0), float2(100.0, 185.0), 2.0) * 0.52);
    // red tail to the right
    v = merge(v, blob(q, float2(830.0, 455.0), float2(1140.0, 770.0), float2(120.0, 100.0), 0.5) * 0.55);
    // cream streak
    v = merge(v, blob(q, float2(700.0, -20.0), float2(895.0, 335.0), float2(100.0, 118.0), 2.6) * 1.04);
    // top right corner
    v = merge(v, blob(q, float2(950.0, -70.0), float2(1050.0, -20.0), float2(150.0, 160.0), 4.0) * 0.58);
    // red dot
    v = merge(v, blob(q, float2(660.0, 905.0), float2(712.0, 1010.0), float2(100.0, 95.0), 3.2) * 0.55);
    // left stripe
    v = merge(v, blob(q, float2(215.0, 1210.0), float2(265.0, 1540.0), float2(105.0, 145.0), 0.8) * 0.55);
    // left stripe, tail
    v = merge(v, blob(q, float2(260.0, 1500.0), float2(330.0, 1990.0), float2(140.0, 130.0), 1.8) * 0.62);
    // far left edge
    v = merge(v, blob(q, float2(-60.0, 1450.0), float2(-15.0, 1820.0), float2(70.0, 115.0), 3.6) * 0.83);
    // bottom right
    v = merge(v, blob(q, float2(880.0, 1980.0), float2(1140.0, 1880.0), float2(150.0, 200.0), 5.6) * 0.78);

    // 45 degree halftone screen
    float2 s = float2(fragCoord.x - fragCoord.y, fragCoord.x + fragCoord.y) * 0.707 * 6.2832 / (size.x / 150.0);
    v += sin(s.x) * sin(s.y) * HALFTONE * clamp((v - 0.03) / 0.17, 0.0, 1.0);

    // Film grain
    float n = noise(floor(fragCoord / 1.5)) - 0.5;
    v += n * 0.035;

    float3 col = clamp(ramp(v) + n * GRAIN, 0.0, 1.0);
    return half4(half3(col), 1.0);
}
"""