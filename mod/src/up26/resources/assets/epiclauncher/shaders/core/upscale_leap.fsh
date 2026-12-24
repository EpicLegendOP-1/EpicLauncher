#version 330
#ifdef LOCATIONS
#extension GL_ARB_separate_shader_objects : require
#define AT(n) layout(location = n)
#else
#define AT(n)
#endif

// Epic Leap: a cubic filter that enlarges and sharpens in one go. Reading between pixels lets the graphics card mix
// 12 pixels with 5 reads. Looking for the direction of edges, as FSR 1 does, brought nothing on block textures.

uniform sampler2D InSampler;

AT(0) in vec2 texCoord;
AT(0) out vec4 fragColor;

// how deep the filter goes below zero, which is what sharpens
const float A = -1.4 * SHARPNESS;

// Keys' cubic for the pixels nearer than one pixel
vec2 near(vec2 x) {
    return ((A + 2.0) * x - (A + 3.0)) * x * x + 1.0;
}

void main() {
    ivec2 last = textureSize(InSampler, 0) - 1;
    vec2 size = vec2(last + 1);
    vec2 pos = texCoord * size - 0.5, base = floor(pos), t = pos - base;

    // the four pixels around
    ivec2 p = ivec2(base);
    vec3 a = texelFetch(InSampler, clamp(p, ivec2(0), last), 0).rgb;
    vec3 b = texelFetch(InSampler, clamp(p + ivec2(1, 0), ivec2(0), last), 0).rgb;
    vec3 c = texelFetch(InSampler, clamp(p + ivec2(0, 1), ivec2(0), last), 0).rgb;
    vec3 d = texelFetch(InSampler, clamp(p + 1, ivec2(0), last), 0).rgb;
    vec3 dark = min(min(a, b), min(c, d)), bright = max(max(a, b), max(c, d));

    // nothing to sharpen in the sky and on plain colors, so the other five reads can be saved there
    if (all(lessThan(bright - dark, vec3(0.012)))) {
        fragColor = vec4(mix(mix(a, b, t.x), mix(c, d, t.x), t.y), 1.0);
        return;
    }

    vec2 u = 1.0 - t;
    vec2 before = A * t * u * u, after = A * u * t * t, second = near(u), both = near(t) + second;
    vec2 mid = (base + 0.5 + second / both) / size, lo = (base - 0.5) / size, hi = (base + 2.5) / size;
    vec3 sum = textureLod(InSampler, mid, 0.0).rgb * (both.x * both.y)
        + textureLod(InSampler, vec2(mid.x, lo.y), 0.0).rgb * (both.x * before.y)
        + textureLod(InSampler, vec2(mid.x, hi.y), 0.0).rgb * (both.x * after.y)
        + textureLod(InSampler, vec2(lo.x, mid.y), 0.0).rgb * (before.x * both.y)
        + textureLod(InSampler, vec2(hi.x, mid.y), 0.0).rgb * (after.x * both.y);
    sum /= both.x * both.y + both.x * (before.y + after.y) + both.y * (before.x + after.x);

    // never brighter or darker than the pixels around, so edges get no glow
    fragColor = vec4(clamp(sum, dark, bright), 1.0);
}
