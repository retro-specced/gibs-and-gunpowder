#!/usr/bin/env python3
"""Generates every gun's 3D item model and their shared texture.

Usage: guns.py ASSETS_DIR NAMESPACE [JAVA_DIR]
e.g. guns.py src/main/resources/assets/gibs_and_gunpowder gibs_and_gunpowder src/client/java/gibsandgunpowder/client

JAVA_DIR is where GunVisuals.java goes: the muzzle and sight positions the code needs, taken from the same shapes.

Units are model pixels, 16 to a block. Zero is the middle of the gun, the barrel points along -z, and +y is up.
"""
import json, math, os, random, sys
from PIL import Image

OUT, NS = sys.argv[1], sys.argv[2]
JAVA = sys.argv[3] if len(sys.argv) > 3 else None
FRAMES = 4  # six barrels look the same every 60 degrees, so four 15-degree steps make a full loop
TEX, SW = 256, 32
MATS = {  # name: (dark, base, light, noise)
    'steel': ((78, 80, 88), (104, 107, 116), (150, 154, 164), 5), 'dark': ((40, 42, 48), (56, 58, 66), (84, 87, 97), 4),
    'black': ((14, 14, 17), (22, 22, 26), (34, 34, 40), 2), 'iron': ((158, 158, 160), (186, 186, 190), (218, 218, 222), 4),
    'wood': ((98, 74, 42), (150, 116, 68), (184, 148, 92), 9), 'darkwood': ((44, 28, 14), (72, 47, 25), (98, 67, 38), 6),
    'log': ((70, 54, 32), (104, 82, 50), (134, 108, 70), 10), 'gold': ((176, 108, 20), (240, 186, 48), (255, 240, 130), 9),
    'copper': ((138, 72, 50), (194, 108, 78), (232, 150, 112), 8), 'leather': ((82, 44, 24), (122, 68, 38), (154, 92, 56), 8),
    'red': ((130, 24, 20), (188, 40, 32), (226, 78, 62), 7), 'green': ((48, 58, 34), (72, 86, 50), (100, 116, 72), 6),
    'redstone': ((120, 6, 2), (190, 18, 8), (255, 70, 40), 26), 'diamond': ((34, 150, 150), (82, 220, 212), (200, 255, 248), 12),
    'amethyst': ((98, 68, 164), (150, 108, 214), (216, 180, 255), 12), 'white': ((200, 200, 196), (238, 238, 234), (255, 255, 255), 5),
    'hay': ((150, 116, 16), (200, 166, 34), (230, 204, 74), 14), 'stone': ((84, 84, 84), (120, 120, 120), (150, 150, 150), 9),
    'blaze': ((196, 110, 8), (246, 176, 36), (255, 238, 130), 12), 'orange': ((190, 96, 14), (236, 138, 32), (255, 178, 80), 6),
    'grey': ((52, 52, 56), (72, 72, 78), (100, 100, 108), 5), 'lens': ((22, 190, 44), (54, 240, 70), (120, 255, 110), 8),
    'nvg': ((9, 9, 11), (17, 17, 20), (36, 37, 42), 2), 'glare': ((190, 255, 150), (214, 255, 178), (240, 255, 220), 4), 'lensoff': ((8, 26, 14), (14, 44, 24), (28, 70, 42), 3),
}
ORDER = list(MATS)


def texture():
    im = Image.new('RGBA', (TEX, TEX))
    for i, name in enumerate(ORDER):
        rnd = random.Random(name)
        dark, base, light, noise = MATS[name]
        ox, oy = i % 8 * SW, i // 8 * SW
        for y in range(SW):
            grain = rnd.choice((-1, 0, 0, 1)) * noise if name in ('wood', 'darkwood', 'log', 'hay') else 0
            for x in range(SW):
                r = rnd.random()
                c = light if y == 0 else dark if r < .07 else light if r > .95 and name in ('gold', 'diamond', 'amethyst', 'redstone', 'blaze', 'iron') else base
                n = rnd.randint(-noise, noise) + grain
                im.putpixel((ox + x, oy + y), tuple(max(0, min(255, v + n)) for v in c) + (255,))
    return im


