#version 330
#ifdef LOCATIONS
#extension GL_ARB_separate_shader_objects : require
#define AT(n) layout(location = n)
#else
#define AT(n)
#endif

// AMD FidelityFX Super Resolution 1.0, EASU (enlarging).
// Copyright (c) 2021 Advanced Micro Devices, Inc. All rights reserved. MIT license, see licenses/fsr1.txt.
// Rewritten for GLSL 330 from ffx_fsr1.h: single texel reads instead of gathers, exact instead of approximate divisions.

uniform sampler2D InSampler;

AT(0) in vec2 texCoord;
AT(0) out vec4 fragColor;

vec3 at(ivec2 p) {
    return texelFetch(InSampler, clamp(p, ivec2(0), textureSize(InSampler, 0) - 1), 0).rgb;
}

void tap(inout vec3 aC, inout float aW, vec2 off, vec2 dir, vec2 len, float lob, float clp, vec3 c) {
    vec2 v = vec2(dot(off, dir), dot(off, vec2(-dir.y, dir.x))) * len;
    float d2 = min(dot(v, v), clp);
    float wB = 0.4 * d2 - 1.0, wA = lob * d2 - 1.0;
    wB *= wB; wA *= wA;
    float w = (25.0 / 16.0 * wB - (25.0 / 16.0 - 1.0)) * wA;
    aC += c * w; aW += w;
}

void edge(inout vec2 dir, inout float len, float w, float lA, float lB, float lC, float lD, float lE) {
    float lenX = max(abs(lD - lC), abs(lC - lB)), dirX = lD - lB;
    dir.x += dirX * w;
    lenX = clamp(abs(dirX) / max(lenX, 1e-5), 0.0, 1.0);
    len += lenX * lenX * w;
    float lenY = max(abs(lE - lC), abs(lC - lA)), dirY = lE - lA;
    dir.y += dirY * w;
    lenY = clamp(abs(dirY) / max(lenY, 1e-5), 0.0, 1.0);
    len += lenY * lenY * w;
}

float L(vec3 c) { return c.b * 0.5 + (c.r * 0.5 + c.g); }

void main() {
    vec2 pp = texCoord * vec2(textureSize(InSampler, 0)) - 0.5;
    vec2 fp = floor(pp); pp -= fp; ivec2 q = ivec2(fp);
    vec3 b = at(q + ivec2(0, -1)),
        c = at(q + ivec2(1, -1)),
        e = at(q + ivec2(-1, 0)),
        f = at(q),
        g = at(q + ivec2(1, 0)),
        h = at(q + ivec2(2, 0)),
        i = at(q + ivec2(-1, 1)),
        j = at(q + ivec2(0, 1)),
        k = at(q + ivec2(1, 1)),
        l = at(q + ivec2(2, 1)),
        n = at(q + ivec2(0, 2)),
        o = at(q + ivec2(1, 2));
    float bL=L(b),cL=L(c),eL=L(e),fL=L(f),gL=L(g),hL=L(h),iL=L(i),jL=L(j),kL=L(k),lL=L(l),nL=L(n),oL=L(o);
    vec2 dir = vec2(0); float len = 0.0;
    edge(dir,len,(1.0-pp.x)*(1.0-pp.y),bL,eL,fL,gL,jL);
    edge(dir,len,pp.x*(1.0-pp.y),cL,fL,gL,hL,kL);
    edge(dir,len,(1.0-pp.x)*pp.y,fL,iL,jL,kL,nL);
    edge(dir,len,pp.x*pp.y,gL,jL,kL,lL,oL);
    float r = dot(dir,dir); bool z = r < 1.0/32768.0;
    r = z ? 1.0 : inversesqrt(r); dir.x = z ? 1.0 : dir.x; dir *= r;
    len *= 0.5; len *= len;
    float st = dot(dir,dir) / max(abs(dir.x),abs(dir.y));
    vec2 len2 = vec2(1.0 + (st - 1.0) * len, 1.0 - 0.5 * len);
    float lob = 0.5 + ((1.0/4.0-0.04)-0.5) * len, clp = 1.0/lob;
    vec3 mn = min(min(f,g),min(j,k)), mx = max(max(f,g),max(j,k));
    vec3 aC = vec3(0); float aW = 0.0;
#define T(x,y,t) tap(aC,aW,vec2(x,y)-pp,dir,len2,lob,clp,t)
    T(0,-1,b);T(1,-1,c);T(-1,1,i);T(0,1,j);T(0,0,f);T(-1,0,e);T(1,1,k);T(2,1,l);T(2,0,h);T(1,0,g);T(1,2,o);T(0,2,n);
    fragColor = vec4(clamp(aC / aW, mn, mx), 1);
}
