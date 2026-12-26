// Rings of golden ornament on a midnight sky, which turn against each other around the frame.
float line(float x, float wide) { return smoothstep(wide, wide * 0.25, abs(x)) + 0.18 * exp(-abs(x) / wide * 0.55); }

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    vec2 center = frameCenter();
    vec2 q = p - center;
    float r = length(q);
    float a = atan(q.y, q.x) / (2.0 * PI);
    vec3 seen = camera(p, 2.8);
    float haze = clouds(p * 0.3 + uTime * 0.003);
    vec3 color = mix(vec3(0.015, 0.02, 0.10), vec3(0.09, 0.05, 0.26), haze);
    color += vec3(0.03, 0.16, 0.26) * smoothstep(0.45, 0.8, noise3(p * 0.4).g);
    color += seen * vec3(0.16, 0.17, 0.30);
    color += stars(p, 26.0, 0.25) * 0.4;

    // Rings start at the edge of the frame and turn into circles further out.
    float round2 = r - 0.36;
    float open = openDistance(p);
    float h = max(mix(open, round2, smoothstep(0.05, 0.5, open) * 0.75 * uPresence), 0.0);
    float gold = 0.0;
    float fill = 0.0;
    float gem = 0.0;
    float start = 0.0;
    for (int i = 0; i < 7; i++) {
        float n = float(i);
        float wide = 0.105 + 0.030 * n;
        float t = (h - start) / wide;
        if (t >= 0.0 && t < 1.0) {
            float count = 12.0 + 4.0 * n;
            float way = mod(n, 2.0) < 0.5 ? 1.0 : -1.0;
            float s = a * count + way * uTime * (0.16 - 0.012 * n) + n * 0.25;
            float f = (fract(s) - 0.5) * 2.0;
            float af = abs(f);
            float px = 0.0022 / wide;
            float kind = mod(n, 4.0);
            if (kind < 0.5) {
                // Lotus petals, one inside the other.
                float outer = 0.88 - 0.80 * pow(af, 2.2);
                float inner = 0.62 - 0.95 * pow(af, 1.8);
                gold += line(t - outer, px * 2.2) + line(t - inner, px * 1.6) + line(af * 1.4 * (t + 0.12) + (t - 0.55) * 0.5 * step(0.55, t), px * 1.6) * step(t, 0.55) * 0.7;
                fill += step(t, outer) * (0.35 + 0.5 * t) * 0.5;
                gem = max(gem, smoothstep(0.10, 0.05, length(vec2(af > 0.5 ? 1.0 - af : 9.0, (t - 0.62) * 0.8))));
            } else if (kind < 1.5) {
                // Interlaced arches with pearls between them.
                float wave = 0.5 + 0.36 * cos(f * PI);
                float wave2 = 0.5 - 0.36 * cos(f * PI);
                gold += line(t - wave, px * 2.0) + line(t - wave2, px * 2.0);
                gem = max(gem, smoothstep(0.16, 0.09, length(vec2(f * 0.9, t - 0.5))));
                gem = max(gem, smoothstep(0.16, 0.09, length(vec2((1.0 - af) * 0.9, t - 0.5))));
                fill += (1.0 - abs(t - 0.5) * 2.0) * 0.22;
            } else if (kind < 2.5) {
                // Pointed leaves with veins.
                float edge = 0.82 * pow(max(sin(clamp(t * 1.05, 0.0, 1.0) * PI), 0.0), 0.75) * (1.0 - 0.35 * t);
                gold += line(af - edge, px * 3.0) + line(af, px * 1.8) * step(t, 0.86);
                float vein = abs(fract(t * 6.0 - af * 1.5) - 0.5);
                gold += smoothstep(0.12, 0.02, vein) * step(af, edge) * 0.35;
                fill += step(af, edge) * 0.42 * (1.0 - af);
                gem = max(gem, smoothstep(0.13, 0.07, length(vec2((1.0 - af) * 0.8, t - 0.82))));
            } else {
                // Scrolls.
                vec2 c = vec2(af - 0.5, t - 0.5);
                float cr = length(c);
                float ca = atan(c.y, c.x) / (2.0 * PI);
                float spiral = fract(cr * 6.0 - ca + 0.25) - 0.5;
                gold += smoothstep(0.17, 0.05, abs(spiral)) * smoothstep(0.46, 0.40, cr) * 0.95;
                gold += line(cr - 0.46, px * 1.8);
                fill += smoothstep(0.46, 0.0, cr) * 0.30;
            }
            // A double line closes each ring.
            gold += line(t - 0.985, px * 1.6) + line(t - 0.94, px * 0.9) * 0.6;
        }
        start += wide;
    }
    gold = min(gold, 1.35);
    // Light runs around the gold.
    float sweep = 0.62 + 0.38 * sin(a * 4.0 * PI + r * 5.0 - uTime * 0.9);
    float metal = 0.72 + 0.5 * noise3(p * 1.3 + uTime * 0.01).r;
    vec3 shine = mix(vec3(0.78, 0.45, 0.13), vec3(1.0, 0.90, 0.60), sweep);
    color += mix(vec3(0.10, 0.10, 0.40), vec3(0.34, 0.10, 0.36), 0.5 + 0.5 * sin(h * 17.0)) * fill * 0.75;
    color = mix(color, shine * metal, clamp(gold, 0.0, 1.0));
    color += shine * max(gold - 0.75, 0.0) * 0.35 * sweep;
    vec3 jewel = mix(vec3(0.15, 0.85, 0.85), vec3(1.0, 0.35, 0.55), step(0.5, fract(h * 4.3)));
    color = mix(color, jewel * (0.75 + 0.5 * sweep), gem);
    color += jewel * gem * gem * 0.25;
    color += vec3(1.0, 0.72, 0.32) * exp(-max(d, 0.0) * 15.0) * 0.30;
    return vec4(color, 0.92);
}
