"""The year numbers, the firecrackers, the greeting and the small things that float around."""

import math
from pathlib import Path
import numpy as np, bpy
from mathutils import Matrix, Vector, Euler
import shapes as S, look as K

FPS = 30
LAST = 300
STEP = 10  # the export samples every tenth frame
HERE = Path(__file__).resolve().parent


def materials():
    fil = K.picture('small_filigree', K.filigree(1024, 256, 4, 1, border=False))
    band = K.picture('ray', rays())
    red = dict(rough=0.3, distance=0.012)
    return dict(
        gold=K.metal('t_gold', (1.0, 0.6, 0.13), 0.22),
        copper=K.metal('t_copper', (0.93, 0.20, 0.07), 0.33, fil, 1.0, dark=(0.7, 0.05, 0.02), distance=0.02),
        copper_plain=K.metal('t_copper_plain', (1.0, 0.17, 0.05), 0.42, metallic=0.8),
        lacquer=K.metal('t_lacquer', (0.75, 0.012, 0.01), 0.32, metallic=0.55),
        paper=K.metal('t_paper', (0.8, 0.02, 0.012), 0.42, metallic=0.35),
        pink=K.metal('t_pink', (1.0, 0.22, 0.36), 0.45, metallic=0.1),
        yellow=K.metal('t_yellow', (1.0, 0.62, 0.03), 0.45, metallic=0.1),
        green=K.metal('t_green', (0.12, 0.5, 0.08), 0.45, metallic=0.2),
        disc=K.metal('t_disc', (0.62, 0.01, 0.008), 0.38, band, 1.0, distance=0.03, metallic=0.5),
        bark=K.metal('t_bark', (0.45, 0.16, 0.05), 0.4, metallic=0.5),
    )


def rays():
    n = 1024
    y, x = np.mgrid[0:n, 0:n] / (n - 1) * 2 - 1
    r = np.hypot(x, y)
    a = np.arctan2(y, x)
    return (np.clip(np.cos(a * 24) * 3 * r, -1, 1) * 0.5 + 0.5).astype(np.float32)


# ---------------------------------------------------------------- numbers
def resample(P, n):
    P = np.asarray(P, float)
    d = np.r_[0, np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=1))]
    t = np.linspace(0, d[-1], n)
    return np.stack([np.interp(t, d, P[:, 0]), np.interp(t, d, P[:, 1])], -1)


def rounded(P, n, r=6):
    P = resample(P, 400)
    k = np.exp(-0.5 * (np.arange(-3 * r, 3 * r + 1) / r) ** 2)
    k /= k.sum()
    Q = np.stack(
        [np.convolve(np.pad(P[:, i], 3 * r, mode='reflect', reflect_type='odd'), k, 'valid') for i in (0, 1)], -1
    )
    return resample(Q, n)


RINGS = 100
LAP = 0.05  # a stroke comes forward a little along its way, so that it can cross itself


def line_two():
    a = np.radians(np.linspace(172, -32, 60))
    arc = np.stack([0.31 * np.cos(a), 0.66 + 0.27 * np.sin(a)], -1)
    return rounded(np.r_[arc, [[-0.29, 0.07], [0.36, 0.07]]], RINGS, 9)


def line_zero():
    a = np.linspace(0, S.TAU, 200) + math.pi / 2
    e = lambda t, p: np.sign(t) * np.abs(t) ** p
    return resample(np.stack([0.3 * e(np.cos(a), 0.86), 0.5 + 0.43 * e(np.sin(a), 0.86)], -1), RINGS)


def line_six():
    """From the inside of the loop to the tip at the top."""
    a = np.radians(np.linspace(168, -180, 90))
    loop = np.stack([0.295 * np.cos(a), 0.345 + 0.275 * np.sin(a)], -1)
    stem = S.smooth_path(
        [(-0.295, 0.345, 0), (-0.28, 0.52, 0), (-0.16, 0.76, 0), (0.02, 0.89, 0), (0.22, 0.93, 0)], 50
    )[:, :2]
    return resample(np.r_[loop, stem[1:]], RINGS)


def line_seven():
    return rounded([(-0.32, 0.93), (0.33, 0.93), (0.3, 0.84), (-0.08, 0.07)], RINGS, 8)


