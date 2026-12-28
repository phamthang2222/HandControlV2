// Draws scenes with the shaders of the app, to look at them without a phone. Needs Playwright.
//
//   node preview.js <camera.png> <out folder> <time in seconds> [scene ...]
//
// Writes <scene>.png as the camera screen shows it, and <scene>_art.png with the scene alone.
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const ASSETS = path.join(__dirname, '../../app/src/main/assets/scenes');
const [cameraFile, out, time, ...names] = process.argv.slice(2);
const SERVER = path.join(__dirname, '../../server');
const scenes = JSON.parse(fs.readFileSync(path.join(SERVER, 'effects.json'), 'utf8')).data
    .filter(({ feature }) => feature !== 'effect_control')
    .map(({ feature, code, config, files }) => ({
        name: code, isWindow: feature === 'hand_tracking', rim: config.rim,
        files: Object.fromEntries(files.map(({ type, url }) => [type, path.join(SERVER, new URL(url).pathname)]))
    }));
const read = name => fs.readFileSync(path.join(ASSETS, name), 'utf8');
const url = file => `data:image/${path.extname(file).slice(1)};base64,` + fs.readFileSync(file).toString('base64');

async function draw(job) {
    const load = src => new Promise((done, fail) => {
        const image = new Image();
        image.onload = () => done(image);
        image.onerror = fail;
        image.src = src;
    });
    const canvas = document.createElement('canvas');
    const gl = canvas.getContext('webgl', { preserveDrawingBuffer: true, premultipliedAlpha: false, alpha: false });
    const VERTEX = `attribute vec2 aPosition; varying vec2 vPoint; varying vec2 vView; uniform vec4 uRange;
        void main() { gl_Position = vec4(aPosition * 2.0 - 1.0, 0.0, 1.0); vView = aPosition; vPoint = aPosition * uRange.xy + uRange.zw; }`;
    const program = fragment => {
        const p = gl.createProgram();
        for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, fragment]]) {
            const s = gl.createShader(type);
            gl.shaderSource(s, source);
            gl.compileShader(s);
            if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(job.name + ': ' + gl.getShaderInfoLog(s));
            gl.attachShader(p, s);
        }
        gl.bindAttribLocation(p, 0, 'aPosition');
        gl.linkProgram(p);
        if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p));
        return p;
    };
    const texture = (unit, image, repeat) => {
        gl.activeTexture(gl.TEXTURE0 + unit);
        gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
        const mipmaps = unit === 1 || unit === 2;
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, mipmaps ? gl.LINEAR_MIPMAP_LINEAR : gl.LINEAR);
        const wrap = repeat ? gl.REPEAT : gl.CLAMP_TO_EDGE;
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, wrap);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, wrap);
        gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, true);
        gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true);
        if (image) {
            gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, image);
            if (mipmaps) gl.generateMipmap(gl.TEXTURE_2D);
        }
    };
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([0, 0, 1, 0, 0, 1, 1, 1]), gl.STATIC_DRAW);
    gl.enableVertexAttribArray(0);
    gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
    const camera = await load(job.camera);
    const half = document.createElement('canvas');
    half.width = 512; half.height = 1024;
    half.getContext('2d').drawImage(camera, 0, 0, 512, 1024);
    texture(0, await load(job.noise), true);
    texture(1, half, false);
    texture(2, job.sprites ? await load(job.sprites) : half, false);

    const uniforms = p => new Proxy({}, { get: (_, name) => gl.getUniformLocation(p, name) });
    const W = camera.width, H = camera.height, aspect = W / H;
    // Corners in the view, y up.
    const corners = job.corners;
    const xs = corners.map(c => c[0] * aspect * 2), ys = corners.map(c => c[1] * 2);
    const mid = [xs, ys].map(v => (Math.min(...v) + Math.max(...v)) / 2);
    const scale = Math.max((Math.max(...xs) - Math.min(...xs)) / 2 / 1.5, (Math.max(...ys) - Math.min(...ys)) / 2 / 1.1);
    // From p to the view: v = p * map.xy + map.zw
    const map = job.isWindow ? [scale / aspect / 2, scale / 2, mid[0] / aspect / 2, mid[1] / 2] : [1 / aspect / 2, 0.5, 0.5, 0.5];
    const [w, h] = job.isWindow ? [640, 480] : [480, Math.round(480 / aspect)];
    const range = job.isWindow ? [3.2, 2.4, -1.6, -1.2] : [2 * aspect, 2, -aspect, -1];
    const local = corners.map(c => [(c[0] - map[2]) / map[0], (c[1] - map[3]) / map[1]]);

    canvas.width = w * job.scale; canvas.height = h * job.scale;
    gl.viewport(0, 0, canvas.width, canvas.height);
    const scene = program(job.scene);
    gl.useProgram(scene);
    const u = uniforms(scene);
    gl.uniform4fv(u.uRange, range);
    gl.uniform1f(u.uTime, job.time);
    gl.uniform2f(u.uPan, map[2] * 2 - 1, map[3] * 2 - 1);
    gl.uniform4fv(u.uCameraMap, map);
    gl.uniform2fv(u.uCorners, local.flat());
    gl.uniform1f(u.uPresence, job.presence);
    gl.uniform1i(u.uNoise, 0); gl.uniform1i(u.uCamera, 1); gl.uniform1i(u.uSprites, 2);
    gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
    const error = gl.getError();
    if (error) throw new Error('GL error ' + error);
    const art = canvas.toDataURL('image/png');

    texture(3, canvas, false);
    texture(4, camera, false);
    canvas.width = W; canvas.height = H;
    gl.viewport(0, 0, W, H);
    const composite = program(job.composite);
    gl.useProgram(composite);
    const c = uniforms(composite);
    gl.uniform4f(c.uRange, 1, 1, 0, 0);
    gl.uniform1i(c.uCameraImage, 4); gl.uniform1i(c.uScene, 3);
    gl.uniform4f(c.uSceneMap, 1 / map[0] / range[0], 1 / map[1] / range[1], (-map[2] / map[0] - range[2]) / range[0], (-map[3] / map[1] - range[3]) / range[1]);
    gl.uniform2fv(c.uFrame, corners.map(q => [q[0] * aspect * 2, q[1] * 2]).flat());
    gl.uniform2f(c.uUnits, aspect * 2, 2);
    gl.uniform1f(c.uInside, job.isWindow ? 1 : -1);
    gl.uniform1f(c.uOpacity, 1); gl.uniform1f(c.uRimOpacity, job.presence);
    gl.uniform3fv(c.uRim, job.rim);
    gl.uniform1f(c.uTime, job.time);
    gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
    const full = canvas.toDataURL('image/png');
    gl.getExtension('WEBGL_lose_context').loseContext();
    return { art, full };
}

