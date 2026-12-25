#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D HistorySampler;
uniform sampler2D DepthSampler;

layout(std140) uniform BlurConfig {
    vec4 Shape; // the share of the old picture to keep, the clear middle, whether the hand stays clear, the depth without a hand
    vec4 Turn;  // how far the view turns while the shutter is open (around right, up and back), how much the edges rush by
    vec4 View;  // half the view's width and height one step away, samples, the longest smear
    vec4 Echo;  // whether to take a new echo, how much of the older ones is left, the screen's width for its height
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// 1 where the picture stays sharp: your hand, and the middle of the screen
float sharp(vec2 uv) {
    if (Shape.z > 0.5 && abs(texture(DepthSampler, uv).r - Shape.w) > 0.000001) return 1.0;
    if (Shape.y <= 0.0) return 0.0;
    float far = length((uv - 0.5) * vec2(Echo.z, 1.0)) * 2.0;
    return 1.0 - smoothstep(Shape.y * 0.6, Shape.y, far);
}

void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec3 color = mix(now, texture(HistorySampler, texCoord).rgb, Shape.x * (1.0 - sharp(texCoord)));
    // colours are stored in 255 steps, and a small difference rounds back to what it was: always go at least half a step
    // toward the new picture, or old ones would never quite leave
    vec3 left = now - color;
    color += sign(left) * min(abs(left), vec3(0.51 / 255.0));
    fragColor = vec4(color, 1.0);
}
