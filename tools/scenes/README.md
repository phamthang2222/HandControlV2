# Scenes of Hand Tracking and Reverse Effects

The app draws them with the shaders in `app/src/main/assets/scenes`. `common.glsl` explains what a scene
gets and returns.

- `node preview.js <photo.png> <out folder> 6 galaxy` draws scenes on a computer, with the same shaders. Needs Playwright.
- `python pictures.py <drawn> <templates>` turns those into the pictures of the lists.
- `noise.py` and `frost.py` make the textures `noise.png` and `frost.webp`.
- `../blender/scene_sprites.py` models and renders the coral, the fish and the crystals.

To add a scene, write `<id>.glsl`, then add the id to `Scene` and `TemplateRepositoryImpl`, a name to
`strings.xml` and two pictures to `assets/templates`.
