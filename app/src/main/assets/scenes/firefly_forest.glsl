// A forest at night where mushrooms glow and fireflies dance.
// A mushroom about 2 wide with its foot at y = 0, laid over what is below it.
vec3 mushroom(vec3 under, vec2 q, float seed) {
    if (abs(q.x) > 1.25 || q.y < -0.08 || q.y > 1.7) return under;
    vec3 cool = mix(vec3(0.10, 0.75, 0.95), vec3(0.62, 0.35, 1.0), smoothstep(0.35, 0.75, seed));
    if (seed > 0.82) cool = vec3(1.0, 0.42, 0.62);
    float breath = 0.80 + 0.20 * sin(uTime * 1.2 + seed * 30.0);
    vec3 color = under;
    // The stem leans a little and gets wider at the foot.
    float lean = (seed - 0.5) * 0.35 * q.y * q.y;
    float stem = 0.11 + 0.07 * smoothstep(0.35, 0.0, q.y);
    float x = q.x - lean;
    vec3 flesh = mix(cool * 0.42, mix(cool, vec3(1.0), 0.65), smoothstep(0.35, 1.0, q.y)) * (1.0 - 0.45 * smoothstep(0.0, 0.13, abs(x + 0.03)));
    color = mix(color, flesh, smoothstep(0.02, -0.02, abs(x) - stem) * step(q.y, 0.98));
    // The cap, with gills below that shine the most.
    float cx = q.x - (seed - 0.5) * 0.35;
    float dome = 0.92 + 0.62 * sqrt(max(1.0 - cx * cx / 0.92, 0.0)) * (1.0 - 0.25 * abs(cx));
    float under2 = 0.90 - 0.10 * cx * cx - 0.03;
    float cap = min(dome - q.y, q.y - under2);
    float gills = smoothstep(0.0, 0.03, q.y - under2 + 0.10) * smoothstep(0.02, -0.02, q.y - under2 - 0.02) * smoothstep(0.93, 0.85, abs(cx));
    color = mix(color, mix(cool, vec3(1.0), 0.45) * (0.72 + 0.28 * sin(cx * 58.0)) * breath * 1.15, gills);
    float t = clamp((q.y - under2) / 0.62, 0.0, 1.0);
    vec3 skin = mix(cool * 0.95, cool * 0.36, t) + vec3(0.55, 0.75, 1.0) * smoothstep(0.5, 0.0, length(vec2(cx + 0.36, q.y - 1.34) * vec2(1.0, 2.0))) * 0.30;
    vec2 spot = vec2(cx * (1.0 + 0.5 * t) * 3.2, (q.y - 0.9) * 5.0);
    vec2 r = hash22(floor(spot) + seed * 50.0);
    skin += mix(cool, vec3(1.0), 0.6) * smoothstep(0.32, 0.18, length(fract(spot) - 0.35 - r * 0.3)) * step(0.35, r.x) * 0.75 * breath;
    return mix(color, skin * (0.85 + 0.3 * breath), smoothstep(0.0, 0.03, cap) * smoothstep(0.96, 0.92, abs(cx)));
}