class Gun:
    def __init__(self, name, hand=(0, 3, 0), scale=.5, icon=.6, muzzle=None, sight=None, grip_z=0, icon_turn=(22, -58)):
        """muzzle is the barrel end as (y, z), and sight is what the eye lines up with as (x, y)."""
        self.name, self.parts, self.hand, self.scale, self.icon = name, [], hand, scale, icon
        self.muzzle, self.sight, self.grip_z, self.icon_turn = muzzle, sight, grip_z, icon_turn
        self.rnd = random.Random(name)

    def box(self, mat, w, y0, y1, z0, z1, x=0, rot=None, glow=False):
        """A cuboid w wide and centred on x. rot is (axis, degrees, (x, y, z) pivot)."""
        lo, hi = (x - w / 2, y0, z0), (x + w / 2, y1, z1)
        i = ORDER.index(mat)
        dx, dy, dz = (b - a for a, b in zip(lo, hi))
        u0, v0 = self.rnd.randrange(0, 8), 0
        def face(w, h):
            w, h = min(SW - 8, max(.5, w)), min(SW, max(.5, h))
            k = 16 / TEX
            u, v = (i % 8 * SW + u0) * k, (i // 8 * SW + v0) * k
            return {'uv': [round(n, 4) for n in (u, v, u + w * k, v + h * k)], 'texture': '#0'}
        e = {'from': [round(v + 8, 3) for v in lo], 'to': [round(v + 8, 3) for v in hi],
             'faces': {'north': face(dx, dy), 'south': face(dx, dy), 'east': face(dz, dy), 'west': face(dz, dy), 'up': face(dx, dz), 'down': face(dx, dz)}}
        if rot:
            e['rotation'] = {'axis': rot[0], 'angle': rot[1], 'origin': [round(v + 8, 3) for v in rot[2]]}
        if glow: e['light_emission'] = 15
        self.parts.append(e)
        return self

    def tube(self, mat, d, z0, z1, x=0, y=0):
        """An eight-sided cylinder along the barrel, made of four crossed slabs."""
        s = d * .4142
        for k, a in enumerate((0, 45, -45)):
            self.box(mat, d, y - s / 2, y + s / 2, z0 - k * .02, z1 + k * .02, x, a and ('z', a, (x, y, 0)))
        return self.box(mat, s, y - d / 2, y + d / 2, z0 - .06, z1 + .06, x)

    def grip(self, mat, w, y0, y1, z0, z1, angle=-16):
        return self.box(mat, w, y0, y1, z0, z1, 0, ('x', angle, (0, y1, (z0 + z1) / 2)))

    def trigger(self, z, y=-2):
        self.box('dark', .8, y - 2.2, y - 1.8, z - 2.2, z + 1.4).box('dark', .8, y - 2, y, z - 2.2, z - 1.8)
        return self.box('iron', .6, y - 1.6, y, z - .5, z)

    def save(self):
        s, (hx, hy, hz) = self.scale, self.hand
        fp = {'rotation': [0, 0, 0], 'translation': [hx, hy, hz], 'scale': [s] * 3}
        tp = {'rotation': [0, 0, 0], 'translation': [0, 3, round(-1 - self.grip_z * s, 3)], 'scale': [s] * 3}
        model = {'textures': {'0': f'{NS}:item/guns', 'particle': f'{NS}:item/guns'}, 'elements': self.parts, 'gui_light': 'side', 'display': {
            'firstperson_righthand': fp, 'firstperson_lefthand': fp,
            'thirdperson_righthand': tp, 'thirdperson_lefthand': tp,
            'ground': {'translation': [0, 2, 0], 'scale': [s * .8] * 3},
            'gui': {'rotation': [*self.icon_turn, 0], 'scale': [self.icon] * 3},
            'head': {'scale': [1.6] * 3},
            'fixed': {'rotation': [0, 90, 0], 'scale': [self.icon] * 3}}}
        json.dump(model, open(f'{OUT}/models/item/{self.name}.json', 'w'))
        if self.name[-1].isdigit(): return  # one state of something bigger, whose item file lists them all
        plain = {'type': 'minecraft:model', 'model': f'{NS}:item/{self.name}'}
        item = plain if self.name != 'gatling_gun' or not JAVA else {
            'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui', 'ground', 'fixed', 'on_shelf'], 'model': plain}],
            'fallback': {'type': 'minecraft:range_dispatch', 'property': f'{NS}:barrel_spin', 'fallback': plain,
                         'entries': [{'threshold': k, 'model': {'type': 'minecraft:model', 'model': f'{NS}:item/gatling_gun_{k}'}} for k in range(1, FRAMES)]}}
        json.dump({'model': item}, open(f'{OUT}/items/{self.name}.json', 'w'))


