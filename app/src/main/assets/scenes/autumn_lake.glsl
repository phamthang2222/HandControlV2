// A mountain lake in autumn. Red and golden trees stand on the shore, and maple leaves drift by.
const float SHORE = -0.20;

vec3 shore(vec2 p, float mirrored) {
    vec2 far = p + uPan * 0.06;
    float up = clamp((p.y - SHORE) / 1.3, 0.0, 1.0);
    vec3 color = mix(vec3(1.0, 0.84, 0.62), vec3(0.42, 0.60, 0.80), smoothstep(0.05, 0.80, up));
    float d = length(far - vec2(-0.62, 0.30));
    color += vec3(1.0, 0.72, 0.38) * exp(-d * 2.1) * 0.42;
    float veil = clouds(far * vec2(0.10, 0.38) + vec2(uTime * 0.003, 0.1));
    color = mix(color, vec3(1.0, 0.92, 0.84), smoothstep(0.48, 0.72, veil) * 0.75);

    // Two mountains with snow on top.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        float x = p.x + uPan.x * (0.10 + 0.07 * n);
        float base = noise3(vec2(x * (0.10 + n * 0.02) + 0.11 + n * 0.42, 0.33 + n * 0.3)).r;
        float jag = noise3(vec2(x * 0.55 + n * 0.2, 0.8)).g;
        float h = SHORE + 0.06 - n * 0.10 + base * base * (2.3 - n * 0.9) + jag * 0.15 - p.y;
        vec2 fold = vec2(x * 0.42 + h * 0.22 + n * 0.3, h * 0.16);
        float lit = smoothstep(-0.05, 0.05, noise3(fold + vec2(0.022, 0.008)).r - noise3(fold).r);
        vec3 rock = mix(mix(vec3(0.42, 0.44, 0.60), vec3(0.90, 0.72, 0.64), lit), mix(vec3(0.33, 0.30, 0.40), vec3(0.80, 0.55, 0.38), lit), n);
        rock = mix(rock, vec3(0.98, 0.95, 0.96), smoothstep(0.20, 0.03, h + (jag - 0.5) * 0.25) * (0.45 + 0.5 * lit) * (1.0 - n));
        rock = mix(rock, vec3(0.96, 0.80, 0.66), smoothstep(0.05, 0.60, h) * 0.55);
        color = mix(color, rock, smoothstep(-0.006, 0.006, h));
    }

    // Rows of trees, from far to near. Each crown has its own color.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float cells = 9.5 - n * 2.4;
        float x = (p.x + uPan.x * (0.22 + n * 0.09)) * cells + n * 7.0;
        float tall = (0.12 + n * 0.02) * (1.0 + 1.3 * n * smoothstep(0.25, 1.5, abs(p.x)));
        float foot = SHORE + 0.05 - n * 0.022;
        for (int j = 0; j < 2; j++) {
            float shift = float(j) * 0.5;
            float id = floor(x + shift) + shift * 31.0;
            vec2 r = hash22(vec2(id, n * 5.0 + 1.0));
            float grow = tall * (0.75 + 0.7 * r.x);
            vec2 f = vec2((fract(x + shift) - 0.5) / cells * 2.0, p.y - foot);
            // A crown: round below, narrower above, with a ragged edge.
            float t = f.y / grow;
            vec2 leaf = vec2(p.x * 1.15 + id * 0.17, p.y * 1.15);
            vec3 clump = noise3(leaf);
            float ragged = clump.r * 0.55 + noise3(leaf * 3.1).g * 0.45;
            float wide = (0.95 / cells) * sqrt(max(1.0 - t * t, 0.0)) * (0.72 + 0.28 * smoothstep(-0.1, 0.35, t));
            float cover = smoothstep(-0.006, 0.010, wide - abs(f.x) + (ragged - 0.56) * 0.20) * step(-0.02, t) * step(t, 1.0);
            if (cover <= 0.0) continue;
            vec3 dark = mix(vec3(0.46, 0.07, 0.07), vec3(0.62, 0.24, 0.04), r.y);
            vec3 bright = mix(vec3(1.0, 0.36, 0.13), vec3(1.0, 0.80, 0.24), r.y);
            if (r.x > 0.84) { dark = vec3(0.10, 0.20, 0.13); bright = vec3(0.46, 0.55, 0.22); }
            // The sun is on the left.
            float round2 = -f.x / max(wide, 0.01) * 0.30 + t * 0.32;
            float light = clamp(0.30 + round2 + (clump.r - noise3(leaf + vec2(-0.016, 0.020)).r) * 2.6 + (ragged - 0.52) * 2.4, 0.0, 1.0);
            vec3 crown = mix(dark, bright, light);
            crown = mix(crown, vec3(0.98, 0.76, 0.55), (0.42 - 0.20 * n) * (1.0 - 0.4 * mirrored));
            color = mix(color, crown, cover);
        }
    }
    // A bank of grass.
    float bank = SHORE + 0.018 + 0.025 * noise3(vec2(p.x * 0.9 + uPan.x * 0.3, 0.5)).g;
    color = mix(color, mix(vec3(0.40, 0.22, 0.08), vec3(0.86, 0.58, 0.20), noise3(p * vec2(1.4, 5.0)).r), smoothstep(-0.004, 0.004, bank - p.y));
    return color;
}

