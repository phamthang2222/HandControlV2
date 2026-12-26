"""Models and renders the pictures that the scenes "ocean" and "crystal_cave" are put together from.

    python scene_sprites.py <ocean | crystal_cave> <blend file to write> <webp file to write>

Four models stand in a two by two grid and are rendered once with a clear background, so the app
draws them as flat pictures instead of 3D models. Needs the bpy package.
"""
import math
import random
import sys

import bpy
from mathutils import Matrix, Vector

CELL = 4.0


def material(name, color, tip=None, emission=0.0, roughness=0.5, glass=0.0):
    """A material that goes from color at the bottom of the object to tip at its top."""
    result = bpy.data.materials.new(name)
    result.use_nodes = True
    nodes, links = result.node_tree.nodes, result.node_tree.links
    shader = nodes['Principled BSDF']
    shader.inputs['Roughness'].default_value = roughness
    shader.inputs['Transmission Weight'].default_value = glass
    shader.inputs['IOR'].default_value = 1.45
    shader.inputs['Subsurface Weight'].default_value = 0.0 if glass else 0.25
    where = nodes.new('ShaderNodeTexCoord')
    split = nodes.new('ShaderNodeSeparateXYZ')
    ramp = nodes.new('ShaderNodeValToRGB')
    ramp.color_ramp.elements[0].color = (*color, 1)
    ramp.color_ramp.elements[1].color = (*(tip or color), 1)
    links.new(where.outputs['Generated'], split.inputs[0])
    links.new(split.outputs['Z'], ramp.inputs[0])
    links.new(ramp.outputs[0], shader.inputs['Base Color'])
    links.new(ramp.outputs[0], shader.inputs['Emission Color'])
    shader.inputs['Emission Strength'].default_value = emission
    return result


def tubes(name, paths, look, bumps=0.0):
    """One mesh out of many tubes. A path is a list of (point, radius)."""
    curve = bpy.data.curves.new(name, 'CURVE')
    curve.dimensions = '3D'
    curve.bevel_depth = 1
    curve.bevel_resolution = 4
    curve.use_fill_caps = True
    for path in paths:
        spline = curve.splines.new('POLY')
        spline.points.add(len(path) - 1)
        for point, (at, radius) in zip(spline.points, path):
            point.co = (*at, 1)
            point.radius = radius
    thing = bpy.data.objects.new(name, curve)
    bpy.context.collection.objects.link(thing)
    bpy.context.view_layer.objects.active = thing
    thing.select_set(True)
    bpy.ops.object.convert(target='MESH')
    thing = bpy.context.object
    remesh = thing.modifiers.new('Join', 'REMESH')
    remesh.mode = 'VOXEL'
    remesh.voxel_size = 0.022
    smooth = thing.modifiers.new('Smooth', 'SMOOTH')
    smooth.iterations = 4
    if bumps:
        texture = bpy.data.textures.new(name, 'VORONOI')
        texture.noise_scale = 0.09
        push = thing.modifiers.new('Bumps', 'DISPLACE')
        push.texture = texture
        push.strength = bumps
    thing.data.materials.clear()
    thing.data.materials.append(look)
    thing.select_set(False)
    return thing


def branching(rng, at, direction, length, radius, depth, spread, flat):
    """Paths of a coral that forks again and again."""
    points = [(at, radius)]
    for step in range(5):
        wander = Vector((rng.gauss(0, 0.16), rng.gauss(0, 0.16) * flat, rng.gauss(0.05, 0.08)))
        direction = (direction + wander).normalized()
        at = at + direction * length / 5
        points.append((at, radius * (1 - 0.055 * (step + 1))))
    paths = [points]
    if depth:
        for side in (-1, 1) if rng.random() < 0.82 else (-1, 0, 1):
            turned = Matrix.Rotation(side * spread * rng.uniform(0.7, 1.25), 3, 'Y') @ direction
            turned = Matrix.Rotation(rng.uniform(-1, 1) * 0.9 * flat, 3, 'Z') @ turned
            paths += branching(rng, at, turned, length * rng.uniform(0.72, 0.9), radius * 0.76, depth - 1, spread, flat)
    return paths


