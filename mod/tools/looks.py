#!/usr/bin/env python3
"""Writes the shader looks of the Epic Rewind editor in the formats the different Minecraft versions read.

Minecraft's own post effects run them, so they need no other mod. Run it after changing a look or the
shader: python3 mod/tools/looks.py
"""
import json
import os

MOD = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# Grade: saturation, contrast, brightness, warmth. Glow: strength, from which brightness, size, dark edges.
# Shade and Light are added to dark and bright parts. Extra: sharpness, cartoon steps.
LOOKS = {
    "vivid": dict(Grade=[1.4, 1.12, 1.03, 0.0], Glow=[0.12, 0.7, 14, 0.15], Shade=[0, 0, 0.01, 0], Light=[0.02, 0.01, 0, 0], Extra=[0.35, 0, 0, 0]),
    "cinematic": dict(Grade=[1.05, 1.18, 0.98, 0.02], Glow=[0.25, 0.65, 24, 0.5], Shade=[-0.03, 0.02, 0.06, 0], Light=[0.06, 0.02, -0.05, 0], Extra=[0.15, 0, 0, 0]),
    "golden_hour": dict(Grade=[1.15, 1.05, 1.04, 0.14], Glow=[0.45, 0.6, 30, 0.3], Shade=[0.04, 0.0, 0.03, 0], Light=[0.09, 0.03, -0.06, 0], Extra=[0, 0, 0, 0]),
    "dreamy": dict(Grade=[1.12, 0.92, 1.06, 0.02], Glow=[0.75, 0.4, 36, 0.15], Shade=[0.05, 0.02, 0.07, 0], Light=[0.02, 0, 0.02, 0], Extra=[0, 0, 0, 0]),
    "moonlight": dict(Grade=[0.7, 1.1, 0.72, -0.14], Glow=[0.4, 0.5, 28, 0.55], Shade=[-0.01, 0.01, 0.07, 0], Light=[-0.03, 0.0, 0.06, 0], Extra=[0, 0, 0, 0]),
    "neon": dict(Grade=[1.6, 1.15, 0.95, 0.0], Glow=[0.7, 0.45, 30, 0.45], Shade=[0.1, -0.03, 0.14, 0], Light=[-0.05, 0.05, 0.09, 0], Extra=[0.1, 0, 0, 0]),
    "vintage": dict(Grade=[0.6, 0.9, 1.0, 0.09], Glow=[0.15, 0.7, 18, 0.5], Shade=[0.09, 0.06, 0.04, 0], Light=[0.0, -0.01, -0.07, 0], Extra=[0, 0, 0, 0]),
    "noir": dict(Grade=[0.0, 1.2, 1.1, 0.0], Glow=[0.2, 0.7, 20, 0.65], Shade=[0, 0, 0, 0], Light=[0, 0, 0, 0], Extra=[0.2, 0, 0, 0]),
    "cartoon": dict(Grade=[1.5, 1.05, 1.05, 0.0], Glow=[0.0, 1.0, 1, 0.0], Shade=[0, 0, 0, 0], Light=[0, 0, 0, 0], Extra=[0, 7, 0, 0]),
}
PARTS = ["Grade", "Glow", "Shade", "Light", "Extra"]

BODY = """vec3 at(vec2 p) { return TEXTURE(SAMPLER, clamp(p, 0.0, 1.0)).rgb; }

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
    OUT = vec4(clamp(c, 0.0, 1.0), 1.0);
}
"""


def shader(head, **words):
    s = BODY
    for k, v in words.items():
        s = s.replace(k, v)
    return head + "\n" + s


