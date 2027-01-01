#!/usr/bin/env python3
"""Draws the Epic Capes. Every picture is made here from formulas (and our own logo), nothing is copied from anywhere.

  python3 make_capes.py [preview folder]     needs numpy and Pillow

One .cape file per cape goes to the mod (textures/capes) and the launcher (src/renderer/capes). It is gzip of:
  "EC1", frames (1 byte), milliseconds per frame (2 bytes, big endian), 256 colors (RGB), then the frames, one byte per pixel.
A frame is the outside of the cape, 40 x 64 pixels. The game makes the rest from it (mods/CapeArt.java).
Every animation is a loop: whatever moves makes whole rounds in N frames.
"""
import gzip, json, math, pathlib, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont

W, H, N, MS = 40, 64, 24, 90
HERE = pathlib.Path(__file__).resolve().parent
LAUNCHER = HERE.parent.parent / 'src/renderer/capes'
MOD = HERE.parent / 'src/shared/resources/assets/epiclauncher/textures/capes'
TAU = 2 * math.pi
Y, X = np.mgrid[0:H, 0:W].astype(float)

def hexes(*cs): return np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in cs], float)
def ramp(v, *cs):
    """Colors for 0 to 1, evenly spread."""
    c, v = hexes(*cs), np.clip(v, 0, 1) * (len(cs) - 1)
    i = np.minimum(v.astype(int), len(cs) - 2)
    f = (v - i)[..., None]
    return c[i] * (1 - f) + c[i + 1] * f
def steps(v, n): return np.floor(np.clip(v, 0, .9999) * n) / (n - 1)
def smooth(a, b, v): t = np.clip((v - a) / np.where(np.abs(np.subtract(b, a)) < 1e-6, 1e-6, np.subtract(b, a)), 0, 1); return t * t * (3 - 2 * t)
def mix(a, b, m): m = np.asarray(m, float); m = m[..., None] if m.ndim == 2 else m; return a * (1 - m) + np.asarray(b, float) * m

def noise(x, y, px, py, seed):
    """Smooth noise that repeats after px, py cells."""
    g = np.random.default_rng(seed).random((py, px))
    x0, y0 = np.floor(x).astype(int), np.floor(y).astype(int)
    fx, fy = x - x0, y - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    at = lambda i, j: g[j % py, i % px]
    return (at(x0, y0) * (1 - fx) + at(x0 + 1, y0) * fx) * (1 - fy) + (at(x0, y0 + 1) * (1 - fx) + at(x0 + 1, y0 + 1) * fx) * fy
def fbm(x, y, px, py, seed, n=3):
    s = a = 0
    for i in range(n):
        s, a = s + noise(x * 2 ** i, y * 2 ** i, px * 2 ** i, py * 2 ** i, seed + i) / 2 ** i, a + 1 / 2 ** i
    return s / a
def drift(t, sx, sy, seed, cell=10.0, n=3):
    """Noise that moves by whole periods in a loop: sx, sy periods of 4 x 8 cells."""
    return fbm(X / cell + sx * 4 * t, Y / cell + sy * 8 * t, 4, 8, seed, n)
def stars(img, t, n, seed, top=0, bottom=H, big=.15):
    r = np.random.default_rng(seed)
    for _ in range(n):
        x, y, p, k, b = r.integers(0, W), r.integers(top, bottom), r.random(), r.integers(1, 3), r.random() < big
        v = .35 + .65 * (.5 + .5 * math.sin(TAU * (k * t + p)))
        for dx, dy, a in [(0, 0, 1)] + ([(1, 0, .45), (-1, 0, .45), (0, 1, .45), (0, -1, .45)] if b else []):
            if 0 <= x + dx < W and 0 <= y + dy < H: img[y + dy, x + dx] = mix(img[y + dy, x + dx], [255, 250, 255], v * a)
def put(img, x, y, c, a=1.0):
    x, y = int(round(x)), int(round(y))
    if 0 <= x < W and 0 <= y < H: img[y, x] = img[y, x] * (1 - a) + np.array(c, float) * a

def nebula(t):
    w = drift(t, 0, 0, 3) * 2
    a = fbm(X / 11 + w + .35 * math.sin(TAU * t), Y / 11 + .35 * math.cos(TAU * t), 8, 8, 11, 4)
    b = fbm(X / 9 - .3 * math.cos(TAU * t) + 3, Y / 9 + w, 8, 8, 21, 3)
    band = np.exp(-((X - 20 + (Y - 32) * .45) / 15) ** 2)
    img = ramp(Y / H, '0a0620', '120a33', '080516')
    img = mix(img, ramp(steps(a, 9), '2b1070', '7c3aed', 'ec4899', 'ffd0f0'), smooth(.38, .75, a) * band)
    img = mix(img, hexes('22d3ee')[0], smooth(.55, .8, b) * .6 * band)
    stars(img, t, 34, 5)
    return img
def magma(t):
    pts = np.random.default_rng(8).random((13, 2)) * [W, H]
    d = []
    for i, (px, py) in enumerate(pts):
        px, py = px + 2 * math.sin(TAU * (t + i / 5)), py + 2 * math.cos(TAU * (t + i / 3))
        dx, dy = np.abs(X - px), np.abs(Y - py)
        d.append(np.hypot(np.minimum(dx, W - dx), np.minimum(dy, H - dy)))
    d = np.sort(d, axis=0)
    crack = d[1] - d[0]
    heat = .5 + .5 * np.sin(TAU * (t + drift(t, 0, 0, 4) * 2 + Y / H))
    glow = np.clip(1.15 - crack / (1.7 + 1.7 * heat), 0, 1)
    rock = ramp(steps(fbm(X / 4, Y / 4, 10, 16, 2), 5), '120a0c', '2a1716', '3d211c')
    img = mix(rock, ramp(steps(glow, 8), '5a0f08', 'c2280a', 'ff7a14', 'ffd24a', 'fff6c0'), smooth(.02, .35, glow))
    r = np.random.default_rng(9)
    for _ in range(9):
        x, y, p = r.integers(2, W - 2), r.random() * H, r.random()
        put(img, x + 1.5 * math.sin(TAU * (t + p)), (y - H * t) % H, [255, 205, 90], .9)
    return img
def aurora(t):
    img = ramp(Y / H, '030816', '071a33', '0d2f45')
    stars(img, t, 26, 15, 0, 40, .08)
    for k, (c0, c1, base, s) in enumerate([('22c55e', 'a7f3d0', 34, 1), ('8b5cf6', '22d3ee', 25, -1), ('34d399', '67e8f9', 41, 1)]):
        line = base + 5 * np.sin(TAU * (X / W * 1.0 + s * t + k * .3)) + 2.5 * np.sin(TAU * (X / W * 2 - s * t + k * .6))
        up = line - Y
        rays = .55 + .45 * np.sin(TAU * (X / W * 5 + s * t * 2 + .15 * np.sin(TAU * t)))
        m = np.where(up >= 0, np.exp(-up / (9 + 5 * rays)), np.exp(up / 1.3)) * (.45 + .5 * rays)
        img = mix(img, ramp(np.clip(up / 20, 0, 1), c1, c0, c0), np.clip(steps(m, 10), 0, 1) * .85)
    far = 50 + 4 * np.abs(((X / 13 + .2) % 1) * 2 - 1) + 2 * np.abs(((X / 5) % 1) * 2 - 1)
    img[Y > far] = [10, 30, 46]
    near = 56 + 5 * np.abs(((X / 17 + .6) % 1) * 2 - 1) - 1.5 * np.abs(((X / 4) % 1) * 2 - 1)
    img[Y > near] = [4, 13, 24]
    return img
def storm(t):
    f = int(round(t * N)) % N
    strikes = [(4, 40, 12, 1), (15, 47, 27, -1)]
    power = {i: [1, .7, 1, .55, .3, .12][(f - i[0]) % N] for i in strikes if (f - i[0]) % N < 6}
    flash = max(power.values(), default=0)
    img = ramp(Y / H, '141b3c', '33407a', '5a5f9c', '2a2f5c')
    n = drift(t, 1, 0, 31, 10, 4)
    puff = smooth(36, 12, Y + 10 * (1 - n))
    img = mix(img, ramp(steps(n * .75 + .35 * noise(X / 5 + 8 * t, Y / 3.5, 8, 19, 35) + .25 * flash - .12, 8), '0d1228', '27305a', '525f96', '9aa8d8', 'e4ebff'), puff)
    for (start, seed, x0, side), p in power.items():
        img = glow(img, [95, 90, 170], p * (.35 + .65 * np.exp(-np.abs(X - x0) / 9)) * smooth(66, 6, Y) * .75)
        r = np.random.default_rng(seed)
        x, path, fork = float(x0), [], []
        for y in range(13, 55):
            if y % 3 == 0: x += r.choice([-2, -1, 1, 2]) + .1 * (x0 - x)
            path.append((x, y))
        for i0, d, long in ((11, side, 13), (22, -side, 11)):
            bx = path[i0][0]
            for k in range(long): bx += d * r.choice([0, 1, 1]); fork.append((bx, path[i0][1] + k))
        for px, y in path:
            for dx, a in ((-3, .18), (-2, .4), (-1, .85), (0, 1), (1, .85), (2, .4), (3, .18)): put(img, px + dx, y, [255, 255, 255] if abs(dx) < 1 else [176, 164, 255], a * p)
        for px, y in fork:
            for dx, a in ((-1, .35), (0, .95), (1, .35)): put(img, px + dx, y, [214, 208, 255], a * p)
        img = glow(img, [190, 180, 255], p * np.exp(-np.hypot((X - path[-1][0]) / 7, (Y - 54) / 3.5)) * .9)
    for base, c, lit, k in ((52, '1b2147', '4a4f92', 11), (57, '0a0d20', '1d2250', 7)):
        hill = base + 3.4 * np.abs(((X / k + base * .37) % 1) * 2 - 1) - 1.8 * np.abs(((X / 4 + .3) % 1) * 2 - 1)
        img = np.where((Y > hill)[..., None], mix(np.broadcast_to(hexes(c), (H, W, 3)), hexes(lit)[0], np.exp(-(Y - hill) / 1.4) * (.35 + .65 * flash)), img)
    r = np.random.default_rng(33)
    for _ in range(40):
        x, y, k = r.integers(0, W + 6), r.random() * H, r.integers(2, 4)
        yy = (y + k * H * t) % H
        for i in range(4): put(img, x - (yy - i) * .1, yy - i, [185, 205, 255], .5 - i * .11)
    return img
LOGO = Image.open(HERE.parent / 'src/shared/resources/assets/epiclauncher/textures/font/logo.png').convert('RGBA')
def epicflow(t):
    v = (X / W * .6 + Y / H * 1.0 + .10 * np.sin(TAU * (X / W + t)) + .05 * np.sin(TAU * (Y / 20 - t)) - t) % 1
    c = ramp(v, '6d28d9', '8b5cf6', 'ec4899', 'f59e0b', 'ec4899', '8b5cf6', '6d28d9')
    lines = .5 + .5 * np.sin(TAU * ((X + Y) / 8 - 2 * t))
    img = mix(c * .62, c, steps(lines, 3))
    edge = np.minimum.reduce([X, W - 1 - X, Y, H - 1 - Y])
    img[edge < 2] = img[edge < 2] * .35
    img = mix(img, [12, 9, 22], np.exp(-(((X - 19.5) / 14) ** 2 + ((Y - 27) / 14) ** 2) ** 2) * .82)
    s = 24
    l = np.array(LOGO.resize((s, s), Image.LANCZOS), float)
    y0, x0 = 15 + int(round(1.2 * math.sin(TAU * t))), 8
    part = img[y0:y0 + s, x0:x0 + s]
    gleam = np.exp(-(((X[:s, :s] + Y[:s, :s]) - (t * 90 - 20)) / 4) ** 2)
    img[y0:y0 + s, x0:x0 + s] = mix(part, mix(l[..., :3], [255, 255, 255], gleam * .75), l[..., 3] / 255)
    return img
def ocean(t):
    img = ramp(Y / H, '38bdf8', '0e7fc0', '0b4f8a', '062a55', '03142e')
    c = np.sin(TAU * (X / 20 + t)) + np.sin(TAU * (X / 40 * 3 + Y / 16 - t)) + np.sin(TAU * (Y / 12 + X / 40 + t))
    img = mix(img, [190, 240, 255], np.exp(-(c / .28) ** 2) * smooth(38, 0, Y) * .55)
    for i in range(4):
        beam = np.exp(-((X - (6 + 10 * i) - (Y * .35) - 3 * math.sin(TAU * (t + i / 4))) / 2.6) ** 2)
        img = mix(img, [160, 230, 255], beam * smooth(46, 0, Y) * .28)
    def fish(x, y, s, col, d):
        for dx, dy in [(0, 0), (1, 0), (2, 0), (3, 0), (1, -1), (2, -1), (1, 1), (2, 1), (-1, -1), (-1, 1), (-1, 0)]:
            put(img, x + dx * d, y + dy, col if dx < 3 else [255, 255, 255])
        put(img, x + 2 * d, y - 0, [20, 20, 40])
    for i, (y, col, d) in enumerate([(22, [255, 160, 60], 1), (33, [250, 220, 90], -1), (41, [240, 110, 150], 1)]):
        fish((i * 17 + d * 52 * t) % 52 - 6, y + 1.6 * math.sin(TAU * (2 * t + i / 3)), 1, col, d)
    r = np.random.default_rng(14)
    for _ in range(12):
        x, y, p = r.integers(2, W - 2), r.random() * H, r.random()
        put(img, x + 1.3 * math.sin(TAU * (2 * t + p)), (y - H * t) % H, [215, 245, 255], .75)
    for i in range(9):
        x0, h = 2 + i * 4.5, 7 + (i * 5) % 9
        for k in range(h): put(img, x0 + 1.6 * math.sin(TAU * (t + k / 12 + i / 5)) * k / h, H - 1 - k, [16, 120 + k * 7, 96] if i % 2 else [130, 40 + k * 6, 120])
    return img
def sakura(t):
    img = ramp(Y / H, '4c2a6b', 'a3528f', 'f49ab0', 'ffd3b8')
    img = mix(img, [255, 238, 214], smooth(9.6, 8.4, np.hypot(X - 27, Y - 34)))
    hill = 53 + 3 * np.sin(TAU * X / 44 + .6)
    img = mix(img, [190, 95, 135], (Y > hill - 6 + 2 * np.sin(X / 4)) * .7)
    img[Y > hill] = [74, 38, 82]
    for y in range(14, 58):
        x = 9 + 4 * math.sin(y / 11) + (1.4 if y > 50 else 0)
        wd = 1.2 + (y - 14) / 22
        img[y, max(0, int(x - wd)):int(x + wd) + 1] = [58, 30, 52]
    for i in range(16): put(img, 11 + i, 27 - i * .5, [58, 30, 52]); put(img, 11 + i, 28 - i * .5, [58, 30, 52])
    r = np.random.default_rng(6)
    blobs = [(5, 10, 9), (15, 7, 9), (24, 12, 7), (30, 17, 5), (2, 20, 6), (13, 17, 7)]
    sway = .7 * math.sin(TAU * t)
    for bx, by, br in blobs:
        d = np.hypot(X - bx - sway, (Y - by) * 1.15) + 2.2 * noise(X / 2.2, Y / 2.2, 20, 32, int(bx * 7 + by))
        light = np.clip(1 - (Y - by + br) / (2 * br), 0, 1)
        img = np.where((d < br + 1)[..., None], ramp(steps(light * .8 + .25 * noise(X / 1.5, Y / 1.5, 30, 44, 77), 5), 'b0427e', 'ec6fa4', 'ff9fc4', 'ffd3e4'), img)
    for _ in range(20):
        x, y, p, k = r.random() * W, r.random() * H, r.random(), r.integers(1, 3)
        yy, xx = (y + H * t * k) % H, (x + W * t + 3 * math.sin(TAU * (t * 2 + p))) % W
        put(img, xx, yy, [255, 205, 225]); put(img, xx + 1, yy + (1 if math.sin(TAU * (3 * t + p)) > 0 else 0), [255, 160, 195])
    return img
def coderain(t):
    img = ramp(Y / H, '010a05', '02140a', '010a05')
    r = np.random.default_rng(12)
    f = int(round(t * N)) % N
    for col in range(8):
        for lane in range(2):
            x, off, k, length = col * 5 + 1, r.integers(0, 13), 1 + (col + lane) % 2, r.integers(6, 10)
            glyphs = r.integers(0, 2, (13, 4, 3))
            glyphs[:, 1, 1] = 1
            head = (off + lane * 6 + k * 13 * t) % 13
            for row in range(13):
                age = (head - row) % 13
                if age >= length: continue
                v = (1 - age / length) ** 1.3
                g = glyphs[row] if (row * 3 + col) % 4 or f // 6 % 2 else glyphs[row][::-1]
                c = np.array([210, 255, 225]) if age < 1 else np.array([30, 240, 110]) * v
                for gy in range(4):
                    for gx in range(3):
                        if g[gy, gx]: put(img, x + gx, row * 5 + gy, c, max(v, .25))
    return img
