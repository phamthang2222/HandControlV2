// Glowing jellyfish rise through the deep sea.
// Blue, violet or pink.
vec3 tint(float seed) {
    return seed < 0.5 ? mix(vec3(0.22, 0.80, 1.0), vec3(0.52, 0.42, 1.0), seed * 2.0) : mix(vec3(0.52, 0.42, 1.0), vec3(1.0, 0.45, 0.78), seed * 2.0 - 1.0);
}

// One jellyfish. Its bell is about 2 wide, and its tentacles hang down 4.
vec4 jelly(vec2 q, float seed, float near) {
    if (abs(q.x) > 1.7 || q.y > 1.35 || q.y < -4.2) return vec4(0.0);
    float beat = uTime * (1.5 + 0.5 * seed) + seed * 20.0;
    float squeeze = 0.5 + 0.5 * sin(beat);
    vec3 tone = tint(seed);
    vec3 light = vec3(0.0);
    float cover = 0.0;

    // The bell is wide and flat, then narrow and tall.
    float wide = 1.02 - 0.16 * squeeze;
    float tall = 0.84 + 0.16 * squeeze;
    vec2 b = vec2(q.x / wide, q.y / tall);
    float r = length(b);
    float hem = -0.10 - 0.05 * cos(b.x * 22.0) - 0.10 * (1.0 - b.x * b.x);
    float inside = smoothstep(1.02, 0.97, r) * smoothstep(hem - 0.03, hem + 0.03, b.y);
    if (inside > 0.0) {
        float skin = pow(clamp(r, 0.0, 1.0), 5.0);
        // Ribs run from the top to the hem.
        float rib = b.x / max(sqrt(max(1.0 - b.y * b.y, 0.0)), 0.08);
        float lines = smoothstep(0.75, 1.0, cos(asin(clamp(rib, -1.0, 1.0)) * 14.0));
        light += tone * (0.26 + 0.95 * skin) * inside;
        light += mix(tone, vec3(1.0), 0.5) * lines * (0.16 + 0.25 * smoothstep(0.6, -0.1, b.y)) * inside;
        // The stomach shines through, in the shape of a flower.
        vec2 o = b - vec2(0.0, 0.30);
        float bloom = length(o * vec2(1.0, 1.5)) - 0.36 - 0.07 * cos(atan(o.y * 1.5, o.x) * 6.0 + 1.6);
        light += mix(tone, vec3(1.0, 0.82, 0.92), 0.55) * (smoothstep(0.10, -0.35, bloom) * 0.75 + smoothstep(0.05, 0.0, abs(bloom)) * 0.30) * inside;
        light += vec3(0.75, 0.90, 1.0) * smoothstep(0.42, 0.0, length((b - vec2(-0.34, 0.66)) * vec2(1.0, 2.0))) * 0.42 * inside;
        light += mix(tone, vec3(1.0), 0.6) * smoothstep(0.055, 0.0, abs(b.y - hem)) * smoothstep(1.0, 0.9, abs(b.x)) * 0.85;
        cover = inside * (0.40 + 0.40 * skin);
    }
    // A wave runs down the arms and the tentacles.
    float down = -q.y;
    if (down > 0.0) {
        float swing = 0.12 * down * sin(down * 1.7 - beat * 0.8 + seed * 9.0);
        for (int i = 0; i < 3; i++) {
            float n = float(i) - 1.0;
            float x = q.x - n * 0.20 * (1.0 + 0.25 * down) - swing - 0.08 * sin(down * 5.0 - beat + n * 2.0) * smoothstep(0.0, 0.6, down);
            float frill = 0.13 * smoothstep(2.5, 0.2, down) * (0.75 + 0.35 * sin(down * 15.0 - beat * 1.3 + n * 3.0));
            light += mix(tone, vec3(1.0, 0.80, 0.92), 0.45) * (smoothstep(frill, frill * 0.3, abs(x)) * 0.24 + smoothstep(0.035, 0.0, abs(abs(x) - frill * 0.8)) * 0.24) * smoothstep(2.6, 0.7, down) * smoothstep(-0.05, 0.15, down);
        }
        float spread = (0.86 * wide) * (1.0 - 0.10 * down);
        float x = (q.x - swing * 1.25 - 0.05 * sin(down * 4.0 - beat * 1.1 + q.x * 4.0)) / spread;
        float cell = x * 6.0;
        float id = floor(cell);
        float long2 = 2.6 + 1.4 * hash1(id + seed * 30.0);
        float line = smoothstep(0.10 + 0.05 * down, 0.0, abs(fract(cell) - 0.5)) * step(abs(x), 1.0);
        float beads = 0.55 + 0.45 * sin(down * 26.0 + id * 3.0 - beat * 2.0);
        light += tone * line * (0.30 + 0.40 * beads) * smoothstep(long2, 0.2, down) * smoothstep(0.02, 0.15, down) * 0.85;
    }
    return vec4(light, cover) * mix(0.45, 1.0, near);
}

