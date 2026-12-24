package com.hamgar.soundvibe.feature.insight

internal const val CAT_SHADER = """
uniform float2 size;
// Animate from 0 to 2*PI and restart. Only the eyes move.
uniform float phase;

const float GRAIN = 0.30;
// 1.0 is the original glow. 0.45 keeps white text readable over the eyes.
const float EYE_BRIGHTNESS = 0.45;
// Moves the cat down (positive) or up (negative), as a fraction of screen height.
const float CAT_OFFSET_Y = 0.0;
const float3 BG = float3(0.008, 0.024, 0.047);
const float3 EYE = float3(0.98, 0.95, 0.92);

float noise(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

// One side of the cat outline. Returns (squared distance, inside sign)
// and collects the rim light color from nearby sides.
float2 edge(float2 s, float2 p, float2 a, float2 b, float3 ca, float3 cb, inout float4 acc) {
    float2 e = b - a;
    float2 w = p - a;
    float h = clamp(dot(w, e) / dot(e, e), 0.0, 1.0);
    float2 q = w - e * h;
    float d = dot(q, q);
    float weight = exp(-sqrt(d) / 28.0);
    acc += float4(mix(ca, cb, h), 1.0) * weight;
    bool c1 = p.y >= a.y;
    bool c2 = p.y < b.y;
    bool c3 = e.x * w.y > e.y * w.x;
    if ((c1 && c2 && c3) || (!c1 && !c2 && !c3)) s.y = -s.y;
    s.x = min(s.x, d);
    return s;
}

float3 across(float x, float3 l, float3 m, float3 r) {
    float3 c = mix(l, m, smoothstep(370.0, 512.0, x));
    return mix(c, r, smoothstep(512.0, 720.0, x));
}

// Color of the dark fur inside the outline
float3 body(float2 p) {
    float3 r0 = across(p.x, float3(0.071, 0.165, 0.267), float3(0.106, 0.141, 0.192), float3(0.427, 0.345, 0.271));
    float3 r1 = across(p.x, float3(0.047, 0.133, 0.231), float3(0.047, 0.106, 0.165), float3(0.161, 0.196, 0.243));
    float3 r2 = across(p.x, float3(0.035, 0.137, 0.243), float3(0.051, 0.141, 0.239), float3(0.090, 0.157, 0.231));
    float3 r3 = across(p.x, float3(0.020, 0.078, 0.149), float3(0.020, 0.067, 0.122), float3(0.012, 0.039, 0.075));
    float3 c = mix(r0, r1, smoothstep(520.0, 850.0, p.y));
    c = mix(c, r2, smoothstep(850.0, 1100.0, p.y));
    c = mix(c, r3, smoothstep(1100.0, 1330.0, p.y));
    return mix(c, BG, smoothstep(1280.0, 1460.0, p.y));
}

// 1 while the eye is closing around the moment c, else 0
float blink(float t, float c) {
    return 1.0 - smoothstep(0.004, 0.022, abs(t - c));
}

float3 eye(float3 col, float2 p, float2 centre, float open, float n) {
    float2 d = p - centre;
    float ball = length(d / float2(45.0, 47.0 * max(open, 0.07)));
    float halo = length(d / float2(70.0, 70.0 * max(open, 0.4)));
    float power = 0.25 + 0.75 * open;
    col += float3(0.16, 0.34, 0.58) * exp(-halo * halo) * power * EYE_BRIGHTNESS;
    float mask = 1.0 - smoothstep(0.78, 1.18, ball + n * 0.28);
    return mix(col, EYE * EYE_BRIGHTNESS, mask * (0.35 + 0.65 * smoothstep(0.0, 0.25, open)));
}

half4 main(float2 fragCoord) {
    // Fit the 1024x1536 artwork to the screen without stretching
    float scale = min(size.x / 1024.0, size.y / 1536.0);
    float2 p = (fragCoord - size * float2(0.5, 0.5 + CAT_OFFSET_Y)) / scale + float2(512.0, 768.0);

    float2 s = float2(1e9, 1.0);
    float4 acc = float4(0.0);
    s = edge(s, p, float2(348.0, 335.0), float2(390.0, 362.0),
        float3(0.090, 0.216, 0.353), float3(0.106, 0.243, 0.388), acc);
    s = edge(s, p, float2(390.0, 362.0), float2(440.0, 428.0),
        float3(0.106, 0.243, 0.388), float3(0.141, 0.271, 0.416), acc);
    s = edge(s, p, float2(440.0, 428.0), float2(480.0, 442.0),
        float3(0.141, 0.271, 0.416), float3(0.173, 0.286, 0.420), acc);
    s = edge(s, p, float2(480.0, 442.0), float2(545.0, 445.0),
        float3(0.173, 0.286, 0.420), float3(0.216, 0.290, 0.388), acc);
    s = edge(s, p, float2(545.0, 445.0), float2(612.0, 436.0),
        float3(0.216, 0.290, 0.388), float3(0.325, 0.333, 0.373), acc);
    s = edge(s, p, float2(612.0, 436.0), float2(645.0, 395.0),
        float3(0.325, 0.333, 0.373), float3(0.431, 0.392, 0.373), acc);
    s = edge(s, p, float2(645.0, 395.0), float2(685.0, 330.0),
        float3(0.431, 0.392, 0.373), float3(0.608, 0.498, 0.400), acc);
    s = edge(s, p, float2(685.0, 330.0), float2(718.0, 312.0),
        float3(0.608, 0.498, 0.400), float3(0.569, 0.459, 0.349), acc);
    s = edge(s, p, float2(718.0, 312.0), float2(745.0, 335.0),
        float3(0.569, 0.459, 0.349), float3(0.651, 0.522, 0.392), acc);
    s = edge(s, p, float2(745.0, 335.0), float2(775.0, 420.0),
        float3(0.651, 0.522, 0.392), float3(0.725, 0.580, 0.431), acc);
    s = edge(s, p, float2(775.0, 420.0), float2(808.0, 500.0),
        float3(0.725, 0.580, 0.431), float3(0.647, 0.518, 0.392), acc);
    s = edge(s, p, float2(808.0, 500.0), float2(825.0, 580.0),
        float3(0.647, 0.518, 0.392), float3(0.518, 0.424, 0.337), acc);
    s = edge(s, p, float2(825.0, 580.0), float2(828.0, 700.0),
        float3(0.518, 0.424, 0.337), float3(0.349, 0.314, 0.290), acc);
    s = edge(s, p, float2(828.0, 700.0), float2(830.0, 800.0),
        float3(0.349, 0.314, 0.290), float3(0.247, 0.247, 0.263), acc);
    s = edge(s, p, float2(830.0, 800.0), float2(838.0, 950.0),
        float3(0.247, 0.247, 0.263), float3(0.125, 0.157, 0.196), acc);
    s = edge(s, p, float2(838.0, 950.0), float2(832.0, 1100.0),
        float3(0.125, 0.157, 0.196), float3(0.051, 0.094, 0.141), acc);
    s = edge(s, p, float2(832.0, 1100.0), float2(805.0, 1250.0),
        float3(0.051, 0.094, 0.141), float3(0.020, 0.051, 0.090), acc);
    s = edge(s, p, float2(805.0, 1250.0), float2(750.0, 1350.0),
        float3(0.020, 0.051, 0.090), float3(0.008, 0.035, 0.071), acc);
    s = edge(s, p, float2(750.0, 1350.0), float2(600.0, 1400.0),
        float3(0.008, 0.035, 0.071), float3(0.008, 0.035, 0.071), acc);
    s = edge(s, p, float2(600.0, 1400.0), float2(400.0, 1390.0),
        float3(0.008, 0.035, 0.071), float3(0.012, 0.055, 0.106), acc);
    s = edge(s, p, float2(400.0, 1390.0), float2(250.0, 1320.0),
        float3(0.012, 0.055, 0.106), float3(0.024, 0.102, 0.188), acc);
    s = edge(s, p, float2(250.0, 1320.0), float2(180.0, 1200.0),
        float3(0.024, 0.102, 0.188), float3(0.047, 0.161, 0.278), acc);
    s = edge(s, p, float2(180.0, 1200.0), float2(180.0, 1080.0),
        float3(0.047, 0.161, 0.278), float3(0.075, 0.216, 0.357), acc);
    s = edge(s, p, float2(180.0, 1080.0), float2(208.0, 980.0),
        float3(0.075, 0.216, 0.357), float3(0.118, 0.294, 0.463), acc);
    s = edge(s, p, float2(208.0, 980.0), float2(255.0, 880.0),
        float3(0.118, 0.294, 0.463), float3(0.137, 0.322, 0.502), acc);
    s = edge(s, p, float2(255.0, 880.0), float2(278.0, 780.0),
        float3(0.137, 0.322, 0.502), float3(0.137, 0.314, 0.490), acc);
    s = edge(s, p, float2(278.0, 780.0), float2(280.0, 650.0),
        float3(0.137, 0.314, 0.490), float3(0.149, 0.329, 0.506), acc);
    s = edge(s, p, float2(280.0, 650.0), float2(284.0, 540.0),
        float3(0.149, 0.329, 0.506), float3(0.165, 0.341, 0.522), acc);
    s = edge(s, p, float2(284.0, 540.0), float2(297.0, 440.0),
        float3(0.165, 0.341, 0.522), float3(0.161, 0.341, 0.518), acc);
    s = edge(s, p, float2(297.0, 440.0), float2(320.0, 365.0),
        float3(0.161, 0.341, 0.518), float3(0.114, 0.267, 0.427), acc);
    s = edge(s, p, float2(320.0, 365.0), float2(348.0, 335.0),
        float3(0.114, 0.267, 0.427), float3(0.090, 0.216, 0.353), acc);

    float inside = -s.y * sqrt(s.x);
    float3 rim = acc.rgb / max(acc.a, 1e-20);
    float low = smoothstep(700.0, 1150.0, p.y);

    float3 col;
    if (inside < 18.0) {
        float k = (18.0 - inside) / mix(36.0, 70.0, low);
        col = mix(BG, rim, exp(-k * k));
    } else {
        float k = (inside - 18.0) / mix(48.0, 120.0, low);
        col = mix(body(p), rim, exp(-k * k));
    }

    // Warm haze behind the right ear
    float2 haze = (p - float2(770.0, 370.0)) / 170.0;
    col += float3(0.055, 0.038, 0.018) * exp(-dot(haze, haze));

    // Eyes: look right, then left, then back, with a few blinks
    float t = fract(phase / 6.2831853);
    float lookX = 18.0 * (smoothstep(0.14, 0.19, t) - 2.0 * smoothstep(0.40, 0.46, t) + smoothstep(0.66, 0.71, t));
    float lookY = 7.0 * (smoothstep(0.40, 0.46, t) - smoothstep(0.66, 0.71, t));
    float open = 1.0 - max(blink(t, 0.30), max(blink(t, 0.80), blink(t, 0.85)));
    float n = noise(floor(p / 2.0)) - 0.5;
    float2 look = float2(lookX, lookY);
    col = eye(col, p, float2(442.0, 610.0) + look, open, n);
    col = eye(col, p, float2(628.0, 609.0) + look, open, n);

    // Still film grain, so nothing but the eyes changes
    float g = noise(floor(p / 2.0) + 17.0) - 0.5;
    col = col * (1.0 + g * GRAIN) + g * 0.012;
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""