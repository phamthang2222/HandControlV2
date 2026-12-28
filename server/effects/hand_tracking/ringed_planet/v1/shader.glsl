// The shore of an alien lake, below a giant planet with rings.
const float LAKE = -0.34;
const vec2 PLANET = vec2(-0.22, 0.34);
const float SIZE = 0.46;

vec3 heaven(vec2 p, float mirrored) {
    vec2 far = p + uPan * 0.05;
    float up = clamp((p.y - LAKE) / 1.4, 0.0, 1.0);
    vec3 color = mix(vec3(0.98, 0.52, 0.52), vec3(0.30, 0.14, 0.46), smoothstep(0.0, 0.42, up));
    color = mix(color, vec3(0.045, 0.045, 0.20), smoothstep(0.30, 0.95, up));
    vec3 gas = noise3(far * vec2(0.20, 0.26) + 0.3);
    float cloud = clouds(far * 0.30 + gas.rg * 0.22);
    color += mix(vec3(0.10, 0.36, 0.52), vec3(0.62, 0.18, 0.46), gas.g) * smoothstep(0.42, 0.85, cloud) * smoothstep(0.15, 0.55, up) * 0.75;
    color += stars(far, 13.0, 0.4) * smoothstep(0.2, 0.55, up) * (1.0 - 0.5 * mirrored);

    // The rings lie around the planet: the far half behind it, the near half in front.
    vec2 q = turn(0.36) * (far - PLANET) / SIZE;
    float r = length(q);
    vec2 e = vec2(q.x, q.y / 0.24);
    float ring = length(e);
    float grooves = noise3(vec2(ring * 0.85, 0.37)).r * 0.6 + noise3(vec2(ring * 2.3, 0.71)).g * 0.5;
    float band = smoothstep(1.28, 1.34, ring) * smoothstep(2.30, 2.18, ring) * (1.0 - 0.85 * smoothstep(0.045, 0.02, abs(ring - 1.86)));
    float dust = band * clamp(grooves * 1.25, 0.15, 1.0);
    vec3 ice = mix(vec3(0.72, 0.42, 0.46), vec3(1.0, 0.88, 0.74), clamp(grooves * 1.5 - 0.3, 0.0, 1.0));
    // The planet throws its shadow on the rings.
    ice *= 1.0 - 0.72 * smoothstep(0.25, 0.75, q.x) * smoothstep(1.75, 1.15, q.x) * smoothstep(-0.02, 0.10, q.y);
    float front = step(q.y, 0.0);
    color = mix(color, ice, dust * 0.90 * (1.0 - front));

    vec3 sun = normalize(vec3(-0.72, 0.42, 0.46));
    color += vec3(1.0, 0.55, 0.55) * exp(-max(r - 1.0, 0.0) * 5.0) * 0.28;
    if (r < 1.02) {
        vec3 n = vec3(q, sqrt(max(1.0 - r * r, 0.0)));
        // Bands of storms run around it.
        float lat = q.y * 1.02 + 0.10 * (1.0 - n.z);
        float lon = q.x / (0.35 + n.z) * 0.32 + uTime * 0.006;
        vec2 swirl = noise3(vec2(lon, lat * 0.85)).rg - 0.5;
        float zone = noise3(vec2(0.13 + swirl.x * 0.05, lat * 0.62 + swirl.y * 0.085)).r;
        float fine = noise3(vec2(lon * 0.9, lat * 3.4 + swirl.x * 0.25)).g;
        vec3 skin = mix(vec3(0.66, 0.26, 0.34), vec3(1.0, 0.76, 0.56), smoothstep(0.24, 0.72, zone));
        skin = mix(skin, vec3(0.98, 0.93, 0.84), smoothstep(0.55, 0.85, fine) * 0.55);
        vec2 eye = vec2(lon - fract(uTime * 0.006) - 0.10, lat + 0.30) * vec2(3.2, 6.5);
        skin = mix(skin, vec3(0.88, 0.30, 0.22), smoothstep(1.0, 0.3, length(eye)) * 0.75);
        float light = clamp(dot(n, sun), 0.0, 1.0);
        skin *= 0.05 + 1.12 * light;
        // The rings throw a thin shadow on the planet.
        skin *= 1.0 - 0.55 * smoothstep(0.07, 0.0, abs(q.y - 0.17 - 0.20 * q.x * q.x)) * light;
        skin += vec3(1.0, 0.62, 0.60) * pow(1.0 - n.z, 3.0) * (0.15 + 0.75 * light);
        color = mix(color, skin, smoothstep(1.012, 0.992, r));
    }
    color = mix(color, ice, dust * 0.94 * front);

    // Two moons.
    for (int i = 0; i < 2; i++) {
        float k = float(i);
        vec2 at = i == 0 ? vec2(0.98, 0.60) : vec2(0.62, 0.22);
        float size = i == 0 ? 0.105 : 0.044;
        vec2 m = (far - at - vec2(0.02 * sin(uTime * 0.05 + k), 0.0)) / size;
        float d = length(m);
        if (d > 1.05) continue;
        vec3 n = vec3(m, sqrt(max(1.0 - d * d, 0.0)));
        float rough = clouds(m * 0.22 + k * 0.4);
        vec3 stone = mix(vec3(0.52, 0.56, 0.78), vec3(0.95, 0.90, 0.92), smoothstep(0.35, 0.65, rough));
        color = mix(color, stone * (0.06 + 1.05 * clamp(dot(n, sun), 0.0, 1.0)), smoothstep(1.03, 0.96, d));
    }

    // Now and then, a comet.
    float life = fract(uTime * 0.11);
    vec2 c = far - mix(vec2(1.5, 1.05), vec2(-0.7, 0.55), life);
    vec2 way = normalize(vec2(2.2, 0.5));
    float along = dot(c, way);
    float tail = exp(-abs(dot(c, vec2(-way.y, way.x))) * (150.0 - 100.0 * clamp(along * 2.0, 0.0, 1.0))) * smoothstep(0.55, 0.0, along) * smoothstep(-0.012, 0.0, along);
    color += vec3(0.75, 0.90, 1.0) * tail * smoothstep(0.0, 0.1, life) * smoothstep(0.6, 0.4, life);

    // Spires of rock on the far shore.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float x = p.x + uPan.x * (0.12 + n * 0.09);
        float slow = noise3(vec2(x * (0.17 + n * 0.03) + n * 0.31 + 0.22, 0.4)).r;
        float sharp = noise3(vec2(x * 0.62 + n * 0.2, 0.2 + n * 0.17)).g;
        float open = smoothstep(0.1, 1.3, abs(p.x + 0.12));
        float top = LAKE - 0.03 + (0.07 + 0.30 * open) * smoothstep(0.35, 0.75, slow) * (1.3 - 0.2 * n) + (sharp * sharp) * (0.10 + 0.32 * open) * (1.0 - 0.18 * n);
        float h = top - p.y;
        vec2 fold = vec2(x * 0.9 + n * 0.3, h * 0.24);
        float lit = clamp(0.5 + (noise3(fold + vec2(0.03, 0.0)).r - noise3(fold).r) * 5.0, 0.0, 1.0);
        vec3 rock = mix(mix(vec3(0.42, 0.20, 0.42), vec3(0.11, 0.06, 0.20), n * 0.5), mix(vec3(1.0, 0.58, 0.54), vec3(0.62, 0.28, 0.40), n * 0.5), lit * 0.8);
        rock = mix(rock, vec3(0.98, 0.52, 0.55), smoothstep(0.05, 0.40, h) * (0.42 - 0.14 * n));
        color = mix(color, rock, smoothstep(-0.004, 0.004, h));
    }
    return color;
}

