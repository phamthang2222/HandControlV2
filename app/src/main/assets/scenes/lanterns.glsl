// Hundreds of paper lanterns rise over a river at night.
vec4 lantern(vec2 q, float seed) {
    // The paper is a little wider at the top.
    float wide = 0.50 + 0.10 * q.y - 0.13 * smoothstep(0.55, 0.95, q.y);
    vec2 box = abs(q) - vec2(wide, 0.74);
    float edge = length(max(box, 0.0)) + min(max(box.x, box.y), 0.0) - 0.06;
    float cover = smoothstep(0.05, -0.03, edge);
    float flame = exp(-dot(q - vec2(0.0, -0.62), (q - vec2(0.0, -0.62)) * vec2(2.4, 1.0)) * 1.5);
    vec3 paper = mix(vec3(0.80, 0.22, 0.05), vec3(1.0, 0.62, 0.20), flame);
    paper = mix(paper, vec3(1.0, 0.93, 0.62), flame * flame);
    // Ribs of bamboo under the paper.
    float rib = smoothstep(0.035, 0.0, abs(abs(q.x) - 0.22 - 0.04 * q.y)) * 0.20;
    paper *= 1.0 - rib - 0.35 * smoothstep(-0.10, 0.0, edge);
    paper *= 0.90 + 0.10 * sin(uTime * 5.0 + seed * 30.0);
    return vec4(paper, cover);
}

vec3 night(vec2 p, float mirrored) {
    float up = clamp(p.y + 0.45, 0.0, 1.6);
    vec3 color = mix(vec3(0.30, 0.17, 0.30), vec3(0.025, 0.045, 0.16), smoothstep(0.0, 0.85, up));
    color += stars(p + uPan * 0.05, 14.0, 0.4) * smoothstep(0.35, 0.9, up) * 0.7 * (1.0 - mirrored);
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        float x = p.x + uPan.x * (0.12 + n * 0.1);
        float top = -0.36 - n * 0.12 + 0.62 * (noise3(vec2(x * 0.12 + n * 0.43, 0.27 + n * 0.3)).r - 0.40);
        vec3 hill = mix(vec3(0.15, 0.11, 0.25), vec3(0.055, 0.05, 0.14), n);
        color = mix(color, hill, smoothstep(-0.005, 0.005, top - p.y));
    }
    // A village on the far bank.
    float x = (p.x + uPan.x * 0.26) * 9.0;
    float id = floor(x);
    vec2 h = vec2(fract(x) - 0.5, (p.y + 0.52) * 9.0);
    float tall = 0.25 + 0.55 * hash1(id);
    float roof = tall + 0.34 * (0.62 - abs(h.x)) * step(abs(h.x), 0.56);
    vec3 house = vec3(0.045, 0.03, 0.08);
    float window = step(abs(abs(h.x) - 0.17), 0.075) * step(abs(h.y - tall * 0.5), 0.10);
    house += vec3(1.0, 0.62, 0.25) * window * step(0.3, hash1(id + 0.4)) * 0.95;
    color = mix(color, house, step(h.y, roof) * step(0.15, hash1(id + 0.7)));
    color += vec3(1.0, 0.50, 0.20) * exp(-abs(p.y + 0.46) * 7.0) * 0.20;

    // Lanterns, from far and small to near and large.
    for (int i = 0; i < 5; i++) {
        float n = float(i);
        float cells = 7.5 - n * 1.32;
        vec2 q = (p + uPan * (0.12 + n * 0.12)) * cells * vec2(1.0, 0.72);
        float column = floor(q.x);
        q.y -= uTime * (0.16 + 0.05 * n) * (0.8 + 0.4 * hash1(column + n * 11.0)) + hash1(column + n * 3.0) * 9.0;
        vec2 cell = vec2(column, floor(q.y));
        vec2 rnd = hash22(cell + n * 19.0);
        if (rnd.x > 0.60 - n * 0.055) continue;
        vec2 f = fract(q) - 0.5;
        f.x -= 0.13 * sin(uTime * 0.6 + rnd.y * 30.0) + (rnd.y - 0.5) * 0.25;
        f.y = f.y / 0.72;
        float fade = smoothstep(-0.52, -0.25, p.y);
        color += vec3(1.0, 0.45, 0.14) * exp(-dot(f, f) * 15.0) * (0.24 + n * 0.05) * fade * smoothstep(0.5, 0.3, abs(fract(q.x) - 0.5)) * smoothstep(0.5, 0.35, abs(fract(q.y) - 0.5));
        vec4 paper = lantern(turn(0.13 * sin(uTime * 0.8 + rnd.y * 20.0)) * f * (5.6 - 0.25 * n), rnd.y);
        vec3 tone = mix(vec3(0.85, 0.55, 0.50), vec3(1.0), 0.4 + n * 0.15);
        color = mix(color, paper.rgb * tone, paper.a * fade);
    }
    return color;
}

vec4 scene(vec2 p) {
    float shore = -0.53;
    float down = shore - p.y;
    if (down <= 0.0) return vec4(night(p, 0.0), 1.0);
    vec2 water = vec2(p.x * 0.32, 0.42 / (down + 0.10));
    float ripple = noise3(water + vec2(0.0, uTime * 0.035)).r + noise3(water * 2.1 - vec2(0.0, uTime * 0.05)).g - 0.92;
    vec2 q = vec2(p.x + ripple * 0.13 * (0.25 + down), shore + down * 1.25 + ripple * 0.30 * (0.15 + down));
    vec3 color = night(q, 1.0) * vec3(0.70, 0.62, 0.72) + vec3(0.008, 0.012, 0.045);
    color += vec3(1.0, 0.55, 0.22) * smoothstep(0.10, 0.5, ripple) * 0.14;
    // Lotus candles float by.
    for (int i = 0; i < 7; i++) {
        float n = float(i);
        float deep = 0.09 + 0.50 * fract(n * 0.38 + 0.12);
        float size = 0.05 + 0.11 * deep;
        vec2 f = (p + uPan * (0.3 + deep) - vec2(mod(n * 1.13 + uTime * 0.025, 3.6) - 1.8, shore - deep + 0.008 * sin(uTime + n * 2.0))) / size;
        color += vec3(1.0, 0.45, 0.25) * exp(-dot(f * vec2(0.55, 1.1), f * vec2(0.55, 1.1)) * 1.1) * 0.42;
        float petals = 0.42 + 0.30 * abs(cos(f.x * 4.2)) * (1.0 - 0.45 * abs(f.x));
        float cover = smoothstep(1.0, 0.92, abs(f.x)) * smoothstep(petals, petals - 0.10, f.y) * smoothstep(-0.34, -0.26, f.y - 0.12 * f.x * f.x);
        vec3 lotus = mix(vec3(0.85, 0.22, 0.42), vec3(1.0, 0.80, 0.62), exp(-dot(f - vec2(0.0, 0.25), f - vec2(0.0, 0.25)) * 2.2));
        color = mix(color, lotus, cover);
        vec2 c = (f - vec2(0.0, 0.62)) * vec2(3.6, 1.7);
        color += vec3(1.0, 0.82, 0.42) * exp(-dot(c, c) * 2.0) * 0.95;
    }
    return vec4(color, 1.0);
}
