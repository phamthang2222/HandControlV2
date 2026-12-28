// A reef under water: sunbeams, coral, a school of fish and glowing jellyfish.
// ocean.webp holds, from left to right and top to bottom: two corals, a fish and a third coral.
vec4 sprite(vec2 q, vec2 cell) {
    vec2 inside = smoothstep(vec2(0.95), vec2(0.88), abs(q));
    return texture2D(uSprites, (clamp(q, -0.99, 0.99) * 0.5 + 0.5 + cell) * 0.5) * inside.x * inside.y;
}
vec3 lay(vec3 under, vec4 top) { return under * (1.0 - top.a) + top.rgb; }

vec3 jellyfish(vec2 q, float n) {
    float beat = sin(uTime * 1.6 + n * 2.4);
    q.x /= 1.0 + 0.10 * beat;
    q.y /= 1.0 - 0.08 * beat;
    float r = length(q * vec2(1.0, 1.25));
    float bell = smoothstep(1.0, 0.93, r) * smoothstep(-0.16, -0.06, q.y + 0.05 * cos(q.x * 16.0));
    float rim = smoothstep(0.62, 1.0, r) * bell;
    float ribs = 0.5 + 0.5 * cos(atan(q.x, q.y + 0.35) * 14.0);
    vec3 color = vec3(0.45, 0.35, 0.95) * bell * 0.35 + vec3(0.75, 0.65, 1.0) * rim * 0.8;
    color += vec3(0.95, 0.45, 0.85) * bell * ribs * 0.28 * smoothstep(1.0, 0.2, r);
    color += vec3(1.0, 0.7, 0.9) * exp(-dot(q - vec2(0.0, 0.25), q - vec2(0.0, 0.25)) * 9.0) * 0.5;
    float down = -q.y;
    float under = smoothstep(0.05, 0.2, down);
    for (int i = 0; i < 5; i++) {
        float k = float(i) - 2.0;
        float x = k * 0.27 + sin(down * 2.6 - uTime * 1.9 + k * 1.1 + n) * 0.13 * down;
        float wide = 0.035 + 0.02 * sin(down * 9.0 - uTime * 2.0 + k);
        color += vec3(0.75, 0.5, 1.0) * smoothstep(wide * 2.0, 0.0, abs(q.x - x)) * under * smoothstep(2.6 - abs(k) * 0.35, 0.3, down) * 0.5;
    }
    return color + vec3(0.35, 0.25, 0.8) * exp(-dot(q, q) * 0.9) * 0.16;
}

