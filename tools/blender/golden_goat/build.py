"""Models every part of golden_goat.blend and bakes light and reflections into two pictures.

    python build.py [--fast] <work folder>
    python finish.py <work folder> ../golden_goat.blend
    python ../export.py

Needs the packages bpy, scikit-image, scipy and Pillow, and next to this file two fonts from Google Fonts, which are
under the Open Font License: Charm-Bold.ttf and CinzelDecorative-Black.ttf. Takes about seven minutes, or
less than one with --fast, which bakes small and grainy pictures.
"""

import json, math, sys, time
from pathlib import Path
import bpy, bmesh, numpy as np
from mathutils import Matrix, Vector
from mathutils.bvhtree import BVHTree
import shapes as S, look as K, goat_scene as A, tet_parts as T

FAST = '--fast' in sys.argv
WORK = Path(sys.argv[-1])
t0 = time.time()


def say(*a):
    print(f'[{time.time()-t0:6.1f}]', *a, flush=True)


bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.fps = T.FPS
scene.frame_start = 0
scene.frame_end = T.LAST
rng = np.random.default_rng(3)
groups = []  # objects that are lit together


class Part:
    def __init__(s, name, o, front, size):
        s.name, s.o, s.front, s.size = name, o, front, size


def part(name, objs, front=False, size=1.0):
    """front: always faces the viewer, so what cannot be seen from there goes. size: how large it is on the screen."""
    o = S.join(objs, name)
    return Part(name, o, front, size)


# ---- the goat, scaled so that everything fits around the red moon
M = A.materials()
a = A.goat(M, 0.014 if FAST else 0.010)
b = A.jewellery(M) + A.heap(M, rng)
fit = Matrix.Scale(0.545, 4) @ Matrix.Rotation(math.radians(-9), 4, 'Z') @ Matrix.Translation((-0.30, 0, -1.2))
T.turn(a + b, fit)
gold = [part('open_palm_goat', a, size=1.25), part('open_palm_hoard', b, True, 1.25)]
say('goat')
N = T.materials()
tet = []
tet.append([part('open_palm_disc', T.disc(N), True, 0.8)])
tet.append([part('one_finger', T.one_finger(N), True, 1.1)])
last = T.morph(N, 'two_fingers_last')
# Baked as a 7, which nowhere covers itself as the 6 does. finish.py bends it back.
last.data.vertices.foreach_set('co', T.morph_shapes()[-1].astype(np.float32).ravel())
last.data.update()
tet.append([part('two_fingers_year', T.year(N, 'y', False), True, 1.0), Part('two_fingers_last', last, False, 1.0)])
small = [
    ('two_fingers_lantern', lambda: T.lantern(N), 0.42),
    ('two_fingers_envelope', lambda: T.envelope(N), 0.42),
    ('two_fingers_pink', lambda: T.turn(T.blossom('b', N, 'pink'), T.FRONT), 0.2),
    ('two_fingers_yellow', lambda: T.turn(T.blossom('b', N, 'yellow'), T.FRONT), 0.2),
    ('two_fingers_coin', lambda: T.turn([S.coin('c', N['gold'], 20)], T.FRONT), 0.2),
    ('loose_ingot', lambda: T.moved([S.ingot('i', N['gold'])], 0, 0, -0.35), 0.35),
    ('fist_cracker', lambda: T.cracker(N), 0.4),
    ('fist_charms', lambda: T.charms(N, 'Charm-Bold.ttf'), 1.0),
    ('spin_one_finger', lambda: T.ring_of(N, ('pink', 'coin', 'yellow', 'coin')), 0.35),
    ('spin_two_fingers', lambda: T.ring_of(N, ('coin', 'yellow'), 6), 0.3),
]
for n, f, s in small:
    tet.append([part(n, f(), False, s)])
letters = []
for i, (l, c) in enumerate(T.greeting(N, 'CinzelDecorative-Black.ttf')):
    letters.append((Part(f'fist_letter_{i:02d}', S.join(l, f'fist_letter_{i:02d}'), True, 0.95), c))
tet.append([p for p, _ in letters])
say('parts')


# ---- throw away what the viewer never sees
def cull(group):
    for p in group:
        if not p.front:
            continue
        B = []
        for q in group:
            m = q.o.data
            W = q.o.matrix_world
            B.append(([W @ v.co for v in m.vertices], [tuple(f.vertices) for f in m.polygons]))
        vs = []
        fs = []
        for v, f in B:
            k = len(vs)
            vs += v
            fs += [tuple(i + k for i in x) for x in f]
        tree = BVHTree.FromPolygons(vs, fs)
        m = p.o.data
        W = p.o.matrix_world
        dirs = [
            Vector((math.sin(y) * math.cos(t), -math.cos(y) * math.cos(t), math.sin(t)))
            for y, t in ((0, 0), (0.38, 0), (-0.38, 0), (0, 0.35), (0, -0.35), (0.3, 0.25), (-0.3, 0.25))
        ]
        co = [W @ v.co for v in m.vertices]
        gone = []
        for f in m.polygons:
            c = W @ f.center
            n = f.normal
            seen = False
            pts = [c + n * 0.0008] + [c.lerp(co[i], 0.8) + n * 0.0008 for i in f.vertices]
            for d in dirs:
                if n.dot(d) <= 0.0:
                    continue
                if any(tree.ray_cast(q, d)[0] is None for q in pts):
                    seen = True
                    break
            if not seen:
                gone.append(f.index)
        bm = bmesh.new()
        bm.from_mesh(m)
        bm.faces.ensure_lookup_table()
        before = len(bm.faces)
        bmesh.ops.delete(bm, geom=[bm.faces[i] for i in gone], context='FACES')
        bm.to_mesh(m)
        bm.free()
        say('cull', p.name, before, '->', len(m.polygons))


