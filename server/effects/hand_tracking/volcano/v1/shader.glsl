// A volcano erupts at night above a field of cooling lava.
const vec2 CRATER = vec2(0.10, 0.22);

vec4 scene(vec2 p) {
    vec2 far = p + uPan * 0.08;
    float up = clamp((p.y + 0.35) * 0.75, 0.0, 1.0);
    vec3 color = mix(vec3(0.42, 0.13, 0.12), vec3(0.035, 0.03, 0.11), smoothstep(0.0, 0.75, up));
    color += stars(far, 12.0, 0.35) * smoothstep(0.35, 0.8, up) * 0.6;

    // The eruption pulses.
    float pulse = 0.82 + 0.18 * sin(uTime * 1.7) * sin(uTime * 0.6 + 1.0);
    vec2 s = far - CRATER;
    float high = max(s.y, 0.0);
    // The smoke bends with the wind and gets wider as it rises.
    vec2 w = vec2(s.x - 0.42 * high * high, s.y);
    float wide = 0.12 + 0.72 * high;
    vec2 roll = vec2(w.x * 0.34, w.y * 0.30 - uTime * 0.018);
    float puff = clouds(roll);
    float above = clouds(roll + vec2(0.018, -0.026));
    float smoke = smoothstep(0.95, 0.35, abs(w.x) / wide + (0.48 - puff) * 1.7) * smoothstep(-0.02, 0.10, s.y);
    float lit = clamp(0.40 + (above - puff) * 5.0, 0.0, 1.0);
    vec3 ash = mix(vec3(0.085, 0.05, 0.10), vec3(0.34, 0.20, 0.25), lit);
    ash += vec3(1.0, 0.30, 0.07) * (0.35 + lit) * exp(-high * 2.5) * 0.85 * pulse;
    color = mix(color, ash, smoke * 0.94);
    // Now and then, lightning runs through the smoke.
    float strike = floor(uTime * 0.7);
    float flash = step(0.45, hash1(strike)) * exp(-fract(uTime * 0.7) * 7.0);
    float bolt = w.x - (hash1(strike + 0.3) - 0.5) * 0.35 * high * 2.0 - (noise3(vec2(s.y * 0.75, strike * 0.17)).r - 0.48) * 0.55;
    color += vec3(0.62, 0.60, 1.0) * (0.0035 / (abs(bolt) + 0.0035) + 0.16 * smoke) * flash * smoothstep(0.12, 0.25, s.y) * smoothstep(0.85, 0.55, s.y);

    // Hills behind, then the mountain itself.
    float ridge = -0.44 + 0.34 * noise3(vec2(p.x * 0.16 + uPan.x * 0.02 + 0.3, 0.6)).r;
    color = mix(color, vec3(0.13, 0.055, 0.10), smoothstep(-0.006, 0.006, ridge - p.y));
    float a = abs(s.x);
    float rough = noise3(vec2(s.x * 0.8 + 0.2, 0.4)).g - 0.5;
    float side = 0.22 * exp(-max(a - 0.09, 0.0) * 3.4) + 0.80 * exp(-max(a - 0.09, 0.0) * 0.95) - 1.02;
    float h = side * 0.98 + rough * 0.09 * smoothstep(0.05, 0.5, a) - 0.02 * smoothstep(0.09, 0.02, a) - s.y;
    if (h > -0.02) {
        // Gullies run down from the crater.
        float fan = s.x / (0.16 + max(-s.y, 0.0) * 1.35);
        vec2 slope = vec2(fan * 0.62 + 0.13, s.y * 0.16);
        float gully = noise3(slope).r;
        float light = clamp(0.5 + (gully - noise3(slope + vec2(0.02, 0.0)).r) * 5.0, 0.0, 1.0);
        vec3 rock = mix(vec3(0.045, 0.025, 0.055), vec3(0.24, 0.11, 0.13), light);
        rock += vec3(1.0, 0.22, 0.04) * exp(-length(s * vec2(1.0, 0.8)) * 4.2) * 0.55 * pulse;
        // Three streams of lava.
        float depth = max(-s.y, 0.0);
        float flow = 0.0;
        float glow = 0.0;
        for (int i = 0; i < 3; i++) {
            float n = float(i);
            float path = (n - 1.0) * (0.05 + 0.42 * depth) + (noise3(vec2(depth * 0.42 + n * 0.31, n * 0.27)).r - 0.48) * 0.62 * smoothstep(0.0, 0.3, depth);
            float x = abs(s.x - path);
            float thick = 0.022 + 0.030 * depth;
            float end = smoothstep(0.92 - n * 0.16, 0.45 - n * 0.1, depth);
            flow = max(flow, smoothstep(thick, thick * 0.4, x) * end);
            glow += exp(-x / thick * 0.55) * end;
        }
        float crust = noise3(vec2(s.x * 1.8, s.y * 0.55 + uTime * 0.05)).g;
        vec3 lava = mix(vec3(0.90, 0.13, 0.02), vec3(1.0, 0.78, 0.28), smoothstep(0.40, 0.72, crust));
        rock += vec3(1.0, 0.24, 0.04) * glow * 0.30;
        rock = mix(rock, lava, flow);
        color = mix(color, rock, smoothstep(-0.006, 0.006, h));
    }

    // A fountain of glowing rocks.
    float core = exp(-abs(s.x) * (26.0 - 30.0 * min(high, 0.5))) * smoothstep(-0.03, 0.02, s.y) * smoothstep(0.52 * pulse, 0.0, s.y);
    color += (vec3(1.0, 0.42, 0.10) + vec3(0.0, 0.40, 0.28) * core) * core * 1.25 * pulse;
    color += vec3(1.0, 0.32, 0.08) * exp(-length(s) * 4.6) * 0.65 * pulse;
    for (int i = 0; i < 18; i++) {
        float n = float(i);
        float life = uTime * (0.42 + 0.16 * hash1(n)) + hash1(n + 0.5);
        vec2 r = hash22(vec2(n, floor(life)));
        float t = fract(life);
        vec2 at = vec2((r.x - 0.5) * 1.15 * t, (0.95 + 0.75 * r.y) * t - 1.55 * t * t);
        float d = length(s - at);
        color += mix(vec3(1.0, 0.75, 0.35), vec3(1.0, 0.22, 0.04), t) * (0.00011 / (d * d + 0.00009)) * (1.0 - t) * smoothstep(0.12, 0.03, d);
    }

    // The field in front: dark plates that drift on glowing lava.
    float shore = -0.42 + 0.07 * (noise3(vec2(p.x * 0.35 + uPan.x * 0.1, 0.15)).g - 0.5);
    float down = shore - p.y;
    if (down > -0.01) {
        float z = 1.0 / (max(down, 0.0) + 0.13);
        vec2 g = vec2((p.x + uPan.x * 0.3) * z, z) * 0.22 + vec2(uTime * 0.004, 0.0);
        vec3 plate = noise3(g);
        vec3 fine = noise3(g * 2.6 + 0.4);
        float crack = abs(plate.r - 0.47) * 0.8 + abs(fine.g - 0.52) * 0.45;
        float heat = smoothstep(0.125, 0.0, crack);
        float breath = 0.75 + 0.25 * sin(uTime * 1.3 + plate.b * 14.0);
        vec3 ground = mix(vec3(0.035, 0.018, 0.035), vec3(0.17, 0.08, 0.10), fine.r * fine.r * 1.5);
        ground += vec3(0.95, 0.20, 0.04) * exp(-crack * 9.0) * 0.42 * breath;
        ground = mix(ground, mix(vec3(0.95, 0.20, 0.03), vec3(1.0, 0.84, 0.38), heat * heat), heat * breath);
        // The eruption shines on the ground below it.
        ground += vec3(1.0, 0.30, 0.10) * exp(-abs(p.x - CRATER.x) * 2.4 - down * 2.5) * 0.22 * pulse;
        color = mix(color, ground, smoothstep(-0.008, 0.008, down));
    }
    color += vec3(0.75, 0.20, 0.10) * exp(-abs(p.y - shore) * 8.0) * 0.26;

    // Embers float up past the viewer.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 q = (p + uPan * (0.35 + n * 0.3)) * (5.0 - n * 1.8);
        q.x += 0.35 * sin(q.y * 1.1 + uTime * 0.5 + n * 2.0);
        q.y -= uTime * (0.45 + n * 0.2);
        vec2 r = hash22(floor(q) + n * 17.0);
        vec2 f = fract(q) - 0.25 - r * 0.5;
        float size = 0.016 + 0.020 * r.y * r.y;
        float ember = smoothstep(size * 3.2, 0.0, length(f)) * step(0.38, r.x);
        color += mix(vec3(1.0, 0.25, 0.04), vec3(1.0, 0.80, 0.40), ember) * ember * (0.55 + 0.45 * sin(uTime * 4.0 + r.x * 40.0));
    }
    return vec4(color / (1.0 + color * 0.12), 1.0);
}
