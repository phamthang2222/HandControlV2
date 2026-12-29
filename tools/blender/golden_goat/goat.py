"""The body of the goat as a distance field: soft shapes that melt into each other, turned into a mesh."""

import numpy as np
from skimage.measure import marching_cubes

V = lambda *a: np.array(a, dtype=np.float32)


def smin(a, b, k):
    h = np.maximum(k - np.abs(a - b), 0) / k
    return np.minimum(a, b) - h * h * k * 0.25


def smax(a, b, k):
    return -smin(-a, -b, k)


def cone(P, a, b, r1, r2):
    a = V(*a)
    b = V(*b)
    ba = b - a
    l2 = ba @ ba
    pa = P - a
    t = np.clip((pa @ ba) / l2, 0, 1)
    return np.linalg.norm(pa - t[..., None] * ba, axis=-1) - (r1 + (r2 - r1) * t)


def ell(P, c, r, R=None):
    q = P - V(*c)
    if R is not None:
        q = q @ R
    r = V(*r)
    k0 = np.linalg.norm(q / r, axis=-1)
    k1 = np.linalg.norm(q / (r * r), axis=-1)
    return k0 * (k0 - 1) / np.maximum(k1, 1e-6)


def rot(axis, deg):
    a = np.radians(deg)
    c, s = np.cos(a), np.sin(a)
    return {
        'x': np.array([[1, 0, 0], [0, c, -s], [0, s, c]]),
        'y': np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]]),
        'z': np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]),
    }[axis].astype(np.float32)


def chain(P, pts, k=0.04):
    d = None
    for (a, ra), (b, rb) in zip(pts, pts[1:]):
        c = cone(P, a, b, ra, rb)
        d = c if d is None else smin(d, c, k)
    return d


# head frame: columns = forward, left, up
HEAD_O = V(0.86, -0.03, 2.02)
HEAD_S = 1.28
EYE = V(0.118, 0.086, 0.03)
EYE_R = 0.047
HEAD_R = (rot('z', -30) @ rot('y', 24)).astype(np.float32)


def head_pt(f, l, u):
    return HEAD_O + HEAD_S * (HEAD_R @ V(f, l, u))