def move(thing, column, row):
    thing.location += Vector((column * CELL, 0, row * CELL))


def ocean():
    rng = random.Random(5)
    # Cells are counted from the bottom left. The shader looks for the fish at 0, 0.
    paths = []
    for start in (-0.5, -0.15, 0.25, 0.6):
        paths += branching(rng, Vector((start * 0.6, rng.uniform(-0.2, 0.2), -1.75)),
                           Vector((start * 0.45, 0, 1)).normalized(), 0.86, 0.135, 4, 0.36, 1.0)
    move(tubes('Staghorn', paths, material('Staghorn', (0.75, 0.10, 0.22), (1.0, 0.62, 0.50), 0.12), 0.03), 0, 1)

    paths = []
    for index in range(15):
        across = rng.uniform(-1.05, 1.05)
        tall = (1.0 - 0.45 * abs(across)) * rng.uniform(1.5, 3.1)
        base = Vector((across * 0.62, rng.uniform(-0.45, 0.45), -1.8))
        lean = Vector((across * 0.42, 0, 1)).normalized()
        wide = rng.uniform(0.13, 0.20)
        paths.append([(base + lean * tall * s, wide * w) for s, w in
                      ((0, 0.75), (0.3, 0.85), (0.6, 1.0), (0.85, 1.15), (0.96, 1.22), (1.0, 1.05))])
    move(tubes('Sponge', paths, material('Sponge', (0.32, 0.10, 0.62), (0.98, 0.52, 0.92), 0.14), 0.045), 1, 1)

    paths = []
    for angle in range(-4, 5):
        paths += branching(rng, Vector((0, 0, -1.8)), Vector((math.sin(angle * 0.15), 0, math.cos(angle * 0.15))),
                           0.86, 0.066, 4, 0.21, 0.12)
    move(tubes('Fan', paths, material('Fan', (0.85, 0.28, 0.05), (1.0, 0.82, 0.25), 0.16)), 1, 0)

    fish()


