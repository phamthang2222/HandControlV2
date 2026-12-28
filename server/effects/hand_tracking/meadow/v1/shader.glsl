// Tall grass in the wind at sunset, with fireflies.
vec4 scene(vec2 p) {
    vec2 far = p + uPan * 0.08;
    vec2 sun = vec2(0.38, 0.02);
    float up = clamp((far.y + 0.25) / 1.4, 0.0, 1.0);
    vec3 color = mix(vec3(1.0, 0.62, 0.28), vec3(0.93, 0.36, 0.38), smoothstep(0.0, 0.35, up));
    color = mix(color, vec3(0.36, 0.22, 0.50), smoothstep(0.3, 0.72, up));
    color = mix(color, vec3(0.12, 0.13, 0.36), smoothstep(0.7, 1.0, up));
    // Long clouds, lit from below.
    float cloud = clouds(far * vec2(0.13, 0.5) + vec2(uTime * 0.004, 0.0));
    float edge = clouds(far * vec2(0.13, 0.5) + vec2(uTime * 0.004, 0.035));
    float cover = smoothstep(0.48, 0.72, cloud) * smoothstep(0.05, 0.4, up);
    color = mix(color, vec3(0.98, 0.55, 0.42) + vec3(0.5, 0.35, 0.2) * clamp((cloud - edge) * 7.0, -0.8, 1.0), cover * 0.7);
    float d = length(far - sun);
    color += vec3(1.0, 0.62, 0.25) * exp(-d * 3.0) * 0.75;
    color = mix(color, vec3(1.0, 0.95, 0.78), smoothstep(0.155, 0.14, d));

    // Hills, each one darker and closer than the last.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        vec2 q = p + uPan * (0.12 + n * 0.07);
        float top = -0.08 - n * 0.13 + 0.2 * (noise3(vec2(q.x * (0.07 + n * 0.02) + n * 0.31, 0.2 + n * 0.3)).r - 0.4);
        vec3 hill = mix(vec3(0.80, 0.40, 0.38), vec3(0.22, 0.20, 0.17), (n + 0.5) / 3.0);
        hill += vec3(0.6, 0.3, 0.1) * exp(-abs(q.x - sun.x) * 1.6) * smoothstep(-0.25, 0.0, q.y - top) * (1.0 - n * 0.25);
        color = mix(color, hill, smoothstep(-0.006, 0.006, top - q.y));
    }

    // Grass from the far rows to the near ones.
    for (int i = 0; i < 7; i++) {
        float n = float(i) / 6.0;
        vec2 q = p + uPan * (0.3 + n * 0.5);
        float ground = mix(-0.42, -1.5, n);
        float tall = mix(0.16, 0.95, n);
        float wide = mix(0.026, 0.085, n);
        float gust = noise3(vec2(q.x * 0.12 - uTime * 0.045, n * 0.4)).r - 0.42;
        vec3 deep = mix(vec3(0.30, 0.26, 0.12), vec3(0.03, 0.07, 0.05), n);
        vec3 tip = mix(vec3(1.0, 0.66, 0.28), vec3(0.72, 0.68, 0.18), n);
        float shade = clamp((q.y - ground) / tall, 0.0, 1.0);
        color = mix(color, deep, smoothstep(ground + tall * 0.34, ground + tall * 0.2, q.y));
        for (int j = 0; j < 2; j++) {
            float row = float(j) * 0.5;
            float h = (q.y - ground) / tall;
            float bend = (gust * 1.5 + 0.12 * sin(uTime * 1.7 + q.x * 5.0 + n * 9.0)) * h * h * wide * 4.0;
            float x = (q.x - bend) / wide + row + n * 17.0;
            float id = floor(x) + float(i) * 57.0 + row * 31.0;
            float size = 0.45 + 0.55 * hash1(id);
            float lean = (hash1(id + 0.7) - 0.5) * 0.8 * h * h;
            float side = abs(fract(x) - 0.5 - lean * 0.45);
            float blade = 0.17 * (1.0 - h / size);
            float cover = smoothstep(0.05, -0.02, side - blade) * step(0.0, h);
            vec3 grass = mix(deep, tip, pow(shade, 1.7) * (0.4 + 0.95 * hash1(id + 0.3)));
            grass += vec3(0.8, 0.35, 0.08) * shade * shade * exp(-abs(q.x - sun.x) * 1.7) * 0.55;
            color = mix(color, grass, cover);
            // Small flowers on some of the tips.
            float bloom = step(0.86, hash1(id + 1.9)) * step(1.0, float(i));
            vec2 f = vec2((fract(x) - 0.5 - (hash1(id + 0.7) - 0.5) * 0.36 * size * size) * wide, q.y - ground - size * tall);
            float petal = mix(0.010, 0.026, n);
            vec3 bright = mix(vec3(1.0, 0.86, 0.72), vec3(1.0, 0.45, 0.55), step(0.5, hash1(id + 2.3)));
            color = mix(color, bright, bloom * smoothstep(petal, petal * 0.6, length(f)));
        }
    }

    // Fireflies.
    for (int i = 0; i < 12; i++) {
        float n = float(i);
        vec2 at = vec2(hash1(n) * 3.2 - 1.6 + 0.13 * sin(uTime * 0.5 + n * 2.0),
            -0.75 + hash1(n + 0.5) * 0.95 + 0.09 * sin(uTime * 0.7 + n * 4.0));
        float glow = 0.5 + 0.5 * sin(uTime * (1.0 + hash1(n + 0.2)) + n * 5.0);
        vec2 q = p + uPan * 0.5 - at;
        color += vec3(1.0, 0.85, 0.35) * glow * (0.00035 / (dot(q, q) + 0.00012) + 0.12 * exp(-dot(q, q) * 160.0));
    }
    return vec4(color, 1.0);
}