// A cluster of glowing crystals. f.y is 0 at the ground.
vec4 shard(vec2 f, float lean, vec3 tone) {
    f.x -= lean * f.y;
    float wide = 0.16 * smoothstep(1.0, 0.72, f.y);
    float cover = smoothstep(0.012, -0.012, abs(f.x) - wide) * step(0.0, f.y) * step(f.y, 1.0);
    float facet = step(f.x, 0.03 * sin(lean * 30.0));
    vec3 color = mix(tone * 0.42, mix(tone, vec3(1.0), 0.38), facet) * (0.55 + 0.65 * f.y);
    color += vec3(1.0) * smoothstep(0.018, 0.0, abs(f.x - 0.03 * sin(lean * 30.0))) * 0.30;
    return vec4(color, cover);
}

vec4 scene(vec2 p) {
    float down = LAKE - p.y;
    vec3 color;
    if (down <= 0.0) {
        color = heaven(p, 0.0);
    } else {
        vec2 water = vec2(p.x * 0.30, 0.36 / (down + 0.10));
        float ripple = noise3(water + vec2(0.0, uTime * 0.018)).r + noise3(water * 2.3 - vec2(0.0, uTime * 0.03)).g - 1.0;
        vec2 q = vec2(p.x + ripple * 0.06 * (0.2 + down), LAKE + down * 1.22 + ripple * 0.17 * (0.10 + down));
        color = heaven(q, 1.0) * vec3(0.78, 0.74, 0.88);
        color = mix(color, vec3(0.10, 0.07, 0.24), smoothstep(0.15, 0.9, down) * 0.45);
        color += vec3(1.0, 0.70, 0.72) * smoothstep(0.20, 0.45, ripple) * 0.24;
        // Small creatures light up in the water.
        vec2 g = vec2((p.x + uPan.x * 0.3) / (down + 0.2), 1.6 / (down + 0.2)) * 3.0;
        vec2 r = hash22(floor(g));
        color += vec3(0.25, 0.95, 0.90) * smoothstep(0.16, 0.0, length(fract(g) - 0.25 - r * 0.5)) * step(0.72, r.x) * (0.5 + 0.5 * sin(uTime * 1.4 + r.y * 40.0)) * smoothstep(0.02, 0.2, down);
    }
    color += vec3(1.0, 0.60, 0.55) * exp(-abs(p.y - LAKE) * 13.0) * 0.26;

    // The near shore with crystals.
    vec2 q = p + uPan * 0.5;
    float edge = smoothstep(0.35, 1.45, abs(q.x + 0.1));
    float bank = -1.02 + 0.52 * edge + 0.10 * noise3(vec2(q.x * 0.7, 0.3)).r;
    for (int i = 0; i < 8; i++) {
        float n = float(i);
        float side = mod(n, 2.0) * 2.0 - 1.0;
        vec2 r = hash22(vec2(n, 3.0));
        float x = side * (0.72 + 0.10 * n + 0.10 * r.x) - 0.1;
        float size = 0.20 + 0.20 * r.y;
        vec2 f = vec2(q.x - x, q.y + 1.02 - 0.52 * smoothstep(0.35, 1.45, abs(x + 0.1)) - 0.02);
        vec3 tone = mix(vec3(0.20, 0.90, 0.95), vec3(0.95, 0.40, 0.95), step(0.5, r.x));
        color += tone * exp(-dot(f, f) / (size * size) * 2.6) * 0.30 * (0.85 + 0.15 * sin(uTime * 1.3 + n));
        vec4 c = shard(f / size, (r.x - 0.5) * 0.7, tone);
        color = mix(color, c.rgb, c.a);
        c = shard((f - vec2(0.045 * side, 0.0)) / size * 1.7, (r.y - 0.5) * 0.9 + 0.35 * side, tone);
        color = mix(color, c.rgb * 0.9, c.a);
    }
    float h = bank - q.y;
    vec3 soil = mix(vec3(0.06, 0.035, 0.13), vec3(0.26, 0.12, 0.28), noise3(vec2(q.x * 1.3, h * 1.9)).r * smoothstep(0.4, 0.0, h));
    color = mix(color, soil, smoothstep(-0.004, 0.006, h));
    return vec4(color, 1.0);
}