def body(P):
    d = ell(P, (0.22, 0, 1.09), (0.56, 0.31, 0.37))
    d = smin(d, ell(P, (-0.15, 0, 1.03), (0.5, 0.27, 0.29)), 0.15)
    d = smin(d, ell(P, (-0.54, 0, 1.1), (0.3, 0.25, 0.3)), 0.15)
    d = smin(d, ell(P, (0.58, 0, 1.12), (0.25, 0.22, 0.34)), 0.12)
    n = chain(P, [((0.5, 0, 1.25), 0.3), ((0.68, 0, 1.6), 0.215), ((0.79, -0.01, 1.95), 0.165)], 0.1)
    d = smin(d, n, 0.14)
    # windpipe side muscle
    for s in (-1, 1):
        d = smin(d, cone(P, (0.62, s * 0.14, 1.2), (0.82, s * 0.085, 1.85), 0.08, 0.055), 0.05)
        # shoulder blade, haunch
        d = smin(d, ell(P, (0.44, s * 0.2, 1.08), (0.17, 0.11, 0.3), rot('y', 18)), 0.05)
        d = smin(d, ell(P, (-0.5, s * 0.17, 1.02), (0.23, 0.12, 0.3), rot('y', -22)), 0.06)
    # withers, spine
    d = smin(d, cone(P, (0.35, 0, 1.42), (-0.55, 0, 1.33), 0.05, 0.05), 0.12)
    leg = lambda pts: chain(P, pts, 0.09)
    legs = [
        [
            ((0.44, -0.19, 1.02), 0.15),
            ((0.38, -0.2, 0.78), 0.105),
            ((0.45, -0.19, 0.47), 0.062),
            ((0.44, -0.19, 0.17), 0.043),
            ((0.47, -0.19, 0.09), 0.05),
        ],
        [
            ((0.55, 0.18, 1.02), 0.15),
            ((0.7, 0.18, 0.84), 0.1),
            ((0.98, 0.13, 0.98), 0.064),
            ((1.12, 0.1, 0.76), 0.045),
            ((1.17, 0.1, 0.685), 0.048),
        ],
        [
            ((-0.52, -0.18, 1.0), 0.19),
            ((-0.44, -0.21, 0.78), 0.135),
            ((-0.74, -0.19, 0.52), 0.064),
            ((-0.8, -0.19, 0.18), 0.045),
            ((-0.77, -0.19, 0.09), 0.052),
        ],
        [
            ((-0.48, 0.18, 1.0), 0.19),
            ((-0.3, 0.21, 0.76), 0.13),
            ((-0.48, 0.19, 0.49), 0.064),
            ((-0.42, 0.19, 0.17), 0.045),
            ((-0.38, 0.19, 0.09), 0.052),
        ],
    ]
    for l in legs:
        L = leg(l)
        kn = V(*l[2][0])
        L = smin(L, ell(P, kn, (0.066, 0.058, 0.095)), 0.07)
        fe = V(*l[3][0])
        L = smin(L, ell(P, fe, (0.052, 0.05, 0.055)), 0.05)
        d = smin(d, L, 0.09)
    # the tail
    t = chain(
        P,
        [
            ((-0.78, 0, 1.3), 0.075),
            ((-0.95, 0, 1.4), 0.07),
            ((-1.0, -0.01, 1.53), 0.055),
            ((-0.93, -0.02, 1.65), 0.015),
        ],
        0.05,
    )
    for o in (0.04, -0.04):
        t = smin(
            t,
            chain(P, [((-0.85, o, 1.36), 0.04), ((-1.03, o * 1.4, 1.44), 0.04), ((-1.08, o * 1.6, 1.56), 0.012)], 0.03),
            0.015,
        )
    d = smin(d, t, 0.05)
    # ---- head
    Q = (P - HEAD_O) @ HEAD_R / HEAD_S
    h = ell(Q, (0, 0, 0), (0.16, 0.12, 0.13))
    h = smin(h, cone(Q, (0.04, 0, 0.015), (0.34, 0, -0.045), 0.105, 0.066), 0.06)
    h = smin(h, ell(Q, (0.37, 0, -0.07), (0.085, 0.07, 0.066)), 0.04)
    h = smin(h, cone(Q, (0.0, 0, -0.09), (0.32, 0, -0.135), 0.085, 0.04), 0.05)
    A = np.stack([Q[..., 0], np.abs(Q[..., 1]), Q[..., 2]], -1)
    h = smin(h, cone(A, (0.05, 0.08, 0.092), (0.17, 0.066, 0.07), 0.024, 0.016), 0.03)  # brow
    h = smin(h, cone(A, (0.1, 0.075, -0.02), (0.26, 0.045, -0.03), 0.032, 0.02), 0.04)  # cheek bone
    h = smin(h, ell(A, (0.02, 0.085, -0.07), (0.09, 0.04, 0.075)), 0.04)  # jaw muscle
    h = smax(h, -ell(A, (0.118, 0.122, 0.028), (0.055, 0.034, 0.04)), 0.02)  # socket
    h = smax(h, -ell(A, (0.435, 0.037, -0.052), (0.02, 0.012, 0.011)), 0.012)  # nostril
    h = smin(h, cone(A, (0.43, 0.045, -0.037), (0.41, 0.056, -0.055), 0.008, 0.006), 0.012)
    m = chain(
        A,
        [
            ((0.47, 0.0, -0.098), 0.006),
            ((0.42, 0.055, -0.1), 0.006),
            ((0.33, 0.07, -0.09), 0.005),
            ((0.27, 0.075, -0.082), 0.002),
        ],
        0.01,
    )
    h = smax(h, -m, 0.01)
    # ears
    er = chain(
        A,
        [
            ((-0.05, 0.09, 0.04), 0.035),
            ((-0.08, 0.19, 0.05), 0.062),
            ((-0.13, 0.31, 0.03), 0.045),
            ((-0.17, 0.4, 0.0), 0.008),
        ],
        0.05,
    )
    flat = np.abs((A - V(-0.06, 0.1, 0.05)) @ V(0.55, 0.1, 0.83)) - 0.02
    er = smax(er, flat, 0.025)
    er = smax(er, -ell(A, (-0.03, 0.23, 0.095), (0.05, 0.13, 0.05)), 0.02)
    h = smin(h, er, 0.02)
    h = h * HEAD_S
    d = smin(d, h, 0.07)
    # hair tuft on the forehead and beard: strands
    b = None
    chin = head_pt(0.27, 0, -0.17)
    fw = HEAD_R @ V(1, 0, 0)
    fw[2] = 0
    fw /= np.linalg.norm(fw)
    lf = V(-fw[1], fw[0], 0)
    for i in range(13):
        a = i * 2.399
        r = np.sqrt((i + 0.3) / 13)
        s = r * np.cos(a)
        f = r * np.sin(a)
        L = (0.46 - 0.2 * r) * (1 + 0.08 * np.sin(i * 5))
        pts = []
        for j in range(8):
            u = j / 7
            q = (
                chin
                + fw * (0.055 * f * (1 - 0.6 * u) - 0.03 * u - 0.10 * u * u + 0.035 * np.sin(4.5 * u + 0.4 * f))
                + lf * (0.045 * s * (1 + 0.5 * u - 1.3 * u * u) + 0.012 * np.sin(5 * u + i))
                + V(0, 0, 0.05 - (L + 0.05) * u)
            )
            pts.append((q, 0.034 * (1 - u**1.4) * (1 - 0.3 * r) + 0.004))
        c = chain(P, pts, 0.02)
        b = c if b is None else smin(b, c, 0.01)
    d = smin(d, b, 0.03)
    tf = None
    for i in range(9):
        s = (i - 4) / 4
        c = HEAD_S * chain(
            Q,
            [
                ((-0.02, 0.05 * s, 0.115), 0.02),
                ((0.06, 0.05 * s, 0.135 - 0.02 * abs(s)), 0.018),
                ((0.09 + 0.01 * np.cos(i), 0.04 * s, 0.12), 0.012),
                ((0.135 + 0.02 * np.sin(i * 2), 0.03 * s, 0.1), 0.003),
            ],
            0.02,
        )
        tf = c if tf is None else smin(tf, c, 0.01)
    d = smin(d, tf, 0.02)
    return d


