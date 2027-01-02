#!/usr/bin/env python3
"""Draws the pets (our own art) and writes them for the game and the launcher: python3 make_pets.py   (then make_ui.js for their pictures)

A pet is made of parts that hang on each other, and a part of boxes. Everything is in pixels: x to the pet's left, y up, z to
where it looks. A box has a picture laid out like in Minecraft's own models. PetArt.java and pets.js read the result:
  { id, name, rarity, fly, hop, unit: blocks per pixel, w, h, colors: "rrggbb...", pixels: base64, one byte each,
    parts: [{ on: the part it hangs on or -1, at: [x, y, z] of its joint, turn: [x, y, z] in degrees, move: see PetArt.turn,
              boxes: [[x, y, z, w, h, d, u, v, glows, grow]] }] }
"""
import base64, json, math, os, random, zlib

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = [os.path.join(HERE, '../src/shared/resources/assets/epiclauncher/pets.json'), os.path.join(HERE, '../../src/renderer/pets.json')]


def rgb(c): return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) if isinstance(c, str) else c
def mix(a, b, f):
    a, b = rgb(a), rgb(b)
    return tuple(max(0, min(255, round(a[i] + (b[i] - a[i]) * f))) for i in range(3))


class Part:
    def __init__(self, pet, on, at, move, turn): self.pet, self.on, self.at, self.move, self.turn, self.boxes = pet, on, at, move, turn, []

    def box(self, x, y, z, w, h, d, color, to=None, rough=.05, glow=0, grow=0, **art):
        """One box. color at the top fades into `to` at the bottom. art: pixels for a side (front, back, left, right, top, bottom) as rows
        of letters from KEY or the pet's own letters; '.' leaves the color. A function gets (side, x, y, w, h, color) for every pixel."""
        self.boxes.append(dict(at=(x, y, z), size=(w, h, d), color=color, to=to or color, rough=rough, glow=glow, grow=grow, art=art, n=len(self.boxes)))
        return self

    def part(self, at, move='', turn=(0, 0, 0)): return self.pet.part(at, move, turn, self)


class Pet:
    def __init__(self, id, name, rarity, unit=.036, fly=False, hop=False, key=None, paint=None):
        self.id, self.name, self.rarity, self.unit, self.fly, self.hop, self.key, self.paint, self.parts = id, name, rarity, unit, fly, hop, key or {}, paint, []

    def part(self, at, move='', turn=(0, 0, 0), on=None):
        p = Part(self, on, at, move, turn)
        self.parts.append(p)
        return p

    def write(self):
        rnd = random.Random(zlib.crc32(self.id.encode()))
        boxes = [b for p in self.parts for b in p.boxes]
        # the pictures of the boxes, the tallest first, in rows
        size = 64
        while True:
            x = y = row = 0
            for b in sorted(boxes, key=lambda b: -(b['size'][1] + b['size'][2])):
                w, h, d = b['size']
                bw, bh = 2 * (w + d), h + d
                if x + bw > size: x, y, row = 0, y + row, 0
                b['uv'] = (x, y)
                x += bw
                row = max(row, bh)
            if y + row <= size: break
            size *= 2
        img = [[(0, 0, 0)] * size for _ in range(size)]
        for b in boxes: self.draw(img, b, rnd)
        # at most 256 colors: round them until they fit
        step = 1
        while True:
            q = [[tuple(min(255, round(c / step) * step) for c in p) for p in r] for r in img]
            colors = sorted({p for r in q for p in r})
            if len(colors) <= 256: break
            step += 1
        at = {c: i for i, c in enumerate(colors)}
        index = {id(p): i for i, p in enumerate(self.parts)}
        return dict(id=self.id, name=self.name, rarity=self.rarity, fly=self.fly, hop=self.hop, unit=self.unit, w=size, h=size,
                    colors=''.join('%02x%02x%02x' % c for c in colors), pixels=base64.b64encode(bytes(at[p] for r in q for p in r)).decode(),
                    parts=[dict(on=-1 if p.on is None else index[id(p.on)], at=list(p.at), turn=list(p.turn), move=p.move,
                                boxes=[[*b['at'], *b['size'], *b['uv'], b['glow'], b['grow']] for b in p.boxes]) for p in self.parts])

    def draw(self, img, b, rnd):
        w, h, d = b['size']
        u, v = b['uv']
        for side, x0, y0, sw, sh in (('top', u + d, v, w, d), ('bottom', u + d + w, v, w, d), ('right', u, v + d, d, h), ('front', u + d, v + d, w, h),
                                     ('left', u + d + w, v + d, d, h), ('back', u + 2 * d + w, v + d, w, h)):
            art = b['art'].get(side) or (b['art'].get('sides') if side in ('left', 'right') else None)
            for y in range(sh):
                for x in range(sw):
                    f = 0 if side == 'top' else 1 if side == 'bottom' else (y + .5) / sh
                    c = mix(b['color'], b['to'], f)
                    if self.paint: c = self.paint(side, x, y, sw, sh, c, rnd, b) or c
                    ch = '.' 
                    if art and y < len(art) and x < len(art[y]): ch = art[y][len(art[y]) - 1 - x if side == 'left' and 'left' not in b['art'] else x]
                    if ch != '.': c = rgb(self.key.get(ch) or KEY[ch])
                    elif b['rough']: # fur: every pixel a little lighter or darker, and darker at the lower edge
                        c = mix(c, 'ffffff' if rnd.random() < .5 else '000000', rnd.random() * b['rough'] * 1.6)
                        if y == sh - 1 and sh > 3 and side not in ('top', 'bottom'): c = mix(c, '000000', .1)
                    img[y0 + y][x0 + x] = tuple(c)


