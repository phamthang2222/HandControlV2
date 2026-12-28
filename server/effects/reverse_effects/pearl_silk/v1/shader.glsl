// Folds of pearly silk that flow around the frame.
float silk(vec2 p, float d) {
    // Close to the frame, the folds follow its edge.
    float hug = exp(-max(d, 0.0) * 3.4) * uPresence;
    // Sums of waves instead of noise, as silk has no rough spots.
    vec2 n = 0.17 * sin(p.yx * vec2(3.1, 2.3) + vec2(uTime * 0.13, 1.7 - uTime * 0.11));
    n += 0.10 * sin(p.xy * vec2(5.3, 4.1) + n.yx * 6.0 + vec2(2.0 + uTime * 0.17, uTime * 0.09));
    vec2 m = 0.15 * sin(p.yx * vec2(6.1, 7.3) + n * 9.0 + vec2(uTime * 0.15, 4.0 - uTime * 0.12));
    float across = p.x * 0.85 + p.y * 1.35 + n.x * 2.9 + m.x * 0.6;
    across = mix(across, d * 3.2 + m.x * 0.45, hug * 0.85);
    float fold = sin(across * 5.2 + uTime * 0.32);
    fold += 0.52 * sin(across * 11.5 + n.y * 7.0 - uTime * 0.25);
    fold += 0.13 * sin(across * 21.0 + m.y * 11.0 + uTime * 0.2);
    return fold;
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    float e = 0.007;
    float h = silk(p, d);
    float hx = silk(p + vec2(e, 0.0), d);
    float hy = silk(p + vec2(0.0, e), d);
    vec3 normal = normalize(vec3(h - hx, h - hy, e * 15.0));
    vec3 light = normalize(vec3(-0.45, 0.65, 0.75));
    vec3 light2 = normalize(vec3(0.70, -0.25, 0.60));
    float lit = max(dot(normal, light), 0.0);
    float facing = normal.z;

    // Mother of pearl: the hue follows the angle of the cloth.
    float hue = facing * 2.6 + h * 0.28 + p.y * 0.9 + uTime * 0.06;
    vec3 pearl = vec3(0.80, 0.76, 0.86) + vec3(0.17, 0.15, 0.14) * cos(vec3(0.0, 2.1, 4.0) + hue * 2.2);
    vec3 rose = vec3(0.93, 0.62, 0.74), sky = vec3(0.55, 0.70, 0.95);
    pearl = mix(pearl, mix(rose, sky, 0.5 + 0.5 * sin(hue * 1.7)), 0.42);
    float seen = luma(camera(p + normal.xy * 0.03, 2.8));
    vec3 color = pearl * (0.34 + 0.72 * lit);
    color = mix(color, vec3(0.30, 0.22, 0.46), (1.0 - facing) * 0.42);
    color *= 0.80 + 0.36 * seen;

    // Silk shines in long streaks along the folds.
    float glossy = pow(max(dot(normal, normalize(light + vec3(0.0, 0.0, 1.0))), 0.0), 26.0);
    float glossy2 = pow(max(dot(normal, normalize(light2 + vec3(0.0, 0.0, 1.0))), 0.0), 18.0);
    color += vec3(1.0, 0.97, 0.93) * glossy * 0.62 + vec3(0.62, 0.78, 1.0) * glossy2 * 0.26;
    // The weave, only visible where it catches the light.
    float weave = sin((p.x + p.y) * 520.0) * sin((p.x - p.y) * 520.0);
    color += weave * 0.012 * lit;

    // A border embroidered in silver, with pearls.
    vec2 q = p - frameCenter();
    float a = atan(q.y, q.x) / (2.0 * PI);
    float s = fract(a * 44.0) - 0.5;
    float step2 = length(q) * 2.0 * PI / 44.0;
    float bead = length(vec2(s * step2, d - 0.030)) / 0.0125;
    float cover = smoothstep(1.0, 0.86, bead) * uPresence;
    vec2 b = vec2(s * step2, d - 0.030) / 0.0125;
    vec3 round2 = vec3(0.90, 0.86, 0.92) * (1.0 - 0.45 * bead * bead) + 0.55 * smoothstep(0.55, 0.0, length(b - vec2(-0.2, 0.3)));
    color *= 1.0 - 0.34 * smoothstep(2.1, 0.9, bead) * uPresence;
    color = mix(color, round2, cover);
    float thread = smoothstep(0.0032, 0.0012, abs(d - 0.012)) + smoothstep(0.0032, 0.0012, abs(d - 0.049 - 0.006 * sin(a * 88.0 * PI)));
    color = mix(color, vec3(0.97, 0.94, 1.0), min(thread, 1.0) * 0.85 * uPresence);

    vec2 id = floor(p * 60.0);
    float spark = step(0.982, hash2(id)) * pow(0.5 + 0.5 * sin(uTime * 1.3 + hash2(id + 4.0) * 50.0), 14.0);
    color += vec3(1.0, 0.95, 1.0) * spark * smoothstep(0.4, 0.0, length(fract(p * 60.0) - 0.5)) * 1.4;
    return vec4(color, 0.92);
}
