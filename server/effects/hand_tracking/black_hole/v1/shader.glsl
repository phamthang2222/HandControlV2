// A black hole with a glowing disc. It bends the camera image behind it.
vec3 fire(float heat) {
    return vec3(1.0, 0.42, 0.10) * heat + vec3(0.9, 0.72, 0.35) * heat * heat * 0.75 + vec3(0.55, 0.62, 0.75) * heat * heat * heat * 0.35;
}
// Gas that circles at radius r. Closer in, it moves faster.
float gas(float r, float a) {
    float spin = uTime * 0.55 / (0.35 + r * r);
    // Two laps that fade into each other, so that the streaks never wind up too tightly.
    float t = fract(uTime * 0.06);
    float s1 = noise3(vec2(r * 1.15, (a - spin * 0.0 - (t * 9.0) / (0.35 + r)) / (2.0 * PI))).r;
    float s2 = noise3(vec2(r * 1.15 + 0.5, (a - (fract(t + 0.5) * 9.0) / (0.35 + r)) / (2.0 * PI))).g;
    float streak = mix(s1, s2, abs(t * 2.0 - 1.0));
    float rings = noise3(vec2(r * 0.9, 0.3 + uTime * 0.004)).g;
    return clamp(streak * 1.25 + rings * 0.55 - 0.42, 0.0, 1.4);
}

vec4 scene(vec2 p) {
    vec2 q = turn(-0.22) * (p + uPan * 0.25);
    float r = length(q);
    float hole = 0.34;
    // Light from behind passes the hole on a bent path.
    float pull = hole * hole * 1.25 / max(r * r, 0.02);
    vec2 bent = p * (1.0 - pull);
    vec2 split = p * 0.018 * pull;
    vec3 back = vec3(camera(bent + split, 1.0).r, camera(bent, 1.0).g, camera(bent - split, 1.0).b);
    vec3 color = back * vec3(0.24, 0.25, 0.46) * smoothstep(0.1, 1.3, r) * 0.9;
    float haze = clouds(bent * 0.2 + 0.1);
    color += vec3(0.16, 0.05, 0.24) * haze + vec3(0.012, 0.03, 0.09);
    color += (stars(bent * 1.1, 12.0, 0.4) + stars(bent * 1.1 + 3.0, 24.0, 0.3)) * 0.8;

    // The far side of the disc, seen bent over and under the hole.
    float a = atan(q.y, q.x);
    float speed = 1.0 - 0.62 * q.x / max(r, 0.2);
    float over = smoothstep(hole * 1.02, hole * 1.20, r) * exp(-(r - hole) * mix(9.5, 4.6, smoothstep(-0.2, 0.6, q.y / r)));
    color = mix(color, vec3(0.0), smoothstep(hole * 1.75, hole * 1.0, r) * 0.55);
    color += fire(over * gas(r * 1.6, a) * speed * 1.65);
    color = mix(color, vec3(0.0), smoothstep(hole * 1.035, hole * 1.0, r));
    color += vec3(1.0, 0.78, 0.50) * exp(-abs(r - hole * 1.05) * 95.0) * (0.55 + 0.5 * speed);

    // The near side of the disc crosses in front.
    vec2 flat2 = vec2(q.x, (q.y + 0.03) * 6.2);
    float d = length(flat2);
    float front = smoothstep(hole * 1.12, hole * 1.45, d) * smoothstep(1.62, 0.7, d);
    float isFront = smoothstep(0.03, -0.03, q.y + 0.03);
    float body = front * mix(smoothstep(hole * 0.95, hole * 1.15, r), 1.0, isFront);
    float heat = body * gas(d, atan(flat2.y, flat2.x)) * speed * (0.35 + 1.05 * exp(-(d - hole) * 1.5));
    color = color * (1.0 - clamp(body * 0.75 * isFront, 0.0, 1.0)) + fire(heat * 1.55);
    color += vec3(1.0, 0.45, 0.16) * exp(-abs(q.y + 0.03) * 7.0) * exp(-abs(q.x) * 1.7) * 0.16 * speed;
    // Sparks on their way in.
    float a2 = a + uTime * 0.5 / (0.3 + r);
    color += stars(vec2(a2 * 1.2, r * 2.0 + uTime * 0.10), 7.0, 0.22) * vec3(1.0, 0.6, 0.3) * smoothstep(1.3, 0.5, r) * smoothstep(hole, hole * 1.3, r) * 0.55;
    return vec4(color / (1.0 + color * 0.22), 1.0);
}
