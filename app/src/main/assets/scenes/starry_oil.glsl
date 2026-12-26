// The camera image as an oil painting in swirling blue and yellow strokes.
vec2 whirlAt(float n) {
    return n < 0.5 ? vec2(-0.20, 0.62) : n < 1.5 ? vec2(0.24, 0.30) : n < 2.5 ? vec2(-0.30, -0.30) : vec2(0.18, -0.68);
}
// The way the brush moves at p.
vec2 flow(vec2 p) {
    vec2 n = noise3(p * 0.20 + 0.3).rg - 0.45;
    vec2 v = vec2(1.0, 0.0) * 0.55 + vec2(n.y, -n.x) * 2.2;
    for (int i = 0; i < 4; i++) {
        vec2 q = p - whirlAt(float(i));
        float turnWay = mod(float(i), 2.0) < 0.5 ? 1.0 : -1.0;
        v += turnWay * vec2(-q.y, q.x) * 11.0 * exp(-dot(q, q) * 17.0);
    }
    // Around the frame, the strokes run along its edge.
    float d = frameDistance(p);
    float e = 0.012;
    vec2 out2 = vec2(frameDistance(p + vec2(e, 0.0)) - d, frameDistance(p + vec2(0.0, e)) - d) / e;
    v = mix(v, vec2(-out2.y, out2.x) * 1.4, exp(-max(d, 0.0) * 9.0));
    return normalize(v + 1e-4);
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    vec2 v = flow(p);
    vec2 across = vec2(-v.y, v.x);
    // Smearing noise along the flow turns it into strokes. The smear moves, so the paint flows.
    float stroke = 0.0, relief = 0.0, total = 0.0;
    float t = fract(uTime * 0.16);
    vec2 a = p, b = p;
    for (int i = 0; i < 6; i++) {
        float n = float(i);
        float phase = fract((n + 0.5) / 12.0 + t);
        float w1 = 0.5 - 0.5 * cos((0.5 + (n + 0.5) / 12.0 - t + 1.0) * 2.0 * PI);
        float w2 = 0.5 - 0.5 * cos((0.5 - (n + 0.5) / 12.0 - t + 1.0) * 2.0 * PI);
        w1 = 0.35 + 0.65 * w1;
        w2 = 0.35 + 0.65 * w2;
        a += v * 0.0085;
        b -= v * 0.0085;
        stroke += noise3(a * 4.2).r * w1 + noise3(b * 4.2).r * w2;
        relief += noise3((a + across * 0.004) * 4.2).r * w1 + noise3((b + across * 0.004) * 4.2).r * w2;
        total += w1 + w2;
    }
    stroke /= total;
    relief /= total;
    float body = smoothstep(0.30, 0.62, stroke);

    // Every stroke takes one color from the image under it.
    vec3 seen = camera(p + across * (stroke - 0.45) * 0.10 + v * (body - 0.5) * 0.02, 2.6);
    float light = luma(seen);
    vec3 night = mix(vec3(0.015, 0.045, 0.20), vec3(0.06, 0.24, 0.62), smoothstep(0.05, 0.40, light));
    night = mix(night, vec3(0.22, 0.56, 0.80), smoothstep(0.40, 0.68, light));
    night = mix(night, vec3(0.62, 0.80, 0.74), smoothstep(0.66, 0.88, light));
    night = mix(night, vec3(0.98, 0.82, 0.38), smoothstep(0.86, 1.0, light));
    vec3 color = mix(night, seen * vec3(0.80, 0.88, 1.05), 0.22);
    color *= 0.78 + 0.42 * body;
    color = mix(color, vec3(0.08, 0.30, 0.55), smoothstep(0.50, 0.30, stroke) * 0.35);
    color += vec3(0.20, 0.28, 0.24) * smoothstep(0.50, 0.66, stroke) * 0.45;

    // Stars and a moon sit in the middle of the whirls.
    for (int i = 0; i < 4; i++) {
        float n = float(i);
        vec2 q = p - whirlAt(n);
        float size = n < 0.5 ? 0.085 : 0.045 + 0.012 * n;
        float r = length(q) / size + (stroke - 0.46) * 2.4;
        float pulse = 0.88 + 0.12 * sin(uTime * 1.4 + n * 2.0);
        color = mix(color, vec3(0.98, 0.74, 0.18), smoothstep(3.2, 0.8, r) * (0.30 + 0.45 * body) * pulse);
        color = mix(color, vec3(0.72, 0.86, 0.68), smoothstep(0.35, 0.0, abs(r - 2.35)) * body * 0.55);
        color = mix(color, vec3(1.0, 0.95, 0.66), smoothstep(1.15, 0.7, r) * (0.75 + 0.25 * body));
    }
    // A golden edge around the frame.
    color = mix(color, vec3(1.0, 0.76, 0.24) * (0.65 + 0.6 * body), exp(-max(d, 0.0) * 24.0) * 0.72);
    // Thick paint catches the light.
    float shine = (stroke - relief) * 7.5;
    color += vec3(0.95, 0.95, 0.85) * clamp(shine, -0.15, 0.30) * 0.55;
    return vec4(color, 0.96);
}
