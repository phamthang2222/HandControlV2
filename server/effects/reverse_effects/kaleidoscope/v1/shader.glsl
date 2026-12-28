// The camera image folded into a pattern of mirrors, tinted like gems.
vec4 scene(vec2 p) {
    float d = frameDistance(p);
    vec2 center = frameCenter();
    vec2 q = (p - center) * turn(0.10 * sin(uTime * 0.21));
    float r = length(q);
    // Three mirrors in a triangle, which cover the plane without gaps.
    vec2 k = q * 2.35;
    float turns = 0.0;
    const vec2 slant = vec2(0.8660254, 0.5);
    for (int i = 0; i < 6; i++) {
        k.y = abs(k.y);
        float over = dot(k, vec2(slant.y, -slant.x));
        if (over < 0.0) { k -= 2.0 * over * vec2(slant.y, -slant.x); turns += 1.0; }
        if (k.x > 0.866) { k.x = 1.732 - k.x; turns += 1.0; }
    }
    k.y = abs(k.y);
    float wall = min(min(k.y, 0.866 - k.x), abs(dot(k, vec2(slant.y, -slant.x))));

    // Each mirror shows the same part of the camera image, which wanders about.
    vec2 look = (k - vec2(0.42, 0.2)) * turn(uTime * 0.09) * 0.72;
    look += center + vec2(0.0, 0.16) + 0.10 * vec2(sin(uTime * 0.17), cos(uTime * 0.13));
    vec3 seen = camera(look, 0.6);
    float light = luma(seen);
    vec3 color = mix(vec3(light), seen, 1.55);
    color = smoothstep(0.05, 1.05, color) * 0.85;
    // Gem colors that change from ring to ring.
    float ring = length(k) * 3.0 - r * 2.2 + uTime * 0.22;
    vec3 gem = 0.42 + 0.40 * cos(vec3(0.0, 1.5, 3.1) + ring + turns * 0.35);
    color = mix(color, gem * (0.10 + 1.15 * light), 0.62);

    // Cut facets and a star in every triangle.
    float a = atan(k.y - 0.25, k.x - 0.433);
    float cut = abs(fract(a / PI * 3.0 + 0.5) - 0.5);
    float m = length(k - vec2(0.433, 0.25));
    float star = m * (1.0 + 0.85 * cut * 2.0);
    color += gem * smoothstep(0.022, 0.0, abs(star - 0.235)) * 0.55;
    color += vec3(1.0, 0.95, 0.85) * smoothstep(0.016, 0.0, abs(m - 0.10 - 0.02 * sin(uTime))) * 0.35;
    color *= 0.86 + 0.28 * smoothstep(0.0, 0.5, cut);
    color += vec3(1.0, 0.88, 0.62) * (smoothstep(0.011, 0.002, wall) * 0.42 + exp(-wall * 30.0) * 0.08);
    float glint = pow(max(0.0, sin(k.x * 7.0 + k.y * 5.0 - uTime * 1.1)), 18.0);
    color += vec3(1.0) * glint * 0.18;
    float vertex = min(length(k), length(k - vec2(0.866, 0.5)));
    color += vec3(1.0, 0.92, 0.75) * 0.55 * exp(-vertex * vertex * 420.0) * (0.65 + 0.35 * sin(uTime * 2.0 + turns));
    color += vec3(1.0, 0.85, 0.55) * exp(-max(d, 0.0) * 22.0) * 0.35;
    return vec4(color, 0.93);
}
