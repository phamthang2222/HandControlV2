// A storm of rose petals that circles around the frame.
vec4 petal(vec2 q, float seed) {
    // Heart-shaped, with a curled edge.
    float along = q.y * 0.5 + 0.5;
    float wide = 0.92 * pow(clamp(along, 0.0, 1.0), 0.62) * sqrt(max(1.0 - pow(clamp(along, 0.0, 1.0), 5.0), 0.0));
    float notch = 0.13 * exp(-q.x * q.x * 22.0) * step(0.0, q.y);
    float edge = abs(q.x) - wide;
    edge = max(edge, q.y - 0.97 + notch * 1.4);
    float cover = smoothstep(0.045, -0.045, edge);
    vec3 deep = mix(vec3(0.82, 0.12, 0.32), vec3(0.95, 0.42, 0.56), seed);
    vec3 pale = mix(vec3(1.0, 0.62, 0.72), vec3(1.0, 0.90, 0.88), seed);
    vec3 color = mix(deep, pale, smoothstep(-0.7, 0.8, q.y + 0.22 * abs(q.x)));
    float fold = q.x + 0.25 * sin(q.y * 2.2 + seed * 6.0);
    color *= 0.82 + 0.30 * smoothstep(-0.45, 0.5, fold);
    color += vec3(0.30, 0.22, 0.20) * exp(-pow(fold - 0.22, 2.0) * 30.0) * 0.45;
    color *= 0.93 + 0.07 * cos(q.x * 26.0 / (0.6 + along));
    color += vec3(0.25, 0.18, 0.16) * smoothstep(-0.13, -0.02, edge) * 0.6;
    return vec4(color, cover);
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    vec2 center = frameCenter();
    vec2 q = p - center;
    float r = length(q);
    float a = atan(q.y, q.x) / (2.0 * PI);
    vec3 seen = camera(p, 2.6);
    vec3 color = mix(seen, vec3(0.62, 0.30, 0.44), 0.42) * vec3(0.92, 0.72, 0.80);
    color *= 0.62;
    // Bands of wind.
    float wind = noise3(vec2(a * 2.0 + r * 0.45 - uTime * 0.05, r * 0.55 + 0.2)).r;
    color += vec3(0.55, 0.30, 0.36) * smoothstep(0.42, 0.72, wind) * 0.42;
    float presence = uPresence;
    // Where the frame opens up, it pushes the petals outwards.
    float h = max(openDistance(p), 0.0);

    for (int i = 0; i < 6; i++) {
        float n = float(i);
        float near = n / 5.0;
        float size = mix(0.030, 0.082, near);
        float gap = size * 2.35;
        // Far petals first. Rings of petals, each one at its own speed.
        for (int j = 0; j < 2; j++) {
            float shift = float(j) * 0.5;
            float row = floor(h / gap + shift + n * 0.31);
            float mid = (row + 0.5 - shift - n * 0.31) * gap;
            if (mid < size * 0.25 * presence) continue;
            float around = max(4.0, floor((mid + 0.30) * 2.0 * PI / gap * 0.82));
            float speed = (0.075 + 0.05 * hash1(row + n * 7.0)) / (0.45 + mid) * (0.65 + 0.5 * near);
            float s = (a + uTime * speed * 0.45 + hash1(row * 3.0 + n + shift)) * around;
            float id = mod(floor(s), around) + row * 41.0 + n * 97.0 + shift * 13.0;
            float r1 = hash1(id), r2 = hash1(id + 0.37), r3 = hash1(id + 0.71);
            if (r1 > 0.60) continue;
            float reach = mid + (r2 - 0.5) * gap * 0.35 + 0.012 * sin(uTime * 1.3 + r3 * 20.0);
            vec2 w = vec2((fract(s) - 0.5 - (r3 - 0.5) * 0.2) / around * 2.0 * PI * max(r, 0.12), h - reach) / size;
            w = turn(r2 * 6.3 + uTime * (0.5 + r3) * (r1 > 0.3 ? 1.0 : -1.0)) * w;
            float tilt = 0.42 + 0.58 * abs(sin(uTime * (0.7 + r2) + r3 * 9.0));
            w.x /= tilt;
            float scale = 1.0 + 0.35 * r3;
            // A soft shadow lifts it off the petals below.
            float shadow = smoothstep(1.5, 0.5, length(w + vec2(0.25, 0.30)) * scale);
            color *= 1.0 - shadow * 0.26;
            vec4 leaf = petal(w * scale, r2);
            leaf.rgb *= mix(0.62, 1.05, near) * (0.80 + 0.25 * tilt);
            leaf.rgb = mix(leaf.rgb, vec3(0.62, 0.32, 0.44), (1.0 - near) * 0.30);
            color = mix(color, leaf.rgb, leaf.a);
        }
    }
    color += stars(turn(uTime * 0.05) * q, 15.0, 0.25) * vec3(1.0, 0.82, 0.62) * 0.75;
    color += vec3(1.0, 0.62, 0.66) * exp(-max(d, 0.0) * 13.0) * 0.30;
    return vec4(color, 0.95);
}
