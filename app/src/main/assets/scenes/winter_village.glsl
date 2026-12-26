// A village in the snow at night, with warm windows and falling flakes.
// A fir tree, laid over what is below it.
vec3 pine(vec3 under, vec2 f, vec3 dark, vec3 snow, float seed) {
    // f.y runs from 0 at the foot to 1 at the tip.
    if (f.y < -0.06 || f.y > 1.0 || abs(f.x) > 0.30) return under;
    float tier = f.y * 5.0;
    float low = fract(tier);
    float wide = (1.02 - f.y) * 0.235 * (1.16 - 0.62 * low) + 0.012 * sin(f.x * 60.0 + seed * 9.0);
    float edge = wide - abs(f.x);
    float cover = smoothstep(-0.012, 0.012, edge) * step(0.0, f.y);
    float trunk = step(abs(f.x), 0.035) * step(f.y, 0.0);
    // Snow lies on the lower part of every tier.
    float white = smoothstep(0.62, 0.20, low + 0.9 * abs(f.x) - 0.35 * sin(f.x * 21.0 + seed * 20.0) * 0.4);
    vec3 color = mix(dark, snow, white * (0.62 + 0.38 * smoothstep(0.25, -0.25, f.x)));
    color *= 0.82 + 0.25 * smoothstep(0.2, -0.3, f.x);
    return mix(mix(under, dark * 0.5, trunk), color, cover);
}

// A house about 2 wide, with its floor at y = 0.
vec4 house(vec2 q, float seed) {
    float tall = 0.62 + 0.22 * seed;
    vec2 wall = vec2(abs(q.x) - 0.78, abs(q.y - tall * 0.5) - tall * 0.5);
    float body = max(wall.x, wall.y);
    // Snow hangs over the roof.
    float roofY = tall + 0.74 - abs(q.x) * 0.80;
    float sag = 0.035 * sin(q.x * 11.0 + seed * 20.0);
    float roof = max(max(q.y - roofY - 0.10, roofY - 0.13 + sag - q.y), abs(q.x) - 1.02);
    float gable = max(q.y - roofY, tall - 0.02 - q.y);
    vec2 stack = abs(q - vec2(0.46, tall + 0.60)) - vec2(0.10, 0.26);
    float chimney = max(stack.x, stack.y);
    float cap = max(abs(q.x - 0.46) - 0.14, abs(q.y - tall - 0.90) - 0.055);
    vec3 wood = mix(vec3(0.30, 0.15, 0.13), vec3(0.20, 0.13, 0.19), seed);
    wood *= 0.82 + 0.18 * step(0.12, fract(q.y * 9.0));
    vec3 color = wood;
    // Timber beams, a door and two windows.
    color = mix(color, wood * 0.45, smoothstep(0.03, 0.0, abs(abs(q.x) - 0.74)) + smoothstep(0.035, 0.0, abs(q.y - tall)));
    vec2 pane = abs(vec2(abs(q.x) - 0.46, q.y - tall * 0.56)) - vec2(0.17, 0.17);
    float window = max(pane.x, pane.y);
    vec2 attic = abs(q - vec2(0.0, tall + 0.26)) - vec2(0.11, 0.12);
    window = min(window, max(attic.x, attic.y));
    float bars = smoothstep(0.022, 0.008, min(abs(abs(q.x) - 0.46), abs(q.y - tall * 0.56))) * step(q.y, tall);
    vec3 glow = mix(vec3(1.0, 0.56, 0.18), vec3(1.0, 0.88, 0.52), smoothstep(0.15, -0.16, window + 0.10));
    color += vec3(1.0, 0.46, 0.14) * exp(-max(window, 0.0) * 6.5) * 0.36;
    color = mix(color, glow * (1.0 - bars * 0.65), smoothstep(0.012, -0.012, window));
    float door = max(abs(q.x) - 0.13, q.y - 0.42);
    color = mix(color, vec3(0.42, 0.10, 0.09), smoothstep(0.012, -0.012, door));
    color = mix(color, vec3(0.16, 0.10, 0.14), smoothstep(0.012, -0.012, chimney) * step(0.0, gable));
    float light = smoothstep(0.5, -0.9, q.x);
    vec3 snow = mix(vec3(0.48, 0.58, 0.86), vec3(0.90, 0.94, 1.0), light) * (0.86 + 0.14 * smoothstep(-0.10, 0.08, q.y - roofY));
    float white = max(smoothstep(0.012, -0.012, roof), smoothstep(0.012, -0.012, cap));
    color = mix(color, snow, white);
    float cover = smoothstep(0.012, -0.012, min(min(body, gable), chimney));
    return vec4(color, max(cover, white));
}

