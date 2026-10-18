#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform RadiationConfig {
    float Strength;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec4 source = texture(InSampler, texCoord);
    vec2 pixel = (2.0 + Strength * 6.0) / InSize;
    vec3 soft = source.rgb * 0.4;
    soft += texture(InSampler, texCoord + vec2(pixel.x, 0.0)).rgb * 0.15;
    soft += texture(InSampler, texCoord - vec2(pixel.x, 0.0)).rgb * 0.15;
    soft += texture(InSampler, texCoord + vec2(0.0, pixel.y)).rgb * 0.15;
    soft += texture(InSampler, texCoord - vec2(0.0, pixel.y)).rgb * 0.15;

    // A wide green veil builds inward from the edges, leaving a readable center.
    float edge = smoothstep(0.20, 1.0, length(texCoord * 2.0 - 1.0));
    vec3 color = mix(source.rgb, soft, Strength * (0.12 + edge * 0.55));
    color = mix(color, vec3(0.34, 0.50, 0.12), Strength * (0.05 + edge * 0.16));
    color = mix(color, vec3(0.10, 0.42, 0.025), edge * Strength * 0.72);
    fragColor = vec4(color, source.a);
}
