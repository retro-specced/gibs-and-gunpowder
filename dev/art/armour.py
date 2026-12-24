#!/usr/bin/env python3
"""Draws the tactical armour: what it looks like worn, and its icons. Usage: armour.py ASSETS_DIR

Worn textures follow the game's 64x32 armour layout, where each body part is an unfolded box.
"""
import json, os, random, sys
from PIL import Image

A = sys.argv[1]
WORN = f'{A}/textures/entity/equipment'
for d in ('humanoid', 'humanoid_leggings'): os.makedirs(f'{WORN}/{d}', exist_ok=True)
os.makedirs(f'{A}/equipment', exist_ok=True); os.makedirs(f'{A}/textures/item', exist_ok=True)

BLACK, CLOTH, PLATE, EDGE, SHINE = (16, 17, 20), (27, 28, 33), (40, 42, 49), (58, 61, 70), (86, 90, 102)
STRAP, POUCH, BUCKLE = (47, 44, 40), (35, 36, 38), (112, 112, 118)
VISOR, GLASS, LENS, GLOW = (12, 16, 22), (46, 62, 80), (36, 190, 70), (170, 255, 170)


class Sheet:
    def __init__(self, seed):
        self.im, self.rnd = Image.new('RGBA', (64, 32)), random.Random(seed)

    def face(self, u, v, w, h, d, side):
        """Where one side of a w x h x d box sits on the sheet, as (x, y, width, height)."""
        return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
                'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}[side]

    def fill(self, box, x0, y0, x1, y1, c, noise=4):
        """Paints columns x0 to x1 and rows y0 to y1 of a face, inclusive."""
        bx, by, bw, bh = box
        for y in range(max(0, y0), min(bh - 1, y1) + 1):
            for x in range(max(0, x0), min(bw - 1, x1) + 1):
                n = self.rnd.randint(-noise, noise)
                self.im.putpixel((bx + x, by + y), tuple(max(0, min(255, k + n)) for k in c) + (255,))


SIDES = ('right', 'left', 'front', 'back')


def helmet(s):
    f = lambda side: s.face(0, 0, 8, 8, 8, side)
    s.fill(f('top'), 0, 0, 7, 7, PLATE); s.fill(f('top'), 3, 0, 4, 7, EDGE)
    for side in SIDES:
        s.fill(f(side), 0, 0, 7, 1, PLATE); s.fill(f(side), 0, 2, 7, 2, EDGE)
    s.fill(f('back'), 0, 3, 7, 6, CLOTH); s.fill(f('back'), 2, 4, 5, 5, PLATE)
    for side in ('right', 'left'):
        s.fill(f(side), 0, 3, 7, 5, CLOTH); s.fill(f(side), 2, 3, 5, 6, PLATE); s.fill(f(side), 3, 4, 4, 5, EDGE)
        s.fill(f(side), 5 if side == 'right' else 0, 6, 7 if side == 'right' else 2, 7, STRAP)
    s.fill(f('front'), 0, 3, 0, 7, STRAP); s.fill(f('front'), 7, 3, 7, 7, STRAP); s.fill(f('front'), 1, 7, 6, 7, STRAP)
    s.fill(f('front'), 1, 3, 6, 4, VISOR, 2); s.fill(f('front'), 1, 3, 3, 3, GLASS, 2)


def vest(s):
    f = lambda side: s.face(16, 16, 8, 12, 4, side)
    for side in SIDES + ('top', 'bottom'): s.fill(f(side), 0, 0, 7, 11, CLOTH)
    s.fill(f('top'), 0, 0, 1, 3, STRAP); s.fill(f('top'), 6, 0, 7, 3, STRAP)
    for side in ('front', 'back'):
        s.fill(f(side), 1, 0, 1, 1, STRAP); s.fill(f(side), 6, 0, 6, 1, STRAP)
        s.fill(f(side), 1, 1, 6, 6, PLATE); s.fill(f(side), 1, 1, 6, 1, EDGE)
        for y in (3, 5): s.fill(f(side), 1, y, 6, y, CLOTH)
    s.fill(f('front'), 5, 2, 6, 2, SHINE)
    for x in (0, 3, 6): s.fill(f('front'), x, 7, x + 1, 10, POUCH); s.fill(f('front'), x, 7, x + 1, 7, EDGE)
    s.fill(f('front'), 2, 8, 2, 10, BLACK); s.fill(f('front'), 5, 8, 5, 10, BLACK)
    s.fill(f('back'), 1, 8, 6, 10, POUCH); s.fill(f('back'), 1, 8, 6, 8, EDGE); s.fill(f('back'), 3, 9, 4, 9, BUCKLE)
    for side in ('right', 'left'): s.fill(f(side), 0, 4, 3, 4, STRAP); s.fill(f(side), 0, 8, 3, 8, STRAP)
    a = lambda side: s.face(40, 16, 4, 12, 4, side)
    s.fill(a('top'), 0, 0, 3, 3, PLATE)
    for side in SIDES:
        s.fill(a(side), 0, 0, 3, 9, CLOTH); s.fill(a(side), 0, 0, 3, 2, PLATE); s.fill(a(side), 0, 3, 3, 3, EDGE)
        s.fill(a(side), 0, 9, 3, 9, STRAP)
    for side in ('right', 'back'): s.fill(a(side), 0, 5, 3, 6, PLATE)


def boots(s):
    f = lambda side: s.face(0, 16, 4, 12, 4, side)
    for side in SIDES:
        s.fill(f(side), 0, 7, 3, 11, PLATE); s.fill(f(side), 0, 7, 3, 7, STRAP); s.fill(f(side), 0, 11, 3, 11, BLACK, 2)
    s.fill(f('front'), 1, 8, 2, 9, EDGE); s.fill(f('front'), 1, 10, 2, 10, SHINE); s.fill(f('bottom'), 0, 0, 3, 3, BLACK, 2)