HOOVES = [((0.49, -0.19), 0.0, 0), ((1.2, 0.1), 0.6, 0), ((-0.75, -0.19), 0.0, 0), ((-0.36, 0.19), 0.0, 0)]


def hooves(P):
    d = None
    for (x, y), z, _ in HOOVES:
        a = cone(P, (x - 0.02, y, z + 0.1), (x + 0.02, y, z + 0.0), 0.052, 0.08)
        a = smax(a, -(P[..., 2] - z), 0.012)
        a = smax(a, P[..., 2] - z - 0.095, 0.012)
        slit = np.maximum(np.abs(P[..., 1] - y) - 0.006, -(P[..., 0] - x - 0.0))
        a = smax(a, -slit, 0.01)
        d = a if d is None else np.minimum(d, a)
    return d


def mesh(f, lo, hi, h):
    xs = np.arange(lo[0], hi[0], h, dtype=np.float32)
    out = []
    ys = np.arange(lo[1], hi[1], h, dtype=np.float32)
    zs = np.arange(lo[2], hi[2], h, dtype=np.float32)
    for i in range(0, len(xs), 24):
        P = np.stack(np.meshgrid(xs[i : i + 24], ys, zs, indexing='ij'), -1)
        out.append(f(P))
    D = np.concatenate(out)
    v, fc, n, _ = marching_cubes(D, 0, spacing=(h,) * 3)
    return v + np.array(lo), fc[:, ::-1]


def march(o, dr, f=body, n=60, t0=0):
    """Ray march arrays of origins/dirs onto the body."""
    o = np.asarray(o, np.float32)
    dr = np.asarray(dr, np.float32)
    t = np.full(len(o), t0, np.float32)
    for _ in range(n):
        t += f(o + dr * t[:, None]) * 0.9
    return o + dr * t[:, None]


def normal(p, f=body, e=0.004):
    p = np.asarray(p, np.float32)
    g = np.stack(
        [f(p + e * np.eye(3, dtype=np.float32)[i]) - f(p - e * np.eye(3, dtype=np.float32)[i]) for i in range(3)], -1
    )
    return g / np.linalg.norm(g, axis=-1, keepdims=True)
