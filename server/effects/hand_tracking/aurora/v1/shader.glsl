// Curtains of northern lights over snowy mountains and a still lake.
vec3 sky(vec2 p, float detail) {
    float up = clamp(p.y + 0.35, 0.0, 1.6);
    vec3 color = mix(vec3(0.05, 0.16, 0.24), vec3(0.012, 0.02, 0.085), smoothstep(0.0, 0.9, up));
    color += (stars(p, 12.0, 0.4) + stars(p + 3.1, 25.0, 0.35) * 0.6) * detail * smoothstep(0.0, 0.4, up);
    for (int i = 0; i < 4; i++) {
        float n = float(i);
        float drift = uTime * (0.010 + n * 0.003);
        float wave = noise3(vec2(p.x * (0.10 + n * 0.018) + n * 0.27 + drift, n * 0.23 + uTime * 0.004)).r;
        float base = -0.16 + n * 0.15 + (wave - 0.45) * 0.5;
        float h = p.y - base;
        // Folds in the curtain show as bright vertical rays.
        float rays = noise3(vec2(p.x * 0.62 + wave * 1.2 + n * 0.4 - drift * 2.0, n * 0.37 + 0.1)).g;
        float fine = noise3(vec2(p.x * 2.1 + wave * 3.0 - drift * 5.0, 0.6 + n * 0.1)).r;
        float tall = 0.28 + 0.55 * rays;
        float light = smoothstep(-0.13, 0.05, h) * exp(-max(h, 0.0) / tall * 2.1);
        light *= 0.25 + 1.5 * rays * rays + 0.55 * fine * rays;
        vec3 tone = mix(vec3(0.10, 1.0, 0.55), vec3(0.12, 0.65, 0.95), smoothstep(0.02, 0.32, h));
        tone = mix(tone, vec3(0.65, 0.22, 0.95), smoothstep(0.2, 0.75, h));
        color += tone * light * (0.62 - n * 0.09);
    }
    // Now and then a shooting star.
    float turnTime = floor(uTime / 5.0);
    float t = fract(uTime / 5.0) * 5.0;
    vec2 from = vec2(hash1(turnTime) * 2.4 - 0.7, 0.75 + 0.35 * hash1(turnTime + 0.5));
    vec2 head = from + vec2(-1.1, -0.42) * t;
    float trail = segment(p, head, head + vec2(0.30, 0.115));
    float along = clamp(1.0 - length(p - head) / 0.32, 0.0, 1.0);
    color += vec3(0.8, 0.95, 1.0) * smoothstep(0.009, 0.0, trail) * along * along * smoothstep(1.0, 0.6, t) * 1.6;
    return color;
}

float ridge(float x, float n) {
    float rough = noise3(vec2(x * (0.13 + n * 0.05) + n * 0.41, 0.33 + n * 0.21)).r;
    float jag = noise3(vec2(x * 0.7 + n * 0.3, 0.8)).g;
    return -0.42 - n * 0.09 + rough * (0.62 - n * 0.2) + jag * 0.07;
}

vec4 scene(vec2 p) {
    float shore = -0.5;
    float down = shore - p.y;
    float inLake = step(0.0, down);
    vec2 q = p;
    if (down > 0.0) {
        float ripple = noise3(vec2(p.x * 0.35, down * 1.6 + uTime * 0.018)).g - 0.45;
        q.y = shore + down * 1.05;
        q.x += ripple * 0.12 * (0.2 + down);
        q.y += ripple * 0.2 * down;
    }
    vec3 color = sky(q + uPan * 0.1, 1.0 - inLake * 0.7);
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 m = q + uPan * (0.2 + n * 0.15);
        float top = ridge(m.x, n);
        float depth = top - m.y;
        // Ridges run down the slopes at an angle.
        vec2 fold = vec2(m.x * 0.5 + depth * 0.22 + n * 0.3, depth * 0.20);
        float slope = (noise3(fold + vec2(0.022, 0.008)).r - noise3(fold).r) * 0.5;
        // Snow lies on the sides that face the light.
        float snow = smoothstep(0.03, -0.03, slope);
        vec3 rock = mix(vec3(0.02, 0.05, 0.10), vec3(0.42, 0.72, 0.78), snow * smoothstep(0.42, 0.02, depth) * (0.75 - n * 0.4));
        rock = mix(rock, vec3(0.05, 0.17, 0.22), smoothstep(-0.25, -0.5, m.y) * 0.6);
        color = mix(color, rock, smoothstep(-0.005, 0.005, depth));
    }
    // A row of pines on the shore.
    float x = (q.x + uPan.x * 0.4) * 17.0;
    float id = floor(x);
    float tall = 0.05 + 0.13 * hash1(id) * noise3(vec2(id * 0.013, 0.5)).r * 1.8;
    float h = (q.y - shore) / tall;
    float pine = (1.0 - h) * (0.30 + 0.16 * abs(fract(h * 5.0) - 0.5) * 2.0);
    color = mix(color, vec3(0.006, 0.02, 0.035), smoothstep(0.06, -0.06, abs(fract(x) - 0.5) - pine) * step(0.0, h));
    color = mix(color, vec3(0.006, 0.02, 0.035), smoothstep(0.018, 0.006, q.y - shore) * (1.0 - inLake));
    color = mix(color, color * vec3(0.62, 0.78, 0.85) + vec3(0.0, 0.012, 0.025), inLake);
    color += vec3(0.25, 0.6, 0.55) * smoothstep(0.012, 0.0, abs(down)) * 0.35;
    return vec4(color, 1.0);
}