KEY = {'k': '17131f', 'w': 'ffffff', 'p': 'ff8fb0', 'r': 'e5383b', 'g': '8a8fa3', 'n': '3a2a22', 'o': 'ff9a2e', 'y': 'ffd23f', 'b': '5cc8ff', 'c': '2ee6ff'}
ALL = []


def pet(*a, **k):
    p = Pet(*a, **k)
    ALL.append(p)
    return p


def legs(body, color, foot, x=2.5, front=4, back=-4, h=4, w=3, top=0):
    """Four legs that walk: the ones across from each other move together."""
    for sx, z, move in ((1, front, 'step'), (-1, front, 'pets'), (1, back, 'pets'), (-1, back, 'step')):
        body.part((sx * x, top, z), move).box(-w / 2, -h, -w / 2, w, h, w, color, to=color, front=['.' * w] * (h - 1) + [foot * w], sides=['.' * w] * (h - 1) + [foot * w], back=['.' * w] * (h - 1) + [foot * w])


# the eyes are two pixels high with a light in the corner
def face(*rows): return list(rows)


# ---- common ----

def puppy():
    p = pet('puppy', 'Puppy', 0, key={'t': '8a5a33', 'd': '6d4426', 'u': 'ff7d93'})
    b = p.part((0, 4, 0)).box(-4, 0, -5, 8, 7, 10, 'd99a5b', 'c88548', bottom=['wwwwwwww'] * 10, sides=['..........', '..........', '...tttt...', '...tttt...', '..........', '..........'])
    legs(b, 'd99a5b', 'w')
    b.part((0, 6, 5)).box(-3.5, -3, 0, 7, 5, 1, 'ffffff', rough=.03)
    n = b.part((0, 7, 4), 'head')
    n.box(-5, -1, -2, 10, 9, 8, 'e0a264', 'd99a5b', front=face('....ww....', '....ww....', '....ww....', '.wk.ww.wk.', '.kk.ww.kk.', '...wwww...', '...wwww...', '..wwwwww..', '..wwwwww..'))
    n.box(-2.5, -1, 6, 5, 4, 3, 'ffffff', 'f3e6d8', rough=.02, front=['.kkk.', '..k..', '..k..', '.uuu.'], top=['.....', '.....', '.kkk.'])
    for s in (1, -1): n.part((s * 5, 8, 1), 'ear' if s > 0 else 'rae', (0, 0, s * 12)).box(0 if s > 0 else -2, -7, -2, 2, 7, 4, '8a5a33', '6d4426')
    n.part((0, -1, 6)).box(-5, -1.2, -7, 10, 1, 8, 'e5383b', 'b81f2d', rough=0, grow=.15).box(-1, -3, .2, 2, 2, 1, 'ffd23f', 'ffac2f', rough=0)
    b.part((0, 6, -5), 'wag', (40, 0, 0)).box(-1, -1, -6, 2, 2, 6, 'd99a5b', 'd99a5b', back=['ww', 'ww'])


def kitten():
    p = pet('kitten', 'Kitten', 0, key={'s': 'd9701f', 'e': '3ddc68', 'i': 'ffb3a0'})
    b = p.part((0, 4, 0)).box(-3.5, 0, -5, 7, 6, 10, 'ff9f45', 'ffb46b', sides=['.s..s..s..', '.s..s..s..', '.s..s..s..', '....s.....'], top=['.......', '.sssss.', '.......', '.......', '.sssss.', '.......', '.......', '.sssss.', '.......', '.......'], bottom=['wwwwwww'] * 10)
    legs(b, 'ff9f45', 'w', x=2.2, w=3)
    n = b.part((0, 6, 4), 'head')
    n.box(-5, -2, -2, 10, 8, 7, 'ffa64f', 'ff9f45', front=face('...s..s...', '...s..s...', '..........', '.we....ew.', '.kk....kk.', '..........', '...wppw...', '...wwww...'), sides=['.......', '..s.s..', '..s.s..', '..s.s..'], top=['...s..s...'] * 4)
    for s in (1, -1):
        n.part((s * 3.2, 6, 1), 'ear' if s > 0 else 'rae').box(-1.5, 0, -.5, 3, 2, 1, 'ff9f45', front=['.i.', 'iii']).box(-.5, 2, -.5, 1, 1, 1, 'ff9f45')
        for k in (0, 1): n.part((s * 5, .6 + k * 1.2, 4.5), '', (0, -s * 25, s * (6 - k * 12))).box(0 if s > 0 else -3, 0, 0, 3, .3 and 1, 1, 'fff3e6', rough=0, grow=-.35)
    t = b.part((0, 5, -5), 'wag', (35, 0, 0)).box(-1, -1, -5, 2, 2, 5, 'ff9f45', sides=['.s..s', '.s..s'], top=['ss', '..', '..', 'ss', '..'])
    t.part((0, 0, -5), 'wag', (40, 0, 0)).box(-1, -1, -5, 2, 2, 5, 'ff9f45', sides=['ww..s', 'ww..s'], back=['ww', 'ww'], top=['..', 'ss', '..', 'ww', 'ww'])


