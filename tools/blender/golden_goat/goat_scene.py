"""The goat with its saddle cloth and necklace, on a heap of gold, next to a pot of jewels."""

import math, numpy as np
from mathutils import Matrix, Vector, Euler, Quaternion
import goat as G, shapes as S, look as K
import bpy

GOLD = (1.0, 0.6, 0.13)


def materials():
    fil = K.picture('filigree', K.filigree(512, 1024, 2, 5, border=False))
    band = K.picture('band', K.filigree(1024, 256, 6, 1))
    return dict(
        gold=K.metal('gold', GOLD, 0.25),
        coin=K.metal('coin', (1.0, 0.58, 0.12), 0.3),
        horn=K.metal('horn', (1.0, 0.52, 0.1), 0.27),
        cloth=K.metal('cloth', GOLD, 0.28, fil, 1.0, dark=(0.42, 0.035, 0.012), distance=0.03),
        pot=K.metal('pot', GOLD, 0.25, band, 1.0, dark=(0.55, 0.2, 0.03), distance=0.035),
        ruby=K.metal('ruby', (0.95, 0.015, 0.05), 0.08),
        emerald=K.metal('emerald', (0.0, 0.34, 0.07), 0.1),
        diamond=K.metal('diamond', (0.95, 0.97, 1.0), 0.04),
        pearl=K.metal('pearl', (1.0, 0.86, 0.7), 0.25, metallic=0.35),
        eye=K.metal('eye', (1.0, 0.42, 0.05), 0.12),
        pupil=K.metal('pupil', (0.012, 0.006, 0.004), 0.1, metallic=0),
    )


def wrap(name, centre, direction, nu, nv, M, lift, uv=(1, 1)):
    """Lays a sheet on the body. centre(u, v) is inside of it, direction(u, v) points out."""
    U, W = np.meshgrid(np.linspace(0, 1, nu), np.linspace(0, 1, nv), indexing='ij')
    U, W = U.ravel(), W.ravel()
    C = np.array([centre(a, b) for a, b in zip(U, W)], np.float32)
    D = np.array([direction(a, b) for a, b in zip(U, W)], np.float32)
    D /= np.linalg.norm(D, axis=1, keepdims=True)
    p = G.march(C + D * 0.75, -D)
    n = G.normal(p)
    edge = np.minimum.reduce([U * nu, (1 - U) * nu, W * nv, (1 - W) * nv])
    l = np.where(edge < 0.5, -0.02, lift)
    return S.add(name, p + n * l[:, None], S.grid_faces(nu, nv), M, np.stack([U * uv[0], W * uv[1]], -1)), p, n


def goat(M, h=0.011, tris=15000):
    v, f = G.mesh(G.body, (-1.25, -0.55, -0.02), (1.45, 0.6, 2.35), h)
    body = S.add('body', v, f, M['gold'])
    S.decimate(body, tris)
    v, f = G.mesh(G.hooves, (-1.0, -0.4, -0.03), (1.4, 0.4, 0.85), 0.011)
    hoof = S.add('hoof', v, f, M['horn'])
    S.decimate(hoof, 1200)
    parts = [body, hoof]
    # horns: rings that get closer to each other towards the tip
    for s in (-1, 1):
        way = [
            (-0.02, 0.058, 0.06),
            (-0.08, 0.08, 0.22),
            (-0.2, 0.12, 0.36),
            (-0.38, 0.17, 0.45),
            (-0.59, 0.22, 0.44),
            (-0.78, 0.26, 0.34),
            (-0.9, 0.28, 0.18),
        ]
        p = S.smooth_path([G.head_pt(a, s * b, c) for a, b, c in way], 110)
        u = np.linspace(0, 1, 110)
        ring = np.abs(np.sin(u**0.8 * 30 * math.pi * 0.5)) ** 0.6
        parts.append(
            S.tube(
                'horn',
                p,
                (0.088 * (1 - u) ** 0.75 + 0.008) * (1 + 0.2 * (ring - 0.5) * (1 - u**4)),
                12,
                M['horn'],
                section=lambda a: 1 + 0.12 * math.cos(2 * a),
            )
        )
        e = S.sphere('eye', G.EYE_R * G.HEAD_S, M['eye'], 20, 12)
        c = G.EYE * np.array([1, s, 1])
        e.location = G.head_pt(*c)
        parts.append(e)
        out = Vector(G.HEAD_R @ np.array([0.38, s * 0.92, 0.02])).normalized()
        ball = G.EYE_R * G.HEAD_S
        look = Matrix.Translation(e.location) @ out.to_track_quat('Y', 'Z').to_matrix().to_4x4()
        q = S.sphere('pupil', 1, M['pupil'], 16, 8)
        q.matrix_world = look @ Matrix.Translation((0, ball * 0.85, 0)) @ Matrix.Diagonal((0.037, 0.017, 0.027, 1))
        # Lids: a thick one above and a thin one below.
        for start, end, width in ((-0.25, math.pi + 0.25, 0.015), (math.pi + 0.2, S.TAU - 0.2, 0.009)):
            way = [(ball * math.cos(t), ball * 0.5, ball * 0.92 * math.sin(t)) for t in np.linspace(start, end, 16)]
            lid = S.tube(
                'lid', way, width * np.sin(np.linspace(0.25, math.pi - 0.25, 16)) ** 0.5, 8, M['gold'], up=(0, 1, 0)
            )
            lid.matrix_world = look
            parts.append(lid)
        parts.append(q)
    return parts


