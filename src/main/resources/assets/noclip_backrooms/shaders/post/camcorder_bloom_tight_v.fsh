#version 330

// Pass 2 of separable lamp bloom: tight vertical Gaussian blur (sigma = 3.0 px, 9 bilinear taps).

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
    float dy = 1.0 / InSize.y;
    vec3 sum = tap(texCoord) * 0.133571;
    sum += (tap(texCoord + vec2(0.0, dy * 1.458430)) + tap(texCoord - vec2(0.0, dy * 1.458430))) * 0.233308;
    sum += (tap(texCoord + vec2(0.0, dy * 3.403985)) + tap(texCoord - vec2(0.0, dy * 3.403985))) * 0.135928;
    sum += (tap(texCoord + vec2(0.0, dy * 5.351806)) + tap(texCoord - vec2(0.0, dy * 5.351806))) * 0.051383;
    sum += (tap(texCoord + vec2(0.0, dy * 7.302941)) + tap(texCoord - vec2(0.0, dy * 7.302941))) * 0.012595;
    fragColor = vec4(sum, 1.0);
}