def pistol():
    g = Gun('pistol', (0, 3.4, -1), .55, .95, (.3, -6.6), (0, 2), 2.5)
    g.box('steel', 2.6, -.8, 1.4, -6, 4).box('dark', 2.4, -2, -.8, -5, 4)
    g.box('dark', 1.5, -.4, 1, -6.5, -6).box('black', .8, -.1, .7, -6.6, -6.4)
    g.box('black', .5, 1.4, 2, -5.6, -4.8).box('black', 1.7, 1.4, 2, 2.9, 3.6).box('black', 2.7, .1, 1.1, -1.4, 1)
    for z in (2, 2.8): g.box('dark', 2.7, -.6, 1.2, z, z + .35)
    g.grip('wood', 2.5, -7.4, -1.6, .9, 4)
    return g.box('dark', 2.7, -8, -7.2, .7, 4.2, 0, ('x', -16, (0, -1.6, 2.45))).trigger(-.2)


def revolver():
    g = Gun('revolver', (0, 3.2, -1.5), .55, .72, (.6, -11.1), (0, 2.5), 4)
    g.box('steel', 1.8, -.2, 1.6, -11, -2).box('dark', 1.4, -1.4, -.2, -10.4, -2).box('black', .9, .2, 1.1, -11.1, -11)
    g.box('gold', .5, 1.6, 2.5, -10.6, -9.4).box('steel', 2.2, 1.4, 2, -2, 4).box('steel', 2.2, -2.6, -1.8, -2, 4).box('steel', 2.4, -2.6, 2, 2.4, 4.4)
    g.tube('dark', 4, -1.6, 2.2).tube('gold', 4.15, 1.4, 1.8)
    g.box('gold', .7, 1.6, 3.4, 4, 4.8, 0, ('x', 25, (0, 1.6, 4.4)))
    g.grip('leather', 2.3, -8, -2, 2.6, 5.6, -24).box('gold', 2.5, -8.7, -7.8, 2.4, 5.8, 0, ('x', -24, (0, -2, 4.1)))
    return g.trigger(1.2, -2.6)


def pump_shotgun():
    g = Gun('pump_shotgun', (0, 2.6, -2), .55, .44, (1, -20.1), (0, 2.5), 8)
    g.tube('steel', 1.9, -20, 0, 0, 1).tube('dark', 1.7, -18, 0, 0, -.9).box('black', 1, .5, 1.5, -20.15, -20).box('gold', .5, 1.9, 2.5, -19.6, -19)
    g.box('wood', 3, -2.6, .1, -14, -7)
    for z in (-13, -11.4, -9.8, -8.2): g.box('darkwood', 3.15, -2.3, -.2, z, z + .6)
    g.box('steel', 2.8, -2.2, 2.1, 0, 7).box('black', 2.9, 0, 1.3, 1.4, 4.6)
    for z in (.8, 2.4, 4, 5.6): g.box('red', .9, -1.8, -.1, z, z + 1, -1.7).box('gold', 1, -2.1, -1.6, z - .03, z + 1.03, -1.7)
    g.grip('wood', 2.3, -4.6, .6, 6.6, 10, -38).box('wood', 2.4, -4.8, .2, 10.4, 18, 0, ('x', -8, (0, 0, 11)))
    return g.box('red', 2.6, -6, -.5, 17.8, 18.6).trigger(6, -2.2)


