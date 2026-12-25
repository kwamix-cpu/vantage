#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D HistorySampler;

layout(std140) uniform BlurConfig {
    float Keep;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec3 color = mix(now, texture(HistorySampler, texCoord).rgb, Keep);
    // colours are stored in 255 steps, and a small difference rounds back to what it was: always go at least half a step
    // toward the new picture, or old ones would never quite leave
    vec3 left = now - color;
    color += sign(left) * min(abs(left), vec3(0.51 / 255.0));
    fragColor = vec4(color, 1.0);
}