def bunny():
    p = pet('bunny', 'Bunny', 0, hop=True, key={'i': 'ffa9c0', 'e': '7a1f3d'})
    b = p.part((0, 2, 0)).box(-4, 0, -5, 8, 8, 9, 'f4efe9', 'e2d6cb', rough=.06)
    for s in (1, -1):
        b.part((s * 3.4, 1, -1.5), 'kick').box(-1.5, -3, -2, 3, 2, 7, 'f4efe9', 'e2d6cb').box(-1.5, -1, -2, 3, 4, 5, 'f4efe9')
        b.part((s * 2, 1, 3.5), 'kick').box(-1, -3, -1, 2, 4, 2, 'f4efe9', 'e2d6cb')
    b.part((0, 4, -5)).box(-2, -2, -3, 4, 4, 3, 'ffffff', rough=.05)
    n = b.part((0, 7, 3), 'head')
    n.box(-4.5, -2, -2, 9, 8, 7, 'fbf7f2', 'f1e8df', rough=.05, front=face('.........', '.........', '.wk...wk.', '.kk...kk.', '.kk...kk.', 'pp..p..pp', 'pp.www.pp', '...wgw...'))
    for s in (1, -1): n.part((s * 2, 6, 0), 'ear' if s > 0 else 'rae', (-8, 0, -s * 8)).box(-1.5, 0, -1, 3, 9, 2, 'fbf7f2', 'f1e8df', front=['...', '.i.', '.i.', '.i.', '.i.', '.i.', '.i.', '.i.', '.i.'])


def penguin():
    p = pet('penguin', 'Penguin', 0, key={'h': '232a44', 'a': 'ffc23f'})
    b = p.part((0, 2, 0), 'sway').box(-5, 0, -4, 10, 10, 8, '2b3352', '232a44', front=['hhhhhhhhhh', 'hhwwwwwwhh', 'hwwwwwwwwh', 'hwwwwwwwwh', 'hwwwwwwwwh', 'hwwwwwwwwh', 'hwwwwwwwwh', 'hwwwwwwwwh', 'hhwwwwwwhh', 'hhhwwwwhhh'])
    for s, m in ((1, 'step'), (-1, 'pets')): p.part((s * 2.5, 2, 0), m).box(-1.5, -2, -2, 3, 2, 6, 'ffac2f', 'e8861a', rough=.03)
    for s in (1, -1): b.part((s * 5, 9, 0), 'flap' if s > 0 else 'palf', (0, 0, s * 14)).box(0 if s > 0 else -1, -8, -2.5, 1, 8, 5, '2b3352', '1b2038')
    n = b.part((0, 10, 0), 'head')
    n.box(-4.5, 0, -3.5, 9, 8, 8, '2b3352', '232a44', front=face('hhhhhhhhh', 'hhhhhhhhh', 'hwwwhwwwh', 'wwkwwwkww', 'wwkwwwkww', 'wwwwwwwww', 'pwwwwwwwp', 'hwwwwwwwh'))
    n.box(-1.5, 2, 4.5, 3, 2, 3, 'ffc23f', 'f08c1b', rough=.02)
    n.part((0, 0, .5)).box(-5, -1, -4.5, 10, 2, 9, 'ff5470', 'e0344f', rough=.06).part((3, -1, 4.5), '', (-6, 0, 0)).box(-1, -5, 0, 2, 5, 1, 'ff5470', 'c92a44', rough=.06)


def duckling():
    p = pet('duckling', 'Duckling', 0, key={'h': 'ffdf4d'})
    b = p.part((0, 3, 0), 'sway').box(-4, 0, -5, 8, 6, 10, 'ffe666', 'ffd23f').box(-2.5, 4, -7, 5, 2, 2, 'ffe666', 'ffd23f')
    for s, m in ((1, 'step'), (-1, 'pets')): p.part((s * 2, 3, 0), m).box(-.5, -2, -.5, 1, 2, 1, 'ff9a2e', rough=0).box(-1.5, -3, -1, 3, 1, 4, 'ff9a2e', rough=.03)
    for s in (1, -1): b.part((s * 4, 5, 2), 'flap' if s > 0 else 'palf').box(0 if s > 0 else -1, -4, -6, 1, 4, 7, 'ffd94a', 'f5bd2b')
    n = b.part((0, 6, 3), 'head')
    n.box(-4, 0, -3, 8, 8, 7, 'ffec80', 'ffe15a', front=face('........', '........', '........', '.wk..wk.', '.kk..kk.', '........', 'oo....oo', '........'))
    n.box(-2.5, 1, 4, 5, 2, 3, 'ffa53a', 'f0801c', rough=.02, front=['kkkkk', '.....'])
    n.part((0, 8, 0), 'flick').box(-.5, 0, -.5, 1, 2, 1, 'ffe15a').box(-.5, 1, -1.5, 1, 1, 1, 'ffe15a')


