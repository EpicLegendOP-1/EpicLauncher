#version 330
#ifdef LOCATIONS
#extension GL_ARB_separate_shader_objects : require
#define AT(n) layout(location = n)
#else
#define AT(n)
#endif

uniform sampler2D InSampler;

AT(0) in vec2 texCoord;
AT(0) out vec4 fragColor;

void main() {
    fragColor = vec4(texture(InSampler, texCoord).rgb, 1.0);
}
