// A lighthouse in a storm. Its beam sweeps over high waves.
const vec2 ROCK = vec2(0.62, -0.18);

vec4 scene(vec2 p) {
    vec2 far = p + uPan * 0.06;
    // Lightning, far away behind the clouds.
    float strike = floor(uTime * 0.42);
    float beat = fract(uTime * 0.42);
    float flash = step(0.35, hash1(strike)) * (exp(-beat * 16.0) + 0.7 * exp(-abs(beat - 0.10) * 40.0));
    float boltX = -1.2 + 1.3 * hash1(strike + 0.4);

    float up = clamp(p.y + 0.3, 0.0, 1.5);
    vec3 color = mix(vec3(0.24, 0.40, 0.52), vec3(0.05, 0.09, 0.19), smoothstep(0.0, 0.95, up));
    color += vec3(0.62, 0.60, 0.42) * exp(-abs(p.y + 0.16) * 6.5) * 0.30;
    // Two layers of torn clouds, lit from below by the horizon and from inside by the lightning.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        float high = 1.0 / (0.55 + max(p.y + 0.25, 0.0));
        vec2 c = vec2((far.x + 0.2) * high * (0.20 + 0.07 * n) + uTime * (0.007 + 0.006 * n), high * 0.42 + n * 0.37);
        float body = clouds(c);
        float above = clouds(c + vec2(0.012, -0.028));
        float cover = smoothstep(0.34, 0.62, body) * smoothstep(-0.12, 0.35, p.y);
        float lit = clamp(0.42 + (body - above) * 4.6, 0.0, 1.0);
        vec3 cloud = mix(vec3(0.055, 0.08, 0.15), vec3(0.36, 0.45, 0.56), lit);
        cloud += vec3(0.62, 0.68, 1.0) * flash * exp(-abs(far.x - boltX) * 1.5) * (0.35 + lit);
        color = mix(color, cloud, cover * 0.88);
    }
    // The bolt itself, with one branch.
    float jag = (noise3(vec2(p.y * 0.42, strike * 0.23)).r - 0.48) * 0.62 + (noise3(vec2(p.y * 1.9, strike * 0.31)).g - 0.52) * 0.13;
    float bolt = abs(far.x - boltX - jag);
    float fork = abs(far.x - boltX - jag - (0.42 - p.y) * 0.55 * step(p.y, 0.42) - 0.08 * sin(p.y * 24.0) * step(p.y, 0.42));
    color += vec3(0.78, 0.80, 1.0) * (0.006 / (bolt + 0.004) + 0.0022 / (fork + 0.004) * step(p.y, 0.42) * smoothstep(0.0, 0.3, p.y)) * flash * smoothstep(-0.22, -0.18, p.y) * smoothstep(1.0, 0.6, p.y) * 0.9;

    vec2 q = p + uPan * 0.22;
    vec2 light = ROCK + vec2(0.0, 0.62);
    // The lamp turns, so its beams get long and short and pass the viewer.
    float around = uTime * 0.75;
    vec2 ray = q - light;
    float len = length(ray);
    float beams = 0.0;
    for (int i = 0; i < 2; i++) {
        float a = around + float(i) * PI;
        float across = abs(ray.y + 0.05 * ray.x * sin(a));
        float reach = cos(a);
        float forward = ray.x * sign(reach);
        float wide = 0.016 + abs(forward) * (0.10 + 0.22 * abs(sin(a)));
        beams += smoothstep(wide, wide * 0.15, across) * step(0.0, forward) * abs(reach) * exp(-forward * (0.55 + 1.6 * (1.0 - abs(reach))));
    }
    float facing = pow(abs(sin(around)), 24.0);
    float wet = 0.72 + 0.45 * noise3(q * vec2(0.42, 0.75) + vec2(uTime * 0.09, uTime * 0.12)).r;
    color += vec3(1.0, 0.88, 0.58) * beams * wet * 0.62;

    // Waves in rows, from the horizon to the viewer. The cliff stands behind the third.
    for (int i = 0; i < 6; i++) {
        float n = float(i);
        float depth = n / 5.0;
        if (i == 2) {
            // The cliff, the tower and the keeper's house.
            vec2 t = q - ROCK;
            float a = abs(t.x);
            float cliff = 0.03 - 0.55 * smoothstep(0.12, 0.85, a + 0.09 * noise3(vec2(t.y * 0.8, t.x * 0.3)).r) - 0.05 * noise3(vec2(t.x * 1.5, 0.2)).g - t.y;
            vec2 grain = vec2(t.x * 0.95 + t.y * 0.15, t.y * 0.45);
            float face = clamp(0.5 + (noise3(grain).r - noise3(grain + vec2(0.03, -0.02)).r) * 4.5, 0.0, 1.0);
            vec3 stone = mix(vec3(0.045, 0.06, 0.10), vec3(0.32, 0.36, 0.42), face * 0.75);
            stone = mix(stone, vec3(0.16, 0.26, 0.20), smoothstep(0.06, 0.0, cliff) * 0.8);
            color = mix(color, stone, smoothstep(-0.005, 0.005, cliff));

            float tall = 0.56;
            float wide = 0.072 - 0.034 * clamp(t.y / tall, 0.0, 1.0);
            float round2 = clamp(t.x / wide, -1.0, 1.0);
            float tower = max(abs(t.x) - wide, max(-t.y - 0.03, t.y - tall));
            float stripe = smoothstep(0.02, -0.02, abs(fract(t.y / tall * 2.5 + 0.02 * round2 * round2) - 0.5) - 0.25);
            vec3 wall = mix(vec3(0.95, 0.93, 0.88), vec3(0.80, 0.14, 0.12), stripe) * (0.32 + 0.62 * sqrt(max(1.0 - (round2 + 0.35) * (round2 + 0.35) * 0.62, 0.0)));
            float hole = max(abs(t.x) - 0.010, abs(fract(t.y / 0.17) - 0.5) * 0.17 - 0.016);
            wall = mix(wall, vec3(1.0, 0.72, 0.30), smoothstep(0.003, -0.003, hole) * step(0.05, t.y));
            color = mix(color, wall, smoothstep(0.004, -0.004, tower));
            float gallery = max(abs(t.x) - 0.062, abs(t.y - tall - 0.004) - 0.010);
            color = mix(color, vec3(0.06, 0.06, 0.09), smoothstep(0.004, -0.003, gallery));
            float lantern = max(abs(t.x) - 0.034, abs(t.y - tall - 0.062) - 0.046);
            color = mix(color, vec3(1.0, 0.90, 0.62), smoothstep(0.004, -0.004, lantern));
            color = mix(color, vec3(0.06, 0.06, 0.09), smoothstep(0.005, 0.002, abs(abs(t.x) - 0.017)) * smoothstep(0.004, -0.004, lantern));
            float dome = max(abs(t.x) - 0.045 * sqrt(max(1.0 - (t.y - tall - 0.108) / 0.055, 0.0)), max(tall + 0.106 - t.y, t.y - tall - 0.162));
            color = mix(color, vec3(0.62, 0.10, 0.10), smoothstep(0.004, -0.004, dome));
            vec2 h = t - vec2(-0.165, 0.0);
            float home = max(abs(h.x) - 0.070, max(-h.y - 0.03, h.y - 0.075));
            color = mix(color, vec3(0.52, 0.50, 0.50) * (0.6 + 0.4 * step(h.x, 0.0)), smoothstep(0.004, -0.004, home));
            float roof = max(h.y - 0.145 + 0.85 * abs(h.x), 0.070 - h.y);
            color = mix(color, vec3(0.24, 0.08, 0.09), smoothstep(0.004, -0.004, roof));
            color = mix(color, vec3(1.0, 0.70, 0.28), smoothstep(0.004, -0.002, max(abs(abs(h.x) - 0.032) - 0.012, abs(h.y - 0.036) - 0.015)));
        }
        float speed = uTime * (0.16 + 0.16 * depth);
        vec2 w = p + uPan * (0.12 + depth * 0.42);
        // Long swell with sharp crests, and smaller waves on top.
        float s = w.x * (2.9 - 1.5 * depth) + n * 1.9 + speed * 1.6;
        float swell = 1.0 - abs(sin(s * 0.5 + 0.35 * sin(s * 0.5 + uTime * 0.2)));
        float chop = noise3(vec2(w.x * (0.95 - 0.45 * depth) + speed * 0.14, n * 0.23 + uTime * 0.012)).r;
        float high = 0.045 + 0.155 * depth;
        float top = -0.21 - 0.60 * depth * depth - 0.13 * depth + high * (swell * swell * 1.15 + (chop - 0.45) * 0.80) + 0.018 * sin(uTime * 0.8 + n * 1.3);
        float h = top - w.y;
        if (h < -0.06) continue;
        float along = h / (high * 2.2);
        // Foam runs down the face of the wave in strings.
        vec2 f = vec2(w.x * (1.15 - 0.55 * depth) + speed * 0.20 + along * 0.10, along * 0.24 + n * 0.3 - uTime * 0.012);
        vec3 foam = noise3(f);
        float lace = smoothstep(0.10, 0.0, abs(foam.r - 0.47) - 0.02) * smoothstep(1.5, 0.1, along);
        float crest = smoothstep(0.34 + 0.45 * chop, 0.0, along) * smoothstep(0.25, 0.62, swell + (foam.g - 0.5) * 0.8);
        vec3 water = mix(vec3(0.10, 0.36, 0.42), vec3(0.018, 0.07, 0.14), smoothstep(0.0, 0.85, along));
        water = mix(water, vec3(0.20, 0.34, 0.44), (1.0 - depth) * 0.55);
        water += vec3(0.10, 0.42, 0.38) * exp(-along * 5.0) * swell * 0.55;
        water = mix(water, vec3(0.72, 0.86, 0.90), clamp(lace * 0.34 + crest * 0.88, 0.0, 1.0) * (0.55 + 0.45 * depth));
        // The horizon, the lamp and the lightning shine on it.
        float gloss = smoothstep(0.55, 0.85, noise3(vec2(w.x * 0.55 + speed * 0.1, along * 0.9 + n * 0.2)).g);
        water += vec3(1.0, 0.80, 0.45) * gloss * exp(-abs(w.x - light.x) * (3.4 - 1.2 * depth)) * (0.22 + 0.45 * facing) * (1.0 - 0.3 * depth);
        water += vec3(0.45, 0.50, 0.75) * flash * (0.18 + 0.4 * gloss);
        color = mix(color, water, smoothstep(-0.005, 0.005, h));
        // Spray where the wind tears the crest.
        color += vec3(0.62, 0.78, 0.85) * exp(-abs(h) * 32.0) * smoothstep(0.55, 0.95, swell) * step(h, 0.0) * 0.32 * foam.b;
        if (i == 2) {
            // The sea breaks on the cliff.
            vec2 b = w - ROCK - vec2(0.0, -0.28);
            float burst = 0.5 + 0.5 * sin(uTime * 1.1);
            float splash = noise3(vec2(b.x * 0.75, b.y * 0.55 - uTime * 0.16)).r;
            color = mix(color, vec3(0.80, 0.90, 0.94), smoothstep(0.34, 0.72, splash + 0.30 - (b.y + 0.02) * (3.4 - 1.6 * burst)) * smoothstep(0.78, 0.30, abs(b.x)) * smoothstep(-0.14, 0.02, b.y) * 0.75);
        }
    }

    // The glow of the lamp, brightest when the beam points this way.
    color += vec3(1.0, 0.85, 0.52) * (exp(-len * 15.0) * 0.75 + exp(-len * 4.0) * 0.16 + facing * (0.010 / (len + 0.012) + exp(-len * 2.6) * 0.34));
    color += vec3(1.0, 0.92, 0.70) * facing * smoothstep(0.018, 0.0, abs(ray.y)) * exp(-abs(ray.x) * 3.2) * 0.55;
    // Rain, driven by the wind.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 r = (p + uPan * (0.3 + n * 0.3)) * vec2(24.0 - n * 9.0, 2.4 - n * 0.6);
        r.x += p.y * (8.0 - 2.5 * n);
        float column = floor(r.x);
        r.y += uTime * (4.2 + n) + hash1(column + n * 40.0) * 20.0;
        float on = step(0.55, hash2(vec2(column, floor(r.y)) + n * 5.0));
        color += vec3(0.62, 0.75, 0.88) * smoothstep(0.12, 0.0, abs(fract(r.x) - 0.5)) * smoothstep(0.0, 0.4, fract(r.y)) * smoothstep(0.62, 0.52, fract(r.y)) * on * (0.10 + n * 0.05);
    }
    return vec4(color / (1.0 + color * 0.12), 1.0);
}
