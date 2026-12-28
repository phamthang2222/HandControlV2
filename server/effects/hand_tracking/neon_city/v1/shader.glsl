// A street of neon signs in the rain, mirrored in the wet road.
vec3 street(vec2 p, float blur) {
    float up = clamp(p.y + 0.35, 0.0, 1.6);
    vec3 color = mix(vec3(0.42, 0.10, 0.42), vec3(0.03, 0.025, 0.12), smoothstep(0.0, 0.95, up));
    color += vec3(0.10, 0.20, 0.42) * exp(-length(p - vec2(0.0, -0.1)) * 2.2);
    // Towers at the end of the street.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        float wide = 0.17 + n * 0.06;
        float x = (p.x + uPan.x * (0.10 + n * 0.08)) / wide + n * 13.0;
        float id = floor(x);
        float top = 0.08 + 0.62 * hash1(id + n * 7.0) - n * 0.12;
        vec3 wall = mix(vec3(0.20, 0.09, 0.32), vec3(0.075, 0.045, 0.17), n);
        vec2 w = vec2(fract(x) * 5.0, p.y * 24.0);
        float lit = step(0.52, hash2(floor(w) + id * 9.0)) * step(0.22, fract(w.x)) * step(0.35, fract(w.y));
        vec3 lamp = mix(vec3(1.0, 0.68, 0.36), vec3(0.35, 0.85, 1.0), step(0.6, hash2(floor(w) + id)));
        wall += lamp * lit * mix(0.55, 0.12, blur) * (0.4 + 0.6 * hash2(floor(w) + 3.0));
        color = mix(color, wall, smoothstep(0.004, -0.004, p.y - top));
    }
    // The houses on both sides, in perspective: z is how far down the street.
    float side = p.x + uPan.x * 0.25;
    float wallX = abs(side);
    if (wallX > 0.16) {
        float z = 0.85 / wallX;
        vec2 w = vec2(z * 1.55, (p.y + 0.32) * z);
        float house = floor(w.x);
        float left = step(0.0, side);
        float seed = house + left * 23.0;
        float roof = 1.35 + 0.9 * hash1(seed + 0.4);
        float on = step(w.y, roof);
        float dim = 1.0 / (0.55 + z * 0.30);
        vec3 wall = mix(vec3(0.055, 0.035, 0.11), vec3(0.14, 0.07, 0.22), hash1(seed)) * dim * 1.5;
        vec2 g = vec2(fract(w.x) * 5.0, w.y * 7.0);
        vec2 cell = floor(g);
        vec2 f = fract(g);
        float pane = smoothstep(0.16, 0.22, f.x) * smoothstep(0.88, 0.82, f.x) * smoothstep(0.18, 0.26, f.y) * smoothstep(0.86, 0.78, f.y);
        float lit = step(0.55, hash2(cell + seed * 5.0));
        vec3 warm = mix(vec3(1.0, 0.62, 0.30), vec3(0.45, 0.75, 1.0), step(0.7, hash2(cell + seed)));
        wall += pane * (lit * warm * 0.62 * (0.5 + 0.5 * f.y) + 0.03) * dim;
        // Shop windows at street level.
        float ware = hash1(seed + 0.9);
        vec3 shop = ware < 0.3 ? vec3(1.0, 0.18, 0.55) : ware < 0.6 ? vec3(0.12, 0.62, 1.0) : ware < 0.8 ? vec3(1.0, 0.55, 0.15) : vec3(0.55, 0.22, 1.0);
        shop *= 0.45 + 0.75 * noise3(vec2(w.x * 1.3 + seed * 0.1, w.y * 0.6)).g;
        wall += shop * smoothstep(0.42, 0.34, w.y) * smoothstep(0.02, 0.08, w.y) * step(0.09, fract(w.x * 4.0)) * step(0.09, fract(w.y * 5.5 + 0.3)) * 0.85 * dim;
        // A tall sign that sticks out from each house.
        vec2 s = vec2(fract(w.x) - 0.5, w.y - 1.0 - 0.35 * hash1(seed + 0.2));
        vec2 box = abs(s) - vec2(0.11, 0.42);
        float edge = length(max(box, 0.0)) + min(max(box.x, box.y), 0.0);
        vec3 neon = hash1(seed + 0.6) > 0.5 ? vec3(1.0, 0.16, 0.58) : vec3(0.10, 0.85, 1.0);
        if (hash1(seed + 0.35) > 0.72) neon = vec3(1.0, 0.72, 0.18);
        float flicker = 0.88 + 0.12 * sin(uTime * 23.0 + seed) * step(0.8, hash1(floor(uTime * 3.0) + seed));
        float tube = smoothstep(0.022, 0.008, abs(edge + 0.02));
        // Strokes that look like letters from afar.
        vec2 glyph = vec2(s.x / 0.15 + 0.5, (s.y + 0.36) / 0.145);
        vec2 stroke = floor(vec2(glyph.x * 4.0, fract(glyph.y) * 5.0));
        float ink = step(0.42, hash2(stroke + floor(glyph.y) * 7.0 + seed * 3.0)) * step(edge, -0.045) * step(0.12, fract(glyph.y));
        wall = mix(wall, vec3(0.03, 0.01, 0.06), smoothstep(0.01, -0.01, edge) * 0.8);
        wall += neon * (tube * 1.5 + ink * 1.05 + exp(-max(edge, 0.0) * 7.0) * 0.42) * flicker;
        color = mix(color, wall, on);
        color += neon * exp(-max(edge, 0.0) * 4.0) * 0.10 * (1.0 - on);
        color = mix(color, vec3(0.42, 0.14, 0.46), smoothstep(1.6, 5.2, z) * 0.75 * on);
    }
    return color;
}

