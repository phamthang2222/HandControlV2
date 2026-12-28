"""Makes the pictures of the lists out of what preview.js drew.

    SCALE=2 node preview.js <photo.png> <drawn> 6
    python pictures.py <drawn> <templates>

In server/effects, <name>.webp is thumbnail.webp and <name>_preview.webp is preview.webp.
"""
import sys
from pathlib import Path
from PIL import Image

drawn, templates = Path(sys.argv[1]), Path(sys.argv[2])
templates.mkdir(parents=True, exist_ok=True)


def crop(image, width, height, middle=0.5):
    scale = max(width / image.width, height / image.height)
    image = image.resize((round(image.width * scale), round(image.height * scale)), Image.LANCZOS)
    left, top = (image.width - width) // 2, round((image.height - height) * middle)
    return image.crop((left, top, left + width, top + height))


for art in sorted(drawn.glob('*_art.png')):
    name = art.stem[:-len('_art')]
    scene = Image.open(art).convert('RGB')
    # Hand Tracking shows the scene itself, Reverse Effects what is around the frame.
    is_window = scene.width > scene.height
    picture = scene if is_window else Image.open(drawn / f'{name}.png').convert('RGB')
    crop(picture, 468, 360, 0.5 if is_window else 0.1).save(templates / f'{name}.webp', quality=82)
    crop(picture, 720, 720, 0.5 if is_window else 0.01).save(templates / f'{name}_preview.webp', quality=82)