def blackhole(t):
    img = ramp(Y / H, '05030d', '0b0718', '05030d')
    stars(img, t, 30, 25, big=.1)
    cx, cy = 19.5, 29.0
    a = -.35
    dx, dy = X - cx, Y - cy
    u, v = dx * math.cos(a) - dy * math.sin(a), dx * math.sin(a) + dy * math.cos(a)
    r = np.hypot(dx, dy)
    ang = np.arctan2(v * 3.4, u)
    rd = np.hypot(u, v * 3.4)
    swirl = .5 + .5 * np.sin(2 * ang + rd * .55 - TAU * t * 1) * .7 + .3 * .5 * np.sin(5 * ang - rd * .3 - TAU * t * 2)
    disk = smooth(8.5, 11, rd) * smooth(23, 13, rd)
    col = ramp(steps(np.clip(1.25 - (rd - 9) / 14 + (swirl - .5) * .5, 0, 1), 9), '3b0a4a', 'b0246a', 'ff6a2a', 'ffc04a', 'fff4cf')
    ring = np.exp(-((r - 10.2) / 1.2) ** 2)
    img = mix(img, [255, 170, 90], np.exp(-((r - 9) / 7) ** 2) * .28)
    img = mix(img, col, disk * (.45 + .55 * swirl))
    img = mix(img, ramp(.6 + .4 * np.sin(np.arctan2(dy, dx) * 2 - TAU * t), 'ff7a2a', 'ffd27a', 'fff6dc'), ring * .95)
    img[r < 8.8] = [2, 1, 5]
    front = disk * (v > 0)
    img = mix(img, col, front * (.55 + .45 * swirl))
    q = np.random.default_rng(5)
    for _ in range(10):
        p, a0 = q.random(), q.random() * TAU
        k = (p + t) % 1
        rad, th = 34 * (1 - k) + 9, a0 + 2.4 * k
        put(img, cx + rad * math.cos(th), cy + rad * math.sin(th), [255, 190, 230], k * .9)
    return img
def snow(t):
    img = ramp(Y / H, '0b1437', '1c2f66', '48639f', '9fb4dc')
    stars(img, t, 14, 44, 0, 26, .1)
    img = mix(img, [250, 250, 235], smooth(5.4, 4.4, np.hypot(X - 29, Y - 11)))
    img = np.where((smooth(5.6, 4.6, np.hypot(X - 26.8, Y - 9.6)) > .5)[..., None], ramp(Y / H, '0b1437', '1c2f66', '48639f', '9fb4dc'), img)
    ridge = 38 + 7 * np.abs(((X / 21 + .15) % 1) * 2 - 1) + 2 * np.sin(X)
    img[Y > ridge] = [94, 118, 168]
    img = np.where(((Y > ridge) & (Y < ridge + 4))[..., None], np.array([228, 236, 250.]), img)
    def pine(cx, base, h, c):
        for i in range(h):
            half = (i % 5) * .75 + i * .22
            y = base - h + i
            for x in range(int(cx - half), int(cx + half) + 1): put(img, x, y, [225, 235, 250] if i % 5 == 0 else c)
    pine(6, 55, 21, [22, 58, 66]); pine(34, 56, 24, [18, 50, 60]); pine(14, 57, 14, [28, 70, 76])
    ground = 54 + 2 * np.sin(TAU * X / 40 + 1)
    img[Y > ground] = [236, 242, 252]
    img = np.where((Y > ground + 5)[..., None], np.array([200, 214, 238.]), img)
    img[49:57, 19:28] = [92, 58, 44]
    for i in range(6): img[48 - i, 18 + i:29 - i] = [244, 248, 255]
    glow = .8 + .2 * math.sin(TAU * 3 * t) * math.sin(TAU * t)
    img[51:54, 21:24] = np.array([255, 205, 100]) * glow
    img[52:57, 25:27] = [56, 34, 28]
    for i in range(5):
        k = (i / 5 + t) % 1
        put(img, 26 + 2 * math.sin(TAU * (k + t)) * k + 2 * k, 43 - 12 * k, [215, 222, 240], .6 * (1 - k))
    r = np.random.default_rng(3)
    for i in range(42):
        x, y, p, k = r.random() * W, r.random() * H, r.random(), 1 + i % 2
        put(img, (x + 2.5 * math.sin(TAU * (t + p))) % W, (y + k * H * t) % H, [255, 255, 255], .95 if k == 2 else .6)
    return img
def wildfire(t):
    n = fbm(X / 7, Y / 11 + 8 * t, 6, 8, 51, 4) * .75 + .25 * fbm(X / 4, Y / 6 + 16 * t, 10, 16, 61, 2)
    v = n * 1.25 + (Y / H) * 1.15 - .72 + .08 * np.sin(TAU * (X / W * 2 + t))
    c = steps(np.clip(v, 0, 1), 12)
    img = ramp(c, '0a0508', '3a0710', '8f1410', 'e03a0c', 'ff8a1a', 'ffd23f', 'fff7c8')
    r = np.random.default_rng(52)
    for _ in range(15):
        x, y, p = r.random() * W, r.random() * H, r.random()
        yy = (y - H * t) % H
        put(img, x + 2 * math.sin(TAU * (2 * t + p)), yy, [255, 190, 80], .35 + .65 * yy / H)
    return img
def synthwave(t):
    hz = 38
    img = ramp(Y / hz, '14042e', '3d0d63', 'a11d7f', 'ff5f7a')
    stars(img, t, 18, 71, 0, 18, .1)
    d = np.hypot(X - 19.5, Y - 27)
    cut = ((Y - 24 - 4 * t * 1.0) % 4 < 1.0 + (Y - 24) / 12) & (Y > 24)
    img = np.where(((d < 11) & ~cut)[..., None], ramp((Y - 16) / 22, 'fff27a', 'ffb347', 'ff4f8b', 'd12fa0'), img)
    m = hz - 6 * np.abs(((X / 14 + .3) % 1) * 2 - 1) * (np.abs(X - 19.5) / 20) - 1
    img[(Y > m)] = [32, 8, 62]
    z = np.where(Y >= hz, 1 / np.maximum(Y - hz + 1.2, .5), 0)
    floor = Y >= hz
    img[floor] = ramp((Y - hz) / (H - hz), '2a0a55', '0d0322')[floor]
    row = np.abs(((z * 26 + t * 1) % 1) - .5) * 2
    col = np.abs((((X - 19.5) * z * 2.6 + .5) % 1) - .5) * 2
    w = np.clip(z * 3, .12, .9)
    line = np.maximum(smooth(1 - w * .9, 1, row), smooth(1 - np.clip(z * 2.6 * 1.3, .08, .9), 1, col))
    img = np.where(floor[..., None], mix(img, [70, 235, 255], np.clip(line, 0, 1) * smooth(hz - 2, hz + 8, Y) * .95), img)
    img[hz] = [255, 150, 220]
    return img

# ---- 1.6.1: 15 capes with an aura around the player, and 5 more without ----
def glow(img, c, m): return img + np.array(c, float) * np.asarray(m, float)[..., None]
def seg(ax, ay, bx, by):
    """Distance of every pixel to a line."""
    dx, dy = bx - ax, by - ay
    k = np.clip(((X - ax) * dx + (Y - ay) * dy) / max(dx * dx + dy * dy, 1e-6), 0, 1)
    return np.hypot(X - ax - k * dx, Y - ay - k * dy)
def sparks(img, t, n, seed, c, up=1, a=.9, sway=1.5):
    r = np.random.default_rng(seed)
    for _ in range(n):
        x, y, p = r.random() * W, r.random() * H, r.random()
        yy = (y - up * H * t) % H
        put(img, x + sway * math.sin(TAU * (t + p)), yy, c, a * (.4 + .6 * math.sin(math.pi * yy / H)))
def inside(points):
    """Mask of a polygon, with soft edges."""
    s = 4
    im = Image.new('L', (W * s, H * s))
    ImageDraw.Draw(im).polygon([(x * s + s / 2, y * s + s / 2) for x, y in points], fill=255)
    return np.array(im.resize((W, H), Image.BOX), float) / 255

def phoenix(t):
    img = ramp(Y / H, '1a0508', '4a0d12', '8a1f10', '2a0709')
    n = fbm(X / 8, Y / 10 + 8 * t, 5, 8, 151, 3)
    img = glow(img, [90, 26, 0], np.clip(n * 1.6 - .5 + Y / H * .5, 0, 1))
    f = math.sin(TAU * t)
    cx, cy = 19.5, 27 - 1.2 * f
    img = glow(img, [150, 60, 10], np.exp(-(np.hypot(X - cx, (Y - cy) * .8) / 15) ** 2) * (.75 + .15 * f))
    fire = ramp(np.clip((Y - cy + 20) / 44, 0, 1), 'fff6b0', 'ffd23f', 'ff8a1a', 'e8380c')
    dx = np.abs(X - cx)
    # wings: feathers that fan out from the shoulder and beat
    for i in range(7):
        a = math.radians(-68 + i * 17 + 9 * f)
        ln = 21 - abs(i - 1.5) * 1.9
        ex, ey = 2.5 + math.cos(a) * ln, cy - 3 + math.sin(a) * ln
        ax, ay = 2.5, cy - 2
        k = np.clip(((dx - ax) * (ex - ax) + (Y - ay) * (ey - ay)) / (ln * ln), 0, 1)
        d = np.hypot(dx - ax - k * (ex - ax), Y - ay - k * (ey - ay))
        img = mix(img, fire * (1 - .22 * (i % 2)), smooth(2.5 - 1.5 * k, 1.5 - 1.5 * k, d))
    # tail
    for off, ln in ((0, 27), (4.5, 21), (8, 15)):
        yy = np.clip((Y - cy - 5) / ln, 0, 1)
        path = off * yy ** .7 + 1.2 * np.sin(TAU * (yy * 1.2 - t + off)) * yy
        img = mix(img, fire, smooth(1.9 - yy, .8 - .8 * yy, np.abs(dx - path)) * ((Y > cy + 4) & (Y < cy + 5 + ln)))
        img = mix(img, [255, 240, 160], smooth(2.2, 1.2, np.hypot(dx - off - 1.2 * math.sin(TAU * (1.2 - t + off)), Y - cy - 5 - ln)))
    img = mix(img, hexes('ffd86b')[0], smooth(1.1, .7, np.hypot((X - cx) / 3.6, (Y - cy - 1) / 7.5)))
    img = mix(img, hexes('fff2b8')[0], smooth(3.6, 2.6, np.hypot(X - cx, Y - cy + 8)))
    img = mix(img, hexes('ff9a2a')[0], inside([(cx + 2.4, cy - 10), (cx + 7, cy - 7.6), (cx + 2.4, cy - 6.4)]))
    for k in (-2.2, 0, 2.2): img = mix(img, hexes('ffd23f')[0], smooth(1.1, .4, seg(cx, cy - 11, cx + k, cy - 15.5)))
    put(img, cx + 1, cy - 8.5, [60, 10, 10])
    sparks(img, t, 14, 152, [255, 200, 90])
    return img
def frostfire(t):
    n = fbm(X / 7, Y / 11 + 8 * t, 6, 8, 161, 4) * .75 + .25 * fbm(X / 4, Y / 6 + 16 * t, 10, 16, 162, 2)
    v = n * 1.25 + (Y / H) * 1.2 - .74 + .07 * np.sin(TAU * (X / W * 2 - t))
    img = ramp(steps(np.clip(v, 0, 1), 12), '03060f', '06183a', '0b3f8f', '1490e0', '5fd4ff', 'c4f6ff', 'ffffff')
    r = np.random.default_rng(163)
    for i in range(6): # snow crystals that rise with the fire
        x, y, p = 5 + 30 * r.random(), r.random() * H, r.random()
        yy, k = (y - H * t) % H, r.integers(2, 4)
        for a in range(6):
            th = a * math.pi / 3 + TAU * t / 6
            for q in range(1, k + 1): put(img, x + 2 * math.sin(TAU * (t + p)) + q * math.cos(th), yy + q * math.sin(th), [225, 248, 255], .8 * math.sin(math.pi * yy / H))
    sparks(img, t, 12, 164, [170, 235, 255])
    return img
def rift(t):
    img = ramp(Y / H, '07030f', '10061f', '07030f')
    n = drift(t, 0, 1, 171)
    img = mix(img, ramp(steps(n, 8), '0a0418', '2a0d4a', '4a1580'), smooth(.35, .8, n) * .9)
    mid = 19.5 + 4.5 * np.sin(Y / 7.5) + 2.2 * np.sin(Y / 3.1 + 1)
    open_ = (4.2 + 1.3 * math.sin(TAU * t)) * np.sin(np.clip((Y - 5) / 54, 0, 1) * math.pi) ** .8 + .9 * noise(X * 0 + 3, Y / 2.4, 5, 30, 172) - .5
    d = np.abs(X - mid) - open_
    img = glow(img, [120, 40, 210], np.exp(-np.clip(d, 0, 99) / 4.5) * .75 * ((Y > 3) & (Y < 61)))
    img = mix(img, [240, 190, 255], np.exp(-(d / 1.1) ** 2) * ((Y > 5) & (Y < 59)))
    deep = ramp(.5 + .5 * np.sin(TAU * (np.hypot(X - mid, Y * .3) / 7 - 2 * t + Y / 32)), '05000c', '3b0a78', '12d6d0')
    img = np.where(((d < -.5) & (Y > 5) & (Y < 59))[..., None], deep, img)
    r = np.random.default_rng(173)
    for _ in range(18): # stones that get pulled in
        y, side, p = 6 + 52 * r.random(), r.choice([-1, 1]), r.random()
        k = (p + t) % 1
        put(img, 19.5 + 4.5 * math.sin(y / 7.5) + side * (3 + 18 * (1 - k)), y + 3 * (1 - k), [190, 130, 255], min(1, k * 1.6) * .9)
    return img
def dragoneye(t):
    u, v = X + 3 * (np.floor(Y / 5) % 2), Y
    cell = np.hypot((u % 6) - 3, (v % 5) - 1)
    img = ramp(np.clip(cell / 5, 0, 1), '5a1712', '34100e', '140506') * (.7 + .3 * noise(np.floor(u / 6), np.floor(v / 5), 9, 14, 181))[..., None]
    lid = [1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, .75, .35, .05, .35, .75, 1, 1, 1][int(round(t * N)) % N]
    cx, cy = 19.5, 30
    dx, dy = X - cx, Y - cy + (X - cx) * .12
    half = 12.5 * np.clip(1 - (dx / 18.5) ** 2, 0, 1) ** .8
    img = glow(img, [130, 50, 0], np.exp(-np.clip(np.abs(dy) - half, 0, 99) / 5) * .55 * lid)
    img = mix(img, hexes('0a0203')[0], smooth(half + 2.6, half + 1, np.abs(dy)) * (np.abs(dx) < 19))
    rad, ang = np.hypot(dx, dy), np.arctan2(dy, dx)
    iris = ramp(np.clip(rad / 15 + .16 * noise(ang * 4 + 13, rad * 0, 26, 2, 182) - .05 * math.sin(TAU * t), 0, 1), 'fff7a8', 'ffd21f', 'ff8a0a', 'd3270a', '5a0808')
    see = (np.abs(dy) < half * lid)
    img = np.where(see[..., None], iris, img)
    look = 1.6 * math.sin(TAU * t)
    slit = np.abs(dx - look) < (2.1 + .7 * math.sin(TAU * t)) * np.sqrt(np.clip(1 - (dy / 11.5) ** 2, 0, 1))
    img = np.where((slit & see)[..., None], np.array([10, 2, 4.]), img)
    img = mix(img, [255, 255, 240], (smooth(2.2, 1.2, np.hypot(dx - look - 5, dy + 4.5)) * see))
    sparks(img, t, 12, 183, [255, 150, 50])
    return img
def spiral(t):
    img = ramp(Y / H, '04040f', '0a0a24', '04040f')
    stars(img, t, 34, 191, big=.12)
    dx, dy = X - 19.5, (Y - 31) * .82
    a = .5
    u, v = dx * math.cos(a) + dy * math.sin(a), (-dx * math.sin(a) + dy * math.cos(a)) * 1.25
    r, th = np.hypot(u, v) + .01, np.arctan2(v, u)
    arm = (.5 + .5 * np.cos(2 * th - 4.2 * np.log(r + 1.2) + TAU * t)) ** 2.2
    dust = noise(u / 2.4 + 20, v / 2.4 + 20, 40, 40, 192)
    m = arm * np.exp(-r / 13) * (.7 + .6 * dust) * 1.7
    img = mix(img, ramp(np.clip(r / 23, 0, 1), 'fff0d0', 'ff9ad8', '8a5cff', '2f7bff', '1a3cb0'), np.clip(m, 0, 1))
    img = mix(img, [255, 244, 214], np.clip(np.exp(-(r / 4.4) ** 2) * 1.1, 0, 1))
    img = glow(img, [90, 50, 110], np.exp(-r / 9) * .7)
    q = np.random.default_rng(193)
    for _ in range(26):
        rr, k, p = 4 + 17 * q.random(), q.random(), q.integers(0, 2)
        ang = (4.2 * math.log(rr + 1.2) - TAU * t) / 2 + math.pi * p + (k - .5) * .5
        uu, vv = rr * math.cos(ang), rr * math.sin(ang) / 1.25
        put(img, 19.5 + uu * math.cos(a) - vv * math.sin(a), 31 + (uu * math.sin(a) + vv * math.cos(a)) / .82, [235, 240, 255], .85)
    return img
