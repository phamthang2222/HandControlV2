// Goes before every scene. A scene defines:
//
//     vec4 scene(vec2 p)
//
// It returns the color and how much of the camera image that covers. For Hand Tracking, p is 0 in
// the middle of the frame between the hands, and the frame lies within -1.6..1.6 by -1.2..1.2. For
// Reverse Effects, p is 0 in the middle of the screen and y runs from -1 to 1. y points up.
precision highp float;

varying vec2 vPoint;
uniform float uTime;
// How far the frame is from the middle of the screen. Shifting near things more gives depth.
uniform vec2 uPan;
// From p to the camera image: scale, then offset.
uniform vec4 uCameraMap;
// The corners of the frame between the hands, in the units of p.
uniform vec2 uCorners[4];
// 0 while there is no frame, 1 while there is.
uniform float uPresence;
uniform sampler2D uNoise;
uniform sampler2D uCamera;
uniform sampler2D uSprites;

const float PI = 3.14159265;

float hash1(float n) { return fract(sin(n * 127.1) * 4375.85453); }
float hash2(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
vec2 hash22(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.xx + q.yz) * q.zy);
}
mat2 turn(float a) { float c = cos(a), s = sin(a); return mat2(c, s, -s, c); }
vec3 noise3(vec2 p) { return texture2D(uNoise, p).rgb; }
// Two reads at different scales, so that no steps show where one is stretched a lot.
float clouds(vec2 p) {
    return texture2D(uNoise, p).r * 0.65 + texture2D(uNoise, p * 2.7 + 0.37).g * 0.35;
}
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
vec2 cameraPoint(vec2 p) { return p * uCameraMap.xy + uCameraMap.zw; }
// More blur makes it softer: each step halves the detail.
vec3 camera(vec2 p, float blur) { return texture2D(uCamera, cameraPoint(p), blur).rgb; }

float segment(vec2 p, vec2 a, vec2 b) {
    vec2 q = p - a, e = b - a;
    return length(q - e * clamp(dot(q, e) / max(dot(e, e), 1e-6), 0.0, 1.0));
}
// Distance to the edge of the frame between the hands, negative inside. The frame shrinks to a point
// when the hands go away.
float openDistance(vec2 p) {
    vec2 q = p - uCorners[0];
    float nearest = dot(q, q);
    float side = 1.0;
    vec2 b = uCorners[3];
    for (int i = 0; i < 4; i++) {
        vec2 a = uCorners[i];
        vec2 e = b - a;
        vec2 w = p - a;
        vec2 r = w - e * clamp(dot(w, e) / max(dot(e, e), 1e-6), 0.0, 1.0);
        nearest = min(nearest, dot(r, r));
        bvec3 c = bvec3(p.y >= a.y, p.y < b.y, e.x * w.y > e.y * w.x);
        if (all(c) || all(not(c))) side = -side;
        b = a;
    }
    return side * sqrt(nearest);
}
// The same, but large while there is no frame, so that nothing is drawn around it.
float frameDistance(vec2 p) { return openDistance(p) + (1.0 - uPresence) * 3.0; }
vec2 frameCenter() {
    return (uCorners[0] + uCorners[1] + uCorners[2] + uCorners[3]) * 0.25;
}

// Twinkling stars. About one in `rare` cells has one.
vec3 stars(vec2 p, float cells, float rare) {
    vec2 q = p * cells;
    vec2 id = floor(q);
    vec2 r = hash22(id);
    float on = step(1.0 - rare, hash2(id + 7.3));
    vec2 at = fract(q) - 0.25 - r * 0.5;
    float twinkle = 0.65 + 0.35 * sin(uTime * (1.0 + r.x * 3.0) + r.y * 40.0);
    float size = 0.02 + 0.08 * r.x * r.x * r.x;
    float light = size * size / (dot(at, at) + 0.0008) * smoothstep(0.25, 0.05, length(at));
    return on * light * twinkle * mix(vec3(0.7, 0.82, 1.0), vec3(1.0, 0.88, 0.75), r.y) * 2.0;
}
