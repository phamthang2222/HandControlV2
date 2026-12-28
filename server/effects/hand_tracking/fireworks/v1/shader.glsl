// Fireworks over a bay. The city and the lights are mirrored in the water.
const float WATER = -0.42;

// Colors of the sparks, all around the rainbow.
vec3 fire(float n) { return 0.58 + 0.42 * cos(vec3(0.0, 2.1, 4.2) + n * 6.283); }

// One rocket: it climbs, bursts into shells of sparks and falls slowly.
vec3 rocket(vec2 p, float n) {
    float time = uTime * 0.30 + n * 0.37;
    float round2 = floor(time);
    float t = fract(time);
    vec2 r = hash22(vec2(n * 3.0 + 1.0, round2));
    vec2 at = vec2((r.x - 0.5) * 2.5, 0.30 + 0.50 * r.y);
    float kind = hash2(vec2(round2, n + 9.0));
    vec3 color = fire(kind * 3.0 + n * 0.21);
    if (t < 0.22) {
        float climb = t / 0.22;
        vec2 q = p - vec2(at.x + 0.02 * sin(climb * 20.0), mix(WATER, at.y, 1.0 - (1.0 - climb) * (1.0 - climb)));
        float tail = smoothstep(0.009, 0.0, abs(q.x)) * smoothstep(-0.24, 0.0, q.y) * step(q.y, 0.0);
        return vec3(1.0, 0.78, 0.48) * (tail * 0.7 + 0.00016 / (dot(q, q) + 0.0001)) * (1.0 - climb * 0.6);
    }
    t = (t - 0.22) / 0.78;
    float open = 1.0 - exp(-t * 5.5);
    float reach = (0.46 + 0.26 * r.x) * open;
    vec2 q = p - at + vec2(0.0, 0.26 * t * t);
    float d = length(q);
    vec3 light = color * exp(-d * 4.0) * exp(-t * 3.5) * 0.60 + vec3(1.0, 0.95, 0.85) * exp(-d * 16.0) * exp(-t * 16.0) * 1.8;
    if (d > reach * 1.25 + 0.05) return light;
    float fade = (1.0 - t) * smoothstep(1.0, 0.72, t);
    float a = atan(q.y, q.x) / (2.0 * PI);
    for (int i = 0; i < 4; i++) {
        float k = float(i);
        float shell = 1.0 - 0.24 * k;
        float count = floor(26.0 * shell) + 3.0;
        float s = a * count + k * 0.37;
        float id = mod(floor(s), count);
        float rnd = hash2(vec2(id, k * 7.0 + round2 + n * 13.0));
        float far = reach * shell * (0.90 + 0.16 * rnd);
        float across = (fract(s) - 0.5) / count * 2.0 * PI * d;
        // Willows leave long golden tails, the others short ones.
        float length2 = kind > 0.66 ? 0.80 : 0.34;
        float along = d - far;
        float tail = smoothstep(-length2 * far, 0.0, along) * step(along, 0.0);
        float twinkle = 0.55 + 0.45 * sin(uTime * 22.0 + rnd * 60.0) * smoothstep(0.35, 0.8, t);
        vec3 tint = kind > 0.66 ? vec3(1.0, 0.72, 0.32) : mix(color, fire(kind * 3.0 + n * 0.21 + 0.33), step(1.5, k));
        float head = 0.00020 / (across * across + along * along + 0.00008);
        light += (tint * tail * tail * smoothstep(0.0085, 0.0, abs(across)) * 1.15 + mix(tint, vec3(1.0), 0.35) * min(head, 1.8) * twinkle * 1.25) * fade;
    }
    return light;
}

