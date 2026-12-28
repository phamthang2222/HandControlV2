// The room as a hologram: its outlines in blue light, a grid of hexagons and dials around the frame.
// Distance to the edge of the nearest hexagon in xy units, and its id.
vec3 hexagon(vec2 p) {
    vec2 size = vec2(1.0, 1.7320508);
    vec2 a = mod(p, size) - size * 0.5;
    vec2 b = mod(p - size * 0.5, size) - size * 0.5;
    vec2 q = dot(a, a) < dot(b, b) ? a : b;
    vec2 e = abs(q);
    return vec3(0.5 - max(e.x, dot(e, vec2(0.5, 0.8660254))), p - q);
}

float ring(float r, float at, float wide) { return smoothstep(wide, wide * 0.3, abs(r - at)); }

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    // A glitch shifts a band of the picture now and then.
    float slot = floor(uTime * 2.2);
    float band = hash1(slot) * 2.4 - 1.2;
    float slip = step(0.72, hash1(slot + 0.5)) * step(abs(p.y - band), 0.05 + 0.08 * hash1(slot + 0.7)) * (hash1(slot + floor(p.y * 60.0)) - 0.5) * 0.09;
    vec2 at = p + vec2(slip, 0.0);

    // Outlines of what the camera sees.
    float e = 0.0052;
    float left = luma(camera(at - vec2(e, 0.0), 1.0));
    float right = luma(camera(at + vec2(e, 0.0), 1.0));
    float low = luma(camera(at - vec2(0.0, e), 1.0));
    float high = luma(camera(at + vec2(0.0, e), 1.0));
    float light = (left + right + low + high) * 0.25;
    float edge = length(vec2(right - left, high - low));
    vec3 color = mix(vec3(0.004, 0.020, 0.062), vec3(0.02, 0.24, 0.40), light);
    color += vec3(0.05, 0.32, 0.46) * smoothstep(0.55, 1.0, light) * 0.5;
    color += vec3(0.22, 0.90, 1.0) * smoothstep(0.035, 0.24, edge) * 0.85;

    // Hexagons light up as a pulse runs out from the frame.
    vec3 hex = hexagon(p * 11.0);
    vec2 middle = hex.yz / 11.0;
    float away = frameDistance(middle);
    float reach = mix(length(middle - frameCenter()), away, uPresence);
    float pulse = fract(reach * 0.62 - uTime * 0.28);
    float wave = smoothstep(0.72, 0.98, pulse) * smoothstep(1.0, 0.985, pulse);
    float rnd = hash2(floor(hex.yz * 2.0 + 0.5));
    float cell = step(0.80, rnd) * (0.5 + 0.5 * sin(uTime * (0.8 + rnd) + rnd * 60.0));
    float seam = smoothstep(0.065, 0.02, hex.x);
    color += vec3(0.10, 0.62, 0.85) * seam * (0.16 + 0.95 * wave);
    color += vec3(0.08, 0.42, 0.62) * smoothstep(0.06, 0.12, hex.x) * (cell * 0.42 + wave * 0.50);
    color += vec3(0.35, 0.95, 1.0) * smoothstep(0.10, 0.03, abs(hex.x - 0.17)) * step(0.93, rnd) * 0.55;

    // Dials turn around the frame.
    vec2 q = p - frameCenter();
    float r = length(q);
    float a = atan(q.y, q.x) / (2.0 * PI);
    float base = mix(0.16, 0.42, uPresence);
    float out2 = smoothstep(0.0, 0.02, d);
    float spin = uTime * 0.035;
    float dial = 0.0;
    float s = (a + spin) * 120.0;
    dial += step(abs(fract(s) - 0.5), 0.16) * step(abs(r - base - 0.018 - 0.008 * step(0.8, fract(floor(s) / 5.0 + 0.01))), 0.012 + 0.010 * step(0.8, fract(floor(s) / 5.0 + 0.01))) * 0.75;
    dial += ring(r, base, 0.0035);
    float arc = fract(a * 3.0 - spin * 4.0);
    dial += ring(r, base + 0.062, 0.007) * step(arc, 0.62) + ring(r, base + 0.062, 0.018) * step(abs(arc - 0.62), 0.012);
    float arc2 = fract(a * 2.0 + spin * 6.0);
    dial += ring(r, base + 0.105, 0.014) * step(arc2, 0.34) * step(0.28, fract(a * 90.0 + spin * 270.0)) * 0.85;
    dial += ring(r, base + 0.150, 0.0028) * 0.7;
    color += vec3(0.32, 0.92, 1.0) * dial * out2 * 0.90;
    // An orange marker runs along the outer dial.
    float mark = abs(fract(a - uTime * 0.09) - 0.5);
    color += vec3(1.0, 0.55, 0.18) * smoothstep(0.012, 0.004, mark) * ring(r, base + 0.150, 0.014) * out2 * 1.3;
    float sweep = fract(a - uTime * 0.09 + 0.5);
    color += vec3(0.10, 0.55, 0.72) * smoothstep(0.80, 1.0, sweep) * smoothstep(base + 0.15, base, r) * step(base, r) * out2 * 0.55;

    // Columns of data at both sides, and graphs at the bottom.
    float wide = uCameraMap.z / uCameraMap.x;
    float side = wide - abs(p.x);
    vec2 g = vec2(side * 62.0, p.y * 62.0 + floor(uTime * 5.0) * (p.x > 0.0 ? 1.0 : -1.0));
    vec2 id = floor(g);
    float bit = step(0.48, hash2(id + (p.x > 0.0 ? 40.0 : 0.0))) * step(fract(g.x), 0.72) * step(fract(g.y), 0.62);
    color += vec3(0.20, 0.75, 0.90) * bit * step(1.0, id.x) * step(id.x, 3.0 + floor(3.0 * hash1(id.y))) * step(0.04, d) * 0.62;
    float bar = floor((p.x + wide) * 34.0);
    float tall = 0.03 + 0.11 * noise3(vec2(bar * 0.071, uTime * 0.05)).r + 0.03 * sin(uTime * 3.0 + bar);
    float graph = step(p.y + 0.93, tall) * step(-0.93, p.y) * step(fract((p.x + wide) * 34.0), 0.62) * step(0.15, side);
    color += mix(vec3(0.10, 0.60, 0.80), vec3(0.95, 0.40, 0.75), clamp((p.y + 0.93) * 8.0, 0.0, 1.0)) * graph * 0.62;

    // A bright line scans the screen, and fine lines cover it.
    float scan = p.y - 1.3 + 2.6 * fract(uTime * 0.13);
    color += vec3(0.25, 0.90, 1.0) * (exp(-abs(scan) * 90.0) * 0.50 + exp(-max(scan, 0.0) * 5.0) * step(0.0, scan) * 0.13);
    color *= 0.86 + 0.14 * sin(p.y * 420.0);
    color += vec3(1.0, 0.15, 0.45) * step(0.001, abs(slip)) * 0.12;
    color += vec3(0.20, 0.80, 1.0) * exp(-max(d, 0.0) * 14.0) * 0.32;
    return vec4(color, 0.93);
}
