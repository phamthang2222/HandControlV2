// A caravan crosses the dunes as the sun goes down.
// Distance to a camel that walks to the right, about 2 wide.
float camel(vec2 q, float step2) {
    vec2 b = (q - vec2(-0.05, 0.02)) / vec2(0.62, 0.27);
    float body = (length(b) - 1.0) * 0.27;
    vec2 h = (q - vec2(-0.08, 0.27)) / vec2(0.25, 0.27);
    body = min(body, (length(h) - 1.0) * 0.24);
    body = min(body, segment(q, vec2(0.48, 0.02), vec2(0.72, 0.12)) - 0.12);
    body = min(body, segment(q, vec2(0.72, 0.12), vec2(0.86, 0.56)) - 0.075);
    body = min(body, segment(q, vec2(0.86, 0.58), vec2(1.08, 0.53)) - 0.075);
    body = min(body, segment(q, vec2(-0.64, 0.05), vec2(-0.74, -0.25)) - 0.022);
    float s = sin(step2) * 0.13, c = cos(step2) * 0.13;
    body = min(body, segment(q, vec2(0.42, -0.10), vec2(0.42 + s, -0.86)) - 0.050);
    body = min(body, segment(q, vec2(0.32, -0.10), vec2(0.32 - s, -0.86)) - 0.050);
    body = min(body, segment(q, vec2(-0.48, -0.10), vec2(-0.48 + c, -0.86)) - 0.055);
    return min(body, segment(q, vec2(-0.40, -0.10), vec2(-0.40 - c, -0.86)) - 0.055);
}

// The top of dune number n.
float crest(float x, float n) {
    float slow = noise3(vec2(x * (0.055 + 0.012 * n) + n * 0.29 + 0.08, 0.17 + n * 0.23)).r;
    // A crest is steep on one side.
    float w = x * (0.62 + 0.10 * n) + n * 1.7 + slow * 1.4;
    float t = fract(w / 3.0);
    float peak = t < 0.62 ? smoothstep(0.0, 0.62, t) : smoothstep(1.0, 0.62, t);
    return -0.16 - 0.20 * n + peak * (0.17 + 0.05 * n) + (slow - 0.48) * 0.34;
}

