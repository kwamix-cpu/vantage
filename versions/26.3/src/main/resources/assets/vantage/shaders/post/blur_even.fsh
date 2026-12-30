#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D FillingSampler;
uniform sampler2D FirstSampler;
uniform sampler2D SecondSampler;
uniform sampler2D ThirdSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform BlurConfig {
    vec4 Shape;   // how many frames the picture being filled already has, the clear middle, whether the hand stays clear (2), the depth without a hand
    vec4 Weights; // how many frames the picture being filled (without this one) and the three full ones count for
    vec4 View;    // not used here
    vec4 Echo;    // the screen's width for its height is the third
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

bool hand(vec2 uv) { return Shape.z > 1.5 && abs(texture(DepthSampler, uv).r - Shape.w) > 0.000001; }

vec4 part(sampler2D from, float frames) {
    if (frames <= 0.0) return vec4(0.0);
    vec4 c = texture(from, texCoord);
    // how solid it is only counts with a clear hand: otherwise it can be a plain copy of the screen
    return vec4(c.rgb * c.rgb, 1.0) * (Shape.z > 1.5 ? c.a : 1.0) * frames;
}

// The average of this frame and the last few, as light, from the pictures they were gathered in.
void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    float blur = 1.0;
    if (Shape.y > 0.0) blur = smoothstep(Shape.y * 0.6, Shape.y, length((texCoord - 0.5) * vec2(Echo.z, 1.0)) * 2.0);
    if (blur <= 0.0 || hand(texCoord)) {
        fragColor = vec4(now, 1.0);
        return;
    }
    vec4 sum = vec4(now * now, 1.0);
    vec4 old = part(FillingSampler, Weights.x) + part(FirstSampler, Weights.y) + part(SecondSampler, Weights.z) + part(ThirdSampler, Weights.w);
    sum += old * blur;
    fragColor = vec4(sqrt(sum.rgb / sum.a), 1.0);
}
