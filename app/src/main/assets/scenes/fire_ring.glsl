// Fire burns around the frame between the hands and climbs up the screen.
vec4 scene(vec2 p) {
    // Hot air bends the picture and pulls the flames up.
    vec2 rise = vec2(p.x * 0.80, p.y * 0.30 - uTime * 0.17);
    vec3 slow = noise3(rise);
    vec3 fast = noise3(rise * vec2(2.1, 1.9) + vec2(slow.r * 0.26, -uTime * 0.14));
    float lick = slow.r * 0.62 + fast.g * 0.46 - 0.05;
    vec2 sway = (vec2(slow.g, fast.r) - 0.5) * vec2(0.22, 0.10);

    float d = frameDistance(p);
    // Flames look for the frame below them, so they reach further above it than below.
    float below = frameDistance(p + sway - vec2(0.0, 0.04 + lick * 0.20));
    float ring = exp(-max(below, 0.0) * 5.0) * smoothstep(0.62, 0.0, below);
    // More fire along the bottom of the screen, and up both sides.
    float wide = uCameraMap.z / uCameraMap.x;
    float floor2 = exp(-(p.y + 1.0) * 2.1) * 1.05;
    float sides = exp(-max(wide - abs(p.x + sway.x), 0.0) * 7.5) * smoothstep(0.75, -0.7, p.y) * 0.62;
    float fuel = max(ring * 1.05, max(floor2, sides));
    fuel = max(fuel, (1.0 - uPresence) * exp(-(p.y + 1.0) * 0.95) * 1.1);
    float heat = clamp(fuel * 1.22 - (1.0 - lick) * 1.05 + 0.10 * lick, 0.0, 1.25);

    // The picture behind glows like embers.
    vec3 seen = camera(p + sway * 0.10 * (0.3 + fuel), 2.0);
    float light = luma(seen);
    vec3 color = mix(vec3(0.022, 0.010, 0.018), vec3(0.30, 0.12, 0.085), light);
    color = mix(color, seen * vec3(0.62, 0.32, 0.26), 0.30);
    float smoke = noise3(p * vec2(0.42, 0.26) + vec2(slow.g * 0.12, -uTime * 0.035)).g;
    color = mix(color, vec3(0.13, 0.07, 0.08), smoothstep(0.42, 0.78, smoke) * 0.70);
    color += vec3(0.95, 0.25, 0.04) * fuel * (0.20 + 0.45 * light);

    // From dark red over orange to a pale yellow core.
    vec3 flame = vec3(1.0, 0.20, 0.03) * smoothstep(0.0, 0.30, heat);
    flame = mix(flame, vec3(1.0, 0.52, 0.08), smoothstep(0.20, 0.62, heat));
    flame = mix(flame, vec3(1.0, 0.84, 0.36), smoothstep(0.55, 0.95, heat));
    flame = mix(flame, vec3(1.0, 0.97, 0.80), smoothstep(0.90, 1.25, heat));
    color = mix(color, flame, smoothstep(0.0, 0.26, heat) * 0.95);
    // Darker tongues run up inside the flames.
    color *= 1.0 - 0.38 * smoothstep(0.50, 0.24, fast.g * 0.6 + slow.b * 0.5) * smoothstep(0.05, 0.4, heat);
    // A blue seam where the fire touches the frame.
    float seam = exp(-abs(d) * 60.0) * uPresence;
    color += vec3(0.25, 0.40, 1.0) * seam * 0.55 * (0.6 + 0.8 * fast.r);

    // Sparks whirl up in three depths.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        vec2 q = p * (13.0 - n * 3.4);
        q.x += 0.55 * sin(q.y * 0.55 + uTime * 0.9 + n * 2.1) + sway.x * 4.0;
        q.y -= uTime * (2.0 + n * 0.35);
        vec2 r = hash22(floor(q) + n * 17.0);
        vec2 f = fract(q) - 0.25 - r * 0.5;
        f.x += f.y * 0.25 * sin(uTime + r.y * 9.0);
        float spark = smoothstep(0.16, 0.0, length(f * vec2(1.6, 0.8))) * step(0.58, r.x);
        color += mix(vec3(1.0, 0.30, 0.05), vec3(1.0, 0.88, 0.52), spark) * spark * (0.55 + 0.45 * sin(uTime * 9.0 + r.y * 40.0)) * smoothstep(1.05, -0.4, p.y + 0.4 * r.y) * 1.2;
    }
    return vec4(color, 0.94);
}
