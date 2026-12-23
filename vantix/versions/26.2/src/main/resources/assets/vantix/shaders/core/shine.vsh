#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;
in ivec2 UV2;
in vec4 Color;

out vec2 shinePlace;
out vec2 pictureSpot;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    shinePlace = UV0;
    // counted in pixels of the texture with all item pictures
    pictureSpot = vec2(UV2);
}
