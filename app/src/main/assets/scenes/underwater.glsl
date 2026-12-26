// The camera image under water, with dancing light, bubbles and waves around the frame.
float caustic(vec2 p) {
    float t = uTime * 0.022;
    vec2 bend = (noise3(p * 0.5 + t).rg - 0.45) * 0.16;
    float x = noise3(p + bend + vec2(t, -t * 0.7)).b;
    float y = noise3(p * 0.86 - bend + vec2(-t * 0.8, t * 0.6) + 0.37).b;
    return min(x, y) * 0.55 + x * y * 1.15;
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    float e = 0.01;
    vec2 out2 = vec2(frameDistance(p + vec2(e, 0.0)) - d, frameDistance(p + vec2(0.0, e)) - d) / e;
    // Rings run outwards from the frame.
    float fade = exp(-max(d, 0.0) * 4.6) * uPresence;
    float ring = sin(d * 62.0 - uTime * 4.6) * fade;
    float ring2 = cos(d * 62.0 - uTime * 4.6) * fade;
    vec2 swell = noise3(p * 0.33 + vec2(uTime * 0.018, -uTime * 0.013)).rg - 0.45;
    vec2 swell2 = noise3(p * 0.95 - uTime * 0.021).gr - 0.45;
    vec2 bend = swell * 0.11 + swell2 * 0.035 + out2 * ring2 * 0.016;

    vec3 seen;
    seen.r = camera(p + bend * 1.10, 1.4).r;
    seen.g = camera(p + bend, 1.4).g;
    seen.b = camera(p + bend * 0.90, 1.4).b;
    float up = p.y * 0.5 + 0.5;
    vec3 sea = mix(vec3(0.005, 0.12, 0.28), vec3(0.06, 0.62, 0.70), smoothstep(0.0, 1.0, up + swell.x * 0.35));
    vec3 color = mix(seen * vec3(0.42, 0.90, 1.0), sea, 0.52);

    float net = caustic(p * 0.62 + bend * 0.7);
    float net2 = caustic(p * 0.62 + bend * 0.7 + 0.006);
    color += vec3(0.62, 1.0, 0.90) * smoothstep(0.34, 0.95, net) * (0.35 + 0.75 * up) * 0.62;
    color += vec3(0.25, 0.55, 0.65) * clamp((net - net2) * 5.0, -0.12, 0.35);
    // Sunbeams from above.
    vec2 ray = p - vec2(0.12, 1.75);
    float beam = noise3(vec2(ray.x / -ray.y * 0.85 + uTime * 0.006, uTime * 0.009)).r;
    color += vec3(0.55, 0.95, 0.88) * smoothstep(0.46, 0.80, beam) * smoothstep(-1.0, 0.9, p.y) * 0.42;
    // Light on the waves around the frame.
    color += vec3(0.72, 1.0, 0.96) * smoothstep(0.35, 1.0, ring) * 0.34;
    color -= vec3(0.10, 0.14, 0.12) * smoothstep(-0.3, -1.0, ring);

    // Bubbles rise in three depths.
    for (int i = 0; i < 4; i++) {
        float n = float(i);
        float cells = 13.0 - n * 2.7;
        vec2 q = p * cells;
        float column = floor(q.x);
        q.y -= uTime * (0.55 + 0.35 * hash1(column + n * 9.0)) + hash1(column * 1.7 + n) * 20.0;
        vec2 r = hash22(vec2(column, floor(q.y)) + n * 27.0);
        if (r.x > 0.30) continue;
        float size = 0.10 + 0.20 * r.y;
        vec2 w = (vec2(fract(q.x) - 0.5 - 0.13 * sin(uTime * 2.2 + r.y * 30.0), fract(q.y) - 0.5)) / size;
        float m = length(w);
        float inside = smoothstep(1.0, 0.92, m);
        vec3 lens = camera(p - w * 0.06, 1.8) * vec3(0.62, 1.0, 1.06) + vec3(0.02, 0.10, 0.12);
        lens += vec3(0.55, 0.95, 1.0) * smoothstep(0.58, 1.0, m) * 0.62;
        lens += (0.5 + 0.5 * cos(vec3(0.0, 2.1, 4.2) + m * 6.0 + w.y * 2.0)) * smoothstep(0.5, 0.95, m) * 0.16;
        lens += vec3(1.0) * (smoothstep(0.26, 0.10, length(w - vec2(-0.38, 0.45))) + 0.45 * smoothstep(0.16, 0.05, length(w - vec2(0.42, -0.48))));
        color = mix(color, lens, inside * 0.92);
    }
    color += stars(p + vec2(sin(uTime * 0.1) * 0.1, uTime * 0.012), 20.0, 0.3) * vec3(0.55, 0.95, 0.90) * 0.35;
    color += vec3(0.45, 0.95, 0.95) * exp(-max(d, 0.0) * 30.0) * 0.35;
    return vec4(color, 0.96);
}