def smg():
    g = Gun('smg', (0, 3, -1.5), .55, .66, (.2, -11), (0, 2.7), 3.7)
    g.box('dark', 3, -1.7, 1.7, -6, 6).box('steel', 2.2, -.8, 1.2, -10, -6).box('black', 1.1, -.3, .7, -11, -10)
    for z in (-9.3, -8.1, -6.9): g.box('black', 2.3, 0, .7, z, z + .6)
    g.box('steel', 1.5, -9.4, -1.6, -3.6, -1.2).box('dark', 1.7, -9.9, -9.2, -3.8, -1)
    g.box('iron', 1, .4, 1, -2, -1, 1.8).box('black', 3.1, 0, 1, 0, 2.8)
    g.box('black', .5, 1.7, 2.7, -5.6, -5).box('black', 1.6, 1.7, 2.5, 4.4, 5)
    g.grip('grey', 2.2, -7, -1.6, 2.4, 5).trigger(1.4, -1.7)
    return g.box('iron', .5, .8, 1.3, 6, 13, .9).box('iron', .5, .8, 1.3, 6, 13, -.9).box('iron', 2.3, -4, 1.3, 13, 13.6)


def assault_rifle():
    g = Gun('assault_rifle', (0, 2.8, -2), .55, .45, (.1, -20.1), (0, 3), 6)
    g.box('dark', 2.8, -1.8, 1.8, -2, 8).box('log', 2.9, -1.5, 1.1, -11, -2).box('dark', 1.4, 1.1, 2, -11, -2)
    g.box('steel', 1.2, -.5, .7, -18, -11).box('dark', 1.9, -.9, 1.1, -20, -18).box('black', 1, -.4, .6, -20.1, -20)
    g.box('dark', .8, .7, 3, -15, -14.2).box('dark', 1.8, 1.8, 2.8, 1, 2.4).box('black', 2.9, .2, 1.3, 1.6, 4.6)
    g.box('steel', 1.8, -5.6, -1.6, -1.2, 1.8, 0, ('x', 10, (0, -1.6, .3))).box('steel', 1.8, -9, -5, -1.9, 1.1, 0, ('x', 24, (0, -5, .3)))
    g.grip('log', 2.1, -7, -1.6, 4.6, 7.2, -20).trigger(3.4, -1.8)
    return g.box('log', 2.4, -3.6, 1.1, 8, 17, 0, ('x', -5, (0, 1, 8))).box('dark', 2.6, -4.8, .8, 16.6, 17.4)


def sniper_rifle():
    g = Gun('sniper_rifle', (0, 2.6, -2.5), .55, .4, (.4, -23.9), (0, 4), 7.6)
    g.tube('steel', 1.5, -22, -4, 0, .4).box('dark', 2.2, -.5, 1.3, -23.8, -21.6).box('black', 1, -.1, .9, -23.9, -23.8)
    g.box('darkwood', 2.6, -2.4, -.2, -13, 7).box('dark', 2.4, -.4, 1.5, -5, 6).box('iron', 1.8, .4, 1, 4, 4.7, 1.9).box('iron', 1, -.2, 1, 3.8, 4.9, 3)
    g.tube('copper', 2.2, -4, 5, 0, 4).tube('copper', 3, -6, -3.4, 0, 4).tube('copper', 2.8, 4, 6.4, 0, 4)
    g.box('amethyst', 1.9, 3.05, 4.95, -6.15, -6).box('amethyst', 1.7, 3.15, 4.85, 6.4, 6.55)
    g.box('gold', 2.4, 1.4, 3, -2.4, -1.4).box('gold', 2.4, 1.4, 3, 2.4, 3.4)
    g.box('diamond', 2.8, -1.9, -.9, -11.6, -10.4).box('diamond', 2.6, -3.4, -2.2, 14, 15.4)
    g.grip('darkwood', 2.2, -5.4, .2, 6, 9.2, -34).box('darkwood', 2.4, -5, .2, 9.6, 18).box('darkwood', 2, .2, 1.4, 10.6, 16).box('dark', 2.6, -5.4, .4, 18, 18.8)
    for s in (-1, 1): g.box('iron', .6, -8.5, -.4, -15, -14.4, s * .8, ('z', s * 18, (s * .8, -.4, 0)))
    return g.trigger(5, -2.4)


