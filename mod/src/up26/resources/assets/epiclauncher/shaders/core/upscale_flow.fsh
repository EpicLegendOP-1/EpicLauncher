#version 330
#ifdef LOCATIONS
#extension GL_ARB_separate_shader_objects : require
#define AT(n) layout(location = n)
#else
#define AT(n)
#endif

// Epic Flow: adds this frame's small picture to the earlier frames. Every frame looks at slightly different spots, so
// together they show more detail than one. The depth tells where a pixel of the still world was in the last frame.
// Things that move by themselves aren't followed; their old pixels are held to the colors around, so they fade quickly.

uniform sampler2D InSampler;
uniform sampler2D InDepth;
uniform sampler2D History;

layout(std140) uniform Flow {
    mat4 Back;
    vec4 Frame; // the shift of this frame, how many frames to keep, whether there are earlier ones
    vec4 Depth; // from the depth picture to the depth of the camera
};

AT(0) in vec2 texCoord;
AT(0) out vec4 fragColor;

// between pixels without the blur of a plain read, which would add up over the frames
vec4 earlier(vec2 uv, vec2 size) {
    vec2 pos = uv * size, mid = floor(pos - 0.5) + 0.5, f = pos - mid;
    vec2 w0 = f * (-0.5 + f * (1.0 - 0.5 * f)), w1 = 1.0 + f * f * (-2.5 + 1.5 * f);
    vec2 w2 = f * (0.5 + f * (2.0 - 1.5 * f)), w3 = f * f * (-0.5 + 0.5 * f), w = w1 + w2;
    vec2 a = (mid - 1.0) / size, b = (mid + w2 / w) / size, c = (mid + 2.0) / size;
    vec4 sum = textureLod(History, b, 0.0) * (w.x * w.y)
        + textureLod(History, vec2(b.x, a.y), 0.0) * (w.x * w0.y) + textureLod(History, vec2(b.x, c.y), 0.0) * (w.x * w3.y)
        + textureLod(History, vec2(a.x, b.y), 0.0) * (w0.x * w.y) + textureLod(History, vec2(c.x, b.y), 0.0) * (w3.x * w.y);
    return sum / (w.x * w.y + w.x * (w0.y + w3.y) + w.y * (w0.x + w3.x));
}

void main() {
    ivec2 last = textureSize(InSampler, 0) - 1;
    vec2 size = vec2(last + 1), full = vec2(textureSize(History, 0)), ratio = full / size;
    vec2 at = (texCoord + Frame.xy) * size;
    ivec2 mid = ivec2(floor(at));

    vec3 sum = vec3(0.0), dark = vec3(1.0), bright = vec3(0.0);
    float weights = 0.0, nearest = 1e9, depth = 0.0;
    for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
        ivec2 o = ivec2(i, j), p = clamp(mid + o, ivec2(0), last);
        vec3 c = texelFetch(InSampler, p, 0).rgb;
        vec2 d = vec2(mid + o) + 0.5 - at;
        float far = dot(d, d), w = exp(-2.0 * ratio.x * far);
        sum += c * w;
        weights += w;
        nearest = min(nearest, far);
        dark = min(dark, c);
        bright = max(bright, c);
        if (i == 0 || j == 0) depth = max(depth, texelFetch(InDepth, p, 0).r); // the closest thing, so edges move with it
    }
    vec3 now = sum / weights;
    // a pixel that was really looked at counts more than one between
    float sure = max(exp(-1.5 * nearest * ratio.x * ratio.x), 0.04);

    // the sky and plain colors have nothing to add up
    if (all(lessThan(bright - dark, vec3(0.012)))) {
        fragColor = vec4(now, sure);
        return;
    }

    vec4 old = Back * vec4(texCoord * 2.0 - 1.0, depth * Depth.x + Depth.y, 1.0);
    vec2 was = old.xy / old.w * 0.5 + 0.5;
    if (Frame.w < 0.5 || old.w <= 0.0 || was != clamp(was, vec2(0.0), vec2(1.0))) {
        fragColor = vec4(now, sure);
        return;
    }
    vec4 history = earlier(was, full);
    vec3 held = clamp(history.rgb, dark, bright);
    // what had to be changed a lot was something else
    vec3 off = abs(held - history.rgb);
    float frames = max(history.a, 0.0) * (1.0 - min(1.0, max(off.r, max(off.g, off.b)) * 2.0));
    float count = min(frames + sure, Frame.z);
    fragColor = vec4(mix(held, now, clamp(sure / count, 0.0, 1.0)), count);
}
