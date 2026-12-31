#version 150

// Time stands still: the world loses its colours, and only what is golden keeps them.
uniform sampler2D DiffuseSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 c = texture(DiffuseSampler, texCoord).rgb;
    float grey = dot(c, vec3(0.30, 0.59, 0.11));
    float gold = smoothstep(0.10, 0.34, c.r - c.b) * smoothstep(0.50, 0.85, c.r) * smoothstep(-0.02, 0.12, c.g - c.b);
    grey = smoothstep(0.03, 0.92, grey);
    vec2 q = texCoord - 0.5;
    fragColor = vec4(mix(vec3(grey), c, gold) * (1.0 - dot(q, q) * 0.7), 1.0);
}