def gatling_gun(frame=0):
    g = Gun('gatling_gun' + (f'_{frame}' if frame else ''), (-1, 1.4, -1.5), .55, .4, (0, -22.1), None, 13)
    for k in range(6):
        a = math.tau * (k / 6 + frame / FRAMES / 6)
        x, y = 2.5 * math.cos(a), 2.5 * math.sin(a)
        g.box('steel', 1.5, y - .75, y + .75, -22, -2, x).box('black', .8, y - .4, y + .4, -22.1, -22, x)
    g.tube('dark', 7.6, -20, -18.6).tube('dark', 7.6, -11.6, -10.2).tube('iron', 1.8, -21, -2)
    g.tube('iron', 9, -3, 5).tube('dark', 9.4, 0, 1.2).tube('redstone', 7, 5, 10).tube('dark', 7.6, 9.6, 11)
    g.box('dark', 1.4, 4, 7.6, -1.6, -.4).box('dark', 1.4, 4, 7.6, 5.4, 6.6).box('leather', 1.8, 7, 8.6, -2, 7)
    g.box('green', 5, -10, -3.6, -2.4, 4.6).box('gold', 5.2, -5.6, -4.8, -2.5, 4.7).box('dark', 5.2, -4, -3.3, -2.6, 4.8)
    return g.box('dark', 1.6, -4.6, -2.6, 10, 15).grip('leather', 2, -9.5, -4, 13, 15.4, -10).box('iron', .8, -6.4, -4.4, 11.6, 12.3)


def rocket_launcher():
    g = Gun('rocket_launcher', (1, 5.6, 1), .5, .42, (0, -21.6), (-2.6, 6.3), 0)
    g.tube('green', 6, -15, 12).tube('stone', 7.4, -17, -14).tube('steel', 6.4, -10, -8.8).tube('steel', 6.4, -3, -1.8).tube('steel', 6.4, 3.4, 4.6).tube('dark', 7.4, 11.6, 13.4).tube('dark', 8.6, 13.4, 15.6)
    g.tube('black', 5, -17.2, -16.9).tube('red', 3.8, -20, -16).tube('white', 3.95, -18.6, -17.4).tube('red', 2.4, -21.6, -20)
    g.box('blaze', 1.2, 3, 4.2, -12, 3).box('dark', .8, 3, 7, -9, -8.2, -2.6).box('iron', 2.6, 5, 7.6, -9.2, -8, -2.6).box('diamond', 1.8, 5.4, 7.2, -9.3, -7.9, -2.6)
    g.box('leather', 4, -4.6, -2.9, 5, 10)
    return g.grip('darkwood', 2.2, -9, -2.6, -1.4, 1.2).grip('darkwood', 2.2, -8, -2.6, -8.4, -6, 8).trigger(-3, -2.8)


def hand_grenade():
    g = Gun('hand_grenade', (0, 3, 0), .6, 1.3)
    g.box('green', 5, -3.4, 2.4, -2.5, 2.5).box('green', 6, -2.4, 1.4, -2, 2).box('green', 4, -2.4, 1.4, -3, 3)
    for y in (-1.6, .2): g.box('black', 6.1, y, y + .45, -2.1, 2.1).box('black', 4.1, y, y + .45, -3.1, 3.1).box('black', 5.1, y, y + .45, -2.6, 2.6)
    g.box('iron', 2.4, 2.4, 4.2, -1.2, 1.2).box('iron', 1.2, 3.6, 4.4, -1, 3.6).box('iron', 1.2, -1.4, 4.2, 3.3, 3.8)
    return g.box('gold', .5, 2.4, 5, -3.2, -2.7).box('gold', .5, 2.4, 2.9, -3.2, -1).box('gold', .5, 4.5, 5, -3.2, -1).box('white', .6, 4.2, 6.4, -.3, .3, 0, ('z', 20, (0, 4.2, 0)))


