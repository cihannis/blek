"""Ses efektlerini ve uygulama simgesini üretir: python3 tools/varlik_uret.py  (Pillow gerekir)"""
import math, os, struct, wave
from PIL import Image, ImageDraw, ImageFilter

RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
RATE = 22050


def save(name, seconds, fn):
    n = int(RATE * seconds)
    s = [fn(i / RATE) * min(1, (n - i) / (0.05 * RATE)) for i in range(n)]
    peak = max(map(abs, s))
    with wave.open(os.path.join(RES, "raw", name + ".wav"), "wb") as w:
        w.setparams((1, 2, RATE, n, "NONE", ""))
        w.writeframes(b"".join(struct.pack("<h", int(v / peak * 26000)) for v in s))


def bell(freq, t, decay=5.0):
    if t < 0:
        return 0
    attack = min(1, t / 0.004)
    return attack * sum(a * math.sin(2 * math.pi * freq * m * t) * math.exp(-decay * d * t)
                        for m, a, d in ((1, 1, 1), (2.0, .35, 1.8), (3.01, .15, 3), (5.4, .06, 6)))


def sweep(f0, f1, dur, t):
    return math.sin(2 * math.pi * (f0 * t + (f1 - f0) * t * t / (2 * dur))) * math.sin(math.pi * min(1, t / dur))


for i, f in enumerate((523.25, 587.33, 698.46, 783.99, 880.0), 1):
    save(f"nota{i}", 1.4, lambda t: bell(f, t) + .38 * bell(f * 2, t - .16) + .22 * bell(f, t - .32) + .1 * bell(f * 2, t - .5))
save("birak", 0.25, lambda t: sweep(300, 720, 0.25, t))
save("sekme", 0.2, lambda t: bell(260, t, 22))
save("sonus", 0.5, lambda t: sweep(280, 90, 0.5, t) * math.exp(-3 * t))
save("karadelik", 1.1, lambda t: sweep(210, 28, 1.1, t) * (1 + .5 * math.sin(2 * math.pi * (5 + 14 * t) * t)) + .4 * sweep(640, 60, 1.1, t) * math.exp(-4 * t))
save("solucan", 0.45, lambda t: sweep(900, 260, 0.45, t) * math.exp(-3 * t) + .6 * sweep(260, 1100, 0.45, t - .06) * (t > .06))
save("zafer", 1.8, lambda t: sum(bell(f, t - 0.35 - k * 0.11, 3) for k, f in enumerate((523.25, 698.46, 880, 1046.5))))

K = 3  # kenar yumuşatma için büyük çizip küçültme oranı
S = 432 * K
cx = S / 2
pts = [(cx + K * (-95 + 190 * u + 42 * math.cos(u * 4 * math.pi + 2.4)),
        cx + K * (62 - 124 * u + 52 * math.sin(u * 4 * math.pi + 2.4))) for u in (i / 1500 for i in range(1501))]


def trail(img, width, color):
    d = ImageDraw.Draw(img)
    for i, (x, y) in enumerate(pts):
        r = width * (0.35 + 0.65 * i / len(pts)) / 2
        d.ellipse((x - r, y - r, x + r, y + r), fill=color)


def flare(d, x, y, r, color):
    p = []
    for k in range(4):
        a, b = k * math.pi / 2, (k + 1) * math.pi / 2
        for j in range(20):  # iki uç arasında içe bükülen eğri
            t = j / 20
            m = .1 * r * 2 * t * (1 - t)
            p.append((x + r * ((1 - t) ** 2 * math.cos(a) + t * t * math.cos(b)) + m * (math.cos(a) + math.cos(b)),
                      y + r * ((1 - t) ** 2 * math.sin(a) + t * t * math.sin(b)) + m * (math.sin(a) + math.sin(b))))
    d.polygon(p, fill=color)


icon = Image.new("RGBA", (S, S), (124, 160, 255, 0))
trail(icon, 44 * K, (124, 140, 255, 130))
ex, ey = pts[-1]
ImageDraw.Draw(icon).ellipse((ex - 58 * K, ey - 58 * K, ex + 58 * K, ey + 58 * K), fill=(255, 194, 75, 190))
icon = icon.filter(ImageFilter.GaussianBlur(16 * K))
trail(icon, 16 * K, (226, 236, 255, 255))
d = ImageDraw.Draw(icon)
flare(d, ex, ey, 74 * K, (255, 214, 120, 255))
d.ellipse((ex - 21 * K, ey - 21 * K, ex + 21 * K, ey + 21 * K), fill=(255, 250, 235, 255))
for x, y, r in ((132, 150, 13), (300, 306, 16), (166, 322, 8), (212, 116, 7), (318, 250, 6)):
    flare(d, x * K, y * K, r * K, (200, 214, 255, 230))
os.makedirs(os.path.join(RES, "mipmap-xxxhdpi"), exist_ok=True)
icon.resize((432, 432), Image.LANCZOS).save(os.path.join(RES, "mipmap-xxxhdpi", "ic_on.png"))