def jewellery(M):
    parts = []
    # saddle cloth, hanging down on both sides
    c = lambda u, w: (-0.42 + 0.62 * u + 0.06 * math.sin((w - 0.5) * math.pi) ** 2 * (1 if u > 0.5 else -1), 0, 1.12)
    a = lambda w: (w - 0.5) * math.radians(196)
    o, p, n = wrap('cloth', c, lambda u, w: (0, math.sin(a(w)), math.cos(a(w))), 34, 48, M['cloth'], 0.022, (1, 1.0))
    parts.append(o)
    p = p.reshape(34, 48, 3)
    n = n.reshape(34, 48, 3)
    bead = S.sphere('bead', 1, M['gold'], 6, 4)
    drop = S.sphere('drop', 1, M['gold'], 6, 4)
    for j in range(1, 47, 1):
        for i in (0, 33):
            parts.append(S.copy(bead, p[i, j] + n[i, j] * 0.018, scale=0.016))
    for w in (0, 47):
        for i in range(0, 34, 2):
            parts.append(S.copy(bead, p[i, w] + n[i, w] * 0.018, scale=0.018))
            parts.append(S.copy(drop, p[i, w] + n[i, w] * 0.02 + np.array([0, 0, -0.045]), scale=(0.013, 0.013, 0.032)))

    def stone(pt, nn, r, mat, tall=1.2):
        q = Vector(nn).to_track_quat('Z', 'Y').to_matrix()
        g = []
        s = S.sphere('stone', 1, M[mat], 14, 8)
        s.matrix_world = (
            Matrix.Translation(Vector(pt) + Vector(nn) * 0.02)
            @ q.to_4x4()
            @ Matrix.Diagonal((r, r * tall, r * 0.55, 1))
        )
        g.append(s)
        t = [
            (math.cos(k / 20 * S.TAU) * r * 1.12, math.sin(k / 20 * S.TAU) * r * 1.12 * tall / 1.05, 0.02)
            for k in range(21)
        ]
        z = S.tube('setting', t, r * 0.2, 6, M['gold'], closed_ends=False)
        z.matrix_world = Matrix.Translation(Vector(pt)) @ q.to_4x4()
        g.append(z)
        return g

    parts += stone(p[17, 12], n[17, 12], 0.062, 'ruby')
    parts += stone(p[17, 35], n[17, 35], 0.062, 'ruby')
    for i in (5, 28):
        for w in (5, 42):
            parts += stone(p[i, w], n[i, w], 0.028, 'emerald')
    # necklace, two rows, and the big emerald
    C = np.array([0.6, 0, 1.42])
    e1 = np.array([0.62, 0, -0.78])
    e1 /= np.linalg.norm(e1)
    e2 = np.array([0, -1.0, 0])
    ax = np.cross(e1, e2)

    def row(shift, num, offset=0):
        t = (np.arange(num) + offset) / num * S.TAU
        D = (np.cos(t)[:, None] * e1 + np.sin(t)[:, None] * e2).astype(np.float32)
        O = (C + ax * shift).astype(np.float32)
        q = G.march(O + D * 0.7, -D)
        return t, q, G.normal(q)

    up = 1 if ax[2] > 0 else -1
    for sh, num, r in ((up * 0.055, 56, 0.019), (-up * 0.045, 60, 0.017)):
        t, q, nn = row(sh, num)
        for i in range(num):
            parts.append(S.copy(bead, q[i] + nn[i] * 0.012, scale=r))
    t, q, nn = row(0, 18, 0.5)
    for i in range(18):
        parts += stone(q[i], nn[i], 0.031, ('ruby', 'gold', 'emerald')[i % 3], 1.0)
    D = (math.cos(0.62) * e1 + math.sin(0.62) * e2).astype(np.float32)[None]
    O = (C - ax * up * 0.13).astype(np.float32)
    q = G.march(O + D * 0.7, -D)
    nn = G.normal(q)
    parts += stone(q[0] + nn[0] * 0.02, nn[0], 0.088, 'emerald', 1.3)
    down = np.array([0, 0, -1.0]) - nn[0] * (-nn[0][2])
    down /= np.linalg.norm(down)
    parts += stone(q[0] + nn[0] * 0.03 + down * 0.175, nn[0], 0.034, 'ruby', 1.0)
    parts += stone(q[0] + nn[0] * 0.035 + down * 0.255, nn[0], 0.028, 'emerald', 1.5)
    for k in range(14):
        a = k / 14 * S.TAU
        side = np.cross(nn[0], down)
        parts.append(
            S.copy(bead, q[0] + nn[0] * 0.03 + (side * math.cos(a) * 0.125 + down * math.sin(a) * 0.155), scale=0.018)
        )
    for o in (bead, drop):
        bpy.data.objects.remove(o)
    return parts


