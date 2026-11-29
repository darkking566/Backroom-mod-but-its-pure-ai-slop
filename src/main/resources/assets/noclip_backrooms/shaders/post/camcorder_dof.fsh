#version 330

// Depth of field for the camcorder: autofocus on the middle of the view, one gathering pass.

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

in vec2 texCoord;

out vec4 fragColor;

// The game's depth runs backwards (near = 1, far = 0): d is close to NEAR / distance, so a difference in d is a
// difference in dioptres, which is what a lens blurs by.
const float NEAR = 0.05;
// Blur radius per dioptre out of focus, and the most of it, in pixels of a 1080-line picture.
const float APERTURE = 50.0;
const float MAX_RADIUS = 13.0;
const float GOLDEN_ANGLE = 2.39996323;

float blurAt(float depth, float focus, float scale) {
    return clamp(abs(depth - focus) / NEAR * APERTURE, 0.0, MAX_RADIUS) * scale;
}

void main() {
    vec2 texel = 1.0 / InSize;
    float scale = InSize.y / 1080.0;

    // The nearest of five points in the middle of the view, so a thin thing in front is not missed.
    float focus = 0.0;
    vec2 spots[5] = vec2[](vec2(0.0), vec2(-0.015, 0.0), vec2(0.015, 0.0), vec2(0.0, -0.025), vec2(0.0, 0.025));
    for (int i = 0; i < 5; i++) {
        focus = max(focus, texture(DepthSampler, vec2(0.5) + spots[i]).r);
    }

    float depth = texture(DepthSampler, texCoord).r;
    float mine = blurAt(depth, focus, scale);
    vec3 color = texture(InSampler, texCoord).rgb;
    float count = 1.0;

    // A spiral over the widest blur: each sample counts if its own blur reaches this far.
    float step = max(0.7 * scale, 0.35);
    float radius = step;
    for (float angle = 0.0; radius < MAX_RADIUS * scale; angle += GOLDEN_ANGLE) {
        vec2 at = texCoord + vec2(cos(angle), sin(angle)) * texel * radius;
        float d = texture(DepthSampler, at).r;
        float theirs = blurAt(d, focus, scale);
        // What is behind may not smear over what is in front more than the front is itself blurred.
        if (d < depth) theirs = min(theirs, mine * 2.0);
        float reach = smoothstep(radius - 0.5, radius + 0.5, theirs);
        color += mix(color / count, texture(InSampler, at).rgb, reach);
        count += 1.0;
        radius += step * step / radius * 3.0;
    }

    fragColor = vec4(color / count, 1.0);
}