vec4 scene(vec2 p) {
    vec2 far = p + uPan * 0.06;
    vec2 sun = vec2(0.46, 0.10);
    float up = clamp(p.y + 0.22, 0.0, 1.5);
    vec3 color = mix(vec3(1.0, 0.66, 0.36), vec3(0.92, 0.38, 0.40), smoothstep(0.0, 0.40, up));
    color = mix(color, vec3(0.42, 0.22, 0.50), smoothstep(0.28, 0.80, up));
    color = mix(color, vec3(0.10, 0.10, 0.32), smoothstep(0.70, 1.30, up));
    color += stars(far, 12.0, 0.4) * smoothstep(0.55, 1.1, up) * 0.9;
    // The Milky Way starts to show.
    float band = far.y - 0.86 - far.x * 0.34;
    color += vec3(0.42, 0.34, 0.62) * exp(-band * band * 26.0) * clouds(far * 0.55) * 0.55 * smoothstep(0.5, 1.0, up);
    float d = length(far - sun);
    float veil = clouds(far * vec2(0.09, 0.55) + vec2(uTime * 0.003, 0.4));
    color = mix(color, mix(vec3(1.0, 0.62, 0.42), vec3(0.70, 0.32, 0.50), smoothstep(0.2, 0.8, up)), smoothstep(0.50, 0.72, veil) * 0.62);
    color += vec3(1.0, 0.56, 0.22) * exp(-d * 2.4) * 0.55;
    // The sun wavers in the hot air.
    float hot = 0.010 * sin(p.y * 60.0 - uTime * 2.4) * smoothstep(0.25, -0.05, p.y);
    float disc = length(far - sun + vec2(hot, 0.0));
    color = mix(color, mix(vec3(1.0, 0.70, 0.30), vec3(1.0, 0.95, 0.74), smoothstep(-0.10, 0.22, p.y)), smoothstep(0.205, 0.195, disc));

    for (int i = 0; i < 4; i++) {
        float n = float(i);
        float depth = n / 3.0;
        vec2 q = p + uPan * (0.10 + 0.13 * n);
        float top = crest(q.x, n);

        if (i == 2) {
            // Five camels follow each other along the crest of the third dune.
            float walk = uTime * 0.045;
            float x = (q.x - walk) / 0.34;
            float id = floor(x + 0.5);
            float place = mod(id, 11.0);
            if (place < 5.0) {
                float at = id * 0.34 + walk;
                vec2 f = vec2(q.x - at, q.y - crest(at, n) - 0.088 - 0.003 * sin(uTime * 4.4 + id)) / 0.105;
                float c = camel(f, uTime * 2.2 + id * 1.9);
                vec3 dark = mix(vec3(0.16, 0.07, 0.13), vec3(0.85, 0.35, 0.20), smoothstep(-0.10, 0.0, c) * 0.35);
                // A rider or a load on every other camel.
                float load = min(segment(f, vec2(-0.08, 0.55), vec2(-0.08, 0.78)) - 0.11, length(f - vec2(-0.05, 1.02)) - 0.105);
                if (mod(id, 2.0) > 0.5) load = length(max(abs(f - vec2(-0.08, 0.46)) - vec2(0.24, 0.10), 0.0)) - 0.06;
                color = mix(color, dark, smoothstep(0.045, -0.02, c));
                color = mix(color, mix(vec3(0.52, 0.13, 0.12), vec3(0.20, 0.16, 0.34), step(0.5, mod(id, 2.0))), smoothstep(0.045, -0.02, load));
            }
        }

        float h = top - q.y;
        if (h < -0.01) continue;
        // One side of every dune is lit. The line between light and shade winds down from the crest.
        float down = q.x + h * (0.55 + 0.25 * sin(n * 2.0 + q.x));
        float slope = crest(down + 0.07, n) - crest(down, n);
        float wind = noise3(vec2(q.x * 0.20 + n * 0.3, h * 0.35)).g - 0.52;
        float lit = smoothstep(-0.020, 0.020, -slope + wind * 0.055 * smoothstep(0.0, 0.25, h) + h * 0.02);
        vec3 shade = mix(vec3(0.62, 0.30, 0.38), vec3(0.22, 0.09, 0.20), depth);
        vec3 light = mix(vec3(1.0, 0.64, 0.42), vec3(0.96, 0.50, 0.22), depth);
        vec3 sand = mix(shade, light, lit * (1.0 - 0.45 * smoothstep(0.0, 0.7, h)));
        // Ripples of the wind.
        float ripple = sin((q.y * (46.0 - 8.0 * n) + wind * 16.0 + q.x * (7.0 + 2.0 * n)) * 1.6);
        sand *= 1.0 + 0.075 * ripple * smoothstep(0.02, 0.18, h) * (0.3 + depth);
        // The crest catches the last light, and the wind takes sand from it.
        sand += vec3(1.0, 0.60, 0.28) * exp(-h * 42.0) * (0.25 + 0.4 * lit);
        sand += vec3(1.0, 0.80, 0.50) * step(0.988, hash2(floor(q * 170.0) + n)) * lit * (0.2 + 0.3 * sin(uTime * 2.0 + hash2(floor(q * 170.0)) * 50.0)) * depth;
        color = mix(color, sand, smoothstep(-0.005, 0.005, h));
        color += vec3(1.0, 0.55, 0.30) * exp(-abs(h) * 11.0) * 0.10 * (1.0 - depth);
    }
    // Sand blows across in long wisps.
    float gust = noise3(vec2(p.x * 0.16 - uTime * 0.05, p.y * 1.3 + 0.10 * sin(p.x * 1.4 + uTime * 0.4))).r;
    color = mix(color, vec3(1.0, 0.68, 0.44), smoothstep(0.62, 0.95, gust) * smoothstep(0.15, -0.35, p.y) * 0.36);
    color += vec3(1.0, 0.45, 0.20) * exp(-abs(p.x - sun.x) * 1.5 - abs(p.y - 0.0) * 3.5) * 0.16;
    return vec4(color, 1.0);
}
