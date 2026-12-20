"""Generates the Epic Launcher in-game theme textures.

Run: python3 mod/tools/make_art.py   (from the repo root)
Writes into mod/src/common/resources/assets/{minecraft,epiclauncher}/...
"""
import json
import os
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, 'src', 'common', 'resources', 'assets')
GUI = os.path.join(RES, 'minecraft', 'textures', 'gui')
WID = os.path.join(GUI, 'sprites', 'widget')
OWN = os.path.join(RES, 'epiclauncher', 'textures')
ICON = os.path.join(os.path.dirname(ROOT), 'build', 'icon.png')
FONT = '/usr/share/fonts/opentype/inter/InterDisplay-Black.otf'
FONT_B = '/usr/share/fonts/opentype/inter/InterDisplay-Bold.otf'

# Launcher palette (src/renderer/styles.css)
BG = (15, 17, 21)
PANEL = (27, 30, 36)
PANEL2 = (34, 38, 46)
LINE = (52, 58, 70)
PURPLE = (139, 92, 246)
PURPLE_D = (109, 63, 224)
PINK = (236, 72, 153)
ORANGE = (245, 158, 11)
WHITE = (255, 255, 255)


def save(img, path, meta=None):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    if meta is not None:
        with open(path + '.mcmeta', 'w') as f:
            json.dump(meta, f)


def nine(w, h, border):
    return {'gui': {'scaling': {'type': 'nine_slice', 'width': w, 'height': h, 'border': border}}}


def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(len(a)))


def vgrad(w, h, top, bottom, alpha=255):
    img = Image.new('RGBA', (w, h))
    px = img.load()
    for y in range(h):
        c = lerp(top, bottom, y / max(1, h - 1)) + (alpha,)
        for x in range(w):
            px[x, y] = c
    return img


def frame(img, color, alpha=255, round_corners=True):
    """1px border with cut corners, like a rounded rectangle at pixel scale."""
    w, h = img.size
    d = ImageDraw.Draw(img)
    c = color + (alpha,)
    d.line([(1, 0), (w - 2, 0)], c)
    d.line([(1, h - 1), (w - 2, h - 1)], c)
    d.line([(0, 1), (0, h - 2)], c)
    d.line([(w - 1, 1), (w - 1, h - 2)], c)
    if round_corners:
        for p in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)]:
            img.putpixel(p, (0, 0, 0, 0))
    return img


def button(kind):
    w, h = 200, 20
    if kind == 'normal':
        img = vgrad(w, h, (38, 42, 52), (26, 29, 36), 240)
        ImageDraw.Draw(img).line([(1, 1), (w - 2, 1)], (255, 255, 255, 22))
        frame(img, LINE)
        ImageDraw.Draw(img).line([(1, h - 2), (w - 2, h - 2)], (0, 0, 0, 90))
    elif kind == 'hover':
        img = vgrad(w, h, PURPLE, PURPLE_D, 255)
        ImageDraw.Draw(img).line([(1, 1), (w - 2, 1)], (255, 255, 255, 60))
        frame(img, (196, 181, 253))
        d = ImageDraw.Draw(img)
        for x in range(1, w - 1):
            d.point((x, h - 2), lerp(PINK, ORANGE, x / w) + (255,))
    else:  # disabled
        img = Image.new('RGBA', (w, h), (19, 21, 26, 220))
        frame(img, (36, 39, 46), round_corners=False)
    return img


def text_field(hover):
    img = Image.new('RGBA', (200, 20), BG + (245,))
    frame(img, PURPLE if hover else LINE, round_corners=False)
    return img


def slider_track(hover):
    img = vgrad(200, 20, (20, 22, 28), (15, 17, 21), 240)
    frame(img, (124, 92, 220) if hover else LINE, round_corners=False)
    return img


def slider_handle(hover):
    img = vgrad(8, 20, ORANGE if hover else PURPLE, PINK, 255)
    frame(img, (255, 255, 255) if hover else (196, 181, 253), alpha=200)
    ImageDraw.Draw(img).line([(2, 1), (5, 1)], (255, 255, 255, 80))
    return img