def frog():
    p = pet('frog', 'Frog', 0, hop=True, key={'h': '3f9e3f', 'l': 'd9f7a8', 'd': '4aa83f'})
    b = p.part((0, 1, 0)).box(-5, 0, -5, 10, 6, 10, '6fd04f', '4aa83f', front=['..........', '..........', '.llllllll.', 'llllllllll', 'llllllllll', '.llllllll.'], top=['..........', '..hh......', '..hh...h..', '..........', '.......hh.', '..h....hh.', '..........'], bottom=['llllllllll'] * 10)
    for s in (1, -1):
        b.part((s * 4.5, 2, -3), 'kick').box(-1 if s > 0 else -2, -2, -3, 3, 5, 6, '5cbd45', '4aa83f').box(-1 if s > 0 else -3, -3, -1, 4, 1, 6, '7bdc5a', rough=.03)
        b.part((s * 3.7, 1, 4.2), 'kick').box(-1, -2, -1, 2, 3, 2, '5cbd45', grow=.05).box(-1.5, -2, 0, 3, 1, 3, '7bdc5a', rough=.03)
    n = b.part((0, 5, 1), 'head')
    n.box(-5, -1, -2, 10, 5, 7, '78db57', '62c748', front=['..........', '..........', 'h........h', '.hhhhhhhh.', 'llllllllll'])
    for s in (1, -1): n.box(s * 3 - 2, 3, 0, 4, 4, 4, '78db57', '62c748', front=['....', '.wk.', '.kk.', '....'])
    n.box(-1, 4, 0, 2, 1, 2, 'ff8fb0', rough=.02)


def turtle():
    p = pet('turtle', 'Turtle', 0, key={'h': '2f7a4d', 's': '8a5a2b', 'l': 'c98f4a'})
    sh = ['ssssssssss', 'sllsllslls', 'sllsllslls', 'ssssssssss', 'slllsslll s'.replace(' ', ''), 'slllssllls', 'ssssssssss', 'sllsllslls', 'sllsllslls', 'ssssssssss']
    b = p.part((0, 2, 0)).box(-4.5, 0, -5, 9, 2, 10, 'f2dc9b', 'e0c27a').box(-6, 2, -6, 12, 3, 12, '8a5a2b', '6e4520', sides=['............', 'llsllsllslls', 'ssssssssssss'], front=['............', 'llsllsllslls', 'ssssssssssss'], back=['............', 'llsllsllslls', 'ssssssssssss'])
    b.box(-5, 5, -5, 10, 2, 10, 'a8743a', '8a5a2b', top=sh).box(-3, 7, -3, 6, 1, 6, 'c98f4a', 'a8743a', top=['ssssss', 'sllsls', 'sllsls', 'sssss s'.replace(' ', ''), 'sllsls', 'ssssss'])
    for s in (1, -1):
        b.part((s * 5, 2, 4), 'step' if s > 0 else 'pets').box(-1.5, -4, -1.5, 3, 4, 3, '6cc27a', '4f9e5f')
        b.part((s * 5, 2, -4), 'pets' if s > 0 else 'step').box(-1.5, -4, -1.5, 3, 4, 3, '6cc27a', '4f9e5f')
    b.part((0, 2, -6), 'wag').box(-1, -1, -2, 2, 2, 2, '6cc27a')
    n = b.part((0, 4, 6), 'head')
    n.box(-3.5, -2, 0, 7, 7, 6, '7bd48a', '5fb56f', front=face('.......', '.......', 'wk...wk', 'kk...kk', 'p.....p', '..kkk..', '.......'))
    return p


# ---- rare ----

def frostfox():
    p = pet('frostfox', 'Frost Fox', 1, key={'i': '8fe3ff', 'd': '5aa9e6', 'e': '1f6fd6'})
    b = p.part((0, 4, 0)).box(-3.5, 0, -5, 7, 6, 10, 'f2fbff', 'cfeeff', rough=.05)
    legs(b, 'dff4ff', 'd', x=2.2)
    b.part((0, 4, 4)).box(-4, -3, 0, 8, 6, 2, 'ffffff', 'dff4ff', rough=.06)
    n = b.part((0, 6, 4), 'head')
    n.box(-5, -2, -2, 10, 8, 7, 'ffffff', 'e4f6ff', rough=.04, front=face('....ii....', '...iiii...', '....ii....', '.ck....kc.', '.kk....kk.', 'i........i', 'ii......ii', '..........'))
    n.box(-2, -2, 5, 4, 3, 3, 'ffffff', 'dff4ff', rough=.02, front=['.kk.', '....', '....'])
    for s in (1, -1): n.part((s * 3.3, 6, 1), 'ear' if s > 0 else 'rae', (0, 0, -s * 6)).box(-1.5, 0, -1, 3, 3, 2, 'ffffff', front=['...', '.i.', '.i.']).box(-1, 3, -.5, 2, 2, 1, '5aa9e6')
    t = b.part((0, 4, -5), 'wag', (28, 0, 0)).box(-2, -2, -4, 4, 4, 4, 'f2fbff', 'dff4ff').box(-3, -3, -10, 6, 6, 6, 'ffffff', 'cfeeff', rough=.06)
    t.box(-2, -2, -13, 4, 4, 3, '8fe3ff', '5aa9e6', rough=.05)
    # ice that grows on the back
    for x, z, h, a in ((0, 1, 5, -18), (1.5, -1.5, 4, -26), (-1.5, -2.5, 3, -30)): b.part((x, 5.5, z), '', (a, 0, x * 12)).box(-1, 0, -1, 2, h, 2, 'd6f8ff', '59c9ff', rough=.03, glow=1).box(-.5, h, -.5, 1, 1, 1, 'ffffff', rough=0, glow=1)


