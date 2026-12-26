// Leaves of the jungle grow over the screen and leave a clearing for the frame.
// The upper side of a leaf. f.x runs from the stem (0) to the tip (1), f.y across.
vec4 leaf(vec2 f, float kind, vec3 dark, vec3 bright) {
    if (f.x < 0.0 || f.x > 1.0 || abs(f.y) > 0.5) return vec4(0.0);
    float side = abs(f.y);
    float wide;
    float split = 0.0;
    if (kind < 0.40) {
        // Monstera: heart shaped, with deep cuts between the veins.
        wide = 0.46 * sqrt(max(sin(pow(f.x, 0.62) * PI), 0.0)) * (1.0 - 0.18 * f.x);
        float cut = abs(fract((f.x - side * 0.55) * 5.0 + 0.1) - 0.5);
        split = smoothstep(0.17, 0.10, cut + 0.30 * smoothstep(0.75, 0.30, side / max(wide, 0.01))) * step(0.12, f.x);
    } else if (kind < 0.72) {
        // Palm: narrow blades on both sides of the stem.
        wide = 0.40 * sin(pow(f.x, 0.8) * PI) + 0.01;
        float blade = abs(fract((f.x - side * 0.75) * 11.0) - 0.5);
        split = smoothstep(0.24, 0.32, blade + 0.12 * side / max(wide, 0.01)) * step(0.025, side);
    } else {
        // A long, smooth leaf.
        wide = 0.25 * pow(max(sin(pow(f.x, 0.9) * PI), 0.0), 0.8);
    }
    float cover = smoothstep(-0.010, 0.010, wide - side) * (1.0 - split);
    float vein = abs(fract((f.x - side * 0.62) * (kind < 0.40 ? 5.0 : 11.0) + 0.6) - 0.5);
    // One half lies in the light, the other in the shade.
    float half2 = smoothstep(-0.02, 0.02, f.y);
    vec3 color = mix(dark, bright, 0.24 + 0.36 * half2 + 0.40 * f.x);
    color = mix(color, bright * 1.25, smoothstep(0.09, 0.0, vein) * 0.32);
    color = mix(color, bright * 1.45, smoothstep(0.016, 0.004, side) * 0.75);
    color *= 0.82 + 0.24 * smoothstep(0.0, 0.10, wide - side);
    return vec4(color, cover);
}

