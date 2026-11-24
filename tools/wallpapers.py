#!/usr/bin/env python3
"""Procedural wallpapers for the TV launcher (1920x1080).

wp_01..04  landscapes   (dunes at dusk, ridges at dawn, sea at blue hour, misty hills at night)
wp_05..08  geometric    (8-fold and 12-fold star lattices built with the
                         polygons-in-contact construction on 4.8.8 and 4.6.12 tilings)
wp_09..12  more nature  (birds over a dawn sea, gazelles on a dune ridge, pine ridges in fog,
                         the Milky Way over still water)

Everything is rendered at 2x in float and downscaled with LANCZOS, then grained and
dithered before JPEG encoding. Needs only Pillow + numpy. Downloads nothing.

Usage: python3 wallpapers.py [numbers...]     e.g. `wallpapers.py 5 6` to redo two of them
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1920, 1080
SS = 2
WW, HH = W * SS, H * SS
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))  # the repo folder
OUT = os.path.join(ROOT, "launcher/res/drawable-nodpi")
SHEET = os.path.join(ROOT, "wallpapers-contact.jpg")  # preview sheet, not committed
MAX_BYTES = 450 * 1024

X2 = np.arange(WW, dtype=np.float32)[None, :]
Y2 = np.arange(HH, dtype=np.float32)[:, None]
X1 = np.arange(W, dtype=np.float32)[None, :]
Y1 = np.arange(H, dtype=np.float32)[:, None]


# ----------------------------------------------------------------- helpers

def smoothstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def mix(a, b, t):
    return a + (b - a) * t


def col(*c):
    return np.array(c, dtype=np.float32)


def hexcol(h):
    h = h.lstrip("#")
    return col(*[int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)])


def vgrad(stops, n=HH, blur=0.035):
    """Vertical gradient (n,1,3). Stops are (position 0..1, rgb). The profile is
    gaussian-smoothed so there are no kinks (Mach bands) at the stops."""
    pos = [s[0] for s in stops]
    cols = np.array([s[1] for s in stops], dtype=np.float32)
    y = np.linspace(0, 1, n)
    prof = np.stack([np.interp(y, pos, cols[:, i]) for i in range(3)], 1)
    sig = max(blur * n, 1.0)
    r = int(sig * 3)
    k = np.exp(-0.5 * (np.arange(-r, r + 1) / sig) ** 2)
    k /= k.sum()
    pad = np.pad(prof, ((r, r), (0, 0)), mode="edge")
    prof = np.stack([np.convolve(pad[:, i], k, mode="valid") for i in range(3)], 1)
    return prof.astype(np.float32)[:, None, :]


def noise2(h, w, cx, cy, rng):
    small = rng.random((int(h / cy) + 3, int(w / cx) + 3)).astype(np.float32)
    return np.asarray(Image.fromarray(small).resize((w, h), Image.BICUBIC))


def fbm2(h, w, cx, cy, rng, octaves=4, gain=0.5):
    out = np.zeros((h, w), np.float32)
    amp, tot = 1.0, 0.0
    for o in range(octaves):
        out += amp * noise2(h, w, max(cx / 2 ** o, 2), max(cy / 2 ** o, 2), rng)
        tot += amp
        amp *= gain
    return out / tot


def noise1(n, cells, rng):
    cells = max(int(cells), 1)
    pts = rng.random(cells + 4)
    x = np.linspace(0, cells, n)
    i = np.minimum(np.floor(x).astype(int), cells - 1)
    f = x - i
    p0, p1, p2, p3 = pts[i], pts[i + 1], pts[i + 2], pts[i + 3]
    return 0.5 * (2 * p1 + (-p0 + p2) * f + (2 * p0 - 5 * p1 + 4 * p2 - p3) * f * f
                  + (-p0 + 3 * p1 - 3 * p2 + p3) * f ** 3)


def fbm1(n, cells, rng, octaves=4, gain=0.5, ridged=False):
    """1D fractal noise, roughly in [-1, 1]."""
    out = np.zeros(n)
    amp, tot = 1.0, 0.0
    for o in range(octaves):
        v = noise1(n, cells * 2 ** o, rng) - 0.5
        if ridged:
            v = 0.5 - 2.0 * np.abs(v)
        out += amp * v
        tot += amp
        amp *= gain
    return (2.0 * out / tot).astype(np.float32)


def down(a):
    """LANCZOS downscale of a float 2x array (HH,WW[,3]) to (H,W[,3])."""
    if a.ndim == 2:
        return np.asarray(Image.fromarray(np.ascontiguousarray(a, dtype=np.float32))
                          .resize((W, H), Image.LANCZOS))
    return np.stack([down(a[..., i]) for i in range(a.shape[2])], -1)


def vignette(img, strength=0.35):
    r2 = ((X1 - W / 2) / (W / 2)) ** 2 + ((Y1 - H / 2) / (H / 2)) ** 2
    v = 1.0 - strength * smoothstep(0.25, 2.0, r2)
    return img * v[..., None]


def finish(img, rng, grain=0.0065, vig=0.35):
    """Vignette, film grain (mostly luma), dither, quantise."""
    img = vignette(np.clip(img, 0, 1), vig)
    g = rng.normal(0, grain, (H, W, 1)).astype(np.float32)
    c = rng.normal(0, grain * 0.3, (H, W, 3)).astype(np.float32)
    # grain reads stronger in the shadows; scale it a touch with brightness
    lum = img.mean(-1, keepdims=True)
    img = img + (g + c) * (0.75 + 0.9 * lum)
    img = img * 255.0 + rng.random((H, W, 3)).astype(np.float32) - 0.5
    return Image.fromarray(np.clip(np.round(img), 0, 255).astype(np.uint8), "RGB")


def glow(cx, cy, sx, sy, X=X2, Y=Y2):
    return np.exp(-(((X - cx) / sx) ** 2 + ((Y - cy) / sy) ** 2)).astype(np.float32)


def paint(img, mask, colour):
    """img = lerp(img, colour, mask); colour may be (3,) or (h,w,3)."""
    m = mask[..., None]
    img *= (1.0 - m)
    img += m * colour
    return img


# -------------------------------------------------------------- landscapes

def wp_01(rng):
    """Desert dunes at dusk."""
    sky = vgrad([(0.00, hexcol("#120f22")), (0.16, hexcol("#1d1730")),
                 (0.32, hexcol("#3c2440")), (0.44, hexcol("#7c3f4a")),
                 (0.52, hexcol("#c06c4c")), (0.585, hexcol("#eaa765")),
                 (0.64, hexcol("#f2bf7e")), (1.00, hexcol("#f2bf7e"))], blur=0.03)
    img = np.broadcast_to(sky, (HH, WW, 3)).copy()
    gx, gy = 0.63 * WW, 0.60 * HH
    img += glow(gx, gy, 0.34 * WW, 0.12 * HH)[..., None] * col(0.16, 0.10, 0.03)
    img += glow(gx, gy, 0.10 * WW, 0.035 * HH)[..., None] * col(0.10, 0.08, 0.05)
    # thin veil of high cloud catching the last light
    veil = fbm2(HH, WW, 1500, 60, rng, 4)
    band = glow(0, 0.43 * HH, 1e9, 0.09 * HH)
    img += (smoothstep(0.50, 0.78, veil) * band * 0.10)[..., None] * col(1.0, 0.62, 0.45)

    # (base, amplitude, cells, lit colour, shade colour, haze)
    layers = [
        (0.600, 0.022, 2.2, "#c9805a", "#9a5a50", 0.55),
        (0.632, 0.030, 2.6, "#b06a4c", "#74404a", 0.38),
        (0.672, 0.040, 2.0, "#93513f", "#4e2a3c", 0.22),
        (0.722, 0.052, 1.7, "#6f3b34", "#33192c", 0.10),
        (0.790, 0.060, 1.4, "#4a2729", "#1f1020", 0.04),
        (0.880, 0.070, 1.2, "#2c1820", "#120a16", 0.00),
    ]
    haze_c = hexcol("#e8a070")
    for i, (base, amp, cells, lit, shade, haze) in enumerate(layers):
        shape = fbm1(WW, cells, rng, octaves=2, gain=0.35)
        # wind-cut crests: fold a slow wave so ridgelines get soft asymmetric peaks
        ph = rng.random() * 6.28
        xs = np.linspace(0, 1, WW)
        crest = 1.0 - np.abs(np.sin(xs * math.pi * (cells * 0.9) + ph + 0.6 * shape)) ** 1.4
        ridge = (base + amp * (0.55 * shape - 0.75 * crest)) * HH
        d = Y2 - ridge[None, :]
        m = np.clip(d + 0.5, 0, 1)
        # the lit windward face runs from the crest down to a slip-face line that
        # swings away from the crest and back, which is what reads as "dune"
        sweep = np.clip(noise1(WW, cells * 1.25, rng), 0, 1) ** 1.7
        g = ((0.003 + (0.030 + 0.012 * i) * sweep) * HH).astype(np.float32)[None, :]
        side = (0.45 + 0.55 * smoothstep(0.2, 0.8, noise1(WW, cells * 1.1, rng))).astype(np.float32)[None, :]
        dd = np.maximum(d, 0)
        lit_c, shade_c = hexcol(lit), hexcol(shade)
        face = mix(lit_c, mix(lit_c, shade_c, 0.55), (np.clip(dd / g, 0, 1) ** 0.8)[..., None])
        face = mix(shade_c, face, side[..., None])
        slip = np.clip(d - g + 0.5, 0, 1)
        bounce = 0.16 * np.exp(-np.maximum(d - g, 0) / (0.035 * HH))
        shadow = mix(shade_c, lit_c, bounce[..., None]) * (1.0 - 0.40 * smoothstep(0, 0.20 * HH, d))[..., None]
        c = mix(face, shadow, slip[..., None])
        c = mix(c, haze_c, haze * np.exp(-dd / (0.05 * HH))[..., None] * 0.6 + haze * 0.25)
        paint(img, m, c)
    return finish(down(img), rng, vig=0.42)


def wp_02(rng):
    """Layered mountain ridges at dawn, haze pooling in the valleys."""
    sky = vgrad([(0.00, hexcol("#141a2c")), (0.18, hexcol("#222b44")),
                 (0.34, hexcol("#465070")), (0.46, hexcol("#8d7f96")),
                 (0.54, hexcol("#d9a48e")), (0.60, hexcol("#f3c9a0")),
                 (1.00, hexcol("#f3c9a0"))], blur=0.03)
    img = np.broadcast_to(sky, (HH, WW, 3)).copy()
    gx, gy = 0.66 * WW, 0.565 * HH
    img += glow(gx, gy, 0.30 * WW, 0.10 * HH)[..., None] * col(0.14, 0.10, 0.04)
    img += glow(gx, gy, 0.07 * WW, 0.03 * HH)[..., None] * col(0.12, 0.11, 0.08)

    n = 8
    far, near = hexcol("#9d94b6"), hexcol("#0a0f1e")
    haze_far, haze_near = hexcol("#f0c8a8"), hexcol("#2a3960")
    mist = fbm2(HH, WW, 1400, 110, rng, 4)
    for i in range(n):
        f = i / (n - 1)
        base = 0.515 + 0.39 * f ** 1.15
        amp = 0.050 + 0.022 * math.sin(f * 3.0)
        cells = 3.0 + 2.5 * f
        shape = 0.75 * fbm1(WW, cells, rng, octaves=6, gain=0.5, ridged=(i < 6)) \
            + 0.45 * fbm1(WW, 1.6, rng, octaves=2)
        ridge = (base - amp * shape) * HH
        d = Y2 - ridge[None, :]
        m = np.clip(d + 0.5, 0, 1)
        crest = mix(far, near, f ** 0.75)
        haze = mix(haze_far, haze_near, f ** 0.6)
        hz = (0.70 * (1 - f) ** 1.3 + 0.22) * (1.0 - np.exp(-np.maximum(d, 0) / (0.085 * HH)))
        hz = hz * (0.55 + 0.9 * mist)
        c = mix(crest, haze, np.clip(hz, 0, 1)[..., None])
        paint(img, m, c)
    return finish(down(img), rng, vig=0.42)


def _tile_noise(T, rng):
    out = np.zeros((T, T), np.float32)
    amp, tot = 1.0, 0.0
    for n in (8, 16, 32, 64):
        s = T // n
        small = np.pad(rng.random((n, n)).astype(np.float32), 2, mode="wrap")
        big = np.asarray(Image.fromarray(small).resize(((n + 4) * s, (n + 4) * s), Image.BICUBIC))
        out += amp * big[2 * s:2 * s + T, 2 * s:2 * s + T]
        tot += amp
        amp *= 0.55
    return out / tot


def _sample(tex, u, v):
    T = tex.shape[0]
    u = u * T
    v = v * T
    iu = np.floor(u).astype(np.int64)
    iv = np.floor(v).astype(np.int64)
    fu = (u - iu).astype(np.float32)
    fv = (v - iv).astype(np.float32)
    iu %= T
    iv %= T
    iu1 = (iu + 1) % T
    iv1 = (iv + 1) % T
    a = tex[iv, iu] * (1 - fu) + tex[iv, iu1] * fu
    b = tex[iv1, iu] * (1 - fu) + tex[iv1, iu1] * fu
    return a * (1 - fv) + b * fv


def wp_03(rng):
    """Calm sea horizon at blue hour."""
    hz = 0.565
    yh = int(hz * HH)
    sky = vgrad([(0.00, hexcol("#060b1c")), (0.18, hexcol("#0b1630")),
                 (0.36, hexcol("#17294e")), (0.48, hexcol("#3a4c78")),
                 (0.535, hexcol("#7f7c9c")), (0.565, hexcol("#c79f9c")),
                 (1.00, hexcol("#c79f9c"))], blur=0.028)
    img = np.broadcast_to(sky, (HH, WW, 3)).copy()
    gx = 0.60 * WW
    img += glow(gx, hz * HH, 0.30 * WW, 0.055 * HH)[..., None] * col(0.16, 0.10, 0.06)
    # long, low cloud bars just above the horizon
    bars = fbm2(HH, WW, 1800, 44, rng, 4)
    band = glow(0, 0.475 * HH, 1e9, 0.06 * HH)
    cl = smoothstep(0.50, 0.72, bars) * band
    paint(img, cl * 0.55, hexcol("#2a3558"))
    img += (smoothstep(0.55, 0.8, bars) * glow(gx, 0.50 * HH, 0.3 * WW, 0.04 * HH) * 0.08)[..., None] \
        * col(1.0, 0.7, 0.6)

    # sea
    rows = HH - yh
    Ys = Y2[yh:, :]
    dy = (Ys - yh) / rows
    sea = vgrad([(0.00, hexcol("#6f7694")), (0.035, hexcol("#3c4d76")),
                 (0.14, hexcol("#1b2c52")), (0.40, hexcol("#0c1830")),
                 (1.00, hexcol("#050a16"))], n=rows, blur=0.012)
    sea = np.broadcast_to(sea, (rows, WW, 3)).copy()
    tex = _tile_noise(512, rng)
    z = 1.0 / (dy + 0.06)
    # no perspective in u: ripples flatten into long lines toward the horizon
    u = X2 / WW * 2.4 + 0.0 * z
    v = z * 3.2
    rip = 0.6 * _sample(tex, u, v) + 0.4 * _sample(tex, u * 2.7 + 0.37, v * 2.1 + 0.11)
    rip = smoothstep(0.47, 0.70, rip)
    width = (0.10 + 0.34 * dy) * WW
    column = np.exp(-((X2 - gx) / width) ** 2) * np.exp(-dy * 3.0)
    column = column * (0.45 + 1.1 * _sample(tex, u * 0.35 + 0.5, v * 0.10 + 0.3))
    amount = (0.06 + 0.34 * column) * smoothstep(0.0, 0.05, dy) * (1.0 - 0.75 * smoothstep(0.25, 0.9, dy))
    sea += (rip * amount)[..., None] * col(0.80, 0.62, 0.62)
    sea += (column * 0.045)[..., None] * col(0.85, 0.60, 0.55)
    # faint dark swell lines
    sea *= (1.0 - 0.10 * (1 - rip) * smoothstep(0.02, 0.3, dy))[..., None]
    img[yh:] = sea
    # soften the waterline, then a far headland on the right
    line = np.exp(-((Y2 - yh) / 2.2) ** 2)
    paint(img, line * 0.35, hexcol("#8f8aa6"))
    xs = np.linspace(0, 1, WW)
    hl = (0.012 + 0.016 * (fbm1(WW, 5, rng, 4) * 0.5 + 0.5)) * smoothstep(0.70, 0.86, xs) * HH
    hl = hl.astype(np.float32)
    m = np.clip(Y2 - (yh - hl[None, :]) + 0.5, 0, 1) * np.clip(yh + 1.5 - Y2, 0, 1) * (hl[None, :] > 0.6)
    paint(img, m.astype(np.float32) * 0.92, hexcol("#232d4c"))
    return finish(down(img), rng, vig=0.45)


def wp_04(rng):
    """Misty rolling hills at night, a few stars."""
    sky = vgrad([(0.00, hexcol("#04070f")), (0.20, hexcol("#070d1a")),
                 (0.40, hexcol("#0e1a2c")), (0.56, hexcol("#1b2f44")),
                 (0.66, hexcol("#2a4358")), (1.00, hexcol("#2a4358"))], blur=0.04)
    img = np.broadcast_to(sky, (HH, WW, 3)).copy()
    mx, my = 0.60 * WW, 0.235 * HH
    img += glow(mx, my, 0.26 * WW, 0.30 * HH)[..., None] * col(0.030, 0.050, 0.070)
    img += glow(mx, my, 0.045 * WW, 0.08 * HH)[..., None] * col(0.060, 0.075, 0.090)
    # stars: sparse, mostly small, none in the clock corner
    n = 0
    while n < 46:
        sx, sy = rng.random() * WW, rng.random() ** 1.3 * 0.50 * HH
        if sx < 760 * SS and sy < 330 * SS:
            continue
        if math.hypot(sx - mx, sy - my) < 0.07 * WW:
            continue
        b = 0.10 + 0.55 * rng.random() ** 3
        r = 1.5 + 1.4 * rng.random() + 2.0 * b
        x0, x1 = int(max(sx - 5 * r, 0)), int(min(sx + 5 * r, WW))
        y0, y1 = int(max(sy - 5 * r, 0)), int(min(sy + 5 * r, HH))
        g = glow(sx, sy, r, r, X2[:, x0:x1], Y2[y0:y1, :])
        fade = 1.0 - 0.7 * sy / (0.50 * HH)
        tint = mix(col(0.80, 0.88, 1.0), col(1.0, 0.93, 0.82), rng.random())
        img[y0:y1, x0:x1] += g[..., None] * tint * b * fade
        n += 1
    # the moon: a small soft disc, not a crescent
    r = 0.0088 * WW
    dist = np.hypot(X2 - mx, Y2 - my)
    disc = smoothstep(-2.5, 2.5, r - dist)
    face = fbm2(HH // 8, WW // 8, 14, 14, rng, 3)
    face = np.asarray(Image.fromarray(face).resize((WW, HH), Image.BICUBIC))
    paint(img, disc * 0.94, hexcol("#dfe6ea")[None, None, :] * (0.86 + 0.22 * face)[..., None])

    n_l = 7
    far, near = hexcol("#27404f"), hexcol("#03060b")
    mist_c_far, mist_c_near = hexcol("#587584"), hexcol("#162636")
    mist = fbm2(HH, WW, 1700, 90, rng, 4)
    for i in range(n_l):
        f = i / (n_l - 1)
        base = 0.585 + 0.35 * f ** 1.1
        amp = 0.060 + 0.025 * f
        shape = fbm1(WW, 1.8 + 1.4 * f, rng, octaves=4, gain=0.42)
        ridge = (base - amp * shape) * HH
        d = Y2 - ridge[None, :]
        # crests stay crisp in places and dissolve into the mist in others
        soft = 0.6 + 0.030 * HH * (1 - f) ** 1.5 * smoothstep(0.35, 0.80, noise1(WW, 3.0 + 2 * f, rng))
        m = smoothstep(-1.0, 1.0, d / soft.astype(np.float32)[None, :])
        crest = mix(far, near, f ** 0.7)
        mc = mix(mist_c_far, mist_c_near, f ** 0.7)
        hzv = (0.58 * (1 - f) ** 1.2 + 0.20) * (1.0 - np.exp(-np.maximum(d, 0) / (0.075 * HH)))
        hzv = hzv * (0.35 + 1.25 * mist)
        # moonlight grazing the crest
        rim = np.exp(-np.maximum(d, 0) / (0.012 * HH)) * glow(mx, 0, 0.35 * WW, 1e9) * 0.10 * (1 - f)
        c = mix(crest, mc, np.clip(hzv, 0, 1)[..., None]) + rim[..., None] * col(0.6, 0.8, 0.9)
        paint(img, m, c)
    return finish(down(img), rng, grain=0.0058, vig=0.40)


# ------------------------------------------------------- geometric lattices
# Polygons-in-contact (Hankin) construction. Each tile of an edge-to-edge tiling
# sends two rays from every edge midpoint at the contact angle `theta` to the edge.
# In a regular n-gon the ray from midpoint i runs until it meets the mirrored ray
# from midpoint i+k on the radius between them; k=1 gives the simple star, larger k
# lets the rays run on through earlier crossings into a full rosette. Because every
# tile uses the same theta, lines pass straight through each midpoint into the
# neighbouring tile, which is what makes the lattice continuous.

def hankin(cx, cy, n, apothem, phi0, theta, k=1):
    """Return (segments, star polygon) for a regular n-gon whose first edge
    midpoint sits at angle phi0 from the centre."""
    phi = k * math.pi / n
    t = apothem / (math.cos(phi) + math.sin(phi) * math.tan(theta))
    segs, star = [], []
    for i in range(n):
        a = phi0 + 2 * math.pi * i / n
        mxp, myp = cx + apothem * math.cos(a), cy + apothem * math.sin(a)
        for s in (1, -1):
            b = a + s * phi
            segs.append((mxp, myp, cx + t * math.cos(b), cy + t * math.sin(b)))
        star.append((mxp, myp))
        b = a + math.pi / n
        t1 = apothem / (math.cos(math.pi / n) + math.sin(math.pi / n) * math.tan(theta))
        star.append((cx + t1 * math.cos(b), cy + t1 * math.sin(b)))
    return segs, star


def _visible(x, y, r):
    return -r <= x <= W + r and -r <= y <= H + r


def tiling_488(L, ox, oy):
    """Octagons on a square lattice (spacing L) with squares in the gaps."""
    a8 = L / 2
    a4 = a8 * math.tan(math.pi / 8)
    tiles = []
    for j in range(int(-oy // L) - 2, int((H - oy) // L) + 3):
        for i in range(int(-ox // L) - 2, int((W - ox) // L) + 3):
            x, y = ox + i * L, oy + j * L
            if _visible(x, y, L):
                tiles.append((x, y, 8, a8, 0.0))
            x, y = x + L / 2, y + L / 2
            if _visible(x, y, L):
                tiles.append((x, y, 4, a4, math.pi / 4))
    return tiles


def _tri_lattice(D, ox, oy):
    a1 = (D, 0.0)
    a2 = (D / 2, D * math.sqrt(3) / 2)
    for j in range(int(-oy // a2[1]) - 3, int((H - oy) // a2[1]) + 4):
        x0 = ox + j * a2[0]
        for i in range(int(-x0 // D) - 3, int((W - x0) // D) + 4):
            yield ox + i * a1[0] + j * a2[0], oy + j * a2[1], a1, a2


def tiling_4612(D, ox, oy):
    """Dodecagons on a triangular lattice, squares between pairs, hexagons between triples."""
    a12 = D / (2 + 2 * math.tan(math.pi / 12))
    e = 2 * a12 * math.tan(math.pi / 12)
    a4, a6 = e / 2, e * math.sqrt(3) / 2
    tiles = []
    for x, y, a1, a2 in _tri_lattice(D, ox, oy):
        if _visible(x, y, D):
            tiles.append((x, y, 12, a12, 0.0))
        for ang in (0.0, math.pi / 3, 2 * math.pi / 3):
            sx, sy = x + D / 2 * math.cos(ang), y + D / 2 * math.sin(ang)
            if _visible(sx, sy, D):
                tiles.append((sx, sy, 4, a4, ang))
        for q in (1 / 3, 2 / 3):
            hx, hy = x + q * (a1[0] + a2[0]), y + q * (a1[1] + a2[1])
            if _visible(hx, hy, D):
                tiles.append((hx, hy, 6, a6, math.pi / 6))
    return tiles


def tiling_31212(D, ox, oy):
    """Dodecagons edge to edge on a triangular lattice, triangles in the gaps."""
    a12 = D / 2
    e = 2 * a12 * math.tan(math.pi / 12)
    a3 = e / (2 * math.sqrt(3))
    tiles = []
    for x, y, a1, a2 in _tri_lattice(D, ox, oy):
        if _visible(x, y, D):
            tiles.append((x, y, 12, a12, 0.0))
        for q, phi0 in ((1 / 3, math.pi / 6), (2 / 3, math.pi / 2)):
            tx, ty = x + q * (a1[0] + a2[0]), y + q * (a1[1] + a2[1])
            if _visible(tx, ty, D):
                # image y runs downward, so the neighbours of this gap sit at
                # phi0 + 120k measured in image space
                tiles.append((tx, ty, 3, a3, phi0))
    return tiles


def lattice_masks(tiles, theta, kmap, width=2.6, strap=None, fill_n=()):
    """Rasterise at 2x and LANCZOS down. Returns (line mask, fill mask) in 0..1 at 1x.
    strap=(outer, inner) draws each line as a hollow band (two fine parallel lines)."""
    line = Image.new("L", (WW, HH), 0)
    fill = Image.new("L", (WW, HH), 0)
    dl, df = ImageDraw.Draw(line), ImageDraw.Draw(fill)
    hollow = Image.new("L", (WW, HH), 0) if strap else None
    dh = ImageDraw.Draw(hollow) if strap else None
    for (x, y, n, a, phi0) in tiles:
        segs, star = hankin(x, y, n, a, phi0, theta, kmap.get(n, 1))
        for (x1, y1, x2, y2) in segs:
            p = [(x1 * SS, y1 * SS), (x2 * SS, y2 * SS)]
            if strap:
                dl.line(p, fill=255, width=int(round(strap[0] * SS)))
                dh.line(p, fill=255, width=int(round(strap[1] * SS)))
            else:
                dl.line(p, fill=255, width=int(round(width * SS)))
        if n in fill_n:
            df.polygon([(px * SS, py * SS) for px, py in star], fill=255)
    lm = np.asarray(line, np.float32) / 255.0
    if strap:
        lm = lm * (1.0 - np.asarray(hollow, np.float32) / 255.0)
    return np.clip(down(lm), 0, 1), np.clip(down(np.asarray(fill, np.float32) / 255.0), 0, 1)


def calm_mask(bottom=(0.50, 0.76), floor=0.10, corner=0.90):
    """1 where pattern may show, falling away under the dock and behind the clock."""
    b = 1.0 - (1.0 - floor) * smoothstep(bottom[0] * H, bottom[1] * H, Y1)
    c = 1.0 - corner * np.exp(-(((X1 / 900.0) ** 2 + (Y1 / 430.0) ** 2) ** 1.6))
    return (b * c).astype(np.float32)


def compose(ground_dark, ground_light, light, line, fill, line_dark, line_light,
            alpha, rng, fill_alpha=0.05, calm=None, tex=0.012):
    calm = calm_mask() if calm is None else calm
    L = np.clip(light, 0, 1)[..., None]
    img = mix(ground_dark, ground_light, L)
    # hand-finished unevenness in the ground, far below the pattern's contrast
    img = img * (1.0 + tex * (fbm2(H, W, 420, 420, rng, 4) - 0.5) * 2)[..., None]
    vis = calm * (0.30 + 0.70 * np.clip(light, 0, 1))
    img = img + (fill * vis * fill_alpha)[..., None] * line_light
    lc = mix(line_dark, line_light, L)
    a = (line * vis * alpha)[..., None]
    return img * (1 - a) + lc * a


def beam(angle_deg, cx, cy, sigma, length=None):
    a = math.radians(angle_deg)
    u = (X1 - cx) * math.cos(a) + (Y1 - cy) * math.sin(a)      # across the beam
    v = -(X1 - cx) * math.sin(a) + (Y1 - cy) * math.cos(a)     # along it
    b = np.exp(-(u / sigma) ** 2)
    if length:
        b = b * np.exp(-(np.maximum(v, 0) / length) ** 2)
    return b.astype(np.float32)


def wp_05(rng):
    """Emerald ground, 8-fold star-and-cross lattice, light raking in from the upper right."""
    tiles = tiling_488(184.0, 960.0, 414.0)
    line, fill = lattice_masks(tiles, math.radians(67.5), {8: 1, 4: 1}, width=1.5, fill_n=(8,))
    light = 0.70 * beam(58, 1230, 330, 250, 1100) + 0.30 * beam(58, 1640, 470, 90, 900) \
        + 0.26 * glow(1150, 380, 900, 520, X1, Y1)
    light = light * (1.0 - 0.85 * smoothstep(0.50 * H, 0.82 * H, Y1))
    img = compose(hexcol("#04130f"), hexcol("#11503f"), light, line, fill,
                  hexcol("#9c8a58"), hexcol("#f0deb0"), 0.82, rng, fill_alpha=0.035)
    return finish(img, rng, grain=0.0058, vig=0.48)


def wp_06(rng):
    """Midnight navy, 12-fold rosettes on the 4.6.12 tiling, one soft pool of light."""
    D = 372.0
    tiles = tiling_4612(D, 1030.0, 420.0)
    line, fill = lattice_masks(tiles, math.radians(75), {12: 3, 6: 1, 4: 1}, width=1.5, fill_n=(4,))
    light = 0.92 * glow(1030, 400, 640, 380, X1, Y1) + 0.12 * glow(1030, 420, 1500, 900, X1, Y1)
    light = light * (1.0 - 0.85 * smoothstep(0.50 * H, 0.82 * H, Y1))
    img = compose(hexcol("#040813"), hexcol("#122650"), light, line, fill,
                  hexcol("#8f7d4e"), hexcol("#f0d7a0"), 0.60, rng)
    return finish(img, rng, grain=0.0058, vig=0.50)


def arch_sdf(cx, hw, ys, rho, X=X2, Y=Y2):
    """Signed distance (positive inside) to a two-centred pointed arch, open at the bottom."""
    r = rho * 2 * hw
    ax = np.abs(X - cx)
    low = hw - ax
    up = r - np.hypot(ax + (r - hw), Y - ys)
    return np.where(Y >= ys, low + 0 * Y, up).astype(np.float32)


def wp_07(rng):
    """Charcoal, 12-fold lattice (4.6.12) seen through one large pointed arch with light falling inside."""
    D = 232.0
    tiles = tiling_4612(D, 960.0, 452.0)
    line, fill = lattice_masks(tiles, math.radians(52.5), {12: 2, 6: 1, 4: 1}, width=1.5, fill_n=(4,))
    cx, hw, ys = 960.0 * SS, 285.0 * SS, 580.0 * SS
    sdf = arch_sdf(cx, hw, ys, 1.0) / SS                   # in 1x pixels, computed at 2x
    inside = down(smoothstep(-1.0, 1.0, sdf))
    edge = down(np.exp(-(sdf / 0.9) ** 2) + 0.55 * np.exp(-((sdf - 16.0) / 0.8) ** 2))
    halo = down(np.exp(np.minimum(sdf, 0) / 90.0) * (sdf < 0))
    fall = 1.0 - smoothstep(0.36 * H, 0.78 * H, Y1)         # light dies before the dock
    shaft = 0.55 + 0.45 * beam(-62, 1010, 300, 260)
    light = inside * fall * shaft * 0.95 + halo * fall * 0.10 \
        + 0.10 * glow(960, 380, 1100, 600, X1, Y1) * fall
    calm = calm_mask(bottom=(0.52, 0.80), floor=0.06)
    img = compose(hexcol("#0c0c0e"), hexcol("#3a352f"), light, line, fill,
                  hexcol("#6f6248"), hexcol("#ead9b0"), 0.62, rng, calm=calm)
    a = (np.clip(edge, 0, 1) * fall * 0.50)[..., None]
    img = img * (1 - a) + hexcol("#d9c79a") * a
    return finish(img, rng, grain=0.0058, vig=0.50)


def wp_08(rng):
    """Aubergine, large 8-fold strapwork drawn as fine double lines, a soft pool of light upper right."""
    tiles = tiling_488(300.0, 1110.0, 400.0)
    line, fill = lattice_masks(tiles, math.radians(67.5), {8: 2, 4: 1}, strap=(7.0, 4.0), fill_n=(4,))
    light = 0.78 * beam(76, 1150, 250, 270, 620) + 0.34 * beam(76, 1600, 300, 80, 560) \
        + 0.20 * glow(1150, 380, 950, 560, X1, Y1)
    light = light * (1.0 - 0.85 * smoothstep(0.50 * H, 0.82 * H, Y1))
    img = compose(hexcol("#0d0610"), hexcol("#43203f"), light, line, fill,
                  hexcol("#86704a"), hexcol("#efd9ae"), 0.58, rng, fill_alpha=0.045)
    return finish(img, rng, grain=0.0058, vig=0.50)


# ------------------------------------------------- wildlife and more nature

def _sea(img, yh, stops, gx, refl, rng, strength=0.34):
    """Calm water below row yh (2x px): gradient, long flat ripples, a broken shimmer under gx."""
    rows = HH - yh
    dy = (Y2[yh:, :] - yh) / rows
    sea = np.broadcast_to(vgrad(stops, n=rows, blur=0.012), (rows, WW, 3)).copy()
    tex = _tile_noise(512, rng)
    z = 1.0 / (dy + 0.06)
    u = X2 / WW * 2.4 + 0.0 * z
    v = z * 3.2
    rip = 0.6 * _sample(tex, u, v) + 0.4 * _sample(tex, u * 2.7 + 0.37, v * 2.1 + 0.11)
    rip = smoothstep(0.47, 0.70, rip)
    width = (0.10 + 0.34 * dy) * WW
    column = np.exp(-((X2 - gx) / width) ** 2) * np.exp(-dy * 3.0)
    column = column * (0.45 + 1.1 * _sample(tex, u * 0.35 + 0.5, v * 0.10 + 0.3))
    amount = (0.06 + strength * column) * smoothstep(0.0, 0.05, dy) * (1.0 - 0.75 * smoothstep(0.25, 0.9, dy))
    sea += (rip * amount)[..., None] * refl
    sea += (column * 0.045)[..., None] * refl
    sea *= (1.0 - 0.10 * (1 - rip) * smoothstep(0.02, 0.3, dy))[..., None]
    img[yh:] = sea


def _bird(draw, cx, cy, span, lift, yaw, roll, K):
    """One distant bird in flight, drawn as two tapered, slightly arched wings and a
    small body. lift sets where the wingtips sit relative to the body (the wingbeat),
    yaw foreshortens one wing, roll banks the bird. Coordinates in 1x px, K scales up."""
    ca, sa = math.cos(roll), math.sin(roll)

    def tr(x, y):
        return ((cx + x * ca - y * sa) * K, (cy + x * sa + y * ca) * K)

    for s, fs in ((-1, 1.0 - 0.22 * yaw), (1, 1.0 + 0.22 * yaw)):
        up, lo = [], []
        for i in range(15):
            t = i / 14
            x = s * span / 2 * fs * t
            # inner wing rises to the wrist, the hand then angles down and back
            y = -span * (lift * t + 0.07 * math.sin(math.pi * t) - 0.05 * t ** 3)
            th = span * (0.030 * (1 - t) ** 0.75 + 0.0035)
            sweep = span * 0.05 * t * t
            up.append(tr(x, y - th + sweep))
            lo.append(tr(x, y + th + sweep))
        draw.polygon(up + lo[::-1], fill=255)
    rx, ry = span * 0.060, span * 0.034
    bx, by = tr(0, span * 0.012)
    draw.ellipse((bx - rx * K, by - ry * K, bx + rx * K, by + ry * K), fill=255)
    hx, hy = tr(span * 0.065, -span * 0.004)                 # head leads to the right
    r = span * 0.024 * K
    draw.ellipse((hx - r, hy - r, hx + r, hy + r), fill=255)


def _flock(draw, lx, ly, span, n_up, n_down, rng, K):
    """A loose V: the leader in front, two unequal arms trailing back with drift."""
    birds = [(lx, ly)]
    for n, (dx, dy) in ((n_up, (-1.0, -0.36)), (n_down, (-1.0, 0.24))):
        x, y = lx, ly
        for k in range(n):
            gap = span * (1.05 + 0.5 * rng.random())
            x += dx * gap
            y += dy * gap + span * 0.22 * (rng.random() - 0.5)
            birds.append((x, y))
    phase = rng.random() * 6.28
    for i, (x, y) in enumerate(birds):
        lift = 0.10 + 0.20 * math.sin(phase + i * 1.7 + rng.random())
        _bird(draw, x, y, span * (0.9 + 0.2 * rng.random()), lift,
              rng.uniform(-0.6, 0.6), rng.uniform(-0.10, 0.10), K)


def wp_09(rng):
    """Birds in loose V formations over a calm sea at dawn."""
    hz = 0.60
    yh = int(hz * HH)
    sky = vgrad([(0.00, hexcol("#0f1728")), (0.18, hexcol("#18243d")),
                 (0.36, hexcol("#33425f")), (0.47, hexcol("#6f6c84")),
                 (0.545, hexcol("#c2937f")), (0.60, hexcol("#f0c598")),
                 (1.00, hexcol("#f0c598"))], blur=0.03)
    img = np.broadcast_to(sky, (HH, WW, 3)).copy()
    gx = 0.57 * WW
    img += glow(gx, hz * HH, 0.30 * WW, 0.07 * HH)[..., None] * col(0.14, 0.10, 0.05)
    img += glow(gx, hz * HH, 0.08 * WW, 0.025 * HH)[..., None] * col(0.10, 0.09, 0.07)
    bars = fbm2(HH, WW, 1900, 46, rng, 4)
    band = glow(0, 0.50 * HH, 1e9, 0.055 * HH)
    paint(img, smoothstep(0.52, 0.74, bars) * band * 0.45, hexcol("#4a4a66"))
    img += (smoothstep(0.50, 0.75, bars) * glow(gx, 0.545 * HH, 0.32 * WW, 0.03 * HH) * 0.10)[..., None] \
        * col(1.0, 0.72, 0.55)
    _sea(img, yh, [(0.00, hexcol("#a8958f")), (0.035, hexcol("#5b6480")),
                   (0.15, hexcol("#283858")), (0.42, hexcol("#101c34")),
                   (1.00, hexcol("#060b17"))], gx, col(0.95, 0.70, 0.52), rng, strength=0.40)
    paint(img, np.exp(-((Y2 - yh) / 2.2) ** 2) * 0.35, hexcol("#c9a493"))

    # birds: rasterised at 4x of the 2x canvas so the hair-thin wings stay smooth
    K = 4
    for (lx, ly, span, n_up, n_down, alpha) in ((1215, 395, 38, 6, 4, 0.92),
                                                (930, 318, 23, 5, 7, 0.80),
                                                (1040, 505, 13, 5, 4, 0.62)):
        m = Image.new("L", (W * K, H * K), 0)
        _flock(ImageDraw.Draw(m), lx, ly, span, n_up, n_down, rng, K)
        m = np.asarray(m.resize((WW, HH), Image.LANCZOS), np.float32) / 255.0
        paint(img, np.clip(m, 0, 1) * alpha, hexcol("#0d1322"))
    return finish(down(img), rng, vig=0.44)


def _chain(draw, pts, U, ox, oy):
    """Swept circle of varying radius through (x, y, r) points in body units, y up."""
    for (x0, y0, r0), (x1, y1, r1) in zip(pts, pts[1:]):
        n = max(int(math.hypot(x1 - x0, y1 - y0) * U / 2), 2)
        for i in range(n + 1):
            t = i / n
            px, py = ox + (x0 + (x1 - x0) * t) * U, oy - (y0 + (y1 - y0) * t) * U
            r = (r0 + (r1 - r0) * t) * U
            draw.ellipse((px - r, py - r, px + r, py + r), fill=255)


def _rot(pts, c, deg):
    a = math.radians(deg)
    ca, sa = math.cos(a), math.sin(a)
    return [(c[0] + (x - c[0]) * ca - (y - c[1]) * sa, c[1] + (x - c[0]) * sa + (y - c[1]) * ca, r)
            for x, y, r in pts]


def gazelle(unit, neck=0.0, head=0.0, stride=0.0, flip=False):
    """Side-view gazelle silhouette built from a skeleton of tapered limbs. One body
    unit is the height of the withers. Returns a float mask at 2x and the pixel
    position (2x) of the ground point under the body centre."""
    K = 4
    U = unit * SS * K
    cw, ch = int(2.3 * U), int(2.05 * U)
    ox, oy = 1.05 * U, 1.98 * U
    im = Image.new("L", (cw, ch), 0)
    d = ImageDraw.Draw(im)
    s = stride
    parts = [
        [(-0.40, 0.865, 0.120), (-0.33, 0.835, 0.160), (-0.04, 0.810, 0.128), (0.27, 0.800, 0.165),
         (0.33, 0.790, 0.150)],                                                    # rump, loin, ribcage
        [(-0.49, 0.905, 0.026), (-0.545, 0.80, 0.016), (-0.555, 0.71, 0.007)],     # tail
        # near foreleg: forearm, knee, cannon, pastern, hoof
        [(0.30, 0.74, 0.078), (0.32 + s * 0.5, 0.50, 0.034), (0.325 + s, 0.44, 0.029),
         (0.32 + s * 1.2, 0.13, 0.0165), (0.325 + s * 1.2, 0.075, 0.020), (0.35 + s * 1.2, 0.018, 0.021)],
        [(0.23, 0.74, 0.070), (0.235 - s * 0.6, 0.47, 0.030), (0.225 - s * 1.2, 0.12, 0.0165),
         (0.23 - s * 1.2, 0.07, 0.019), (0.25 - s * 1.2, 0.018, 0.020)],           # far foreleg
        # near hind leg: thigh, stifle, hock set well back, long cannon
        [(-0.36, 0.83, 0.135), (-0.30, 0.61, 0.074), (-0.425 - s, 0.425, 0.029),
         (-0.395 - s * 1.2, 0.12, 0.0165), (-0.39 - s * 1.2, 0.07, 0.020), (-0.365 - s * 1.2, 0.018, 0.021)],
        [(-0.29, 0.81, 0.118), (-0.215, 0.61, 0.068), (-0.325 + s, 0.425, 0.027),
         (-0.295 + s * 1.3, 0.11, 0.016), (-0.27 + s * 1.3, 0.018, 0.020)],        # far hind leg
    ]
    nb = (0.35, 0.88)
    neckp = [(0.35, 0.89, 0.120), (0.47, 1.08, 0.074), (0.575, 1.255, 0.054)]
    headp = [
        [(0.575, 1.280, 0.064), (0.670, 1.250, 0.049), (0.775, 1.185, 0.027)],     # skull to muzzle
        [(0.540, 1.320, 0.024), (0.470, 1.395, 0.019), (0.425, 1.455, 0.004)],     # ear
        # lyre horns: back and up, tips turning forward again
        [(0.590, 1.335, 0.0155), (0.560, 1.47, 0.0130), (0.515, 1.59, 0.0105), (0.490, 1.69, 0.008),
         (0.510, 1.775, 0.004)],
        [(0.625, 1.325, 0.0145), (0.610, 1.46, 0.0125), (0.580, 1.58, 0.0100), (0.565, 1.675, 0.008),
         (0.590, 1.755, 0.004)],
    ]
    he = _rot([neckp[-1]], nb, neck)[0][:2]
    parts.append(_rot(neckp, nb, neck))
    for p in headp:
        parts.append(_rot(_rot(p, nb, neck), he, head))
    for p in parts:
        _chain(d, p, U, ox, oy)
    # melt the joints together, then cut a clean edge back out
    im = im.filter(ImageFilter.GaussianBlur(0.011 * U))
    im = im.point(lambda v: max(0, min(255, int((v - 108) * 6))))
    if flip:
        im = im.transpose(Image.FLIP_LEFT_RIGHT)
        ox = cw - ox
    small = im.resize((cw // K, ch // K), Image.LANCZOS)
    return np.clip(np.asarray(small, np.float32) / 255.0, 0, 1), (ox / K, oy / K)


def wp_10(rng):
    """Gazelles on a dune ridge at dusk."""
    sky = vgrad([(0.00, hexcol("#0e0d1c")), (0.16, hexcol("#17142a")),
                 (0.32, hexcol("#33203c")), (0.45, hexcol("#6d3447")),
                 (0.55, hexcol("#b85f48")), (0.63, hexcol("#e89c5c")),
                 (0.70, hexcol("#f2b874")), (1.00, hexcol("#f2b874"))], blur=0.03)
    img = np.broadcast_to(sky, (HH, WW, 3)).copy()
    gx, gy = 0.60 * WW, 0.655 * HH
    img += glow(gx, gy, 0.30 * WW, 0.13 * HH)[..., None] * col(0.15, 0.10, 0.03)
    img += glow(gx, gy, 0.085 * WW, 0.045 * HH)[..., None] * col(0.11, 0.09, 0.05)
    veil = fbm2(HH, WW, 1600, 56, rng, 4)
    img += (smoothstep(0.52, 0.80, veil) * glow(0, 0.47 * HH, 1e9, 0.08 * HH) * 0.09)[..., None] \
        * col(1.0, 0.58, 0.44)
    xs = np.linspace(0, 1, WW)
    haze_c = hexcol("#e39a66")
    # two far, hazy dune lines for depth
    for base, amp, cells, c0, hz_ in ((0.660, 0.016, 2.4, "#b3704f", 0.50), (0.685, 0.022, 2.0, "#8a4d44", 0.30)):
        ridge = (base + amp * fbm1(WW, cells, rng, 2, 0.35)) * HH
        d = Y2 - ridge[None, :]
        c = mix(hexcol(c0), haze_c, hz_ * (0.4 + 0.6 * np.exp(-np.maximum(d, 0) / (0.04 * HH)))[..., None])
        paint(img, np.clip(d + 0.5, 0, 1), c)
    # the ridge the animals stand on: one long backlit crest, highest right of centre
    ridge = (0.640 - 0.075 * np.exp(-((xs - 0.60) / 0.30) ** 2) + 0.050 * np.exp(-((xs - 0.08) / 0.22) ** 2) * 0
             + 0.030 * xs ** 2 + 0.012 * fbm1(WW, 1.6, rng, 2, 0.3)) * HH
    ridge = ridge.astype(np.float32)
    d = Y2 - ridge[None, :]
    rim = np.exp(-np.maximum(d, 0) / (0.007 * HH)) * glow(gx, 0, 0.30 * WW, 1e9) * (d >= 0)
    body = mix(hexcol("#2a1422"), hexcol("#0f0812"), smoothstep(0, 0.30 * HH, d)[..., None])
    body = body + (rim * 0.55)[..., None] * col(0.75, 0.38, 0.20)
    sil = np.clip(d + 0.5, 0, 1)
    # animals share the ridge mask so hooves and sand are one silhouette
    for (x1, unit, kw) in ((1160, 64, dict(neck=-3, head=3, stride=0.030)),
                           (1010, 60, dict(neck=-112, head=88, stride=0.050)),
                           (1322, 56, dict(neck=-8, head=-5, stride=0.022, flip=True)),
                           (1400, 50, dict(neck=5, head=8, stride=0.036, flip=True))):
        m, (ax, ay) = gazelle(unit, **kw)
        gx2 = x1 * SS
        gy2 = ridge[int(gx2)] + 2.0
        x0, y0 = int(round(gx2 - ax)), int(round(gy2 - ay))
        hgt, wid = m.shape
        sil[y0:y0 + hgt, x0:x0 + wid] = np.maximum(sil[y0:y0 + hgt, x0:x0 + wid], m)
    paint(img, sil, body)
    # a nearer dune closes the foreground
    r2 = (0.80 + 0.035 * fbm1(WW, 1.3, rng, 2, 0.3) + 0.05 * (1 - xs) ** 2) * HH
    d2 = Y2 - r2.astype(np.float32)[None, :]
    c = mix(hexcol("#1a0d18"), hexcol("#0a060d"), smoothstep(0, 0.2 * HH, d2)[..., None])
    c = c + (np.exp(-np.maximum(d2, 0) / (0.012 * HH)) * 0.10)[..., None] * col(0.7, 0.35, 0.2)
    paint(img, np.clip(d2 + 0.5, 0, 1), c)
    return finish(down(img), rng, vig=0.42)


def _pine(draw, x, yb, h, w, rng):
    """One conifer: drooping branch tiers that widen toward the base, a bare leader on top."""
    n = max(5, int(h / 10))
    L, R = [], []
    for i in range(n):
        y0 = yb - h + h * i / n
        y1 = yb - h + h * (i + 1) / n
        hw = w * ((i + 0.6) / n) ** 0.85
        for side, P in ((-1, L), (1, R)):
            j = 0.70 + 0.55 * rng.random()
            P.append((x + side * hw * 0.30, y0 + (y1 - y0) * 0.25))
            P.append((x + side * hw * j, y1 + (y1 - y0) * 0.25 * rng.random()))
    pts = [(x, yb - h * 1.05)] + R + [(x + w * 0.07, yb + 6), (x - w * 0.07, yb + 6)] + L[::-1]
    draw.polygon(pts, fill=255)


def wp_11(rng):
    """Pine forest ridges in fog at first light."""
    sky = vgrad([(0.00, hexcol("#0d1517")), (0.20, hexcol("#17262a")),
                 (0.36, hexcol("#31444a")), (0.48, hexcol("#6c7a79")),
                 (0.58, hexcol("#b3ac98")), (0.66, hexcol("#d4c3a0")),
                 (1.00, hexcol("#d4c3a0"))], blur=0.035)
    img = np.broadcast_to(sky, (HH, WW, 3)).copy()
    gx = 0.64 * WW
    warm = glow(gx, 0.55 * HH, 0.34 * WW, 0.17 * HH)
    img += warm[..., None] * col(0.14, 0.11, 0.05)
    img += glow(gx, 0.56 * HH, 0.09 * WW, 0.05 * HH)[..., None] * col(0.08, 0.07, 0.04)
    n = 7
    xs = np.linspace(0, 1, WW)
    far, near = hexcol("#8b938a"), hexcol("#080e0e")
    fog_cool, fog_warm = hexcol("#a3a99d"), hexcol("#e2d0a6")
    drift = fbm2(HH, WW, 1500, 110, rng, 4)
    veil = fbm2(HH, WW, 1900, 70, rng, 4)
    for i in range(n):
        f = i / (n - 1)
        # hillsides fall alternately left and right, so the treelines cross instead of stacking
        slope = (0.05 + 0.10 * f) * (1 if i % 2 else -1)
        base = 0.520 + 0.275 * f ** 1.05
        amp = 0.022 + 0.020 * f
        ridge = ((base + slope * (xs - 0.5) - amp * fbm1(WW, 1.4 + 1.2 * f, rng, 3, 0.4)) * HH).astype(np.float32)
        th = (13 + 100 * f ** 1.5) * SS                           # typical tree height, 2x px
        m = Image.new("L", (WW, HH), 0)
        dr = ImageDraw.Draw(m)
        clump = np.clip(noise1(WW, 9 + 6 * f, rng), 0, 1)        # stands and clearings
        x = -th
        while x < WW + th:
            h = th * (0.50 + 0.80 * rng.random() ** 1.6)
            if rng.random() < 0.08:
                h *= 1.3
            xi = int(min(max(x, 0), WW - 1))
            _pine(dr, x, ridge[xi] + 4, h, h * (0.23 + 0.08 * rng.random()), rng)
            x += th * (0.10 + 0.36 * rng.random()) * (0.55 + 1.9 * clump[xi] ** 2)
        if f < 0.55:                                              # distance softens the far treelines
            m = m.filter(ImageFilter.GaussianBlur(2.6 * (1 - f / 0.55) + 0.4))
        trees = np.asarray(m, np.float32) / 255.0
        d = Y2 - ridge[None, :]
        mask = np.maximum(trees, np.clip(d + 0.5, 0, 1))
        crest = mix(far, near, f ** 0.85)
        fog = mix(fog_cool, fog_warm, (warm * 0.9)[..., None]) * (1.0 - 0.66 * f ** 1.1)
        # fog stands at the foot of every treeline, so trunks dissolve and only crowns stay
        hzv = (0.95 - 0.40 * f) * (1.0 - np.exp(-np.maximum(d + 0.55 * th, 0) / (0.050 * HH)))
        hzv = np.clip(hzv * (0.55 + 0.95 * drift), 0, 1)
        paint(img, mask, mix(crest, fog, hzv[..., None]))
        if i < n - 2:                                             # a thin veil over everything behind
            band = glow(0, (base + 0.03) * HH, 1e9, 0.07 * HH)
            paint(img, smoothstep(0.35, 0.75, veil) * band * 0.30 * (1 - f), fog)
    return finish(down(img), rng, vig=0.44)


def wp_12(rng):
    """Night sky over still water with the Milky Way and its reflection."""
    hz = 0.60
    yh = int(hz * HH)
    rows = HH - yh
    sky = vgrad([(0.00, hexcol("#02040a")), (0.25, hexcol("#040813")),
                 (0.45, hexcol("#081120")), (0.56, hexcol("#0f2030")),
                 (0.60, hexcol("#183040")), (1.00, hexcol("#183040"))], blur=0.03)
    img = np.broadcast_to(sky, (HH, WW, 3)).copy()
    Ys = Y2[:yh]
    a = math.radians(58)
    ax = 0.44 * WW
    u = (X2 - ax) * math.sin(a) + (Ys - yh) * math.cos(a)        # across the band
    v = (X2 - ax) * math.cos(a) - (Ys - yh) * math.sin(a)        # along it, upward
    n1 = fbm2(yh, WW, 560, 560, rng, 5)
    n2 = fbm2(yh, WW, 210, 210, rng, 5)
    n3 = fbm2(yh, WW, 70, 70, rng, 3)
    uw = u + (n1 - 0.5) * 0.11 * WW
    band = np.exp(-(uw / (0.085 * WW)) ** 2)
    core = np.exp(-(uw / (0.034 * WW)) ** 2) * np.exp(-((v - 0.24 * WW) / (0.26 * WW)) ** 2)
    lanes = smoothstep(0.46, 0.66, n2) * np.exp(-((uw + 0.010 * WW) / (0.045 * WW)) ** 2)
    calm = 1.0 - 0.80 * np.exp(-(((X2 / (900.0 * SS)) ** 2 + (Ys / (430.0 * SS)) ** 2) ** 1.6))
    low = 1.0 - 0.55 * np.exp(-(yh - Ys) / (0.05 * HH))          # extinction near the horizon
    cloud = band * (0.30 + 0.95 * n1) * (0.75 + 0.5 * n3) * (1.0 - 0.80 * lanes) * calm * low
    img[:yh] += (cloud * 0.215)[..., None] * col(0.58, 0.68, 0.98)
    img[:yh] += (core * (1.0 - 0.70 * lanes) * (0.6 + 0.8 * n3) * calm * low * 0.175)[..., None] \
        * col(1.0, 0.80, 0.62)
    # stars: denser inside the band, thinned behind the clock
    p = 0.00042 * (1.0 + 7.0 * band * (1.0 - 0.7 * lanes)) * calm
    r = rng.random((yh, WW), dtype=np.float32)
    b = np.where(r < p, 0.10 + 0.90 * rng.random((yh, WW), dtype=np.float32) ** 5, 0.0).astype(np.float32)
    s = b.copy()
    for dy_, dx_, wgt in ((0, 1, .5), (0, -1, .5), (1, 0, .5), (-1, 0, .5),
                          (1, 1, .25), (1, -1, .25), (-1, 1, .25), (-1, -1, .25)):
        s += wgt * np.roll(np.roll(b, dy_, 0), dx_, 1)
    tint = 0.85 + 0.15 * rng.random((yh, WW, 3), dtype=np.float32)
    img[:yh] += (s * low)[..., None] * tint * 1.25
    k = 0
    while k < 16:
        sx, sy = rng.random() * WW, rng.random() * 0.52 * HH
        if sx < 760 * SS and sy < 330 * SS:
            continue
        rr = 2.0 + 1.6 * rng.random()
        x0, x1 = int(max(sx - 6 * rr, 0)), int(min(sx + 6 * rr, WW))
        y0, y1 = int(max(sy - 6 * rr, 0)), int(min(sy + 6 * rr, yh))
        g = glow(sx, sy, rr, rr, X2[:, x0:x1], Y2[y0:y1, :])
        img[y0:y1, x0:x1] += g[..., None] * mix(col(0.78, 0.86, 1.0), col(1.0, 0.92, 0.80), rng.random()) \
            * (0.45 + 0.5 * rng.random())
        k += 1
    img[:yh] += glow(0.5 * WW, yh, 0.9 * WW, 0.045 * HH, X2, Ys)[..., None] * col(0.020, 0.050, 0.055)
    # far shore: low dark land with a soft treeline
    hl = (0.006 + 0.016 * (fbm1(WW, 2.2, rng, 2, 0.4) * 0.5 + 0.5) + 0.0025 * fbm1(WW, 60, rng, 3)) * HH
    paint(img[:yh], np.clip(Ys - (yh - hl.astype(np.float32)[None, :]) + 0.5, 0, 1), hexcol("#03060b"))
    # still water: the mirror image, dimmed, drawn out vertically, fading under the dock
    refl = img[yh - 1::-1][:rows].copy()
    acc = np.zeros_like(refl)
    offs = (-14, -9, -5, -2, 0, 2, 5, 9, 14)
    for o in offs:
        acc += np.roll(refl, o, 0) if o >= 0 else np.roll(refl, o, 0)
    refl = np.maximum(acc / len(offs), refl * 0.55)
    dy = (Y2[yh:, :] - yh) / rows
    tex = _tile_noise(512, rng)
    z = 1.0 / (dy + 0.10)
    rip = _sample(tex, X2 / WW * 2.0 + 0.0 * z, z * 2.4)
    water = np.broadcast_to(vgrad([(0.0, hexcol("#0b1824")), (0.25, hexcol("#060d17")),
                                   (1.0, hexcol("#02040a"))], n=rows, blur=0.02), (rows, WW, 3)).copy()
    fade = 0.90 * np.exp(-dy * 2.1) * (0.80 + 0.40 * rip)
    img[yh:] = water + refl * fade[..., None]
    paint(img, np.exp(-((Y2 - yh) / 1.6) ** 2) * 0.5, hexcol("#03060b"))
    return finish(down(img), rng, grain=0.0050, vig=0.40)


# ------------------------------------------------------------------ output

def rel_lum(a):
    c = a.astype(np.float64) / 255.0
    lin = np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)
    return 0.2126 * lin[..., 0] + 0.7152 * lin[..., 1] + 0.0722 * lin[..., 2]


def save(im, path):
    for q in (86, 84, 82, 80, 78, 75, 72, 68):
        im.save(path, "JPEG", quality=q, progressive=True, optimize=True)
        if os.path.getsize(path) <= MAX_BYTES:
            return q
    return q


SCENES = [wp_01, wp_02, wp_03, wp_04, wp_05, wp_06, wp_07, wp_08, wp_09, wp_10, wp_11, wp_12]


def main():
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(os.path.dirname(SHEET), exist_ok=True)
    only = {int(a) for a in sys.argv[1:]} or set(range(1, len(SCENES) + 1))
    print(f"{'file':10} {'kB':>6} {'q':>3} {'bottom30%':>10} {'top-left':>9} {'whole':>7}")
    for i, fn in enumerate(SCENES, 1):
        path = os.path.join(OUT, f"wp_{i:02d}.jpg")
        if i in only:
            q = save(fn(np.random.default_rng(1000 + i)), path)
        else:
            q = 0
        with Image.open(path) as im:
            assert im.size == (W, H), im.size
            prog = im.info.get("progressive", 0)
            lum = rel_lum(np.asarray(im.convert("RGB")))
        bottom = lum[int(H * 0.7):].mean()
        tl = lum[:300, :700].mean()
        flag = "" if (bottom < 0.25 and tl < 0.25 and prog) else "  <-- CHECK"
        print(f"wp_{i:02d}.jpg {os.path.getsize(path) / 1024:6.0f} {q:3d} {bottom:10.4f} {tl:9.4f} "
              f"{lum.mean():7.4f}{flag}")
    sheet = Image.new("RGB", (480 * 4, 270 * ((len(SCENES) + 3) // 4)))
    for i in range(len(SCENES)):
        with Image.open(os.path.join(OUT, f"wp_{i + 1:02d}.jpg")) as im:
            sheet.paste(im.convert("RGB").resize((480, 270), Image.LANCZOS), ((i % 4) * 480, (i // 4) * 270))
    sheet.save(SHEET, "JPEG", quality=90, progressive=True, optimize=True)
    print("contact sheet:", SHEET)


if __name__ == "__main__":
    main()