def unroll(A, B, u):
    """Bends line A into line B by their curvature, so that the 6 opens like a ribbon."""

    def parts(P):
        d = np.diff(P, axis=0)
        return np.linalg.norm(d, axis=1).sum(), np.unwrap(np.arctan2(d[:, 1], d[:, 0]))

    la, ta = parts(A)
    lb, tb = parts(B)
    L = la + (lb - la) * u
    t = ta + (tb - ta) * u
    s = L / (len(A) - 1)
    P = np.r_[[[0, 0]], np.cumsum(np.stack([np.cos(t), np.sin(t)], -1) * s, axis=0)]
    mid = lambda P: (P.min(0) + P.max(0)) / 2
    return P - mid(P) + mid(A) + (mid(B) - mid(A)) * u


# across the stroke (-1 to 1), depth, part of the face
SECTION = [
    (-0.60, 0.50, 1),
    (-0.32, 0.78, 1),
    (0, 0.88, 1),
    (0.32, 0.78, 1),
    (0.60, 0.50, 1),
    (0.66, 0.90, 0),
    (0.80, 1.08, 0),
    (0.95, 0.86, 0),
    (1.0, 0.4, 0),
    (0.9, -0.7, 0),
    (-0.9, -0.7, 0),
    (-1.0, 0.4, 0),
    (-0.95, 0.86, 0),
    (-0.80, 1.08, 0),
    (-0.66, 0.90, 0),
]
FACE = 4


def stroke_points(P, closed, w=0.125, depth=0.13):
    T = np.gradient(P, axis=0)
    if closed:
        T[0] = T[-1] = P[1] - P[-2]
    T /= np.linalg.norm(T, axis=1, keepdims=True)
    N = np.stack([-T[:, 1], T[:, 0]], -1)
    n = len(P)
    v = []
    for i in range(n):
        k = 1.0
        if not closed:
            e = min(i, n - 1 - i) / (n - 1) * 7.0
            if e < 0.42:
                k = math.sqrt(max(0, 1 - (1 - e / 0.42) ** 2)) * 0.55 + 0.45
        for a, z, _ in SECTION:
            q = P[i] + N[i] * a * w * k
            v.append((q[0], -z * depth - (0 if closed else LAP * i / (n - 1)), q[1]))
    if not closed:
        for i in (0, n - 1):
            v.append((P[i][0] + T[i][0] * (0.02 if i else -0.02), 0, P[i][1] + T[i][1] * (0.02 if i else -0.02)))
    return np.array(v)


def stroke(name, P, M, closed=False):
    m = len(SECTION)
    n = len(P)
    v = stroke_points(P, closed)
    L = np.linalg.norm(np.diff(P, axis=0), axis=1).sum()
    uv = [(i / (n - 1) * L / 0.7, (a + 0.60) / 1.2) for i in range(n) for a, _, _ in SECTION] + (
        [] if closed else [(0, 0), (0, 0)]
    )
    f = []
    mi = []
    for i in range(n - 1):
        for j in range(m):
            k = (j + 1) % m
            f.append((i * m + j, (i + 1) * m + j, (i + 1) * m + k, i * m + k))
            mi.append(0 if j < FACE else 1)
    if not closed:
        for j in range(m):
            k = (j + 1) % m
            f.append((n * m, j, k))
            mi.append(1)
            f.append((n * m + 1, (n - 1) * m + k, (n - 1) * m + j))
            mi.append(1)
    o = S.add(name, v, f, [M['copper'], M['gold']], uv, matidx=mi)
    return o


def sharp(o):
    """Keeps the edges of the gold rim crisp."""
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.select_all(action='DESELECT')
    o.select_set(True)
    bpy.ops.object.shade_smooth_by_angle(angle=math.radians(38))


SCALE = 0.68
ADVANCE = 0.83
X0 = -1.5 * ADVANCE


def place(o, k, dy=-0.5):
    o.matrix_world = Matrix.Scale(SCALE / 1.0, 4) @ Matrix.Translation(((k - 1.5) * ADVANCE, 0, dy))


def year(M, name, last):
    out = []
    for k, l in enumerate((line_two(), line_zero(), line_two(), line_six())[: 4 if last else 3]):
        o = stroke(f'{name}{k}', l, M, k == 1)
        sharp(o)
        place(o, k)
        out.append(o)
    return out


