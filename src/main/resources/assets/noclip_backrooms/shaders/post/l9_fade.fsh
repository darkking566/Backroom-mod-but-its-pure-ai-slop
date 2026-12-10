#version 330

// Level 9's fog drains the colour out of things (docs/5-樓層/016-Level9-黑暗郊區.md 二.2). Greyer the deeper you are
// (Saturation per zone, l9_fade_*.json); what is brightly lit, under a sodium lamp, keeps more of its warm colour.

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform FadeConfig {
    float Saturation;
};

out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float l = dot(c, vec3(0.299, 0.587, 0.114));
    float keep = mix(Saturation, 1.0, smoothstep(0.30, 0.75, l));
    fragColor = vec4(mix(vec3(l), c, keep), 1.0);
}