def cluck_cannon():
    g = Gun('cluck_cannon', (.5, 2, -1), .5, .42, (0, -20.4), None, 3.7)
    g.tube('copper', 4.4, -15, -2).tube('copper', 5.6, -17, -14.6).tube('copper', 7, -19, -16.8).tube('black', 5, -19.2, -18.9).tube('white', 3.2, -20.4, -18).tube('gold', 4.7, -10, -8.8)
    g.box('copper', 5, -2.8, 2.6, -2, 6).box('dark', 5.2, -.6, .4, -2.1, 6.1)
    g.box('grey', 3.6, 2.6, 4.4, -.6, 4.4).box('grey', 7, 4.4, 5.2, -2.4, 6)
    for x in (-3.1, 3.1): g.box('grey', .8, 5.2, 7.4, -2.4, 6, x)
    g.box('grey', 5.4, 5.2, 7.4, -2.4, -1.6).box('grey', 5.4, 5.2, 7.4, 5.2, 6)
    g.box('white', 4.2, 5.2, 9.4, -1.2, 4.6).box('white', .7, 6.6, 9, -.4, 3.6, 2.4).box('white', .7, 6.6, 9, -.4, 3.6, -2.4).box('white', 2, 8.6, 10.6, 4, 5.6)
    g.box('white', 3, 8.6, 13, -3, -.6).box('orange', 3, 10.2, 11.4, -4.6, -3).box('red', 1.4, 8.8, 10.2, -3.8, -3).box('black', 3.1, 11.6, 12.3, -2.6, -1.9)
    g.box('hay', 4.4, -4.4, 1.8, 6, 14).box('red', 4.55, -4.5, 1.9, 7.6, 8.4).box('red', 4.55, -4.5, 1.9, 11.6, 12.4)
    return g.grip('darkwood', 2.2, -8, -2.6, 2.4, 5).trigger(1, -2.8)


def rocket_projectile():
    g = Gun('rocket_projectile')
    g.tube('white', 3.2, -3, 6).tube('red', 3.4, -6, -3).tube('red', 2, -8, -6).tube('dark', 2.6, 6, 7.4)
    for a in (45, -45): g.box('red', 7, -.3, .3, 3, 6.6, 0, ('z', a, (0, 0, 0)))
    return g


def chicken_projectile():
    """A chicken that has had enough. The slanted brow does all the acting."""
    g = Gun('chicken_projectile')
    g.box('white', 6, -3, 3, -4, 4).box('white', 1, -2, 2.4, -3, 3, 3.6, ('z', 28, (3.4, 2.4, 0))).box('white', 1, -2, 2.4, -3, 3, -3.6, ('z', -28, (-3.4, 2.4, 0)))
    g.box('white', 4, 1, 7, -7, -4).box('orange', 4, 3, 5, -9, -7).box('red', 2, 1, 3, -8, -7).box('white', 2.4, 1.6, 5, 3.6, 5.4)
    for s in (-1, 1): g.box('black', 1, 5, 6, -7.1, -6.4, s * 1.55).box('red', 1.9, 6, 6.6, -7.3, -6.4, s * 1.1, ('z', s * 24, (s * 1.1, 6.2, 0))).box('orange', 1, -6, -3, -.5, .5, s * 1.5)
    return g