KEYS = 9
KEY_FRAMES = [round(i * LAST / KEYS / STEP) * STEP for i in range(KEYS + 1)]


def morph(M, name):
    A, B = line_six(), line_seven()
    o = stroke(name, A, M)
    sharp(o)
    place(o, 3)
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.select_all(action='DESELECT')
    o.select_set(True)
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    return o


def morph_shapes():
    A, B = line_six(), line_seven()
    W = Matrix.Scale(SCALE, 4) @ Matrix.Translation((1.5 * ADVANCE, 0, -0.5))
    W = np.array(W)
    e = lambda x: x * x * (3 - 2 * x)
    return [stroke_points(unroll(A, B, e(i / KEYS)), False) @ W[:3, :3].T + W[:3, 3] for i in range(KEYS + 1)]


# ---------------------------------------------------------------- small things
def blossom(name, M, color, r=1.0, petals=5):
    out = []
    for k in range(petals):
        v = []
        nu, nv = 5, 5
        for i in range(nu):
            for j in range(nv):
                u = i / (nu - 1)
                w = (j / (nv - 1) - 0.5) * 2
                half = 0.40 * math.sin(math.pi * min(1, 0.16 + 0.75 * u)) ** 0.8
                notch = 0.09 * (1 - abs(w)) ** 2 * (u == 1)
                R = 0.1 + 0.88 * u - notch - 0.12 * w * w * u
                v.append(
                    (
                        R * math.cos(w * half * 1.15) * 1.0,
                        R * math.sin(w * half * 1.75),
                        0.05 + 0.34 * u * u - 0.10 * (1 - w * w) * u,
                    )
                )
        o = S.add(name, v, S.grid_faces(nu, nv), M[color], outward=False)
        o.matrix_world = Matrix.Rotation(k * S.TAU / petals + math.pi / 2, 4, 'Z') @ Matrix.Scale(r, 4)
        out.append(o)
    c = S.sphere(name, 0.13 * r, M['gold'], 8, 5)
    c.location = (0, 0, 0.09 * r)
    out.append(c)
    st = S.sphere('st', 1, M['gold'], 6, 4)
    for k in range(7):
        a = k / 7 * S.TAU + 0.3
        out.append(S.copy(st, (0.27 * r * math.cos(a), 0.27 * r * math.sin(a), 0.2 * r), scale=0.045 * r))
    bpy.data.objects.remove(st)
    return out


FRONT = Matrix.Rotation(math.radians(90), 4, 'X')  # what lies flat with its top up turns to the viewer


def turn(objs, m):
    bpy.context.view_layer.update()
    for o in objs:
        o.matrix_world = m @ o.matrix_world
    return objs


def moved(objs, x, y, z, s=1.0, rz=0, tilt=0):
    return turn(
        objs,
        Matrix.Translation((x, y, z))
        @ Matrix.Rotation(rz, 4, 'Y')
        @ Matrix.Rotation(tilt, 4, 'X')
        @ Matrix.Scale(s, 4),
    )


def tassel(M, top, length, r=0.05, mat='lacquer'):
    x, y, z = top
    b = S.sphere('t', r * 1.1, M['gold'], 10, 6)
    b.location = (x, y, z)
    t = S.lathe(
        't',
        [
            (r * 0.35, z - r * 0.6),
            (r * 0.9, z - r * 1.7),
            (r * 1.05, z - r * 3),
            (r * 1.3, z - length),
            (0.001, z - length * 1.01),
        ][::-1],
        14,
        M[mat],
    )
    t.location = (x, y, 0)
    ring = S.lathe('t', [(r * 0.95, z - r * 2.5), (r * 1.12, z - r * 2.2), (r * 0.95, z - r * 1.9)], 12, M['gold'])
    ring.location = (x, y, 0)
    return [b, t, ring]


def cord(M, pts, r=0.012, mat='gold', n=14):
    return S.tube('cord', S.smooth_path(pts, n), r, 6, M[mat], up=(0, 1, 0))


