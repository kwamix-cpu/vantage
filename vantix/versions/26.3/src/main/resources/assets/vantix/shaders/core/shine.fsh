#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(location = 0) in vec2 shinePlace;
layout(location = 1) in vec2 pictureSpot;

layout(location = 0) out vec4 fragColor;

void main() {
    // only where there is something of the item
    if (texelFetch(Sampler0, ivec2(pictureSpot), 0).a < 0.1) discard;
    vec4 shine = texture(Sampler1, shinePlace);
    if (shine.a < 0.1) discard;
    fragColor = vec4(shine.rgb * GlintAlpha, shine.a);
}
