// The room written in falling green signs.
// A sign made of strokes on a grid. Both halves are the same, which makes it look like writing.
// It also keeps chance from drawing a sign that means something bad.
float sign2(vec2 f, float seed) {
    vec2 g = vec2(f.x * 1.42 - 0.21, f.y * 1.24 - 0.12);
    if (g.x < 0.0 || g.x > 1.0 || g.y < 0.0 || g.y > 1.0) return 0.0;
    g.x = abs(g.x - 0.5) * 1.6 + 0.1;
    vec2 q = g * vec2(3.0, 4.0);
    vec2 id = floor(q);
    vec2 r = fract(q);
    // Strokes along the lines of the grid.
    float across = step(0.46, hash2(vec2(id.x, floor(q.y + 0.5)) + seed * 91.0)) * smoothstep(0.24, 0.12, abs(fract(q.y + 0.5) - 0.5));
    float up = step(0.52, hash2(vec2(floor(q.x + 0.5), id.y) + seed * 57.0 + 7.0)) * smoothstep(0.20, 0.10, abs(fract(q.x + 0.5) - 0.5));
    float dot2 = step(0.90, hash2(id + seed * 31.0)) * smoothstep(0.34, 0.22, length(r - 0.5));
    return max(max(across, up), dot2);
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    // Signs near the frame bend away from it, like water around a stone.
    vec2 q = p - frameCenter();
    float push = 0.055 * exp(-max(d, 0.0) * 9.0) * uPresence;
    vec2 at = p - normalize(q + 1e-4) * push;

    vec3 seen = camera(p, 1.6);
    float light = luma(seen);
    float bright = 0.16 + 0.84 * smoothstep(0.06, 0.86, light);
    vec3 color = mix(vec3(0.002, 0.016, 0.014), vec3(0.01, 0.14, 0.09), bright);

    // Three curtains of signs: a small and dim one far behind, the one that shows the room, a large one in front.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float cells = i == 0 ? 33.0 : i == 1 ? 22.0 : 9.0;
        vec2 g = at * cells * vec2(1.25, 1.0) + vec2(n * 17.0, 0.0);
        float column = floor(g.x);
        vec2 r = hash22(vec2(column, n * 7.0 + 1.0));
        if ((i == 2 && r.y < 0.72) || (i == 0 && r.y < 0.35)) continue;
        float row = floor(g.y);
        // Each column has drops that fall at their own speed, with a long tail above.
        float speed = (0.24 + 0.30 * r.x) * (i == 2 ? 1.5 : 1.0);
        float long2 = 1.05 + 0.75 * r.y;
        float y = (row + 0.5) / cells;
        float fall = fract((y / long2) + uTime * speed / long2 + r.x * 7.0);
        float tail = exp(-fall * 4.2);
        float head = smoothstep(1.35 / cells / long2, 0.55 / cells / long2, fall);
        // Signs change now and then, the ones near the head all the time.
        float beat = floor(uTime * (1.2 + 5.0 * step(fall, 0.10)) + hash2(vec2(column, row)) * 9.0);
        float ink = sign2(fract(g), hash2(vec2(column + beat * 3.1, row + n * 41.0)));
        float show = i == 1 ? bright * (0.34 + 0.95 * tail) + tail * 0.22 : i == 0 ? tail * 0.26 : tail * 0.42;
        vec3 tone = mix(vec3(0.04, 0.78, 0.36), vec3(0.42, 1.0, 0.62), clamp(show, 0.0, 1.0));
        // A few columns are blue, which keeps the green from being flat.
        tone = mix(tone, vec3(0.20, 0.82, 0.95), step(0.86, r.x) * 0.75);
        color += tone * ink * show * (i == 2 ? 0.75 : 1.12);
        color += vec3(0.75, 1.0, 0.86) * ink * head * (i == 1 ? 1.0 : 0.55);
        color += vec3(0.08, 0.85, 0.42) * head * exp(-dot(fract(g) - 0.5, fract(g) - 0.5) * 6.0) * 0.30;
    }
    // Outlines keep faces readable.
    float e = 0.006;
    float edge = abs(luma(camera(p + vec2(e, 0.0), 1.4)) - luma(camera(p - vec2(e, 0.0), 1.4)));
    color += vec3(0.10, 0.72, 0.40) * smoothstep(0.05, 0.30, edge) * 0.55;
    // A ripple of light leaves the frame.
    float wave = fract(max(d, 0.0) * 0.75 * uPresence + (1.0 - uPresence) * length(q) * 0.75 - uTime * 0.22);
    color *= 1.0 + 0.85 * smoothstep(0.80, 0.98, wave) * smoothstep(1.0, 0.98, wave);
    color += vec3(0.10, 0.95, 0.45) * exp(-max(d, 0.0) * 17.0) * 0.36;
    // Darker towards the corners, as on an old screen.
    color *= 1.0 - 0.34 * smoothstep(0.55, 1.15, length(p * vec2(1.1, 0.95)));
    return vec4(color, 0.95);
}