def unicorn():
    p = pet('unicorn', 'Unicorn', 1, unit=.034, key={'1': 'ff6fa8', '2': 'ffb25c', '3': 'ffe86b', '4': '7ee787', '5': '6bc5ff', '6': 'b58cff', 'v': '7a4bd6'})
    b = p.part((0, 6, 0)).box(-4, 0, -6, 8, 7, 12, 'ffffff', 'f1e9ff', rough=.03)
    legs(b, 'ffffff', 'v', x=2.5, front=4, back=-4.3, h=6)
    k = b.part((0, 5, 5), '', (18, 0, 0)).box(-2.5, 0, -2, 5, 7, 5, 'ffffff', 'faf5ff', rough=.03)
    n = k.part((0, 6, 1), 'head', (-18, 0, 0))
    n.box(-4, -1, -3, 8, 8, 7, 'ffffff', 'faf5ff', rough=.03, sides=['.......', '.......', '.......'], front=face('........', '........', '........', 'kw....wk', 'kk....kk', 'p......p', '........', '........'))
    n.box(-2.5, -1, 4, 5, 4, 3, 'fff4f8', 'ffe0ea', rough=.02, front=['.....', '.p.p.', '.....', '.....'])
    for s in (1, -1): n.part((s * 2.8, 7, -1), 'ear' if s > 0 else 'rae').box(-1, 0, -.5, 2, 3, 1, 'ffffff', front=['..', 'pp', 'pp'])
    h = n.part((0, 7, 2.8), '', (12, 0, 0)).box(-1, 0, -1, 2, 3, 2, 'ffe27a', 'ffc23f', rough=.02, glow=1, front=['..', 'oo', '..'], sides=['..', 'oo', '..'], back=['..', 'oo', '..'])
    h.box(-.5, 3, -.5, 1, 4, 1, 'fff6cf', 'ffd23f', rough=0, glow=1)
    rows = ['1', '2', '3', '4', '5', '6']
    n.box(-1.5, 6, -4, 3, 2, 5, 'ff6fa8', 'ffb25c', rough=.04)
    for i in range(6): (n if i < 3 else k).box(-1, (5 - i * 2) if i < 3 else (7 - (i - 2) * 2.1), -5 if i < 3 else -4, 2, 2, 2, KEY.get(rows[i]) or p.key[rows[i]], rough=.05, grow=.2 + .03 * i)
    t = b.part((0, 6.3, -5.6), 'wag', (-52, 0, 0))
    for i in range(6): t.box(-1.5, -1.5, -2 - i * 2, 3, 3, 2, p.key[rows[i]], rough=.05, grow=.3 - .12 * abs(i - 2))


def robot():
    p = pet('robot', 'Robo Buddy', 1, fly=True, key={'s': '0b1830', 'c': '37f5ff', 'm': '5b6478', 'a': 'ff8a1f'})
    b = p.part((0, 4, 0)).box(-4, 0, -3, 8, 7, 6, 'e9edf5', 'b9c1d1', rough=.02, front=['........', '.mmmmmm.', '.m.cc.m.', '.mccccm.', '.m.cc.m.', '.mmmmmm.', 'aaaaaaaa'], sides=['......', '......', '.mmmm.', '......', '.mmmm.', '......', 'aaaaaa'], back=['........'] * 6 + ['aaaaaaaa'])
    b.part((0, 0, 0), 'flick').box(-2.5, -2, -2, 5, 2, 4, '5b6478', '3d4456', rough=.02).box(-1.5, -4, -1, 3, 2, 2, '9ff6ff', '37b6ff', rough=0, glow=1).box(-.5, -6, -.5, 1, 2, 1, 'e8fdff', '37f5ff', rough=0, glow=1)
    for s in (1, -1): b.part((s * 4, 6, 0), 'flap' if s > 0 else 'palf', (0, 0, s * 10)).box(0 if s > 0 else -2, -2, -1, 2, 3, 2, 'ff8a1f', 'e86f0c', rough=.02).box(.5 if s > 0 else -1.5, -6, -.5, 1, 4, 1, '8a93a8', rough=.02).box(0 if s > 0 else -2, -8, -1, 2, 2, 2, 'e9edf5', rough=.02)
    n = b.part((0, 8, 0), 'head')
    n.box(-1.5, -1, -1.5, 3, 1, 3, '5b6478', rough=0)
    n.box(-5.5, 0, -4, 11, 8, 8, 'f4f7fb', 'cdd4e2', rough=.02)
    n.box(-4.5, 1, 4, 9, 6, 1, '0b1830', '0b1830', rough=0, glow=1, front=['sssssssss', 'ssccsccss', 'ssccsccss', 'sssssssss', 'sscsssc ss'.replace(' ', '')[:9], 'sssccccss'[:3] + 'ccc' + 'sss'])
    for s in (1, -1): n.box(s * 6 - .5 - (.5 if s < 0 else -.5) * 1, 2, -1.5, 1, 4, 3, 'ff8a1f', 'e86f0c', rough=.02)
    n.part((0, 8, 0), 'flick').box(-.5, 0, -.5, 1, 3, 1, '8a93a8', rough=0).box(-1, 3, -1, 2, 2, 2, 'ff5470', 'ff2b4f', rough=0, glow=1)


