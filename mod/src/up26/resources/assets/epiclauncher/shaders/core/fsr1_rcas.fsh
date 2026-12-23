#version 330
#ifdef LOCATIONS
#extension GL_ARB_separate_shader_objects : require
#define AT(n) layout(location = n)
#else
#define AT(n)
#endif

// AMD FidelityFX Super Resolution 1.0, RCAS (sharpening).
// Copyright (c) 2021 Advanced Micro Devices, Inc. All rights reserved. MIT license, see licenses/fsr1.txt.
// Rewritten for GLSL 330 from ffx_fsr1.h: single texel reads instead of gathers, exact instead of approximate divisions.

uniform sampler2D InSampler;

AT(0) in vec2 texCoord;
AT(0) out vec4 fragColor;

vec3 at(ivec2 p) {
    return texelFetch(InSampler, clamp(p, ivec2(0), textureSize(InSampler, 0) - 1), 0).rgb;
}

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    vec3 b=at(p+ivec2(0,-1)),d=at(p+ivec2(-1,0)),e=at(p),f=at(p+ivec2(1,0)),h=at(p+ivec2(0,1));
    vec3 mn=min(min(b,d),min(f,h)), mx=max(max(b,d),max(f,h));
    vec3 lo=min(mn,e)/max(4.0*mx,1e-5), hi=(1.0-max(mx,e))/min(4.0*mn-4.0,-1e-5);
    vec3 l3=max(-lo,hi);
    float lobe=max(-0.1875,min(max(l3.r,max(l3.g,l3.b)),0.0)) * exp2(-2.0 * (1.0 - SHARPNESS));
    fragColor=vec4((lobe*(b+d+h+f)+e)/(4.0*lobe+1.0),1);
}
