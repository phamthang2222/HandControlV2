// Cherry branches in front of a full moon, with petals drifting down.
vec3 blossom(vec3 under, vec2 q, float seed, float haze) {
    float a = atan(q.x, q.y) + seed * 6.0;
    float r = length(q);
    // Five petals, each with a small notch at the tip.
    float s = abs(fract(a / (2.0 * PI) * 5.0) - 0.5) * 2.0;
    float edge = 0.62 + 0.38 * sqrt(s) - 0.17 * smoothstep(0.82, 1.0, s);
    float cover = smoothstep(edge, edge - 0.10, r);
    vec3 pink = mix(vec3(0.93, 0.38, 0.58), vec3(1.0, 0.84, 0.90), smoothstep(0.05, 0.75, r));
    pink *= 0.80 + 0.20 * s;
    pink = mix(pink, vec3(0.75, 0.15, 0.35), smoothstep(0.24, 0.10, r));
    float stamen = smoothstep(0.07, 0.02, abs(r - 0.33)) * smoothstep(0.55, 0.9, cos(a * 10.0));
    pink = mix(pink, vec3(1.0, 0.88, 0.45), stamen);
    return mix(under, mix(pink, vec3(0.50, 0.42, 0.72), haze), cover);
}

vec4 scene(vec2 p) {
    vec2 far = p + uPan * 0.08;
    vec2 moon = vec2(0.32, 0.22);
    float up = clamp(p.y * 0.42 + 0.5, 0.0, 1.0);
    vec3 color = mix(vec3(0.42, 0.28, 0.55), vec3(0.045, 0.055, 0.21), smoothstep(0.12, 0.95, up));
    color += stars(far, 11.0, 0.35) * smoothstep(0.4, 0.8, up) * 0.7;
    vec2 m = far - moon;
    float r = length(m) / 0.60;
    float maria = clouds(m * 0.42 + 0.15);
    vec3 disc = mix(vec3(1.0, 0.95, 0.84), vec3(0.80, 0.72, 0.76), smoothstep(0.42, 0.68, maria));
    disc *= 0.80 + 0.20 * sqrt(max(0.0, 1.0 - r * r));
    color += vec3(0.95, 0.70, 0.75) * exp(-max(r - 1.0, 0.0) * 2.6) * 0.42;
    color = mix(color, disc, smoothstep(1.008, 0.992, r));
    // Thin clouds cross the moon.
    float veil = smoothstep(0.48, 0.78, clouds(far * vec2(0.12, 0.55) + vec2(uTime * 0.006, 0.3)));
    color = mix(color, vec3(0.62, 0.45, 0.68), veil * 0.55);

    // Misty hills.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float x = p.x + uPan.x * (0.14 + n * 0.09);
        float top = -0.42 - n * 0.2 + 0.75 * (noise3(vec2(x * (0.10 + n * 0.03) + n * 0.37 + 0.2, 0.15 + n * 0.27)).r - 0.42);
        float h = top - p.y;
        vec3 hill = mix(vec3(0.33, 0.24, 0.50), vec3(0.09, 0.07, 0.22), n / 2.0);
        hill = mix(hill, vec3(0.56, 0.38, 0.62), smoothstep(0.02, 0.42, h) * 0.55);
        color = mix(color, hill, smoothstep(-0.006, 0.006, h));
    }

    // Two branches: one behind and hazy, one in front.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 q = p + uPan * (0.3 + n * 0.3);
        q.y += 0.012 * sin(uTime * 0.7 + q.x * 1.5 + n) * (1.6 - q.x);
        if (i == 0) q = vec2(-q.x * 1.25 + 0.1, q.y * 1.25 - 0.18);
        float bend = 0.10 * sin(q.x * 3.1 + n) + 0.05 * sin(q.x * 7.3);
        float main = abs(q.y - (0.62 - 0.30 * (q.x + 1.6) * 0.55 + bend));
        float thick = 0.050 * smoothstep(1.15, -1.7, q.x) + 0.004;
        float bark = main - thick;
        bark = min(bark, segment(q, vec2(-0.75, 0.42), vec2(-0.25, 0.86)) - 0.013);
        bark = min(bark, segment(q, vec2(-0.25, 0.86), vec2(0.12, 0.93)) - 0.008);
        bark = min(bark, segment(q, vec2(-0.38, 0.44), vec2(-0.12, 0.05)) - 0.011);
        bark = min(bark, segment(q, vec2(-0.12, 0.05), vec2(0.10, -0.12)) - 0.007);
        bark = min(bark, segment(q, vec2(-1.15, 0.62), vec2(-0.98, 0.10)) - 0.012);
        bark = min(bark, segment(q, vec2(-0.98, 0.10), vec2(-0.80, -0.22)) - 0.007);
        bark = min(bark, segment(q, vec2(0.28, 0.36), vec2(0.66, 0.56)) - 0.008);
        float grain = noise3(q * vec2(0.8, 3.0)).g;
        vec3 wood = mix(vec3(0.11, 0.055, 0.10), vec3(0.42, 0.24, 0.30), smoothstep(0.35, 0.75, grain) * 0.6);
        float haze = 0.62 * (1.0 - n);
        color = mix(color, mix(wood, vec3(0.42, 0.32, 0.60), haze), smoothstep(0.006, -0.004, bark));

        // Blossoms crowd around the wood. Two grids, so that they overlap.
        for (int j = 0; j < 2; j++) {
            float k = float(j);
            float cells = 7.0 - k * 1.5;
            vec2 g = q * cells + k * 0.5 + n * 3.0;
            vec2 id = floor(g);
            vec2 rnd = hash22(id + k * 17.0 + n * 5.0);
            vec2 at = (id + 0.32 + rnd * 0.36 - k * 0.5 - n * 3.0) / cells;
            float wood2 = abs(at.y - (0.62 - 0.165 * (at.x + 1.6) + 0.10 * sin(at.x * 3.1 + n) + 0.05 * sin(at.x * 7.3)));
            wood2 = min(wood2, segment(at, vec2(-0.75, 0.42), vec2(-0.25, 0.86)));
            wood2 = min(wood2, segment(at, vec2(-0.25, 0.86), vec2(0.12, 0.93)));
            wood2 = min(wood2, segment(at, vec2(-0.38, 0.44), vec2(-0.12, 0.05)));
            wood2 = min(wood2, segment(at, vec2(-0.12, 0.05), vec2(0.10, -0.12)));
            wood2 = min(wood2, segment(at, vec2(-1.15, 0.62), vec2(-0.98, 0.10)));
            wood2 = min(wood2, segment(at, vec2(-0.98, 0.10), vec2(-0.80, -0.22)));
            wood2 = min(wood2, segment(at, vec2(0.28, 0.36), vec2(0.66, 0.56)));
            float on = step(wood2, 0.055 + 0.085 * hash2(id + 3.7));
            float size = (0.36 + 0.14 * rnd.y);
            vec2 f = (q - at) * cells / size;
            f.y *= 1.0 + 0.45 * rnd.x;
            if (on > 0.5) color = blossom(color, f, rnd.x + rnd.y, haze);
        }
    }

    // Falling petals in three depths.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float cells = 4.6 - n * 1.2;
        vec2 q = (p + uPan * (0.3 + n * 0.3)) * cells;
        q += vec2(uTime * (0.35 + n * 0.1), uTime * (0.42 + n * 0.16));
        vec2 id = floor(q);
        vec2 rnd = hash22(id + n * 31.0);
        if (rnd.x < 0.55) continue;
        vec2 f = fract(q) - 0.5 - vec2(0.18 * sin(uTime * 1.1 + rnd.y * 30.0), 0.1 * cos(uTime * 0.8 + rnd.y * 20.0));
        f = turn(uTime * (0.6 + rnd.y) + rnd.y * 20.0) * f * 7.5;
        f.x /= 0.35 + 0.65 * abs(sin(uTime * 1.4 + rnd.y * 12.0));
        float petal = length(vec2(f.x * 1.45, f.y + 0.25 * abs(f.x))) - 0.62;
        vec3 pink = mix(vec3(1.0, 0.86, 0.91), vec3(0.96, 0.55, 0.70), clamp(0.5 - f.y, 0.0, 1.0));
        color = mix(color, pink, smoothstep(0.12, -0.06 - 0.0 * n, petal) * 0.95);
    }
    return vec4(color, 1.0);
}
