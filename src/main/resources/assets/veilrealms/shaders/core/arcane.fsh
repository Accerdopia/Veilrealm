#version 150

// All the light of the mod. Nothing here is a picture: every shape is computed for every pixel, so it stays sharp from close by.
// client/Arcane.java packs style, variant, seed and progress into "what". The result is premultiplied: light adds up, coverage hides.

uniform vec4 ColorModulator;
uniform float GameTime;

in vec2 uv;
in vec4 tint;
flat in ivec2 what;

out vec4 fragColor;

const float PI = 3.14159265;
const float TAU = 6.28318531;

float T;
float seed;
float px;

mat2 rot(float a) {
    float c = cos(a), s = sin(a);
    return mat2(c, -s, s, c);
}

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float hash3(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float noise3(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash3(i), hash3(i + vec3(1.0, 0.0, 0.0)), f.x), mix(hash3(i + vec3(0.0, 1.0, 0.0)), hash3(i + vec3(1.0, 1.0, 0.0)), f.x), f.y),
               mix(mix(hash3(i + vec3(0.0, 0.0, 1.0)), hash3(i + vec3(1.0, 0.0, 1.0)), f.x), mix(hash3(i + vec3(0.0, 1.0, 1.0)), hash3(i + vec3(1.0, 1.0, 1.0)), f.x), f.y), f.z);
}

float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p = mat2(1.6, 1.2, -1.2, 1.6) * p + 7.3;
        a *= 0.5;
    }
    return v;
}

float fbm3(vec3 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise3(p);
        p = p * 2.03 + 5.1;
        a *= 0.5;
    }
    return v;
}

vec3 rainbow(float t) {
    return 0.58 + 0.42 * cos(TAU * (t + vec3(0.0, 0.33, 0.67)));
}

// a sharp line with a halo around it
float stroke(float d, float w) {
    d = abs(d);
    float thin = min(1.0, 2.2 * w / max(px, 0.0001));
    return (1.0 - smoothstep(max(0.0, w - px), w + px, d)) * max(thin, 0.35) + 0.30 * exp(-d * 34.0);
}

float segment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a, ba = b - a;
    return length(pa - ba * clamp(dot(pa, ba) / max(dot(ba, ba), 0.0001), 0.0, 1.0));
}

float stars(vec2 p, float scale) {
    p *= scale;
    vec2 i = floor(p), f = fract(p) - 0.5;
    float h = hash(i + seed);
    vec2 off = (vec2(hash(i + 11.7), hash(i + 27.1)) - 0.5) * 0.7;
    float d = length(f - off), big = hash(i + 3.3);
    return step(0.62, h) * (exp(-d * d * mix(420.0, 90.0, big * big))) * (0.55 + 0.45 * sin(T * (2.0 + 3.0 * big) + h * 60.0));
}

// distance to the edges of hexagons
float hexes(vec2 p) {
    vec2 r = vec2(1.0, 1.7320508), h = r * 0.5, a = mod(p, r) - h, b = mod(p - h, r) - h;
    vec2 g = abs(dot(a, a) < dot(b, b) ? a : b);
    return 0.5 - max(dot(g, vec2(0.5, 0.8660254)), g.x);
}

// ---------------------------------------------------------------- magic circles, made of square pixels like a block
// Nothing turns smoothly here: a shape is laid on a grid that stands still, a few times a second. Lengths are in pixels of that grid.
const int GLYPHS[12] = int[12](16032074, 30045247, 18414596, 18387505, 31533327, 33215620, 7394997, 4223111, 15783470, 32006049, 4539716, 21658789);
const int BAYER[16] = int[16](0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5);
float lev; // how bright this pixel is, 0 to 1
float hal; // how near the next line is
float S;   // time in steps

float bayer(ivec2 c) {
    return (float(BAYER[(c.y & 3) * 4 + (c.x & 3)]) + 0.5) / 16.0;
}

void put(float d, float w, float l) {
    if (d <= w) lev = max(lev, l);
    else hal = max(hal, l * (1.0 - (d - w) / 3.0));
}

void ring(float r, float R, float l) {
    put(abs(r - R), 0.55, l);
}

void starLines(vec2 q, int n, float k, float R, float spin, float l) {
    float c = R * cos(PI * k / float(n)), hal1 = R * sin(PI * k / float(n));
    for (int i = 0; i < 12; i++) {
        if (i >= n) break;
        float t = TAU * float(i) / float(n) + spin;
        vec2 dir = vec2(cos(t), sin(t));
        put(length(vec2(dot(q, dir) - c, max(0.0, abs(dot(q, vec2(-dir.y, dir.x))) - hal1))), 0.6, l);
    }
}

// where the nearest of n places on a ring is; z is its number
ivec3 place(ivec2 c, float a, float R, float n, float spin) {
    float s = TAU / n, i = floor((a + spin) / s + 0.5), t = i * s - spin;
    return ivec3(c - ivec2(floor(R * vec2(cos(t), sin(t)) + 0.5)), int(mod(i + 0.5, n)));
}

// letters that stay upright; one after the other lights up
void letters(ivec2 c, float a, float R, float spin, float l) {
    float n = floor(TAU * R / 8.0);
    ivec3 at = place(c, a, R, n, spin);
    ivec2 g = at.xy + 2;
    if (g.x < 0 || g.y < 0 || g.x > 4 || g.y > 4) return;
    float h = hash(vec2(float(at.z), seed + 3.0));
    if (h > 0.5) g.x = 4 - g.x;
    int m = GLYPHS[int(fract(h * 7.0) * 11.99)];
    if (((m >> (g.y * 5 + g.x)) & 1) == 1) lev = max(lev, int(mod(S * 5.0, n)) == at.z ? 0.86 : l);
}

// cut stones: a light edge, a dark body, a spark
void gems(ivec2 c, float a, float R, float n, float spin, int size) {
    ivec2 g = abs(place(c, a, R, n, spin).xy);
    int m = g.x + g.y;
    if (m <= size) lev = m == size ? 0.7 : m == 0 ? 1.0 : 0.3;
    else if (m == size + 1) lev = min(lev, 0.0);
}

// full spikes that stand on a ring, or hang from it
void spikes(float r, float a, float R, float len, float n, float spin, float l) {
    float up = (1.0 - abs(fract((a + spin) * n / TAU) - 0.5) * 2.0) * abs(len), e = (r - R) * sign(len);
    if (e >= 0.0 && e < up) lev = max(lev, up - e < 1.5 ? l : l * 0.5);
}

// a star with four rays
void spark4(vec2 q, float R) {
    vec2 g = abs(q);
    if (g.x + g.y <= R && min(g.x, g.y) <= 1.0 + (R - g.x - g.y) * 0.22) lev = g.x + g.y < R * 0.45 ? 1.0 : 0.75;
}

float snowflake(vec2 p) {
    float r = length(p), s = TAU / 6.0, a = (fract(atan(p.y, p.x) / s + 0.5) - 0.5) * s;
    vec2 q = r * vec2(cos(a), abs(sin(a)));
    float d = segment(q, vec2(0.0), vec2(0.88, 0.0));
    for (int i = 0; i < 4; i++) {
        float x = 0.24 + float(i) * 0.17, l = 0.26 - abs(float(i) - 1.2) * 0.06;
        d = min(d, segment(q, vec2(x, 0.0), vec2(x + l * 0.5, l * 0.866)));
        d = min(d, segment(q, vec2(x + l * 0.24, l * 0.42), vec2(x + l * 0.55, l * 0.42)));
    }
    return d;
}

float smallest(int design) {
    return design == 0 ? 20.0 : design == 1 ? 28.0 : design == 2 ? 34.0 : design == 3 ? 42.0 : design == 4 ? 50.0 : design == 5 ? 60.0 : design == 6 ? 28.0 : 32.0;
}

