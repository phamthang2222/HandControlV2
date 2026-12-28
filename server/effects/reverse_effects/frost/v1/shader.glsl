// The screen freezes over like a window in winter. Around the frame, the ice melts.
// frost.webp: red is the thickness of the ice, green how early it froze, blue fine grain.
vec4 scene(vec2 p) {
    // Wide screens see the picture mirrored at its sides.
    vec2 at = vec2(abs(mod(p.x + 1.5, 2.0) - 1.0), p.y * 0.5 + 0.5);
    float d = frameDistance(p);
    float wander = noise3(p * 0.45 + 0.2).r - 0.45;
    // The hands are warm, and the ice draws back from them.
    float melt = smoothstep(0.02, 0.26, d + wander * 0.22);
    vec3 ice = texture2D(uSprites, at).rgb;
    float right = texture2D(uSprites, at + vec2(0.004, 0.0)).r;
    float top = texture2D(uSprites, at + vec2(0.0, 0.002)).r;
    float grown = smoothstep(0.0, 0.35, min(uTime * 0.45, 1.35) - 1.0 + ice.g);
    float thick = ice.r * melt * grown;
    vec2 slope = vec2(ice.r - right, ice.r - top) * melt * grown;

    vec3 seen = camera(p + slope * 0.09, 2.2 + 2.2 * melt);
    float light = luma(seen);
    vec3 color = mix(seen, vec3(0.20, 0.42, 0.70) * (0.35 + 0.85 * light), 0.72 * melt * grown);
    color += vec3(0.20, 0.28, 0.36) * ice.b * melt * grown * 0.22;
    vec3 crystal = mix(vec3(0.52, 0.76, 0.98), vec3(0.97, 0.99, 1.0), thick);
    color = mix(color, crystal, thick * 0.80);
    float shine = dot(slope, normalize(vec2(-0.6, 0.8)));
    color += vec3(0.85, 0.95, 1.0) * clamp(shine * 1.1, -0.12, 0.5);
    // Single crystals sparkle in the colors of the rainbow.
    vec2 id = floor(p * 95.0);
    float spark = step(0.985, hash2(id)) * pow(0.5 + 0.5 * sin(uTime * 1.6 + hash2(id + 3.0) * 40.0), 10.0);
    vec2 f = fract(p * 95.0) - 0.5;
    color += (0.65 + 0.35 * cos(vec3(0.0, 2.1, 4.2) + hash2(id + 9.0) * 6.3)) * spark * smoothstep(0.45, 0.0, length(f)) * thick * 2.2;

    // Drops of meltwater hang where the ice ends.
    float rim = smoothstep(0.0, 0.025, d) * smoothstep(0.17, 0.04, d + wander * 0.22);
    vec2 g = p * vec2(26.0, 22.0);
    vec2 r = hash22(floor(g));
    vec2 w = (fract(g) - 0.3 - r * 0.4) / (0.14 + 0.16 * r.x);
    float drop = smoothstep(1.0, 0.8, length(w)) * step(0.45, r.y) * rim;
    vec3 lens = camera(p - w * 0.035, 0.5) * 1.1 + vec3(0.9) * smoothstep(0.35, 0.1, length(w - vec2(-0.35, 0.4)));
    color = mix(color, lens - 0.22 * smoothstep(0.55, 1.0, length(w)), drop);
    return vec4(color, max(smoothstep(0.0, 0.05, d + wander * 0.05) * 0.96, drop));
}
