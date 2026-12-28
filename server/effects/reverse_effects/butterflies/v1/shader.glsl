// Hundreds of butterflies circle the frame at dusk.
// One butterfly, seen from above. q.y points to its head. The wings are about 1 wide each.
vec4 butterfly(vec2 q, float flap, float seed) {
    // Wings that fold up get narrow.
    vec2 w = vec2(abs(q.x) / max(flap, 0.08), q.y);
    if (w.x > 1.15 || abs(q.y) > 1.1) return vec4(0.0);
    float r = length(w);
    float a = atan(w.y, w.x);
    // The upper wing reaches forwards and out, the lower one is rounder and has a tail.
    float upper = 1.04 * pow(max(cos((a - 0.62) * 1.32), 0.0), 0.62) * (1.0 - 0.10 * smoothstep(0.1, 0.5, a) * smoothstep(0.9, 0.5, a));
    float lower = 0.80 * pow(max(cos((a + 0.88) * 1.45), 0.0), 0.55) + 0.17 * exp(-(a + 1.18) * (a + 1.18) * 90.0);
    float edge = max(upper, lower) - r;
    float is_up = step(lower, upper);
    float cover = smoothstep(-0.015, 0.025, edge);
    // Blue morphos, orange monarchs, and pink and violet ones.
    vec3 inner = seed < 0.40 ? vec3(0.10, 0.42, 1.0) : seed < 0.68 ? vec3(1.0, 0.46, 0.08) : seed < 0.86 ? vec3(1.0, 0.36, 0.66) : vec3(0.62, 0.40, 1.0);
    vec3 outer = seed < 0.40 ? vec3(0.35, 0.92, 1.0) : seed < 0.68 ? vec3(1.0, 0.80, 0.28) : seed < 0.86 ? vec3(1.0, 0.78, 0.86) : vec3(0.85, 0.72, 1.0);
    vec3 color = mix(inner, outer, smoothstep(0.15, 0.85, r + 0.12 * sin(a * 9.0)));
    color *= 0.82 + 0.30 * flap;
    // Dark veins and a dark hem with pale dots.
    float vein = smoothstep(0.80, 1.0, cos((a - 0.10) * 17.0)) * smoothstep(0.12, 0.40, r);
    color *= 1.0 - 0.62 * vein;
    float hem = smoothstep(0.26, 0.12, edge);
    color = mix(color, vec3(0.045, 0.025, 0.075), hem * 0.94);
    float dots = smoothstep(0.42, 0.26, length(vec2(fract(a * 5.4) - 0.5, (edge - 0.085) * 9.0)));
    color = mix(color, mix(outer, vec3(1.0), 0.65), dots * 0.92);
    // An eye spot on the lower wing.
    float spot = length(w - vec2(0.40, -0.40));
    color = mix(color, vec3(0.06, 0.03, 0.10), smoothstep(0.125, 0.105, spot) * (1.0 - is_up) * 0.85);
    color = mix(color, outer, smoothstep(0.065, 0.045, spot) * (1.0 - is_up));
    // The body and the feelers.
    float body = length(vec2(q.x * 6.5, (q.y + 0.06) * 1.75)) - 0.72;
    color = mix(color, vec3(0.07, 0.04, 0.07), smoothstep(0.08, -0.05, body));
    float feeler = abs(abs(q.x) - 0.05 - 0.42 * (q.y - 0.32)) + max(abs(q.y - 0.50) - 0.19, 0.0);
    float line = smoothstep(0.035, 0.012, feeler);
    color = mix(color, vec3(0.07, 0.04, 0.07), line * (1.0 - cover));
    return vec4(color, max(max(cover, smoothstep(0.08, -0.05, body)), line));
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    vec2 center = frameCenter();
    vec3 seen = camera(p, 3.0);
    float light = luma(seen);
    // Dusk: violet above, rose and peach below, with the room in it.
    float haze = clouds(p * 0.20 + vec2(uTime * 0.004, 0.1));
    float up = p.y + (haze - 0.5) * 0.8;
    vec3 dusk = mix(vec3(0.98, 0.60, 0.50), vec3(0.62, 0.28, 0.58), smoothstep(-0.95, -0.05, up));
    dusk = mix(dusk, vec3(0.12, 0.12, 0.42), smoothstep(-0.10, 0.90, up));
    vec3 color = dusk * (0.34 + 0.84 * light);
    color = mix(color, seen, 0.18);
    color += vec3(1.0, 0.65, 0.55) * smoothstep(0.50, 0.80, haze) * 0.12;
    color += vec3(1.0, 0.62, 0.72) * exp(-max(d, 0.0) * 5.5) * 0.24;

    // Soft lights behind them.
    vec2 g = p * 4.2 + vec2(uTime * 0.04, -uTime * 0.07);
    vec2 b = hash22(floor(g) + 3.0);
    float spot = length(fract(g) - 0.32 - b * 0.36);
    float size = 0.14 + 0.16 * b.x;
    color += mix(vec3(1.0, 0.72, 0.45), vec3(0.85, 0.60, 1.0), b.y) * smoothstep(size, size * 0.80, spot) * 0.13 * step(0.40, b.x);

    // Five rings of butterflies fly around the frame, the small ones further away.
    vec2 q = p - center;
    for (int i = 0; i < 5; i++) {
        float n = float(i);
        float cells = 9.4 - n * 1.55;
        float way = mod(n, 2.0) < 0.5 ? 1.0 : -1.0;
        // The swarm turns as a whole. Each cell of it holds one butterfly.
        float spin = way * uTime * (0.060 + 0.012 * n) + n * 1.3;
        vec2 s = turn(spin) * q * cells + n * 7.3;
        vec2 id = floor(s);
        vec2 r = hash22(id + n * 29.0);
        if (r.x > 0.50 + 0.05 * n) continue;
        float t = uTime * (0.8 + 0.7 * r.y) + r.x * 40.0;
        vec2 f = fract(s) - 0.5 - vec2(0.13 * sin(t), 0.13 * cos(t * 0.8 + r.y * 9.0));
        vec2 at = turn(-spin) * (id + 0.5 - n * 7.3) / cells + center;
        // They keep clear of the frame.
        if (dot(f, f) > 0.14) continue;
        float room = smoothstep(0.02, 0.10 + 0.02 * n, frameDistance(at));
        if (room <= 0.0) continue;
        // Each one heads along its circle, a little to the side.
        vec2 out2 = turn(spin) * normalize(at - center + 1e-4);
        vec2 head = way * vec2(out2.y, -out2.x);
        head = turn((r.y - 0.5) * 1.5 + 0.35 * sin(t * 0.9)) * head;
        vec2 local = vec2(dot(f, vec2(head.y, -head.x)), dot(f, head)) / (0.25 + 0.06 * r.y) / room;
        float flap = 0.24 + 0.76 * abs(sin(uTime * (4.2 + 2.0 * r.y) + r.x * 50.0));
        float seed = hash2(id + n * 3.0 + 0.7);
        // A shadow below the near ones.
        color *= 1.0 - 0.26 * smoothstep(1.0, 0.2, length((local - vec2(0.25, -0.30)) * vec2(1.0 / flap, 1.0) * 0.85)) * n * 0.25;
        vec4 fly = butterfly(local, flap, seed);
        vec3 far = mix(dusk * 0.9, vec3(1.0), 0.12);
        color = mix(color, mix(far, fly.rgb, 0.42 + 0.145 * n), fly.a * smoothstep(0.15, 0.45, room));
    }
    // Dust of their wings glitters.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 m = turn(uTime * 0.05 * (1.0 - 2.0 * n)) * q * (15.0 - n * 6.0) + n * 4.0;
        vec2 r = hash22(floor(m) + n * 13.0);
        vec2 f = abs(fract(m) - 0.25 - r * 0.5);
        color += mix(vec3(1.0, 0.86, 0.55), vec3(0.75, 0.80, 1.0), r.y) * (0.0020 / (f.x * f.y * 6.0 + dot(f, f) * 1.6 + 0.0020)) * smoothstep(0.24, 0.0, length(f)) * step(0.62, r.x) * pow(0.5 + 0.5 * sin(uTime * 2.2 + r.y * 50.0), 3.0) * 0.85;
    }
    return vec4(color, 0.95);
}
