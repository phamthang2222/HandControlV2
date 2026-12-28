// Soap bubbles drift over the screen. Each one shows the room upside down, in the colors of its film.
// Colors of a film of soap that is t thick.
vec3 film(float t) { return vec3(0.62, 0.60, 0.72) + vec3(0.36, 0.30, 0.28) * cos(vec3(0.0, 2.2, 4.3) + t * 6.283); }

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    // The room behind is out of focus, in the colors of a summer evening.
    vec3 seen = camera(p, 3.4);
    float light = luma(seen);
    float haze = clouds(p * 0.22 + vec2(uTime * 0.004, -uTime * 0.006));
    vec3 color = mix(vec3(0.20, 0.22, 0.52), vec3(0.98, 0.62, 0.68), smoothstep(0.75, -0.95, p.y + (haze - 0.5) * 0.7));
    color = mix(color, vec3(0.38, 0.78, 0.88), smoothstep(0.48, 0.75, haze) * 0.45);
    color *= 0.36 + 0.88 * light;
    color = mix(color, seen, 0.26);
    // Spots of light, far away.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 q = p * (3.6 + n * 2.6) + vec2(uTime * 0.03, uTime * (0.05 + 0.03 * n)) + n * 5.0;
        vec2 r = hash22(floor(q) + n * 11.0);
        float size = 0.16 + 0.15 * r.x;
        float spot = length(fract(q) - 0.32 - r * 0.36);
        color += mix(vec3(1.0, 0.72, 0.52), vec3(0.55, 0.72, 1.0), r.y) * (smoothstep(size, size * 0.86, spot) * 0.10 + smoothstep(0.03, 0.0, abs(spot - size * 0.95)) * 0.07) * step(0.42, r.x) * (0.7 + 0.3 * sin(uTime * 0.7 + r.y * 30.0));
    }

    // Five layers of bubbles, from small ones far away to large ones in front.
    for (int i = 0; i < 5; i++) {
        float n = float(i);
        float cells = 9.5 - n * 1.95;
        vec2 q = p * cells;
        float column = floor(q.x);
        q.y -= uTime * (0.30 + 0.05 * n) * (0.75 + 0.5 * hash1(column + n * 9.0)) + hash1(column + n * 3.0) * 9.0;
        vec2 id = vec2(column, floor(q.y));
        vec2 r = hash22(id + n * 19.0);
        if (r.x > 0.50) continue;
        float size = 0.20 + 0.17 * r.y;
        vec2 f = fract(q) - 0.5;
        f -= vec2((0.48 - size) * sin(uTime * 0.55 + r.x * 40.0), (0.47 - size) * (r.x * 4.0 - 1.0) * 0.8);
        // They wobble as they rise.
        float a = atan(f.y, f.x);
        f *= 1.0 + 0.022 * sin(a * 2.0 + uTime * 2.6 + r.y * 20.0) + 0.012 * sin(a * 3.0 - uTime * 3.4);
        vec2 b = f / size;
        float e = length(b);
        if (e > 1.12) continue;
        vec2 middle = p - f / cells;
        // A bubble that comes to the frame gets thin and bursts.
        float room = frameDistance(middle);
        float alive = smoothstep(0.0, 0.05, room - size / cells * 0.6);
        float ring = (1.0 - alive) * step(0.001, alive);
        float k = e * e;
        float z = sqrt(max(1.0 - k, 0.0));
        // Through the middle the room is upright, along the rim it is turned over.
        vec2 bent = middle - b * size / cells * (2.6 - 3.4 * smoothstep(0.95, 0.1, e));
        vec3 inner = camera(clamp(bent, vec2(-1.0), vec2(1.0)), 1.6);
        // The film gets thicker towards the bottom, and it swirls.
        float swirl = noise3(b * 0.23 + r * 3.0 + vec2(uTime * 0.018, -uTime * 0.012)).r;
        vec3 tint2 = film(k * 0.95 - b.y * 0.34 + swirl * 1.15 + r.y + uTime * 0.03);
        float rim = pow(clamp(e, 0.0, 1.0), 4.0);
        float cover = smoothstep(1.02, 0.98, e) * alive;
        vec3 ball = mix(color, inner, 0.52 + 0.20 * z);
        ball = mix(ball, ball * (0.42 + tint2) + tint2 * 0.06, 0.16 + 0.60 * k);
        ball += tint2 * rim * 0.46;
        ball += vec3(1.0) * smoothstep(0.90, 0.985, e) * 0.16;
        // A window shines on it, and again at the other side.
        vec2 w = turn(-0.75) * b;
        float pane = smoothstep(0.075, 0.0, abs(length(w - vec2(0.0, 0.06)) - 0.64) - 0.03) * smoothstep(0.34, 0.20, abs(w.x)) * step(0.0, w.y);
        ball += vec3(1.0, 0.98, 0.95) * pane * 0.80;
        vec2 w2 = b - vec2(0.44, -0.54);
        ball += vec3(1.0, 0.92, 0.88) * exp(-dot(w2, w2) * 34.0) * 0.62;
        color = mix(color, ball, cover);
        // Drops fly off as it bursts.
        float drops = smoothstep(0.42, 0.18, length(vec2(fract(a * 2.2) - 0.5, (e - 1.03) * 5.0)));
        color += tint2 * drops * ring * 0.9;
    }
    // Glitter in the air.
    vec2 g = p * 17.0 + vec2(0.4 * sin(p.y * 5.0 + uTime * 0.5), -uTime * 0.4);
    vec2 r = hash22(floor(g));
    vec2 f = abs(fract(g) - 0.25 - r * 0.5);
    color += film(r.y) * (0.0022 / (f.x * f.y * 6.0 + dot(f, f) * 1.4 + 0.0022)) * smoothstep(0.24, 0.0, length(f)) * step(0.70, r.x) * pow(0.5 + 0.5 * sin(uTime * 1.9 + r.y * 50.0), 3.0) * 0.9;
    color += vec3(1.0, 0.86, 0.95) * exp(-max(d, 0.0) * 15.0) * 0.24;
    return vec4(color, 0.95);
}
