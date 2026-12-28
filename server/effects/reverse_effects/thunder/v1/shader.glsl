// A thunderstorm turns around the frame. Lightning jumps from the fingertips to the edge of the screen.
// Light of a bolt from a to b. It is thin, jagged and has a glow.
float bolt(vec2 p, vec2 a, vec2 b, float seed, float jag) {
    vec2 e = b - a;
    float size = length(e);
    vec2 way = e / max(size, 1e-4);
    vec2 w = p - a;
    float along = dot(w, way);
    float across = dot(w, vec2(-way.y, way.x));
    if (abs(across) > 0.42) return 0.0;
    float t = clamp(along / max(size, 1e-4), 0.0, 1.0);
    // Wide bends and small kinks, none at the ends.
    float bend = (noise3(vec2(along * 0.36 + seed, seed * 3.7)).r - 0.48) * 0.58 + (noise3(vec2(along * 1.5 + seed * 2.0, seed * 1.3)).g - 0.54) * 0.17;
    float d = abs(across - bend * jag * min(t * 5.0, 1.0) * min((1.0 - t) * 5.0, 1.0));
    float past = max(max(-along, along - size), 0.0);
    d = length(vec2(d, past));
    float thick = 0.0060 * (1.0 - 0.55 * t);
    return thick / (d + thick * 0.55) * smoothstep(0.30, 0.02, d);
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    vec2 center = frameCenter();
    vec2 q = p - center;
    float r = length(q);
    float wide = uCameraMap.z / uCameraMap.x;

    // The clouds turn slowly, faster near the middle.
    vec2 s = turn(uTime * 0.035 + 0.62 / (r + 0.42)) * q;
    vec2 c = s * 0.34 + vec2(0.3, uTime * 0.006);
    vec3 soft = noise3(c);
    float body = soft.r * 0.62 + noise3(c * 2.3 + soft.rg * 0.24).g * 0.38;
    float above = noise3(c + vec2(0.020, -0.030)).r * 0.62 + soft.g * 0.38;
    float lit = clamp(0.44 + (body - above) * 2.9, 0.0, 1.0);

    // Every bolt flares up, flickers and is gone.
    float flash = 0.0;
    float light = 0.0;
    for (int i = 0; i < 4; i++) {
        float n = float(i);
        float time = uTime * (0.85 + 0.12 * n) + n * 0.43;
        float strike = floor(time);
        float t = fract(time);
        float power = step(0.22, hash2(vec2(strike, n))) * exp(-t * 2.8) * (0.62 + 0.38 * sin(t * 90.0));
        vec2 rnd = hash22(vec2(strike, n * 5.0 + 2.0));
        // From a fingertip outwards, or from the sky down while there is no frame.
        vec2 from = mix(vec2((rnd.x - 0.5) * 2.0 * wide, 1.1), uCorners[i], uPresence);
        vec2 way = normalize(uCorners[i] - center + vec2(0.0, 1e-3));
        vec2 far = from + vec2(way.x * 0.45 + (rnd.x - 0.5) * 0.5, way.y > 0.0 ? 0.95 + 0.5 * rnd.y : -0.95 - 0.5 * rnd.y);
        vec2 to = mix(vec2((rnd.y - 0.5) * 2.0 * wide, -0.9), far, uPresence);
        float seed = fract(strike * 0.371 + n * 0.23);
        float main = bolt(p, from, to, seed, 1.0);
        vec2 knee = mix(from, to, 0.42);
        vec2 twig = knee + turn(rnd.x > 0.5 ? 0.75 : -0.75) * (to - from) * 0.42;
        main += bolt(p, knee, twig, seed + 0.5, 0.7) * 0.42;
        light += main * power;
        flash += power * exp(-segment(p, from, to) * 2.6);
    }
    // Arcs run along the frame all the time.
    float near = noise3(vec2(atan(q.y, q.x) * 0.55 + uTime * 0.05, uTime * 0.42)).r - 0.48;
    float kink = noise3(vec2(atan(q.y, q.x) * 2.0 - uTime * 0.1, uTime * 0.7)).g - 0.54;
    float arc = abs(d - 0.035 - 0.085 * near - 0.045 * kink);
    float arc2 = abs(d - 0.050 + 0.10 * kink + 0.05 * near);
    light += (0.0032 / (arc + 0.0022) + 0.0020 / (arc2 + 0.0020)) * smoothstep(0.22, 0.05, d) * smoothstep(-0.02, 0.01, d) * 0.72;

    vec3 seen = camera(p, 2.4);
    float room = luma(seen);
    vec3 color = mix(vec3(0.012, 0.015, 0.050), vec3(0.23, 0.27, 0.46), lit * 0.90);
    color = mix(color, vec3(0.17, 0.08, 0.32), smoothstep(0.48, 0.80, soft.b + 0.12) * 0.50);
    color *= 0.28 + 1.10 * smoothstep(0.34, 0.66, body);
    color += seen * vec3(0.20, 0.23, 0.40) * (0.45 + 1.1 * min(flash, 1.0)) * (1.0 - 0.45 * smoothstep(0.42, 0.72, body));
    color += vec3(0.42, 0.44, 0.95) * flash * (0.12 + 0.62 * lit) * (0.45 + 0.5 * room);
    // An eye of light around the frame.
    color += vec3(0.24, 0.24, 0.72) * exp(-max(d, 0.0) * 6.5) * 0.52;
    color += vec3(0.52, 0.56, 1.0) * min(light, 3.0) * 0.62 + vec3(1.0) * smoothstep(0.55, 1.5, light) * 0.85;

    // Rain falls through it.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 g = p * vec2(34.0 - n * 13.0, 2.6 - n * 0.7);
        g.x += p.y * (5.0 - n * 1.6);
        float column = floor(g.x);
        g.y += uTime * (4.6 + n) + hash1(column + n * 40.0) * 20.0;
        float on = step(0.52, hash2(vec2(column, floor(g.y)) + n * 5.0));
        color += vec3(0.60, 0.68, 1.0) * smoothstep(0.13, 0.0, abs(fract(g.x) - 0.5)) * smoothstep(0.0, 0.4, fract(g.y)) * smoothstep(0.60, 0.50, fract(g.y)) * on * (0.10 + 0.05 * n + 0.22 * min(flash, 1.0));
    }
    return vec4(color, 0.94);
}
