#version 330

// Pass 3 of separable lamp bloom: wide horizontal Gaussian blur on the pre-smoothed bloom buffer.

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
    float stepX = (2.0 * max(1.0, InSize.y / 540.0)) / InSize.x;
    vec3 sum = tap(texCoord) * 0.176263;
    sum += (tap(texCoord + vec2(stepX * 1.0, 0.0)) + tap(texCoord - vec2(stepX * 1.0, 0.0))) * 0.160366;
    sum += (tap(texCoord + vec2(stepX * 2.0, 0.0)) + tap(texCoord - vec2(stepX * 2.0, 0.0))) * 0.120772;
    sum += (tap(texCoord + vec2(stepX * 3.0, 0.0)) + tap(texCoord - vec2(stepX * 3.0, 0.0))) * 0.075288;
    sum += (tap(texCoord + vec2(stepX * 4.0, 0.0)) + tap(texCoord - vec2(stepX * 4.0, 0.0))) * 0.038849;
    sum += (tap(texCoord + vec2(stepX * 5.0, 0.0)) + tap(texCoord - vec2(stepX * 5.0, 0.0))) * 0.016594;
    fragColor = vec4(sum, 1.0);
}