void sigil(int design, ivec2 c, float N) {
    vec2 q = vec2(c) + 0.5;
    float r = length(q), a = atan(q.y, q.x), E = N - 1.0;
    if (design == 0) { // Novice: a ring with four stones
        ring(r, E - 1.0, 0.7);
        ring(r, E - 5.0, 0.35);
        gems(c, a, E - 3.0, 4.0, S * 0.35, 2);
        starLines(q, 4, 1.0, N * 0.55, -S * 0.3, 0.5);
        ring(r, N * 0.30, 0.4);
        spark4(q, max(4.0, N * 0.16));
    } else if (design == 1) { // Apprentice: two triangles
        ring(r, E, 0.7);
        ring(r, E - 2.0, 0.35);
        starLines(q, 6, 2.0, E - 3.0, S * 0.25, 0.6);
        gems(c, a, E - 3.0, 6.0, S * 0.25 + PI / 6.0, 2);
        ring(r, N * 0.30, 0.45);
        spark4(q, max(6.0, N * 0.22));
    } else if (design == 2) { // Expert: the first words
        ring(r, E, 0.7);
        letters(c, a, E - 5.0, S * 0.16, 0.6);
        ring(r, E - 10.0, 0.5);
        starLines(q, 5, 2.0, E - 11.0, -S * 0.22, 0.65);
        gems(c, a, E - 10.0, 5.0, -S * 0.22 + PI / 5.0, 2);
        ring(r, N * 0.20, 0.45);
        spark4(q, max(5.0, N * 0.16));
    } else if (design == 3) { // Master: a compass
        ring(r, E, 0.7);
        ring(r, E - 2.0, 0.35);
        letters(c, a, E - 7.0, -S * 0.14, 0.6);
        ring(r, E - 12.0, 0.7);
        starLines(q, 4, 1.0, E - 13.0, S * 0.18, 0.6);
        starLines(q, 4, 1.0, E - 13.0, S * 0.18 + PI / 4.0, 0.4);
        gems(c, a, E - 12.0, 8.0, -S * 0.18, 3);
        ring(r, N * 0.27, 0.5);
        spikes(r, a, N * 0.27, 5.0, 8.0, S * 0.4, 0.7);
        spark4(q, N * 0.2);
    } else if (design == 4) { // Grandmaster: the sun
        spikes(r, a, E - 7.0, 7.0, 24.0, S * 0.08, 0.7);
        ring(r, E - 8.0, 0.9);
        letters(c, a, E - 14.0, S * 0.14, 0.65);
        ring(r, E - 19.0, 0.6);
        starLines(q, 12, 5.0, E - 20.0, -S * 0.12, 0.4);
        gems(c, a, E - 19.0, 6.0, S * 0.2, 3);
        if (r < N * 0.30) lev = 0.0;
        ring(r, N * 0.30, 0.8);
        spikes(r, a, N * 0.30 - 1.0, -4.0, 12.0, -S * 0.3, 0.5);
        spark4(q, N * 0.22);
    } else if (design == 5) { // Sorcerer Supreme: wheels within wheels
        spikes(r, a, E - 4.0, 4.0, 36.0, -S * 0.1, 0.7);
        ring(r, E - 5.0, 0.9);
        letters(c, a, E - 10.0, S * 0.12, 0.7);
        ring(r, E - 15.0, 0.6);
        starLines(q, 8, 3.0, E - 16.0, -S * 0.14, 0.5);
        gems(c, a, E - 15.0, 8.0, -S * 0.14 + PI / 8.0, 4);
        if (r < E - 30.0) lev = 0.0;
        ring(r, E - 30.0, 0.8);
        letters(c, a, E - 35.0, -S * 0.25, 0.6);
        ring(r, E - 40.0, 0.6);
        gems(c, a, E - 30.0, 4.0, S * 0.3, 3);
        spark4(q, E - 42.0);
    } else if (design == 6) { // danger: teeth that point inwards
        put(abs(r - E + 0.5), 1.1, 0.8);
        spikes(r, a, E - 1.0, -5.0, 20.0, S * 0.08, 0.75);
        if (N > 36.0) letters(c, a, E - 11.0, -S * 0.2, 0.6);
        float R = N > 36.0 ? E - 16.0 : E - 8.0;
        ring(r, R, 0.45);
        starLines(q, 3, 1.0, R, S * 0.35, 0.7);
        starLines(q, 3, 1.0, R, PI - S * 0.35, 0.45);
        spark4(q, max(4.0, N * 0.15));
    } else if (design == 7) { // frost
        ring(r, E, 0.6);
        spikes(r, a, E - 1.0, -3.0, 24.0, 0.0, 0.5);
        put(snowflake(q / (N - 4.0)) * (N - 4.0), 0.75, 0.8);
        gems(c, a, N * 0.72, 6.0, PI / 6.0, 2);
    } else { // a curse: a pentagram that burns
        float lick = floor(noise(vec2(a * 5.0 + 20.0, S * 2.5)) * 3.0);
        ring(r, E - lick, 0.75);
        ring(r, E - 3.0, 0.45);
        letters(c, a, E - 7.0, S * 0.2, 0.55);
        ring(r, E - 11.0, 0.6);
        starLines(q, 5, 2.0, E - 11.0, -S * 0.18 + PI / 2.0, 0.75);
        gems(c, a, E - 11.0, 5.0, -S * 0.18 + PI / 2.0 + PI / 5.0, 2);
    }
}

// one pixel of a circle. shade: only the dark side of the lines, laid below them so that they stand out of the ground
vec4 circle(int design, vec2 p, float N, float part, bool shade, bool prism) {
    ivec2 c = ivec2(floor(p * N));
    vec2 q = vec2(c) + 0.5;
    float r = length(q), a = atan(q.y, q.x), dots = bayer(c);
    if (r > N) return vec4(0.0);
    vec3 base = tint.rgb;
    if (prism) base = mix(base, rainbow(dot(q / N, vec2(0.16, 0.12)) + S * 0.10 + seed * 0.13), 0.26); // a breath of colour, no carnival
    lev = 0.0;
    hal = 0.0;
    sigil(design, c, N);
    if (shade) return lev > 0.6 ? vec4(base * 0.22, 0.70) : vec4(0.0);
    float glow = floor(hal * 3.0 + 0.5) / 3.0;
    vec4 o = vec4(base * (0.04 + 0.10 * glow), 0.14 + 0.10 * glow); // the ground gets a little darker, so that it can be read on snow as well as on grass
    if (part > 0.0) {
        float R = part * N * 0.96;
        if (r < R) o = vec4(base * 0.34, 0.42);
        if (abs(r - R) < 1.0) o = vec4(mix(base, vec3(1.0), 0.35) * 0.9, 0.9);
    }
    if (lev > 0.0) { // rim and heart are clear, all that is in between lets the ground shine through
        float l = lev + 0.12 * pow(0.5 + 0.5 * cos(a - S * 1.6), 6.0), solid = l < 0.52 ? 0.42 : l < 0.68 ? 0.60 : l < 0.85 ? 0.80 : 0.92;
        vec3 col = (l < 0.32 ? base * 0.55 : l < 0.68 ? base * 0.88 : l < 0.85 ? mix(base, vec3(1.0), 0.16) : mix(base, vec3(1.0), 0.55)) * (0.95 + 0.08 * hash(vec2(c)));
        o = vec4(col * solid + o.rgb * (1.0 - solid), solid + o.a * (1.0 - solid));
    }
    return o;
}
// ---------------------------------------------------------------- the skies of Astra
float stars3(vec3 d, float scale, float share) {
    vec3 q = d * scale, i = floor(q), f = fract(q) - 0.5;
    float h = hash3(i), big = hash3(i + 3.3);
    vec3 off = (vec3(hash3(i + 11.7), hash3(i + 27.1), hash3(i + 5.9)) - 0.5) * 0.6;
    float e = length(f - off);
    return step(1.0 - share, h) * exp(-e * e * mix(420.0, 90.0, big * big)) * (0.6 + 0.4 * sin(T * (2.0 + 3.0 * big) + h * 60.0));
}