def lantern(M):
    """A round lantern, 2 high with its tassel."""
    n = 16
    prof = [(0.62 * math.cos(t) ** 0.72 + 0.02, 0.52 * math.sin(t) + 0.18) for t in np.linspace(-1.15, 1.15, 9)]
    v = []
    for i in range(n * 2 + 1):
        a = i / (2 * n) * S.TAU
        k = 1 if i % 2 else 0.93
        for r, z in prof:
            v.append((r * k * math.cos(a), r * k * math.sin(a), z))
    out = [S.add('l', v, S.grid_faces(2 * n + 1, 9), M['lacquer'])]
    for z, s in ((0.66, 1), (-0.30, -1)):
        out.append(
            S.lathe(
                'l',
                [
                    (0.001, z - 0.07 * s),
                    (0.36, z - 0.06 * s),
                    (0.36, z + 0.05 * s),
                    (0.27, z + 0.09 * s),
                    (0.001, z + 0.09 * s),
                ][::s],
                16,
                M['gold'],
            )
        )
    for i in range(8):
        a = (i + 0.5) / 8 * S.TAU
        out.append(
            S.tube(
                'l',
                [(r * 1.0 * math.cos(a), r * 1.0 * math.sin(a), z) for r, z in prof],
                0.018,
                5,
                M['gold'],
                up=(math.sin(a), -math.cos(a), 0),
            )
        )
    out += [cord(M, [(0, 0, 0.74), (0.05, 0, 0.86), (0, 0, 0.98), (-0.05, 0, 0.86), (0, 0, 0.74)], 0.018)]
    return out + tassel(M, (0, 0, -0.46), 0.52, 0.09)


def envelope(M):
    """A red envelope with a coin on it."""
    w, h, d = 0.62, 0.95, 0.05
    out = []

    def slab(w, h, y0, y1, mat, b=0.03):
        p = [(-w + b, -h), (w - b, -h), (w, -h + b), (w, h - b), (w - b, h), (-w + b, h), (-w, h - b), (-w, -h + b)]
        v = [(x, y0, z) for x, z in p] + [(x, y1, z) for x, z in p]
        f = [tuple(range(8)), tuple(range(15, 7, -1))] + [(i, 8 + i, 8 + (i + 1) % 8, (i + 1) % 8) for i in range(8)]
        return S.add('e', v, f, mat, smooth=False)

    out.append(slab(w, h, -d, d, M['paper']))
    for s in (-1, 1):
        fr = [
            (-0.53, s * 0.056, -0.86),
            (0.53, s * 0.056, -0.86),
            (0.53, s * 0.056, 0.5),
            (-0.53, s * 0.056, 0.5),
            (-0.53, s * 0.056, -0.86),
        ]
        out += [S.tube('e', [a, b], 0.018, 5, M['gold'], up=(0, 1, 0)) for a, b in zip(fr, fr[1:])]
        flap = [(-0.62, s * 0.055, 0.93), (0, s * 0.075, 0.38), (0.62, s * 0.055, 0.93)]
        out += [S.tube('e', [a, b], 0.022, 5, M['gold'], up=(0, 1, 0)) for a, b in zip(flap, flap[1:])]
        c = S.coin('e', M['gold'], 16)
        c.matrix_world = Matrix.Translation((0, s * 0.07, 0.28)) @ FRONT @ Matrix.Scale(0.25, 4)
        out.append(c)
        bl = turn(blossom('e', M, 'yellow'), (FRONT if s < 0 else Matrix.Rotation(math.pi, 4, 'Z') @ FRONT))
        out += moved(bl, -0.0, s * 0.06, -0.4, 0.3)
    return out


def cracker(M):
    """One firecracker, 2 long."""
    r = 0.27
    out = [S.lathe('c', [(r, -0.72), (r * 1.0, -0.3), (r, 0.3), (r, 0.72)], 18, M['lacquer'])]
    for s in (-1, 1):
        p = [
            (r * 1.0, 0.70),
            (r * 1.12, 0.71),
            (r * 1.12, 0.80),
            (r * 1.04, 0.82),
            (r * 1.04, 0.88),
            (r * 1.12, 0.90),
            (r * 1.12, 0.985),
            (r * 1.02, 1.0),
            (r * 0.8, 0.985),
            (r * 0.72, 0.96),
            (0.001, 0.96),
        ]
        q = [(a, s * b) for a, b in p]
        out.append(S.lathe('c', q[::s], 18, M['gold']))
        for k in range(4):
            a = k * S.TAU / 4
            out.append(
                S.tube(
                    'c',
                    [
                        (0.05 * math.cos(a), 0.05 * math.sin(a), s * 0.975),
                        (0.16 * math.cos(a), 0.16 * math.sin(a), s * 0.975),
                        (0.13 * math.cos(a + 0.8), 0.13 * math.sin(a + 0.8), s * 0.975),
                    ],
                    0.016,
                    4,
                    M['gold'],
                )
            )
    for z in (-0.42, 0.42):
        out.append(S.lathe('c', [(r * 1.0, z - 0.025), (r * 1.06, z), (r * 1.0, z + 0.025)], 18, M['gold']))
    return out


