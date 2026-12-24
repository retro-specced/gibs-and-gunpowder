#!/usr/bin/env python3
"""Generates the splat, flesh and debris textures. Usage: gore.py ASSETS_DIR"""
import math, os, random, sys
from PIL import Image

OUT = sys.argv[1] + '/textures/gore'
PARTICLES = sys.argv[1] + '/textures/particle'
os.makedirs(OUT, exist_ok=True)
os.makedirs(PARTICLES, exist_ok=True)


def splat(seed):
    """A white splat, so the game can tint it any colour."""
    r = random.Random(seed)
    im = Image.new('RGBA', (32, 32))
    blobs = [(15.5, 15.5, r.uniform(5, 6.5))]
    for _ in range(9):
        a, d = r.uniform(0, math.tau), r.uniform(5, 13)
        size = max(.8, 3.6 - d * .2)
        blobs += [(15.5 + math.cos(a) * d * t, 15.5 + math.sin(a) * d * t, size * (1.25 - t * .6)) for t in (.45, .7, 1)]
    for y in range(32):
        for x in range(32):
            depth = max(s - math.hypot(x - bx, y - by) for bx, by, s in blobs)
            if depth > 0:
                v = 255 if depth > 2.2 else 225 if depth > .9 else 190
                v -= r.choice((0, 0, 0, 14))
                im.putpixel((x, y), (v, v, v, 255))
    return im


for i in range(4): splat(100 + i).save(f'{OUT}/splat_{i}.png')

# Pale, so the game can tint it to match each mob's blood.
r = random.Random(5)
for name, tones in (('flesh', (150, 172, 124, 200)), ('bone_end', None)):
    im = Image.new('RGBA', (64, 64))
    for y in range(64):
        for x in range(64):
            c = (r.choice(tones),) * 3 if tones else r.choice(((236, 228, 200), (222, 212, 182), (246, 240, 218)))
            im.putpixel((x, y), c + (255,))
    im.save(f'{OUT}/{name}.png')


def sprite(name, rows, colours):
    im = Image.new('RGBA', (8, 8))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.': im.putpixel((x, y), colours[ch] + (255,))
    im.save(f'{PARTICLES}/{name}.png')


sprite('bone', ['.....ww.', '.....wWw', '....wWg.', '...wWg..', '..wWg...', '.wWg....', 'wWg.....', '.w......'], {'w': (240, 236, 214), 'W': (255, 252, 236), 'g': (186, 180, 156)})
sprite('bolt', ['..llll..', '.lmmmmd.', '.lmddmd.', '..dddd..', '...md...', '...ld...', '...md...', '...ld...'], {'l': (226, 226, 226), 'm': (176, 176, 176), 'd': (108, 108, 108)})
sprite('drop', ['...ww...', '..wwww..', '.wwwwww.', '.wwwwww.', '.wwwwww.', '..wwww..', '...ww...', '........'], {'w': (255, 255, 255)})
