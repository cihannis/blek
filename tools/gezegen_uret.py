"""Gezegen görsellerini üretir: python3 tools/gezegen_uret.py  (Pillow ve numpy gerekir)

Küre yüzeyi üç boyutlu gürültüyle boyanır, sonra güneş ışığıyla gölgelenir. Kürenin yarıçapı görselin
yarısının 0.9'udur; Satürn'de halkaya yer kalsın diye 0.46'sıdır.
"""
import multiprocessing, os
import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "raw")
N, K = 512, 2


def noise(p, seed):
    """0..1 arası yumuşak üç boyutlu gürültü."""
    g = np.random.default_rng(seed).random((32, 32, 32))
    i = np.floor(p).astype(int)
    f = p - i
    f = f * f * (3 - 2 * f)
    v = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                w = np.abs(1 - a - f[..., 0]) * np.abs(1 - b - f[..., 1]) * np.abs(1 - c - f[..., 2])
                v = v + w * g[(i[..., 0] + a) % 32, (i[..., 1] + b) % 32, (i[..., 2] + c) % 32]
    return v


def fbm(p, seed, octaves=5):
    return sum(noise(p * 2 ** o + 7 * o, seed + o) / 2 ** (o + 1) for o in range(octaves)) / (1 - .5 ** octaves)


def ramp(t, *stops):
    xs = [s[0] for s in stops]
    cs = np.array([[int(s[1][k:k + 2], 16) for k in (0, 2, 4)] for s in stops]) / 255
    return np.stack([np.interp(t, xs, cs[:, k]) for k in range(3)], -1)


def mix(a, b, t):
    return a + (b - a) * np.clip(t, 0, 1)[..., None]


def step(t, lo, hi):
    return np.clip((t - lo) / (hi - lo), 0, 1)


def craters(p, col, n, seed):
    r = np.random.default_rng(seed)
    for _ in range(n):
        c = r.normal(size=3)
        c /= np.linalg.norm(c)
        size = .04 + .14 * r.random() ** 3
        d = np.linalg.norm(p - c, axis=-1) / size
        col = col * (1 - .28 * step(-d, -1, -.75) + .22 * np.exp(-((d - 1.05) / .12) ** 2))[..., None]
    return col


def surface(i, p):
    y = p[..., 1]
    if i == 0:  # Merkür
        return craters(p, ramp(fbm(p * 3 + 9, 1), (.3, "6e6259"), (.5, "a08f80"), (.7, "cdbba6")), 130, 2)
    if i == 1:  # Venüs
        q = p * [1.2, 3.2, 1.2] + 1.3 * fbm(p * 2 + 5, 11)[..., None] + 9
        return ramp(fbm(q, 12), (.3, "b8742c"), (.45, "dca04e"), (.58, "f1cf8a"), (.72, "fff0c9"))
    if i == 2:  # Dünya
        h = fbm(p * 1.9 + 11.3, 23, 6)
        col = ramp(h, (.3, "0b2f73"), (.49, "1f6fc4"), (.505, "48a7d8"), (.515, "4f9a4d"), (.58, "7f9a4a"), (.66, "b59b62"), (.75, "e8e0d0"))
        col = mix(col, np.array([.95, .98, 1]), step(np.abs(y) + .12 * h, .88, .95))
        return mix(col, np.ones(3), 1.1 * step(fbm(p * [2.4, 4.4, 2.4] + 20, 40, 6), .52, .72))
    if i == 3:  # Mars
        h = fbm(p * 2.2 + 8, 51, 6)
        col = ramp(h, (.3, "5f2417"), (.45, "a8432a"), (.56, "d0683d"), (.7, "eda36d"))
        return mix(craters(p, col, 40, 5), np.array([1, .96, .92]), step(-y + .16 * h, .93, 1.0))
    if i == 4:  # Jüpiter
        w = fbm(p * [2, 5, 2] + 9, 61)
        b = .5 + .5 * np.sin(y * 17 + 3.2 * (w - .5) + 1.3 * np.sin(y * 7))
        col = ramp(b, (0, "8f5a3c"), (.3, "c48a5c"), (.55, "ecd2a8"), (.8, "f7ead2"), (1, "d9a679"))
        spot = np.sqrt(((p[..., 0] - .28) / .24) ** 2 + ((y - .36) / .125) ** 2)
        return mix(mix(col, np.array([.97, .88, .74]), step(-spot, -1.3, -1.05)), np.array([.76, .28, .16]), step(-spot, -1.0, -.7))
    if i == 5:  # Satürn
        b = .5 + .5 * np.sin(y * 21 + 1.2 * (fbm(p * [1.5, 4, 1.5] + 9, 71) - .5))
        return ramp(.6 * b + .4 * (y + 1) / 2, (0, "b98f55"), (.4, "dcba7e"), (.7, "f3dfae"), (1, "e2c48c"))
    if i == 6:  # Uranüs
        return ramp((y + p[..., 0] * .6 + 1.6) / 3.2 + .18 * (fbm(p * [1, 3, 1] + 9, 81) - .5), (.1, "c9f6f4"), (.5, "86dbe0"), (.9, "4ba9c4"))
    q = fbm(p * [1.6, 5, 1.6] + 9, 91)  # Neptün
    col = ramp(q + .06 * np.sin(y * 9), (.3, "1b2f9c"), (.5, "2f5de0"), (.68, "6fa4ff"))
    spot = np.sqrt(((p[..., 0] + .25) / .24) ** 2 + ((y - .2) / .12) ** 2)
    col = mix(col, np.array([.07, .12, .45]), .8 * step(-spot, -1.1, -.7))
    return mix(col, np.ones(3), .8 * step(fbm(p * [2.2, 11, 2.2] + 14, 95), .63, .74))