vec4 scene(vec2 p) {
    vec2 far = p + uPan * 0.05;
    float up = clamp((p.y + 0.15) / 1.3, 0.0, 1.0);
    vec3 color = mix(vec3(0.36, 0.38, 0.66), vec3(0.05, 0.075, 0.24), smoothstep(0.0, 0.85, up));
    color += stars(far, 13.0, 0.4) * smoothstep(0.15, 0.5, up) * 0.85;
    vec2 m = far - vec2(-0.62, 0.52);
    float r = length(m) / 0.155;
    color += vec3(0.55, 0.65, 1.0) * exp(-max(r - 1.0, 0.0) * 0.75) * 0.34;
    color = mix(color, mix(vec3(1.0, 0.98, 0.90), vec3(0.80, 0.82, 0.90), smoothstep(0.45, 0.68, clouds(m * 1.3 + 0.2))), smoothstep(1.03, 0.97, r));

    // Snowy mountains.
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        float x = p.x + uPan.x * (0.08 + n * 0.06);
        float base = noise3(vec2(x * (0.11 + n * 0.03) + 0.21 + n * 0.37, 0.21 + n * 0.41)).r;
        float jag = noise3(vec2(x * 0.6, 0.55 + n * 0.2)).g;
        float h = -0.10 - n * 0.14 + base * base * (1.75 - n * 0.6) + jag * 0.12 - p.y;
        vec2 fold = vec2(x * 0.46 + h * 0.2 + n * 0.3, h * 0.16);
        float lit = smoothstep(-0.05, 0.05, noise3(fold + vec2(0.022, 0.008)).r - noise3(fold).r);
        vec3 rock = mix(vec3(0.24, 0.28, 0.54), vec3(0.66, 0.74, 0.96), lit * 0.85 * smoothstep(0.7, 0.0, h) + 0.08);
        rock = mix(rock, vec3(0.40, 0.42, 0.70), smoothstep(0.0, 0.5, h) * 0.7);
        color = mix(color, rock, smoothstep(-0.005, 0.005, h));
    }

    // Three snowy slopes with trees and houses, from far to near.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        vec2 q = p + uPan * (0.16 + n * 0.13);
        float roll = 0.055 * sin(q.x * (1.6 + 0.3 * n) + n * 2.2) + 0.030 * sin(q.x * 3.7 + n);
        float ground = -0.14 - n * 0.23 + roll;

        // Pines in the row behind the houses.
        float cells = 5.0 - n * 1.4;
        for (int j = 0; j < 2; j++) {
            float shift = float(j) * 0.5;
            float x = q.x * cells + n * 5.0 + shift;
            float id = floor(x);
            vec2 rnd = hash22(vec2(id + shift * 40.0, n * 7.0));
            if (rnd.x < 0.42 - 0.04 * n) continue;
            float size = (0.22 + 0.11 * n) * (0.75 + 0.6 * rnd.y);
            float cx = (id + 0.42 + 0.16 * rnd.y - shift - n * 5.0) / cells;
            float foot = -0.14 - n * 0.23 + 0.055 * sin(cx * (1.6 + 0.3 * n) + n * 2.2) + 0.030 * sin(cx * 3.7 + n) - 0.01;
            vec3 dark = mix(vec3(0.20, 0.27, 0.48), vec3(0.055, 0.12, 0.20), n * 0.5);
            vec3 snow = mix(vec3(0.60, 0.68, 0.92), vec3(0.82, 0.89, 1.0), n * 0.5);
            color = pine(color, vec2(q.x - cx, q.y - foot) / size, dark, snow, rnd.y);
        }
        if (i < 2) {
            float step2 = 0.86 - 0.02 * n;
            float x = (q.x + 0.30 + n * 0.43) / step2;
            float id = floor(x);
            float seed = hash1(id + n * 9.0 + 2.0);
            float size = 0.125 + 0.070 * n;
            float cx = (id + 0.5 + (seed - 0.5) * 0.3) * step2 - 0.30 - n * 0.43;
            float foot = -0.14 - n * 0.23 + 0.055 * sin(cx * (1.6 + 0.3 * n) + n * 2.2) + 0.030 * sin(cx * 3.7 + n) - 0.02;
            vec2 f = vec2(q.x - cx, q.y - foot) / size;
            // Smoke rises from the chimney.
            vec2 s = f - vec2(0.46, 1.62 + 0.22 * seed);
            float puff = noise3(vec2(s.x * 0.10 + seed, s.y * 0.11 - uTime * 0.045)).r;
            float smoke = smoothstep(0.30 + 0.20 * s.y, 0.0, abs(s.x - 0.22 * s.y * s.y * 0.5 - (puff - 0.48) * 0.9 * s.y)) * smoothstep(0.0, 0.2, s.y) * smoothstep(2.6, 0.6, s.y);
            color = mix(color, vec3(0.62, 0.62, 0.82), smoke * 0.42);
            vec4 home = house(f, seed);
            color = mix(color, home.rgb, home.a);
        }
        // The snow in front of them, warm under the windows.
        float h = ground - q.y;
        float bump = noise3(vec2(q.x * 0.30 + n * 0.3, h * 0.9)).r - 0.48;
        vec3 snow = mix(vec3(0.42, 0.50, 0.82), vec3(0.80, 0.87, 1.0), clamp(0.62 + bump * 1.3 - h * 1.5 + 0.10 * cos(q.x * (1.6 + 0.3 * n) + n * 2.2), 0.0, 1.0));
        snow = mix(snow, vec3(0.36, 0.42, 0.74), 0.25 * (1.0 - n * 0.5));
        if (i < 2) {
            float step2 = 0.86 - 0.02 * n;
            float x = (q.x + 0.30 + n * 0.43) / step2;
            float id = floor(x);
            float seed = hash1(id + n * 9.0 + 2.0);
            float cx = (id + 0.5 + (seed - 0.5) * 0.3) * step2 - 0.30 - n * 0.43;
            float near = (q.x - cx) / (0.16 + 0.07 * n);
            snow += vec3(1.0, 0.42, 0.08) * exp(-near * near - max(h, 0.0) * 13.0) * 0.55;
        }
        snow += vec3(0.8, 0.9, 1.0) * step(0.992, hash2(floor(q * 150.0) + n)) * (0.25 + 0.25 * sin(uTime * 2.0 + hash2(floor(q * 150.0)) * 40.0)) * smoothstep(0.0, 0.05, h);
        color = mix(color, snow, smoothstep(-0.005, 0.005, h));
    }

    // Street lamps along the road in front.
    vec2 q = p + uPan * 0.5;
    float x = (q.x + 0.25) / 0.95;
    float cx = (floor(x) + 0.5) * 0.95 - 0.25;
    vec2 f = vec2(q.x - cx, q.y + 0.80 + 0.02 * sin(cx * 5.0));
    vec2 lamp = f - vec2(0.0, 0.46);
    float metal = max(abs(f.x) - 0.007 - 0.008 * smoothstep(0.10, 0.0, f.y), max(-f.y, f.y - 0.42));
    metal = min(metal, max(abs(lamp.x) - 0.030 - 0.22 * abs(lamp.y - 0.055), abs(lamp.y - 0.055) - 0.012));
    color = mix(color, vec3(0.05, 0.06, 0.13), smoothstep(0.004, -0.002, metal));
    color = mix(color, vec3(0.94, 0.97, 1.0), smoothstep(0.004, -0.002, max(abs(lamp.x) - 0.034, abs(lamp.y - 0.073) - 0.010)));
    color = mix(color, vec3(1.0, 0.86, 0.50), smoothstep(0.004, -0.002, max(abs(lamp.x) - 0.022 - 0.10 * lamp.y, abs(lamp.y) - 0.040)));
    float glow = dot(lamp, lamp);
    color += vec3(1.0, 0.55, 0.18) * (exp(-glow * 34.0) * 0.55 + exp(-glow * 260.0) * 0.5);
    vec2 pool = f / vec2(0.26, 0.055);
    color += vec3(1.0, 0.50, 0.16) * exp(-dot(pool, pool)) * 0.34;

    // Snow falls in four depths.
    for (int i = 0; i < 4; i++) {
        float n = float(i);
        vec2 q = (p + uPan * (0.2 + n * 0.2)) * (13.0 - n * 3.0);
        q.x += 0.4 * sin(q.y * 0.5 + uTime * 0.4 + n * 2.0) - uTime * 0.12;
        q.y += uTime * (0.95 + n * 0.10);
        vec2 rnd = hash22(floor(q) + n * 19.0);
        vec2 f = fract(q) - 0.2 - rnd * 0.6;
        float size = 0.07 + 0.09 * rnd.x;
        color = mix(color, vec3(0.94, 0.97, 1.0), smoothstep(size, size * 0.25, length(f)) * (0.45 + 0.45 * rnd.y) * step(0.45, rnd.x));
    }
    return vec4(color, 1.0);
}