def ghost():
    p = pet('ghost', 'Little Ghost', 1, fly=True, key={'d': '2b2350', 'm': '4a3d80'})
    b = p.part((0, 2, 0), 'sway').box(-5, 2, -5, 10, 11, 10, 'ffffff', 'cfc6ff', rough=.02, glow=1, front=face('..........', '..........', '..........', '..........', '.ddd..ddd.', '.dwd..dwd.', '.ddd..ddd.', 'pp......pp', '....dd....', '....dd....', '..........'))
    b.box(-4, 13, -4, 8, 1, 8, 'ffffff', 'ffffff', rough=0, glow=1)
    for i, (x, z) in enumerate(((-5, -5), (2, -5), (-5, 2), (2, 2), (-1.5, -1.5))): b.part((x + 1.5, 2, z + 1.5), 'step' if i % 2 else 'pets').box(-1.5, -2 - i % 2, -1.5, 3, 2 + i % 2, 3, 'cfc6ff', 'a99bf5', rough=.02, glow=1)
    for s in (1, -1): b.part((s * 5, 7, 2), 'flap' if s > 0 else 'palf', (0, 0, s * 35)).box(0 if s > 0 else -2, -4, -1.5, 2, 4, 3, 'f4f1ff', 'cfc6ff', rough=.02, glow=1)
    b.part((0, 13.5, 0), 'flick', (0, 0, -10)).box(-3, 0, -3, 6, 1, 6, '2b2350', '1b1538', rough=.03).box(-2, 1, -2, 4, 4, 4, '3a2f6b', '2b2350', rough=.03, front=['....', '....', '....', 'oooo'], sides=['....', '....', '....', 'oooo'], back=['....', '....', '....', 'oooo'])


def owl():
    p = pet('owl', 'Wizard Owl', 1, fly=True, key={'l': 'f3dfc1', 'd': '6b4a33', 'a': 'ffb52e', 'u': '3f2fa8', 's': 'ffe27a'})
    b = p.part((0, 2, 0)).box(-4.5, 0, -4, 9, 9, 8, 'a87750', '8a5d3b', front=['lllllllll', 'ldlldlldl', 'lllllllll', 'dlldlldll', 'lllllllll', 'ldlldlldl', 'lllllllll', 'dlldlldll', '.lllllll.'])
    for s in (1, -1):
        b.part((s * 2, 0, 1), 'kick').box(-1, -1, -1, 2, 1, 3, 'ffb52e', rough=.02)
        b.part((s * 4.5, 8, 0), 'wing' if s > 0 else 'gniw').box(0 if s > 0 else -7, -1, -3.5, 7, 1, 7, '8a5d3b', '6b4a33', top=['dd.dd.d', '.......', '.dd.dd.', '.......', 'dd.dd.d', '.......', 'dddd.dd']).box(7 if s > 0 else -10, -1, -2.5, 3, 1, 5, '6b4a33', '553a27')
    b.part((0, 1, -4), 'tail', (30, 0, 0)).box(-2.5, -1, -4, 5, 1, 4, '6b4a33', '553a27')
    n = b.part((0, 9, 0), 'head')
    n.box(-5, 0, -4, 10, 8, 8, 'b5835a', 'a87750', front=face('dd......dd', '.ll.dd.ll.', 'laallllaal', 'lakallakal', 'lakallakal', 'laallllaal', '.llllllll.', '..llllll..'))
    n.box(-1, 2, 4, 2, 2, 1, 'ffb52e', 'e8861a', rough=0)
    h = n.part((0, 8, 0), '', (-6, 0, 5)).box(-5.5, 0, -5, 11, 1, 10, '3f2fa8', '30238a', rough=.03).box(-3.5, 1, -3.5, 7, 3, 7, '4a39c0', '3f2fa8', rough=.03, front=['..s....', '.......', 'sssssss'], sides=['....s..', '.......', 'sssssss'], back=['.s..s..', '.......', 'sssssss'])
    h.part((0, 4, 0), '', (-10, 0, 8)).box(-2, 0, -2, 4, 3, 4, '4a39c0', rough=.03, front=['....', '.s..', '....']).part((0, 3, 0), 'flick', (-22, 0, 14)).box(-1, 0, -1, 2, 3, 2, '5a48d6', rough=.03).box(-1, 3, -1, 2, 2, 2, 'ffe27a', rough=0, glow=1, grow=-.2)


# ---- legendary ----

