// Lays the scene over the camera image, inside or outside the frame between the hands.
// Goes after the declaration of vView and cameraColor(), which depend on the camera texture.
uniform sampler2D uScene;
// From the view to the scene texture: scale, then offset.
uniform vec4 uSceneMap;
// The corners of the frame, and the size of the view, in units of half the view height.
uniform vec2 uFrame[4];
uniform vec2 uUnits;
// 1 to show the scene inside the frame, -1 to show it outside.
uniform float uInside;
uniform float uOpacity;
uniform vec3 uRim;
uniform float uRimOpacity;
uniform float uTime;

void main() {
    vec3 color = cameraColor();
    vec2 p = vView * uUnits;

    float nearest = 1e6;
    float corner = 1e6;
    float side = 1.0;
    float along = 0.0;
    float sparkle = 0.0;
    vec2 b = uFrame[3];
    for (int i = 0; i < 4; i++) {
        vec2 a = uFrame[i];
        vec2 e = b - a;
        vec2 w = p - a;
        vec2 r = w - e * clamp(dot(w, e) / max(dot(e, e), 1e-6), 0.0, 1.0);
        nearest = min(nearest, dot(r, r));
        bvec3 c = bvec3(p.y >= a.y, p.y < b.y, e.x * w.y > e.y * w.x);
        if (all(c) || all(not(c))) side = -side;
        // A four-pointed star on each fingertip.
        vec2 s = abs(w);
        float size = 0.8 + 0.2 * sin(uTime * 4.0 + float(i) * 1.7);
        sparkle += 0.0011 * size / (s.x * s.y * 22.0 + dot(w, w) * 2.2 + 0.0011) * smoothstep(0.12 * size, 0.0, length(w));
        b = a;
    }
    float outside = side * sqrt(nearest);

    vec4 scene = texture2D(uScene, vView * uSceneMap.xy + uSceneMap.zw);
    float shown = smoothstep(0.002, -0.002, outside * uInside);
    color = mix(color, scene.rgb, shown * scene.a * uOpacity);

    float line = smoothstep(0.0042, 0.0012, abs(outside));
    float glow = exp(-abs(outside) * 48.0) * 0.34;
    vec3 light = (uRim * (line * 0.75 + glow) + vec3(line * 0.3) + mix(uRim, vec3(1.0), 0.6) * min(sparkle, 1.2)) * uRimOpacity;
    color = color + light - color * min(light, 1.0);
    gl_FragColor = vec4(color, 1.0);
}
