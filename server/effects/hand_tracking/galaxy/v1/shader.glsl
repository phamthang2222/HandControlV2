// A tilted spiral galaxy that turns slowly among violet and blue nebulae.
vec4 scene(vec2 p) {
    vec2 far = p + uPan * 0.12;
    float haze = clouds(far * 0.16 + vec2(uTime * 0.002, 0.0));
    float haze2 = noise3(far * 0.23 + 0.5).g;
    vec3 color = mix(vec3(0.012, 0.012, 0.05), vec3(0.10, 0.03, 0.22), smoothstep(0.35, 0.8, haze));
    color += vec3(0.02, 0.10, 0.20) * smoothstep(0.45, 0.9, haze2);
    color += stars(far, 13.0, 0.35) * 0.7 + stars(far + 4.7, 28.0, 0.3) * 0.45;

    vec2 q = turn(0.42) * (p + uPan * 0.35);
    float bulge = dot(q * vec2(1.0, 1.35), q * vec2(1.0, 1.35));
    q.y *= 2.25;
    float r = length(q) + 1e-4;
    float swirl = 2.6 * log(r + 0.12);
    // The same clouds, wound up around the core.
    vec2 wound = turn(-swirl - uTime * 0.06) * q;
    float dust = clouds(wound * 0.42);
    float fine = noise3(wound * 1.35 + 0.2).g;
    float angle = atan(wound.y, wound.x);
    float arm = 0.5 + 0.5 * cos(2.0 * angle + dust * 2.2);
    arm = pow(arm, 1.7);
    float disc = exp(-r * 1.55) * smoothstep(1.75, 0.5, r);

    vec3 armColor = mix(vec3(0.95, 0.55, 0.75), vec3(0.32, 0.48, 1.0), smoothstep(0.12, 0.85, r));
    color += armColor * arm * disc * (0.45 + 1.7 * fine * fine) * 2.3;
    color += vec3(0.42, 0.22, 0.65) * disc * dust * 0.75;
    // Pink clouds where stars are born, and dark lanes along the inside of the arms.
    float knots = smoothstep(0.62, 0.85, noise3(wound * 0.9 + 0.7).r) * arm * disc;
    color += vec3(1.0, 0.25, 0.5) * knots * 1.6;
    float lane = smoothstep(0.35, 0.75, 0.5 + 0.5 * cos(2.0 * angle + 1.35 + dust * 3.0));
    color *= 1.0 - 0.62 * lane * smoothstep(0.1, 0.35, r) * smoothstep(1.3, 0.4, r) * (0.4 + dust);
    color += stars(wound * 0.9 + 9.0, 24.0, 0.55) * disc * 2.2 * (0.3 + arm);

    color += vec3(1.0, 0.72, 0.42) * exp(-bulge * 11.0) * 1.15;
    color += vec3(1.0, 0.92, 0.78) * exp(-bulge * 70.0) * 1.1;
    color += vec3(0.75, 0.4, 0.5) * exp(-bulge * 2.6) * 0.2;
    return vec4(color / (1.0 + color * 0.35), 1.0);
}
