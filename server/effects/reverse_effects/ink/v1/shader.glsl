// An ink painting: misty mountains, bamboo and a red sun on rice paper.
float brush(vec2 p, vec2 a, vec2 b, float wide) {
    vec2 e = b - a;
    float t = clamp(dot(p - a, e) / dot(e, e), 0.0, 1.0);
    return length(p - a - e * t) - wide;
}
// A leaf from a towards b, pointed at both ends.
float leaf(vec2 p, vec2 a, vec2 b, float wide) {
    vec2 e = b - a;
    float t = dot(p - a, e) / dot(e, e);
    float side = abs(dot(p - a, normalize(vec2(-e.y, e.x))));
    float shape = wide * sqrt(max(t, 0.0)) * (1.0 - t) * 2.3;
    return (t < 0.0 || t > 1.0) ? 1.0 : side - shape;
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    float fiber = noise3(p * vec2(0.9, 2.6)).g * 0.6 + noise3(p * vec2(3.1, 0.8) + 0.3).r * 0.4;
    float blot = clouds(p * 0.35 + 0.1);
    vec3 paper = mix(vec3(0.95, 0.90, 0.80), vec3(0.87, 0.80, 0.67), blot * 0.7) - 0.09 * (fiber - 0.5);
    // The camera image shines through like a pale wash of ink.
    float seen = luma(camera(p, 2.2));
    float wash = smoothstep(0.85, 0.12, seen + (fiber - 0.5) * 0.25);
    float ink = wash * 0.30;

    vec2 sun = vec2(0.20, 0.68);
    float disc = length(p - sun) - 0.105 + (noise3(p * 1.6).r - 0.5) * 0.018;
    vec3 color = paper;
    color = mix(color, vec3(0.80, 0.16, 0.10), smoothstep(0.008, -0.010, disc) * (0.72 + 0.28 * fiber));

    // Each mountain is dark along its ridge and fades into mist.
    for (int i = 0; i < 5; i++) {
        float n = float(i);
        float x = p.x + uPan.x * 0.05 * n + n * 1.7;
        float ridge = noise3(vec2(x * 0.42 + 0.13 * n, 0.17 * n + 0.08)).r;
        float jag = noise3(vec2(x * 1.7, 0.5 + 0.1 * n)).g;
        float top = 0.66 - n * 0.335 + (ridge - 0.42) * (0.85 - n * 0.05) + jag * 0.065;
        float h = top - p.y;
        float reach = 0.32 + 0.12 * noise3(vec2(x * 0.5, 0.9)).r;
        // Dry strokes run down the slopes.
        float strokes = noise3(vec2(p.x * 2.3 + h * 1.1, h * 0.55 + n * 0.3)).r;
        float body = smoothstep(-0.004, 0.008, h) * exp(-max(h, 0.0) / reach * 2.4);
        float drift = 0.80 + 0.20 * sin(uTime * 0.18 + n * 1.4 + p.x * 3.0);
        float tone = body * (0.34 + 0.13 * n) * (0.55 + 0.9 * strokes) * drift;
        tone += smoothstep(0.012, 0.0, abs(h - 0.004)) * (0.22 + 0.10 * n) * smoothstep(0.35, 0.6, jag + ridge * 0.4);
        color = mix(color, paper, smoothstep(0.0, 0.03, h) * 0.55);
        ink = mix(ink, 0.0, smoothstep(0.0, 0.03, h) * 0.55) + tone;
    }

    // Bamboo in the foreground sways in the wind.
    float dark = 1.0;
    float sway = 0.014 * sin(uTime * 0.8 + p.y * 1.4) * (p.y + 1.1);
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        vec2 q = p;
        q.x -= sway * (1.0 + n * 0.4);
        float x = -0.40 + n * 0.075 + 0.035 * n * q.y - (n == 2.0 ? -0.72 : 0.0);
        float joint = fract(q.y * (2.4 + n * 0.3) + n * 0.37);
        float stalk = abs(q.x - x) - (0.0135 - n * 0.0025) * (1.0 + 0.22 * smoothstep(0.08, 0.0, min(joint, 1.0 - joint)));
        float hollow = smoothstep(0.35, 0.8, noise3(vec2(q.x * 9.0, q.y * 0.35 + n)).g);
        float tall = n == 0.0 ? 1.2 : n == 1.0 ? 0.45 : 0.05;
        float paint = smoothstep(0.003, -0.003, stalk) * smoothstep(0.012, 0.024, joint) * step(q.y, tall);
        ink = max(ink, paint * (0.86 - hollow * 0.42));
        // Leaves fan out from the joints.
        for (int j = 0; j < 4; j++) {
            float k = float(j);
            float level = (floor(q.y * 2.0 + 0.5) + (hash1(n * 5.0 + k) - 0.5) * 0.5) * 0.5;
            if (level > tall) continue;
            vec2 from = vec2(x + 0.004, level);
            float side = n == 2.0 ? -1.0 : 1.0;
            float a = (-0.95 + k * 0.42) + 0.12 * sin(uTime * 1.3 + k + level * 7.0);
            vec2 to = from + vec2(cos(a) * side, sin(a)) * (0.15 + 0.07 * hash1(k + level * 3.0 + n));
            float shape = leaf(q, from, to, 0.017);
            ink = max(ink, smoothstep(0.003, -0.002, shape) * (0.90 - 0.40 * fiber) * step(0.22, hash1(k * 3.0 + level * 11.0 + n)));
        }
    }
    // Birds near the sun.
    for (int i = 0; i < 4; i++) {
        float n = float(i);
        vec2 q = (p - sun - vec2(-0.30 + n * 0.075 + 0.02 * sin(uTime * 0.2), 0.02 + 0.055 * sin(n * 2.3))) / (0.030 - n * 0.003);
        float wing = abs(q.y - abs(q.x) * (0.45 + 0.2 * sin(uTime * 3.0 + n)) + q.x * q.x * 0.35);
        ink = max(ink, smoothstep(0.17, 0.05, wing + abs(q.x) * 0.1) * step(abs(q.x), 1.0) * 0.8);
    }

    // The frame is one stroke with a dry brush, with ink that bleeds into the paper.
    vec2 c = p - frameCenter();
    float a = atan(c.y, c.x);
    float bristle = noise3(vec2(d * 5.0, a / PI * 0.5)).r;
    float uneven = noise3(normalize(c + 1e-4) * 0.33 + 0.4).g;
    float wide = 0.035 + 0.055 * uneven;
    float stroke = smoothstep(0.0, 0.004, d) * smoothstep(wide, wide * 0.55, d);
    stroke *= smoothstep(0.22, 0.52, bristle + (1.0 - d / wide) * 0.42);
    ink = max(ink, stroke * 0.93);
    ink += exp(-max(d - wide * 0.6, 0.0) * 26.0) * 0.20 * smoothstep(0.35, 0.7, clouds(p * 0.9));
    for (int i = 0; i < 9; i++) {
        float n = float(i);
        vec2 at = vec2(hash1(n + 0.1) - 0.5, hash1(n + 0.6) * 2.0 - 1.0) * 0.95;
        ink = max(ink, smoothstep(0.004, 0.0, length(p - at) - 0.010 * hash1(n + 0.3)) * 0.6);
    }
    color = mix(color, vec3(0.065, 0.070, 0.095), clamp(ink, 0.0, 0.96));
    // A seal in red.
    vec2 s = p - vec2(0.345, -0.60);
    float seal = max(abs(s.x), abs(s.y)) - 0.036;
    vec2 glyph = floor((s + 0.03) / 0.012);
    float cut = step(0.52, hash2(glyph + 3.0)) * step(max(abs(s.x), abs(s.y)), 0.028);
    color = mix(color, vec3(0.74, 0.12, 0.09), smoothstep(0.002, -0.002, seal) * (1.0 - cut) * (0.75 + 0.3 * fiber));
    return vec4(color, 0.96);
}
