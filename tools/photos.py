"""Turn downloaded Commons photos into light, TV-ready wallpapers.

python3 -I photos.py <full dir> <candidates.json> <out drawable dir>
Each image: crop to 16:9 (per-image vertical focus), 1920x1080, gently darkened
with a soft vignette so the clock, prayer row and dock always read, then saved
as a progressive JPEG around 200-300 KB so the TV decodes it quickly.
"""
import json, os, sys
from PIL import Image, ImageEnhance, ImageFilter
import numpy as np

src, cand, out = sys.argv[1:4]
c = json.load(open(cand))
# index -> vertical focus (0 top .. 1 bottom); default centre
FOCUS = {7: .45, 38: .55, 65: .6, 26: .55, 76: .6, 61: .5, 55: .45, 39: .6, 71: .55,
         29: .5, 98: .5, 112: .5, 92: .55, 94: .45, 93: .55, 16: .45, 18: .5}
ORDER = [7, 37, 38, 43, 84, 85, 89, 88, 20, 65, 26, 76, 61, 55, 39, 71, 29, 98, 112, 92, 94, 93, 16, 18]
W, H = 1920, 1080

yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
# darker towards the top-left (clock), the bottom (prayer row + dock) and the edges
vign = 1 - 0.35 * (((xx - W / 2) / (W / 2)) ** 2 + ((yy - H / 2) / (H / 2)) ** 2) / 2
topleft = 1 - 0.25 * np.clip(1 - np.hypot(xx / 1100, yy / 520), 0, 1)
bottom = 1 - 0.30 * np.clip((yy - H * 0.55) / (H * 0.45), 0, 1)
mask = (vign * topleft * bottom)[..., None]

credits = []
for n, idx in enumerate(ORDER, start=13):
    im = Image.open(os.path.join(src, f'{idx}.jpg')).convert('RGB')
    r = max(W / im.width, H / im.height)
    im = im.resize((round(im.width * r), round(im.height * r)), Image.LANCZOS)
    left = (im.width - W) // 2
    top = int((im.height - H) * FOCUS.get(idx, .5))
    im = im.crop((left, top, left + W, top + H))
    im = ImageEnhance.Brightness(im).enhance(0.86)
    im = ImageEnhance.Color(im).enhance(0.95)
    a = np.asarray(im).astype(np.float32) * mask
    im = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))
    path = os.path.join(out, f'wp_{n:02d}.jpg')
    q = 82
    while True:
        im.save(path, 'JPEG', quality=q, progressive=True, optimize=True)
        if os.path.getsize(path) <= 330_000: break
        if q <= 70:
            # very detailed photo: soften a touch (also calmer behind the UI) and retry
            im = im.filter(ImageFilter.GaussianBlur(0.8)); q = 78
            im.save(path, 'JPEG', quality=q, progressive=True, optimize=True)
            break
        q -= 4
    x = c[idx]
    credits.append(f"wp_{n:02d}.jpg  {x['title'][5:]}  by {x['artist'] or 'unknown'}  ({x['lic']})  {x['page']}")
    print(f"wp_{n:02d}  {os.path.getsize(path)//1024} KB  q{q}  {x['title'][5:60]}")
open(os.path.join(os.path.dirname(cand), 'CREDITS.txt'), 'w').write(
    "Wallpaper photos from Wikimedia Commons (Featured pictures). Licences as listed.\n\n" + "\n".join(credits) + "\n")
