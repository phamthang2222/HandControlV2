// Goes after every scene.
void main() {
    vec4 color = scene(vPoint);
    // A little grain hides the steps in dark skies.
    float grain = (hash2(gl_FragCoord.xy) - 0.5) / 160.0;
    gl_FragColor = clamp(vec4(color.rgb + grain, color.a), 0.0, 1.0);
}
