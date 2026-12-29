"""Meshes that the golden goat file is put together from. Everything is made of numpy arrays."""

import math
import bpy, numpy as np
from mathutils import Matrix, Vector

TAU = 2 * math.pi


def faces_inwards(v, f):
    c = v.mean(0)
    total = 0.0
    by = {}
    for x in f:
        by.setdefault(len(x), []).append(x)
    for n, x in by.items():
        p = v[np.asarray(x, dtype=int)] - c
        area = np.cross(p, np.roll(p, -1, 1)).sum(1)
        total += (p.mean(1) * area).sum()
    return total < 0


def add(name, v, f, mats=None, uv=None, smooth=True, matidx=None, link=True, outward=True):
    """outward: turns the faces over if they look inwards. What cannot be seen from outside bakes black."""
    v = np.asarray(v, dtype=float)
    if outward and faces_inwards(v, f):
        f = [tuple(x)[::-1] for x in f]
    m = bpy.data.meshes.new(name)
    m.from_pydata(np.asarray(v, dtype=float).tolist(), [], [list(map(int, x)) for x in f])
    m.update()
    m.polygons.foreach_set('use_smooth', [smooth] * len(m.polygons))
    for x in (mats if isinstance(mats, (list, tuple)) else [mats] if mats else []):
        m.materials.append(x)
    if matidx is not None:
        m.polygons.foreach_set('material_index', [int(i) for i in matidx])
    l = m.uv_layers.new(name='relief')
    if uv is not None:
        idx = np.empty(len(m.loops), dtype=np.int32)
        m.loops.foreach_get('vertex_index', idx)
        l.data.foreach_set('uv', np.asarray(uv, dtype=np.float32)[idx].ravel())
    o = bpy.data.objects.new(name, m)
    if link:
        bpy.context.scene.collection.objects.link(o)
    return o


def copy(o, loc=(0, 0, 0), rot=None, scale=1.0, mat=None):
    n = o.copy()
    n.data = o.data.copy() if mat else o.data
    if mat:
        n.data.materials.clear()
        n.data.materials.append(mat)
    s = Matrix.Diagonal((*((scale,) * 3 if np.isscalar(scale) else scale), 1))
    r = rot.to_4x4() if rot is not None else Matrix.Identity(4)
    n.matrix_world = Matrix.Translation(loc) @ r @ s
    if not n.users_collection:
        bpy.context.scene.collection.objects.link(n)
    return n


def grid_faces(nu, nv, cu=False, cv=False):
    f = []
    for i in range(nu if cu else nu - 1):
        for j in range(nv if cv else nv - 1):
            a = i * nv + j
            b = ((i + 1) % nu) * nv + j
            c = ((i + 1) % nu) * nv + (j + 1) % nv
            d = i * nv + (j + 1) % nv
            f.append((a, b, c, d))
    return f


def lathe(name, profile, n, mat, uv_repeat=1, smooth=True, squash=(1, 1)):
    """profile: (radius, z) from the bottom outside to the top. The seam is doubled for the relief."""
    p = np.array(profile, float)
    L = np.r_[0, np.cumsum(np.linalg.norm(np.diff(p, axis=0), axis=1))]
    L /= L[-1]
    v = []
    uv = []
    for i in range(n + 1):
        a = i / n * TAU
        for (r, z), l in zip(p, L):
            v.append((r * math.cos(a) * squash[0], r * math.sin(a) * squash[1], z))
            uv.append((i / n * uv_repeat, l))
    return add(name, v, grid_faces(n + 1, len(p)), mat, uv, smooth)


def frames(pts, up0=None):
    """Parallel transport along a path."""
    P = np.asarray(pts, float)
    T = np.gradient(P, axis=0)
    T /= np.linalg.norm(T, axis=1, keepdims=True)
    n = np.array(up0 if up0 is not None else (0, 0, 1.0))
    n = n - T[0] * (n @ T[0])
    n /= np.linalg.norm(n)
    N = [n]
    for i in range(1, len(P)):
        n = n - T[i] * (n @ T[i])
        n /= np.linalg.norm(n)
        N.append(n)
    N = np.array(N)
    return T, N, np.cross(T, N)


def smooth_path(pts, n):
    from scipy.interpolate import CubicSpline

    P = np.asarray(pts, float)
    t = np.r_[0, np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=1))]
    return CubicSpline(t, P)(np.linspace(0, t[-1], n))


def tube(name, path, radius, m, mat, up=None, section=None, closed_ends=True):
    """radius: a number for each point. section(angle) -> factor."""
    P = np.asarray(path, float)
    T, N, B = frames(P, up)
    R = np.broadcast_to(radius, (len(P),))
    v = []
    uv = []
    for i, p in enumerate(P):
        for j in range(m + 1):
            a = j / m * TAU
            k = section(a) if section else 1
            v.append(p + (N[i] * math.cos(a) + B[i] * math.sin(a)) * R[i] * k)
            uv.append((i / len(P), j / m))
    f = grid_faces(len(P), m + 1)
    if closed_ends:
        for end, row in ((P[0], 0), (P[-1], len(P) - 1)):
            v.append(end)
            uv.append((0, 0))
            c = len(v) - 1
            for j in range(m):
                a, b = row * (m + 1) + j, row * (m + 1) + j + 1
                f.append((c, b, a) if row else (c, a, b))
    return add(name, v, f, mat, uv)