vec4 scene(vec2 p) {
    float open = frameDistance(p);
    vec2 center = frameCenter() * uPresence;
    // Behind the leaves, the room lies in green light.
    vec3 seen = camera(p, 2.6);
    float light = luma(seen);
    vec3 color = mix(vec3(0.010, 0.060, 0.045), vec3(0.62, 0.86, 0.44), light * 0.72);
    color = mix(color, seen * vec3(0.55, 0.85, 0.50), 0.42);
    // Shafts of sun from the top left.
    float across = dot(p, vec2(0.80, -0.60));
    float shaft = smoothstep(0.40, 0.78, noise3(vec2(across * 0.42 + 0.1, uTime * 0.008)).r);
    color += vec3(0.85, 0.95, 0.45) * shaft * 0.24;

    // Two layers of leaves, the far one darker and smaller.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        float cells = 3.3 - n * 0.85;
        mat2 tilt = turn(0.5 + n * 0.9);
        vec2 q = tilt * p * cells + n * 3.7;
        vec2 base = floor(q - 0.5);
        for (int j = 0; j < 4; j++) {
            vec2 id = base + vec2(mod(float(j), 2.0), floor(float(j) * 0.5));
            vec2 r = hash22(id + n * 23.0);
            // The leaf's middle on the screen.
            vec2 at = (id + 0.5 + (r - 0.5) * 0.5 - n * 3.7) * tilt / cells;
            float size = (0.245 + 0.090 * n) * (0.85 + 0.4 * r.y);
            vec2 w = p - at;
            if (dot(w, w) > size * size * 1.2 || frameDistance(at) < 0.02 + n * 0.13) continue;
            // It points to the frame and sways.
            vec2 way = turn((r.x - 0.5) * 1.7 + 0.055 * sin(uTime * (0.8 + r.y) + r.x * 30.0)) * normalize(center - at);
            vec2 f = vec2(dot(w, way), dot(w, vec2(-way.y, way.x))) / size;
            f.x = f.x * 0.5 + 0.5;
            f.y = f.y * 0.5 + 0.10 * (r.y - 0.5) * sin(f.x * PI);
            // Its shadow falls on the leaves below.
            vec2 s = f - vec2(0.02, -0.05);
            float shade = smoothstep(0.42, 0.10, length((s - vec2(0.5, 0.0)) * vec2(0.85, 1.25)));
            color *= 1.0 - 0.46 * shade;
            float tone = hash2(id + n * 7.0 + 0.5);
            vec3 dark = mix(vec3(0.010, 0.105, 0.085), vec3(0.030, 0.150, 0.060), tone);
            vec3 bright = mix(vec3(0.10, 0.44, 0.30), vec3(0.42, 0.68, 0.20), tone) * (0.58 + 0.44 * n);
            vec4 green = leaf(f, r.y, dark, bright);
            green.rgb += vec3(0.42, 0.46, 0.12) * shaft * 0.42;
            color = mix(color, green.rgb, green.a);
        }
    }

    // The leaves are thin enough for the room to show through a little.
    color *= 0.50 + 0.74 * light;

    // Flowers with five petals between the leaves.
    vec2 q = p * 2.9 + vec2(0.4, 0.9);
    vec2 id = floor(q);
    vec2 r = hash22(id + 5.0);
    vec2 at = (id + 0.32 + r * 0.36 - vec2(0.4, 0.9)) / 2.9;
    if (r.x > 0.56 && frameDistance(at) > 0.09) {
        vec2 f = (p - at) / (0.062 + 0.055 * r.y);
        float d = length(f);
        float a = atan(f.y, f.x) + r.y * 6.0 + 0.06 * sin(uTime * 0.9 + r.x * 20.0);
        color *= 1.0 - 0.40 * smoothstep(1.35, 0.6, length(f - vec2(0.12, -0.20)));
        float s = abs(fract(a / (2.0 * PI) * 5.0) - 0.5) * 2.0;
        float petal = 0.98 - 0.52 * pow(1.0 - s, 2.4) + 0.05 * sin(a * 25.0);
        float pick = hash2(id + 2.0);
        vec3 tone = pick < 0.40 ? vec3(1.0, 0.24, 0.40) : pick < 0.70 ? vec3(1.0, 0.55, 0.16) : vec3(0.98, 0.86, 0.96);
        vec3 bloom = mix(tone * vec3(0.62, 0.30, 0.50), tone, smoothstep(0.08, 0.55, d));
        bloom = mix(bloom, mix(tone, vec3(1.0), 0.45), smoothstep(0.55, 1.0, d) * 0.6);
        bloom *= 0.78 + 0.26 * s;
        color = mix(color, bloom, smoothstep(0.03, -0.03, d - petal));
        // The long stamen of a hibiscus.
        vec2 tip = vec2(cos(r.x * 20.0), sin(r.x * 20.0)) * 0.62;
        float stamen = segment(f, vec2(0.0), tip);
        color = mix(color, vec3(1.0, 0.86, 0.45), smoothstep(0.065, 0.035, stamen));
        color = mix(color, vec3(1.0, 0.72, 0.18), smoothstep(0.13, 0.08, length(f - tip)) * (0.6 + 0.4 * sin(f.x * 60.0) * sin(f.y * 60.0)));
    }
    // Motes of pollen in the sun.
    vec2 g = p * 12.0 + vec2(0.5 * sin(p.y * 4.0 + uTime * 0.4), -uTime * 0.25);
    vec2 m = hash22(floor(g));
    color += vec3(1.0, 0.95, 0.55) * smoothstep(0.10, 0.0, length(fract(g) - 0.2 - m * 0.6)) * step(0.66, m.x) * (0.35 + 0.35 * sin(uTime * 1.6 + m.y * 40.0)) * (0.35 + shaft);
    color += vec3(0.90, 1.0, 0.55) * exp(-max(open, 0.0) * 13.0) * 0.20;
    return vec4(color, 0.95);
}