for g in [gold] + tet:
    cull(g)


# ---- one picture for the hoard, one for everything else
def unwrap(parts, margin):
    """Lays all parts out in one picture. Each gets room for how large it appears on the screen."""
    vs = []
    fs = []
    for k, p in enumerate(parts):
        n = len(vs)
        W = p.o.matrix_world
        vs += [tuple((W @ v.co) * p.size + Vector((k * 4, 0, 0))) for v in p.o.data.vertices]
        fs += [tuple(i + n for i in f.vertices) for f in p.o.data.polygons]
    m = bpy.data.meshes.new('all')
    m.from_pydata(vs, [], fs)
    o = bpy.data.objects.new('all', m)
    scene.collection.objects.link(o)
    m.uv_layers.new(name='bake')
    bpy.ops.object.select_all(action='DESELECT')
    o.select_set(True)
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.uv.smart_project(
        angle_limit=math.radians(62),
        island_margin=margin,
        margin_method='FRACTION',
        area_weight=0.3,
        correct_aspect=False,
        scale_to_bounds=False,
    )
    bpy.ops.object.mode_set(mode='OBJECT')
    uv = np.empty(len(m.loops) * 2, np.float32)
    m.uv_layers['bake'].data.foreach_get('uv', uv)
    k = 0
    for p in parts:
        d = p.o.data
        n = len(d.loops) * 2
        l = d.uv_layers.new(name='bake')
        l.data.foreach_set('uv', uv[k : k + n])
        d.uv_layers.active = l
        k += n
    bpy.data.objects.remove(o)
    say('unwrapped', len(fs))


unwrap(gold, 0.0012)
flat = [p for g in tet for p in g]
unwrap(flat, 0.0012)

K.studio()
K.area((-2, -4, 4), 2.2, 150)
K.area((3, -3, 2), 1.2, 45, (1, 0.9, 0.7))
front = K.area((0, -6, 2.5), 3, 150)
K.camera((0, -9, 0.5), (0, 0, 0), fov=20)
scene.render.engine = 'CYCLES'
FULL_SAMPLES = 6 if FAST else 28
scene.cycles.max_bounces = 4
scene.cycles.use_denoising = False
scene.render.use_persistent_data = True
scene.render.bake.use_clear = False
scene.render.bake.margin = 6
scene.render.bake.margin_type = 'EXTEND'
every = [p for g in [gold] + tet for p in g]


def bake(name, groups, size):
    """Light as the viewer sees it. Where a face looks away, light as seen from right above it."""
    pictures = []
    for view, samples in (('ACTIVE_CAMERA', FULL_SAMPLES), ('ABOVE_SURFACE', FULL_SAMPLES // 2)):
        img = bpy.data.images.new(f'{name}_{view}', size, size, float_buffer=True, is_data=True)
        for g in groups:
            for p in every:
                p.o.hide_render = p not in g
            front.hide_render = g is gold
            for p in g:
                turns = p.size < 0.5
                if turns and view == 'ACTIVE_CAMERA':
                    continue
                for m in p.o.data.materials:
                    N = m.node_tree.nodes
                    t = N.get('target') or N.new('ShaderNodeTexImage')
                    t.name = 'target'
                    t.image = img
                    N.active = t
                bpy.ops.object.select_all(action='DESELECT')
                p.o.select_set(True)
                bpy.context.view_layer.objects.active = p.o
                p.o.data.uv_layers.active = p.o.data.uv_layers['bake']
                scene.render.bake.view_from = view
                scene.cycles.samples = FULL_SAMPLES if turns else samples
                bpy.ops.object.bake(type='COMBINED', uv_layer='bake')
            say('baked', view, g[0].name)
        a = np.empty(size * size * 4, np.float32)
        img.pixels.foreach_get(a)
        pictures.append(a.reshape(size, size, 4)[::-1, :, :3])
    seen, above = pictures
    share = np.clip(seen.max(-1, keepdims=True) / 0.02, 0, 1)
    return seen * share + above * (1 - share)


np.save(WORK / 'goat.npy', bake('gold_light', [gold], 1024 if FAST else 2048).astype(np.float16))
np.save(WORK / 'tet.npy', bake('tet_light', tet, 1024 if FAST else 2048).astype(np.float16))
bpy.ops.wm.save_as_mainfile(filepath=str(WORK / 'baked.blend'))
json.dump({p.name: list(c) for p, c in letters}, open(WORK / 'letters.json', 'w'))
say('done')