(async () => {
    const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
    const page = await browser.newPage();
    fs.mkdirSync(out, { recursive: true });
    for (const { name, isWindow, rim, files } of scenes.filter(scene => !names.length || names.includes(scene.name))) {
        // Alpha is written through a canvas without alpha, so the scene is laid over the camera here.
        const job = {
            name, time: Number(time), isWindow, rim,
            camera: url(cameraFile), noise: url(path.join(ASSETS, 'noise.png')), sprites: files.texture && url(files.texture),
            scene: read('common.glsl') + fs.readFileSync(files.shader, 'utf8') + (isWindow ? read('main.glsl')
                : read('main.glsl').replace('vec4(color.rgb + grain, color.a)', 'vec4(mix(camera(vPoint, 0.0), color.rgb, color.a) + grain, 1.0)')),
            composite: 'precision highp float; uniform sampler2D uCameraImage; vec3 cameraColor() { return texture2D(uCameraImage, vView).rgb; }'
                .replace('uniform', 'varying vec2 vView; uniform') + read('composite.glsl'),
            // CORNERS, as x,y and so on with y up, puts the frame somewhere else.
            corners: process.env.CORNERS ? process.env.CORNERS.split(' ').map(c => c.split(',').map(Number))
                : [[0.167, 0.545], [0.833, 0.545], [0.755, 0.385], [0.245, 0.385]],
            scale: Number(process.env.SCALE || 1), presence: Number(process.env.PRESENCE || 1)
        };
        try {
            const result = await page.evaluate(draw, job);
            for (const [suffix, data] of [['_art', result.art], ['', result.full]]) {
                fs.writeFileSync(path.join(out, `${name}${suffix}.png`), Buffer.from(data.split(',')[1], 'base64'));
            }
            console.log('drew', name);
        } catch (e) { console.log('FAILED', name, e.message); }
    }
    await browser.close();
})();