def plasma(t):
    img = ramp(Y / H, '0a0618', '170b30', '0a0618')
    cx, cy, R = 19.5, 30, 17
    d = np.hypot(X - cx, Y - cy)
    img = mix(img, ramp(np.clip(d / R, 0, 1), '3a1470', '1d0a45', '0d0626'), smooth(R + .7, R - .3, d))
    f = int(round(t * N)) % N
    for i in range(7):
        base = i / 7 * TAU + .5 * math.sin(TAU * (t + i / 7))
        r = np.random.default_rng(2000 + i * 31 + f // 2)
        px, py = cx, cy
        for k in range(1, 7):
            rr = R * k / 6
            th = base + (0 if k == 6 else (r.random() - .5) * .75)
            nx, ny = cx + rr * math.cos(th), cy + rr * math.sin(th)
            s = seg(px, py, nx, ny)
            img = glow(img, [120, 40, 200] if i % 2 else [30, 90, 220], np.exp(-s / 1.5) * .5 * (d < R))
            img = mix(img, [245, 215, 255] if i % 2 else [205, 240, 255], np.exp(-(s / .62) ** 2) * (d < R) * .95)
            px, py = nx, ny
        img = glow(img, [160, 100, 200], np.exp(-np.hypot(X - px, Y - py) / 1.8) * .8)
    img = glow(img, [255, 190, 255], np.exp(-(d / 3.3) ** 2) * (.9 + .1 * math.sin(TAU * 3 * t)))
    img = mix(img, [190, 150, 255], np.exp(-((d - R) / .8) ** 2) * .8)
    img = mix(img, [255, 255, 255], np.exp(-(np.hypot(X - cx + 8, (Y - cy + 10) * 1.3) / 2.6) ** 2) * .45)
    img[(Y > 49) & (np.abs(X - cx) < 5 + (Y - 49) * .55)] = [38, 28, 60]
    img[(Y > 48.5) & (Y < 50.5) & (np.abs(X - cx) < 7)] = [120, 95, 170]
    sparks(img, t, 8, 203, [190, 140, 255])
    return img
def toxic(t):
    img = ramp(Y / H, '04120a', '0a2a12', '10401a')
    n = drift(t, 0, 1, 211, 9)
    img = mix(img, [40, 110, 30], steps(smooth(.45, .8, n), 5) * .55)
    r = np.random.default_rng(212)
    drip = 9 + 3 * np.sin(X / 3.1) + 0 * X
    for i in range(6):
        x, ln, p = 3 + i * 6.8, 6 + 11 * r.random(), r.random()
        e = ln * (.75 + .25 * math.sin(TAU * (t + p)))
        drip = np.maximum(drip, (10 + e) * (np.abs(X - x) < 2) + (9 + e) * ((np.abs(X - x) >= 2) & (np.abs(X - x) < 2.8)))
    slime = Y < drip
    img = np.where(slime[..., None], ramp(np.clip(Y / 28, 0, 1), '2f9e12', '6ee01c', 'b8ff3a'), img)
    img = mix(img, [225, 255, 150], (np.abs(Y - drip + 1) < 1) * .8)
    pool = 47 + 1.6 * np.sin(TAU * (X / 20 + t)) + .9 * np.sin(TAU * (X / 10 - 2 * t))
    img = np.where((Y > pool)[..., None], ramp((Y - 47) / 17, 'a8ff2e', '54c814', '1c6a10'), img)
    img = mix(img, [235, 255, 170], np.exp(-((Y - pool) / 1.0) ** 2) * .9)
    img = glow(img, [30, 70, 5], np.exp(-np.clip(pool - Y, 0, 99) / 9) * .8 * (Y < pool))
    for _ in range(9):
        x, p, s = 4 + 32 * r.random(), r.random(), 1.2 + 2 * r.random()
        k = (t + p) % 1
        d = np.hypot(X - x - 1.5 * math.sin(TAU * (k + p)), Y - (62 - 40 * k))
        a = min(1, (1 - k) * 4)
        img = mix(img, [205, 255, 110], np.exp(-((d - s) / .7) ** 2) * .9 * a)
        img = mix(img, [140, 235, 50], (d < s) * .3 * a)
        put(img, x - s * .4 + -1.5 * -math.sin(TAU * (k + p)), 62 - 40 * k - s * .4, [255, 255, 235], a)
    return img
def solar(t):
    img = ramp(Y / H, '0a0410', '1a0714', '0a0410')
    stars(img, t, 22, 221, big=.05)
    cx, cy = 19.5, 31
    d, th = np.hypot(X - cx, Y - cy), np.arctan2(Y - cy, X - cx)
    ray = .55 + .25 * np.sin(9 * th + TAU * t) + .2 * np.sin(5 * th - TAU * 2 * t)
    img = glow(img, [255, 110, 20], np.exp(-np.clip(d - 11, 0, 99) / (3 + 5.5 * ray)) * .95)
    img = glow(img, [120, 60, 10], np.exp(-np.clip(d - 11, 0, 99) / 2.2))
    q = np.random.default_rng(222)
    for i in range(3): # arcs that leave the sun and fall back
        a0, k = q.random() * TAU, (t + i / 3) % 1
        size = 3 + 6 * math.sin(math.pi * k)
        ex, ey = cx + 11.5 * math.cos(a0 + i * 2), cy + 11.5 * math.sin(a0 + i * 2)
        e = np.abs(np.hypot(X - ex, Y - ey) - size)
        img = mix(img, [255, 190, 80], np.exp(-(e / .9) ** 2) * math.sin(math.pi * k) * .9 * (d > 11))
    sx = (X - cx) / 11.8; sy = (Y - cy) / 11.8
    z = np.sqrt(np.clip(1 - sx ** 2 - sy ** 2, .01, 1))
    lon = np.arctan2(sx, z) / math.pi * 8
    g = fbm(lon + 8 * t, sy * 4 + 6, 8, 12, 223, 3)
    img = np.where((d < 11.8)[..., None], ramp(steps(np.clip(g * 1.5 - .3 + .22 * z, 0, 1), 9), 'b3260a', 'f0640c', 'ffb02a', 'ffe77a', 'fffbe0'), img)
    img = mix(img, [255, 246, 190], np.exp(-((d - 11.6) / .9) ** 2) * .85)
    sparks(img, t, 8, 224, [255, 170, 70])
    return img
def soul(t):
    v = fbm(X / 7, Y / 10 + 8 * t, 6, 8, 231, 4) * 1.25 + np.abs(Y - 40) / -70 + .1
    img = ramp(steps(np.clip(v * 1.15 - .1, 0, 1), 10), '020608', '04222a', '086070', '10b5b5', '8dfff0')
    img = img * (.45 + .4 * smooth(4, 20, np.abs(X - 19.5)))[..., None]
    bob = 1.3 * math.sin(TAU * t)
    cx, cy = 19.5, 27 + bob
    dx, dy = np.abs(X - cx), Y - cy
    head = (np.hypot(dx / 11.2, dy / 10.8) < 1) & (dy < 7)
    jaw = (dx < 7 - np.clip(dy - 8, 0, 9) * .35) & (dy >= 5) & (dy < 15)
    skull = head | jaw
    from_ = np.hypot(dx / 11, (dy - 1) / 13)
    img = glow(img, [20, 170, 170], np.exp(-np.clip(from_ - .9, 0, 9) * 4.5) * .85)
    img = np.where(skull[..., None], ramp(np.clip((dy + 11) / 27, 0, 1), 'f4fffb', 'cfeee8', '7fb8b4'), img)
    eye = np.hypot((dx - 4.7) / 3.5, (dy - 1 + dx * .12) / 3.3)
    fl = .8 + .2 * math.sin(TAU * 3 * t)
    img = np.where((eye < 1)[..., None], np.array([3, 18, 22.]), img)
    img = mix(img, [80, 255, 235], np.exp(-(np.hypot(dx - 4.7, dy - 1.2) / 1.7) ** 2) * fl * (eye < 1.2))
    img[(dx < 1.7 - np.abs(dy - 6.4) * .45) & (np.abs(dy - 6.4) < 2.4)] = [3, 18, 22]
    teeth = (dy > 9.4) & (dy < 14) & (dx < 6.2)
    img = np.where((teeth & ((np.floor(X - cx + 20.5) % 3) == 0))[..., None], np.array([20, 60, 62.]), img)
    img[(np.abs(dy - 11.6) < .55) & (dx < 6)] = [12, 44, 48]
    for i in range(5): # flames of the soul below it
        x = 8 + i * 5.8
        ln = 12 + 4 * math.sin(TAU * (t + i / 5))
        k = np.clip((Y - (63 - ln)) / ln, 0, 1)
        img = mix(img, ramp(k, 'b8fff4', '1fd0c8', '0a5a66'), smooth(3.4 * k, 2.2 * k, np.abs(X - x - 1.3 * np.sin(TAU * (k + t + i / 3)) * (1 - k))) * (Y > 63 - ln))
    sparks(img, t, 14, 232, [140, 255, 240])
    return img
def crystal(t):
    img = ramp(Y / H, '0b0720', '1d1046', '2b1860')
    img = glow(img, [60, 20, 110], np.exp(-np.hypot(X - 19.5, (Y - 40) * .6) / 14))
    def gem(cx, base, w, h, tilt, c, ph):
        nonlocal img
        top = base - h
        lean = lambda y: tilt * (base - y) / h
        L = [(cx - w * .75, base), (cx - w + lean(top + h * .3), top + h * .3), (cx + lean(top), top), (cx + lean(top), base)]
        R_ = [(cx + w * .75, base), (cx + w + lean(top + h * .3), top + h * .3), (cx + lean(top), top), (cx + lean(top) * .15, base)]
        M = [(cx - w * .32, base), (cx - w * .36 + lean(top + h * .36), top + h * .36), (cx + lean(top), top), (cx + w * .36 + lean(top + h * .36), top + h * .36), (cx + w * .32, base)]
        a, b, m = hexes(*c)
        shine = .8 + .2 * math.sin(TAU * (t + ph))
        shade = (.55 + .45 * np.clip((base - Y) / h, 0, 1))[..., None]
        img = mix(img, np.broadcast_to(a, (H, W, 3)) * shade, inside(L))
        img = mix(img, np.broadcast_to(b, (H, W, 3)) * shade, inside(R_))
        img = mix(img, np.broadcast_to(m, (H, W, 3)) * shade * shine, inside(M))
        img = mix(img, [255, 255, 255], np.exp(-((X + Y * .7 - ((t + ph) % 1) * 130 + 20) / 1.8) ** 2) * .8 * np.clip(inside(L) + inside(R_) + inside(M), 0, 1))
    P, C, K = ('7a3df0', '4a1fb0', 'c9a4ff'), ('22b8e8', '0f6fb8', 'b0f4ff'), ('e84ac0', '9a1f8a', 'ffc0ee')
    gem(6, 60, 5, 26, -3, C, .1); gem(34, 60, 5, 30, 3, K, .6); gem(12, 62, 5.5, 36, -2, K, .35); gem(28, 62, 5.5, 34, 3, C, .8)
    gem(20, 63, 7.5, 50, 0, P, 0); gem(3, 64, 4, 14, -2, P, .5); gem(37, 64, 4, 15, 2, P, .2); gem(15, 64, 3.5, 15, -1, C, .7); gem(26, 64, 3.5, 13, 1, K, .4)
    stars(img, t, 16, 241, 0, 34, .5)
    return img
def portal(t):
    cx, cy = 19.5, 31
    dx, dy = (X - cx), (Y - cy) * .66
    r, th = np.hypot(dx, dy), np.arctan2(dy, dx)
    stone = ramp(steps(fbm(X / 4, Y / 4, 10, 16, 251), 5), '141220', '231f38', '35304f')
    seam = ((Y % 8 < 1) | (((X + 5 * (np.floor(Y / 8) % 2)) % 10) < 1))
    img = np.where(seam[..., None], stone * .5, stone)
    img = glow(img, [20, 120, 150], np.exp(-np.clip(r - 16, 0, 99) / 3) * .7)
    s = .5 + .5 * np.sin(3 * th + 11 * np.log(r + 2) + TAU * t * 1)
    s2 = .5 + .5 * np.sin(2 * th + 7 * np.log(r + 2) + TAU * t * 2 + 1)
    c = ramp(steps(np.clip(s * .65 + s2 * .35, 0, 1), 9), '04142e', '0b4a8a', '16b4d8', 'a4fbff')
    c = mix(c, [2, 6, 22], np.exp(-(r / 4) ** 2) * .92)
    img = np.where((r < 16)[..., None], c, img)
    img = mix(img, [210, 255, 255], np.exp(-((r - 16) / 1) ** 2) * .95)
    q = np.random.default_rng(252)
    for _ in range(16):
        k, a0 = (q.random() + t) % 1, q.random() * TAU
        rr = 16 * (1 - k)
        put(img, cx + rr * math.cos(a0 + 3 * k), cy + rr * math.sin(a0 + 3 * k) / .66, [235, 255, 255], .9 * min(1, 3 * (1 - k)))
    return img
def heart(t):
    img = ramp(Y / H, '14031a', '2c0630', '14031a')
    beat = math.exp(-((t % .5) / .09) ** 2) + .55 * math.exp(-(((t - .17) % .5) / .07) ** 2)
    def dist(s): # below 0 inside
        q = np.linspace(0, TAU, 160, endpoint=False)
        hx, hy = 19.5 + s * np.sin(q) ** 3 * 1.02, 28.5 - s * (13 * np.cos(q) - 5 * np.cos(2 * q) - 2 * np.cos(3 * q) - np.cos(4 * q)) / 15.5
        d = np.min(np.hypot(X[..., None] - hx, Y[..., None] - hy), axis=2)
        return np.where(inside(list(zip(hx, hy))) > .5, -d, d)
    for i in range(3):
        k = (t * 2 + i / 3) % 1 if i < 2 else (t * 2 + .66) % 1
        img = glow(img, [255, 40, 130], np.exp(-(dist(14 + 10 * k) / 1.1) ** 2) * .42 * (1 - k))
    d = dist(13.5 + 1.8 * beat)
    img = glow(img, [255, 30, 120], np.exp(-np.abs(d) / 3.6) * (.6 + .3 * beat))
    img = mix(img, ramp(np.clip((Y - 17) / 26, 0, 1), 'ff6ab0', 'e01470', '6a0a4a'), (d < 0) * .55)
    img = mix(img, [255, 215, 235], np.exp(-(d / 1.05) ** 2))
    x = np.arange(W)
    e = np.zeros(W)
    for c, a, w_ in ((14, -2, 1.3), (18, 9, 1.1), (20.4, -7, 1.1), (25, 2.6, 1.8)): e += a * np.exp(-((x - c) / w_) ** 2)
    line = 54 - e * .75
    head = (t * 2 % 1) * 52
    for i in range(W - 1):
        a = max(.18, 1 - ((head - i) % 52) / 26)
        lo, hi = sorted((line[i], line[i + 1]))
        for y in range(int(lo), int(hi) + 1): put(img, i, y, [255, 130, 190], a)
    sparks(img, t, 10, 261, [255, 120, 190])
    return img
def prism(t):
    cx, cy = 19.5, 32
    r = np.hypot(X - cx, (Y - cy) * .9)
    a = np.arctan2(Y - cy, X - cx) / TAU
    hue = (r / 26 - t + .06 * np.sin(TAU * (6 * a + t))) % 1
    k = (hue[..., None] * 6 + np.array([0, 4, 2])) % 6
    rgb = np.clip(np.abs(k - 3) - 1, 0, 1)
    img = 255 * (.12 + .8 * rgb) * np.array([1, .82, 1])
    facet = .62 + .38 * steps(.5 + .5 * np.sin(TAU * (6 * a) + r / 2.6), 4)
    img = img * facet[..., None] * (1 - .35 * smooth(16, 36, r))[..., None]
    img = mix(img, [255, 255, 255], np.exp(-(r / 4.5) ** 2) * .9)
    for i in range(6):
        th = TAU * (i / 6 + t / 6)
        img = mix(img, [255, 255, 255], np.exp(-(seg(cx, cy, cx + 40 * math.cos(th), cy + 40 * math.sin(th)) / .8) ** 2) * .5 * smooth(36, 4, r))
    stars(img, t, 14, 271, big=.7)
    return img
def angel(t):
    img = ramp(Y / H, '101a44', '2f4a94', '8fa6de', 'ffe9c0')
    cx, cy, f = 19.5, 28, math.sin(TAU * t)
    n = drift(t, 1, 0, 281, 11)
    img = mix(img, [255, 240, 220], smooth(.5, .85, n) * smooth(26, 62, Y) * .8)
    for i in range(12):
        th = TAU * (i / 12 + t / 12)
        img = glow(img, [90, 70, 30], np.exp(-seg(cx, cy - 6, cx + 50 * math.cos(th), cy - 6 + 50 * math.sin(th)) / 1.5) * .4)
    img = glow(img, [130, 105, 50], np.exp(-np.hypot(X - cx, Y - cy) / 10) * (.9 + .1 * f))
    dx = np.abs(X - cx)
    for row, (n_, ln, w_, c0) in enumerate(((7, 24, 2.5, 'c9d6f5'), (6, 17, 2.3, 'e6edff'), (5, 10.5, 2.2, 'ffffff'))):
        for i in range(n_):
            k = i / (n_ - 1)
            a = math.radians(84 - 122 * k - 7 * f * (1 - .3 * k))
            l = ln * (.72 + .28 * math.sin(math.pi * (k * .75 + .25)))
            ax, ay = 2.2 + 3.5 * k, cy + 1 - 5 * k
            ex, ey = ax + math.cos(a) * l * .8, ay + math.sin(a) * l
            q = np.clip(((dx - ax) * (ex - ax) + (Y - ay) * (ey - ay)) / ((ex - ax) ** 2 + (ey - ay) ** 2), 0, 1)
            d = np.hypot(dx - ax - q * (ex - ax), Y - ay - q * (ey - ay))
            wd = w_ * (.55 + .6 * q) * (1 - .5 * smooth(.85, 1, q))
            img = mix(img, hexes('7f90c8')[0], smooth(wd + .7, wd, d) * .75)
            img = mix(img, hexes(c0)[0] * (1 - .12 * q)[..., None] if False else np.broadcast_to(hexes(c0)[0], (H, W, 3)) * (1 - .14 * q)[..., None], smooth(wd - .1, wd - .8, d))
    halo = np.hypot((X - cx) / 7.5, (Y - 9 - .8 * f) / 2.6)
    img = glow(img, [170, 130, 30], np.exp(-np.abs(halo - 1) * 2.2) * .7)
    img = mix(img, [255, 240, 150], np.exp(-((halo - 1) / .24) ** 2))
    sparks(img, t, 12, 282, [255, 245, 190], up=-1)
    return img
def arcane(t):
    img = ramp(Y / H, '0a0a1e', '141036', '0a0a1e')
    n = drift(t, 0, 0, 291)
    img = mix(img, [50, 30, 110], smooth(.4, .8, n) * .5)
    cx, cy = 19.5, 31
    dx, dy = X - cx, Y - cy
    r, th = np.hypot(dx, dy), np.arctan2(dy, dx) / TAU
    ink = np.zeros((H, W))
    def ring(R, w_=.62): return np.exp(-((r - R) / w_) ** 2)
    ink = np.maximum.reduce([ring(18), ring(14.2), ring(5.4)])
    tick = (np.abs(((th * 24 + t) % 1) - .5) < .22) & (r > 15.2) & (r < 17)
    ink = np.maximum(ink, tick * .85)
    def star(n_, R, turn, step):
        nonlocal ink
        p = [(cx + R * math.cos(TAU * (i / n_ + turn)), cy + R * math.sin(TAU * (i / n_ + turn))) for i in range(n_)]
        for i in range(n_): ink = np.maximum(ink, np.exp(-(seg(*p[i], *p[(i + step) % n_]) / .62) ** 2) * .95)
        return p
    star(3, 14, t / 3, 1); star(3, 14, t / 3 + .5, 1)
    for i in range(6):
        a = TAU * (i / 6 - t / 6)
        ink = np.maximum(ink, np.exp(-((np.hypot(X - cx - 18 * math.cos(a), Y - cy - 18 * math.sin(a)) - 2) / .6) ** 2))
    c = ramp(.5 + .5 * np.sin(TAU * (th + t + r / 40)), '7c5cff', '38e0ff', 'ffd36a')
    img = glow(img, [70, 60, 160], np.exp(-np.abs(r - 15) / 6) * .55)
    img = mix(img, c * .55 + 255 * .45, np.clip(ink, 0, 1))
    img = glow(img, [200, 180, 255], np.exp(-(r / 2.8) ** 2) * (.8 + .2 * math.sin(TAU * 2 * t)))
    q = np.random.default_rng(292)
    for i in range(10): # little signs that float up
        x, y = q.integers(2, W - 5), q.random() * H
        yy, bits = (y - H * t) % H, q.integers(0, 2, (4, 3))
        a = .75 * math.sin(math.pi * yy / H) * (1 if abs(yy - cy) > 19 else .25)
        for gy in range(4):
            for gx in range(3):
                if bits[gy, gx]: put(img, x + gx, yy + gy, [165, 140, 255], a)
    return img

def koi(t):
    img = ramp(Y / H, '0f5c66', '0c4553', '08303f')
    c = np.sin(TAU * (X / 20 + t)) + np.sin(TAU * (X / 40 * 3 + Y / 16 - t)) + np.sin(TAU * (Y / 12 + X / 40 + t))
    img = mix(img, [120, 215, 205], np.exp(-(c / .22) ** 2) * .28)
    def fish(ph, R, sx, sy, d, spots, white='fff8f0'):
        nonlocal img
        for part in range(17, -1, -1):
            a = TAU * (d * t + ph) - d * part * .085
            wag = math.sin(TAU * (3 * t) - part * .5) * part * .09
            x, y = sx + (R + wag) * math.cos(a), sy + (R * 1.25 + wag) * math.sin(a)
            wd = (2.2 + .6 * part) if part < 3 else 3.5 - (part - 3) * .24 if part < 14 else 1.1 + (part - 14) * .45
            col = hexes(spots if part in (1, 2, 6, 7, 8, 12) else white)[0]
            if part >= 14: col = hexes('ffc9a8')[0]
            m = smooth(wd, wd - 1, np.hypot(X - x, Y - y))
            shadow = smooth(wd + .6, wd - 1, np.hypot(X - x - 2, Y - y - 2.5))
            img = mix(img, [5, 30, 42], shadow * .13)
            img = mix(img, col, m)
            if part == 1:
                for s in (-1.7, 1.7): put(img, x + s * math.cos(a), y + s * math.sin(a), [20, 16, 24])
    fish(0, 12, 19.5, 33, 1, 'f0501e'); fish(.5, 12, 19.5, 33, 1, 'f59a1a')
    for x, y, r_, ph in ((6, 9, 6.5, 0), (34, 14, 5, .3), (33, 57, 7, .6), (5, 56, 4.5, .8)):
        x += .6 * math.sin(TAU * (t + ph))
        d, a = np.hypot(X - x, Y - y), np.arctan2(Y - y, X - x)
        pad = (d < r_) & (np.abs(a - .8 - ph * 5 + 2) > .28)
        img = np.where(pad[..., None], ramp(np.clip(d / r_, 0, 1), '7ed069', '4aa84e', '2f8a45') * (.9 + .1 * np.cos(8 * a))[..., None], img)
    for x, y in ((8, 8), (32, 56)):
        for i in range(8):
            a = TAU * i / 8
            img = mix(img, [255, 170, 205] if i % 2 else [255, 215, 232], smooth(1.7, .8, np.hypot(X - x - 2.2 * math.cos(a), Y - y - 2.2 * math.sin(a))))
        img = mix(img, [255, 225, 110], smooth(1.6, .8, np.hypot(X - x, Y - y)))
    return img
def city(t):
    img = ramp(Y / 46, '070a24', '1d1450', '5a1f7a', 'e0468a')
    stars(img, t, 16, 311, 0, 20, .1)
    img = mix(img, [255, 225, 240], smooth(6.4, 5.4, np.hypot(X - 29, Y - 13)))
    r = np.random.default_rng(312)
    f = int(round(t * N)) % N
    for layer, (col, lo, hi, w0) in enumerate((('341a63', 20, 32, 5), ('1b1242', 27, 42, 6), ('0c0a26', 36, 49, 8))):
        x = -int(r.integers(0, 3))
        while x < W:
            w_, top = w0 + int(r.integers(0, 4)), int(r.integers(lo, hi))
            img[top:56, max(0, x):x + w_] = hexes(col)[0]
            if layer:
                for wy in range(top + 2, 54, 3):
                    for wx in range(x + 1, x + w_ - 1, 2):
                        k, p = r.random(), r.integers(0, N)
                        if 0 <= wx < W and k < .55 and not (k < .1 and (f - p) % N < 8): put(img, wx, wy, [(255, 214, 120), (110, 235, 255), (255, 130, 210)][int(k * 40) % 3], .95 if layer == 2 else .6)
            if r.random() < .5:
                mid = x + w_ // 2
                for a in range(1, 5): put(img, mid, top - a, hexes(col)[0])
                put(img, mid, top - 5, [255, 60, 80], 1 if (f // 6 + x) % 2 else .25)
            x += w_ + int(r.integers(0, 2))
    img[56:] = [14, 10, 30]
    for y, d, c in ((58, 1, [255, 90, 110]), (61, -1, [255, 245, 200])):
        for i in range(4):
            x = (i * 13 + d * 52 * t + 3 * y) % 52 - 6
            for k in range(6): put(img, x - d * k, y, c, 1 - k / 6)
    sx = 24 + 1 * 0
    if True: # a sign that flickers
        on = 0.35 if f in (7, 9) else 1
        img[38:49, 4:9] = [20, 10, 36]
        for y in range(39, 48): put(img, 4, y, [80, 255, 240], on); put(img, 8, y, [80, 255, 240], on)
        for y in (38, 48):
            for x in range(4, 9): put(img, x, y, [80, 255, 240], on)
        for y, xs in ((40, (5, 6, 7)), (41, (5,)), (42, (5,)), (43, (5, 6)), (44, (5,)), (45, (5,)), (46, (5, 6, 7))):
            for x in xs: put(img, x, y, [255, 90, 190], on)
    return img
def lavalamp(t):
    img = ramp(Y / H, '3a0a5e', '8a1470', 'e0405a', 'ff9a3a')
    v = np.zeros((H, W))
    r = np.random.default_rng(321)
    for i in range(9):
        p, s, x = r.random(), 3 + 3.2 * r.random(), 6 + 28 * r.random()
        y = 32 + 30 * math.sin(TAU * (t + p))
        x += 4 * math.sin(TAU * (t + p * 3))
        v += s * s / ((X - x) ** 2 + ((Y - y) * .85) ** 2 + 1)
    v += 9 / ((Y - 68) ** 2 / 6 + 1) + 6 / ((Y + 4) ** 2 / 6 + 1)
    v *= .62
    blob = smooth(.92, 1.08, v)
    c = ramp(np.clip((v - 1) / 1.5, 0, 1), 'ffb52e', 'ffd84a', 'fff6b0')
    c = mix(c, ramp(Y / H, 'ff5fa8', 'ff8a5a', 'ffd84a'), .45)
    img = mix(glow(img, [120, 40, 20], np.clip(v - .35, 0, .65)), c, blob)
    img = mix(img, [255, 255, 235], np.exp(-((v - 1.06) / .07) ** 2) * .5)
    img = mix(img, [255, 255, 255], np.exp(-((X - 5) / 1.4) ** 2) * .22)
    return img * (1 - .25 * smooth(14, 20, np.abs(X - 19.5)))[..., None]
def fireworks(t):
    img = ramp(Y / H, '050616', '0c1036', '1c1a50')
    stars(img, t, 14, 331, 0, 40, .05)
    r = np.random.default_rng(332)
    for i, (x, y, c, c2, R) in enumerate(((12, 15, 'ff5a7a', 'ffd0a0', 12), (28, 25, '5ad8ff', 'd8f8ff', 13), (11, 37, 'ffd23f', 'fff6c0', 11), (30, 9, 'b06aff', 'f0d0ff', 9), (22, 42, '6aff9a', 'e0ffe8', 9))):
        k = (t + i * .2) % 1
        if k < .22:
            q = k / .22
            yy = 58 - (58 - y) * (1 - (1 - q) ** 2)
            for j in range(5): put(img, x + .4 * math.sin(j + q * 9), yy + j, [255, 220, 170], 1 - j / 5)
            continue
        q = (k - .22) / .78
        reach, fade = R * (1 - (1 - q) ** 3), (1 - q) ** 1.1
        img = glow(img, hexes(c)[0] * .7, np.exp(-np.hypot(X - x, Y - y) / (3 + reach * .5)) * max(0, 1 - q * 2.2))
        for ring, n_ in ((1, 16), (.62, 10), (.3, 6)):
            for j in range(n_):
                a = TAU * (j + ring) / n_
                for b in range(4):
                    rr = reach * ring * (1 - b * .11)
                    put(img, x + rr * math.cos(a), y + rr * math.sin(a) + 5 * q * q, hexes(c2 if b == 0 else c)[0], fade * (1 - b * .24) * (1 if q < .55 or r.random() < .7 else .3))
    img[Y > 57 + 2 * np.sin(X / 5) + 1.2 * np.sin(X / 2.1)] = [6, 6, 18]
    for x in range(1, W, 5): put(img, x, 60 + (x * 7) % 3, [255, 200, 110], .8)
    return img
def moonsea(t):
    img = ramp(Y / 34, '05081f', '122056', '3a4f9a', '8f8fd0')
    stars(img, t, 26, 341, 0, 26, .15)
    img = glow(img, [80, 80, 110], np.exp(-np.hypot(X - 20, Y - 20) / 9) * .9)
    m = np.hypot(X - 20, Y - 20)
    img = mix(img, ramp(noise(X / 3, Y / 3, 14, 22, 342), 'fffdf0', 'f0ecd8', 'cfcbc4'), smooth(9.6, 8.6, m))
    n = noise(X / 9 + 8 * t, Y / 2.5, 8, 26, 343)
    for cx, cy, cr in ((17, 17, 1.8), (23, 22, 2.4), (22, 15, 1.2), (16, 23, 1.4)): img = mix(img, [206, 202, 200], oval(cx, cy, cr, cr, .3) * .8)
    img = mix(img, [150, 160, 215], smooth(.5, .85, n) * np.exp(-((Y - 27) / 3.5) ** 2) * .7)
    sea = Y >= 34
    img = np.where(sea[..., None], ramp((Y - 34) / 30, '3b4f9c', '16296a', '081238'), img)
    wide = 3 + (Y - 34) * .28
    gl = .5 + .5 * np.sin(Y * 2.1 + 2.5 * np.sin(X / 3 + TAU * t) + TAU * t)
    img = mix(img, [255, 250, 225], sea * np.exp(-((X - 20) / np.maximum(wide, 1)) ** 2) * steps(gl, 4) * .9)
    for i, (y, a, c) in enumerate(((43, 1.4, '2c4390'), (50, 2, '1d3178'), (57, 2.6, '11225c'))):
        d = 1 if i % 2 else -1
        w_ = y + a * np.sin(TAU * (X / 20 + d * t + i * .3)) + .5 * a * np.sin(TAU * (X / 10 - d * t + i * .7))
        img = mix(img, np.broadcast_to(hexes(c)[0], (H, W, 3)), (Y > w_) * .62)
        img = mix(img, [205, 220, 255], np.exp(-((Y - w_) / .75) ** 2) * .75)
    bx, by = 11, 40 + .9 * math.sin(TAU * t)
    img = mix(img, [24, 16, 34], inside([(bx - 6, by + 1), (bx + 6, by + 1), (bx + 4, by + 4), (bx - 4, by + 4)]))
    img = mix(img, [245, 238, 225], inside([(bx, by - 11), (bx, by), (bx + 5.5, by)]))
    img = mix(img, [215, 205, 205], inside([(bx - 1, by - 9), (bx - 1, by), (bx - 5, by)]))
    return img

def oval(x, y, rx, ry, soft=.12): return smooth(1 + soft, 1 - soft, np.hypot((X - x) / rx, (Y - y) / ry))
def waterfall(t):
    img = ramp(Y / 22, '7fd4ff', 'c9f0ff', 'eafcff')
    rock = ramp(steps(fbm(X / 4, Y / 5, 10, 13, 401), 6), '2a3b34', '43584a', '66785c')
    side = np.abs(X - 19.5) - 8.5 - 2.5 * noise(X * 0 + 1, Y / 5, 4, 13, 402)
    img = np.where(((Y > 12) & (side > 0))[..., None], rock, img)
    flow = noise(X / 1.6, Y / 6 - 11 * t * 1.0, 25, 11, 403) * .6 + noise(X / 3, Y / 8 - 8 * t, 14, 8, 404) * .4
    img = np.where(((Y > 12) & (side <= 0))[..., None], ramp(steps(flow, 6), '2a86c9', '5cc0ee', 'b9ecff', 'ffffff'), img)
    grass = 12 + 1.5 * np.sin(X / 2.2) + 2 * noise(X / 2, Y * 0, 20, 2, 405)
    img = np.where(((np.abs(Y - grass) < 2.6) & (side > -1))[..., None], ramp(noise(X, Y, 40, 64, 406), '2f8f3a', '7ed957'), img)
    pool = Y > 51
    wave = .5 + .5 * np.sin(Y * 2 + 2 * np.sin(X / 4 + TAU * t) - TAU * t)
    img = np.where(pool[..., None], ramp(steps(wave, 4), '1d6fae', '2e93cf', '6fd0f0'), img)
    foam = noise(X / 3 + 2 * np.sin(TAU * t), Y / 3 + 2 * np.cos(TAU * t), 14, 22, 407)
    img = mix(img, [255, 255, 255], np.exp(-((Y - 50) / 5) ** 2) * np.exp(-((X - 19.5) / 13) ** 2) * smooth(.2, .7, foam))
    for i, c in enumerate(('ff6a6a', 'ffd86a', '7aff9a', '6ab8ff', 'c08aff')):
        img = mix(img, hexes(c)[0], np.exp(-((np.hypot(X - 20, Y - 52) - 21 + i * 1.3) / .8) ** 2) * (Y < 50) * (.28 + .1 * math.sin(TAU * t)))
    return img
def volcano(t):
    img = ramp(Y / 50, '12060f', '3a0f1a', '8a2414', 'e0601a')
    n = drift(t, 1, 0, 411, 9)
    img = mix(img, [40, 18, 26], smooth(.42, .7, n) * smooth(34, 4, Y) * .9)
    img = glow(img, [255, 110, 30], np.exp(-np.hypot((X - 20) / 9, (Y - 27) / 11)) * (.75 + .2 * math.sin(TAU * 2 * t)))
    r = np.random.default_rng(412)
    for i in range(30):
        q = (t * (1 + i % 2) + r.random()) % 1; vx = (r.random() - .5) * 34; vy = 26 + 24 * r.random()
        for b in range(3):
            k = max(0, q - b * .03)
            put(img, 20 + vx * k, 29 - vy * k * 1.6 + 48 * k * k, [255, 230 - 60 * b - 90 * q, 120 - 100 * q], (1 - q * .6) * (1 - b * .3))
    top = 28 + 1.2 * np.sin(X * 1.7)
    m = (Y > top) & (np.abs(X - 20) < 4.5 + (Y - 28) * .62 + 1.2 * noise(X / 2, Y / 3, 20, 22, 413))
    img = np.where(m[..., None], ramp(steps(fbm(X / 4, Y / 4, 10, 16, 414), 5), '1a0f16', '2e1a20', '4a2a28'), img)
    for x0, s, w in ((20, 0, 2.0), (16, -.32, 1.3), (24, .36, 1.4)):
        cx = x0 + (Y - 28) * s + 1.6 * np.sin(Y / 3.5 + x0)
        hot = .5 + .5 * np.sin(TAU * (Y / 12 - 2 * t + x0 / 7))
        img = np.where((m & (np.abs(X - cx) < w))[..., None], ramp(steps(hot, 5), 'c2280a', 'ff7a14', 'ffd24a', 'fff2b0'), img)
        img = glow(img, [120, 30, 0], np.exp(-np.abs(X - cx) / 2) * m * .7)
    return img
def jellyfish(t):
    img = ramp(Y / H, '0a2a5e', '0a1a4a', '060a28')
    img = glow(img, [30, 70, 110], smooth(.5, .8, drift(t, 0, 0, 421)) * smooth(40, 0, Y))
    sparks(img, t, 14, 422, [140, 220, 255], 1, .5)
    for x, y, s, p, c, c2 in ((14, 17, 9, 0, 'ff6ad5', 'ffd0f5'), (29, 37, 6.5, .4, '6a8aff', 'd0e0ff'), (11, 50, 4.5, .7, '5affd8', 'd8fff5')):
        beat = math.sin(TAU * (2 * t + p)); y = y - 1.6 * beat; rx, ry = s * (1 - .1 * beat), s * (.8 + .1 * beat)
        img = glow(img, hexes(c)[0] * .55, np.exp(-np.hypot(X - x, Y - y) / s))
        for j in range(5):
            u = (j - 2) / 2.3
            for k in range(int(s * 2.4)):
                put(img, x + u * rx * .8 + 1.6 * math.sin(k / 2.6 - TAU * 2 * t + j), y + 1 + k, hexes(c if j % 2 else c2)[0], .75 * (1 - k / (s * 2.4)))
        bell = oval(x, y, rx, ry) * (Y < y + 1.6 + .8 * np.sin(X * 2))
        img = mix(img, ramp(np.clip((y - Y) / ry * .7 + .3, 0, 1), c, c, c2), bell * .85)
        img = mix(img, [255, 255, 255], oval(x - rx * .35, y - ry * .5, rx * .25, ry * .2, .5) * .7)
    return img
def autumn(t):
    img = ramp(Y / H, 'ffd98a', 'ffb05a', 'e8703a', '7a2f2a')
    img = glow(img, [90, 70, 30], np.exp(-np.hypot(X - 28, Y - 14) / 8)); img = mix(img, [255, 248, 210], oval(28, 14, 5, 5))
    hill = 47 + 3 * np.sin(X / 8); img = np.where((Y > hill)[..., None], ramp(noise(X / 2, Y / 2, 20, 32, 431), '8a3a1e', 'c2602a'), img)
    trunk = np.abs(X - 9 - 1.5 * np.sin(Y / 9)) < 1.6 + smooth(44, 58, Y) * 2.5
    img = np.where((trunk & (Y > 16) & (Y < 57))[..., None], hexes('4a2418')[0], img)
    for a in range(12): put(img, 10 + a, 30 - a * .7, [74, 36, 24])
    sway = .7 * np.sin(TAU * t + Y / 6)
    leaf = noise((X + sway) / 2, Y / 2, 21, 32, 432)
    crown = np.maximum.reduce([oval(x + .7 * math.sin(TAU * t), y, a, b) for x, y, a, b in ((7, 12, 12, 9), (19, 20, 8, 5), (2, 22, 7, 6))])
    img = mix(img, ramp(steps(leaf, 6), 'a8281a', 'e0501e', 'ff8a2a', 'ffc84a'), crown * (leaf > .22))
    r = np.random.default_rng(433)
    for i in range(20):
        x, y, p = r.random() * W, r.random() * H, r.random(); k = 1 + i % 2
        c = hexes(('ffcf4a', 'ff8a2a', 'e0401e')[i % 3])[0]; yy = (y + H * k * t) % H; xx = (x + 5 * math.sin(TAU * (t * k + p))) % W
        turn = math.sin(TAU * (3 * t + p)) > 0
        for dx, dy in (((0, 0), (1, 0), (0, 1)) if turn else ((0, 0), (1, 1), (1, 0))): put(img, xx + dx, yy + dy, c)
    return img
def ufo(t):
    img = ramp(Y / H, '060818', '0f1540', '233a5e'); stars(img, t, 30, 441, 0, 44)
    x, y = 20 + 3.5 * math.sin(TAU * t), 17 + 1.3 * math.sin(TAU * 2 * t)
    beam = smooth(3 + (Y - y) * .28 + 1, 3 + (Y - y) * .28 - 1, np.abs(X - x)) * (Y > y + 2) * (Y < 57)
    img = mix(img, [140, 255, 190], beam * (.32 + .16 * np.sin(TAU * (Y / 7 + 2 * t))))
    ground = 54 + 1.5 * np.sin(X / 5); img = np.where((Y > ground)[..., None], ramp(noise(X, Y / 2, 40, 32, 442), '0f2e20', '1d5230'), img)
    img = mix(img, [160, 255, 190], oval(x, 57, 9, 3, .5) * .55)
    q = (1 - math.cos(TAU * t)) / 2; cx, cy = x + math.sin(TAU * 2 * t), 50 - 19 * q # a cow on its way up
    for dy, row in enumerate(('.....HH', 'WWBBWWP', 'WBBWWW.', 'WWWWBW.', 'L.L.L.L')):
        for dx, ch in enumerate(row):
            if ch != '.': put(img, cx - 3 + dx, cy - 2 + dy, {'W': [245, 245, 245], 'B': [40, 36, 44], 'H': [235, 235, 235], 'P': [255, 170, 180], 'L': [200, 200, 205]}[ch])
    img = mix(img, [150, 230, 255], oval(x, y - 3, 5, 5) * (Y < y) * .85); img = mix(img, [255, 255, 255], oval(x - 2, y - 5, 1.3, 1.1, .5))
    img = mix(img, ramp((Y - y + 3) / 6, 'e8ecf8', '9aa4c4', '4a5278'), oval(x, y, 12, 3.4))
    for i in range(6): put(img, x - 9 + i * 3.6, y + 1 - .15 * (i - 2.5) ** 2 + .5, hexes(('ff5a7a', 'ffe05a', '5affa0')[(i + int(t * 12)) % 3])[0])
    return img
def circuit(t):
    img = ramp(noise(X / 5, Y / 5, 8, 13, 451), '04140f', '07251b')
    r = np.random.default_rng(452)
    for i in range(15):
        x, y = int(r.integers(1, 39)), int(r.integers(0, 64)); path = [(x, y)]; d = (0, 1)
        for s in range(7):
            for _ in range(int(r.integers(4, 11))): x, y = (x + d[0]), (y + d[1]) % H; path.append((x, y))
            d = (0, 1) if d[0] else ((1, 0) if x < 20 else (-1, 0)) if r.random() < .7 else d
        for x, y in path: put(img, x, y, [16, 92, 66])
        head = (t * (1 + i % 2) + r.random()) % 1 * (len(path) + 12); c = hexes(('5affb0', '5ae0ff', 'e8ff6a')[i % 3])[0]
        for b in range(12):
            k = int(head) - b
            if 0 <= k < len(path): put(img, *path[k], c, 1 - b / 12)
        for x, y in (path[0], path[-1]):
            for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)): put(img, x + dx, y + dy, [220, 180, 80])
    p = .5 + .5 * math.sin(TAU * t)
    for a in range(12, 28, 3):
        for b in (20, 21, 42, 43): put(img, a, b, [220, 190, 90]); 
        for b in (9, 10, 29, 30): put(img, b, a + 12, [220, 190, 90])
    chip = (np.abs(X - 19.5) < 9) & (np.abs(Y - 31.5) < 10); img[chip] = [14, 20, 30]
    edge = chip & ((np.abs(X - 19.5) > 7.6) | (np.abs(Y - 31.5) > 8.6)); img[edge] = [58, 74, 96]
    img = glow(img, [30, 160, 110], np.exp(-np.hypot(X - 19.5, Y - 31.5) / 9) * (.3 + .6 * p))
    for y, xs in enumerate(('11111', '1....', '1111.', '1....', '1....', '11111')):
        for x, ch in enumerate(xs):
            if ch == '1':
                put(img, 17 + x, 29 + y, [150 + 100 * p, 255, 210])
    return img
def butterfly(t):
    img = ramp(Y / H, '1a0a3a', '3a1460', '14305a'); img = glow(img, [60, 30, 80], smooth(.45, .8, drift(t, 0, 0, 461)))
    sparks(img, t, 22, 462, [255, 200, 255], 1, .7)
    f = .62 + .38 * math.cos(TAU * 2 * t); y0 = 29 + 1.5 * math.sin(TAU * 2 * t)
    u = np.abs(X - 19.5) / f; v = Y - y0
    img = glow(img, [90, 50, 160], np.exp(-np.hypot(X - 19.5, v) / 13) * .8)
    up = np.hypot((u - 9) * .8 + (v + 8) * .45, (v + 8) * .9 - (u - 9) * .35) / 8.6; lo = np.hypot((u - 7) - (v - 8) * .25, (v - 8) * .85) / 6.6
    d = np.minimum(up, lo); wing = smooth(1.05, .95, d) * (u > .3)
    col = ramp(np.clip(1 - d, 0, 1), '3a6aff', '5ad0ff', 'c08aff', 'ffb0f0')
    vein = .5 + .5 * np.cos(np.arctan2(v, u + .01) * 14); col = mix(col, [30, 20, 70], (vein > .93) * .6)
    col = mix(col, [22, 12, 50], smooth(.78, .86, d)); col = mix(col, [255, 255, 255], (np.abs(d - .92) < .05) * (np.sin(np.arctan2(v, u) * 22) > .5))
    for a, b, s in ((12, -10, 2.4), (8, 9, 2)): e = np.hypot(u - a, v - b); col = mix(col, [255, 220, 90], smooth(s + .6, s, e)); col = mix(col, [40, 20, 70], smooth(s * .5 + .4, s * .5, e))
    img = mix(img, col, wing)
    img = mix(img, [24, 14, 40], oval(19.5, y0, 1.5, 10)); 
    for s in (-1, 1):
        for k in range(7): put(img, 19.5 + s * (1 + k * .6 + k * k * .05), y0 - 9 - k, [200, 170, 255])
    return img
def lighthouse(t):
    img = ramp(Y / 48, '060a20', '14204a', '35406e'); stars(img, t, 24, 471, 0, 34)
    lx, ly = 13, 18; ang = np.arctan2(Y - ly, X - lx); dist = np.hypot(X - lx, Y - ly)
    turn = math.cos(TAU * t)
    way = t * TAU; a = np.arctan2(Y - ly, X - lx); aim = -math.pi / 2 + math.sin(way) * 1.45; near = .45 + .55 * (math.cos(way) > 0) * abs(math.cos(way)) + .25 * abs(math.sin(way))
    off = np.abs((a - aim + math.pi) % TAU - math.pi); img = glow(img, [255, 232, 150], smooth(.30, .12, off) * np.exp(-dist / 40) * near * .75)
    img = glow(img, [255, 230, 140], np.exp(-dist / (3 + 3 * (1 - abs(turn)))) * .9)
    tw = 3 + (Y - 20) * .07; body = (np.abs(X - lx) < tw) & (Y > 21) & (Y < 50)
    img = np.where(body[..., None], np.where((np.floor((Y - 21) / 6) % 2 == 0)[..., None], hexes('e8443a')[0], hexes('f5f0e6')[0]) * (1 - .35 * smooth(-1, 3, X - lx))[..., None], img)
    img[20:22, 9:18] = [40, 36, 56]; img[16:20, 11:16] = [255, 246, 190]; img[14:16, 10:17] = [170, 40, 44]; put(img, 13, 13, [170, 40, 44])
    for y in (30, 41): img[y:y + 3, 13] = [60, 50, 80]
    rock = 48 + np.abs(X - 12) * .45 + 1.6 * noise(X / 2, X * 0, 20, 2, 472); img = np.where((Y > rock)[..., None], ramp(noise(X / 2, Y / 2, 20, 32, 473), '241f33', '4a4460'), img)
    for i, (y, a, c) in enumerate(((50, 1.3, '1f3a7a'), (55, 1.8, '172c62'), (60, 1.6, '0e1d46'))):
        d = 1 if i % 2 else -1; w_ = y + a * np.sin(TAU * (X / 20 + d * t + i * .3)) + .5 * a * np.sin(TAU * (X / 10 - d * t))
        img = np.where((Y > w_)[..., None], hexes(c)[0], img); img = mix(img, [190, 215, 255], np.exp(-((Y - w_) / .7) ** 2) * .7)
    return img
def torii(t):
    img = ramp(Y / 46, '2a0a2e', '8a1a3a', 'e8503a', 'ffb05a')
    img = mix(img, [255, 236, 190], oval(20, 27, 12, 12, .05)); img = glow(img, [80, 40, 10], np.exp(-np.hypot(X - 20, Y - 27) / 14))
    n = noise(X / 9 + 5 * t, Y / 2.2, 5, 29, 481); img = mix(img, [255, 190, 150], smooth(.6, .8, n) * (Y < 42) * .55)
    peak = 34 + np.abs(X - 31) * .7; img = np.where(((Y > peak) & (Y < 48))[..., None], hexes('5a1a3e')[0], img); img = np.where(((Y > peak) & (Y < 38 + np.sin(X * 2)))[..., None], hexes('f0d0d8')[0], img)
    sea = Y > 46; img = np.where(sea[..., None], ramp((Y - 46) / 18, 'c2403a', '6a1a3a', '2a0a2e'), img)
    gl = np.sin(Y * 2.2 + 2 * np.sin(X / 3 + TAU * t) + TAU * t); img = mix(img, [255, 210, 150], sea * (gl > .5) * np.exp(-((X - 20) / 10) ** 2) * .75)
    red, dark = [196, 30, 34], [40, 10, 22]
    def bar(x0, x1, y0, y1, c): img[int(y0):int(y1), int(x0):int(x1)] = c
    bar(9, 12, 22, 53, red); bar(28, 31, 22, 53, red); bar(9, 10, 22, 53, [120, 14, 26]); bar(28, 29, 22, 53, [120, 14, 26]); bar(9, 12, 50, 53, dark); bar(28, 31, 50, 53, dark)
    bar(7, 33, 26, 28, red); bar(19, 21, 21, 26, red)
    for x in range(4, 36):
        y = 18 - abs(x - 19.5) ** 2 / 110; put(img, x, y, dark); put(img, x, y + 1, dark); put(img, x, y + 2, red); put(img, x, y + 3, red)
    r = np.random.default_rng(482)
    for i in range(16):
        x, y, p = r.random() * W, r.random() * H, r.random(); yy = (y + H * t * (1 + i % 2)) % H; put(img, (x + 40 * t + 3 * math.sin(TAU * (t + p))) % W, yy, [255, 190, 205]); 
        if i % 2: put(img, (x + 40 * t + 3 * math.sin(TAU * (t + p))) % W + 1, yy, [255, 140, 170])
    return img
def meteor(t):
    img = ramp(Y / H, '04061c', '141048', '3a1a6a', '7a2a6a'); stars(img, t, 36, 491, 0, 52)
    r = np.random.default_rng(492)
    for i in range(9):
        p, x, k = r.random(), r.random() * 60 - 4, 1 + (i % 3 == 0); L = 10 + 9 * r.random(); q = (t * k + p) % 1
        hx, hy = x + 14 - 46 * q, -8 + 92 * q; c = hexes(('ffb05a', '7ad0ff', 'ff8ad0')[i % 3])[0]
        for b in range(int(L * 2)):
            f = 1 - b / (L * 2); put(img, hx + b * .25, hy - b * .5, c * f + np.array([255, 255, 255]) * (f ** 4) * .6, f)
        img = glow(img, c * .5, np.exp(-np.hypot(X - hx, Y - hy) / 2.2)); put(img, hx, hy, [255, 255, 255]); put(img, hx + 1, hy, [255, 250, 230]); put(img, hx, hy - 1, [255, 250, 230])
    a = 52 + 5 * np.abs(((X / 19 + .3) % 1) * 2 - 1); img[Y > a] = [24, 12, 46]
    pine = 57 - 5 * (1 - np.abs(((X / 5) % 1) * 2 - 1)) * (.6 + .4 * np.sin(X)); img[Y > pine] = [8, 5, 20]
    return img
def fireflies(t):
    img = ramp(Y / H, '0a2030', '12403a', '0a2a1e'); img = glow(img, [90, 120, 80], np.exp(-np.hypot(X - 20, Y - 22) / 12) * .7)
    img = glow(img, [120, 160, 110], np.exp(-np.hypot(X - 20, Y - 25) / 7) * .6)
    img = mix(img, [240, 252, 214], oval(20, 25, 6.5, 6.5)); img = mix(img, [205, 225, 180], np.maximum(oval(18, 23, 1.5, 1.5, .3), oval(22.5, 27, 2, 2, .3)) * .8)
    for i, (x, w, c) in enumerate(((8, 1.6, '12382e'), (32, 1.8, '12382e'), (12.5, 1, '1a4a3c'), (28, 1, '1a4a3c'), (2, 3, '061a16'), (38, 3, '061a16'))):
        img = np.where((np.abs(X - x - .8 * np.sin(Y / 8 + i)) < w)[..., None], hexes(c)[0], img)
    leaves = noise((X + .8 * np.sin(TAU * t + Y / 5)) / 2.5, Y / 2.5, 17, 26, 501); top = 10 - 5 * np.cos((X - 20) / 6.3)
    img = mix(img, ramp(steps(leaves, 4), '04140f', '0e3426'), smooth(top + 4, top, Y - 6 * leaves + 3))
    mist = noise(X / 10 + 4 * t, Y / 4, 4, 16, 502); img = mix(img, [130, 190, 170], smooth(.4, .8, mist) * np.exp(-((Y - 47) / 7) ** 2) * .45)
    blade = 56 - 6 * np.abs(np.sin(X * 1.3 + 1)) * (.6 + .4 * np.sin(X * .7)); bend = np.roll(blade, 1 if math.sin(TAU * t) > .3 else 0, axis=1); img[Y > bend] = [4, 18, 12]
    r = np.random.default_rng(503)
    for i in range(17):
        x, y, p, k = 4 + r.random() * 32, 18 + r.random() * 40, r.random(), 1 + i % 2
        xx, yy = x + 5 * math.sin(TAU * (t + p)), y + 4 * math.sin(TAU * (k * t + p * 3)); on = max(0, math.sin(TAU * (k * t + p * 5))) ** .7
        img = glow(img, [170, 190, 50], np.exp(-np.hypot(X - xx, Y - yy) / 2.4) * on * 1.1); put(img, xx, yy, [250, 255, 170], .25 + .75 * on)
    return img
def saturn(t):
    img = ramp(Y / H, '080618', '1a0f3a', '0c1a38'); img = glow(img, [60, 24, 70], smooth(.45, .8, drift(t, 0, 0, 511))); stars(img, t, 34, 512)
    cx, cy, R = 20, 30, 10.5; tilt = -.38
    u, v = (X - cx) * math.cos(tilt) + (Y - cy) * math.sin(tilt), -(X - cx) * math.sin(tilt) + (Y - cy) * math.cos(tilt)
    ring = np.hypot(u, v / .3); rr = (ring - 13) / 7; mask = smooth(0, .06, rr) * smooth(1, .92, rr) * (np.abs(rr - .62) > .05)
    ang = np.arctan2(v / .3, u); shine = .72 + .28 * np.sin(3 * ang - TAU * t) + .25 * np.cos(ang * 9 + 2 * np.floor(rr * 6) + TAU * 2 * t) * .4
    rc = ramp(np.clip(rr, 0, 1), 'b88a5a', 'ffe6b0', 'c89ad0', '7a6ab8') * shine[..., None]
    img = mix(img, rc, mask * (v <= 0))
    d = np.hypot(X - cx, Y - cy); lon = u / R + 0; bands = .5 + .5 * np.sin(v * 1.1 + 2.4 * noise(u / 4 + 8 * t, v / 3 + 8, 8, 16, 513))
    pc = ramp(steps(bands, 5), 'c8743a', 'f0b060', 'ffe2a0'); spot = np.hypot((u - (1 - 2 * ((t * 1) % 1)) * 16) / 3, (v - 4) / 1.5); pc = mix(pc, [210, 80, 50], smooth(1.1, .8, spot))
    light = np.clip(.25 + .95 * ((-(X - cx) - (Y - cy)) / R * .55 + .55), .18, 1.1); img = mix(img, pc * light[..., None], smooth(R + .6, R - .4, d)); img = glow(img, [120, 80, 50], np.exp(-np.abs(d - R) / 1.6) * (d > R) * .4)
    img = mix(img, rc, mask * (v > 0))
    for i in range(9):
        q = TAU * (i / 9 + t * (1 if i % 3 else 2) + .07 * i); far = 14.4 + i % 4 * 1.5; gu, gv = far * math.cos(q), far * .3 * math.sin(q)
        if gv > 0 or abs(gu) > R: put(img, cx + gu * math.cos(tilt) - gv * math.sin(tilt), cy + gu * math.sin(tilt) + gv * math.cos(tilt), [255, 250, 225], .95)
    a = TAU * t; mx, my = 20 + 16 * math.cos(a), 52 + 3 * math.sin(a); img = mix(img, [200, 205, 225], oval(mx, my, 2.2, 2.2)); put(img, mx + 1, my + 1, [130, 135, 165])
    return img
def equalizer(t):
    img = ramp(Y / H, '0a0618', '140a2c', '080414')
    for i in range(3):
        q = (t * 2 + i / 3) % 1; img = glow(img, [110, 40, 160], np.exp(-((np.hypot(X - 19.5, Y - 18) - 4 - 24 * q) / 1.1) ** 2) * (1 - q) * .7)
    b = max(0, math.cos(TAU * 4 * t)) ; R = 8 + 1.2 * b; d = np.hypot(X - 19.5, Y - 18)
    img = mix(img, [24, 18, 40], smooth(R + .6, R - .2, d)); img = mix(img, [90, 70, 130], np.exp(-((d - R) / .7) ** 2)); img = mix(img, ramp(d / 5, 'ffe0ff', 'ff4ad0', '6a1aa0'), smooth(5.2 + b, 4.6 + b, d)); img = mix(img, [30, 16, 50], np.exp(-((d - 6.4) / .5) ** 2) * .8)
    r = np.random.default_rng(521)
    for i in range(9):
        a, c, p, q = r.random(), r.random(), r.random(), r.random(); h = 5 + 7 * (.5 + .5 * math.sin(TAU * (2 * t + a))) + 7 * (.5 + .5 * math.sin(TAU * (3 * t + c))) + 4 * (.5 + .5 * math.sin(TAU * (5 * t + p)))
        for k in range(12):
            y = 58 - k * 2; on = k * 2 < h; c_ = ramp(np.array([k / 11.]), '2af0ff', '7a5aff', 'ff4ad0', 'ffe05a')[0]
            img[y:y + 1, 2 + i * 4:5 + i * 4] = c_ if on else c_ * .13
            if on and (k + 1) * 2 >= h: img[y:y + 1, 2 + i * 4:5 + i * 4] = c_ * .3 + 178
    img[60:62, 2:37] = [60, 40, 100]; return img
def desert(t):
    img = ramp(Y / 44, '1a1a5a', '7a3a8a', 'f0706a', 'ffc87a'); stars(img, t, 14, 531, 0, 18, .05)
    s = 1 + .04 * math.sin(TAU * t); img = glow(img, [90, 60, 20], np.exp(-np.hypot(X - 26, Y - 30) / 10)); xx = .6 * np.sin(Y * 1.4 + TAU * 2 * t) * smooth(24, 36, Y); img = mix(img, [255, 244, 190], smooth(8.6, 7.8, np.hypot(X - 26 + xx, Y - 30) / s))
    for x0, y0, w, c, c2 in ((9, 28, 11, 'b0603a', '7a3a34'), (22, 34, 7, 'a0563a', '6a3232')):
        p = (Y > y0 + np.abs(X - x0) * (45 - y0) / w) & (Y < 46); img = np.where((p & (X < x0 + (Y - y0) * .18))[..., None], hexes(c)[0], img); img = np.where((p & (X >= x0 + (Y - y0) * .18))[..., None], hexes(c2)[0], img)
        img = np.where((p & (np.floor(Y) % 3 == 0))[..., None], img * .88, img)
    for y, a, c, c2, k in ((43, 2.5, 'f0a050', 'c8703a', 1), (51, 3, 'd8823a', 'a0502e', -1)):
        top = y + a * np.sin(X / 7 + y); rip = .5 + .5 * np.sin((Y - top) * 1.7 + 1.5 * np.sin(X / 4) - k * TAU * t); img = np.where((Y > top)[..., None], ramp(steps(rip, 4) * .5 + (Y - top) / 40, c, c2), img); img = mix(img, [255, 226, 160], np.exp(-((Y - top) / .7) ** 2) * .7)
    for i in range(3): # a caravan
        cx = (i * 9 + 52 * t) % 52 - 6; cy = 42 + 2.5 * math.sin(cx / 7 + 43) - (int(t * 24 + i) % 2) * .5
        for dy, row in enumerate(('.....DD', '.D.D.D.', 'DDDDDD.', 'DDDDD..', 'D.D.D..')):
            for dx, ch in enumerate(row):
                if ch == 'D': put(img, cx - 3 + dx, cy - 4 + dy, [58, 24, 40])
    r = np.random.default_rng(532)
    for _ in range(16): x, y = r.random() * 40, 38 + 24 * r.random(); put(img, (x + 80 * t) % 40, y + math.sin(TAU * t + x), [255, 222, 160], .6)
    return img
def hourglass(t):
    img = ramp(Y / H, '0e0a26', '2a1446', '0e1a3a'); img = glow(img, [70, 40, 100], smooth(.42, .8, drift(t, 0, 0, 541))); stars(img, t, 16, 542)
    a = np.arctan2(Y - 32, X - 19.5); d = np.hypot(X - 19.5, Y - 32)
    img = mix(img, [150, 110, 220], (np.exp(-((d - 18.5) / .6) ** 2) + np.exp(-((d - 17.5) / 1.4) ** 2) * (np.cos(a * 12 - TAU * 2 * t) > .7)) * .6)
    half = 1.2 + 9 * np.sin(np.clip(np.abs(Y - 32) / 17, 0, 1) * math.pi / 2) ** 1.3; g = (np.abs(X - 19.5) < half) & (np.abs(Y - 32) < 17)
    img = np.where(g[..., None], img * .5 + np.array([60, 80, 120]) * .5, img)
    img = glow(img, [160, 110, 30], np.exp(-np.hypot((X - 19.5) / 9, (Y - 34) / 15) * 1.6) * .8)
    sand = ramp(noise(X, Y - 8 * t * 0, 40, 64, 543), 'e89a2a', 'ffd45a', 'fff0a0')
    full = .5 + .5 * math.cos(TAU * t)
    dip = 27 - 6 * full + 2.4 * np.exp(-((X - 19.5) / 3) ** 2) + .5 * math.sin(TAU * t); img = np.where((g & (Y > dip) & (Y < 32))[..., None], sand, img)
    heap = 36 + 5 * full + np.abs(X - 19.5) * .75 + .5 * math.sin(TAU * t); img = np.where((g & (Y > heap))[..., None], sand, img)
    for y in range(31, 40): put(img, 19.5 + (.4 if (y + int(t * 24)) % 3 else -.4), y, [255, 240, 160], .55 + .45 * ((y - int(t * 24)) % 3 != 0))
    r = np.random.default_rng(544)
    for i in range(16): q = (t * 2 + r.random()) % 1; s = (r.random() - .5) * 2; put(img, 19.5 + s * 8 * q, 38 + 7 * q * q - 2 * math.sin(q * 3.1), [255, 236, 150], 1 - q * .7)
    edge = np.abs(np.abs(X - 19.5) - half) < .8; img = np.where((edge & (np.abs(Y - 32) < 17))[..., None], hexes('bfe4ff')[0], img)
    img = mix(img, [255, 255, 255], np.exp(-((X - 14.5) / .8) ** 2) * (np.abs(np.abs(Y - 32) - 11) < 3.5) * .7)
    for y in (12, 49): img[y:y + 4, 7:33] = ramp((X[y:y + 4, 7:33] - 7) / 26, '8a5a1e', 'ffd86a', '9a641e'); img[y + 3, 7:33] *= .6
    for x in (8, 30): img[16:49, x:x + 2] = [176, 124, 48]; img[16:49, x + 1] = [116, 76, 30]
    return img

# ---- since 1.6.5 ----
def dragon(t):
    img = ramp(Y / H, '12060f', '3a0c1c', '7a1c16', '1c080c'); img = glow(img, [70, 24, 10], smooth(.42, .8, drift(t, 0, -1, 701)))
    f = math.sin(TAU * t); hx, hy = 23, 17 + .6 * f
    fire = drift(t, 0, 2, 702, 6); cone = smooth(1, .2, np.abs(X - 13 + (Y - 24) * .28) / np.maximum(2 + (Y - 22) * .34, .5)) * (Y > 22)
    heat = np.clip(cone * (.55 + .9 * fire) * smooth(64, 40, Y + 6 * fire), 0, 1); img = glow(img, [130, 50, 10], smooth(1, 0, np.hypot(X - 13, Y - 34) / 24) * (.5 + .12 * f))
    img = mix(img, ramp(steps(heat, 9), '7a1408', 'e8380c', 'ff8a1a', 'ffd84a', 'fffbe0'), smooth(.12, .4, heat))
    skin = ramp(steps(np.clip((Y - 2) / 50 + .25 * noise(X / 2.2, Y / 2.2, 20, 32, 703), 0, 1), 6), '5ad0a0', '1f8a70', '0e4a48', '08282e')
    # neck, in rings that get thicker, then the head that looks down to the left
    for i in range(26):
        k = i / 25; x = 27 + 9 * math.sin(k * 2.3 + .15 * f) - 2 * k; y = hy + 3 + k * 46; r = 5 + 5.5 * k
        m = oval(x, y, r, r * .9); img = mix(img, skin, m); img = mix(img, [205, 190, 120], oval(x - r * .55, y + 1, r * .42, r * .5) * .85)
        if i % 3 == 1: img = mix(img, [255, 190, 70], inside([(x + r * .6, y - 3), (x + r + 4.5, y - 5), (x + r * .8, y + 2)]))
    for a, b in (((28, hy - 6), (37, hy - 14)), ((25, hy - 7), (30, hy - 15))): img = mix(img, [244, 226, 180], smooth(1.7, .9, seg(*a, *b)))
    head = [(31, hy - 5), (34, hy + 3), (28, hy + 9), (20, hy + 8), (12, hy + 9), (8, hy + 6), (9, hy + 2), (17, hy - 1), (22, hy - 7)]; img = mix(img, skin * 1.12, inside(head))
    jaw = [(27, hy + 8), (20, hy + 9.5), (13, hy + 13), (11, hy + 11.5), (18, hy + 7.5)]; img = mix(img, [10, 50, 50], inside(jaw))
    for x in (12, 15, 18): img = mix(img, [255, 250, 230], inside([(x - 1, hy + 8), (x + 1, hy + 8), (x, hy + 10.8)]))
    for d, c in ((2.2, [255, 120, 20]), (1.2, [255, 240, 120])): img = mix(img, c, oval(22.5, hy - .5, d * 1.2, d))
    put(img, 22, hy - .5, [30, 6, 6]); put(img, 10, hy + 3.4, [8, 30, 34]); sparks(img, t, 20, 704, [255, 190, 80], -1); return img
def blade(t):
    img = ramp(Y / H, '0a0a22', '1c1450', '34186a', '0c0820'); img = glow(img, [50, 30, 90], smooth(.42, .8, drift(t, 0, 0, 711)))
    beat = (.5 + .5 * math.cos(TAU * t)) ** 3; cx, cy = 19.5, 27; d = np.hypot(X - cx, Y - cy); a = np.arctan2(Y - cy, X - cx)
    img = glow(img, [150, 110, 255], np.exp(-d / 9) * (.45 + .6 * beat)); img = glow(img, [90, 70, 180], smooth(.75, 1, np.cos(a * 8 + TAU * t)) * np.exp(-d / 15) * .8)
    for s, (light, mid, edge) in ((1, ('e8fbff', '5ad8ff', '1c6ad0')), (-1, ('ffe9ff', 'ff6ad8', '9a1c9a'))):
        tip, grip = (cx + s * 15, 6), (cx - s * 12.5, 45); ux, uy = (tip[0] - grip[0]), (tip[1] - grip[1]); n = math.hypot(ux, uy); ux, uy = ux / n, uy / n
        along = (X - grip[0]) * ux + (Y - grip[1]) * uy; across = (X - grip[0]) * -uy + (Y - grip[1]) * ux; end = n - along
        wide = np.minimum(2.9, end * .75); m = (along > 9) & (end > 0) & (np.abs(across) < wide + .7); img = np.where(m[..., None], np.array([8, 6, 20.]), img)
        m = (along > 9) & (end > .6) & (np.abs(across) < wide - .2); shine = np.exp(-((along - 9 - (n - 2) * ((t * 1 + (.5 if s < 0 else 0)) % 1) * 1.25) / 2.6) ** 2)
        img = np.where(m[..., None], mix(ramp((across * s + 2.6) / 5.2, light, mid, edge), [255, 255, 255], shine * .9), img)
        m = (np.abs(along - 8.2) < 1.5) & (np.abs(across) < 6); img = np.where(m[..., None], ramp((across + 6) / 12, '8a5a1e', 'ffe08a', '9a641e'), img)
        m = (along > .5) & (along < 7) & (np.abs(across) < 1.3); img = np.where(m[..., None], np.where((np.floor(along) % 2 == 0)[..., None], hexes('6a3a22')[0], hexes('3a1c14')[0]), img); img = mix(img, hexes(mid)[0], oval(grip[0], grip[1], 2.1, 2.1))
    img = glow(img, [255, 240, 255], np.exp(-np.hypot((X - cx) / 1.6, (Y - cy) / 1.6)) * (.6 + 1.2 * beat) + (np.exp(-np.abs(X - cx) / 1) * np.exp(-np.abs(Y - cy) / 9) + np.exp(-np.abs(Y - cy) / 1) * np.exp(-np.abs(X - cx) / 9)) * beat)
    r = np.random.default_rng(712)
    for _ in range(26): b, far, p = r.random() * TAU, 6 + 18 * r.random(), r.random(); q = (t + p) % 1; put(img, cx + math.cos(b) * far * q, cy + math.sin(b) * far * q + 9 * q * q, [255, 236, 190], (1 - q) * .95)
    return img
def creeperboom(t):
    g = np.random.default_rng(721).random((16, 10)); n = g[(Y // 4).astype(int), (X // 4).astype(int)]
    p = (.5 - .5 * math.cos(TAU * t)) ** 2; flash = p * (.6 + .4 * math.cos(TAU * 6 * t)); img = ramp(steps(n, 6), '1f6a24', '3aa032', '6ad85a', 'a8f59c')
    d = np.hypot(X - 19.5, Y - 28); cr = np.abs(noise(X / 5, Y / 5, 8, 13, 722) - .5) * 10 + d * .035; hot = smooth(1.5 * p + .15, 0, cr)
    img = mix(img, ramp(np.clip(hot, 0, 1), 'ff5a0a', 'ffc23a', 'fffbe0'), hot); img = mix(img, [255, 255, 255], flash * .45 * smooth(44, 0, d))
    face = np.zeros((H, W), bool)
    for x0, y0, x1, y1 in ((8, 16, 16, 24), (24, 16, 32, 24), (16, 24, 24, 36), (12, 28, 28, 36), (12, 36, 16, 42), (24, 36, 28, 42)): face[y0:y1, x0:x1] = True
    img = np.where(face[..., None], mix(np.broadcast_to(np.array([8, 14, 10.]), (H, W, 3)), ramp(steps(np.clip(1 - np.abs(Y - 30) / 22 + .5 * drift(t, 0, 1, 723, 6), 0, 1), 6), '7a1404', 'ff5a0a', 'ffe05a'), .18 + .82 * p), img)
    for q in (t, (t + .5) % 1): img = glow(img, [255, 190, 90], np.exp(-((d - 34 * q) / 1.5) ** 2) * (1 - q) * .9)
    sparks(img, t, 26, 724, [255, 226, 130]); return img
def pearl(t):
    img = ramp(Y / H, '070312', '180a34', '0a1a2c', '05040e'); img = glow(img, [70, 20, 110], smooth(.42, .8, drift(t, 0, 0, 731))); stars(img, t, 24, 732)
    cx, cy = 19.5, 29 + 1.3 * math.sin(TAU * t); d = np.hypot(X - cx, Y - cy); a = np.arctan2(Y - cy, X - cx); R = 11.5
    img = glow(img, [20, 150, 120], np.exp(-np.maximum(d - R, 0) / 5) * (.55 + .12 * math.sin(TAU * 2 * t))); swirl = .5 + .5 * np.sin(3 * a + d * .55 - TAU * 2 * t + 2 * drift(t, 0, 0, 733, 6))
    c = ramp(steps(swirl * .55 + .45 * (1 - d / R) + .1, 8), '04201f', '0a5a50', '18a888', '6af5c8', 'e0fff4') * np.clip(1.25 - np.hypot(X - cx + 4, Y - cy + 4) / 20, .35, 1.2)[..., None]; img = mix(img, c, smooth(R + .5, R - .4, d))
    img = mix(img, [3, 26, 24], oval(cx, cy, 2.3, 7 + .6 * math.sin(TAU * 2 * t)) * .95); img = mix(img, [240, 255, 250], oval(cx - 5, cy - 5, 2.1, 1.5))
    for k, (rx, ry, tilt) in enumerate(((17, 5, -.5), (16, 5, .6))):
        for i in range(40):
            q = TAU * (i / 40); u, v = rx * math.cos(q), ry * math.sin(q); x, y = cx + u * math.cos(tilt) - v * math.sin(tilt), cy + u * math.sin(tilt) + v * math.cos(tilt)
            tail = ((i / 40 - t * (1 if k else -1)) * (1 if k else -1)) % 1
            if v > 0 or math.hypot(x - cx, y - cy) > R: put(img, x, y, [[200, 110, 255], [120, 255, 220]][k], .15 + .85 * (1 - tail) ** 3)
    r = np.random.default_rng(734)
    for _ in range(24): x, y, p = r.random() * 40, r.random() * 64, r.random(); yy = (y - 64 * t) % 64; b = .5 + .5 * math.sin(TAU * (2 * t + p)); put(img, x + 2 * math.sin(TAU * (t + p)), yy, [210, 90, 255], b); put(img, x + 1 + 2 * math.sin(TAU * (t + p)), yy, [140, 50, 200], b * .8)
    return img
def train(t):
    img = ramp(Y / 44, '070a26', '16205a', '4a3a8a', 'c06a8a'); stars(img, t, 26, 741, 0, 26, .12); img = mix(img, [255, 250, 220], oval(30, 11, 5, 5)); img = mix(img, ramp(Y / 44, '070a26', '16205a'), oval(27.6, 9.6, 4.6, 4.6)); img = glow(img, [60, 56, 70], np.exp(-np.hypot(X - 30, Y - 11) / 7) * .7)
    for base, amp, per, k, c in ((32, 6, 20, 1, '2a2860'), (39, 4, 13.3333, 2, '161a44')):
        x = X + 40 * k * t; hill = base + amp * np.sin(TAU * x / 40 * round(40 / per)) * .5 + 1.5 * np.sin(TAU * x / 40 * 3); img = np.where((Y > hill)[..., None], hexes(c)[0], img)
    img[47:] = [10, 10, 26]; img[46:48] = [70, 60, 90]
    for i in range(10): x = (i * 8 - 80 * t) % 80 - 20; img[48:56, int(max(0, min(39, x))):int(max(0, min(40, x + 2)))] = [34, 30, 58] # the bridge
    for i in range(5): x = (i * 16 - 80 * t) % 80 - 20; img = mix(img, [26, 24, 48], ((np.abs(X - x) < 2) & (Y > 48)) * 1.)
    # two carriages and the engine; it stays, the land goes by
    jig = .4 * math.sin(TAU * 6 * t)
    for x0, x1 in ((-2, 11), (13, 26)):
        m = (X >= x0) & (X < x1) & (Y >= 34 + jig) & (Y < 44); img = np.where(m[..., None], ramp((Y - 34) / 10, 'e0485a', '9a1e3a', '5a1028'), img); img[34, max(0, x0):x1] = [255, 210, 120]
        for w in range(x0 + 2, x1 - 2, 4): img[37:41, max(0, w):max(0, w + 3)] = [255, 226, 140]
    img = np.where(((X >= 27) & (X < 38) & (Y >= 37) & (Y < 44))[..., None], ramp((Y - 37) / 7, '5a78b8', '2a3c78', '16204a'), img); img = np.where(((X >= 27) & (X < 32) & (Y >= 32) & (Y < 44))[..., None], ramp((Y - 32) / 12, 'e0485a', '8a1a34'), img); img[34:37, 28:31] = [255, 226, 140]; img[32:37, 34:36] = [30, 36, 70]; img[31, 33:37] = [255, 210, 120]; img[44:46, :39] = [24, 22, 44]
    for x in list(range(1, 27, 4)) + [29, 33, 36]:
        img = mix(img, [190, 196, 220], oval(x, 45, 1.7, 1.7)); q = TAU * 6 * t; put(img, x + .9 * math.cos(q), 45 + .9 * math.sin(q), [40, 40, 66])
    img = glow(img, [200, 180, 100], ((X > 37) * np.exp(-np.abs(Y - 40) / 2)) * .9)
    for i in range(7): q = (t * 2 + i / 7) % 1; img = mix(img, [220, 214, 236], oval(35 - 32 * q, 29 - 9 * q + math.sin(i * 2), 1.5 + 4 * q, 1.4 + 3 * q, .4) * (1 - q) * .8)
    return img
def candy(t):
    d = np.hypot(X - 19.5, Y - 25); a = np.arctan2(Y - 25, X - 19.5); img = ramp((X + Y * 1) % 16 / 16 > .5, 'ffd0e8', 'ffe6f4'); img = mix(img, img * .9, smooth(10, 24, d) * .5)
    img = mix(img, [250, 250, 255], smooth(1.7, 1, np.abs(X - 19.5)) * (Y > 38)); img = mix(img, [235, 90, 150], smooth(1.7, 1, np.abs(X - 19.5)) * (Y > 38) * (np.floor((Y - X) / 3) % 2)); img = mix(img, img * .75, smooth(18.5, 16, np.hypot(X - 21, Y - 27)) * .6)
    s = (a / TAU * 2 + d / 11 - t * 1) % 1; c = ramp(s, 'ff3a8a', 'ff3a8a', 'fff4fa', 'fff4fa', '5ad0ff', '5ad0ff', 'ffe25a', 'ffe25a', 'ff3a8a'); c = c * np.clip(1.16 - np.hypot(X - 15, Y - 20) / 46, .6, 1.2)[..., None]
    img = mix(img, [170, 20, 90], smooth(17, 16, d)); img = mix(img, c, smooth(16, 15, d)); img = mix(img, [255, 255, 255], oval(12.5, 17, 3.4, 1.8) * .85 + oval(9, 22, 1.3, 1.5) * .7)
    r = np.random.default_rng(751)
    for _ in range(26):
        x, y, c, k = r.random() * 40, r.random() * 64, [(255, 90, 160), (90, 208, 255), (255, 214, 70), (130, 230, 120), (180, 120, 255)][r.integers(0, 5)], r.integers(0, 2); yy = (y + 64 * t) % 64
        if math.hypot(x - 19.5, yy - 25) > 17.5:
            for j in range(3): put(img, x + (j if k else 0), yy + (0 if k else j), c, .95)
    return img
def windmill(t):
    img = ramp(Y / 46, '3a9af0', '8ad0ff', 'ffe9c0'); img = mix(img, [255, 250, 210], oval(8, 12, 4.5, 4.5)); img = glow(img, [60, 50, 20], np.exp(-np.hypot(X - 8, Y - 12) / 8))
    for x, y, s, k in ((6, 24, 1, 1), (30, 9, 1.2, 1), (20, 33, .8, 1)):
        q = (x + 52 * k * t) % 52 - 6
        for dx, dy, r in ((-3, 0, 2), (0, -1.2, 2.8), (3.4, 0, 2.1)): img = mix(img, [255, 255, 255], oval(q + dx * s, y + dy * s, r * s * 1.3, r * s, .25) * .92)
    for base, k, c, c2 in ((43, 15, '7ac85a', '4a9a44'), (51, 11, '52b04a', '2a7a3c')): top = base + 2.4 * np.sin(X / k * 2 + base); img = np.where((Y > top)[..., None], ramp((Y - top) / 14, c, c2), img)
    tower = [(17, 27), (26, 27), (28.5, 52), (14.5, 52)]; img = mix(img, ramp((X - 14) / 15, 'fff4e0', 'e8cfae', 'b08a6a'), inside(tower))
    for y in (33, 41): img = mix(img, [206, 72, 62], inside(tower) * (np.abs(Y - y) < 1.2))
    img = mix(img, [196, 62, 54], inside([(15.5, 27.5), (21.5, 19.5), (27.5, 27.5)])); img[45:52, 20:24] = [110, 62, 40]; img[36:39, 20:23] = [90, 160, 210]
    for i in range(4):
        a = TAU * (i / 4 + t / 4); ca, sa = math.cos(a), math.sin(a); u, v = (X - 21.5) * ca + (Y - 25) * sa, -(X - 21.5) * sa + (Y - 25) * ca
        sail = (u > 4) & (u < 19) & (v > 0) & (v < 5); img = np.where(sail[..., None], np.where(((np.floor(u) % 4 == 0) | (v > 4))[..., None], hexes('c88a5a')[0], hexes('fffaf0')[0]), img); img = mix(img, [120, 72, 44], smooth(1, .4, np.abs(v)) * (u > 0) * (u < 19.5))
    img = mix(img, [90, 52, 34], oval(21.5, 25, 2, 2)); r = np.random.default_rng(761)
    for _ in range(22): x, y, c = r.integers(0, 40), r.integers(54, 64), [(255, 90, 110), (255, 220, 80), (255, 255, 255), (200, 130, 255)][r.integers(0, 4)]; put(img, x + .6 * math.sin(TAU * t + x), y, c)
    return img
def robotcore(t):
    plate = noise(X / 3, Y / 3, 14, 22, 771); img = ramp(steps(plate * .5 + .25 * (1 - Y / H), 5), '12161f', '232a38', '3a4458'); cx, cy = 19.5, 27; d = np.hypot(X - cx, Y - cy); a = np.arctan2(Y - cy, X - cx); pulse = .5 + .5 * math.sin(TAU * 2 * t)
    for y in (4, 12, 46, 54): img[y] = [8, 10, 16]; img[y + 1] = [84, 96, 120]
    for x in (5, 34): img[:, x] = [8, 10, 16]; img[:, x + 1] = [74, 86, 108]
    for x, y in ((2, 2), (37, 2), (2, 61), (37, 61), (2, 30), (37, 30)): img = mix(img, [150, 164, 190], oval(x, y, 1.3, 1.3))
    for s in (-1, 1): # cables with light that runs to the middle
        path = cx + s * (7 + 5 * smooth(40, 60, Y)); m = (np.abs(X - path) < 1.6) & (Y > 38); run = np.exp(-(((Y + 24 * t) % 12 - 6) / 1.6) ** 2); img = np.where(m[..., None], np.array([14, 40, 52.]) + np.array([60, 200, 220.]) * run[..., None], img)
    img = mix(img, [10, 12, 20], smooth(16.6, 16, d)); gear = (np.cos(a * 12 + TAU * t) > -.1) * 1.4; img = mix(img, ramp((X + Y - 30) / 34, 'aab6d0', '5a6884', '2c3448'), smooth(14.6, 14.2, d - gear)); img = mix(img, [14, 18, 28], smooth(11.6, 11, d))
    seg_ = (np.cos(a * 8 - TAU * 2 * t) > .15) & (np.abs(d - 9) < 1.3); img = np.where(seg_[..., None], np.array([70, 235, 255.]), img); img = mix(img, [90, 104, 130], smooth(7, 6.4, d)); img = mix(img, [8, 30, 44], smooth(5.8, 5.3, d))
    img = mix(img, ramp(d / 5, 'ffffff', 'b0faff', '22c8f0'), smooth(4.6 + pulse, 3.4 + pulse, d)); img = glow(img, [30, 150, 190], np.exp(-d / 8) * (.5 + .5 * pulse))
    for k in range(3): q = TAU * (k / 3 + t / 1); img = mix(img, [90, 104, 130], smooth(1.2, .6, seg(cx + 4 * math.cos(q), cy + 4 * math.sin(q), cx + 8 * math.cos(q), cy + 8 * math.sin(q))))
    f = int(round(t * N)) % N
    for i in range(5): img[58:60, 12 + i * 3:14 + i * 3] = [80, 255, 160] if (f // 4) % 6 > i else [20, 60, 44]
    return img
def whale(t):
    img = ramp(Y / H, '1a1a5e', '6a4ab0', 'f08ab0', 'ffd8a8'); stars(img, t, 22, 781, 0, 30, .15); cy = 27 + 1.8 * math.sin(TAU * t)
    for x, y, s, k in ((8, 50, 1.5, 1), (30, 56, 1.8, 1), (22, 10, .8, 1)):
        q = (x + 56 * k * t) % 56 - 8
        for dx, dy, r in ((-4, 0, 2.4), (0, -1.4, 3.3), (4, 0, 2.6)): img = mix(img, [255, 236, 244], oval(q + dx * s, y + dy * s, r * s * 1.4, r * s, .3) * .85)
    wag = 2.4 * math.sin(TAU * t + 1); tx, ty = 35, cy - 6 + wag
    for pts in ([(33, cy + 1), (tx - 1, ty + 1), (tx + 1, ty + 3), (34, cy + 5)], [(tx - 1, ty + 2), (tx - 6, ty - 5), (tx + .5, ty - 1.5)], [(tx, ty + 2), (tx + 5, ty - 6), (tx + 2, ty + 1)]): img = mix(img, hexes('2a4a9a')[0], inside(pts))
    bx, by = (X - 17) / 17, (Y - cy) / 9.5; m = smooth(1.05, .95, np.hypot(bx, by * (1 + .55 * np.clip(bx, 0, 1)))); body = ramp(steps(np.clip(.5 + by * .5, 0, 1), 7), '7ab8f0', '3a6ac0', '24408a'); belly = by > .25 + .25 * bx
    img = mix(img, np.where(belly[..., None], np.where((np.floor(Y - cy) % 2 == 0)[..., None], hexes('dce8ff')[0], hexes('a8bce8')[0]), body), m)
    for x, y in ((12, -5), (18, -6), (24, -4), (21, -2), (15, -3)): put(img, x, cy + y, [200, 236, 255], .5 + .5 * math.sin(TAU * (t + x / 9)))
    img = mix(img, [18, 20, 50], oval(7, cy - .5, 1.5, 1.6)); put(img, 6.4, cy - 1, [255, 255, 255]); flap = 3 * math.sin(TAU * t); img = mix(img, hexes('1e3880')[0], inside([(13, cy + 3), (20, cy + 4), (21, cy + 13 + flap), (17, cy + 10 + flap)]))
    r = np.random.default_rng(782)
    for i in range(20): q = (t * 2 + i / 20) % 1; s = (r.random() - .5) * 2; put(img, 14 + s * 7 * q, cy - 10 - 13 * q + 12 * q * q, [215, 245, 255], 1 - q * .7)
    return img
def lantern(t):
    img = ramp(Y / H, '070a24', '16164a', '4a2660', '2a1838'); stars(img, t, 26, 791, 0, 44, .1)
    for y, k, c in ((52, 9, '1a1434'), (57, 6, '0c0a1e')): top = y - 3.4 * np.abs(np.sin(X / k + y)); img = np.where((Y > top)[..., None], hexes(c)[0], img)
    r = np.random.default_rng(792)
    for x, y, c, k in ((4, 57, 1, 1), (14, 59, 1, 1), (27, 57, 1, 1), (36, 60, 1, 1)): put(img, x, y, [255, 206, 110], .6 + .4 * math.sin(TAU * (t + x)))
    for i in range(13):
        size = [1, 1, 1, 1, 1.6, 1.6, 1.6, 2.4, 2.4, 2.4, 3.6, 3.6, 3.6][i]; x, y, p = (20, 6, 32, 13, 27, 4, 36, 30, 9, 20, 33, 7, 20)[i], i * 80 / 13 * 3 % 80, r.random(); k = 1
        yy = (y - 80 * k * t) % 80 - 8; xx = x + 1.6 * math.sin(TAU * (t + p)); gl = .75 + .25 * math.sin(TAU * (3 * t + p))
        img = glow(img, [170, 80, 20], np.exp(-np.hypot(X - xx, Y - yy) / (size * 2.1)) * gl * .9); w, h = size, size * 1.35; m = (np.abs(Y - yy) < h) * smooth(w * (.85 + .15 * np.clip((yy - Y) / h, -1, 1)) + .5, w * .8 - .1, np.abs(X - xx))
        img = mix(img, ramp(np.clip((Y - yy + h) / (2 * h), 0, 1), 'd8501c', 'ff9a3a', 'ffe08a', 'fffbe0') * (.85 + .15 * gl), m)
        if size > 2: img = mix(img, [140, 50, 20], m * (np.abs(X - xx) % 2.4 < .5) * .5); img = mix(img, [80, 30, 16], ((np.abs(Y - yy - h) < .7) & (np.abs(X - xx) < w * .8)) * 1.)
    return img

NEW = [
    ('epicflow', 'Epic Flow', epicflow), ('nebula', 'Nebula', nebula), ('blackhole', 'Black Hole', blackhole), ('magma', 'Magma', magma),
    ('wildfire', 'Wildfire', wildfire), ('storm', 'Thunderstorm', storm), ('aurora', 'Aurora', aurora), ('ocean', 'Deep Ocean', ocean),
    ('sakura', 'Cherry Blossom', sakura), ('snow', 'Snowy Night', snow), ('synthwave', 'Synthwave', synthwave), ('coderain', 'Code Rain', coderain),
    ('phoenix', 'Phoenix', phoenix), ('frostfire', 'Frostfire', frostfire), ('rift', 'Void Rift', rift), ('dragoneye', 'Dragon Eye', dragoneye),
    ('spiral', 'Spiral Galaxy', spiral), ('plasma', 'Plasma Orb', plasma), ('toxic', 'Toxic', toxic), ('solar', 'Solar Flare', solar),
    ('soul', 'Lost Soul', soul), ('crystal', 'Crystal Cave', crystal), ('portal', 'Portal', portal), ('heart', 'Neon Heart', heart),
    ('prism', 'Prism', prism), ('angel', 'Angel Wings', angel), ('arcane', 'Arcane Circle', arcane),
    ('koi', 'Koi Pond', koi), ('city', 'Neon City', city), ('lavalamp', 'Lava Lamp', lavalamp), ('fireworks', 'Fireworks', fireworks), ('moonsea', 'Moonlit Sea', moonsea),
    ('waterfall', 'Waterfall', waterfall), ('volcano', 'Volcano', volcano), ('jellyfish', 'Jellyfish', jellyfish), ('autumn', 'Autumn Leaves', autumn), ('ufo', 'UFO', ufo),
    ('circuit', 'Circuit', circuit), ('butterfly', 'Butterfly', butterfly), ('lighthouse', 'Lighthouse', lighthouse), ('torii', 'Red Sun', torii), ('meteor', 'Meteor Shower', meteor),
    ('fireflies', 'Fireflies', fireflies), ('saturn', 'Ringed Planet', saturn), ('equalizer', 'Equalizer', equalizer), ('desert', 'Desert', desert), ('hourglass', 'Hourglass', hourglass),
    ('dragon', 'Fire Dragon', dragon), ('blade', 'Crossed Swords', blade), ('creeperboom', 'Creeper Boom', creeperboom), ('pearl', 'Ender Pearl', pearl), ('train', 'Night Train', train),
    ('candy', 'Candy Swirl', candy), ('windmill', 'Windmill', windmill), ('robotcore', 'Reactor Core', robotcore), ('whale', 'Sky Whale', whale), ('lantern', 'Sky Lanterns', lantern),
]
# The colors of the aura around the player. EpicCapes.java has the same ones, with how it moves
AURA = {
    'phoenix': ['ff8a1a', 'ffd23f'], 'frostfire': ['5fd4ff', 'ffffff'], 'rift': ['a24bff', '12d6d0'], 'dragoneye': ['ff5a0a', 'ffd21f'],
    'spiral': ['8a5cff', 'ff9ad8'], 'plasma': ['c86bff', '5aa8ff'], 'toxic': ['8cff2e', '2f9e12'], 'solar': ['ffb02a', 'fff0a0'],
    'soul': ['1fd0c8', 'b8fff4'], 'crystal': ['c9a4ff', '7ae4ff'], 'portal': ['16b4d8', 'a4fbff'], 'heart': ['ff3a90', 'ffb0d8'],
    'prism': ['ff5a5a', '5aff8a', '5a9aff'], 'angel': ['fff0a0', 'ffffff'], 'arcane': ['7c5cff', '38e0ff', 'ffd36a'],
}
# The first Epic Capes (1.3.0), free for everybody. They stand still.
def cloth(top, bottom, seed, edge=None):
    """Woven cloth, with a hem in the color `edge`."""
    img = ramp(Y / (H - 1), *([top] if isinstance(top, str) else top), bottom) * (.93 + .10 * noise(X, Y / 2, 40, 32, seed) + .05 * ((X + Y) % 2))[..., None]
    img *= (1 + .07 * np.sin(X / W * TAU * 1.5 + .6))[..., None]
    if edge:
        d = np.minimum.reduce([X, W - 1 - X, Y, H - 1 - Y]); c = hexes(edge)[0]
        img[(d >= 1) & (d < 3)] = c; img[(d >= 1) & (d < 2)] = np.minimum(255, c * 1.25); img[d < 1] = c * .45; img[(d >= 3) & (d < 4)] *= .55
    return img
def shape(img, points, c, light=None, dark=(18, 12, 26)):
    """A polygon with a dark outline, lit from the top left."""
    m = inside(points) > .5
    out = m | np.roll(m, 1, 0) | np.roll(m, -1, 0) | np.roll(m, 1, 1) | np.roll(m, -1, 1)
    img = np.where((out & ~m)[..., None], np.array(dark, float), img)
    c = hexes(c)[0]; light = hexes(light)[0] if light else np.minimum(255, c * 1.35)
    edge = m & ~(np.roll(m, 1, 0) & np.roll(m, 1, 1)); low = m & ~(np.roll(m, -1, 0) & np.roll(m, -1, 1))
    img = np.where(m[..., None], c, img); img = np.where(low[..., None], c * .68, img)
    return np.where(edge[..., None], light, img)
def paste_logo(img, x, y, size):
    l = np.array(LOGO.resize((size, size), Image.LANCZOS), float); part = img[y:y + size, x:x + size]
    img[y:y + size, x:x + size] = mix(part, l[..., :3], l[..., 3] / 255)
    return img
def old_logo(t):
    img = cloth('1d1238', '0e0a20', 601, 'f59e0b')
    img = glow(img, [120, 60, 200], np.exp(-(np.hypot(X - 19.5, Y - 27) / 15) ** 2) * .8)
    rays = np.cos(np.arctan2(Y - 27, X - 19.5) * 12) > .55; img = glow(img, [70, 40, 110], rays * smooth(30, 12, np.hypot(X - 19.5, Y - 27)) * .5)
    img = paste_logo(img, 6, 13, 28)
    for y, c in ((49, 'f59e0b'), (52, 'ec4899'), (55, '8b5cf6')): img[y:y + 2, 9:31] = hexes(c)[0]
    return img
def old_epic(t):
    img = cloth(['7c3aed', 'ec4899'], 'f59e0b', 602, 'fff3d6')
    for i in range(3): img = glow(img, [38, 30, 40], (np.abs(X - Y * .5 + 6 - i * 16) < 3))
    E = [(10, 14), (30, 14), (30, 21), (18, 21), (18, 28), (27, 28), (27, 34), (18, 34), (18, 42), (30, 42), (30, 49), (10, 49)]
    img = mix(img, img * .45, inside([(x + 2, y + 2) for x, y in E]))
    return shape(img, E, 'fdf6ff', 'ffffff', (60, 20, 90))
def old_crown(t):
    img = cloth('7a1020', '3d0612', 603, 'f5c542')
    mark = ((np.abs((X - 4) % 8 - 4) + np.abs((Y - 2) % 12 - 6)) < 1.6); img = np.where(mark[..., None], np.minimum(255, img * 1.5), img)
    img = mix(img, img * .5, np.exp(-(np.hypot((X - 19.5) / 15, (Y - 28) / 12)) ** 4) * .9)
    img = shape(img, [(8, 20), (13, 28), (19.5, 15), (26, 28), (31, 20), (29.5, 36), (9.5, 36)], 'f7c325', 'fff0a0', (50, 14, 10))
    img = shape(img, [(9, 36), (30, 36), (30, 41), (9, 41)], 'e09a14', 'ffe070', (50, 14, 10))
    for x, y, c in ((8, 19, 'ff4d5e'), (19.5, 14, '4fc3ff'), (31, 19, '46e08a')): img = mix(img, hexes(c)[0], oval(x, y, 2.3, 2.3)); put(img, x - 1, y - 1, [255, 255, 255], .9)
    for x, c in ((13, '4fc3ff'), (19.5, 'ff4d5e'), (26, '46e08a')): img = mix(img, hexes(c)[0], oval(x, 38.5, 1.9, 1.6)); put(img, x - 1, 38, [255, 255, 255], .8)
    fur = Y > 53 + 1.2 * np.sin(X * 1.1); img = np.where(fur[..., None], np.array([246, 240, 232]) * (.9 + .12 * noise(X / 2, Y / 2, 20, 32, 604))[..., None], img)
    for x in range(4, 40, 8): put(img, x, 58, [30, 22, 30]); put(img, x, 59, [30, 22, 30]); put(img, x + 4, 61, [30, 22, 30])
    return img
def old_galaxy(t):
    img = ramp(Y / H, '0a0722', '1a0d42', '0a0a26'); n = fbm(X / 9, Y / 9, 8, 8, 605, 4); band = np.exp(-((X - 20 + (Y - 32) * .55) / 11) ** 2)
    img = mix(img, ramp(steps(n, 9), '3b1a8a', '8b3dd8', 'f06ab8', 'ffe0c8'), smooth(.35, .75, n) * band); img = mix(img, [70, 150, 240], smooth(.5, .8, fbm(X / 7 + 3, Y / 7, 8, 10, 606)) * .55)
    stars(img, .1, 60, 607, big=.2)
    img = mix(img, ramp(steps((X - Y + 60) / 90, 6), '2a5fc8', '58c8e8', 'c8fff0'), oval(27, 17, 6, 6)); img = mix(img, img * .35, oval(27, 17, 6, 6) * smooth(-2, 6, (X - 27) + (Y - 17)))
    ring = np.hypot((X - 27) * .95 + (Y - 17) * .3, ((Y - 17) * .95 - (X - 27) * .3) / .28); return mix(img, [255, 220, 170], (np.abs(ring - 9.5) < 1.1) * ~((Y < 17 - (27 - X) * -.3) & (np.hypot(X - 27, Y - 17) < 6)))
def old_ender(t):
    img = cloth('17091f', '09040f', 608, 'a24bff')
    for x, y, k in ((7, 9, 3), (29, 7, 2), (32, 48, 3), (6, 44, 2), (27, 54, 2), (12, 55, 3), (33, 18, 2), (5, 24, 2), (30, 40, 2)): img[y:y + k, x:x + k] = [200, 110, 255]; img[y + k - 1, x:x + k] = [120, 50, 180]
    d = np.hypot(X - 19.5, Y - 30); img = glow(img, [30, 170, 130], np.exp(-(d / 15) ** 2) * .8)
    img = mix(img, [6, 26, 24], oval(19.5, 30, 12, 12, .06)); img = mix(img, ramp(steps((d - (X - Y + 10) * .15) / 12, 7), 'b8ffd8', '3fe0a0', '14a878', '0a5c50'), oval(19.5, 30, 10.8, 10.8, .06))
    img = mix(img, [4, 24, 22], oval(19.5, 30, 2.6, 8.4, .1)); img = mix(img, [245, 255, 250], oval(15, 25, 1.8, 1.8)); return img
def old_fire(t):
    n = fbm(X / 7, Y / 11, 6, 6, 609, 4); v = Y / H * 1.35 + (n - .5) * 1.1 - .42
    img = ramp(steps(v, 11), '1c0508', '5a0d0a', 'b3200c', 'f05a12', 'ffa51e', 'ffe25a', 'fffbd0'); r = np.random.default_rng(610)
    for _ in range(26): x, y = r.integers(1, W - 1), int(r.random() ** 1.3 * 38); put(img, x, y, [255, 190, 70], .9); put(img, x, y + 1, [255, 110, 30], .6)
    return img
def old_diamond(t):
    img = cloth('0f4f7a', '08284a', 611, '7df3ff'); img = glow(img, [30, 120, 150], np.exp(-(np.hypot(X - 19.5, Y - 30) / 16) ** 2) * .9)
    P = [(12, 18), (27, 18), (33, 26), (19.5, 46), (6, 26)]; img = shape(img, P, '3fd8e8', 'e8ffff', (4, 30, 56))
    for q, c in (([(12, 18), (6, 26), (14, 26)], '9af4fa'), ([(12, 18), (19.5, 18), (14, 26)], 'd8fdff'), ([(19.5, 18), (27, 18), (25, 26)], '8eeef6'), ([(19.5, 18), (14, 26), (25, 26)], 'b4f8fc'), ([(27, 18), (33, 26), (25, 26)], '4cc6de'),
                 ([(6, 26), (14, 26), (19.5, 46)], '5ce0ee'), ([(14, 26), (25, 26), (19.5, 46)], '34c4dc'), ([(25, 26), (33, 26), (19.5, 46)], '1a90b8')): img = np.where((inside(q) > .5)[..., None], hexes(c)[0], img)
    for x, y in ((8, 12), (31, 12), (32, 42), (8, 50)):
        for d in range(-2, 3): put(img, x + d, y, [225, 255, 255], 1 - abs(d) * .3); put(img, x, y + d, [225, 255, 255], 1 - abs(d) * .3)
    return img
def old_creeper(t):
    g = np.random.default_rng(612).random((16, 10)); n = g[(Y // 4).astype(int), (X // 4).astype(int)]
    img = ramp(steps(n, 6), '2f8f2a', '4fbf3e', '7fe06a', 'b4f59c'); img *= (.94 + .1 * noise(X, Y, 40, 64, 613))[..., None]
    img *= (1 - .10 * ((X % 4 == 3) | (Y % 4 == 3)))[..., None]
    face = np.zeros((H, W), bool)
    for x0, y0, x1, y1 in ((8, 16, 16, 24), (24, 16, 32, 24), (16, 24, 24, 36), (12, 28, 28, 36), (12, 36, 16, 42), (24, 36, 28, 42)): face[y0:y1, x0:x1] = True
    img = mix(img, img * .55, np.roll(np.roll(face, 1, 0), 1, 1) & ~face); img = np.where(face[..., None], ramp(noise(X / 2, Y / 2, 20, 32, 614), '081008', '142414'), img)
    for x in (10, 26): img[18:22, x:x + 4] = [30, 52, 30]
    return img
def old_sunset(t):
    img = ramp(steps(Y / 42, 14), '2c1a5e', '7a2d8c', 'e0457a', 'ff8a4c', 'ffd06a'); stars(img, .2, 14, 615, 0, 16, .1); d = np.hypot(X - 19.5, Y - 34)
    img = glow(img, [90, 60, 20], np.exp(-(d / 15) ** 2)); img = mix(img, ramp((Y - 22) / 20, 'fff6c0', 'ffd257', 'ff8f4a'), smooth(11.6, 10.6, d) * (1 - (Y > 29) * (np.floor(Y - 29) % 4 == 3)))
    n = noise(X / 9, Y / 2.2, 6, 30, 616); img = mix(img, [255, 170, 150], smooth(.6, .85, n) * (Y > 10) * (Y < 28) * .7)
    sea = Y >= 42; img = np.where(sea[..., None], ramp((Y - 42) / 22, 'c8466e', '5a2a78', '1f1448'), img); gl = np.sin(Y * 2.3 + 2 * np.sin(X / 3.5)) > .1
    img = mix(img, [255, 215, 130], sea * gl * np.exp(-((X - 19.5) / np.maximum(4 + (Y - 42) * .4, 1)) ** 2) * .95)
    for x, y in ((9, 15), (13, 12), (29, 17)):
        for dx, dy in ((-2, -1), (-1, 0), (0, 1), (1, 0), (2, -1)): put(img, x + dx, y + dy, [50, 20, 60])
    return img
OLD = [('logo', 'Epic Logo', old_logo), ('epic', 'Epic', old_epic), ('crown', 'Royal Crown', old_crown), ('galaxy', 'Galaxy', old_galaxy), ('ender', 'Ender', old_ender),
       ('fire', 'Inferno', old_fire), ('diamond', 'Diamond', old_diamond), ('creeper', 'Creeper', old_creeper), ('sunset', 'Sunset', old_sunset)]

SHADE = 1 - .30 * np.exp(-np.minimum.reduce([X, W - 1 - X, Y, H - 1 - Y]) / 1.1)
def finish(img):
    """The last touch for every cape: a little more color and contrast, and darker edges like a hem."""
    img = np.clip(img, 0, 255); gray = (img @ [.3, .59, .11])[..., None]
    v = np.clip(gray + (img - gray) * 1.14, 0, 255) / 255
    return (v + .16 * v * (1 - v) * (2 * v - 1) * 2 + .02 * v) * 255 * SHADE[..., None]

def save(name, frames, ms):
    strip = Image.fromarray(np.concatenate(frames).round().clip(0, 255).astype(np.uint8), 'RGB')
    pal = strip.quantize(256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    colors = (pal.getpalette() + [0] * 768)[:768]
    raw = b'EC1' + bytes([len(frames)]) + ms.to_bytes(2, 'big') + bytes(colors) + pal.tobytes()
    data = gzip.compress(raw, 9, mtime=0)
    for d in (LAUNCHER, MOD):
        d.mkdir(parents=True, exist_ok=True)
        (d / (name + '.cape')).write_bytes(data)
    return len(data)

# how rare they are, like the emotes: 2 legendary, 1 rare (the other ones with an aura), 0 common. CapeArt.java has the same list
LEGENDARY = 'arcane angel phoenix dragoneye coderain magma blackhole storm dragon blade creeperboom'.split()

def rarity(id): return 2 if id in LEGENDARY else 1 if id in AURA else 0

if __name__ == '__main__':
    show = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else None
    total = 0
    for id, name, draw in NEW:
        frames = [np.clip(finish(draw(i / N)), 0, 255) for i in range(N)]
        size = save(id, frames, MS)
        total += size
        jump = [np.abs(frames[i] - frames[i - 1]).mean() for i in range(N)]
        print(f'{id:10} {size:6} bytes, change per frame {np.mean(jump[1:]):.1f}, at the loop {jump[0]:.1f}')
        if show: Image.fromarray(np.concatenate(frames, 1).clip(0, 255).astype(np.uint8)).save(show / (id + '.png'))
    for id, name, draw in OLD:
        face = np.clip(finish(draw(0)), 0, 255)
        total += save(id, [face], 1000)
        if show: Image.fromarray(face.astype(np.uint8)).save(show / (id + '.png'))
    (LAUNCHER / 'capes.json').write_text(json.dumps([{'id': i, 'name': n, 'rarity': rarity(i), 'animated': True, **({'aura': ['#' + c for c in AURA[i]]} if i in AURA else {})} for i, n, _ in NEW] + [{'id': i, 'name': n, 'rarity': 0} for i, n, _ in OLD], indent=1) + '\n')
    print(total, 'bytes together')