def fish():
    """Faces to the right."""
    rings, around = 28, 24
    body = bpy.data.meshes.new('Fish')
    vertices, faces = [], []
    for ring in range(rings + 1):
        t = ring / rings
        x = 1.35 - 2.25 * t
        tall = 0.74 * math.sin(math.pi * min(1, t * 1.02 + 0.015) ** 0.68) ** 0.85 + 0.095 * t
        for step in range(around):
            a = step / around * math.tau
            vertices.append((x, 0.36 * tall * math.sin(a), tall * math.cos(a) * (1.0 if math.cos(a) > 0 else 0.92)))
    for ring in range(rings):
        for step in range(around):
            one, two = ring * around + step, ring * around + (step + 1) % around
            faces.append((one, two, two + around, one + around))
    body.from_pydata(vertices, [], faces)
    thing = bpy.data.objects.new('Fish', body)
    bpy.context.collection.objects.link(thing)
    body.shade_smooth()

    look = bpy.data.materials.new('Fish')
    look.use_nodes = True
    nodes, links = look.node_tree.nodes, look.node_tree.links
    where = nodes.new('ShaderNodeTexCoord')
    split = nodes.new('ShaderNodeSeparateXYZ')
    ramp = nodes.new('ShaderNodeValToRGB')
    ramp.color_ramp.interpolation = 'LINEAR'
    orange, white, dark = (1.0, 0.36, 0.03, 1), (1.0, 0.96, 0.88, 1), (0.03, 0.02, 0.06, 1)
    stops = [(0.0, orange), (0.13, orange), (0.15, dark), (0.17, white), (0.25, white), (0.27, dark), (0.29, orange),
             (0.45, orange), (0.47, dark), (0.49, white), (0.60, white), (0.62, dark), (0.64, orange), (1.0, orange)]
    elements = ramp.color_ramp.elements
    elements[0].position, elements[0].color = stops[0]
    elements[1].position, elements[1].color = stops[-1]
    for position, color in stops[1:-1]:
        elements.new(position).color = color
    shader = nodes['Principled BSDF']
    links.new(where.outputs['Generated'], split.inputs[0])
    links.new(split.outputs['X'], ramp.inputs[0])
    links.new(ramp.outputs[0], shader.inputs['Base Color'])
    links.new(ramp.outputs[0], shader.inputs['Emission Color'])
    shader.inputs['Emission Strength'].default_value = 0.22
    shader.inputs['Roughness'].default_value = 0.3
    body.materials.append(look)

    fin = material('Fin', (1.0, 0.30, 0.02), (1.0, 0.62, 0.15), 0.3)
    outlines = {
        'Tail': [(-0.82, 0.10), (-1.15, 0.38), (-1.62, 0.62), (-1.72, 0.35), (-1.60, 0.0), (-1.72, -0.35), (-1.62, -0.62), (-1.15, -0.38), (-0.82, -0.10)],
        'Back': [(0.72, 0.60), (0.45, 0.98), (0.0, 1.05), (-0.45, 0.82), (-0.72, 0.50), (-0.6, 0.30), (0.4, 0.45)],
        'Belly': [(0.05, -0.55), (-0.18, -0.98), (-0.52, -0.86), (-0.66, -0.45), (-0.5, -0.25)],
        'Side': [(0.42, -0.02), (0.10, -0.42), (-0.12, -0.36), (-0.08, -0.08), (0.18, 0.10)]
    }
    for name, outline in outlines.items():
        curve = bpy.data.curves.new(name, 'CURVE')
        curve.dimensions = '2D'
        curve.fill_mode = 'BOTH'
        curve.extrude = 0.02
        curve.bevel_depth = 0.015
        spline = curve.splines.new('BEZIER')
        spline.bezier_points.add(len(outline) - 1)
        for point, at in zip(spline.bezier_points, outline):
            point.co = (*at, 0)
            point.handle_left_type = point.handle_right_type = 'AUTO'
        spline.use_cyclic_u = True
        part = bpy.data.objects.new(name, curve)
        part.rotation_euler = (math.pi / 2, 0, 0)
        part.location.y = -0.34 if name == 'Side' else 0
        part.data.materials.append(fin)
        bpy.context.collection.objects.link(part)

    for size, y, color, shine in ((0.125, -0.21, (1, 0.98, 0.9), 0.3), (0.085, -0.285, (0.01, 0.01, 0.02), 0), (0.028, -0.375, (1, 1, 1), 1.5)):
        bpy.ops.mesh.primitive_uv_sphere_add(radius=size, location=(0.90 + (0.02 if size < 0.05 else 0), y, 0.15 + (0.03 if size < 0.05 else 0)))
        bpy.context.object.data.shade_smooth()
        bpy.context.object.data.materials.append(material('Eye', color, emission=shine, roughness=0.15))


def crystal(name, base, direction, length, width, look):
    """A six-sided prism with a pointed end."""
    turn = direction.to_track_quat('Z', 'Y').to_matrix() @ Matrix.Rotation(random.uniform(0, 6), 3, 'Z')
    vertices, faces = [], []
    for height, wide in ((0, 0.72), (0.72, 1.0)):
        for step in range(6):
            a = step / 6 * math.tau
            reach = width * wide * (1.0 + 0.16 * math.cos(2 * a))
            lift = 0.035 * math.cos(3 * a + length) if height else 0
            vertices.append(base + turn @ Vector((reach * math.cos(a), reach * math.sin(a), (height + lift) * length)))
    vertices.append(base + turn @ Vector((width * 0.12, width * 0.08, length)))
    for step in range(6):
        after = (step + 1) % 6
        faces.append((step, after, 6 + after, 6 + step))
        faces.append((6 + step, 6 + after, 12))
    faces.append(tuple(reversed(range(6))))
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(vertices, [], faces)
    thing = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(thing)
    edges = thing.modifiers.new('Edges', 'BEVEL')
    edges.width = width * 0.045
    edges.segments = 2
    mesh.materials.append(look)
    return thing


