"""Builds the art the older-version mod (1.8.9 - 1.19) needs from the modern theme art.

Run after make_art.py:  python3 mod/tools/make_legacy_art.py
Writes mod/src/core/resources/epiclauncher/legacy/*.png. These are loaded by the mod itself at runtime
(older loaders have no mod resource loading), and the buttons are painted onto the game's own
widgets texture in memory, so no Mojang art is shipped.
"""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'src', 'common', 'resources', 'assets')
OUT = os.path.join(ROOT, 'src', 'core', 'resources', 'epiclauncher', 'legacy')
os.makedirs(OUT, exist_ok=True)

WID = os.path.join(SRC, 'minecraft', 'textures', 'gui', 'sprites', 'widget')
for name in ['button', 'button_highlighted', 'button_disabled']:
    Image.open(os.path.join(WID, name + '.png')).convert('RGBA').save(os.path.join(OUT, name + '.png'))

# Old (1.8 - 1.19) title layout: a 256x256 sheet holding the 310x44 logo in two 155x44 halves,
# the second half at y=45. The modern logo is 256x44 (top of a 256x64 sheet), stored at 4x.
modern = Image.open(os.path.join(SRC, 'minecraft', 'textures', 'gui', 'title', 'minecraft.png')).convert('RGBA')
S = modern.width // 256
content = modern.crop((0, 0, 256 * S, 44 * S))
wide = Image.new('RGBA', (310 * S, 44 * S), (0, 0, 0, 0))
wide.paste(content, ((310 - 256) * S // 2, 0))
sheet = Image.new('RGBA', (256 * S, 256 * S), (0, 0, 0, 0))
sheet.paste(wide.crop((0, 0, 155 * S, 44 * S)), (0, 0))
sheet.paste(wide.crop((155 * S, 0, 310 * S, 44 * S)), (0, 45 * S))
sheet.save(os.path.join(OUT, 'title.png'))

Image.open(os.path.join(SRC, 'minecraft', 'textures', 'gui', 'title', 'edition.png')).convert('RGBA').save(os.path.join(OUT, 'edition.png'))
Image.open(os.path.join(SRC, 'epiclauncher', 'textures', 'logo.png')).convert('RGBA').save(os.path.join(OUT, 'logo.png'))
print('wrote', sorted(os.listdir(OUT)))
