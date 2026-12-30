#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D HistorySampler;
uniform sampler2D DepthSampler;

layout(std140) uniform BlurConfig {
    vec4 Shape; // the share of the old picture to keep, the clear middle, whether the hand stays clear (1: only of the smear, 2: of old pictures too), the depth without a hand
    vec4 Turn;  // how far the view turns while the shutter is open (around right, up and back), how much the edges rush by
    vec4 View;  // half the view's width and height one step away, samples, the longest smear
    vec4 Echo;  // whether to take a new echo, how much of the older ones is left, the screen's width for its height, where the smear starts this frame
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// how solid a pixel of a clear hand is kept as: too little to see, enough to know it by in the next frame
const float HAND = 254.0 / 255.0;

bool hand(vec2 uv) { return Shape.z > 0.5 && abs(texture(DepthSampler, uv).r - Shape.w) > 0.000001; }

// Frame blending in one go: the frames that would have been drawn since the last one come from a short smear of this one, and
// all the ones before from a single stored picture. Colours are mixed as light (squared), the way a camera does it.
void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    bool held = hand(texCoord);
    if (held && Shape.z > 1.5) {
        fragColor = vec4(now, HAND);
        return;
    }
    float blur = 1.0;
    if (Shape.y > 0.0) blur = smoothstep(Shape.y * 0.6, Shape.y, length((texCoord - 0.5) * vec2(Echo.z, 1.0)) * 2.0);
    vec3 light = now * now;
    if (!held) {
        vec3 ray = vec3((texCoord * 2.0 - 1.0) * View.xy, -1.0);
        vec3 moved = cross(Turn.xyz, ray);
        vec2 way = (moved.xy + ray.xy * moved.z) / View.xy * 0.5 * blur;
        float size = length(way);
        if (size > View.w) way *= View.w / size;
        float pixels = length(way * vec2(textureSize(InSampler, 0)));
        if (pixels > 4.0) { // frames closer together than that already run into each other
            // two and the pixel itself are enough: they start somewhere else each frame, and the frames are blended anyway
            int count = int(View.z);
            float start = fract(Echo.w + 52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
            vec4 sum = vec4(light, 1.0);
            for (int i = 0; i < count; i++) {
                vec2 at = clamp(texCoord + way * ((float(i) + start) / float(count) - 0.5), 0.0, 1.0);
                if (hand(at)) continue; // the hand doesn't smear into the world
                vec3 c = texture(InSampler, at).rgb;
                sum += vec4(c * c, 1.0);
            }
            light = sum.rgb / sum.a;
        }
    }
    vec4 old = texture(HistorySampler, texCoord);
    // where a clear hand just was there's no old picture of the world, and the hand itself mustn't stay behind
    float keep = old.a < HAND + 0.001 ? 0.0 : Shape.x * blur;
    vec3 target = sqrt(light);
    vec3 color = sqrt(mix(light, old.rgb * old.rgb, keep));
    // colours are stored in 255 steps, and a small difference rounds back to what it was: always go at least half a step
    // toward the new picture, or old ones would never quite leave
    vec3 left = target - color;
    color += sign(left) * min(abs(left), vec3(0.51 / 255.0));
    fragColor = vec4(color, 1.0);
}