def checkbox(selected, hover):
    img = Image.new('RGBA', (20, 20), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    fill = (PURPLE if selected else (24, 27, 33)) + (255,)
    d.rectangle([1, 1, 18, 18], fill)
    frame(img, (196, 181, 253) if hover else (LINE if not selected else (167, 139, 250)))
    if selected:
        d.line([(5, 10), (8, 13), (14, 6)], WHITE + (255,), width=2)
    return img


def tab(selected, hover):
    w, h = 130, 24
    base = PANEL2 if (selected or hover) else PANEL
    img = Image.new('RGBA', (w, h), base + (235,))
    d = ImageDraw.Draw(img)
    d.line([(1, 0), (w - 2, 0)], LINE + (255,))
    d.line([(0, 1), (0, h - 1)], LINE + (255,))
    d.line([(w - 1, 1), (w - 1, h - 1)], LINE + (255,))
    img.putpixel((0, 0), (0, 0, 0, 0)); img.putpixel((w - 1, 0), (0, 0, 0, 0))
    if selected:
        for x in range(1, w - 1):
            c = lerp(PURPLE, PINK, x / w) + (255,)
            d.point((x, 1), c); d.point((x, 2), c)
    elif hover:
        d.line([(1, 1), (w - 2, 1)], PURPLE + (255,))
    else:
        d.line([(0, h - 1), (w - 1, h - 1)], LINE + (255,))
    return img


def scroller():
    img = Image.new('RGBA', (6, 32), PURPLE + (255,))
    frame(img, (196, 181, 253), alpha=180)
    return img


def scroller_bg():
    img = Image.new('RGBA', (6, 32), (10, 11, 14, 200))
    return img


def tile(color, alpha, noise=0, seed=1):
    rng = np.random.default_rng(seed)
    a = np.zeros((16, 16, 4), dtype=np.uint8)
    a[..., :3] = color
    a[..., 3] = alpha
    if noise:
        n = rng.integers(-noise, noise + 1, (16, 16))
        for i in range(3):
            a[..., i] = np.clip(a[..., i].astype(int) + n, 0, 255)
    return Image.fromarray(a, 'RGBA')


def separator(top_line):
    img = Image.new('RGBA', (32, 2), (0, 0, 0, 0))
    hi = (167, 139, 250, 140)
    lo = (0, 0, 0, 170)
    for x in range(32):
        img.putpixel((x, 0), hi if top_line else lo)
        img.putpixel((x, 1), lo if top_line else hi)
    return img


def cube():
    src = Image.open(ICON).convert('RGBA')
    a = np.array(src).astype(int)
    mask = (a[..., :3].max(axis=2) > 85) & (a[..., 3] > 0)
    m = Image.fromarray((mask * 255).astype('uint8')).filter(ImageFilter.MedianFilter(5))
    out = src.copy(); out.putalpha(m)
    out = out.crop(m.getbbox())
    w, h = out.size; s = max(w, h)
    sq = Image.new('RGBA', (s, s)); sq.paste(out, ((s - w) // 2, (s - h) // 2))
    return sq


def gradient_text(text, font, colors, stroke=0):
    tmp = Image.new('L', (10, 10))
    bbox = ImageDraw.Draw(tmp).textbbox((0, 0), text, font=font, stroke_width=stroke)
    w, h = bbox[2] - bbox[0], bbox[3] - bbox[1]
    mask = Image.new('L', (w, h))
    ImageDraw.Draw(mask).text((-bbox[0], -bbox[1]), text, font=font, fill=255)
    grad = Image.new('RGBA', (w, h))
    gp = grad.load()
    for x in range(w):
        t = x / max(1, w - 1)
        if len(colors) == 1:
            c = colors[0]
        else:
            seg = min(int(t * (len(colors) - 1)), len(colors) - 2)
            lt = t * (len(colors) - 1) - seg
            c = lerp(colors[seg], colors[seg + 1], lt)
        for y in range(h):
            gp[x, y] = c + (255,)
    grad.putalpha(mask)
    return grad, mask


def title_logo(cube_img):
    W, H = 1024, 256          # texture is 256x64 GUI units; 256x44 are shown
    VIS = 176
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    c = cube_img.resize((150, 150), Image.LANCZOS)
    gap, sp = 24, 26
    size = 112
    while True:  # shrink the words until everything fits with a margin
        f = ImageFont.truetype(FONT, size)
        epic, epic_m = gradient_text('EPIC', f, [PURPLE, PINK])
        launch, launch_m = gradient_text('LAUNCHER', f, [PINK, ORANGE])
        total = c.width + gap + epic.width + sp + launch.width
        if total <= W - 40:
            break
        size -= 2
    x0 = (W - total) // 2
    ty = (VIS - epic.height) // 2 + 4
    layer = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    layer.alpha_composite(c, (x0, (VIS - c.height) // 2 + 2))
    tx = x0 + c.width + gap
    layer.alpha_composite(epic, (tx, ty))
    layer.alpha_composite(launch, (tx + epic.width + sp, ty))
    # dark outline + drop shadow so it reads on any background
    alpha = layer.split()[3]
    outline = alpha.filter(ImageFilter.MaxFilter(9))
    shadow = Image.new('RGBA', (W, H), (8, 6, 16, 0)); shadow.putalpha(outline.point(lambda v: int(v * 0.85)))
    drop = Image.new('RGBA', (W, H), (0, 0, 0, 0)); drop.putalpha(outline.filter(ImageFilter.GaussianBlur(8)).point(lambda v: int(v * 0.6)))
    img.alpha_composite(drop, (0, 10))
    img.alpha_composite(shadow)
    img.alpha_composite(layer)
    return img


def edition():
    W, H = 512, 64            # 128x16 GUI units, 128x14 shown
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    f = ImageFont.truetype(FONT_B, 34)
    text = 'MINECRAFT  JAVA EDITION'
    d = ImageDraw.Draw(img)
    bbox = d.textbbox((0, 0), text, font=f)
    w = bbox[2] - bbox[0]
    x = (W - w) // 2 - bbox[0]
    y = (56 - (bbox[3] - bbox[1])) // 2 - bbox[1] + 4
    d.text((x, y), text, font=f, fill=(235, 230, 255, 255), stroke_width=4, stroke_fill=(10, 8, 18, 230))
    return img


def main():
    save(button('normal'), os.path.join(WID, 'button.png'), nine(200, 20, 3))
    save(button('hover'), os.path.join(WID, 'button_highlighted.png'), nine(200, 20, 3))
    save(button('disabled'), os.path.join(WID, 'button_disabled.png'), nine(200, 20, 1))
    save(text_field(False), os.path.join(WID, 'text_field.png'), nine(200, 20, 1))
    save(text_field(True), os.path.join(WID, 'text_field_highlighted.png'), nine(200, 20, 1))
    save(slider_track(False), os.path.join(WID, 'slider.png'), nine(200, 20, 1))
    save(slider_track(True), os.path.join(WID, 'slider_highlighted.png'), nine(200, 20, 1))
    hb = {'left': 2, 'top': 2, 'right': 2, 'bottom': 3}
    save(slider_handle(False), os.path.join(WID, 'slider_handle.png'), nine(8, 20, hb))
    save(slider_handle(True), os.path.join(WID, 'slider_handle_highlighted.png'), nine(8, 20, hb))
    save(checkbox(False, False), os.path.join(WID, 'checkbox.png'))
    save(checkbox(False, True), os.path.join(WID, 'checkbox_highlighted.png'))
    save(checkbox(True, False), os.path.join(WID, 'checkbox_selected.png'))
    save(checkbox(True, True), os.path.join(WID, 'checkbox_selected_highlighted.png'))
    tb = {'left': 2, 'top': 2, 'right': 2, 'bottom': 0}
    save(tab(False, False), os.path.join(WID, 'tab.png'), nine(130, 24, tb))
    save(tab(False, True), os.path.join(WID, 'tab_highlighted.png'), nine(130, 24, tb))
    save(tab(True, False), os.path.join(WID, 'tab_selected.png'), nine(130, 24, tb))
    save(tab(True, True), os.path.join(WID, 'tab_selected_highlighted.png'), nine(130, 24, tb))
    save(scroller(), os.path.join(WID, 'scroller.png'), nine(6, 32, 1))
    save(scroller_bg(), os.path.join(WID, 'scroller_background.png'), nine(6, 32, 1))

    save(tile((18, 14, 32), 150, 3, 1), os.path.join(GUI, 'menu_background.png'))
    save(tile((12, 10, 22), 190, 3, 2), os.path.join(GUI, 'menu_list_background.png'))
    save(tile((18, 14, 32), 110, 3, 3), os.path.join(GUI, 'inworld_menu_background.png'))
    save(tile((12, 10, 22), 150, 3, 4), os.path.join(GUI, 'inworld_menu_list_background.png'))
    save(tile((22, 18, 38), 200, 2, 5), os.path.join(GUI, 'tab_header_background.png'))
    save(separator(True), os.path.join(GUI, 'header_separator.png'))
    save(separator(False), os.path.join(GUI, 'footer_separator.png'))
    save(separator(True), os.path.join(GUI, 'inworld_header_separator.png'))
    save(separator(False), os.path.join(GUI, 'inworld_footer_separator.png'))

    cb = cube()
    logo = title_logo(cb)
    save(logo, os.path.join(GUI, 'title', 'minecraft.png'))
    save(logo, os.path.join(GUI, 'title', 'minceraft.png'))
    save(edition(), os.path.join(GUI, 'title', 'edition.png'))

    save(cb.resize((64, 64), Image.LANCZOS), os.path.join(OWN, 'logo.png'))
    save(Image.open(ICON).convert('RGBA').resize((128, 128), Image.LANCZOS),
         os.path.join(RES, 'epiclauncher', 'icon.png'))
    print('art written to', RES)


if __name__ == '__main__':
    main()