vec4 scene(vec2 p) {
    float road = -0.34;
    float down = road - p.y;
    vec3 color;
    if (down > 0.0) {
        // Puddles are smooth, the rest of the road smears the lights downwards.
        vec2 ground = vec2(p.x / (down + 0.12), 1.0 / (down + 0.12));
        float wet = smoothstep(0.40, 0.62, noise3(ground * 0.10).r);
        float rough = noise3(ground * vec2(0.9, 0.45)).g - 0.45;
        vec2 ring = fract(ground * 1.6) - 0.5;
        vec2 drop = hash22(floor(ground * 1.6));
        float age = fract(uTime * 1.3 + drop.x);
        float wave = sin((length(ring - (drop - 0.5) * 0.4) - age * 0.45) * 60.0) * exp(-abs(length(ring - (drop - 0.5) * 0.4) - age * 0.45) * 22.0) * (1.0 - age);
        float bump = rough * mix(0.16, 0.03, wet) + wave * 0.035;
        color = street(vec2(p.x + bump, road + down * 0.92 + bump * 0.8), 1.0) * 0.5;
        color += street(vec2(p.x - bump * 0.8, road + down * 1.12 + abs(rough) * 0.5), 1.0) * 0.38;
        color = color * mix(0.60, 1.0, wet) + vec3(0.012, 0.010, 0.035);
        // The line in the middle of the road.
        color += vec3(0.55, 0.45, 0.65) * smoothstep(0.035, 0.02, abs(ground.x + uPan.x * 2.0)) * step(0.45, fract(ground.y * 0.5 + 0.2)) * 0.22;
    } else {
        color = street(p, 0.0);
    }
    // Mist where the street ends.
    color += vec3(0.62, 0.24, 0.55) * exp(-abs(p.y - road) * 9.0) * exp(-abs(p.x + uPan.x * 0.25) * 2.2) * 0.55;
    // Rain in three depths.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        vec2 q = (p + uPan * (0.3 + n * 0.3)) * vec2(26.0 - n * 7.0, 2.3 - n * 0.45);
        q.x += p.y * 2.2;
        float column = floor(q.x);
        q.y += uTime * (4.4 + n * 1.1) + hash1(column + n * 40.0) * 20.0;
        float on = step(0.62, hash2(vec2(column, floor(q.y)) + n * 5.0));
        float line = smoothstep(0.11, 0.0, abs(fract(q.x) - 0.5)) * smoothstep(0.0, 0.5, fract(q.y)) * smoothstep(0.62, 0.55, fract(q.y));
        color += vec3(0.62, 0.72, 1.0) * line * on * (0.14 + n * 0.06);
    }
    return vec4(color / (1.0 + color * 0.18), 1.0);
}
