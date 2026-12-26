// Rain on a window at night. The camera image is blurred behind it and sharp in every drop.
// Returns the slope of the water, its cover and how clean the trail has wiped the glass.
vec4 runningDrops(vec2 p, float cells, float seed) {
    vec2 q = p * vec2(cells, cells * 0.30);
    float column = floor(q.x);
    float start = hash1(column + seed);
    q.y += start * 7.0 + uTime * 0.11 * (0.7 + 0.6 * hash1(column + seed + 0.5));
    float row = floor(q.y);
    vec2 r = hash22(vec2(column, row) + seed * 13.0);
    if (r.x > 0.62) return vec4(0.0);
    vec2 f = vec2(fract(q.x) - 0.5, fract(q.y));
    // A drop sticks, then slips down.
    float t = fract(uTime * (0.10 + 0.08 * r.y) + r.x * 9.0);
    float y = 0.86 - 0.72 * (t * t * (3.0 - 2.0 * t) * 0.75 + 0.25 * t + 0.03 * sin(t * 30.0));
    float sway = (r.y - 0.5) * 0.45 + 0.09 * sin(f.y * 13.0 + r.x * 20.0) + 0.05 * sin(f.y * 31.0 + r.y * 9.0);
    vec2 d = vec2(f.x - sway, (f.y - y) / 0.30);
    float size = 0.19 + 0.10 * r.y;
    float around = length(vec2(d.x, d.y * (d.y > 0.0 ? 0.62 : 1.0))) / size;
    float drop = smoothstep(1.0, 0.72, around);
    vec2 slope = vec2(d.x, d.y) / size * drop;
    float behind = smoothstep(0.0, 0.06, f.y - y) * smoothstep(0.98, y, f.y);
    float path = smoothstep(size * 0.85, size * 0.35, abs(f.x - sway)) * behind;
    // Little drops stay behind on the trail.
    vec2 g = vec2(f.x - sway, (fract(f.y * 11.0 + r.x) - 0.5) / 3.2);
    float bead = smoothstep(0.085, 0.05, length(g)) * behind * step(0.35, hash2(vec2(floor(f.y * 11.0 + r.x), column)));
    slope += g / 0.085 * bead;
    return vec4(slope, max(drop, bead), path);
}
vec3 restingDrops(vec2 p, float cells, float seed) {
    vec2 q = p * cells;
    vec2 id = floor(q);
    vec2 r = hash22(id + seed);
    float age = fract(uTime * 0.06 * (0.5 + r.y) + r.x);
    float size = (0.10 + 0.24 * r.x * r.y) * smoothstep(0.0, 0.04, age) * smoothstep(1.0, 0.75, age);
    vec2 w = (fract(q) - 0.35 - 0.3 * hash22(id + seed + 5.0)) / max(size, 0.01);
    w.y *= 0.88;
    float drop = smoothstep(1.0, 0.75, length(w)) * step(0.25, r.y);
    return vec3(w * drop, drop);
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    vec4 big = runningDrops(p, 6.5, 1.0);
    vec4 small = runningDrops(p + 0.37, 11.0, 4.0);
    vec3 still = restingDrops(p, 24.0, 2.0);
    vec3 mist = restingDrops(p + 0.21, 46.0, 7.0);
    float wiped = max(big.w, small.w);
    still *= 1.0 - wiped;
    mist *= (1.0 - wiped) * 0.9;
    // Water also gathers along the edge of the frame.
    float edge = d - 0.018 - 0.012 * noise3(p * 1.4 + vec2(0.0, uTime * 0.02)).r;
    float bead = smoothstep(0.016, 0.0, abs(edge));
    vec2 slope = big.xy + small.xy + still.xy + mist.xy * 0.8;
    float cover = clamp(max(max(big.z, small.z), max(still.z, mist.z)), 0.0, 1.0);
    vec3 fogged = camera(p, 4.6);
    vec3 clean = camera(p, 2.6);
    vec3 color = mix(fogged, clean, wiped * 0.85);
    // Dusk: cool and a little darker, with the lights of the town as soft discs.
    color = mix(color, vec3(0.16, 0.25, 0.42), 0.34) * vec3(0.72, 0.84, 1.02);
    for (int i = 0; i < 9; i++) {
        float n = float(i);
        vec2 at = vec2(hash1(n) - 0.5, hash1(n + 0.4) * 2.0 - 1.0) * vec2(1.05, 1.0);
        float r = length(p - at + slope * 0.02) / (0.055 + 0.075 * hash1(n + 0.8));
        vec3 lamp = hash1(n + 0.2) > 0.55 ? vec3(1.0, 0.62, 0.28) : hash1(n + 0.2) > 0.25 ? vec3(0.35, 0.72, 1.0) : vec3(1.0, 0.32, 0.45);
        color += lamp * (smoothstep(1.0, 0.90, r) * 0.17 + smoothstep(0.80, 1.0, r) * smoothstep(1.06, 0.98, r) * 0.10) * (0.8 + 0.2 * sin(uTime * 0.7 + n * 2.0));
    }
    // A drop is a lens that turns the image upside down.
    vec3 lens = camera(p - slope * 0.17, 1.2) * vec3(0.92, 1.0, 1.10);
    float rim = smoothstep(0.55, 1.0, length(slope));
    lens = lens * (1.12 - 0.62 * rim) + vec3(0.75, 0.88, 1.0) * smoothstep(0.62, 0.30, length(slope - vec2(-0.38, 0.45))) * 0.75;
    color = mix(color, lens, cover);
    color = mix(color, camera(p + normalize(p - frameCenter() + 1e-4) * 0.05, 0.6) + 0.28 * smoothstep(0.004, 0.012, edge), bead);
    return vec4(color, 0.97 * smoothstep(0.0, 0.006, d));
}
