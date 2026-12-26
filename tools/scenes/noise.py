"""Writes assets/scenes/noise.png, the tileable noise that the scene shaders read.

Red and green: two independent clouds of six octaves. Blue: distance to the nearest of many points.
Reading them is much cheaper for a phone than computing noise for every pixel.
"""
import sys
import numpy as np
from PIL import Image

SIZE = 256


def smooth_noise(rng, cells):
    grid = rng.random((cells, cells))
    at = np.arange(SIZE) * cells / SIZE
    low = at.astype(int)
    part = at - low
    part = part ** 3 * (part * (part * 6 - 15) + 10)
    high = (low + 1) % cells
    rows = grid[low] * (1 - part)[:, None] + grid[high] * part[:, None]
    return rows[:, low] * (1 - part) + rows[:, high] * part


def clouds(rng):
    total = sum(smooth_noise(rng, 4 * 2 ** octave) / 2 ** octave for octave in range(6))
    return (total - total.min()) / (total.max() - total.min())


def cells(rng, count=8):
    points = (np.stack(np.meshgrid(range(count), range(count)), -1) + rng.random((count, count, 2))) / count
    y, x = np.mgrid[0:SIZE, 0:SIZE] / SIZE
    nearest = np.full((SIZE, SIZE), 9.0)
    for px, py in points.reshape(-1, 2):
        dx = np.abs(x - px)
        dy = np.abs(y - py)
        nearest = np.minimum(nearest, np.hypot(np.minimum(dx, 1 - dx), np.minimum(dy, 1 - dy)))
    return nearest / nearest.max()


rng = np.random.default_rng(7)
image = np.stack([clouds(rng), clouds(rng), cells(rng)], -1)
Image.fromarray((image * 255).round().astype(np.uint8)).save(sys.argv[1])