def write(folder, path, text):
    p = os.path.join(MOD, folder, "resources/assets", path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        f.write(text if isinstance(text, str) else json.dumps(text, indent=1) + "\n")


# up to 1.21.1: a program with uniforms, and one list of passes for each look
UNIFORMS = "".join("uniform vec4 %s;\n" % p for p in PARTS)
OLD = "uniform sampler2D DiffuseSampler;\nuniform vec2 InSize;\n" + UNIFORMS
MATRIX = [1.0 if i % 5 == 0 else 0.0 for i in range(16)]


def floats(name, values):
    return {"name": name, "type": "float", "count": len(values), "values": values}


PROGRAM = {
    "blend": {"func": "add", "srcrgb": "one", "dstrgb": "zero"}, "vertex": "blit", "fragment": "epic_look",
    "attributes": ["Position"], "samplers": [{"name": "DiffuseSampler"}],
    "uniforms": [{"name": "ProjMat", "type": "matrix4x4", "count": 16, "values": MATRIX}, floats("InSize", [1.0, 1.0]), floats("OutSize", [1.0, 1.0])]
    + [floats(p, [0.0] * 4) for p in PARTS]}
for folder, text in {
        "legacy/src/c1_8": shader("#version 120\n\nvarying vec2 texCoord;\n" + OLD, TEXTURE="texture2D", SAMPLER="DiffuseSampler", OUT="gl_FragColor"),
        "src/v1_16": shader("#version 120\n\nvarying vec2 texCoord;\n" + OLD, TEXTURE="texture2D", SAMPLER="DiffuseSampler", OUT="gl_FragColor"),
        "src/v1_21_1": shader("#version 150\n\nin vec2 texCoord;\nout vec4 fragColor;\n" + OLD, TEXTURE="texture", SAMPLER="DiffuseSampler", OUT="fragColor")}.items():
    write(folder, "minecraft/shaders/program/epic_look.json", PROGRAM)
    write(folder, "minecraft/shaders/program/epic_look.fsh", text)
    for name, look in LOOKS.items():
        write(folder, "epiclauncher/shaders/post/%s.json" % name, {"targets": ["swap"], "passes": [
            {"name": "epic_look", "intarget": "minecraft:main", "outtarget": "swap", "uniforms": [{"name": p, "values": [float(v) for v in look[p]]} for p in PARTS]},
            {"name": "blit", "intarget": "swap", "outtarget": "minecraft:main"}]})

# newer: uniform blocks; from 26.3 on everything between shaders needs a number
BLOCKS = "layout(std140) uniform SamplerInfo {\n    vec2 OutSize;\n    vec2 InSize;\n};\n\nlayout(std140) uniform LookConfig {\n" + "".join("    vec4 %s;\n" % p for p in PARTS) + "};\n"
write("src/look_a", "epiclauncher/shaders/post/look.fsh", shader(
    "#version 330\n\nuniform sampler2D InSampler;\n\nin vec2 texCoord;\nout vec4 fragColor;\n\n" + BLOCKS, TEXTURE="texture", SAMPLER="InSampler", OUT="fragColor"))
write("src/look_b", "epiclauncher/shaders/post/look.fsh", shader(
    "#version 330\n#extension GL_ARB_separate_shader_objects : require\n\nuniform sampler2D InSampler;\n\nlayout(location = 0) in vec2 texCoord;\nlayout(location = 0) out vec4 fragColor;\n\n" + BLOCKS,
    TEXTURE="texture", SAMPLER="InSampler", OUT="fragColor"))
for folder, vertex in (("src/client", "screenquad"), ("src/v26_4", "screentriangle")):
    for name, look in LOOKS.items():
        write(folder, "epiclauncher/post_effect/%s.json" % name, {"targets": {"swap": {}}, "passes": [
            {"vertex_shader": "minecraft:core/" + vertex, "fragment_shader": "epiclauncher:post/look", "inputs": [{"sampler_name": "In", "target": "minecraft:main"}],
             "output": "swap", "uniforms": {"LookConfig": [{"name": p, "type": "vec4", "value": [float(v) for v in look[p]]} for p in PARTS]}},
            {"vertex_shader": "minecraft:core/" + vertex, "fragment_shader": "minecraft:post/blit", "inputs": [{"sampler_name": "In", "target": "swap"}],
             "output": "minecraft:main", "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]})
