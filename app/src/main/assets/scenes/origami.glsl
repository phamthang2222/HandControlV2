// The room folded from paper, with paper cranes that circle the frame.
// How far p is to the left of the line from a to b.
float left(vec2 p, vec2 a, vec2 b) { vec2 e = b - a, w = p - a; return (e.x * w.y - e.y * w.x) / length(e); }
// Distance to the edge of a triangle, positive inside.
float triangle(vec2 p, vec2 a, vec2 b, vec2 c) {
    float turn2 = sign(left(c, a, b));
    return min(min(left(p, a, b) * turn2, left(p, b, c) * turn2), left(p, c, a) * turn2);
}
// Lays one fold of paper over what is below. inside is in units of the crane.
vec4 fold(vec4 under, float inside, vec3 paper) {
    float cover = smoothstep(-0.008, 0.008, inside);
    vec3 color = paper * (1.0 + 0.10 * smoothstep(0.030, 0.0, inside));
    return vec4(mix(under.rgb, color, cover), max(under.a, cover));
}

vec4 crane(vec2 q, float flap, vec3 paper) {
    if (dot(q, q) > 2.6) return vec4(0.0);
    vec4 bird = vec4(0.0);
    float up = 0.50 + 0.42 * flap;
    vec2 root = vec2(-0.02, 0.06);
    // The far wing, the tail, the neck with its head, the body, then the near wing in two folds.
    bird = fold(bird, triangle(q, vec2(-0.30, 0.10), vec2(0.30, 0.12), vec2(0.18, 0.95 * up + 0.22)), paper * 0.66);
    bird = fold(bird, triangle(q, vec2(-0.26, -0.12), vec2(-0.16, 0.10), vec2(-1.02, 0.56)), paper * 0.80);
    bird = fold(bird, triangle(q, vec2(0.24, -0.12), vec2(0.18, 0.10), vec2(0.80, 0.64)), paper * 0.92);
    bird = fold(bird, triangle(q, vec2(0.80, 0.65), vec2(0.70, 0.52), vec2(1.02, 0.44)), paper * 0.74);
    bird = fold(bird, triangle(q, vec2(-0.36, 0.06), vec2(0.36, 0.06), vec2(0.0, -0.36)), paper * 0.84);
    bird = fold(bird, triangle(q, vec2(-0.36, 0.06), vec2(0.0, 0.10), vec2(0.0, -0.36)), paper * 0.95);
    vec2 tip = vec2(-0.42 + 0.10 * flap, 1.18 * up - 0.10);
    bird = fold(bird, triangle(q, vec2(-0.34, 0.06), root, tip), paper * (0.94 + 0.12 * flap));
    bird = fold(bird, triangle(q, root, vec2(0.34, 0.06), tip), paper * (0.80 + 0.10 * flap));
    return bird;
}