def sphere(name, r, mat, seg=16, rings=9):
    return lathe(
        name,
        [(max(r * math.sin(math.pi * i / rings), 1e-4), -r * math.cos(math.pi * i / rings)) for i in range(rings + 1)],
        seg,
        mat,
    )


def coin(name, mat, seg=18, r=1.0, t=0.16, hole=0.24, flat=False):
    """An old coin with a square hole and a raised rim, flat on the ground. flat: without detail below."""
    top = [
        ('q', hole, t * 0.62),
        ('q', hole * 1.4, t * 0.62),
        ('q', hole * 1.5, t * 0.34),
        ('c', 0.8, t * 0.34),
        ('c', 0.87, t),
        ('c', 1.0, t * 0.85),
    ]
    low = [('c', 1.0, -t)] if flat else [(k, s, -z) for k, s, z in top[::-1]]
    rings = ([('q', hole, -t)] if flat else []) + top + low
    v = []
    for k, s, z in rings:
        for i in range(seg):
            a = (i + 0.5) / seg * TAU
            c, d = math.cos(a), math.sin(a)
            q = 1 / max(abs(c), abs(d)) if k == 'q' else 1
            v.append((c * q * s * r, d * q * s * r, z * r))
    n = len(rings)
    return add(
        name,
        v,
        [
            (((i + 1) % n) * seg + j, ((i + 1) % n) * seg + (j + 1) % seg, i * seg + (j + 1) % seg, i * seg + j)[::-1]
            for i in range(n)
            for j in range(seg)
        ],
        mat,
        smooth=True,
    )


def ingot(name, mat, seg=28):
    """A gold ingot in the shape of a boat, 2 wide."""
    rings = [
        (0.0, 0.0, 0, 0),
        (0.42, 0.30, 0, 0),
        (0.62, 0.42, 0.1, 0.03),
        (0.82, 0.55, 0.24, 0.2),
        (0.97, 0.62, 0.36, 0.42),
        (1.0, 0.64, 0.4, 0.46),
        (0.95, 0.6, 0.41, 0.44),
        (0.8, 0.55, 0.33, 0.26),
        (0.6, 0.5, 0.27, 0.06),
        (0.5, 0.43, 0.33, 0.0),
        (0.42, 0.36, 0.48, 0),
        (0.28, 0.24, 0.58, 0),
        (0.12, 0.1, 0.62, 0),
        (0, 0, 0.63, 0),
    ]
    v = []
    uv = []
    for k, (a, b, z, l) in enumerate(rings):
        for i in range(seg):
            t = i / seg * TAU
            v.append((a * math.cos(t), b * math.sin(t), z + l * abs(math.cos(t)) ** 2.6))
            uv.append((i / seg * 4, k / 13))
    return add(
        name,
        v,
        [
            (i * seg + j, i * seg + (j + 1) % seg, (i + 1) * seg + (j + 1) % seg, (i + 1) * seg + j)
            for i in range(len(rings) - 1)
            for j in range(seg)
        ],
        mat,
        uv,
    )


def gem(name, mat, n=8, cut='round'):
    """A cut stone, table up, radius 1."""
    if cut == 'step':
        q = lambda a, s: (s * 1.25 * np.clip(1.25 * math.cos(a), -1, 1), s * 0.85 * np.clip(1.25 * math.sin(a), -1, 1))
    else:
        q = lambda a, s: (s * math.cos(a), s * math.sin(a))
    layers = [(0.55, 0.38, 0), (0.84, 0.24, 0.5), (1.0, 0.06, 0), (1.0, 0, 0), (0.55, -0.45, 0.5), (0.02, -0.85, 0)]
    if cut == 'step':
        layers = [(0.6, 0.34, 0), (0.8, 0.24, 0), (1.0, 0.06, 0), (1.0, 0, 0), (0.6, -0.4, 0), (0.05, -0.6, 0)]
    v = [(*q((j + o) / n * TAU, s), z) for s, z, o in layers for j in range(n)]
    f = [tuple(range(n))]
    for i in range(len(layers) - 1):
        o = layers[i + 1][2] - layers[i][2]
        for j in range(n):
            a, b, c, d = i * n + j, i * n + (j + 1) % n, (i + 1) * n + j, (i + 1) * n + (j + 1) % n
            if o > 0:
                f += [(a, c, b), (b, c, d)]
            elif o < 0:
                f += [(a, c, d), (a, d, b)]
            else:
                f += [(a, c, d, b)]
    return add(name, v, f, mat, smooth=False)


def join(objs, name):
    bpy.ops.object.select_all(action='DESELECT')
    for o in objs:
        if o.data.users > 1:
            o.data = o.data.copy()
        o.select_set(True)
    bpy.context.view_layer.objects.active = objs[0]
    bpy.ops.object.join()
    o = bpy.context.view_layer.objects.active
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    o.name = name
    o.data.name = name
    return o


def decimate(o, tris):
    m = o.modifiers.new('d', 'DECIMATE')
    o.data.calc_loop_triangles()
    m.ratio = min(1, tris / len(o.data.loop_triangles))
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.modifier_apply(modifier='d')