def text(name, s, font, mats, size=1.0, depth=0.05, bevel=0.02, offset=0.0, res=3):
    c = bpy.data.curves.new(name, 'FONT')
    c.body = s
    c.font = bpy.data.fonts.load(str(HERE / font), check_existing=True)
    c.size = size
    c.align_x = 'CENTER'
    c.align_y = 'CENTER'
    c.extrude = depth
    c.bevel_depth = bevel
    c.bevel_resolution = 1
    c.offset = offset
    c.resolution_u = res
    o = bpy.data.objects.new(name, c)
    bpy.context.scene.collection.objects.link(o)
    bpy.context.view_layer.update()
    m = bpy.data.meshes.new_from_object(o.evaluated_get(bpy.context.evaluated_depsgraph_get()))
    bpy.data.objects.remove(o)
    m.materials.clear()
    [m.materials.append(x) for x in mats]
    o = bpy.data.objects.new(name, m)
    bpy.context.scene.collection.objects.link(o)
    if not m.uv_layers.get('relief'):
        for l in list(m.uv_layers):
            m.uv_layers.remove(l)
        m.uv_layers.new(name='relief')
    n = np.empty(len(m.polygons) * 3)
    m.polygons.foreach_get('normal', n)
    n = n.reshape(-1, 3)
    m.polygons.foreach_set(
        'material_index', (np.abs(n[:, 2]) < 0.99).astype(int) if len(mats) > 1 else np.zeros(len(n), int)
    )
    return o


def charms(M, font):
    """Four red diamonds with a wish: peace, health, fortune, prosperity."""
    out = []
    r = 0.235
    zs = [0.62, 0.16, -0.30, -0.76]
    for word, z in zip(('An', 'Khang', 'Thịnh', 'Vượng'), zs):
        for s, y0, y1, m in (
            (1.0, -0.02, 0.02, 'gold'),
            (0.9, -0.032, 0.032, 'lacquer'),
            (0.76, -0.038, 0.038, 'gold'),
            (0.72, -0.042, 0.042, 'lacquer'),
        ):
            p = [(0, -r * s), (r * s, 0), (0, r * s), (-r * s, 0)]
            v = [(x, y0, z + q) for x, q in p] + [(x, y1, z + q) for x, q in p]
            out.append(
                S.add(
                    'd',
                    v,
                    [(0, 1, 2, 3), (7, 6, 5, 4)] + [(i, 4 + i, 4 + (i + 1) % 4, (i + 1) % 4) for i in range(4)],
                    M[m],
                    smooth=False,
                )
            )
        t = text(
            'd',
            word,
            font,
            [M['yellow']],
            size={'An': 0.34, 'Khang': 0.2, 'Thịnh': 0.2, 'Vượng': 0.18}[word],
            depth=0.004,
            bevel=0.003,
            offset=0.002,
            res=2,
        )
        S.decimate(t, 500)
        t.matrix_world = Matrix.Translation((0, -0.045, z)) @ FRONT
        out.append(t)
        b = S.sphere('d', 0.026, M['gold'], 8, 5)
        b.location = (0, 0, z - r * 1.02)
        out.append(b)
    out.append(cord(M, [(0, 0, 1.0), (0, 0, 0.93), (0, 0, 0.855)], 0.01))
    return out + tassel(M, (0, 0, -1.03), 0.2, 0.028)