vec4 scene(vec2 p) {
    vec2 far = p + uPan * 0.1;
    float up = clamp(p.y * 0.42 + 0.5, 0.0, 1.0);
    vec3 color = mix(vec3(0.005, 0.07, 0.19), vec3(0.03, 0.50, 0.66), up * up);
    color += vec3(0.35, 0.75, 0.70) * exp(-length((far - vec2(-0.25, 1.35)) * vec2(0.75, 1.0)) * 2.1) * 0.8;
    // Beams fan out from the light at the surface.
    vec2 ray = far - vec2(-0.25, 1.9);
    float angle = ray.x / -ray.y;
    float beam = noise3(vec2(angle * 0.42 + uTime * 0.008, uTime * 0.011)).r * noise3(vec2(angle * 0.95 - uTime * 0.013, 0.4)).g;
    color += vec3(0.45, 0.95, 0.90) * smoothstep(0.12, 0.42, beam) * exp(ray.y * 0.62) * 0.95;
    color += vec3(0.7, 1.0, 0.95) * smoothstep(0.86, 1.25, p.y + 0.12 * noise3(vec2(p.x * 0.4 + uTime * 0.03, 0.2)).r) * 0.4;

    // Distant rocks.
    float rock = -0.62 + 0.62 * (noise3(vec2((p.x + uPan.x * 0.2) * 0.17 + 0.1, 0.62)).r - 0.36);
    color = mix(color, vec3(0.015, 0.20, 0.31), smoothstep(-0.02, 0.03, rock - p.y));

    // The school of fish turns together.
    for (int i = 0; i < 11; i++) {
        float n = float(i);
        float near = 0.55 + 0.45 * hash1(n + 0.4);
        float t = uTime * 0.10 * (0.8 + near * 0.3) + n / 11.0;
        vec2 at = vec2(fract(t + 0.12 * sin(n * 4.0)) * 4.6 - 2.3 + (hash1(n) - 0.5) * 0.5, 0.12 + 0.17 * sin(t * 7.0) + (hash1(n + 0.8) - 0.5) * 0.62);
        vec2 q = (p + uPan * 0.3 * near - at) / (0.155 * near);
        q = turn(-0.35 * cos(t * 7.0)) * q;
        q.y += 0.12 * sin(q.x * 2.2 - uTime * 7.0 + n * 3.0) * smoothstep(0.6, -1.0, q.x);
        vec4 fish = sprite(q, vec2(0.0, 0.0));
        fish.rgb = mix(fish.rgb, vec3(0.05, 0.42, 0.55) * fish.a, 0.75 - near * 0.65);
        color = lay(color, fish);
    }
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float size = 0.21 - n * 0.055;
        vec2 at = vec2(0.82 - n * 0.83 + 0.07 * sin(uTime * 0.31 + n * 2.0), 0.36 - n * 0.05 + n * n * 0.09 + 0.09 * sin(uTime * 0.42 + n * 1.7));
        color += jellyfish(turn(0.18 * sin(uTime * 0.3 + n)) * (p + uPan * (0.35 - n * 0.08) - at) / size, n) * (1.0 - n * 0.22);
    }

    // The sea floor, with light dancing on it.
    float floorTop = -0.78 + 0.05 * sin(p.x * 2.1 + 1.0);
    float ground = smoothstep(-0.015, 0.03, floorTop - p.y);
    vec2 sand = vec2(p.x / (0.55 - p.y * 0.35), 1.0 / (p.y - 0.4));
    float net = noise3(sand * 0.42 + uTime * 0.012).b * noise3(sand * 0.35 - uTime * 0.014 + 0.4).b;
    vec3 bed = mix(vec3(0.05, 0.27, 0.34), vec3(0.26, 0.50, 0.46), smoothstep(-0.75, -1.2, p.y));
    color = mix(color, bed + vec3(0.6, 0.95, 0.8) * pow(net, 1.6) * 1.1, ground);

    // Coral, small and hazy at the back, large at the front.
    for (int i = 0; i < 7; i++) {
        float n = float(i);
        float near = n / 6.0;
        float size = mix(0.24, 0.52, near) * (0.85 + 0.3 * hash1(n + 0.1));
        float x = mod(n * 1.27 + 0.55, 3.3) - 1.65;
        vec2 q = p + uPan * mix(0.25, 0.6, near) - vec2(x, mix(-0.80, -1.02, near) + size * 0.78);
        q.x += 0.02 * sin(uTime * 0.8 + n) * (q.y / size + 1.0);
        if (hash1(n + 0.6) > 0.5) q.x = -q.x;
        float kind = mod(n, 3.0);
        vec4 coral = sprite(q / size, kind < 0.5 ? vec2(0.0, 1.0) : kind < 1.5 ? vec2(1.0, 1.0) : vec2(1.0, 0.0));
        float light = 0.75 + 0.7 * pow(noise3(q * 0.5 + uTime * 0.012).b, 2.0);
        coral.rgb = mix(vec3(0.03, 0.27, 0.36) * coral.a, coral.rgb * light, 0.35 + 0.62 * near);
        color = lay(color, coral);
    }

    // Bubbles.
    for (int i = 0; i < 12; i++) {
        float n = float(i);
        float t = fract(uTime * (0.05 + 0.05 * hash1(n)) + hash1(n + 0.3));
        vec2 at = vec2(hash1(n + 0.7) * 3.0 - 1.5 + 0.04 * sin(uTime * 2.0 + n * 3.0), t * 2.6 - 1.3);
        float size = 0.012 + 0.022 * hash1(n + 0.9);
        float r = length(p + uPan * 0.5 - at) / size;
        color += vec3(0.6, 0.95, 1.0) * (smoothstep(1.0, 0.85, r) * smoothstep(0.55, 1.0, r) * 0.6 + smoothstep(0.35, 0.0, length((p + uPan * 0.5 - at) / size + vec2(0.35, -0.35))) * 0.8);
    }
    return vec4(color, 1.0);
}
