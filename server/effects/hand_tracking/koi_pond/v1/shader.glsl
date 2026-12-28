// Koi swim in a clear pond, seen from above, between lily pads and lotus flowers.
// One fish. q.x points to its head, and it is about 2 long. beat moves its tail.
vec4 koi(vec2 q, float seed, float beat) {
    if (abs(q.y) > 0.75 || q.x > 1.15 || q.x < -1.65) return vec4(0.0);
    // The body bends more towards the tail.
    float t = 0.5 - q.x * 0.5;
    q.y -= 0.17 * t * t * sin(beat - t * 3.2);
    float along = clamp(0.5 - q.x * 0.5, 0.0, 1.0);
    float wide = 0.30 * sqrt(max(along, 0.0)) * (1.0 - along) * 2.35 * (1.0 - 0.28 * along) + 0.035 * smoothstep(1.0, 0.8, along) * step(0.02, along);
    float body = smoothstep(0.018, -0.018, abs(q.y) - wide) * step(abs(q.x), 1.0);

    // Fins and a wide tail, thin enough to see the water through.
    float tail = -q.x - 0.86;
    float fan = abs(q.y - 0.10 * sin(beat - 3.8) * tail * 3.0);
    float fins = smoothstep(0.02, -0.02, fan - 0.05 - 0.42 * tail) * smoothstep(0.0, 0.04, tail) * smoothstep(0.64 - 0.55 * smoothstep(0.24, 0.0, fan) * 0.5, 0.52 - 0.55 * smoothstep(0.24, 0.0, fan) * 0.5, tail);
    vec2 f = vec2(q.x - 0.38, abs(q.y) - 0.20);
    f = turn(0.62 + 0.16 * sin(beat * 0.5 + seed * 6.0)) * f;
    fins = max(fins, smoothstep(0.05, -0.02, length((f - vec2(-0.14, 0.12)) * vec2(1.0, 1.7)) - 0.25) * 0.9);
    vec2 g = vec2(q.x + 0.36, abs(q.y) - 0.15);
    fins = max(fins, smoothstep(0.04, -0.02, length((turn(0.7) * g - vec2(-0.07, 0.05)) * vec2(1.0, 1.9)) - 0.13) * 0.8);
    float rays = 0.72 + 0.28 * sin(atan(fan, tail + 0.2) * 46.0) * step(0.0, tail);

    // White with patches of red and black, or gold.
    vec2 skin = noise3(q * vec2(0.26, 0.30) + seed * 5.0).rg;
    vec3 red = seed > 0.72 ? vec3(1.0, 0.62, 0.12) : vec3(0.98, 0.27, 0.07);
    vec3 white = seed > 0.72 ? vec3(1.0, 0.80, 0.38) : vec3(1.0, 0.95, 0.90);
    vec3 color = mix(white, red, smoothstep(0.42, 0.50, skin.x + (seed - 0.4) * 0.12));
    if (seed < 0.42) color = mix(color, vec3(0.08, 0.07, 0.10), smoothstep(0.64, 0.70, skin.y));
    vec2 scale = vec2(q.x * 15.0, q.y * 17.0);
    scale.x += 0.5 * mod(floor(scale.y), 2.0);
    float net = length(fract(scale) - vec2(0.35, 0.5));
    color *= 0.90 + 0.16 * smoothstep(0.62, 0.30, net) * step(q.x, 0.55);
    float round2 = clamp(1.0 - abs(q.y) / max(wide, 0.02), 0.0, 1.0);
    color *= 0.60 + 0.46 * sqrt(round2);
    color += vec3(0.30) * smoothstep(0.10, 0.0, abs(q.y - 0.05)) * smoothstep(0.85, 0.2, abs(q.x)) * 0.55;
    // The dorsal fin and the eyes.
    color = mix(color, red * 0.85, smoothstep(0.030, 0.012, abs(q.y)) * smoothstep(0.35, 0.25, abs(q.x + 0.05)) * 0.6);
    color = mix(color, vec3(0.03), smoothstep(0.045, 0.025, length(vec2(q.x - 0.76, abs(q.y) - 0.135))));
    vec3 fin = mix(white, red, 0.35) * rays;
    return vec4(mix(fin, color, body), max(body, fins * 0.62));
}

// Where a fish is, and which way it swims.
vec4 path(float n) {
    float t = uTime * (0.10 + 0.03 * hash1(n)) + n * 2.1;
    float turn2 = mod(n, 2.0) < 0.5 ? 1.0 : -1.0;
    vec2 size = vec2(0.78 + 0.36 * hash1(n + 0.3), 0.44 + 0.22 * hash1(n + 0.6));
    vec2 at = vec2(cos(t * turn2), sin(t * turn2 * 2.0 + n) * 0.72) * size;
    vec2 way = vec2(-sin(t * turn2) * turn2, cos(t * turn2 * 2.0 + n) * 1.44 * turn2) * size;
    return vec4(at, normalize(way));
}

