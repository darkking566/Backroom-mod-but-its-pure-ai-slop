#version 330

// The camcorder's night vision (core.field.TapeViewfinder): an image intensifier's green, the dark pulled up hard,
// what is already bright blooming flat, the edges falling off. Without shaders the lightmap is lifted too, so the
// gain is lower there (camcorder_night.json) than with them (camcorder_night_shaders.json).

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform NightConfig {
    float Gain;
};

out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    // A little of the neighbours: the tube is soft.
    vec2 texel = 1.0 / InSize;
    c = 0.6 * c + 0.1 * (texture(InSampler, texCoord + vec2(texel.x, 0.0)).rgb + texture(InSampler, texCoord - vec2(texel.x, 0.0)).rgb
            + texture(InSampler, texCoord + vec2(0.0, texel.y)).rgb + texture(InSampler, texCoord - vec2(0.0, texel.y)).rgb);
    float l = dot(c, vec3(0.3, 0.59, 0.11));
    l = 1.0 - exp(-l * Gain);
    vec2 off = (texCoord - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    l *= mix(0.25, 1.0, smoothstep(0.95, 0.3, length(off)));
    vec3 green = l * vec3(0.52, 1.0, 0.46) + vec3(0.015, 0.045, 0.02);
    fragColor = vec4(min(green, vec3(1.0)), 1.0);
}
