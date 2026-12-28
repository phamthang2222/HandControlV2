"""Grows ice ferns over a window and writes the picture that the scene "frost" reads.

Red is how thick the ice is, which gives its shape. Green is how early it froze, from the edges of
the window inwards, so the scene can let it grow. Blue is fine frost between the ferns.
"""
import math
import random
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

WIDTH, HEIGHT = 512, 1024
SCALE = 2
random.seed(21)
ice = Image.new('L', (WIDTH * SCALE, HEIGHT * SCALE), 0)
draw = ImageDraw.Draw(ice)


def fern(x, y, angle, length, width, depth, bend):
    """A curved stem with side branches at sixty degrees, as ice crystals grow them."""
    steps = max(4, int(length / (9 + 4 * depth)))
    for step in range(steps):
        part = step / steps
        nx = x + math.cos(angle) * length / steps
        ny = y + math.sin(angle) * length / steps
        wide = max(1, width * (1 - part * 0.8))
        shade = int(255 * (0.55 + 0.45 * (1 - part)) * (0.62 + 0.38 * depth / 3))
        draw.line((x, y, nx, ny), fill=shade, width=max(1, round(wide)))
        x, y = nx, ny
        angle += bend / steps + random.gauss(0, 0.012)
        if depth and step > 1:
            reach = length * (0.40 - 0.33 * part) * random.uniform(0.75, 1.15)
            if reach > 5:
                for side in (-1, 1):
                    fern(x, y, angle + side * math.radians(random.uniform(48, 62)), reach, wide * 0.5, depth - 1, -side * 0.25)


def seeds():
    w, h = WIDTH * SCALE, HEIGHT * SCALE
    for _ in range(6):
        yield random.uniform(0, w), h, -math.pi / 2
        yield random.uniform(0, w), 0, math.pi / 2
    for _ in range(9):
        yield 0, random.uniform(0, h), 0
        yield w, random.uniform(0, h), math.pi
    for _ in range(16):
        yield random.uniform(0.15, 0.85) * w, random.uniform(0.1, 0.9) * h, random.uniform(0, math.tau)


for x, y, angle in seeds():
    fern(x, y, angle + random.gauss(0, 0.45), random.uniform(300, 620), 5, 3, random.gauss(0, 0.6))
ice = ice.resize((WIDTH, HEIGHT), Image.LANCZOS)
sharp = np.asarray(ice, float) / 255
soft = np.asarray(ice.filter(ImageFilter.GaussianBlur(5)), float) / 255
y, x = np.mgrid[0:HEIGHT, 0:WIDTH]
edge = np.minimum(np.minimum(x, WIDTH - 1 - x) / (WIDTH / 2), np.minimum(y, HEIGHT - 1 - y) / (WIDTH / 2) * 0.8).clip(0, 1)
rng = np.random.default_rng(4)
wander = Image.fromarray((rng.random((24, 12)) * 255).astype(np.uint8)).resize((WIDTH, HEIGHT), Image.BICUBIC)
early = (1 - edge * 0.8 - np.asarray(wander, float) / 255 * 0.2).clip(0, 1)
grain = Image.fromarray((rng.random((HEIGHT // 2, WIDTH // 2)) * 255).astype(np.uint8)).resize((WIDTH, HEIGHT), Image.BICUBIC)
fine = np.asarray(grain, float) / 255
image = np.stack([(sharp * 0.95 + soft * 0.22).clip(0, 1), early, fine], -1)
Image.fromarray((image * 255).round().astype(np.uint8)).save(sys.argv[1], quality=90)
