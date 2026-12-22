#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

// how far the view goes across and up, how strong it is, and how much it has to be made larger to fill the screen
layout(std140) uniform Wide {
    vec4 View;
};

layout(location = 0) out vec4 fragColor;

// a curve through four pixels each way instead of a line through two, so the part that's made larger stays sharp
vec3 smoothly(vec2 uv) {
    vec2 at = uv * InSize, mid = floor(at - 0.5) + 0.5, f = at - mid;
    vec2 a = f * (-0.5 + f * (1.0 - 0.5 * f)), b = 1.0 + f * f * (-2.5 + 1.5 * f), c = f * (0.5 + f * (2.0 - 1.5 * f)), d = f * f * (-0.5 + 0.5 * f);
    vec2 bc = b + c, p0 = (mid - 1.0) / InSize, p1 = (mid + c / bc) / InSize, p2 = (mid + 2.0) / InSize;
    // the four corners hardly count
    vec4 sum = vec4(texture(InSampler, vec2(p1.x, p0.y)).rgb, 1.0) * (bc.x * a.y)
            + vec4(texture(InSampler, vec2(p0.x, p1.y)).rgb, 1.0) * (a.x * bc.y)
            + vec4(texture(InSampler, p1).rgb, 1.0) * (bc.x * bc.y)
            + vec4(texture(InSampler, vec2(p2.x, p1.y)).rgb, 1.0) * (d.x * bc.y)
            + vec4(texture(InSampler, vec2(p1.x, p2.y)).rgb, 1.0) * (bc.x * d.y);
    return clamp(sum.rgb / sum.w, 0.0, 1.0);
}

void main() {
    // a panini projection, backwards: from the place on the screen to the place in the flat picture
    vec2 to = (texCoord * 2.0 - 1.0) * View.xy * View.w;
    float d = View.z, k = to.x * to.x / ((d + 1.0) * (d + 1.0));
    float across = (sqrt(k * k * d * d - (k + 1.0) * (k * d * d - 1.0)) - k * d) / (k + 1.0);
    float s = (d + 1.0) / (d + across);
    vec2 from = vec2(to.x / (s * across), to.y / (s * across));
    fragColor = vec4(smoothly(from / View.xy * 0.5 + 0.5), 1.0);
}
