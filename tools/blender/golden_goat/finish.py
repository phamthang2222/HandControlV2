"""Puts the baked pictures on the parts and animates them. Run build.py first, which explains how."""

import json, math, sys
from pathlib import Path
import bpy, numpy as np
from scipy.ndimage import median_filter
from mathutils import Matrix
from PIL import Image
import goat as G, shapes as S, tet_parts as T

WORK, OUT = Path(sys.argv[-2]), Path(sys.argv[-1])
bpy.ops.wm.open_mainfile(filepath=str(WORK / 'baked.blend'))
scene = bpy.context.scene


def tidy(a):
    """Takes out single bright grains that a bake leaves behind, then goes from light to picture values."""
    m = np.stack([median_filter(a[..., c], 3) for c in range(3)], -1)
    lum = a.max(-1)
    far = np.abs(lum - m.max(-1)) > 0.10 + 0.35 * m.max(-1)
    a = np.where(far[..., None], m, a)
    a = np.maximum(a, 0)
    k = 0.62
    a = a * k  # room for highlights: the material gives it back
    a = np.where(a > 0.75, 0.75 + 0.25 * (1 - np.exp(-(a - 0.75) / 0.25)), a)
    return np.clip(np.where(a <= 0.0031308, a * 12.92, 1.055 * np.maximum(a, 1e-9) ** (1 / 2.4) - 0.055), 0, 1)


def paint(name, file, strength):
    a = (tidy(np.load(file).astype(np.float32)) * 255 + 0.5).astype(np.uint8)
    path = str(WORK / f'{name}.jpg')
    Image.fromarray(a).save(path, quality=80, subsampling=0 if a.shape[0] < 1500 else 2)
    i = bpy.data.images.load(path)
    i.name = name
    i.pack()
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    N = m.node_tree.nodes
    b = N['Principled BSDF']
    b.inputs['Base Color'].default_value = (0, 0, 0, 1)
    b.inputs['Metallic'].default_value = 0
    if 'Specular IOR Level' in b.inputs:
        b.inputs['Specular IOR Level'].default_value = 0.5
    t = N.new('ShaderNodeTexImage')
    t.image = i
    m.node_tree.links.new(t.outputs[0], b.inputs['Emission Color'])
    b.inputs['Emission Strength'].default_value = strength
    return m


paint_gold = paint('paint_goat', WORK / 'goat.npy', 1.05)
paint_tet = paint('paint_tet', WORK / 'tet.npy', 1.0)
letters = json.load(open(WORK / 'letters.json'))
for o in list(bpy.data.objects):
    if o.type != 'MESH':
        bpy.data.objects.remove(o)
        continue
    d = o.data
    d.materials.clear()
    d.materials.append(paint_gold if o.name in ('open_palm_goat', 'open_palm_hoard') else paint_tet)
    d.polygons.foreach_set('material_index', [0] * len(d.polygons))
    if d.uv_layers.get('relief'):
        d.uv_layers.remove(d.uv_layers['relief'])
    o.hide_render = False
    if o.name in letters:
        d.transform(Matrix.Translation([-x for x in letters[o.name]]))
        o.location = letters[o.name]


def points(o):
    a = np.empty(len(o.data.vertices) * 3, np.float32)
    o.data.vertices.foreach_get('co', a)
    return a.reshape(-1, 3)


def shape(o, name, p):
    k = o.shape_key_add(name=name, from_mix=False)
    k.data.foreach_set('co', p.astype(np.float32).ravel())
    return k


def straight(action_owner):
    a = action_owner.animation_data.action
    for l in a.layers:
        for s in l.strips:
            for bag in s.channelbags:
                for c in bag.fcurves:
                    for q in c.keyframe_points:
                        q.interpolation = 'LINEAR'


# ---- the goat nods and wags its tail
o = bpy.data.objects['open_palm_goat']
p = points(o)
o.shape_key_add(name='Basis')
fit = np.array(
    Matrix.Scale(0.545, 4) @ Matrix.Rotation(math.radians(-9), 4, 'Z') @ Matrix.Translation((-0.30, 0, -1.2))
)
inv = np.linalg.inv(fit)
q = p @ inv[:3, :3].T + inv[:3, 3]


def bent(q, w, pivot, R):
    d = q - pivot
    return q + ((d @ R.T) - d) * w[:, None]


ease = lambda x: (lambda t: t * t * (3 - 2 * t))(np.clip(x, 0, 1))
back = lambda q: q @ fit[:3, :3].T + fit[:3, 3]
w = ease(((q[:, 2] - 1.62) + (q[:, 0] - 0.75) * 0.35) / 0.42) * (q[:, 0] > -0.2)
w = np.where(q[:, 2] > 2.1, 1, w)
nod = shape(o, 'nod', back(bent(q, w, np.array([0.74, 0, 1.72]), G.rot('y', 7))))
look = shape(o, 'look', back(bent(q, w, np.array([0.78, 0, 1.7]), G.rot('z', -9))))
wt = ease((-0.80 - q[:, 0]) / 0.16) * (q[:, 2] > 1.2)
wag = shape(o, 'wag', back(bent(q, wt, np.array([-0.80, 0, 1.33]), G.rot('x', 16))))
for f in range(0, T.LAST + 1, T.STEP):
    u = f / T.LAST * 2 * math.pi
    for k, v in ((nod, 0.5 + 0.5 * math.sin(2 * u)), (look, 0.5 + 0.5 * math.sin(u + 0.8)), (wag, math.sin(5 * u))):
        k.slider_min = -1
        k.value = v
        k.keyframe_insert('value', frame=f)
straight(o.data.shape_keys)
# ---- the 6 becomes a 7
o = bpy.data.objects['two_fingers_last']
bends = T.morph_shapes()
o.data.vertices.foreach_set('co', bends[0].astype(np.float32).ravel())
o.data.update()
o.shape_key_add(name='Basis')
keys = [shape(o, f'bend_{i}', s) for i, s in enumerate(bends) if i]
for i, k in enumerate(keys, 1):
    for j, f in enumerate(T.KEY_FRAMES):
        k.value = 1.0 if i == j else 0.0
        k.keyframe_insert('value', frame=f)
straight(o.data.shape_keys)
# ---- the letters pop up one after the other
for i, n in enumerate(sorted(letters)):
    o = bpy.data.objects[n]
    s = i * T.STEP
    for f, v in ((0, 0.0), (s, 0.0), (s + 20, 1.3), (s + 30, 0.93), (s + 40, 1.0), (T.LAST, 1.0)):
        o.scale = (v,) * 3
        o.keyframe_insert('scale', frame=f)
    straight(o)
# ---- copies that float after the release, and the finger that hides what is behind it
for a, b in (('two_fingers_lantern', 'loose_lantern'), ('two_fingers_envelope', 'loose_envelope')):
    c = bpy.data.objects[a].copy()
    c.name = b
    scene.collection.objects.link(c)
black = bpy.data.materials.new('shade')
black.use_nodes = True
black.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value = (0, 0, 0, 1)
S.lathe('finger', [(0.001, -0.9), (0.105, -0.9), (0.12, -0.45), (0.115, -0.13), (0.08, -0.03), (0.001, 0)], 14, black)
for d in list(bpy.data.materials):
    if d not in (paint_gold, paint_tet, black):
        bpy.data.materials.remove(d)
bpy.data.orphans_purge(do_recursive=True)
scene['light_is_painted'] = True  # tells export.py that nothing needs normals
bpy.ops.file.pack_all()
bpy.ops.wm.save_as_mainfile(filepath=str(OUT.resolve()), compress=True)
