#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D HistorySampler;

layout(std140) uniform BlurConfig {
    vec4 Shape; // the share of the old picture to keep, the clear middle, whether the hand stays clear (1: only of the smear, 2: of old pictures too), the depth without a hand
    vec4 Turn;  // how far the view turns while the shutter is open (around right, up and back), how much the edges rush by
    vec4 View;  // half the view's width and height one step away, samples, the longest smear
    vec4 Echo;  // whether to take a new echo, how much of the older ones is left, the screen's width for its height
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// the echoes after this frame: the same ones, or with this picture as the newest
void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec3 old = texture(HistorySampler, texCoord).rgb;
    if (Echo.x < 0.5) {
        fragColor = vec4(old, 1.0);
        return;
    }
    vec3 color = mix(now, old, Echo.y);
    // colours are stored in 255 steps, and a small difference rounds back to what it was: always go at least half a step
    // toward the new picture, or old ones would never quite leave
    vec3 left = now - color;
    color += sign(left) * min(abs(left), vec3(0.51 / 255.0));
    fragColor = vec4(color, 1.0);
}
