// A stained glass window with rings of petals around the frame. Light wanders over it.
vec3 pane(float n) {
    n = fract(n) * 6.0;
    if (n < 1.0) return vec3(0.03, 0.12, 0.42);
    if (n < 2.0) return vec3(0.03, 0.34, 0.46);
    if (n < 3.0) return vec3(0.24, 0.06, 0.36);
    if (n < 4.0) return vec3(0.56, 0.06, 0.12);
    if (n < 5.0) return vec3(0.82, 0.46, 0.10);
    return vec3(0.05, 0.36, 0.26);
}

vec4 scene(vec2 p) {
    vec2 center = frameCenter();
    vec2 q = p - center;
    float a = atan(q.y, q.x);
    float lead = 1.0;
    float id;
    // The first rings follow the frame, so they change shape with the hands.
    float near = openDistance(p);
    if (near < 0.055) {
        float n = 32.0;
        float s = a / (2.0 * PI) * n;
        lead = (0.5 - abs(fract(s) - 0.5)) * length(q) * 2.0 * PI / n;
        lead = min(lead, min(near, 0.055 - near));
        id = mod(floor(s), 2.0) < 0.5 ? 0.72 : 0.55;
    } else if (near < 0.26) {
        // Pointed petals, with panes between their tips.
        float n = 16.0;
        float s = a / (2.0 * PI) * n;
        float f = abs(fract(s) - 0.5) * 2.0;
        float h = (near - 0.055) / 0.205;
        float petal = 1.0 - pow(f, 1.7) - h;
        float scale = min(length(q) * 2.0 * PI / n, 0.205) * 0.40;
        lead = min(abs(petal) * scale, min(near - 0.055, 0.26 - near));
        if (petal > 0.0) {
            float inner = 1.0 - pow(f, 1.7) * 1.9 - h * 1.75;
            lead = min(lead, abs(inner) * scale * 0.8);
            id = inner > 0.0 ? 0.74 : mod(floor(s), 2.0) < 0.5 ? 0.58 : 0.42;
        } else {
            lead = min(lead, (1.0 - f) * length(q) * PI / n);
            id = 0.05;
        }
    } else {
        // Beyond them, panes of all shapes.
        vec2 g = p * 5.2;
        vec2 cell = floor(g), f = fract(g);
        float best = 9.0;
        vec2 closest = vec2(0.0), where = vec2(0.0);
        for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
            vec2 o = vec2(float(x), float(y));
            vec2 r = o + 0.18 + 0.64 * hash22(cell + o) - f;
            float m = dot(r, r);
            if (m < best) { best = m; closest = r; where = cell + o; }
        }
        float edge = 9.0;
        for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
            vec2 o = vec2(float(x), float(y));
            vec2 r = o + 0.18 + 0.64 * hash22(cell + o) - f;
            vec2 e = r - closest;
            if (dot(e, e) > 0.0001) edge = min(edge, dot(0.5 * (closest + r), normalize(e)));
        }
        lead = min(edge / 5.2, near - 0.26);
        // Mostly blues and violets, with single warm panes.
        float pick = hash2(where + 0.5);
        float zone = noise3(where * 0.045).r;
        id = pick > 0.90 ? 0.74 : pick > 0.82 ? 0.58 : fract(0.02 + 0.44 * smoothstep(0.25, 0.75, zone * 0.7 + pick * 0.35));
    }
    vec3 glass = pane(id);
    // Uneven, hand-made glass.
    float streak = noise3(p * vec2(1.1, 0.5) + id * 3.0).r;
    float bubbles = noise3(p * 2.7 + id).g;
    vec2 bump = vec2(streak - 0.45, bubbles - 0.45) * 0.045;
    float seen = luma(camera(p + bump, 2.6));
    glass *= 0.45 + 1.25 * streak + 0.25 * bubbles;
    glass *= 0.42 + 1.15 * seen;
    // Sunlight falls through from behind.
    vec2 sun = vec2(0.32 * sin(uTime * 0.23), 0.75 + 0.15 * cos(uTime * 0.19));
    float shine = exp(-length((p - sun) * vec2(1.25, 0.8)) * 1.5);
    float ray = noise3(normalize(p - sun + 1e-4) * 0.42 + uTime * 0.006).r;
    glass *= 0.85 + 1.2 * shine + 0.9 * smoothstep(0.4, 0.75, ray) * shine * 2.0;
    glass += glass * exp(-max(near, 0.0) * 7.0) * 0.55;
    glass = glass * 1.25 / (1.0 + glass * 0.75);
    glass *= smoothstep(-0.004, 0.030, lead) * 0.45 + 0.55;

    // Rounded lead between the panes.
    float wide = 0.0072;
    float bar = smoothstep(wide, wide - 0.0025, lead);
    float round2 = clamp(lead / wide, 0.0, 1.0);
    vec3 metal = mix(vec3(0.20, 0.19, 0.22), vec3(0.035, 0.03, 0.045), round2) + vec3(0.5, 0.42, 0.30) * shine * (1.0 - round2) * 0.35;
    vec3 color = mix(glass, metal, bar);
    return vec4(color, 0.97);
}
