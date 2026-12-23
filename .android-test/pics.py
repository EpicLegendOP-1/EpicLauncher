"""Artifacts can't be downloaded from where this is read, so the screenshots also go into the log."""
import base64, glob, io
from PIL import Image
for f in sorted(glob.glob('shots/*.png')):
    try: i = Image.open(f).convert('RGB')
    except Exception as e: print('bad', f, e); continue
    i.thumbnail((1000, 1000)); b = io.BytesIO(); i.save(b, 'WEBP', quality=60)
    s = base64.b64encode(b.getvalue()).decode()
    print('PIC', f.split('/')[-1], 'BEGIN')
    for k in range(0, len(s), 4000): print('PIC', s[k:k + 4000])
    print('PIC END')