vec4 scene(vec2 p) {
    float d = frameDistance(p);
    // Triangles of paper. Each one has the color of the room behind its middle.
    float cells = 10.0;
    vec2 g = vec2(p.x - p.y * 0.57735, p.y * 1.1547) * cells;
    vec2 id = floor(g);
    vec2 f = fract(g);
    float upper = step(1.0, f.x + f.y);
    vec2 mid = id + mix(vec2(0.3333), vec2(0.6667), upper);
    vec2 center = vec2(mid.x + mid.y * 0.5, mid.y * 0.86603) / cells;
    // Distance to the nearest fold.
    vec3 sides = mix(vec3(f.x, f.y, 1.0 - f.x - f.y), vec3(1.0 - f.x, 1.0 - f.y, f.x + f.y - 1.0), upper);
    float edge = min(sides.x, min(sides.y, sides.z));
    float rnd = hash2(id + upper * 31.0);

    vec3 seen = camera(center, 3.5);
    float light = luma(seen);
    // Soft papers: cream, coral, sand, sage and blue, chosen by where they lie and how bright it is there.
    float pick = clouds(center * 0.23 + 0.13) * 1.9 - 0.42 + (rnd - 0.5) * 0.34;
    vec3 paper = mix(vec3(0.24, 0.40, 0.58), vec3(0.50, 0.70, 0.70), smoothstep(0.0, 0.32, pick));
    paper = mix(paper, vec3(0.98, 0.90, 0.78), smoothstep(0.28, 0.52, pick));
    paper = mix(paper, vec3(0.98, 0.68, 0.58), smoothstep(0.50, 0.76, pick));
    paper = mix(paper, vec3(0.78, 0.38, 0.46), smoothstep(0.74, 1.05, pick));
    vec3 color = mix(paper, paper * (0.30 + 1.10 * light) + (seen - light) * 0.55, 0.88);

    // Each triangle leans its own way. A wave runs out from the frame and tips them.
    float reach = mix(length(center - frameCenter()), frameDistance(center), uPresence);
    float wave = sin(reach * 7.0 - uTime * 1.5);
    float tilt = (upper - 0.5) * 0.24 + (rnd - 0.5) * 0.22 + 0.11 * wave + 0.05 * sin(uTime * 0.7 + rnd * 30.0);
    color *= 0.97 + tilt;
    // A slope of light over each one, the crease and its bright rim.
    color *= 0.95 + 0.14 * (sides.x - sides.y) * (upper * 2.0 - 1.0);
    color = mix(color, paper * 0.52, smoothstep(0.075, 0.040, edge) * 0.85);
    color += vec3(0.16, 0.14, 0.12) * smoothstep(0.035, 0.0, abs(edge - 0.095)) * (0.55 + 1.6 * tilt);
    // Fibers of the paper.
    color *= 0.94 + 0.13 * noise3(p * vec2(1.7, 2.3)).g;
    // Paper has a cut edge around the frame, with its shadow.
    color = mix(color, vec3(1.0, 0.97, 0.92), smoothstep(0.030, 0.022, d) * 0.9);
    color *= 1.0 - 0.28 * smoothstep(0.070, 0.028, d) * step(0.026, d);

    // Cranes fly around the frame. Each throws a shadow on the folded room.
    float wide = uCameraMap.z / uCameraMap.x;
    for (int i = 0; i < 7; i++) {
        float n = float(i);
        float t = uTime * (0.20 + 0.03 * hash1(n)) + n * 0.8976;
        vec2 round2 = vec2(cos(t) * wide * (0.72 + 0.22 * hash1(n + 0.2)), sin(t) * (0.58 + 0.26 * hash1(n + 0.4)));
        vec2 at = round2 + vec2(0.0, 0.05 + 0.03 * sin(uTime * 1.1 + n * 2.0));
        float size = 0.080 + 0.035 * hash1(n + 0.7);
        float way = sin(t) > 0.0 ? -1.0 : 1.0;
        // They turn by getting narrow for a moment.
        float slim = clamp(abs(sin(t)) * 3.5, 0.25, 1.0) * way;
        vec2 q = (p - at) / size;
        q = vec2(q.x / slim, q.y);
        q = turn(-0.18 * cos(t)) * q;
        float flap = sin(uTime * 2.6 + n * 1.7);
        vec3 tone = mod(n, 4.0) < 0.5 ? vec3(1.0, 0.98, 0.94) : mod(n, 4.0) < 1.5 ? vec3(1.0, 0.50, 0.42) : mod(n, 4.0) < 2.5 ? vec3(1.0, 0.82, 0.42) : vec3(0.48, 0.78, 0.84);
        vec2 s = q - vec2(0.22 / slim * way, -0.34);
        float shade = triangle(s, vec2(-1.0, 0.45), vec2(0.95, 0.50), vec2(0.0, -0.42));
        color *= 1.0 - 0.22 * smoothstep(-0.16, 0.12, shade);
        vec4 bird = crane(q, flap, tone);
        color = mix(color, bird.rgb, bird.a);
    }
    return vec4(color, 0.96);
}
