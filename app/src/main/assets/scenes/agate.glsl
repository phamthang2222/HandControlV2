// A slice of agate: bands of stone grow around the frame, with crystals inside and veins of gold.
vec3 stone(float t) {
    // Teal, cream, rose and a deep blue follow each other.
    vec3 color = mix(vec3(0.02, 0.14, 0.24), vec3(0.04, 0.42, 0.46), smoothstep(0.00, 0.22, t));
    color = mix(color, vec3(0.52, 0.80, 0.76), smoothstep(0.20, 0.36, t));
    color = mix(color, vec3(0.98, 0.93, 0.86), smoothstep(0.34, 0.47, t));
    color = mix(color, vec3(0.92, 0.60, 0.58), smoothstep(0.50, 0.66, t));
    color = mix(color, vec3(0.44, 0.17, 0.36), smoothstep(0.66, 0.82, t));
    return mix(color, vec3(0.02, 0.14, 0.24), smoothstep(0.84, 1.0, t));
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    float open = openDistance(p);
    vec2 q = p - frameCenter();
    // The stone still flows a little.
    vec3 slow = noise3(p * 0.21 + vec2(uTime * 0.0035, -uTime * 0.0025) + 0.2);
    vec3 fine = noise3(p * 0.72 + slow.rg * 0.30);
    float bend = (slow.r - 0.48) * 0.62 + (slow.g - 0.54) * 0.30 + (fine.r - 0.48) * 0.085;
    float round2 = mix(length(q) - 0.05, open, uPresence * smoothstep(0.75, 0.1, open));
    float h = max(round2, 0.0) + bend * smoothstep(0.0, 0.22, round2);

    // Wide bands of color, and thin growth lines within them.
    float t = h * 1.45 - uTime * 0.012;
    vec3 color = stone(fract(t));
    float lines = sin(h * 145.0 + fine.g * 5.0) * 0.5 + 0.5;
    float lines2 = sin(h * 61.0 + slow.b * 9.0) * 0.5 + 0.5;
    color *= 0.84 + 0.13 * lines + 0.11 * lines2;
    color = mix(color, vec3(1.0, 0.97, 0.93), smoothstep(0.90, 1.0, lines2) * 0.30);
    // The room shines through the clear parts of the stone.
    vec3 seen = camera(p + (slow.rg - 0.5) * 0.05, 2.2);
    float light = luma(seen);
    color *= 0.42 + 0.95 * light;
    color = mix(color, seen * (0.4 + color), 0.20);

    // Gold fills the seams between the bands, and cracks that run across them.
    float seam = abs(fract(t + 0.5) - 0.5) / 1.45;
    float seam2 = abs(fract(t + 0.02) - 0.5) / 1.45;
    float crack = abs(noise3(p * 0.31 + 0.6).b + (fine.b - 0.39) * 0.16 - 0.36);
    float gold = smoothstep(0.0125, 0.0055, seam + (fine.b - 0.39) * 0.010);
    gold = max(gold, smoothstep(0.0055, 0.0020, seam2) * 0.85);
    gold = max(gold, smoothstep(0.013, 0.005, crack) * smoothstep(0.30, 0.50, slow.b + 0.12));
    float metal = 0.62 + 0.55 * noise3(p * 1.7 + 0.1).r + 0.35 * sin(p.x * 9.0 - p.y * 7.0 + uTime * 0.8);
    vec3 shine = mix(vec3(0.55, 0.29, 0.07), vec3(1.0, 0.88, 0.55), clamp(metal, 0.0, 1.0));
    color *= 1.0 - 0.35 * smoothstep(0.030, 0.010, min(seam, seam2 + 0.008));
    color = mix(color, shine, gold);

    // A crust of quartz crystals lines the hollow.
    float hollow = max(round2, 0.0) + bend * 0.30;
    float crust = smoothstep(0.110, 0.085, hollow + (fine.g - 0.5) * 0.05) * smoothstep(-0.01, 0.01, max(d, round2 - 0.05 * (1.0 - uPresence)));
    if (crust > 0.0) {
        float a = atan(q.y, q.x);
        vec2 g = vec2(a * 15.0 + slow.r * 2.0, hollow * 30.0);
        g.x += 0.5 * mod(floor(g.y), 2.0);
        vec2 id = floor(g);
        vec2 r = hash22(id);
        vec2 f = fract(g) - 0.5;
        // Each crystal has a few faces that catch the light in turn.
        float face = step(0.0, f.x + (r.x - 0.5) * 0.5) + 2.0 * step(0.0, f.y - abs(f.x) * 0.8 + (r.y - 0.5) * 0.5);
        float glint = hash2(id + face * 7.0);
        vec3 quartz = mix(vec3(0.46, 0.30, 0.66), vec3(0.96, 0.90, 1.0), glint * 0.75 + 0.20 * r.y);
        quartz *= 0.62 + 0.62 * light;
        quartz += vec3(1.0) * pow(0.5 + 0.5 * sin(uTime * 1.3 + glint * 40.0), 14.0) * 0.55;
        quartz *= 1.0 - 0.30 * smoothstep(0.40, 0.5, max(abs(f.x), abs(f.y)));
        // With no frame, the hollow goes on into the dark.
        quartz = mix(quartz, vec3(0.07, 0.03, 0.14), smoothstep(0.115, 0.045, length(q)) * (1.0 - uPresence));
        color = mix(color, quartz, crust);
    }
    // Polished: a soft reflection moves over it, and gold dust sparkles.
    float gloss = smoothstep(0.62, 0.92, noise3(p * vec2(0.16, 0.34) + vec2(uTime * 0.012, 0.3)).g);
    color += vec3(0.85, 0.92, 1.0) * gloss * 0.13;
    vec2 cell = floor(p * 110.0);
    float dust = step(0.990, hash2(cell)) * pow(0.5 + 0.5 * sin(uTime * 2.0 + hash2(cell + 3.0) * 40.0), 6.0);
    color += vec3(1.0, 0.82, 0.45) * dust * smoothstep(0.5, 0.1, length(fract(p * 110.0) - 0.5)) * 0.95;
    return vec4(color, 0.95);
}