def goggles(helmet, on):
    """Three chunky lenses on a black harness. Zero is the middle of the head, and the face is at z = -4.

    A helmet is a pixel bigger all round, so the goggles that go on one have to be as well.
    """
    g = Gun(f'goggles_{"helmet" if helmet else "head"}_{on}')
    r = 5.4 if helmet else 4.35
    lens = 'lens' if on else 'lensoff'
    for x in (-r, r): g.box('nvg', .7, 0, 1.9, -r, r, x)
    g.box('nvg', 2 * r + .7, 0, 1.9, r - .35, r + .35)
    g.box('nvg', 1.7, r - .1, r + .55, -r, r + .35).box('nvg', 1.7, 1.8, r + .55, r - .3, r + .4)
    g.box('nvg', 2 * r + .8, -.9, 2.3, -r - 1, -r + .1).box('nvg', 4.6, 2.2, r + .6, -r - 1, -r + .1).box('grey', 5.4, 1.9, 2.4, -r - 1.25, -r - .9)
    for x, y in ((-2.45, .55), (2.45, .55), (0, 3.75)):
        g.box('nvg', 3.2, y - 1.6, y + 1.6, -r - 3.4, -r - .9, x).box('grey', 3.35, y + .9, y + 1.65, -r - 2.2, -r - 1.5, x)
        g.box(lens, 2.4, y - 1.2, y + 1.2, -r - 3.55, -r - 3.3, x, None, on)
        if on: g.box('glare', .8, y + .3, y + 1.1, -r - 3.62, -r - 3.5, x + .7, None, True)
    return g


def visuals(guns):
    """Positions in blocks from the hand, for the muzzle flash and for lining up the sights."""
    rows = []
    for g in guns:
        if not g.muzzle: continue
        (hx, hy, hz), s = g.hand, g.scale
        sx, sy = ((hx + s * g.sight[0]) / 16, (hy + s * g.sight[1]) / 16) if g.sight else (0, 0)
        rows.append(f'\t\t\tMap.entry("{g.name}", new GunVisuals({hx / 16:.4f}F, {(hy + s * g.muzzle[0]) / 16:.4f}F, {(hz + s * g.muzzle[1]) / 16:.4f}F, {sx:.4f}F, {sy:.4f}F))')
    open(f'{JAVA}/GunVisuals.java', 'w').write('''package gibsandgunpowder.client;

import java.util.Map;

import gibsandgunpowder.gun.GunItem;
import net.minecraft.core.registries.BuiltInRegistries;

/** Where each gun's muzzle and sights are, in blocks from the hand. Generated by dev/art/guns.py, so don't edit it here. */
record GunVisuals(float muzzleX, float muzzleY, float muzzleZ, float sightX, float sightY) {
	private static final GunVisuals DEFAULT = new GunVisuals(0.0F, 0.25F, -0.3F, 0.0F, 0.3F);
	private static final Map<String, GunVisuals> BY_NAME = Map.ofEntries(
''' + ',\n'.join(rows) + '''
	);

	static GunVisuals of(GunItem gun) {
		return BY_NAME.getOrDefault(BuiltInRegistries.ITEM.getKey(gun).getPath(), DEFAULT);
	}
}
''')


for d in ('models/item', 'items', 'textures/item'): os.makedirs(f'{OUT}/{d}', exist_ok=True)
texture().save(f'{OUT}/textures/item/guns.png')
guns = [pistol(), revolver(), pump_shotgun(), smg(), assault_rifle(), sniper_rifle(), gatling_gun(), rocket_launcher(), hand_grenade(), cluck_cannon()]
if JAVA: guns += [gatling_gun(k) for k in range(1, FRAMES)] + [rocket_projectile(), chicken_projectile()] + [goggles(helmet, on) for helmet in (0, 1) for on in (0, 1)]; visuals(guns)
for g in guns:
    for e in g.parts:
        assert all(-16 <= v <= 32 for v in e['from'] + e['to']), (g.name, e['from'], e['to'])
    g.save()
if JAVA:
    model = lambda name: {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}
    lit = lambda place: {'type': 'minecraft:condition', 'property': 'minecraft:has_component', 'component': f'{NS}:goggles_on', 'on_true': model(f'goggles_{place}_1'), 'on_false': model(f'goggles_{place}_0')}
    json.dump({'model': lit('helmet')}, open(f'{OUT}/items/goggles_on_helmet.json', 'w'))
    # Flat in the inventory like any other item, and solid when worn, held or dropped.
    json.dump({'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui', 'fixed', 'on_shelf'], 'model': model('night_vision_goggles')}],
                         'fallback': lit('head')}}, open(f'{OUT}/items/night_vision_goggles.json', 'w'))
print(', '.join(f'{g.name} ({len(g.parts)})' for g in guns))