vec4 scene(vec2 p) {
    float up = clamp(p.y * 0.42 + 0.5, 0.0, 1.0);
    vec3 color = mix(vec3(0.018, 0.03, 0.16), vec3(0.035, 0.20, 0.48), up * up);
    // Light falls in from far above.
    vec2 ray = p + uPan * 0.1 - vec2(-0.35, 1.9);
    float a = ray.x / -ray.y;
    float beam = noise3(vec2(a * 0.62 + uTime * 0.004, 0.3)).r * noise3(vec2(a * 1.5 - uTime * 0.006, 0.7)).g;
    color += vec3(0.16, 0.50, 0.85) * smoothstep(0.18, 0.55, beam) * up * up * 0.75;
    color += vec3(0.24, 0.10, 0.42) * smoothstep(0.42, 0.8, clouds(p * 0.20 + vec2(0.0, -uTime * 0.004))) * 0.45;

    // Specks of plankton, some of which shine.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 q = (p + uPan * (0.15 + n * 0.2)) * (11.0 - n * 4.0) + vec2(0.35 * sin(p.y * 2.0 + uTime * 0.2), -uTime * 0.10 * (1.0 + n));
        vec2 r = hash22(floor(q) + n * 9.0);
        float d = length(fract(q) - 0.2 - r * 0.6);
        color += mix(vec3(0.35, 0.80, 1.0), vec3(0.90, 0.55, 1.0), r.y) * (0.0016 / (d * d + 0.0025)) * smoothstep(0.22, 0.0, d) * step(0.45, r.x) * (0.55 + 0.45 * sin(uTime * (0.8 + r.y) + r.x * 40.0));
    }

    // From small and far to large and near.
    for (int i = 0; i < 7; i++) {
        float n = float(i);
        float near = n / 6.0;
        float seed = fract(n * 0.37 + 0.10);
        float size = mix(0.10, 0.36, near * near * 0.6 + near * 0.4);
        float rise = uTime * (0.035 + 0.02 * seed) + 0.018 * sin(uTime * (1.5 + 0.5 * seed) + seed * 20.0 - 1.2);
        float span = 2.6 + 4.6 * size;
        float y = mod(rise + fract(n * 0.30 + 0.52) * span, span) - 1.3 - size;
        float x = fract(n * 0.618 + 0.26) * 2.5 - 1.25 + 0.09 * sin(uTime * 0.25 + n * 2.0);
        vec2 q = p + uPan * (0.12 + 0.45 * near) - vec2(x, y);
        color += tint(seed) * exp(-dot(q, q) / (size * size) * 0.42) * 0.26 * (0.4 + 0.6 * near);
        vec4 body = jelly(turn(0.20 * sin(uTime * 0.3 + n * 3.0)) * q / size, seed, near);
        color = color * (1.0 - body.a * 0.72) + body.rgb;
    }
    return vec4(color / (1.0 + color * 0.22), 1.0);
}
