// A peacock spreads its tail around the frame.
vec4 scene(vec2 p) {
    float d = frameDistance(p);
    vec2 center = frameCenter();
    vec2 q = p - center;
    float r = length(q);
    float a = atan(q.x, q.y);
    vec3 seen = camera(p, 2.4);
    float light = luma(seen);
    vec3 color = mix(vec3(0.004, 0.050, 0.070), vec3(0.02, 0.20, 0.20), light);

    // The feathers sit in rows, which start around the frame. The inner rows lie on the outer ones.
    float around = length(uCorners[0] - center) + length(uCorners[1] - center) + length(uCorners[2] - center) + length(uCorners[3] - center);
    float start = mix(0.02, clamp(around * 0.23, 0.10, 0.42), uPresence);
    float breath = 0.012 * sin(uTime * 0.8);
    float here = floor((r - start) / 0.135);
    for (int i = 0; i < 5; i++) {
        float n = here + 3.0 - float(i);
        if (n < 0.0) continue;
        // Where the eyes of this row are, and how many feathers it has.
        float at = start + breath + 0.135 * n + 0.045;
        float count = floor(13.0 + 3.5 * n);
        float s = (a / (2.0 * PI) + 0.004 * sin(uTime * 0.6 + n * 0.9)) * count + 0.5 * mod(n, 2.0);
        float id = mod(floor(s), count);
        float rnd = hash2(vec2(id, n + 3.0));
        // f is 0 in the middle of the eye, in units of the screen, and y points outwards.
        float across = (fract(s) - 0.5) / count * 2.0 * PI * r;
        vec2 f = vec2(across, r - at - 0.014 * (rnd - 0.5));
        float size = (PI / count) * at * 1.16;
        f /= size;
        // The outline of a feather: round at the top, open towards the middle of the tail.
        float edge = f.y > 0.0 ? length(f * vec2(1.0, 0.80)) - 1.0 : abs(f.x) - 1.0 + 0.10 * f.y;
        // Barbs fringe the edge.
        float along = f.y + abs(f.x) * 0.75;
        float barb = 0.5 + 0.5 * sin(along * 46.0 + rnd * 9.0);
        edge += 0.055 * barb;
        if (edge > 0.06 || f.y < -4.5) continue;
        float cover = smoothstep(0.05, -0.05, edge);
        // Light runs over the tail in waves, and every feather shimmers in turn.
        float shimmer = 0.5 + 0.5 * sin(n * 0.95 - uTime * 1.3 + 0.9 * sin(a * 2.0 + uTime * 0.25) + rnd * 1.2);
        float hue = 0.5 + 0.5 * sin(along * 1.6 + shimmer * 2.4 + rnd * 2.0);
        vec3 plume = mix(vec3(0.01, 0.22, 0.22), vec3(0.10, 0.56, 0.28), hue);
        plume = mix(plume, vec3(0.62, 0.62, 0.16), smoothstep(0.60, 1.0, hue) * 0.42);
        plume *= 0.54 + 0.24 * barb + (0.24 + 0.26 * barb) * shimmer;
        plume *= 1.0 - 0.72 * smoothstep(-0.65, -2.1, f.y);
        // The shaft.
        plume = mix(plume, vec3(0.95, 0.88, 0.62), smoothstep(0.055, 0.02, abs(f.x)) * step(f.y, -0.45) * 0.72);
        // The eye: copper, gold, turquoise, and a heart of deep blue.
        vec2 e = vec2(f.x, f.y * 0.86 + 0.06) * 1.24;
        float eye = length(e);
        vec3 ring = mix(vec3(0.72, 0.42, 0.12), vec3(0.36, 0.62, 0.16), smoothstep(0.62, 0.82, eye));
        ring *= (0.50 + 0.72 * shimmer) * (0.66 + 0.44 * barb);
        plume = mix(plume, ring, smoothstep(0.82, 0.76, eye));
        plume = mix(plume, mix(vec3(0.30, 0.13, 0.05), vec3(0.74, 0.36, 0.13), shimmer) * (0.74 + 0.34 * barb), smoothstep(0.64, 0.58, eye));
        float disc = length((e - vec2(0.0, -0.05)) * vec2(1.0, 1.08));
        plume = mix(plume, mix(vec3(0.01, 0.42, 0.52), vec3(0.22, 0.95, 0.84), shimmer) * (0.80 + 0.22 * barb), smoothstep(0.48, 0.43, disc));
        // The heart has a notch at the bottom.
        vec2 h = e - vec2(0.0, -0.06);
        float heart = length(h * vec2(1.0, 1.10)) - 0.285 + 0.17 * smoothstep(0.16, 0.0, abs(h.x)) * step(h.y, 0.0);
        plume = mix(plume, mix(vec3(0.035, 0.035, 0.26), vec3(0.18, 0.12, 0.62), shimmer), smoothstep(0.03, -0.02, heart));
        plume += vec3(0.65, 0.95, 1.0) * smoothstep(0.42, 0.0, length((e - vec2(-0.15, 0.20)) * vec2(1.0, 1.6))) * (0.12 + 0.26 * shimmer);
        // Each feather throws a shadow on the one below.
        color *= 1.0 - 0.62 * smoothstep(0.06, -0.10, edge);
        color = mix(color, plume, cover);
    }
    // The room shows through a little.
    color *= 0.48 + 0.92 * light;
    color = mix(color, seen * vec3(0.55, 0.95, 0.85), 0.10);
    // Gold thread closes the tail around the frame.
    float band = r - start - breath;
    float inside = smoothstep(0.012, -0.012, band) * step(0.0, d) * uPresence;
    float scale = 0.0;
    vec2 g = vec2(a / (2.0 * PI) * 64.0, d * 26.0);
    g.x += 0.5 * mod(floor(g.y), 2.0);
    vec2 c = vec2(fract(g.x) - 0.5, fract(g.y));
    scale = smoothstep(0.10, 0.0, abs(length(c * vec2(1.0, 0.9)) - 0.52));
    vec3 neck = mix(vec3(0.015, 0.08, 0.34), vec3(0.05, 0.46, 0.72), 0.5 + 0.5 * sin(d * 20.0 - uTime * 1.3 + c.y * 2.0));
    neck = mix(neck, vec3(0.55, 0.92, 0.95), scale * 0.42) * (0.62 + 0.62 * light);
    color = mix(color, neck, inside);
    // Specks of gold drift by.
    vec2 m = p * 13.0 + vec2(0.4 * sin(p.y * 4.0 + uTime * 0.4), -uTime * 0.3);
    vec2 z = hash22(floor(m));
    color += vec3(1.0, 0.86, 0.45) * smoothstep(0.09, 0.0, length(fract(m) - 0.2 - z * 0.6)) * step(0.72, z.x) * (0.4 + 0.4 * sin(uTime * 2.0 + z.y * 40.0));
    color += vec3(0.25, 0.95, 0.75) * exp(-max(d, 0.0) * 16.0) * 0.30;
    return vec4(color, 0.95);
}
