"""Exports the .blend file of every effect in this folder to server/effects/effect_control/<name>/v1/model.glb.

The app loads them from the server, so upload them afterwards: see server/README.md.

Usage, with Blender 5.3 or newer:
    blender --background --python tools/blender/export.py
or, with the `bpy` package installed:
    python tools/blender/export.py

What the app expects of a file:
- Shapes face Blender's front view (-Y) and fit in a radius of 1 unit around the origin.
- The app draws light on black, so a material shows its emission only.
- Animations loop over the frame range of the scene.
- A file holds one shape for each gesture, which the app finds by the start of the object names:
  "one_finger", "two_fingers", "open_palm" and "fist". They all sit around the origin, so hide the
  others while you work on one. Some gestures have parts that the app moves on their own, such as
  "two_fingers_star" and "two_fingers_moon" in stars.blend.
- Names that start otherwise belong to no gesture: "loose_..." are small shapes that a fist gathers and that
  then float on the screen. "spin_one_finger" and "spin_two_fingers" are rings that turn around a fingertip,
  which points up at the origin. "finger" stands in for the finger itself: black is invisible in the app,
  but it hides the part of a ring that is behind it.
- The app draws an object once for each of its materials. The newer files paint all their shapes with one
  material, "paint", which reads its colors from a small palette image. That keeps them light on phones.
- golden_goat.blend is built by the scripts in the folder of the same name. Its light and reflections are baked into
  two pictures, so its shapes should face the viewer.
- A shape that the app bends lies stretched out along Z. Its bones have no parent and
  are named after it, such as "fist_dragon_bone_00" at the tail.
"""
from pathlib import Path

import bpy

SOURCES = Path(__file__).resolve().parent
MODELS = SOURCES.parents[1] / "server/effects/effect_control"


def reads_an_image():
    trees = [material.node_tree for material in bpy.data.materials if material.node_tree]
    return any(node.type == "TEX_IMAGE" for tree in trees for node in tree.nodes)


def export(source):
    bpy.ops.wm.open_mainfile(filepath=str(source))
    if not any(item.name.startswith("one_finger") for item in bpy.data.objects):
        return  # A file of scene_sprites.py, which the app does not load as a model.
    bpy.ops.export_scene.gltf(
        filepath=str(MODELS / source.stem / "v1/model.glb"),
        export_format="GLB",
        export_animations=True,
        export_animation_mode="SCENE",
        export_force_sampling=True,
        export_frame_step=10,
        # The app bends the dragons itself, so their bones need no keys.
        export_optimize_animation_keep_anim_armature=False,
        export_yup=True,
        # Only a palette needs these. In the other files they would be dead weight.
        export_texcoords=reads_an_image(),
        # Baked light needs none, and they would be a fifth of the file.
        export_normals=not bpy.context.scene.get("light_is_painted", False),
    )


if __name__ == "__main__":
    for file in sorted(SOURCES.glob("*.blend")):
        export(file)