// A maple leaf with five pointed lobes.
vec4 maple(vec2 q, float seed) {
    float a = abs(atan(q.x, q.y));
    float r = length(q);
    float lobe = min(min(abs(a), abs(a - 0.92) * 1.10 + 0.10), abs(a - 1.80) * 1.25 + 0.28);
    float edge = 1.0 - 1.15 * lobe + 0.07 * abs(fract(lobe * 7.0 + r * 1.5) - 0.5);
    edge = max(edge, 0.30) * smoothstep(3.14, 2.55, a);
    float cover = smoothstep(edge, edge - 0.09, r);
    float stem = smoothstep(0.045, 0.015, abs(q.x + 0.06 * q.y * q.y)) * step(-0.85, q.y) * step(q.y, 0.0);
    vec3 color = mix(vec3(0.86, 0.13, 0.05), vec3(1.0, 0.60, 0.12), clamp(seed + 0.5 * r - 0.3, 0.0, 1.0));
    color *= 0.78 + 0.32 * smoothstep(0.02, 0.10, lobe * r);
    return vec4(mix(vec3(0.45, 0.12, 0.05), color, cover), max(cover, stem));
}

vec4 scene(vec2 p) {
    float down = SHORE - p.y;
    vec3 color;
    if (down <= 0.0) {
        color = shore(p, 0.0);
    } else {
        // Still water with a breeze in places.
        vec2 water = vec2(p.x * 0.30, 0.34 / (down + 0.10));
        float ripple = noise3(water + vec2(0.0, uTime * 0.02)).r + noise3(water * 2.3 - vec2(0.02, uTime * 0.03)).g - 1.0;
        vec2 q = vec2(p.x + ripple * 0.075 * (0.2 + down), SHORE + down * 0.98 + ripple * 0.16 * (0.12 + down));
        color = shore(q, 1.0);
        float breeze = smoothstep(0.55, 0.80, noise3(vec2(p.x * 0.12 + uTime * 0.004, 0.10 / (down + 0.08))).g);
        color = mix(color * vec3(0.80, 0.80, 0.86), vec3(0.62, 0.72, 0.86), breeze * 0.40 + 0.06);
        color = mix(color, vec3(0.10, 0.17, 0.26), smoothstep(0.1, 1.0, down) * 0.55);
        color += vec3(1.0, 0.85, 0.60) * smoothstep(0.24, 0.46, ripple) * 0.30;
        // Leaves lie on the water.
        float z = 1.0 / (down + 0.16);
        vec2 g = vec2((p.x + uPan.x * 0.3) * z, z * 2.3) * 2.1 + vec2(uTime * 0.03, 0.0);
        vec2 r = hash22(floor(g));
        vec2 f = (fract(g) - 0.3 - r * 0.4) * turn(r.x * 30.0 + 0.2 * sin(uTime * 0.5 + r.y * 9.0)) * 6.5;
        if (r.y > 0.72) {
            vec4 leaf = maple(f, r.x);
            color = mix(color, leaf.rgb * 0.92, leaf.a * smoothstep(0.02, 0.12, down));
        }
    }
    // Mist on the shore.
    color = mix(color, vec3(1.0, 0.88, 0.74), exp(-abs(p.y - SHORE) * 16.0) * (0.25 + 0.35 * noise3(vec2(p.x * 0.2 + uTime * 0.006, 0.2)).r));

    // Leaves fall in three depths.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float cells = 3.4 - n * 0.95;
        vec2 q = (p + uPan * (0.3 + n * 0.3)) * cells;
        q += vec2(uTime * (0.16 + n * 0.05), uTime * (0.34 + n * 0.12));
        vec2 r = hash22(floor(q) + n * 31.0);
        if (r.x < 0.58 + 0.06 * n) continue;
        vec2 f = fract(q) - 0.5 - vec2(0.17 * sin(uTime * 0.9 + r.y * 30.0), 0.08 * cos(uTime * 0.7 + r.y * 20.0));
        f = turn(sin(uTime * 0.6 + r.y * 9.0) * 1.2 + r.y * 20.0) * f * 5.6;
        f.x /= 0.35 + 0.65 * abs(cos(uTime * 1.1 + r.y * 12.0));
        vec4 leaf = maple(f, r.y);
        color = mix(color, leaf.rgb * (0.88 + 0.08 * n), leaf.a);
    }
    return vec4(color, 1.0);
}