def cloud(M, flip=1):
    """A curl of cloud."""
    out = []
    for cx, cz, r, way in ((0, 0, 0.13, 1), (0.2, -0.05, 0.09, 1), (-0.19, -0.04, 0.1, -1)):
        a = np.linspace(0, 1, 34)
        t = -math.pi / 2 + way * a * 3.4 * math.pi
        q = r * (1 - a) ** 0.8 + 0.01
        out.append(
            S.tube(
                'w',
                np.stack([cx + q * np.cos(t), 0 * a, cz + q * np.sin(t)], -1),
                0.022 * (1 - a * 0.5),
                6,
                M['gold'],
                up=(0, 1, 0),
            )
        )
    out.append(
        S.tube(
            'w',
            S.smooth_path(
                [(-0.42, 0, -0.12), (-0.2, 0, -0.15), (0, 0, -0.135), (0.2, 0, -0.145), (0.44, 0, -0.11)], 24
            ),
            0.024 * np.sin(np.linspace(0.15, 3.0, 24)) + 0.004,
            6,
            M['gold'],
            up=(0, 1, 0),
        )
    )
    return moved(out, 0, 0, 0, 1.0) if flip > 0 else turn(out, Matrix.Diagonal((-1, 1, 1, 1)))


# ---------------------------------------------------------------- whole parts
def one_finger(M):
    out = year(M, 'one_finger', True)
    fr = lambda color, x, y, z, s, rz=0.0: moved(turn(blossom('b', M, color), FRONT), x, y, z, s, rz, -0.15)
    # a coin in the zero
    c = S.coin('c', M['gold'], 24)
    c.matrix_world = Matrix.Translation((-0.5 * ADVANCE * SCALE, 0.0, 0)) @ FRONT @ Matrix.Scale(0.115, 4)
    out.append(c)
    # a branch in bloom that grows across the bottom
    way = S.smooth_path(
        [
            (-0.98, -0.06, -0.42),
            (-0.6, -0.1, -0.47),
            (-0.15, -0.08, -0.42),
            (0.3, -0.1, -0.48),
            (0.7, -0.08, -0.43),
            (1.0, -0.05, -0.36),
        ],
        50,
    )
    out.append(S.tube('br', way, 0.02 * (1 - 0.4 * np.linspace(0, 1, 50)), 7, M['bark'], up=(0, 1, 0)))
    for a, b, c_ in (
        ((-0.6, -0.1, -0.47), (-0.68, -0.12, -0.56), (-0.8, -0.12, -0.6)),
        ((0.3, -0.1, -0.48), (0.4, -0.12, -0.57), (0.52, -0.12, -0.6)),
        ((-0.15, -0.08, -0.42), (-0.1, -0.12, -0.52), (0.0, -0.12, -0.58)),
        ((0.7, -0.08, -0.43), (0.82, -0.1, -0.5), (0.92, -0.1, -0.53)),
    ):
        out.append(
            S.tube(
                'br',
                S.smooth_path([a, b, c_], 12),
                0.013 * (1 - 0.5 * np.linspace(0, 1, 12)),
                6,
                M['bark'],
                up=(0, 1, 0),
            )
        )
    for col, x, z, s, r in (
        ('pink', -0.93, -0.40, 0.10, 0),
        ('pink', -0.70, -0.5, 0.13, 0.5),
        ('yellow', -0.5, -0.42, 0.085, 0.2),
        ('pink', -0.30, -0.50, 0.10, 0.9),
        ('pink', -0.05, -0.47, 0.135, 0.3),
        ('yellow', 0.12, -0.55, 0.085, 0.1),
        ('pink', 0.34, -0.47, 0.11, 0.6),
        ('yellow', 0.52, -0.55, 0.095, 0.4),
        ('pink', 0.71, -0.44, 0.135, 0.2),
        ('pink', 0.92, -0.48, 0.09, 0.8),
        ('yellow', 0.99, -0.36, 0.075, 0.3),
        ('yellow', -0.82, -0.58, 0.08, 0.3),
        ('pink', 0.02, -0.61, 0.07, 0.3),
    ):
        out += fr(col, x, -0.19, z, s, r)
    # blossoms on the numbers, a cloud on each side, two lanterns
    for col, x, z, s, r in (
        ('pink', -0.985, 0.30, 0.10, 0.2),
        ('yellow', -0.88, 0.37, 0.07, 0.6),
        ('pink', 0.98, 0.0, 0.085, 0.7),
        ('yellow', 0.56, 0.33, 0.075, 0.1),
    ):
        out += fr(col, x, -0.13, z, s, r)
    for x, z, s, f in ((-0.38, 0.47, 0.42, 1), (0.38, 0.47, 0.42, -1)):
        out += moved(cloud(M, f), x, 0.02, z, s)
    for x in (-0.8, 0.88):
        out += moved(lantern(M), x, -0.02, -0.72, 0.16)
    return out


