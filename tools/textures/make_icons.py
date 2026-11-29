"""Desenha os ícones da combat bar (assets/chrono_bubble/textures/gui/spell_*.png), 32x32.

Uso (na raiz do repositório): python3 tools/textures/make_icons.py
Desenhado em 8x e reduzido, para as bordas ficarem suaves.
"""
import math
from PIL import Image, ImageDraw

S = 32
K = 8
OUT = "src/main/resources/assets/chrono_bubble/textures/gui/spell_%s.png"
BLUE = (120, 190, 255)
EDGE = (70, 140, 255)
WHITE = (235, 245, 255)


def canvas():
    im = Image.new("RGBA", (S * K, S * K), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)


def save(im, name):
    im.resize((S, S), Image.LANCZOS).save(OUT % name)


def bubble(d, cx, cy, r, alpha=110, ring=True):
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=BLUE + (alpha,), outline=EDGE + (255,), width=K * 2)
    d.ellipse((cx - r * 0.55, cy - r * 0.6, cx - r * 0.15, cy - r * 0.25), fill=WHITE + (200,))   # brilho
    if ring:
        d.ellipse((cx - r * 1.25, cy - r * 0.35, cx + r * 1.25, cy + r * 0.35), outline=(255, 225, 140, 255), width=K * 2)
        for i in range(8):
            a = 2 * math.pi * i / 8
            x, y = cx + math.cos(a) * r * 1.25, cy + math.sin(a) * r * 0.35
            d.rectangle((x - K, y - K * 1.6, x + K, y + K * 1.6), fill=(255, 235, 170, 255))


def stasis():
    im, d = canvas()
    bubble(d, 16 * K, 16 * K, 10 * K)
    save(im, "stasis")


def steal():
    im, d = canvas()
    c = 16 * K
    pts = []
    for i in range(120):
        t = i / 119
        a = t * 4.2 * math.pi
        r = (13 - 10 * t) * K
        pts.append((c + math.cos(a) * r, c + math.sin(a) * r))
    d.line(pts, fill=(190, 140, 255, 255), width=K * 3)
    d.ellipse((c - 3 * K, c - 3 * K, c + 3 * K, c + 3 * K), fill=(255, 225, 140, 255))
    save(im, "steal")


def hop():
    im, d = canvas()
    bubble(d, 9 * K, 17 * K, 6 * K, alpha=70, ring=False)
    for x in (15, 19, 23):
        d.line((x * K, 17 * K, (x + 2) * K, 17 * K), fill=WHITE + (255,), width=K * 2)
    d.polygon([(25 * K, 11 * K), (31 * K, 17 * K), (25 * K, 23 * K)], fill=(255, 225, 140, 255))
    save(im, "hop")


def zone():
    im, d = canvas()
    c = 16 * K
    d.ellipse((c - 14 * K, c - 14 * K, c + 14 * K, c + 14 * K), fill=BLUE + (45,), outline=EDGE + (255,), width=K * 2)
    d.line((c - 5 * K, c + 5 * K, c + 3 * K, c - 3 * K), fill=(220, 220, 220, 255), width=K * 2)   # flecha parada
    d.polygon([(c + 5 * K, c - 5 * K), (c + 1 * K, c - 4 * K), (c + 4 * K, c - 1 * K)], fill=(220, 220, 220, 255))
    bubble(d, c - 1 * K, c + 1 * K, 4 * K, alpha=90, ring=False)
    save(im, "zone")


def grigora():
    im, d = canvas()
    for (x, y, r) in ((10, 20, 6), (22, 20, 6), (16, 10, 6)):
        bubble(d, x * K, y * K, r * K, alpha=100, ring=False)
    d.ellipse((2 * K, 26 * K, 30 * K, 31 * K), outline=(255, 225, 140, 255), width=K * 2)
    save(im, "grigora")


for f in (stasis, steal, hop, zone, grigora):
    f()
print("ok")