def dragon():
    p = pet('emberdragon', 'Ember Dragon', 2, fly=True, unit=.038, key={'d': '5a0f1a', 'b': 'ffc46b', 'e': 'fff27a', 'f': 'ff7a1f', 'h': '2a1016'})
    def scales(side, x, y, w, h, c, rnd, b):
        if b['color'] in ('d4202c', 'e02a33') and side != 'front' and (x + 2 * (y % 2)) % 4 == 0 and y % 2 == 0: return mix(c, '5a0f1a', .5)
    p.paint = scales
    b = p.part((0, 4, 0)).box(-4, 0, -5, 8, 8, 10, 'd4202c', 'a81422', front=['........', '.bbbbbb.', '.ffffff.', '.bbbbbb.', '.ffffff.', '.bbbbbb.', '.ffffff.', '.bbbbbb.'], bottom=['.bbbbbb.'] * 10)
    for s in (1, -1):
        b.part((s * 3.3, 1, 3), 'dangle').box(-1.5, -4, -1, 3, 4, 3, 'd4202c', 'a81422', front=['...', '...', '...', 'hhh'])
        b.part((s * 3.3, 1, -3), 'dangle').box(-1.5, -4, -2, 3, 4, 4, 'd4202c', 'a81422', front=['...', '...', '...', 'hhh'])
        # a wing: an arm, its skin, and the tip that folds after it
        out = lambda x, w: x if s > 0 else -x - w
        g = b.part((s * 3, 8, 1), 'wing' if s > 0 else 'gniw', (0, s * 10, 0)).box(out(0, 8), -1, 0, 8, 2, 2, '7a1420', '5a0f1a', rough=.04).box(out(1, 7), -.5, -8, 7, 1, 8, 'ff8a2b', 'ff5a1f', rough=.05, glow=1, top=['...d...'] * 8)
        g.part((s * 8, 0, 1), 'wing2' if s > 0 else '2gniw').box(out(0, 7), -1, -1, 7, 1, 2, '7a1420', '5a0f1a', rough=.04).box(out(0, 6), -.5, -7, 6, 1, 6, 'ffae3d', 'ff6a1f', rough=.05, glow=1, top=['..d...'] * 6).box(out(7, 1), -1, 0, 1, 1, 1, 'ffe9c9', rough=0)
    for i in range(3): b.box(-.5, 8, 2 - i * 3, 1, 2, 2, 'ffb13d', 'ff7a1f', rough=.03, glow=1)
    n = b.part((0, 7, 5), 'head')
    n.box(-4.5, -1, -2, 9, 8, 8, 'e02a33', 'c41c29', front=face('.........', '.........', 'dd.....dd', 'ek.....ke', 'ek.....ke', '.........', '.........', '.........'))
    n.box(-3, -1, 6, 6, 4, 4, 'e02a33', 'c41c29', front=['......', '.h..h.', '......', 'wbbbbw'], sides=['....', '....', '....', 'w.w.'], top=['......', '......', '......', '.h..h.'])
    for s in (1, -1):
        n.part((s * 3, 7, -1), '', (-32, 0, -s * 8)).box(-1, 0, -1, 2, 3, 2, 'ffe9c9', 'd9a86b', rough=.03).box(-.5, 3, -.5, 1, 3, 1, 'fff6e6', 'ffe9c9', rough=.02)
        n.part((s * 4.5, 3, -1), 'ear' if s > 0 else 'rae', (0, s * 25, 0)).box(0 if s > 0 else -3, -1, -.5, 3, 4, 1, 'ff8a2b', 'ff5a1f', rough=.05)
    n.box(-.5, 7, 0, 1, 2, 3, 'ffb13d', 'ff7a1f', rough=.03, glow=1)
    t = b.part((0, 3, -5), 'tail', (12, 0, 0)).box(-2, -2, -5, 4, 4, 5, 'd4202c', 'a81422')
    u = t.part((0, 0, -5), 'tail', (14, 0, 0)).box(-1.5, -1.5, -5, 3, 3, 5, 'd4202c', 'a81422').box(-.5, 1.5, -3, 1, 1, 2, 'ffb13d', rough=0, glow=1)
    u.part((0, 0, -5), 'flick', (0, 0, 45)).box(-2, -2, -3, 4, 4, 3, 'ff7a1f', 'ff4a1a', rough=.06, glow=1).box(-1.5, -1.5, -5, 3, 3, 2, 'ffc23f', 'ff9a2e', rough=.05, glow=1).box(-.5, -.5, -7, 1, 1, 2, 'fff6c2', rough=0, glow=1)


def phoenix():
    p = pet('phoenix', 'Phoenix', 2, fly=True, unit=.038, key={'f': 'ff7a1f', 'y': 'ffe15a', 'r': 'e8321f', 'h': '3a0d12'})
    b = p.part((0, 3, 0)).box(-3.5, 0, -4, 7, 8, 8, 'ff6a1f', 'ffb13d', rough=.08, glow=1, front=['.......', '..yyy..', '.yyyyy.', '.yfyfy.', '.yyyyy.', '.yfyfy.', '.yyyyy.', '..yyy..'])
    for s in (1, -1):
        b.part((s * 1.8, 0, 0), 'dangle').box(-.5, -2, -.5, 1, 2, 1, 'ffc23f', rough=0).box(-1, -3, -1, 2, 1, 3, 'ffc23f', rough=.02)
        out = lambda x, w: x if s > 0 else -x - w
        g = b.part((s * 3.5, 7, 0), 'wing' if s > 0 else 'gniw').box(out(0, 7), -1, -3, 7, 1, 6, 'ff4a1a', 'd4202c', rough=.06, glow=1, top=['rrrrrrr', '.......', '.f.f.f.', 'fffffff', 'yfyfyfy', 'yyyyyyy'][::-1]).box(out(1, 6), -1, -6, 6, 1, 3, 'ffb13d', 'ff8a1f', rough=.06, glow=1)
        g.part((s * 7, 0, 0), 'wing2' if s > 0 else '2gniw').box(out(0, 5), -1, -3, 5, 1, 5, 'ff6a1f', 'e8321f', rough=.06, glow=1, top=['.....', '.f.f.', 'yfyfy', 'yyyyy', 'yyyyy'][::-1]).box(out(0, 4), -1, -6, 4, 1, 3, 'ffd23f', 'ffa52e', rough=.05, glow=1).box(out(5, 3), -1, -2, 3, 1, 2, 'ffe98a', 'ffd23f', rough=.03, glow=1)
    n = b.part((0, 8, 2), 'head')
    n.box(-4, -1, -3, 8, 8, 7, 'ff5a1f', 'ff8a2b', rough=.06, glow=1, front=face('........', '........', '..yyyy..', 'wk.yy.wk'[:8], 'kk.yy.kk', '.yyyyyy.', '.yyyyyy.', '..yyyy..'))
    n.box(-1, 1, 4, 2, 3, 2, 'ffd23f', 'e88a1a', rough=.02).box(-1, 1, 6, 2, 1, 1, 'e88a1a', rough=.02)
    for i, (h, a, c) in enumerate(((5, 10, 'ffe15a'), (6, -18, 'ffb13d'), (5, -45, 'ff7a1f'))): n.part((0, 6.5, 1.5 - i * 2), 'flick', (a, 0, 0)).box(-.5, 0, -1, 1, h, 2, c, mix(c, 'e8321f', .6), rough=.04, glow=1)
    for s, a in ((0, -4), (1, -16), (-1, -16)):
        t = b.part((s * 2, 2, -4), 'tail', (a, -s * 18, 0)).box(-1, -.5, -7, 2, 1, 7, 'ff6a1f', 'e8321f', rough=.06, glow=1, top=['yy'] + ['..'] * 6)
        t.part((0, 0, -7), 'tail', (10, 0, 0)).box(-1, -.5, -6, 2, 1, 6, 'ffae3d', 'ff7a1f', rough=.05, glow=1).box(-1.5, -.5, -9, 3, 1, 3, 'ffe15a', 'ffc23f', rough=.03, glow=1, top=['...', '.r.', '...'])