vec4 scene(vec2 p) {
    float up = clamp((p.y + 0.6) / 1.7, 0.0, 1.0);
    vec3 color = mix(vec3(0.08, 0.30, 0.32), vec3(0.03, 0.10, 0.20), up);
    // Moonlight comes through a gap in the leaves.
    vec2 gap = vec2(0.34, 1.95);
    vec2 ray = p + uPan * 0.1 - gap;
    color += vec3(0.32, 0.72, 0.70) * exp(-length(p + uPan * 0.08 - vec2(0.16, 0.30)) * 1.7) * 0.62;

    // Trunks, from the hazy ones far away to black ones up close.
    for (int i = 0; i < 4; i++) {
        float n = float(i);
        float depth = n / 3.0;
        float cells = 5.6 - n * 1.35;
        float x = (p.x + uPan.x * (0.08 + n * 0.10)) * cells + n * 3.7;
        float id = floor(x);
        vec2 r = hash22(vec2(id, n * 9.0));
        float bend = 0.10 * sin(p.y * 1.6 + r.x * 20.0) + 0.03 * sin(p.y * 5.0 + r.y * 20.0);
        float f = fract(x) - 0.5 - (r.x - 0.5) * 0.42 - bend;
        float foot = -0.34 - n * 0.13;
        float thick = (0.085 + 0.085 * r.y) * (1.0 + 0.9 * exp(-max(p.y - foot, 0.0) * 7.0));
        float edge = thick - abs(f);
        vec3 haze = mix(vec3(0.07, 0.27, 0.29), vec3(0.015, 0.045, 0.065), depth);
        if (edge > 0.0 && r.y + 0.22 * n > 0.22) {
            float rough = noise3(vec2(f * 0.9 + id * 0.3, p.y * 0.32)).g;
            vec3 wood = haze * (0.70 + 0.75 * rough);
            // The side towards the moon is lit.
            wood += vec3(0.16, 0.46, 0.44) * smoothstep(0.055, 0.0, edge) * (0.15 + 0.5 * depth) * smoothstep(-0.3, 0.7, p.y) * step(0.0, f * (0.16 - p.x));
            color = mix(color, wood, smoothstep(0.0, 0.05, edge));
        }
        // Leaves hang from above.
        if (p.y > 0.0) {
            vec2 g = vec2(p.x + uPan.x * (0.08 + n * 0.10), p.y);
            float leaves = noise3(g * vec2(0.42, 0.50) + n * 0.31).r * 0.6 + noise3(g * 1.7 + n * 0.2).g * 0.4;
            float crown = p.y - 1.42 + 0.09 * n + leaves * 0.95 - 0.10 + 0.20 * abs(p.x - 0.16);
            color = mix(color, haze * (0.60 + 1.9 * leaves * leaves) + vec3(0.03, 0.10, 0.08) * leaves + vec3(0.06, 0.24, 0.16) * smoothstep(0.10, 0.0, crown) * leaves, smoothstep(-0.015, 0.045, crown));
        }
        // Mist lies between the trees.
        color = mix(color, vec3(0.12, 0.42, 0.44), (1.0 - depth) * 0.30 * smoothstep(0.35, -0.45, p.y));
        // The ground of this row, with ferns and grass.
        float grass = 0.045 * noise3(vec2(p.x * 1.6 + n * 0.3, 0.4)).r + 0.05 * abs(fract(p.x * (12.0 - n * 2.0) + sin(p.x * 9.0)) - 0.5) * hash1(floor(p.x * (12.0 - n * 2.0) + sin(p.x * 9.0)));
        float h = foot + 0.05 * sin(p.x * 1.7 + n * 2.0) + grass - p.y;
        float moss = noise3(vec2(p.x * 0.8 + uPan.x * 0.3, h * 1.7 + n * 0.3)).r;
        vec3 floor2 = mix(haze * 0.7, haze + vec3(0.03, 0.16, 0.10) * depth, moss * 1.4 * smoothstep(0.45, 0.0, h));
        color = mix(color, floor2, smoothstep(-0.004, 0.006, h));
    }
    float a = ray.x / -ray.y;
    float beam = smoothstep(0.42, 0.75, noise3(vec2(a * 0.80 + 0.2, uTime * 0.008)).r) * smoothstep(0.55, 0.10, abs(a + 0.06)) * smoothstep(-0.7, 0.9, p.y);
    color += vec3(0.35, 0.80, 0.72) * beam * 0.34;

    // Mushrooms on the forest floor.
    for (int i = 0; i < 8; i++) {
        float n = float(i);
        vec2 r = hash22(vec2(n, 4.0));
        float near = n / 7.0;
        float size = mix(0.085, 0.23, near) * (0.75 + 0.5 * r.y);
        vec2 at = vec2(fract(n * 0.382 + 0.12) * 3.1 - 1.55, mix(-0.46, -0.93, near));
        vec2 q = (p + uPan * (0.35 + near * 0.3) - at) / size;
        vec3 cool = mix(vec3(0.10, 0.75, 0.95), vec3(0.62, 0.35, 1.0), smoothstep(0.35, 0.75, r.x));
        if (r.x > 0.82) cool = vec3(1.0, 0.42, 0.62);
        vec2 g = q - vec2(0.0, 0.8);
        color += cool * exp(-dot(g, g) * 0.75) * 0.30 * (0.80 + 0.20 * sin(uTime * 1.2 + r.x * 30.0));
        color = mushroom(color, q, r.x);
    }

    // Fireflies wander and blink.
    for (int i = 0; i < 20; i++) {
        float n = float(i);
        vec2 r = hash22(vec2(n, 21.0));
        float t = uTime * (0.16 + 0.12 * r.x) + n * 7.0;
        vec2 at = vec2((fract(n * 0.618) - 0.5) * 3.0, -0.35 + 0.95 * r.y) + vec2(0.24 * sin(t * 1.9 + n) + 0.10 * sin(t * 4.3), 0.15 * cos(t * 2.3 + n * 2.0));
        vec2 q = p + uPan * (0.2 + 0.4 * r.x) - at;
        float blink = 0.12 + 0.88 * smoothstep(-0.65, 0.6, sin(uTime * (0.9 + r.y) + n * 2.4));
        float d = dot(q, q);
        color += (vec3(0.85, 1.0, 0.35) * 0.00055 / (d + 0.00045) + vec3(0.45, 0.75, 0.15) * exp(-d * 90.0) * 0.28) * blink * smoothstep(0.30, 0.05, sqrt(d));
    }
    // Spores drift up.
    vec2 q = p * 8.0 + vec2(0.4 * sin(p.y * 3.0 + uTime * 0.3), -uTime * 0.22);
    vec2 r = hash22(floor(q));
    color += vec3(0.45, 0.95, 0.90) * smoothstep(0.07, 0.0, length(fract(q) - 0.2 - r * 0.6)) * step(0.5, r.x) * (0.3 + 0.3 * sin(uTime * 1.5 + r.y * 40.0)) * smoothstep(0.7, -0.5, p.y);
    return vec4(color, 1.0);
}
