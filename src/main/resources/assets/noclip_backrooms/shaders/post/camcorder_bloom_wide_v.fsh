#version 330

// Pass 4 of separable lamp bloom: wide vertical Gaussian blur completing a smooth, dot-free 2D halo.

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

out vec4 fragColor;

vec3 tap(vec2 uv) {
    return texture(InSampler, clamp(uv, vec2(0.001), vec2(0.999))).rgb;
}

void main() {
    float stepY = (2.0 * max(1.0, InSize.y / 540.0)) / InSize.y;
    vec3 sum = tap(texCoord) * 0.176263;
    sum += (tap(texCoord + vec2(0.0, stepY * 1.0)) + tap(texCoord - vec2(0.0, stepY * 1.0))) * 0.160366;
    sum += (tap(texCoord + vec2(0.0, stepY * 2.0)) + tap(texCoord - vec2(0.0, stepY * 2.0))) * 0.120772;
    sum += (tap(texCoord + vec2(0.0, stepY * 3.0)) + tap(texCoord - vec2(0.0, stepY * 3.0))) * 0.075288;
    sum += (tap(texCoord + vec2(0.0, stepY * 4.0)) + tap(texCoord - vec2(0.0, stepY * 4.0))) * 0.038849;
    sum += (tap(texCoord + vec2(0.0, stepY * 5.0)) + tap(texCoord - vec2(0.0, stepY * 5.0))) * 0.016594;
    fragColor = vec4(sum, 1.0);
}
