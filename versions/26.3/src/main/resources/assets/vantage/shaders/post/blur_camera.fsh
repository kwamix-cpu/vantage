#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform BlurConfig {
    vec4 Shape; // the share of the old picture to keep, the clear middle, whether the hand stays clear (1: only of the smear, 2: of old pictures too), the depth without a hand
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
    vec4 now = vec4(texture(InSampler, texCoord).rgb, 1.0);
    float blur = 1.0 - sharp(texCoord);
    // which way, and how far, what's at this pixel moved while the shutter was open
    vec3 ray = vec3((texCoord * 2.0 - 1.0) * View.xy, -1.0);
    vec3 moved = cross(Turn.xyz, ray);
    vec2 way = (moved.xy + ray.xy * moved.z) / View.xy * 0.5 + (texCoord - 0.5) * Turn.w;
    float size = length(way);
    if (size > View.w) way *= View.w / size;
    way *= blur;
    vec2 pixels = way * vec2(textureSize(InSampler, 0));
    if (dot(pixels, pixels) < 0.25) {
        fragColor = now;
        return;
    }
    // each pixel starts a little further along than the one next to it, so a long smear doesn't fall apart into copies
    float start = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    int count = int(View.z);
    vec4 sum = now * 0.001;
    for (int i = 0; i < count; i++) {
        vec2 at = clamp(texCoord + way * ((float(i) + start) / float(count) - 0.5), 0.0, 1.0);
        if (Shape.z > 0.5 && abs(texture(DepthSampler, at).r - Shape.w) > 0.000001) continue; // the hand doesn't smear into the world
        sum += vec4(texture(InSampler, at).rgb, 1.0);
    }
    fragColor = vec4(sum.rgb / sum.a, 1.0);
}