vec3 starry(vec3 d) {
    float a = stars3(d, 16.0, 0.16), b = stars3(d + 3.1, 30.0, 0.2);
    return a * vec3(1.0, 0.93, 0.84) * 1.5 + b * vec3(0.8, 0.88, 1.0);
}

// where this direction is on a disc of the sky
vec2 onDisc(vec3 d, vec3 c, float R) {
    vec3 t = normalize(cross(vec3(0.0, 1.0, 0.0), c)), u = cross(c, t);
    return dot(d, c) < 0.0 ? vec2(9.0) : vec2(dot(d, t), dot(d, u)) / sin(R);
}

vec4 planet(vec3 d, vec3 c, float R, vec3 land, vec3 sea, float bands) {
    vec2 q = onDisc(d, c, R);
    float r = length(q);
    if (r > 2.6) return vec4(0.0);
    float in1 = 1.0 - smoothstep(0.985, 1.015, r), z = sqrt(max(0.0, 1.0 - r * r));
    vec3 n = vec3(q, z);
    vec3 m = n;
    m.xz = rot(T * 0.03) * m.xz;
    float f = fbm3(vec3(m.x * 1.6, m.y * bands, m.z * 1.6) + fbm3(m * 3.0) * 0.8), sun = clamp(dot(n, normalize(vec3(-0.62, 0.45, 0.45))) * 1.2 + 0.05, 0.02, 1.0);
    vec3 light = mix(sea, land, smoothstep(0.35, 0.65, f)) * sun * in1 + mix(land, vec3(1.0), 0.4) * pow(1.0 - z, 3.0) * in1 * (0.2 + sun) + land * exp(-max(0.0, r - 1.0) * 9.0) * (1.0 - in1) * 0.35;
    return vec4(light, in1);
}

vec3 ringed(vec3 d, vec3 c, float R, vec3 col) { // the ring of a planet; its front half hides the planet, the back half is hidden
    vec2 q = rot(0.42) * onDisc(d, c, R);
    float e = length(vec2(q.x, q.y * 4.2)), in1 = smoothstep(1.35, 1.42, e) * smoothstep(2.35, 2.25, e), hide = length(q) < 1.0 && q.y > 0.0 ? 0.0 : 1.0;
    return col * in1 * hide * (0.35 + 0.65 * noise(vec2(e * 26.0, 1.0)));
}

float greatCircle(vec3 d, vec3 n, float w) {
    return exp(-abs(dot(d, n)) / w);
}

// broken glass: distance to the edges of cells
vec2 shards(vec3 q) {
    vec3 i = floor(q), f = fract(q);
    float d1 = 9.0, d2 = 9.0, id = 0.0;
    for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
        vec3 c = vec3(float(x), float(y), float(z)), o = vec3(hash3(i + c), hash3(i + c + 41.0), hash3(i + c + 83.0));
        float e = length(c + o - f);
        if (e < d1) { d2 = d1; d1 = e; id = hash3(i + c + 7.0); } else d2 = min(d2, e);
    }
    return vec2(d2 - d1, id);
}

vec3 heaven(int scene, vec3 d) {
    float up = d.y, cloud = fbm3(d * 2.2 + vec3(0.0, 0.0, T * 0.03)), veil = fbm3(d * 4.3 + 9.0 - T * 0.02);
    if (scene == 1) { // space
        float band = exp(-abs(dot(d, normalize(vec3(0.5, 0.75, -0.3)))) * 4.5);
        vec3 c = vec3(0.008, 0.008, 0.03) + vec3(0.42, 0.16, 0.95) * pow(cloud * 1.45, 4.5) * 0.7 + vec3(0.08, 0.42, 0.95) * pow(veil * 1.45, 5.0) * 0.6 + vec3(0.9, 0.7, 1.0) * band * pow(veil * 1.4, 2.5) * 0.5 + starry(d) * (1.0 + band);
        vec3 P = normalize(vec3(-0.72, 0.36, 0.55)), Q = normalize(vec3(0.6, 0.55, 0.58));
        vec4 big = planet(d, P, 0.30, vec3(0.95, 0.66, 0.42), vec3(0.42, 0.20, 0.36), 5.5), small = planet(d, Q, 0.09, vec3(0.62, 0.85, 1.0), vec3(0.12, 0.25, 0.5), 1.6);
        c = mix(c, vec3(0.0), max(big.a, small.a)) + big.rgb + small.rgb;
        return c + ringed(d, P, 0.30, vec3(1.0, 0.82, 0.62));
    }
    if (scene == 2 || scene == 9) { // reality is torn; in the end it breaks
        bool broken = scene == 9;
        float row = floor(d.y * 11.0 + T * 0.4), slip = step(0.72, hash(vec2(row, floor(T * 1.4)))) * (hash(vec2(row, 3.0)) - 0.5);
        d.xz = rot(slip * (broken ? 0.7 : 0.35)) * d.xz;
        vec2 s = shards(d * (broken ? 2.6 : 1.9) + vec3(0.0, T * 0.03, 0.0));
        vec3 inside = d + (s.y - 0.5) * 1.4; // behind every shard is another world
        float n = fbm3(inside * 2.6 + T * 0.04), wide = broken ? 0.075 + 0.03 * sin(T * 3.0 + s.y * 40.0) : 0.03;
        vec3 hue = broken ? mix(vec3(0.55, 0.05, 0.35), vec3(0.12, 0.10, 0.75), s.y) : mix(vec3(0.50, 0.10, 0.62), vec3(0.05, 0.42, 0.55), s.y);
        vec3 c = hue * (0.10 + pow(n * 1.5, 3.0) * 0.75) + starry(inside * 0.7 + 0.2) * 0.9;
        float edge = exp(-max(0.0, s.x) / wide);
        return c * (1.0 - edge * 0.5) + mix(broken ? vec3(1.0, 0.35, 0.65) : vec3(0.85, 0.45, 1.0), vec3(1.0), pow(edge, 4.0)) * edge * (broken ? 1.5 : 0.9);
    }
    if (scene == 3) { // a chart of the sky
        float lon = atan(d.z, d.x), lat = asin(clamp(up, -1.0, 1.0)), g = 0.0;
        g += exp(-abs(fract(lon * 12.0 / TAU + T * 0.01) - 0.5) * cos(lat) * 90.0) * 0.55;
        g += exp(-abs(fract(lat * 6.0 / PI) - 0.5) * 110.0) * 0.55;
        g += greatCircle(d, normalize(vec3(0.4, 0.9, 0.1)), 0.006) + greatCircle(d, normalize(vec3(-0.3, 0.8, 0.5)), 0.004);
        return vec3(0.010, 0.022, 0.085) + vec3(0.05, 0.14, 0.45) * cloud * 0.7 + vec3(1.0, 0.82, 0.45) * g * 0.55 + starry(d) * 1.35;
    }
    if (scene == 4) { // a star that bursts
        vec3 S = normalize(vec3(0.25, 0.62, 0.40));
        float e = acos(clamp(dot(d, S), -1.0, 1.0)), fire = fbm3(d * 3.4 - S * T * 0.35 + cloud), line = pow(1.0 - abs(fbm3(d * 5.0 - S * T * 0.25) * 2.0 - 1.0), 7.0);
        float shell = exp(-abs(e - fract(T * 0.09) * 3.0) * 9.0) * (1.0 - fract(T * 0.09));
        vec3 c = vec3(0.10, 0.012, 0.012) + vec3(0.95, 0.26, 0.06) * pow(fire * 1.45, 3.6) * 0.8 + vec3(1.0, 0.62, 0.22) * line * exp(-e * 0.7) * 1.1 + vec3(1.0, 0.72, 0.4) * shell * 0.8 + starry(d) * 0.35;
        return c + vec3(1.0, 0.86, 0.60) * (exp(-max(0.0, e - 0.20 - 0.02 * sin(T * 4.0)) * 9.0) * 1.3) + vec3(1.0) * smoothstep(0.24, 0.18, e);
    }
    if (scene == 5) { // the hall above all worlds
        float rays = pow(noise(vec2(atan(d.z, d.x) * 9.0, T * 0.25)) * 0.6 + noise(vec2(atan(d.z, d.x) * 23.0 + 5.0, -T * 0.2)) * 0.5, 2.5) * smoothstep(0.0, 0.9, up);
        vec3 c = mix(vec3(0.62, 0.36, 0.14), vec3(0.05, 0.025, 0.17), smoothstep(-0.05, 0.45, up)) * (0.7 + 0.5 * cloud) + vec3(1.0, 0.80, 0.42) * rays * 0.9 + vec3(0.55, 0.30, 0.95) * pow(veil * 1.4, 4.0) * 0.6;
        for (int i = 0; i < 3; i++) {
            float w = T * (0.07 + float(i) * 0.03) + float(i) * 2.0;
            vec3 n = normalize(vec3(cos(w), 0.75 - float(i) * 0.4, sin(w)));
            c += vec3(1.0, 0.84, 0.48) * (greatCircle(d, n, 0.010) * 1.1 + greatCircle(d, n, 0.05) * 0.25);
        }
        return c + starry(d) * smoothstep(0.1, 0.5, up);
    }
    if (scene == 6) { // nothing but white
        return vec3(0.90, 0.91, 0.95) + (cloud - 0.5) * 0.10 + vec3(0.10, 0.07, 0.0) * greatCircle(d, normalize(vec3(cos(T * 0.05), 0.9, sin(T * 0.05))), 0.01);
    }
    if (scene == 7) { // what is left: a hole, and a few stars
        vec2 q = rot(0.35) * onDisc(d, normalize(vec3(0.15, 0.55, 0.65)), 0.42);
        float r = length(q), e = length(vec2(q.x, q.y * 4.0)), hole = 1.0 - smoothstep(0.42, 0.44, r), front = q.y < 0.0 ? 1.0 : 1.0 - hole;
        float ring = exp(-abs(r - 0.46) * 40.0) * 1.4, disk = smoothstep(0.55, 0.65, e) * smoothstep(1.9, 0.7, e) * (0.4 + fbm(vec2(e * 14.0, atan(q.y * 4.0, q.x) * 1.5 + T))) * front;
        return (vec3(0.004, 0.004, 0.012) + starry(d) * 0.55 + vec3(0.12, 0.05, 0.25) * pow(cloud * 1.4, 6.0)) * (1.0 - hole) + mix(vec3(0.75, 0.45, 1.0), vec3(1.0, 0.92, 0.85), 0.5) * (ring * (1.0 - hole) + disk);
    }
    if (scene == 8) { // an eclipse without end
        vec2 q = onDisc(d, normalize(vec3(0.0, 0.80, 0.60)), 0.20);
        float r = length(q), a = atan(q.y, q.x), crown = noise(vec2(cos(a), sin(a)) * 3.0 + T * 0.2) * 0.7 + noise(vec2(cos(a), sin(a)) * 9.0 - T * 0.3) * 0.5;
        float out1 = max(0.0, r - 1.0), in1 = 1.0 - smoothstep(0.98, 1.02, r);
        vec3 c = vec3(0.010, 0.004, 0.024) + vec3(0.10, 0.02, 0.22) * pow(cloud * 1.4, 4.0) + starry(d) * 0.18;
        return r > 8.0 ? c : c * (1.0 - in1) + (vec3(0.62, 0.36, 1.0) * exp(-out1 * 2.2) * (0.3 + crown) + vec3(1.0) * exp(-out1 * 18.0)) * (1.0 - in1);
    }
    if (scene == 10) { // between two dimensions
        float s = TAU / 8.0, lon = atan(d.z, d.x) + T * 0.05, k = abs(mod(lon, s) - s * 0.5);
        vec3 m = vec3(cos(k) * length(d.xz), abs(up), sin(k) * length(d.xz));
        float n = fbm3(m * 4.0 + vec3(0.0, -T * 0.12, 0.0)), l = pow(1.0 - abs(fbm3(m * 3.0 + T * 0.05) * 2.0 - 1.0), 9.0);
        return vec3(0.015, 0.02, 0.06) + mix(vec3(0.05, 0.55, 0.62), vec3(0.55, 0.12, 0.85), smoothstep(0.35, 0.65, n)) * pow(n * 1.5, 3.0) * 0.7 + vec3(0.6, 1.0, 0.95) * l * 0.8 + starry(m) * 0.7;
    }
    // 11: the first morning
    vec3 c = mix(vec3(1.0, 0.70, 0.55), vec3(0.22, 0.20, 0.52), smoothstep(-0.05, 0.75, up)) + vec3(1.0, 0.78, 0.86) * smoothstep(0.45, 0.72, cloud) * 0.32 * smoothstep(0.9, 0.0, up);
    vec4 moon = planet(d, normalize(vec3(0.62, 0.50, -0.55)), 0.24, vec3(0.86, 0.93, 1.0), vec3(0.45, 0.62, 0.82), 2.2);
    return mix(c, vec3(0.0), moon.a) + moon.rgb + starry(d) * smoothstep(0.2, 0.8, up) + rainbow(up * 1.5 + cloud) * smoothstep(0.55, 0.75, veil) * 0.12;
}

