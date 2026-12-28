"""Materials, light and relief pictures for baking."""

import math, bpy, numpy as np
from PIL import Image, ImageDraw, ImageFilter
from mathutils import Vector


def metal(name, col, rough=0.24, relief=None, strength=0.6, dark=None, distance=0.012, metallic=1.0):
    """dark: colour of the low parts of the relief."""
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    N = m.node_tree.nodes
    L = m.node_tree.links
    b = N['Principled BSDF']
    b.inputs['Base Color'].default_value = (*col, 1)
    b.inputs['Roughness'].default_value = rough
    b.inputs['Metallic'].default_value = metallic
    if relief:
        t = N.new('ShaderNodeTexImage')
        t.image = relief
        u = N.new('ShaderNodeUVMap')
        u.uv_map = 'relief'
        L.new(u.outputs[0], t.inputs[0])
        p = N.new('ShaderNodeBump')
        p.inputs['Strength'].default_value = strength
        p.inputs['Distance'].default_value = distance
        L.new(t.outputs[0], p.inputs['Height'])
        L.new(p.outputs[0], b.inputs['Normal'])
        if dark:
            r = N.new('ShaderNodeValToRGB')
            L.new(t.outputs[0], r.inputs[0])
            e = r.color_ramp.elements
            e[0].position = 0.12
            e[0].color = (*dark, 1)
            e[1].position = 0.42
            e[1].color = (*col, 1)
            L.new(r.outputs[0], b.inputs['Base Color'])
    return m


def picture(name, a):
    """A grey numpy picture (0 to 1), seen the right way up, as a Blender image."""
    h, w = a.shape
    i = bpy.data.images.new(name, w, h, float_buffer=True, is_data=True)
    q = np.ones((h, w, 4), np.float32)
    q[..., :3] = a[::-1, :, None]
    i.pixels.foreach_set(q.ravel())
    return i


def scroll(d, x, y, r, turn, way, w, fill=255):
    pts = []
    for i in range(70):
        u = i / 69
        a = turn + way * u * 4.4 * math.pi * 0.8
        q = r * (1 - u) ** 0.8 * 0.96 + r * 0.04
        pts.append((x + q * math.cos(a), y + q * math.sin(a)))
    d.line(pts, fill=fill, width=w, joint='curve')
    q = w * 0.95
    ex, ey = pts[-1]
    d.ellipse((ex - q, ey - q, ex + q, ey + q), fill=fill)


def filigree(w=1024, h=512, cols=4, rows=2, border=True):
    """Scrolls between borders of beads. Tiles sideways."""
    i = Image.new('L', (w, h), 0)
    d = ImageDraw.Draw(i)
    b = h * 0.12 if border else 0
    ch = (h - 2 * b) / rows
    cw = w / cols
    lw = max(3, int(ch * 0.075))
    for r in range(rows):
        for c in range(-1, cols + 1):
            x = (c + 0.5) * cw
            y = b + (r + 0.5) * ch
            s = 1 if (c + r) % 2 else -1
            R = min(ch * 0.42, cw * 0.25)
            scroll(d, x - cw * 0.25, y, R, s * math.pi / 2, s, lw)
            scroll(d, x + cw * 0.25, y, R, -s * math.pi / 2, s, lw)
            d.line([(x - cw * 0.25, y + s * R), (x + cw * 0.25, y - s * R)], fill=255, width=lw)
            for dx in (0, cw * 0.5):
                for a in range(6):
                    t = a * math.pi / 3 + 0.5
                    px, py = x + dx + ch * 0.09 * math.cos(t), y + s * ch * 0.36 * (
                        1 if dx == 0 else -1
                    ) + ch * 0.09 * math.sin(t)
                    q = ch * 0.055
                    d.ellipse((px - q, py - q, px + q, py + q), fill=230)
    if border:
        for y0 in (0, h - b):
            d.rectangle((0, y0, w, y0 + b), fill=90)
            for y1 in (y0 + b * 0.1, y0 + b * 0.9):
                d.line((0, y1, w, y1), fill=255, width=int(b * 0.14))
            n = int(w / (b * 0.72))
            for k in range(n):
                x = (k + 0.5) * w / n
                q = b * 0.27
                d.ellipse((x - q, y0 + b * 0.5 - q, x + q, y0 + b * 0.5 + q), fill=255)
    a = np.asarray(i.filter(ImageFilter.GaussianBlur(h / 330)), np.float32) / 255
    return a


def studio(strength=1.0):
    """What gold mirrors: warm light from below, a dark horizon and bright bands above."""
    w = bpy.data.worlds.new('studio')
    bpy.context.scene.world = w
    w.use_nodes = True
    N = w.node_tree.nodes
    L = w.node_tree.links
    tc = N.new('ShaderNodeTexCoord')
    sp = N.new('ShaderNodeSeparateXYZ')
    L.new(tc.outputs['Generated'], sp.inputs[0])
    mr = N.new('ShaderNodeMapRange')
    mr.inputs['From Min'].default_value = -1
    L.new(sp.outputs['Z'], mr.inputs[0])
    r = N.new('ShaderNodeValToRGB')
    L.new(mr.outputs[0], r.inputs[0])
    e = r.color_ramp.elements
    e[0].position = 0
    e[0].color = (0.4, 0.13, 0.03, 1)
    e[1].position = 1
    e[1].color = (1.7, 1.5, 1.2, 1)
    for p, c in (
        (0.26, (0.9, 0.42, 0.13, 1)),
        (0.4, (0.09, 0.025, 0.006, 1)),
        (0.52, (0.1, 0.035, 0.01, 1)),
        (0.58, (1.15, 0.85, 0.5, 1)),
        (0.65, (0.17, 0.07, 0.025, 1)),
        (0.8, (0.33, 0.18, 0.08, 1)),
        (0.9, (1.6, 1.35, 1.0, 1)),
    ):
        x = e.new(p)
        x.color = c
    L.new(r.outputs[0], N['Background'].inputs[0])
    N['Background'].inputs[1].default_value = strength


def area(loc, size, energy, col=(1, 1, 1), target=(0, 0, 0)):
    l = bpy.data.lights.new('light', 'AREA')
    l.energy = energy
    l.color = col
    l.size = size
    o = bpy.data.objects.new('light', l)
    o.location = loc
    o.rotation_euler = (Vector(target) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.scene.collection.objects.link(o)
    return o


def camera(loc, target, scale=None, fov=None):
    c = bpy.data.cameras.new('camera')
    o = bpy.data.objects.new('camera', c)
    o.location = loc
    if scale:
        c.type = 'ORTHO'
        c.ortho_scale = scale
    else:
        c.angle = math.radians(fov)
    o.rotation_euler = (Vector(target) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.scene.collection.objects.link(o)
    bpy.context.scene.camera = o
    return o


def render(path, w, h, spp=12):
    s = bpy.context.scene
    s.render.engine = 'CYCLES'
    s.cycles.samples = spp
    s.cycles.use_denoising = True
    s.cycles.max_bounces = 4
    s.render.film_transparent = True
    s.view_settings.view_transform = 'Standard'
    s.render.resolution_x = w
    s.render.resolution_y = h
    s.render.filepath = path
    s.render.image_settings.file_format = 'PNG'
    bpy.ops.render.render(write_still=True)
