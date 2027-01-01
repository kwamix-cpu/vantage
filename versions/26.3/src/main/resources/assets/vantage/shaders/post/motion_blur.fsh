#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D HistorySampler;
uniform sampler2D DepthSampler;

layout(std140) uniform BlurConfig {
    vec4 Shape; // the share of the old picture to keep, the clear middle, whether the hand stays clear (1: only of the smear, 2: of old pictures too), the depth without a hand
    vec4 Turn;  // how far the view turns while the shutter is open (around right, up and back), how much the edges rush by
    vec4 View;  // half the view's width and height one step away, samples, the longest smear
    vec4 Echo;  // whether to take a new echo, how much of the older ones is left, the screen's width for its height
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// how solid a pixel of a clear hand is kept as: too little to see, enough to know it by in the next frame
const float HAND = 254.0 / 255.0;

bool hand(vec2 uv) { return Shape.z > 1.5 && abs(texture(DepthSampler, uv).r - Shape.w) > 0.000001; }

// 1 where the picture stays sharp: the middle of the screen
float sharp(vec2 uv) {
    if (Shape.y <= 0.0) return 0.0;
    float far = length((uv - 0.5) * vec2(Echo.z, 1.0)) * 2.0;
    return 1.0 - smoothstep(Shape.y * 0.6, Shape.y, far);
}

void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    if (hand(texCoord)) {
        fragColor = vec4(now, HAND);
        return;
    }
    vec4 old = texture(HistorySampler, texCoord);
    // where a clear hand just was there's no old picture of the world, and the hand itself mustn't stay behind
    float keep = old.a < HAND + 0.001 ? 0.0 : Shape.x * (1.0 - sharp(texCoord));
    vec3 color = mix(now, old.rgb, keep);
    // colours are stored in 255 steps, and a small difference rounds back to what it was: always go at least half a step
    // toward the new picture, or old ones would never quite leave
    vec3 left = now - color;
    color += sign(left) * min(abs(left), vec3(0.51 / 255.0));
    fragColor = vec4(color, 1.0);
}