def disc(M):
    """The red moon behind the goat."""
    n = 72
    rs = [0.001, 0.3, 0.6, 0.84]
    v = []
    uv = []
    for r in rs:
        for i in range(n):
            a = i / n * S.TAU
            v.append((r * math.cos(a), 0, r * math.sin(a)))
            uv.append((0.5 + 0.5 * r * math.cos(a) / 0.84, 0.5 + 0.5 * r * math.sin(a) / 0.84))
    out = [
        S.add(
            'disc',
            v,
            [
                (i * n + j, i * n + (j + 1) % n, (i + 1) * n + (j + 1) % n, (i + 1) * n + j)[::-1]
                for i in range(3)
                for j in range(n)
            ],
            M['disc'],
            uv,
            outward=False,
        )
    ]
    for r0, r1, m, y in ((0.84, 0.985, 'lacquer', -0.004),):
        out.append(
            S.add(
                'd',
                [(r * math.cos(i / n * S.TAU), y, r * math.sin(i / n * S.TAU)) for r in (r0, r1) for i in range(n)],
                [(j, (j + 1) % n, n + (j + 1) % n, n + j)[::-1] for j in range(n)],
                M[m],
                outward=False,
            )
        )
    ring = lambda r, w: S.tube(
        'd',
        [(r * math.cos(i / n * S.TAU), -0.012, r * math.sin(i / n * S.TAU)) for i in range(n + 1)],
        w,
        6,
        M['gold'],
        up=(0, 1, 0),
        closed_ends=False,
    )
    out += [ring(0.985, 0.017), ring(0.84, 0.011), ring(0.815, 0.005)]
    for k in range(14):
        a = k / 14 * S.TAU + S.TAU / 28
        out += turn(
            cloud(M, 1 if k % 2 else -1),
            Matrix.Rotation(-(a - math.pi / 2), 4, 'Y') @ Matrix.Translation((0, -0.02, 0.92)) @ Matrix.Scale(0.34, 4),
        )
    return out


def ring_of(M, colors, n=8):
    """Turns around a fingertip that points up."""
    out = [
        S.tube(
            'r',
            [(0.8 * math.cos(t), 0.8 * math.sin(t), 0) for t in np.linspace(0, S.TAU, 49)],
            0.022,
            5,
            M['gold'],
            closed_ends=False,
        )
    ]
    for k in range(n):
        a = k / n * S.TAU
        m = Matrix.Rotation(a, 4, 'Z') @ Matrix.Translation((0.82, 0, 0)) @ Matrix.Rotation(math.pi / 2, 4, 'Y')
        kind = colors[k % len(colors)]
        if kind == 'coin':
            o = S.coin('r', M['gold'], 14)
            o.matrix_world = m @ Matrix.Scale(0.17, 4)
            out.append(o)
        else:
            out += turn(blossom('r', M, kind), m @ Matrix.Scale(0.24, 4))
    return out


def greeting(M, font):
    """HAPPY NEW YEAR, one object for each letter. Returns lists of objects with their middle."""
    out = []
    for line, z, size in (('HAPPY', 0.36, 0.52), ('NEW YEAR', -0.13, 0.40)):
        ls = [
            text('g', ch, font, [M['copper_plain'], M['gold']], size, 0.035, 0.02, 0.004, res=3) if ch != ' ' else None
            for ch in line
        ]
        w = [
            (max(v.co.x for v in l.data.vertices) - min(v.co.x for v in l.data.vertices)) if l else size * 0.32
            for l in ls
        ]
        gap = size * 0.07
        total = sum(w) + gap * (len(w) - 1)
        k = 1.9 / total if total > 1.9 else 1
        x = -total / 2
        for l, wi in zip(ls, w):
            if l:
                xs = [v.co.x for v in l.data.vertices]
                mid = (max(xs) + min(xs)) / 2
                c = ((x + wi / 2) * k, 0, z + 0.05 * math.cos((x + wi / 2) * k * 1.5))
                l.matrix_world = Matrix.Translation(c) @ FRONT @ Matrix.Scale(k, 4) @ Matrix.Translation((-mid, 0, 0))
                out.append(([l], c))
            x += wi + gap
    return out
