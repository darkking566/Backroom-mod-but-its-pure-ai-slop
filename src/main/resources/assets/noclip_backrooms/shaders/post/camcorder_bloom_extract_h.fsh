#version 330

// Pass 1 of separable lamp bloom: extract highlights above 0.66 (normalized to 0..1 for 8-bit precision)
// and apply a continuous 13-tap horizontal Gaussian blur (sigma = 3.0 px).

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

out vec4 fragColor;

vec3 extract(vec2 uv) {
    vec3 s = texture(InSampler, clamp(uv, vec2(0.001), vec2(0.999))).rgb;
    return clamp((s - vec3(0.66)) / 0.34, 0.0, 1.0);
}

void main() {
    float dx = 1.0 / InSize.x;
    vec3 sum = extract(texCoord) * 0.137645;
    sum += (extract(texCoord + vec2(dx * 1.0, 0.0)) + extract(texCoord - vec2(dx * 1.0, 0.0))) * 0.130210;
    sum += (extract(texCoord + vec2(dx * 2.0, 0.0)) + extract(texCoord - vec2(dx * 2.0, 0.0))) * 0.110220;
    sum += (extract(texCoord + vec2(dx * 3.0, 0.0)) + extract(texCoord - vec2(dx * 3.0, 0.0))) * 0.083496;
    sum += (extract(texCoord + vec2(dx * 4.0, 0.0)) + extract(texCoord - vec2(dx * 4.0, 0.0))) * 0.056603;
    sum += (extract(texCoord + vec2(dx * 5.0, 0.0)) + extract(texCoord - vec2(dx * 5.0, 0.0))) * 0.034337;
    sum += (extract(texCoord + vec2(dx * 6.0, 0.0)) + extract(texCoord - vec2(dx * 6.0, 0.0))) * 0.018625;
    fragColor = vec4(sum, 1.0);
}