// ----------------------------------------------------------------
void main() {
    int style = what.x & 63, variant = (what.x >> 7) & 255;
    bool prism = (what.x & 64) != 0;
    seed = float(what.y & 127);
    float part = float((what.y >> 7) & 255) / 255.0;
    T = GameTime * 1200.0;
    S = floor(T * 10.0) / 10.0 * 0.5;
    px = length(fwidth(uv)) * 0.8;
    vec2 p = uv;
    float r = length(p), h = p.y * 0.5 + 0.5;
    vec3 base = tint.rgb;
    if (prism) base = mix(base, rainbow(dot(uv, vec2(0.42, 0.31)) + T * 0.22 + seed * 0.13), 0.46);
    vec3 light = vec3(0.0);
    float cover = 0.0;

    if (style == 1) { // glow
        float g = pow(max(0.0, 1.0 - r), 2.4);
        light = base * g + vec3(1.0) * pow(max(0.0, 1.0 - r), 9.0) * 0.8;
    } else if (style == 2) { // a star with four rays
        float t = 0.75 + 0.25 * sin(T * 9.0 + seed * 5.0), e = max(0.0, 1.0 - r);
        vec2 q = abs(p);
        float ray = exp(-q.x * 46.0) * exp(-q.y * 3.6) + exp(-q.y * 46.0) * exp(-q.x * 3.6);
        vec2 d = abs(rot(PI / 4.0) * p);
        ray += 0.35 * (exp(-d.x * 60.0) * exp(-d.y * 7.0) + exp(-d.y * 60.0) * exp(-d.x * 7.0));
        light = (base * (ray * 1.2 + exp(-r * 9.0)) + vec3(1.0) * exp(-r * 26.0) * 1.6) * t * smoothstep(0.0, 0.25, e);
    } else if (style == 3) { // beam: x along, y across
        float len = max(1.0, float(variant)), n = fbm(vec2(p.x * len * 0.7 - T * 7.0, p.y * 1.6 + seed)), y = p.y + (n - 0.48) * 0.16;
        float ends = smoothstep(0.0, 0.03, p.x) * smoothstep(1.0, 0.94, p.x), edge = smoothstep(1.0, 0.55, abs(p.y));
        float core = exp(-y * y * 95.0), halo = exp(-y * y * 9.0) * (0.25 + 1.1 * n);
        float wind = 0.0;
        for (int i = 0; i < 3; i++) {
            float f = float(i);
            wind += exp(-abs(p.y - 0.42 * sin(p.x * len * 1.1 - T * (7.0 + f) + f * 2.1 + seed)) * 26.0) * (0.5 + 0.5 * cos(p.x * len * 1.1 - T * (7.0 + f) + f * 2.1));
        }
        light = (base * (halo + wind * 0.8) + mix(base, vec3(1.0), 0.8) * core * 1.5) * ends * edge;
        cover = core * 0.35 * ends;
    } else if (style == 4) { // lightning: x along, y across; a new shape some 20 times a second
        float len = max(1.0, float(variant)), beat = floor(T * 20.0) * 3.17 + seed * 7.0, pin = smoothstep(0.0, 0.10, p.x) * smoothstep(1.0, 0.90, p.x), v = 0.0;
        for (int i = 0; i < 2; i++) {
            float f = float(i), x = p.x * len, path = (noise(vec2(x * 0.45 + f * 31.0, beat)) - 0.5) * 1.15 + (noise(vec2(x * 1.7, beat + 5.0 + f * 9.0)) - 0.5) * 0.42 + (noise(vec2(x * 5.0, beat + 11.0)) - 0.5) * 0.12;
            float d = abs(p.y - path * pin * (1.0 + f * 0.5));
            float on = i == 0 ? 1.0 : 0.55 * smoothstep(0.35, 0.6, noise(vec2(x * 0.5, beat + 40.0)));
            v += on * (0.020 / (d + 0.006) - 0.022);
        }
        v = max(0.0, v) * smoothstep(1.0, 0.7, abs(p.y)) * (0.65 + 0.35 * hash(vec2(beat, 1.0)));
        light = base * min(v, 1.6) + vec3(1.0) * smoothstep(0.9, 2.6, v) * 1.3;
        cover = smoothstep(1.5, 3.0, v) * 0.5;
    } else if (style == 5) { // spheres
        float R = variant == 4 || variant == 6 || variant >= 8 ? 0.52 : 0.96, q = r / R;
        float inside = 1.0 - smoothstep(1.0 - px / R, 1.0 + px / R, q), z = sqrt(max(0.0, 1.0 - q * q));
        vec3 n = vec3(p / R, z), m = n;
        m.xz = rot(T * 0.35 + seed) * m.xz;
        float rim = pow(1.0 - z, 2.6);
        if (variant <= 1 || variant == 7) { // bubble, shield of hexagons, ice
            float soap = fbm3(m * 2.2 + T * 0.25), lit = pow(max(0.0, dot(n, normalize(vec3(-0.45, 0.6, 0.66)))), 26.0);
            float net = 0.0;
            if (variant == 1) {
                vec2 g = vec2(atan(m.x, m.z) * 3.2, m.y * 4.6);
                float e = hexes(g), cell = hash(floor(g * 1.0) + floor(T * 1.5));
                net = (exp(-e * 22.0) * 0.75 + 0.10 * step(0.8, cell)) * (0.35 + 0.65 * smoothstep(0.45, 0.62, fbm3(m * 1.6 - T * 0.3))) * smoothstep(1.0, 0.85, abs(m.y));
            }
            light = (base * (rim * 1.5 + 0.05 + 0.22 * smoothstep(0.42, 0.7, soap)) + base * net + vec3(1.0) * (lit * 0.7 + pow(1.0 - z, 9.0) * 0.6)) * inside;
            light += base * exp(-max(0.0, q - 1.0) * 60.0) * (1.0 - inside) * 0.5;
            cover = (0.05 + rim * 0.25) * inside;
        } else if (variant == 2) { // plasma
            float f = fbm3(m * 3.0 + vec3(0.0, T, 0.0));
            light = (base * (0.10 + 0.95 * pow(f * 1.6, 4.0) + rim * 0.9) + vec3(1.0) * pow(f * 1.5, 9.0) * 0.6) * inside;
            cover = inside * 0.12;
        } else if (variant == 3) { // the moon
            float sea = smoothstep(0.42, 0.62, fbm3(m * 2.4 + seed)), crater = fbm3(m * 7.0);
            float sun = clamp(dot(n, normalize(vec3(-0.5, 0.45, 0.62))) * 1.15 + 0.12, 0.05, 1.1);
            vec3 stone = mix(vec3(1.0, 0.98, 0.94), vec3(0.58, 0.62, 0.78), sea * 0.75) * (0.72 + 0.5 * crater);
            light = mix(stone, base, 0.18) * sun * inside + base * rim * 0.6 * inside + base * exp(-max(0.0, q - 1.0) * 30.0) * (1.0 - inside) * 0.7;
            cover = inside;
        } else if (variant == 4) { // eclipse: black, with a crown of light
            float a = atan(p.y, p.x), crown = fbm(vec2(a * 3.0 + 9.0, r * 4.0 - T * 1.4)), seam = fbm(vec2(-a * 3.0 + 9.0, r * 4.0 - T * 1.4));
            crown = mix(crown, seam, smoothstep(2.4, 3.1416, abs(a)));
            float e = max(0.0, q - 1.0);
            light = (base * exp(-e * 4.2) * (0.35 + 1.5 * crown) + vec3(1.0) * exp(-e * 34.0)) * (1.0 - inside) * smoothstep(1.0, 0.7, r) + base * pow(rim, 2.0) * 0.6 * inside;
            cover = inside;
        } else if (variant == 5) { // a glass ball with a sky in it
            float cloud = fbm3(m * 2.0 + vec3(0.0, 0.0, T * 0.15)), other = fbm3(m * 3.1 - T * 0.1);
            vec2 g = m.xy + m.z * 0.7;
            light = mix(vec3(0.02, 0.01, 0.07), base, smoothstep(0.38, 0.75, cloud)) * 0.85 + rainbow(other + T * 0.05) * smoothstep(0.45, 0.75, other) * 0.45 + vec3(1.0) * (stars(g, 6.0) + stars(g + 3.0, 11.0));
            light = light * inside + (base * rim * 1.4 + vec3(1.0) * pow(1.0 - z, 8.0)) * inside + base * exp(-max(0.0, q - 1.0) * 40.0) * (1.0 - inside) * 0.8;
            cover = inside * 0.72;
        } else { // 6 a sun, 8 poison, 9 cold: hot skin and flares
            float f = fbm3(m * 4.0 + vec3(0.0, -T * 0.8, T * 0.4)), a = atan(p.y, p.x), e = max(0.0, q - 1.0);
            float flare = fbm(vec2(cos(a), sin(a)) * 2.6 + vec2(seed, -T * 1.1) + r);
            light = (base * (0.55 + 0.9 * f) + mix(base, vec3(1.0), 0.75) * pow(f * 1.65, 4.0) + base * rim) * inside + (base * exp(-e * 3.6) * (0.2 + 1.3 * flare) + vec3(1.0) * exp(-e * 24.0) * 0.6) * (1.0 - inside) * smoothstep(1.0, 0.65, r);
            cover = inside * 0.9;
        }
    } else if (style == 6) { // magic circles; progress fills them up from the middle
        int design = variant & 15;
        float N = max(float(16 + (variant >> 4) * 4), smallest(design)), cell = px * N;
        bool shade = (what.y & 32768) != 0;
        vec4 o = vec4(0.0);
        if (cell < 0.6) o = circle(design, p, N, part, shade, prism);
        else for (int i = 0; i < 4; i++) o += 0.25 * circle(design, p + (vec2(float(i & 1), float(i >> 1)) - 0.5) * 0.5 * fwidth(uv), N, part, shade, prism); // far away several pixels share one of the screen
        if (o.a <= 0.0) discard;
        light = o.rgb;
        cover = o.a;
    } else if (style == 7) { // a galaxy
        if (r > 1.0) discard;
        float a = atan(p.y, p.x), t = T * 0.35, fade = smoothstep(1.0, 0.35, r);
        vec2 sw = rot(t - log(r + 0.05) * 1.9) * p;
        float cloud = fbm(sw * 3.4 + seed), dust = fbm(sw * 7.0 + 4.0), arm = pow(0.5 + 0.5 * cos(2.0 * (a - t + log(r + 0.05) * 1.9)), 1.8);
        float body = (0.18 + arm * 1.25) * smoothstep(0.25, 0.75, cloud) * fade;
        vec3 hue = mix(base, rainbow(r * 0.7 + a * 0.16 + T * 0.03), 0.55);
        light = hue * body * 1.35 + mix(hue, vec3(1.0, 0.75, 0.9), 0.5) * pow(dust * 1.5, 5.0) * arm * fade + vec3(1.0, 0.94, 0.82) * (exp(-r * 15.0) * 0.9 + exp(-r * 5.0) * 0.16);
        light += vec3(1.0) * (stars(rot(-t) * p, 9.0) + stars(rot(-t) * p + 5.0, 19.0)) * fade * 1.3;
        cover = fade * (0.55 + 0.25 * body);
    } else if (style == 8) { // a black hole, seen from a little above its disk
        if (r > 1.0) discard;
        float R = 0.27, a = atan(p.y, p.x), hole = 1.0 - smoothstep(R - px, R + px, r), fade = smoothstep(1.0, 0.6, r);
        float side = 1.0 - 0.62 * p.x / max(r, 0.001); // what comes towards us is brighter
        vec2 d = vec2(p.x, p.y * 4.2);
        float dr = length(d), da = atan(d.y, d.x) + T * 2.2 / (0.25 + dr);
        float band = fbm(vec2(dr * 13.0, 3.0 + 2.0 * cos(da) + seed)) * 0.65 + fbm(vec2(dr * 26.0, 2.0 * sin(da))) * 0.55;
        float disk = smoothstep(0.33, 0.42, dr) * smoothstep(0.98, 0.45, dr) * band * 1.5;
        float arc = exp(-abs(r - R * 1.42) * 22.0) * (0.35 + 0.9 * fbm(vec2(r * 20.0, a * 2.0 + 9.0 - T))) + exp(-abs(r - R * 1.07) * 85.0) * 1.7;
        float front = p.y < 0.0 ? 1.0 : 1.0 - hole;
        vec3 hot = mix(base, vec3(1.0, 0.93, 0.82), clamp(1.25 - dr * 1.4, 0.0, 0.9));
        light = (mix(base, vec3(1.0), 0.6) * arc * (1.0 - hole) + hot * disk * front * 1.5) * side * fade + base * exp(-r * 3.6) * 0.25 * (1.0 - hole);
        cover = max(hole, exp(-max(0.0, r - R) * 9.0) * 0.75 * fade);
    } else if (style == 9) { // flames, foot below
        vec2 q = vec2(p.x * 1.7, h * 2.2 - T * 2.4) + seed * 3.1;
        float n = fbm(q), m = fbm(q * 2.1 + n * 1.4 + 6.0), s = 1.0 - abs(p.x) * (0.95 + h * 1.5) - h * 0.95 + (n * 0.6 + m * 0.7 - 0.55) * 1.5;
        float f = smoothstep(0.0, 0.75, s) * smoothstep(0.0, 0.10, h) * smoothstep(1.0, 0.75, abs(p.x)) * smoothstep(1.0, 0.8, h);
        light = base * f * 1.25 + mix(base, vec3(1.0, 0.92, 0.62), 0.75) * pow(f, 3.0) * 1.1 + vec3(1.0) * pow(f, 9.0) * 0.5;
        cover = f * 0.35;
    } else if (style == 10) { // smoke and mist
        float n = fbm(p * 1.7 + vec2(seed, T * 0.25)), m = fbm(p * 3.6 - vec2(T * 0.2, seed)), a = smoothstep(1.0, 0.1, r + (n - 0.5) * 0.9) * (0.35 + 0.9 * m);
        a = clamp(a, 0.0, 1.0) * smoothstep(1.0, 0.7, r);
        light = base * a * (0.55 + 0.7 * smoothstep(-0.6, 0.8, p.y + n - 0.5));
        cover = a * 0.8;
    } else if (style == 11) { // a petal, foot below
        float w = 0.94 * pow(max(0.0, sin(PI * pow(h, 0.72))), 0.75), d = abs(p.x) - w, in1 = 1.0 - smoothstep(-px - 0.01, px, d), x = abs(p.x) / max(w, 0.02);
        float vein = exp(-abs(fract(h * 7.0 - x * 1.6) - 0.5) * 16.0) * 0.35 + exp(-abs(p.x) * 26.0) * 0.5, silk = fbm(vec2(p.x * 9.0, h * 3.0 + seed));
        vec3 hue = mix(mix(base, vec3(1.0), 0.72), base, smoothstep(0.0, 0.75, h));
        light = hue * in1 * (0.42 + 0.35 * h + 0.25 * silk + vein * 0.6) + mix(base, vec3(1.0), 0.6) * exp(-abs(d) * 30.0) * 0.85 * smoothstep(0.0, 0.08, h) * smoothstep(0.08, 0.0, d);
        cover = in1 * 0.55;
    } else if (style == 12) { // a wave that runs outwards to "progress"
        if (r > 1.0) discard;
        float a = atan(p.y, p.x), n = fbm(vec2(cos(a), sin(a)) * 5.0 + seed + r * 3.0 - T), R = part * 0.95, d = r - R + (n - 0.5) * 0.04;
        float v = exp(-abs(d) * 42.0) + step(d, 0.0) * exp(d * 7.0) * 0.55 * smoothstep(0.35, 0.8, n) * 1.4;
        light = base * v * 1.2 + vec3(1.0) * exp(-abs(d) * 110.0) * 0.8;
        cover = exp(-abs(d) * 60.0) * 0.3;
    } else if (style == 13) { // curtains of light: x around, foot below
        float a = p.x * TAU;
        vec3 q = vec3(cos(a), sin(a), 0.0) * max(1.0, float(variant)) * 0.5;
        float fold = fbm3(q * 1.3 + vec3(0.0, 0.0, T * 0.5)), ray = noise3(q * 6.0 + vec3(T * 0.5, 0.0, h * 0.35)) * 0.6 + noise3(q * 15.0 + vec3(0.0, T, h * 0.5)) * 0.4;
        float top = 0.35 + 0.9 * fold, v = pow(ray, 1.7) * 1.9 * smoothstep(0.0, 0.05, h) * smoothstep(top, top * 0.12, h);
        vec3 hue = mix(base, prism ? rainbow(p.x * 2.0 + h * 0.6 + T * 0.1) : mix(base, vec3(0.62, 0.42, 1.0), 0.5), h);
        light = hue * v + mix(hue, vec3(1.0), 0.6) * v * exp(-h * 9.0) * 0.7;
        cover = v * 0.10;
    } else if (style == 14) { // a crystal, foot below
        float w = h < 0.24 ? 0.55 + h * 1.6 : 0.934 * (1.0 - (h - 0.24) / 0.76), d = abs(p.x) - w, in1 = 1.0 - smoothstep(-px, px, d), x = p.x / max(w, 0.02);
        float ridge = -0.22 + 0.12 * sin(seed), facet = x < ridge ? 1.0 : x < 0.45 ? 0.62 : 0.38;
        float inner = fbm(vec2(x * 3.0 + seed, h * 6.0)), flaw = exp(-abs(fract(h * 3.0 + x * 0.6 + seed * 0.3) - 0.5) * 30.0) * 0.4;
        float edge = exp(-abs(x - ridge) * 40.0) + exp(-abs(x - 0.45) * 40.0) * 0.6 + exp(-abs(d) * 45.0);
        float run = exp(-abs(fract(h - T * 0.7 + seed * 0.21) - 0.5) * 22.0);
        vec3 ice = mix(base * 0.75, vec3(0.93, 0.98, 1.0), facet * 0.55);
        light = (ice * (0.35 + 0.55 * facet + 0.3 * inner + flaw) + vec3(1.0) * edge * 0.5 + mix(base, vec3(1.0), 0.5) * run * 0.55) * in1;
        cover = in1 * 0.80;
    } else if (style == 15) { // a tear in the world
        if (r > 1.0) discard;
        float a = atan(p.y, p.x), n = fbm(vec2(cos(a), sin(a)) * 2.4 + vec2(seed, T * 0.7)), d = r - 0.70 - (n - 0.5) * 0.34, in1 = 1.0 - smoothstep(-0.02, 0.02, d);
        vec2 sw = rot(T * 0.8 + 3.0 / (r + 0.25)) * p;
        float swirl = fbm(sw * 3.0 + seed);
        vec3 deep = base * pow(swirl * 1.5, 3.0) * 0.55 * smoothstep(0.0, 0.6, r);
        if (variant == 1) deep = base * smoothstep(0.4, 0.8, swirl) * 0.5 + rainbow(swirl + T * 0.05) * smoothstep(0.45, 0.8, fbm(p * 2.0 + T * 0.1)) * 0.6 + vec3(1.0) * (stars(p + T * 0.02, 7.0) + stars(p * 1.1 - T * 0.03, 15.0)) * 1.4;
        float edge = exp(-abs(d) * 26.0), lick = smoothstep(0.30, 0.0, d) * step(0.0, d) * smoothstep(0.4, 0.75, fbm(sw * 5.0 - T));
        light = deep * in1 + base * (edge * 1.2 + lick * 0.8) * smoothstep(1.0, 0.85, r) + vec3(1.0) * exp(-abs(d) * 80.0) * 0.8;
        cover = in1 * 0.96;
    } else if (style == 16) { // wind: x around, foot below
        float a = p.x * TAU;
        vec3 q = vec3(cos(a - T * 0.0), sin(a), 0.0);
        q.xy = rot(T * (5.0 - float(variant) * 0.15) + h * 1.8) * q.xy;
        float streak = fbm3(vec3(q.xy * 1.6, h * 5.0 + seed)), fine = noise3(vec3(q.xy * 3.2, h * 17.0 + seed));
        float v = smoothstep(0.38, 0.80, streak * 0.75 + fine * 0.45) * smoothstep(0.0, 0.18, h) * smoothstep(1.0, 0.82, h);
        light = base * v * (0.34 + 0.40 * fine) + vec3(1.0) * pow(v, 6.0) * 0.12;
        cover = v * 0.42;
    } else if (style == 17) { // a feather, quill below
        float w = 0.80 * pow(max(0.0, sin(PI * pow(h, 0.62))), 0.62) * (1.0 - 0.10 * step(0.82, fract(h * 5.0 + p.x))), d = abs(p.x) - w, in1 = 1.0 - smoothstep(-0.04 - px, px, d);
        float barb = 0.5 + 0.5 * sin((h * 1.0 - abs(p.x) * 0.45) * 95.0), quill = exp(-abs(p.x) * 34.0);
        vec3 hue = mix(mix(base, vec3(1.0), 0.75), base, smoothstep(0.05, 0.9, h));
        light = hue * in1 * (0.40 + 0.22 * barb + 0.25 * h) + vec3(1.0) * quill * in1 * 0.55 + mix(base, vec3(1.0), 0.5) * exp(-abs(d + 0.03) * 24.0) * in1 * 0.55;
        light += base * exp(-max(0.0, d) * 11.0) * (1.0 - in1) * 0.22 * smoothstep(0.0, 0.2, h) * smoothstep(1.0, 0.8, h) * smoothstep(1.0, 0.85, abs(p.x));
        cover = in1 * 0.5;
    } else if (style == 18) { // the ground tears open as far as "progress"
        if (r > 1.0) discard;
        vec2 g = p * 6.0 + (vec2(fbm(p * 7.0), fbm(p * 7.0 + 9.0)) - 0.5) * 1.6, i = floor(g), f = fract(g);
        float d1 = 9.0, d2 = 9.0;
        for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
            vec2 c = vec2(float(x), float(y)), o = vec2(hash(i + c + seed), hash(i + c + 41.0 + seed));
            float d = length(c + o - f);
            if (d < d1) { d2 = d1; d1 = d; } else d2 = min(d2, d);
        }
        float gap = d2 - d1, on = smoothstep(part, part * 0.8, r + (fbm(p * 5.0) - 0.5) * 0.25), wide = mix(0.13, 0.03, r) * (0.8 + 0.4 * sin(T * 3.0 + r * 9.0));
        float open = 1.0 - smoothstep(wide, wide + 0.05, gap);
        light = (base * open * 1.3 + vec3(1.0, 0.85, 0.5) * pow(open, 4.0) * 0.8 + base * exp(-gap * 9.0) * 0.45) * on;
        cover = (open * 0.75 + exp(-gap * 7.0) * 0.35) * on;
    } else if (style == 19) { // a sector that points to +y; variant = half its angle in degrees
        if (r > 1.0) discard;
        float half1 = radians(float(variant)), a = abs(atan(p.x, p.y)), d = (a - half1) * r, in1 = 1.0 - smoothstep(-px, px, max(d, r - 0.97));
        float edge = (exp(-abs(d) * 40.0) * step(r, 0.97) + exp(-abs(r - 0.97) * 45.0) * step(a, half1)) * smoothstep(1.0, 0.98, r), full = 1.0 - smoothstep(part * 0.97 - px, part * 0.97 + px, r);
        float n = fbm(vec2(a * 3.0, r * 6.0 - T * 2.5) + seed), rings = exp(-abs(fract(r * 5.0 - T * 1.2) - 0.5) * 14.0);
        light = base * in1 * (0.10 + 0.18 * rings + full * (0.22 + 0.45 * n)) + base * edge * 1.1 + vec3(1.0) * edge * 0.25 + base * in1 * exp(-abs(r - part * 0.97) * 34.0) * 1.1;
        cover = in1 * (0.10 + 0.18 * full) + edge * 0.3;
    } else if (style == 20) { // a lane: x across, y from 0 to 1
        float len = max(1.0, float(variant)), x = abs(p.x), full = step(p.y, part), arrow = fract(p.y * len * 0.55 - x * 0.7 - T * 2.2), in1 = smoothstep(1.0, 0.96, x) * smoothstep(0.0, 0.02, p.y) * smoothstep(1.0, 0.985, p.y);
        float chevron = smoothstep(0.55, 0.62, arrow) * smoothstep(0.95, 0.88, arrow), n = fbm(vec2(p.x * 2.0, p.y * len - T * 3.0));
        float edge = exp(-abs(x - 0.93) * 34.0);
        light = (base * (0.08 + 0.30 * chevron + full * (0.18 + 0.40 * n)) + base * edge + vec3(1.0) * edge * 0.25 + base * exp(-abs(p.y - part) * len * 3.0) * 0.9) * in1;
        cover = in1 * (0.10 + 0.16 * full + 0.25 * edge);
    } else if (style == 21) { // a pool of something that boils
        if (r > 1.0) discard;
        float a = atan(p.y, p.x), n = fbm(vec2(cos(a), sin(a)) * 2.0 + seed + T * 0.12), d = r - 0.80 - (n - 0.5) * 0.30, in1 = 1.0 - smoothstep(-0.02, 0.02, d);
        float f = fbm(p * 4.0 + vec2(T * 0.25, seed) + fbm(p * 3.0 - T * 0.2) * 1.3), bub = 0.0;
        for (int i = 0; i < 7; i++) {
            float k = float(i), t = T * 0.6 + k * 0.37, id = floor(t);
            vec2 at = (vec2(hash(vec2(id, k)), hash(vec2(id, k + 20.0))) - 0.5) * 1.2;
            float g = fract(t) * 0.13, e = length(p - at);
            bub += stroke(e - g, 0.006) * (1.0 - fract(t)) + step(e, g) * 0.15;
        }
        float shine = smoothstep(0.60, 0.72, fbm(p * 5.0 + vec2(-T * 0.3, f * 2.0)));
        light = (base * (0.16 + 0.75 * pow(f * 1.4, 2.0)) + mix(base, vec3(1.0), 0.5) * (shine * 0.45 + bub * 0.6)) * in1 + base * exp(-abs(d) * 22.0) * 0.9;
        cover = in1 * 0.72;
    } else if (style == 22) { // a whirlpool
        if (r > 1.0) discard;
        vec2 sw = rot(-T * 1.6 - 1.6 / (r + 0.12)) * p;
        float a = atan(sw.y, sw.x), arm = 0.5 + 0.5 * cos(a * 4.0), foam = smoothstep(0.52, 0.78, fbm(sw * 6.0) * 0.8 + arm * 0.35), in1 = smoothstep(1.0, 0.86, r + (fbm(sw * 3.0) - 0.5) * 0.2);
        light = (mix(vec3(0.0), base, smoothstep(0.0, 0.7, r)) * (0.55 + 0.4 * arm) + vec3(0.85, 0.97, 1.0) * foam * 0.75 * smoothstep(0.08, 0.4, r)) * in1;
        cover = in1 * 0.88;
    } else if (style == 23) { // a crescent blade, sharp side up
        vec2 q = p - vec2(0.0, -0.62);
        float R = length(q), a = atan(q.x, q.y), taper = pow(max(0.0, cos(clamp(a * 1.25, -PI / 2.0, PI / 2.0))), 0.6), d = 1.42 - R, wide = 0.62 * taper;
        float in1 = step(0.0, d) * smoothstep(wide, 0.0, d), n = fbm(vec2(a * 5.0 + seed, d * 7.0 + T * 5.0)), edge = exp(-abs(d - 0.02) * 60.0) * taper;
        light = base * in1 * (0.35 + 1.1 * n) * taper + mix(base, vec3(1.0), 0.85) * edge * 1.5 + base * exp(-abs(d) * 16.0) * taper * 0.5;
        cover = (in1 * 0.25 + edge * 0.5) * taper;
    } else if (style == 24) { // a square of the floor about to break
        vec2 q = abs(p);
        float e = max(q.x, q.y), edge = exp(-abs(e - 0.94) * 40.0), n = fbm(p * 5.0 + seed), crack = exp(-abs(n - 0.5) * 60.0) * part, in1 = step(e, 0.97);
        light = (base * (0.12 + 0.35 * part * n + edge * 0.95) + mix(base, vec3(1.0, 0.8, 0.4), 0.6) * crack * 1.1) * in1;
        cover = (0.14 + 0.2 * part + edge * 0.3) * in1;
    } else if (style == 25) { // dust of stars
        float fade = smoothstep(1.0, 0.2, r);
        light = (mix(base, rainbow(fbm(p * 2.0 + T * 0.1) + seed), 0.5) * pow(fbm(p * 2.6 + vec2(T * 0.12, seed)) * 1.45, 4.0) * 0.8 + vec3(1.0) * (stars(p + seed, 6.0) + stars(p * 1.2 - seed, 12.0) * 0.8) * 1.5) * fade;
    } else if (style == 26) { // a small snowflake
        float d = snowflake(p);
        light = (mix(base, vec3(1.0), 0.55) * (1.0 - smoothstep(0.02, 0.05 + px, d)) + base * exp(-d * 13.0) * 0.45) * smoothstep(1.0, 0.8, r);
        cover = (1.0 - smoothstep(0.02, 0.05 + px, d)) * 0.4;
    } else if (style == 27) { // rays from the middle
        float a = atan(p.y, p.x);
        vec2 c = vec2(cos(a), sin(a));
        float v = noise(c * 4.0 + T * 0.5 + seed) * 0.6 + noise(c * 11.0 - T * 0.4) * 0.5;
        light = base * pow(v, 2.6) * 1.6 * pow(max(0.0, 1.0 - r), 1.4) + vec3(1.0) * exp(-r * 11.0) * 0.6;
    } else if (style == 28) { // a sword of light, tip below
        float y = 1.0 - h, blade1 = y < 0.70 ? 0.17 * smoothstep(0.0, 0.14, y) + 0.05 * y : 0.0; // y: 0 at the tip
        float grip = y >= 0.74 ? 0.055 : 0.0, guard = abs(y - 0.72) < 0.025 ? 0.62 - 2.0 * abs(y - 0.72) : 0.0, pommel = 0.10 - length(vec2(p.x, (y - 0.95) * 4.0));
        float w = max(blade1, max(grip * step(y, 0.95), guard)), d = max(w - abs(p.x), pommel), in1 = smoothstep(0.0, 0.012 + px, d);
        float ridge = exp(-abs(p.x) * 60.0) * step(y, 0.70), run = exp(-abs(fract(y * 1.5 + T * 0.8) - 0.5) * 18.0);
        light = mix(base, vec3(1.0), 0.35) * in1 * (0.55 + 0.45 * step(p.x, 0.0) + 0.6 * run) + vec3(1.0) * ridge * 0.8 + base * exp(-max(0.0, -d) * 9.0) * (1.0 - in1) * 0.65 * smoothstep(1.0, 0.7, abs(p.x)) * smoothstep(0.0, 0.05, h) * smoothstep(1.0, 0.95, h);
        cover = in1 * 0.75;
    } else if (style == 30) { // a whole sky: x around, y from pole to pole
        float lon = p.x * TAU, lat = p.y * PI * 0.5;
        light = heaven(variant, vec3(cos(lat) * cos(lon), sin(lat), cos(lat) * sin(lon)));
        cover = 1.0;
    } else if (style == 31) { // glow in square pixels; variant: how many from the middle to the edge
        float N = max(4.0, float(variant));
        ivec2 c = ivec2(floor(p * N));
        float g = pow(max(0.0, 1.0 - length(vec2(c) + 0.5) / N), 1.7), v = floor(g * 7.0 + 0.5) / 7.0;
        v = mix(v, g, smoothstep(0.4, 0.9, px * N));
        light = base * v * 0.75;
        cover = v * 0.35;
    } else if (style == 32) { // light that rises from a ring: x around, foot below; variant: columns / 4, seed: rows
        float cols = max(4.0, float(variant) * 4.0), rows = max(2.0, seed), S1 = floor(T * 10.0) / 10.0;
        ivec2 c = ivec2(floor(vec2(p.x * cols, h * rows)));
        float turn = float(c.x) / cols * TAU, high = (0.25 + 0.75 * noise(vec2(cos(turn), sin(turn)) * cols * 0.05 + S1 * vec2(0.6, 0.4))) * rows, b = 1.0 - (float(c.y) + 0.5) / max(1.0, high);
        if (b <= 0.0) discard;
        b = floor(b * 5.0 + 0.5) / 5.0;
        light = base * b * 0.42;
        cover = b * 0.30;
    } else if (style == 33) { // one square pixel
        light = max(abs(p.x), abs(p.y)) < 0.5 ? mix(base, vec3(1.0), 0.7) : base * 0.85;
        cover = 0.95;
    } else { // 29: a stream that fades: x along, y across. Breath and tails
        float len = max(1.0, float(variant)), n = fbm(vec2(p.x * len * 0.55 - T * 4.5, p.y * 1.8 + seed)), m = fbm(vec2(p.x * len * 1.3 - T * 7.0, p.y * 3.6 - seed)), s = 1.0 - abs(p.y) - p.x * 0.35 + (n + m - 0.95) * 1.1;
        float f = smoothstep(0.05, 0.8, s) * smoothstep(0.0, 0.03, p.x) * smoothstep(1.0, 0.55, p.x) * smoothstep(1.0, 0.75, abs(p.y));
        light = base * f * 1.05 + mix(base, vec3(1.0), 0.7) * pow(f, 4.0) * (0.65 - 0.45 * p.x);
        cover = f * 0.3;
    }

    float strength = tint.a * ColorModulator.a;
    // right in front of the eyes light gives way, so that a fight stays readable. Signs of danger never do
    bool danger = style == 30 || style == 19 || style == 20 || style == 21 || style == 24 || (style == 6 && (variant & 15) >= 6);
    if (!danger) strength *= mix(0.22, 1.0, smoothstep(1.2, 6.0, 1.0 / gl_FragCoord.w));
    // very bright light turns white instead of losing its colour in steps
    light += max(vec3(0.0), vec3(max(light.r, max(light.g, light.b)) - 1.0)) * 0.3;
    // light also hides a part of what is behind it: many layers together keep their colour instead of burning out to white
    cover = max(cover, min(1.0, max(light.r, max(light.g, light.b))) * 0.72);
    fragColor = vec4(light * strength, clamp(cover, 0.0, 1.0) * strength);
    if (fragColor.a + fragColor.r + fragColor.g + fragColor.b < 0.004) discard;
}