def galaxywolf():
    p = pet('galaxywolf', 'Galaxy Wolf', 2, unit=.04, key={'c': '5ff2ff', 'd': '140f33', 'v': '8f5bff', 'm': 'ff6fe0'})
    def stars(side, x, y, w, h, c, rnd, b):
        if b['glow'] != 1 or b['color'] not in ('2a1f66', '332680'): return None
        n = .5 + .5 * math.sin(x * .55 + b['n'] * 1.7 + {'left': 1, 'right': 2, 'top': 3}.get(side, 0)) * math.cos(y * .6 + x * .2)
        c = mix(c, 'a13bd6' if n > .62 else '1f6fd6', max(0, abs(n - .5) - .1) * 1.1)
        r = rnd.random()
        return rgb('ffffff') if r < .035 else rgb('9fe9ff') if r < .06 else rgb('ffc4f5') if r < .08 else c
    p.paint = stars
    b = p.part((0, 5, 0)).box(-4, 0, -6, 8, 7, 12, '2a1f66', '1a1447', rough=.03, glow=1).box(-4.5, .5, 1.4, 9, 7, 5, '332680', '1f1852', rough=.05, glow=1, grow=.1)
    legs(b, '1f1852', 'c', x=2.5, front=4, back=-4.3, h=5)
    b.part((0, 7.5, 4), '', (24, 0, 0)).box(-1.5, 0, -8, 3, 2, 8, '8f5bff', '5a35c9', rough=.05, glow=1)
    n = b.part((0, 7, 6), 'head')
    n.box(-4.5, -1, -2, 9, 8, 7, '332680', '241b5c', rough=.03, glow=1, front=face('....c....', '...ccc...', '....c....', 'cc.....cc', 'dc.....cd', '.........', '.........', '.........'))
    n.box(-2, -1, 5, 4, 4, 4, '3b2c94', '2a1f66', rough=.03, glow=1, front=['.dd.', '....', '.dd.', '....'])
    for s in (1, -1):
        n.part((s * 3, 7, 0), 'ear' if s > 0 else 'rae', (0, 0, -s * 5)).box(-1.5, 0, -1, 3, 3, 2, '332680', rough=.03, glow=1, front=['.v.', 'vmv', 'vmv']).box(-1, 3, -.5, 2, 2, 1, '8f5bff', rough=.03, glow=1)
        n.part((s * 4.5, 2, 0), '', (0, -s * 20, 0)).box(-.5, -3, -3, 1, 5, 4, '5a35c9', '2a1f66', rough=.05, glow=1)
    t = b.part((0, 5, -6), 'wag', (22, 0, 0)).box(-1.5, -1.5, -4, 3, 3, 4, '332680', rough=.03, glow=1).box(-2.5, -2.5, -10, 5, 5, 6, '5a35c9', '332680', rough=.06, glow=1)
    t.box(-1.5, -1.5, -13, 3, 3, 3, 'ff6fe0', '8f5bff', rough=.05, glow=1).box(-.5, -.5, -15, 1, 1, 2, '5ff2ff', rough=0, glow=1)
    # two little planets
    b.part((0, 7, 0), 'orbit', (0, 0, 14)).box(10, -1.5, -1.5, 3, 3, 3, 'ffb56b', 'e0703a', rough=.06, glow=1, front=['...', 'yyy', '...'], sides=['...', 'yyy', '...'], back=['...', 'yyy', '...']).box(-12, 1, -1, 2, 2, 2, '9ff6ff', '37b6ff', rough=.05, glow=1)


for f in (dragon, phoenix, galaxywolf, frostfox, unicorn, robot, ghost, owl, puppy, kitten, bunny, penguin, duckling, frog, turtle): f()

if __name__ == '__main__':
    data = json.dumps([p.write() for p in ALL], separators=(',', ':'))
    for f in OUT:
        with open(f, 'w') as o: o.write(data + '\n')
    print(len(data), 'bytes', len(ALL), 'pets')