vec4 scene(vec2 p) {
    // Slow waves bend everything that is under water.
    vec2 swell = noise3(p * 0.17 + vec2(uTime * 0.010, uTime * 0.006)).rg - 0.5;
    vec2 q = p + swell * 0.10;
    vec2 bed = q + uPan * 0.12;

    // Pebbles on the bottom, deep down.
    vec2 g = bed * 6.5 + (noise3(bed * 0.5).rg - 0.5) * 2.2;
    vec2 id = floor(g);
    vec2 r = hash22(id);
    float stone = length((fract(g) - 0.5 - (r - 0.5) * 0.25) * vec2(1.0, 1.15 + 0.3 * r.x));
    vec3 color = mix(vec3(0.03, 0.17, 0.18), mix(vec3(0.13, 0.32, 0.30), vec3(0.26, 0.38, 0.33), r.y), smoothstep(0.50, 0.28, stone));
    float deep = clouds(bed * 0.16 + 0.1);
    color = mix(color, vec3(0.02, 0.20, 0.24), 0.30 + 0.55 * smoothstep(0.35, 0.7, deep));
    // A net of light plays over it.
    vec2 wave = noise3(q * 1.05 + uTime * 0.020).rg - noise3(q * 0.86 - uTime * 0.017 + 0.4).gr;
    float caustic = smoothstep(0.24, 0.0, abs(wave.x + 0.06)) * 0.6 + smoothstep(0.24, 0.0, abs(wave.y - 0.06)) * 0.6;
    color += vec3(0.22, 0.58, 0.48) * caustic * caustic * 0.30;

    // Shadows of the fish on the bottom, then the fish.
    for (int i = 0; i < 7; i++) {
        float n = float(i);
        vec4 way = path(n);
        float size = 0.25 + 0.09 * hash1(n + 0.8);
        vec2 f = q + uPan * 0.25 - way.xy;
        vec2 local = vec2(dot(f, way.zw), dot(f, vec2(-way.w, way.z))) / size;
        vec2 under = local - vec2(0.35, -0.45);
        color *= 1.0 - 0.42 * smoothstep(1.1, 0.35, length(under * vec2(0.85, 2.5)));
        vec4 fish = koi(local, hash1(n + 0.15), uTime * (3.4 + n * 0.2) + n * 3.0);
        color = mix(color, fish.rgb * (0.86 + 0.24 * caustic), fish.a);
    }
    color = mix(color, vec3(0.05, 0.36, 0.38), 0.14);

    // Rings spread where drops fall.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float life = uTime * 0.32 + n * 0.35;
        vec2 at = (hash22(vec2(floor(life), n * 5.0)) - 0.5) * vec2(2.8, 1.7);
        float t = fract(life);
        float d = length(p - at) - t * 0.62;
        color += vec3(0.55, 0.90, 0.88) * sin(d * 70.0) * exp(-abs(d) * 16.0) * (1.0 - t) * (1.0 - t) * 0.22;
    }
    float shine = noise3(p * vec2(0.22, 0.60) + vec2(uTime * 0.012, 0.0)).r;
    color += vec3(0.75, 0.92, 1.0) * smoothstep(0.66, 0.92, shine) * 0.26;

    // Lily pads float on top, more of them near the edges.
    for (int i = 0; i < 11; i++) {
        float n = float(i);
        vec2 rnd = hash22(vec2(n, 13.0));
        float a = n * 2.399 + 0.4;
        vec2 at = vec2(cos(a) * 1.38, sin(a) * 0.86) * (0.80 + 0.32 * rnd.x) + 0.012 * vec2(sin(uTime * 0.4 + n), cos(uTime * 0.33 + n * 2.0));
        float size = 0.13 + 0.13 * rnd.y;
        vec2 f = (p + uPan * 0.40 - at) / size;
        color *= 1.0 - 0.35 * smoothstep(1.25, 0.75, length(f - vec2(0.16, -0.20)));
        float d = length(f);
        if (d > 1.05) continue;
        float b = atan(f.y, f.x) + rnd.x * 6.0 + 0.05 * sin(uTime * 0.3 + n);
        float notch = abs(mod(b, 2.0 * PI) - PI);
        float edge = 0.96 + 0.025 * sin(b * 9.0) - smoothstep(0.24, 0.05, notch) * 0.95;
        float vein = smoothstep(0.82, 1.0, cos(b * 13.0)) * smoothstep(1.0, 0.2, d) + smoothstep(0.06, 0.02, d) * 0.5;
        vec3 leaf = mix(vec3(0.08, 0.34, 0.16), vec3(0.34, 0.62, 0.22), 0.35 + 0.45 * rnd.x + 0.25 * f.y);
        leaf = mix(leaf, vec3(0.62, 0.80, 0.38), vein * 0.42);
        leaf = mix(leaf, vec3(0.62, 0.34, 0.22), smoothstep(0.84, 0.96, d / max(edge, 0.05)) * 0.55);
        leaf += vec3(0.4, 0.5, 0.4) * smoothstep(0.55, 0.85, noise3(f * 0.2 + n * 0.3).g) * 0.25;
        color = mix(color, leaf, smoothstep(0.02, -0.02, d - edge));
        // Every third one carries a lotus.
        if (mod(n, 3.0) < 0.5) {
            for (int j = 0; j < 3; j++) {
                float k = float(j);
                float reach = 0.74 - 0.21 * k;
                float c = fract(b / (2.0 * PI) * 8.0 + k * 0.5) - 0.5;
                float petal = reach * (1.0 - 2.6 * abs(c) * abs(c) - 0.30 * abs(c));
                vec3 pink = mix(vec3(1.0, 0.88, 0.92), vec3(0.96, 0.36, 0.58), smoothstep(0.35, 1.0, d / reach) * 0.9);
                pink *= 0.80 + 0.24 * smoothstep(0.5, 0.1, abs(c)) - 0.12 * smoothstep(0.03, 0.0, abs(c));
                color = mix(color, pink, smoothstep(0.03, -0.02, d - petal));
            }
            color = mix(color, vec3(1.0, 0.80, 0.28) * (0.8 + 0.3 * cos(b * 12.0)), smoothstep(0.17, 0.12, d));
        }
    }
    return vec4(color, 1.0);
}