vec3 night(vec2 p, float mirrored) {
    float up = clamp((p.y - WATER) / 1.5, 0.0, 1.0);
    vec3 color = mix(vec3(0.24, 0.13, 0.32), vec3(0.025, 0.03, 0.12), smoothstep(0.0, 0.65, up));
    color += stars(p + uPan * 0.05, 12.0, 0.35) * smoothstep(0.25, 0.6, up) * 0.5 * (1.0 - mirrored);
    vec3 light = vec3(0.0);
    for (int i = 0; i < 6; i++) light += rocket(p + uPan * 0.12, float(i));
    // Smoke from earlier rockets is lit by the new ones.
    float smoke = clouds(p * vec2(0.22, 0.30) + vec2(uTime * 0.006, 0.0));
    color += vec3(0.20, 0.15, 0.30) * smoothstep(0.42, 0.75, smoke) * smoothstep(0.1, 0.5, up) * 0.5;
    color += light;

    // Two rows of towers with lit windows.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        float wide = 0.105 + n * 0.045;
        float x = (p.x + uPan.x * (0.16 + n * 0.08)) / wide + n * 13.0;
        float id = floor(x);
        vec2 r = hash22(vec2(id, n * 3.0));
        float mid = exp(-p.x * p.x * 1.2);
        float top = WATER + 0.10 + (0.16 + 0.26 * mid * (1.0 - n * 0.35)) * r.x + 0.03 * n * r.y;
        // Some roofs are stepped, some have a mast.
        float f = abs(fract(x) - 0.5);
        top -= step(0.30, f) * step(0.5, r.y) * 0.030;
        float mast = step(f, 0.035) * step(0.72, r.y) * 0.09;
        vec3 wall = mix(vec3(0.11, 0.07, 0.19), vec3(0.045, 0.03, 0.10), n);
        vec2 w = vec2(fract(x) * (4.0 + n), p.y * (34.0 - n * 8.0));
        vec2 pane = fract(w);
        float lit = step(0.50, hash2(floor(w) + id * 9.0)) * smoothstep(0.18, 0.28, pane.x) * smoothstep(0.92, 0.82, pane.x) * step(0.35, pane.y);
        vec3 lamp = mix(vec3(1.0, 0.74, 0.40), vec3(0.62, 0.85, 1.0), step(0.75, hash2(floor(w) + id)));
        wall += lamp * lit * (0.30 + 0.45 * hash2(floor(w) + 3.0)) * step(p.y, top - 0.012);
        color = mix(color, wall, smoothstep(0.003, -0.003, p.y - top - mast));
        // A red light blinks on every mast.
        vec2 tip = vec2((fract(x) - 0.5) * wide, p.y - top - 0.09);
        color += vec3(1.0, 0.10, 0.08) * 0.00005 / (dot(tip, tip) + 0.00005) * step(0.72, r.y) * (0.5 + 0.5 * sin(uTime * 3.0 + id));
    }
    // Lamps along the quay.
    float lampX = fract((p.x + uPan.x * 0.24) * 7.0) - 0.5;
    vec2 l = vec2(lampX / 7.0, p.y - WATER - 0.022);
    color += vec3(1.0, 0.70, 0.36) * min(0.00006 / (dot(l, l) + 0.00004), 1.2);
    return color;
}

vec4 scene(vec2 p) {
    float down = WATER - p.y;
    if (down <= 0.0) return vec4(night(p, 0.0), 1.0);
    vec2 water = vec2(p.x * 0.34, 0.38 / (down + 0.09));
    float ripple = noise3(water + vec2(0.0, uTime * 0.04)).r + noise3(water * 2.2 - vec2(0.0, uTime * 0.06)).g - 0.98;
    vec2 q = vec2(p.x + ripple * 0.12 * (0.2 + down), WATER + down * 1.45 + ripple * 0.42 * (0.1 + down));
    vec3 color = night(q, 1.0) * vec3(0.66, 0.68, 0.80) + vec3(0.01, 0.015, 0.05);
    color += vec3(0.50, 0.45, 0.75) * smoothstep(0.18, 0.5, ripple) * 0.12;
    // Boats with lanterns watch from the bay.
    for (int i = 0; i < 4; i++) {
        float n = float(i);
        float deep = 0.07 + 0.13 * n;
        float size = 0.055 + 0.17 * deep;
        vec2 f = (p + uPan * (0.3 + deep) - vec2(mod(n * 1.27 + 0.4 + uTime * 0.012 * (1.0 + n), 3.6) - 1.8, WATER - deep + 0.004 * sin(uTime * 1.2 + n * 2.0))) / size;
        float hull = smoothstep(0.03, -0.03, max(abs(f.x) - 1.0 - f.y * 0.35, max(f.y - 0.12 - 0.16 * f.x * f.x, -0.16 - f.y)));
        float roof = smoothstep(0.03, -0.03, max(abs(f.x) - 0.42, abs(f.y - 0.44 + 0.22 * f.x * f.x) - 0.05));
        float post = smoothstep(0.05, 0.0, abs(abs(f.x) - 0.34)) * step(0.0, f.y) * step(f.y, 0.42);
        color += vec3(1.0, 0.52, 0.20) * exp(-dot(f * vec2(0.8, 1.2), f * vec2(0.8, 1.2)) * 1.6) * 0.50;
        color = mix(color, vec3(0.09, 0.045, 0.08), max(max(hull, roof), post * 0.8));
        vec2 c = f - vec2(0.0, 0.24);
        color += vec3(1.0, 0.72, 0.36) * exp(-dot(c, c) * 26.0) * 1.1;
    }
    return vec4(color, 1.0);
}