AIR = ["d8c8b0", "ffe0a0", "7cc4ff", "ff9a70", "ffd9a8", "ffe6b0", "c0ffff", "80a8ff"]
n = N * K
v = (np.arange(n) + .5) / n * 2 - 1
X, Y = np.meshgrid(v, v)


def make(i):
    R = .46 if i == 5 else .9
    x, y = X / R, Y / R
    tilt = [.05, .1, .4, .42, .06, .32, 1.35, .45][i]
    r2 = x * x + y * y
    z = np.sqrt(np.clip(1 - r2, 0, 1))
    p = np.stack([x * np.cos(tilt) + y * np.sin(tilt), -x * np.sin(tilt) + y * np.cos(tilt), z], -1)
    lit = np.clip((x * -.55 + y * -.5 + z * .67) * 1.15 + .06, .035, 1.1)
    air = np.array([int(AIR[i][k:k + 2], 16) for k in (0, 2, 4)]) / 255
    col = surface(i, p) * lit[..., None] + air * ((1 - z) ** 3 * lit * (.15 if i == 0 else .75))[..., None]
    a = np.clip((1 - np.sqrt(r2)) * n * R / 2 / 1.5, 0, 1)
    if i == 5:  # halka
        c, s, flat = np.cos(tilt), np.sin(tilt), .3
        u, w = X * c + Y * s, (-X * s + Y * c) / flat
        d = np.hypot(u, w) / R
        t = step(d, 1.25, 2.12)
        ring = ramp(t, (0, "8a7350"), (.3, "e4cb98"), (.6, "f6e6c0"), (.75, "cdb283"), (1, "a89066"))
        ra = ((d > 1.25) & (d < 2.12)) * (.45 + .5 * np.abs(np.sin(t * 23) * np.cos(t * 61))) * (1 - .9 * np.exp(-((t - .7) / .025) ** 2))
        shadow = (X * .55 + Y * .5 > 0) & (np.abs(X * .5 - Y * .55) < R * .62) & (w < 0)
        ring = ring * np.where(shadow, .3, 1)[..., None]
        front = (w > 0) | (a == 0)
        ra = ra * front
        col = col * (1 - ra[..., None]) + ring * ra[..., None]
        col = np.where((a == 0)[..., None], ring, col)
        a = np.maximum(a, ra)
    img = np.dstack([np.clip(col, 0, 1), a])
    img = Image.fromarray((img * 255).round().astype("uint8"), "RGBA").resize((N, N), Image.LANCZOS)
    img.save(os.path.join(OUT, f"gezegen{i}.webp"), quality=86, method=6)


if __name__ == "__main__":
    with multiprocessing.Pool() as pool:
        pool.map(make, range(8))
