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
def smooth(a, b, v): t = np.clip((v - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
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
    n = drift(t, 1, 0, 31, 10, 4)
    img = ramp(Y / H, '0b1020', '1a2440', '0a0f1e')
    img = mix(img, ramp(steps(n, 8), '141a2c', '3a4767', '7385ad'), smooth(30, 8, Y + 8 * n) * .95)
    f = int(round(t * N)) % N
    for start, seed, x0 in ((4, 40, 14), (15, 47, 26)):
        age = (f - start) % N
        if age > 5: continue
        power = [1, .75, .95, .5, .25, .1][age]
        img = mix(img, [150, 170, 255], np.full((H, W), .16 * power) * smooth(64, 0, Y))
        r = np.random.default_rng(seed)
        x, fork = float(x0), None
        for y in range(16, 60):
            x += r.choice([-1, -1, 0, 1, 1]) + .15 * (20 - x) / 10
            for dx, a in ((-2, .15), (-1, .4), (0, 1), (1, .4), (2, .15)): put(img, x + dx, y, [225, 232, 255] if dx == 0 else [139, 120, 255], a * power)
            if y == 32: fork = [x, r.choice([-1, 1])]
            if fork and y < 47:
                fork[0] += fork[1] * r.choice([0, 1, 1])
                put(img, fork[0], y, [190, 200, 255], .8 * power)
    r = np.random.default_rng(33)
    for _ in range(34):
        x, y, k = r.integers(0, W), r.random() * H, r.integers(2, 4)
        yy = (y + k * H * t) % H
        for i in range(3): put(img, x - i * .4, yy - i, [140, 165, 215], .42 - i * .12)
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

NEW = [
    ('epicflow', 'Epic Flow', epicflow), ('nebula', 'Nebula', nebula), ('blackhole', 'Black Hole', blackhole), ('magma', 'Magma', magma),
    ('wildfire', 'Wildfire', wildfire), ('storm', 'Thunderstorm', storm), ('aurora', 'Aurora', aurora), ('ocean', 'Deep Ocean', ocean),
    ('sakura', 'Cherry Blossom', sakura), ('snow', 'Snowy Night', snow), ('synthwave', 'Synthwave', synthwave), ('coderain', 'Code Rain', coderain),
]
# The first Epic Capes (1.3.0). They stand still and are read from their 64 x 32 pictures.
OLD = [('logo', 'Epic Logo'), ('epic', 'Epic'), ('crown', 'Royal Crown'), ('galaxy', 'Galaxy'), ('ender', 'Ender'), ('fire', 'Inferno'),
       ('diamond', 'Diamond'), ('creeper', 'Creeper'), ('sunset', 'Sunset')]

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

if __name__ == '__main__':
    show = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else None
    total = 0
    for id, name, draw in NEW:
        frames = [draw(i / N) for i in range(N)]
        size = save(id, frames, MS)
        total += size
        jump = [np.abs(frames[i] - frames[i - 1]).mean() for i in range(N)]
        print(f'{id:10} {size:6} bytes, change per frame {np.mean(jump[1:]):.1f}, at the loop {jump[0]:.1f}')
        if show: Image.fromarray(np.concatenate(frames, 1).clip(0, 255).astype(np.uint8)).save(show / (id + '.png'))
    for id, name in OLD:
        face = Image.open(LAUNCHER / (id + '.png')).convert('RGB').crop((1, 1, 11, 17)).resize((W, H), Image.NEAREST)
        total += save(id, [np.array(face, float)], 1000)
    (LAUNCHER / 'capes.json').write_text(json.dumps([{'id': i, 'name': n, 'animated': True} for i, n, _ in NEW] + [{'id': i, 'name': n} for i, n in OLD], indent=1) + '\n')
    print(total, 'bytes together')
