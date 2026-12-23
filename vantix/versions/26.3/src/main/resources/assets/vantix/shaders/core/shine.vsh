#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in ivec2 UV2;
layout(location = 3) in vec4 Color;

layout(location = 0) out vec2 shinePlace;
layout(location = 1) out vec2 pictureSpot;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    shinePlace = UV0;
    // counted in pixels of the texture with all item pictures
    pictureSpot = vec2(UV2);
}
