// A cave full of glowing crystals, with a pool that mirrors them.
// crystal_cave.webp holds four clusters in a two by two grid.
vec4 cluster(vec2 q, float kind) {
    vec2 inside = smoothstep(vec2(1.0), vec2(0.94), abs(q));
    inside.y *= smoothstep(-0.95, -0.62, q.y);
    vec2 cell = vec2(mod(kind, 2.0), floor(kind * 0.5));
    return texture2D(uSprites, (clamp(q, -0.99, 0.99) * 0.5 + 0.5 + cell) * 0.5) * inside.x * inside.y;
}

vec3 cave(vec2 p) {
    vec2 far = p + uPan * 0.08;
    vec2 mouth = vec2(0.10, 0.12);
    float d = length((far - mouth) * vec2(0.85, 1.0));
    float mist = clouds(far * 0.22 + vec2(uTime * 0.005, uTime * 0.003));
    vec3 color = mix(vec3(0.10, 0.62, 0.78), vec3(0.16, 0.10, 0.42), smoothstep(0.0, 0.8, d));
    color = mix(color, vec3(0.03, 0.02, 0.12), smoothstep(0.5, 1.7, d)) * (0.55 + 0.8 * mist);
    color += vec3(0.65, 0.95, 1.0) * exp(-d * d * 7.0) * 0.55;
    // Shafts of light from an opening above.
    vec2 ray = far - vec2(0.35, 1.7);
    float beam = noise3(vec2(ray.x / -ray.y * 0.65 + uTime * 0.004, 0.3)).r;
    color += vec3(0.45, 0.75, 1.0) * smoothstep(0.50, 0.75, beam) * exp(-d * 1.2) * 0.55;

    for (int i = 0; i < 4; i++) {
        float n = float(i);
        float near = n / 3.0;
        vec2 q = p + uPan * mix(0.16, 0.65, near);
        // Walls of rock close in from all sides.
        float a = atan(q.y - 0.05, q.x);
        float rough = noise3(vec2(a / PI * 0.5 + n * 0.31, n * 0.23)).r + 0.45 * noise3(vec2(a / PI * 1.5, 0.4 + n * 0.17)).g;
        float r = length((q - vec2(0.0, 0.05)) * vec2(0.78, 1.0));
        float hole = 0.60 + near * 0.50 + (rough - 0.62) * 0.75;
        float into = r - hole;
        float grain = clouds(q * (0.75 - near * 0.2) + n * 0.3);
        float grain2 = clouds(q * (0.75 - near * 0.2) + n * 0.3 + normalize(q + 0.001) * 0.02);
        vec3 rock = mix(vec3(0.14, 0.20, 0.45), vec3(0.035, 0.025, 0.10), near);
        rock *= 0.55 + 0.9 * grain;
        rock += mix(vec3(0.35, 0.75, 1.0), vec3(0.65, 0.35, 0.95), near) * (exp(-into * 9.0) * 0.38 + max(grain - grain2, 0.0) * 2.2 * exp(-into * 2.5));
        // Between the crystals, small ones glitter in the rock.
        float vein = smoothstep(0.30, 0.10, noise3(q * 0.55 + n * 0.2).b) * smoothstep(0.55, 0.72, noise3(q * 0.3 + n).g);
        rock += vec3(0.55, 0.40, 1.0) * vein * 0.55;
        color = mix(color, rock, smoothstep(-0.008, 0.008, into));

        // Clusters grow out of the wall towards the middle.
        for (int j = 0; j < 4; j++) {
            float k = float(j);
            float seed = n * 4.0 + k;
            // They keep to the floor and the ceiling, where the frame shows them.
            float along = (k < 1.5 ? -PI * 0.5 : PI * 0.5) + (mod(k, 2.0) < 0.5 ? -1.0 : 1.0) * (0.28 + 0.62 * hash1(seed + 0.3));
            vec2 out2 = vec2(cos(along) / 0.78, sin(along));
            float size = mix(0.20, 0.44, near) * (0.8 + 0.45 * hash1(seed + 0.7)) * (k < 1.5 ? 1.15 : 0.75);
            float reach = 0.64 + near * 0.46 - size * 0.30;
            vec2 at = vec2(0.0, 0.05) + out2 * reach;
            vec2 c = turn(-(along + PI) + PI * 0.5) * (q - at) / size;
            vec4 gem = cluster(c, mod(seed + floor(n * 0.5), 4.0));
            float pulse = 0.82 + 0.18 * sin(uTime * 0.9 + seed * 2.0);
            // Light travels through each cluster.
            float glint = smoothstep(0.22, 0.0, abs(fract(uTime * 0.11 + hash1(seed)) * 5.0 - 2.5 - c.y - c.x * 0.35));
            vec3 tone = gem.rgb * gem.rgb * 1.25 + gem.rgb * 0.12;
            tone = tone * pulse + gem.a * glint * vec3(0.55, 0.65, 0.85) * gem.rgb;
            tone = mix(tone, vec3(0.12, 0.30, 0.55) * gem.a, (1.0 - near) * 0.42);
            color = color * (1.0 - gem.a) + tone;
            color += mix(vec3(0.20, 0.42, 1.0), vec3(0.72, 0.28, 1.0), hash1(seed + 0.5)) * exp(-dot(c, c) * 1.6) * 0.17 * pulse;
        }
    }
    return color;
}

vec4 scene(vec2 p) {
    float shore = -0.80 + 0.03 * sin(p.x * 3.0 + 0.6);
    float down = shore - p.y;
    vec3 color;
    if (down > 0.0) {
        float ripple = noise3(vec2(p.x * 0.4, 0.3 / (down + 0.12) + uTime * 0.03)).g - 0.45;
        color = cave(vec2(p.x + ripple * 0.10, shore + down * 1.5 + ripple * 0.12)) * vec3(0.50, 0.62, 0.78);
        color += vec3(0.35, 0.8, 1.0) * smoothstep(0.02, 0.0, down) * 0.35;
    } else {
        color = cave(p);
    }
    // Dust that glitters in the light.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 q = p + uPan * (0.3 + n * 0.3) + vec2(sin(uTime * 0.13 + n), uTime * 0.018 * (1.0 + n));
        color += stars(q, 9.0 - n * 3.5, 0.30) * vec3(0.75, 0.85, 1.25) * 0.9;
    }
    return vec4(color, 1.0);
}