def trousers(s):
    b = lambda side: s.face(16, 16, 8, 12, 4, side)
    for side in SIDES: s.fill(b(side), 0, 7, 7, 11, CLOTH); s.fill(b(side), 0, 8, 7, 8, STRAP)
    s.fill(b('front'), 3, 8, 4, 8, BUCKLE)
    f = lambda side: s.face(0, 16, 4, 12, 4, side)
    for side in SIDES + ('top',): s.fill(f(side), 0, 0, 3, 10, CLOTH)
    s.fill(f('front'), 0, 4, 3, 7, PLATE); s.fill(f('front'), 0, 4, 3, 4, EDGE); s.fill(f('front'), 1, 5, 2, 5, SHINE)
    s.fill(f('right'), 0, 2, 3, 5, POUCH); s.fill(f('right'), 0, 2, 3, 2, EDGE); s.fill(f('right'), 1, 6, 2, 6, STRAP)


upper, lower = Sheet('tactical'), Sheet('legs')
helmet(upper); vest(upper); boots(upper); trousers(lower)
upper.im.save(f'{WORN}/humanoid/tactical.png'); lower.im.save(f'{WORN}/humanoid_leggings/tactical.png')
layer = [{'texture': 'gibs_and_gunpowder:tactical'}]
json.dump({'layers': {'humanoid': layer, 'humanoid_baby': layer, 'humanoid_leggings': layer}}, open(f'{A}/equipment/tactical.json', 'w'), indent=2)

C = {'.': None, 'k': (8, 8, 10), 'b': BLACK, 'c': CLOTH, 'p': PLATE, 'e': EDGE, 's': SHINE, 't': STRAP, 'o': POUCH, 'u': BUCKLE, 'v': VISOR, 'g': GLASS, 'l': (54, 240, 70), 'w': (214, 255, 178), 'i': (150, 152, 160)}


def icon(name, rows, item=True):
    im = Image.new('RGBA', (16, 16))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if C[ch]: im.putpixel((x, y), C[ch] + (255,))
    im.save(f'{A}/textures/item/{name}.png')
    json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'gibs_and_gunpowder:item/{name}'}}, open(f'{A}/models/item/{name}.json', 'w'))
    if item: json.dump({'model': {'type': 'minecraft:model', 'model': f'gibs_and_gunpowder:item/{name}'}}, open(f'{A}/items/{name}.json', 'w'))


E = '.' * 16
HELMET = [E, E, '....kkkkkkkk....', '...kpseeppppk...', '..kpspeeppppck..', '..kppeeeepppck..', '..keeeeeeeeeek..', '..kcggvvvvvvck..', '..kcgvvvvvvvck..', '..kck......kck..', '..ktk......ktk..', '...ktkkkkkktk...', '....kttttttk....', '.....kkkkkk.....', E, E]
icon('tactical_helmet', HELMET)
icon('tactical_helmet_goggles', HELMET[:4] + ['..kpskkkkkkpck..', '..kppkelwekpck..', '..keekellekeek..', '..kkkkkkkkkkkk..', '..kelwekkelwek..', '..kellekkellek..', '..kkkkkkkkkkkk..'] + HELMET[10:13] + [E, E])
# guns.py writes this one's item file, because it's flat here and solid when worn
icon('night_vision_goggles', [E, '.....kkkkkk.....', '...kkpepeppkk...', '..kpkk....kkpk..', '.kpk.kkkkkk.kpk.', '.kpk.kelwek.kpk.', '.kpkkkellekkkpk.', '.kkppppkkppppkk.', '.kpseeeppeeeepk.', '.kpelwepkpelwpk.', '.kpellepkpellpk.', '.kppeeppkppeepk.', '..kkkkkk.kkkkk..', E, E, E], False)
icon('tactical_vest', [E, '..kkkk....kkkk..', '.kpeptk..ktpepk.', '.kppptkkkktpppk.', '.keccpeeeepccek.', '.kkkcpppsspckkk.', '...kcccccccck...', '...kcppppppck...', '...kcccccccck...', '...kcppppppck...', '...keekeekeek...', '...kookookook...', '...kookookook...', '...kookookook...', '...kkkkkkkkkk...', E])
icon('tactical_trousers', [E, '...kkkkkkkkkk...', '...kttuutttttk..'[:16], '...kcccccccck...', '...kccckkccck...', '...kccck.kcck...', '...kooek.kcck...', '...koook.kcck...', '...keeek.keek...', '...kpsek.kspk...', '...kpppk.kppk...', '...kccck.kcck...', '...kccck.kcck...', '...kccck.kcck...', '...kkkkk.kkkk...', E])
icon('tactical_boots', [E, E, E, '..kkkk....kkkk..', '..kttk....kttk..', '..kepk....kpek..', '..kepk....kpek..', '..kepk....kpek..', '.kpepk....kpepk.', '.ksppk....kppsk.', '.kpppk....kpppk.', '.kbbbk....kbbbk.', '.kkkkk....kkkkk.', E, E, E])
icon('tactical_plating', [E, E, '...kkkkkkkkk....', '..kpseeeeeepk...', '..ksppppppppk...', '..kepccccccpk...', '..kepciicccpk...', '..kepciccc' + 'cpk...', '..kepccccccpk...', '..kepccccccpk...', '..kpppppppppk...', '...kppppppkk....', '....kkkkkk......', E, E, E])
