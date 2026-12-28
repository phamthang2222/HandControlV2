// Peaks that rise out of a sea of clouds at sunrise.
float peak(float x, float n) {
    float base = noise3(vec2(x * (0.085 + n * 0.02) + n * 0.37 + 0.05, 0.12 + n * 0.29)).r;
    float jag = noise3(vec2(x * 0.42 + n * 0.21, 0.71 + n * 0.1)).g;
    float fine = noise3(vec2(x * 1.7, 0.35 + n * 0.13)).r;
    return -0.42 - n * 0.20 + base * base * (1.75 - n * 0.35) + jag * 0.20 + fine * 0.035;
}

vec4 scene(vec2 p) {
    vec2 far = p + uPan * 0.06;
    vec2 sun = vec2(-0.42, 0.16);
    float up = clamp(p.y + 0.25, 0.0, 1.5);
    vec3 color = mix(vec3(1.0, 0.74, 0.46), vec3(0.96, 0.50, 0.50), smoothstep(0.0, 0.42, up));
    color = mix(color, vec3(0.44, 0.38, 0.68), smoothstep(0.35, 0.95, up));
    color = mix(color, vec3(0.17, 0.24, 0.52), smoothstep(0.85, 1.4, up));
    float d = length(far - sun);
    float high = clouds(far * vec2(0.10, 0.42) + vec2(uTime * 0.003, 0.2));
    color = mix(color, vec3(1.0, 0.72, 0.62), smoothstep(0.50, 0.74, high) * smoothstep(0.25, 0.7, up) * 0.7);
    color += vec3(1.0, 0.65, 0.35) * exp(-d * 2.3) * 0.65;
    color += vec3(1.0, 0.85, 0.60) * smoothstep(0.125, 0.095, d);
    // Rays from the sun.
    vec2 ray = far - sun;
    float a = atan(ray.y, ray.x);
    color += vec3(1.0, 0.72, 0.42) * smoothstep(0.42, 0.8, noise3(vec2(a / PI, uTime * 0.006)).r) * exp(-d * 1.4) * 0.42 * smoothstep(0.05, 0.3, d);

    for (int i = 0; i < 4; i++) {
        float n = float(i);
        float depth = n / 3.0;
        vec2 q = p + uPan * (0.10 + depth * 0.40);
        if (i < 3) {
            float top = peak(q.x, n);
            float h = top - q.y;
            // Ridges run down the slopes at an angle.
            vec2 fold = vec2(q.x * 0.45 + h * 0.20 + n * 0.3, h * 0.17);
            float slope = noise3(fold + vec2(0.022, 0.008)).r - noise3(fold).r;
            float rough = noise3(q * vec2(0.8, 0.55) + n * 0.3).g - 0.45;
            // The sun is on the left, so slopes that rise to the right catch it.
            float lit = smoothstep(-0.05, 0.05, slope);
            vec3 shade = mix(vec3(0.62, 0.42, 0.56), vec3(0.16, 0.15, 0.33), depth);
            vec3 light = mix(vec3(1.0, 0.70, 0.58), vec3(0.98, 0.56, 0.38), depth);
            vec3 rock = mix(shade, light, lit * smoothstep(0.75, 0.0, h) * 0.8);
            rock = mix(rock, vec3(1.0, 0.94, 0.90), smoothstep(0.24, 0.02, h + rough * 0.45) * (0.32 + 0.55 * lit) * 0.85);
            color = mix(color, rock, smoothstep(-0.005, 0.005, h));
        }
        // Clouds fill the valley in front of each peak.
        for (int j = 0; j < 2; j++) {
            float k = float(j) * 0.5;
            float drift = uTime * (0.006 + 0.005 * depth);
            vec2 c = vec2(q.x * (0.19 - 0.05 * depth) + drift + n * 0.29 + k * 0.7, q.y * 0.42 + n * 0.17 + k);
            float puff = clouds(c);
            float body = noise3(c * 0.5 + 0.2).g;
            float top = -0.12 - n * 0.215 - k * 0.17 + (body - 0.45) * 0.36 + (puff - 0.45) * 0.42;
            float h = top - q.y;
            float cover = smoothstep(-0.03, 0.10, h);
            float above = clouds(c + vec2(-0.022, 0.035));
            float lit = clamp(0.55 + (puff - above) * 5.5 - h * 1.1, 0.0, 1.0);
            vec3 dark = mix(vec3(0.72, 0.50, 0.66), vec3(0.42, 0.36, 0.62), depth);
            vec3 bright = mix(vec3(1.0, 0.82, 0.68), vec3(1.0, 0.90, 0.84), depth);
            vec3 fluff = mix(dark, bright, lit);
            fluff += vec3(1.0, 0.55, 0.25) * exp(-abs(q.x - sun.x) * 1.5) * 0.22 * lit;
            color = mix(color, fluff, cover * 0.94);
        }
    }
    // A flock of birds.
    for (int i = 0; i < 5; i++) {
        float n = float(i);
        vec2 at = vec2(mod(uTime * 0.045 + 0.55, 3.8) - 1.9 - abs(n - 2.0) * 0.075, 0.55 + (n - 2.0) * 0.045 + 0.03 * sin(uTime * 0.3));
        vec2 q = (p + uPan * 0.2 - at) / 0.034;
        float flap = 0.42 + 0.38 * sin(uTime * 6.0 + n * 1.3);
        float wing = abs(q.y - abs(q.x) * flap + q.x * q.x * 0.28);
        color = mix(color, vec3(0.20, 0.13, 0.28), smoothstep(0.20, 0.06, wing + 0.10 * abs(q.x)) * step(abs(q.x), 1.0));
    }
    return vec4(color, 1.0);
}
