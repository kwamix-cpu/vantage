#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D FillingSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform BlurConfig {
    vec4 Shape;   // how many frames the picture being filled already has, the clear middle, whether the hand stays clear (2), the depth without a hand
    vec4 Weights; // how many frames the picture being filled and the three full ones count for
    vec4 View;    // not used here
    vec4 Echo;    // the screen's width for its height is the third
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

bool hand(vec2 uv) { return Shape.z > 1.5 && abs(texture(DepthSampler, uv).r - Shape.w) > 0.000001; }

// Adds this frame to the average being filled. How solid a pixel is says in what share of the frames there was world in it:
// a clear hand hides the world, and mustn't be blended into it.
void main() {
    float before = Shape.x;
    vec4 old = before > 0.0 ? texture(FillingSampler, texCoord) : vec4(0.0);
    float seen = old.a * before;
    if (hand(texCoord)) {
        fragColor = vec4(old.rgb, seen / (before + 1.0));
        return;
    }
    vec3 now = texture(InSampler, texCoord).rgb;
    fragColor = vec4(sqrt((old.rgb * old.rgb * seen + now * now) / (seen + 1.0)), (seen + 1.0) / (before + 1.0));
}