def crystal_cave():
    random.seed(11)
    violet = lambda n: material(n, (0.16, 0.03, 0.62), (0.86, 0.50, 1.0), 0.34, 0.07, 0.62)
    blue = lambda n: material(n, (0.02, 0.10, 0.62), (0.40, 0.88, 1.0), 0.34, 0.07, 0.62)
    pink = lambda n: material(n, (0.45, 0.03, 0.42), (1.0, 0.58, 0.80), 0.34, 0.07, 0.62)
    kinds = [(0, 0, violet, blue, 9, 0.55), (1, 0, blue, violet, 13, 0.85), (0, 1, violet, pink, 11, 0.70), (1, 1, blue, pink, 7, 0.38)]
    for column, row, main, other, count, spread in kinds:
        for index in range(count):
            part = (index + 0.5) / count * 2 - 1
            lean = part * spread + random.uniform(-0.09, 0.09)
            length = (3.35 - 1.75 * abs(part) ** 0.8) * random.uniform(0.72, 1.0)
            if index == count // 2:
                length, lean = 3.45, lean * 0.4
            look = (main if random.random() < 0.7 else other)(f'Crystal {column}{row}{index}')
            thing = crystal('Crystal', Vector((part * 0.62, random.uniform(-0.45, 0.45), -1.95)),
                            Vector((math.sin(lean), random.uniform(-0.28, 0.12), math.cos(lean))).normalized(),
                            length, random.uniform(0.17, 0.30) * (1.25 - 0.4 * abs(part)), look)
            move(thing, column, row)


def light(name, location, power, color, size):
    lamp = bpy.data.lights.new(name, 'AREA')
    lamp.energy, lamp.color, lamp.size = power, color, size
    thing = bpy.data.objects.new(name, lamp)
    thing.location = location
    thing.rotation_euler = (Vector((CELL / 2, 0, CELL / 2)) - Vector(location)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.collection.objects.link(thing)


def main():
    kind, blend, picture = sys.argv[1:4]
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    {'ocean': ocean, 'crystal_cave': crystal_cave}[kind]()
    light('Key', (CELL / 2 - 4, -9, CELL * 2.6), 1500, (1.0, 0.97, 0.92), 5)
    light('Rim', (CELL * 2.2, 6, CELL * 1.6), 1700, (0.45, 0.85, 1.0), 4)
    light('Fill', (-CELL, -5, -2), 420, (0.65, 0.5, 1.0), 6)
    scene.world = bpy.data.worlds.new('World')
    scene.world.use_nodes = True
    scene.world.node_tree.nodes['Background'].inputs[0].default_value = (0.10, 0.22, 0.38, 1)

    camera = bpy.data.cameras.new('Camera')
    camera.type = 'ORTHO'
    camera.ortho_scale = CELL * 2
    thing = bpy.data.objects.new('Camera', camera)
    thing.location = (CELL / 2, -20, CELL / 2)
    thing.rotation_euler = (math.pi / 2, 0, 0)
    bpy.context.collection.objects.link(thing)
    scene.camera = thing

    scene.render.engine = 'CYCLES'
    scene.cycles.samples = 48
    scene.cycles.use_denoising = True
    scene.render.film_transparent = True
    scene.cycles.film_transparent_glass = False
    scene.render.resolution_x = scene.render.resolution_y = 1024
    scene.view_settings.view_transform = 'Standard'
    scene.render.image_settings.file_format = 'WEBP'
    scene.render.image_settings.color_mode = 'RGBA'
    scene.render.image_settings.quality = 88
    scene.render.filepath = picture
    bpy.ops.wm.save_as_mainfile(filepath=blend, compress=True)
    bpy.ops.render.render(write_still=True)


main()
