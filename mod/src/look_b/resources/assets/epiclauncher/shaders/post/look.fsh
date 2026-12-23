#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform LookConfig {
    vec4 Grade;
    vec4 Glow;
    vec4 Shade;
    vec4 Light;
    vec4 Extra;
};

vec3 at(vec2 p) { return texture(InSampler, clamp(p, 0.0, 1.0)).rgb; }

float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

void main() {
    vec2 px = 1.0 / InSize;
    vec3 c = at(texCoord);
    if (Extra.x > 0.0 || Extra.y > 0.0) {
        vec3 n = at(texCoord + vec2(0.0, px.y)), s = at(texCoord - vec2(0.0, px.y)), e = at(texCoord + vec2(px.x, 0.0)), w = at(texCoord - vec2(px.x, 0.0));
        c = clamp(c + (c * 4.0 - n - s - e - w) * Extra.x * 0.5, 0.0, 1.0);
        if (Extra.y > 0.0) {
            float l = max(luma(c), 0.001);
            c *= mix(1.0, (floor(l * Extra.y) + 0.5) / Extra.y / l, 0.7);
            c *= 1.0 - 0.8 * smoothstep(0.25, 0.6, length(n - s) + length(e - w));
        }
    }
    if (Glow.x > 0.0) {
        vec3 light = vec3(0.0);
        for (int i = 0; i < 24; i++) {
            float r = sqrt((float(i) + 0.5) / 24.0) * Glow.z * InSize.y / 1080.0, a = float(i) * 2.39996;
            light += max(at(texCoord + vec2(cos(a), sin(a)) * r * px) - Glow.y, 0.0);
        }
        light *= Glow.x / 24.0 / (1.0 - Glow.y);
        c = 1.0 - (1.0 - c) * (1.0 - min(light, 1.0));
    }
    c = ((c - 0.5) * Grade.y + 0.5) * Grade.z;
    float l = clamp(luma(c), 0.0, 1.0);
    c = mix(vec3(l), c, Grade.x) * vec3(1.0 + Grade.w, 1.0, 1.0 - Grade.w);
    c += Shade.rgb * (1.0 - l) * (1.0 - l) + Light.rgb * l * l;
    c *= 1.0 - Glow.w * smoothstep(0.4, 1.1, distance(texCoord, vec2(0.5)) * 1.4142);
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