def heap_z(x, y):
    r = ((x - 0.3) / 1.75) ** 2 + ((y + 0.02) / 0.85) ** 2
    return 0.0 - 0.30 * r**1.4


def heap(M, rng):
    parts = []
    coin = S.coin('coin', M['coin'], 12, flat=True)
    ing = S.ingot('ingot', M['gold'])

    def lay(x, y):
        e = 0.02
        n = Vector(
            (-(heap_z(x + e, y) - heap_z(x - e, y)) / (2 * e), -(heap_z(x, y + e) - heap_z(x, y - e)) / (2 * e), 1)
        ).normalized()
        return n

    def put(o, x, y, z, s, tilt=0.35, mat=None, yaw=None):
        n = (lay(x, y) + Vector(rng.normal(0, tilt, 3)) * 0.6).normalized()
        q = n.to_track_quat('Z', 'Y') @ Quaternion((0, 0, 1), rng.uniform(0, S.TAU) if yaw is None else yaw)
        parts.append(S.copy(o, (x, y, z), q.to_matrix(), s, mat))

    # coins, evenly spread
    pts = []
    while len(pts) < 235:
        a = rng.uniform(0, S.TAU)
        r = math.sqrt(rng.uniform(0, 1.12))
        x, y = 0.3 + 1.75 * r * math.cos(a), -0.02 + 0.85 * r * math.sin(a)
        if y > 0.42:
            continue
        if min([math.hypot(x - p[0], y - p[1]) for p in pts] or [9]) > 0.098:
            pts.append((x, y))
    for x, y in pts:
        put(coin, x, y, heap_z(x, y) + rng.uniform(-0.03, 0.03), 0.098, 0.4)
    # columns of coins
    for x, y, k in (
        (-1.0, 0.2, 5),
        (-1.18, -0.1, 4),
        (-0.98, -0.33, 2),
        (0.18, 0.34, 8),
        (0.75, 0.36, 9),
        (0.95, 0.33, 6),
        (0.62, 0.3, 5),
        (1.98, 0.2, 3),
        (-0.55, 0.42, 6),
    ):
        for i in range(k):
            parts.append(
                S.copy(
                    coin,
                    (x + rng.normal(0, 0.008), y + rng.normal(0, 0.008), heap_z(x, y) + 0.03 + i * 0.031),
                    Euler((0, 0, rng.uniform(0, 6))).to_matrix(),
                    0.1,
                )
            )
    # coins that stand and face the viewer
    for x, y, z, s, a in (
        (0.33, -0.42, -0.0, 0.12, 0.3),
        (-0.62, -0.5, -0.02, 0.1, -0.4),
        (1.72, -0.35, 0.0, 0.1, 0.5),
        (-1.22, -0.36, -0.08, 0.1, 0.2),
        (0.98, -0.58, -0.1, 0.1, -0.2),
        (-0.2, -0.62, -0.1, 0.1, 0.1),
    ):
        parts.append(S.copy(coin, (x, y, z), Euler((math.radians(68), a, rng.uniform(-0.4, 0.4))).to_matrix(), s))
    for x, y, z, s, a, t in (
        (1.02, -0.62, -0.12, 0.40, 0.05, 0.0),
        (-0.02, -0.6, -0.12, 0.27, -0.12, 0.05),
        (-0.98, 0.05, 0.06, 0.19, 0.3, 0),
        (0.02, 0.22, 0.03, 0.2, -0.2, 0),
        (-0.62, 0.36, 0.05, 0.17, 0.2, 0.1),
        (1.78, -0.28, -0.02, 0.16, -0.5, 0.1),
        (-1.28, -0.2, -0.06, 0.13, 0.5, 0),
        (-0.36, -0.36, -0.03, 0.13, -0.4, 0.1),
        (0.55, -0.3, 0.01, 0.12, 0.3, 0),
        (0.72, 0.3, 0.27, 0.15, 0.1, 0),
    ):
        parts.append(S.copy(ing, (x, y, z), Euler((t, 0, a)).to_matrix(), s))
    kinds = {
        'd': ('diamond', 'round', 10),
        'r': ('ruby', 'step', 8),
        'e': ('emerald', 'step', 8),
        'E': ('emerald', 'round', 10),
    }
    gems = {k: S.gem(k, M[m], n, c) for k, (m, c, n) in kinds.items()}
    for k, x, y, z, s, rx, ry in (
        ('d', -0.62, -0.52, 0.03, 0.115, 60, -15),
        ('r', -0.28, -0.66, -0.06, 0.09, 45, 20),
        ('e', -1.02, -0.5, -0.06, 0.1, 40, -20),
        ('d', 0.32, -0.16, 0.06, 0.08, 50, 10),
        ('r', 1.62, -0.62, -0.08, 0.1, 40, -25),
        ('r', 0.68, -0.42, 0.03, 0.085, 50, 15),
        ('e', 0.2, -0.38, 0.03, 0.07, 45, -10),
        ('E', -1.3, -0.02, -0.03, 0.085, 30, 20),
        ('d', 1.42, -0.78, -0.16, 0.05, 50, 0),
        ('d', -0.02, -0.3, 0.05, 0.05, 60, 0),
    ):
        parts.append(
            S.copy(gems[k], (x, y, z), Euler((math.radians(rx), math.radians(ry), rng.uniform(0, 3))).to_matrix(), s)
        )
    # strings of pearls
    pearl = S.sphere('pearl', 1, M['pearl'], 6, 4)
    for way in (
        [(-1.12, -0.38, 0.03), (-0.95, -0.42, 0.07), (-0.86, -0.5, 0.03), (-0.88, -0.6, -0.03), (-0.78, -0.68, -0.09)],
        [(0.12, -0.32, 0.06), (0.22, -0.46, 0.03), (0.42, -0.52, 0.0), (0.52, -0.64, -0.06), (0.66, -0.7, -0.1)],
    ):
        for p in S.smooth_path(way, 17):
            parts.append(S.copy(pearl, p, scale=0.024))
    # the pot and what is in it
    px, py = 1.42, 0.02
    prof = [
        (0.0, -0.05),
        (0.24, -0.05),
        (0.27, 0.0),
        (0.25, 0.03),
        (0.32, 0.08),
        (0.40, 0.18),
        (0.43, 0.29),
        (0.41, 0.38),
        (0.385, 0.42),
    ]
    pot = S.lathe('pot', prof, 36, M['pot'], 2)
    pot.location = (px, py, 0)
    parts.append(pot)
    rim = S.lathe(
        'rim',
        [
            (0.385, 0.415),
            (0.43, 0.425),
            (0.455, 0.45),
            (0.455, 0.485),
            (0.43, 0.505),
            (0.395, 0.505),
            (0.38, 0.48),
            (0.36, 0.38),
        ],
        36,
        M['gold'],
    )
    rim.location = (px, py, 0)
    parts.append(rim)
    foot = S.lathe('foot', [(0.29, -0.06), (0.31, -0.04), (0.31, -0.01), (0.27, 0.02)], 32, M['gold'])
    foot.location = (px, py, 0)
    parts.append(foot)
    bead = S.sphere('b', 1, M['gold'], 6, 4)
    for k in range(44):
        a = k / 44 * S.TAU
        parts.append(S.copy(bead, (px + 0.458 * math.cos(a), py + 0.458 * math.sin(a), 0.467), scale=0.021))
    for a in (-90, -30, -150, 30, 150, 90):
        t = math.radians(a)
        n = Vector((math.cos(t), math.sin(t), -0.05)).normalized()
        q = n.to_track_quat('Z', 'Y').to_matrix().to_4x4()
        s = S.sphere('cab', 1, M['emerald'], 14, 8)
        s.matrix_world = (
            Matrix.Translation(Vector((px, py, 0.26)) + n * 0.425) @ q @ Matrix.Diagonal((0.062, 0.085, 0.04, 1))
        )
        parts.append(s)
        ring = S.tube(
            'ring',
            [(math.cos(k / 22 * S.TAU) * 0.074, math.sin(k / 22 * S.TAU) * 0.098, 0.0) for k in range(23)],
            0.015,
            6,
            M['gold'],
            closed_ends=False,
        )
        ring.matrix_world = Matrix.Translation(Vector((px, py, 0.26)) + n * 0.43) @ q
        parts.append(ring)
    fill = S.lathe('fill', [(0.40, 0.40), (0.3, 0.47), (0.15, 0.53), (0.001, 0.55)], 20, M['coin'])
    fill.location = (px, py, 0)
    parts.append(fill)
    for i in range(34):
        a = rng.uniform(0, S.TAU)
        r = 0.36 * math.sqrt(rng.uniform())
        parts.append(
            S.copy(
                coin,
                (px + r * math.cos(a), py + r * math.sin(a), 0.54 - 0.35 * r * r / 0.13 * 0.2 + rng.uniform(0, 0.03)),
                Euler(rng.normal(0, 0.35, 3)).to_matrix(),
                0.085,
            )
        )
    for k, x, y, z, s, rx, ry in (
        ('E', -0.02, -0.05, 0.68, 0.17, 38, 0),
        ('E', -0.22, -0.12, 0.57, 0.1, 45, -20),
        ('E', 0.13, -0.2, 0.58, 0.1, 55, 20),
        ('e', -0.08, -0.27, 0.56, 0.08, 50, 0),
        ('E', -0.16, 0.12, 0.64, 0.11, 30, -20),
        ('r', 0.02, -0.3, 0.53, 0.05, 50, 0),
    ):
        parts.append(
            S.copy(gems[k], (px + x, py + y, z), Euler((math.radians(rx), math.radians(ry), 0.3)).to_matrix(), s)
        )
    parts.append(S.copy(ing, (px + 0.24, py - 0.02, 0.56), Euler((0.1, 0.12, -0.15)).to_matrix(), 0.19))
    base = []
    n = 48
    v = [(0.3, 0, -0.03)] + [
        (0.3 + 1.72 * r * math.cos(a / n * S.TAU), -0.02 + 0.82 * r * math.sin(a / n * S.TAU), 0)
        for r in (0.25, 0.5, 0.75, 1)
        for a in range(n)
    ]
    v = [(x, y, heap_z(x, y) - 0.05) for x, y, _ in v]
    f = [(0, 1 + j, 1 + (j + 1) % n) for j in range(n)] + [
        (1 + i * n + j, 1 + (i + 1) * n + j, 1 + (i + 1) * n + (j + 1) % n, 1 + i * n + (j + 1) % n)
        for i in range(3)
        for j in range(n)
    ]
    parts.append(S.add('ground', v, f, M['horn']))
    for o in (coin, ing, pearl, bead, *gems.values()):
        bpy.data.objects.remove(o)
    return parts
