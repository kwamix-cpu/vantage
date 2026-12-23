#version 330

#moj_import <minecraft:globals.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec2 shinePlace;
in vec2 pictureSpot;

out vec4 fragColor;

void main() {
    // only where there is something of the item
    if (texelFetch(Sampler0, ivec2(pictureSpot), 0).a < 0.1) discard;
    vec4 shine = texture(Sampler1, shinePlace);
    if (shine.a < 0.1) discard;
    fragColor = vec4(shine.rgb * GlintAlpha, shine.a);
}
