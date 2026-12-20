"""Prévia dos Orbes do Arcanjo (antes de entrar no jogo).

Uso (na raiz): python3 tools/previews/spatial_orbs_preview.py SAIDA.png
Quatro quadros: o orbe de perto (aro branco, roxo, o vazio no miolo, anel ciano girando e o rastro), a revoada saindo
dos ombros e buscando dois alvos, a guarda (anel em volta do mago) e a mordida (o vazio abre e fecha de estalo, com
cacos). Mesmas cores do ClientSpatialFx.
"""
import math
import random
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

CYAN, WHITE, GLASS, PURPLE, VOID = (127, 232, 255), (240, 252, 255), (190, 236, 255), (150, 80, 230), (24, 10, 40)
W, H = 360, 240


def bg():
    im = Image.new("RGBA", (W, H), (58, 70, 62, 255))
    d = ImageDraw.Draw(im)
    for y in range(H // 2 + 20, H):
        d.line([(0, y), (W, y)], fill=(70 + (y % 7), 96 + (y % 5), 60, 255))
    return im


def glow(im, layer, color, radius=6, strength=1.0):
    a = layer.split()[3].filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", im.size, color + (0,))
    g.putalpha(a.point(lambda v: int(min(255, v * strength))))
    return Image.alpha_composite(Image.alpha_composite(im, g), layer)


def mage(d, x, y):
    d.rectangle([x - 9, y - 32, x + 9, y + 32], fill=(60, 60, 140, 255))
    d.ellipse([x - 10, y - 52, x + 10, y - 32], fill=(210, 170, 140, 255))


def mob(d, x, y):
    d.rectangle([x - 9, y - 30, x + 9, y + 32], fill=(70, 120, 70, 255))
    d.rectangle([x - 10, y - 50, x + 10, y - 30], fill=(80, 140, 80, 255))


def orb(d, x, y, r, spin=0.0, trail=None):
    if trail:
        for i, (tx, ty) in enumerate(trail):
            a = int(140 * (1 - i / len(trail)))
            d.line([(x, y), (tx, ty)] if i == 0 else [trail[i - 1], (tx, ty)], fill=CYAN + (a,), width=max(1, int(r * 0.6 * (1 - i / len(trail)))))
    d.ellipse([x - r * 1.15, y - r * 1.15, x + r * 1.15, y + r * 1.15], fill=WHITE + (255,))
    d.ellipse([x - r, y - r, x + r, y + r], fill=PURPLE + (255,))
    d.ellipse([x - r * 0.62, y - r * 0.62, x + r * 0.62, y + r * 0.62], fill=VOID + (255,))
    pts = []
    for k in range(25):                                         # anel ciano inclinado, girando
        a = k / 24 * math.pi * 2 + spin
        pts.append((x + math.cos(a) * r * 1.7, y + math.sin(a) * r * 0.55))
    d.line(pts, fill=CYAN + (220,), width=1)


def close_up():
    im = bg()
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    trail = [(180 - 22 * i, 120 + 6 * i) for i in range(1, 6)]
    orb(d, 180, 120, 28, 0.4, trail)
    return glow(im, layer, PURPLE, 10, 1.0)


def swarm():
    im = bg()
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    mage(d, 50, 150)
    mob(d, 300, 150)
    mob(d, 320, 110)
    d2 = ImageDraw.Draw(im)
    mob(d2, 300, 150)
    mob(d2, 320, 110)
    mage(d2, 50, 150)
    r = random.Random(4)
    for i in range(12):
        k = i / 11 - 0.5
        tx, ty = (300, 130) if i % 2 == 0 else (320, 90)
        t = 0.25 + 0.6 * (i / 11)
        sx, sy = 50, 110 + k * 30
        mx, my = 140 + k * 40, 60 + k * 120                       # curva saindo em leque
        x = (1 - t) ** 2 * sx + 2 * (1 - t) * t * mx + t * t * tx
        y = (1 - t) ** 2 * sy + 2 * (1 - t) * t * my + t * t * ty
        trail = []
        for j in range(1, 5):
            tt = max(0, t - j * 0.04)
            trail.append(((1 - tt) ** 2 * sx + 2 * (1 - tt) * tt * mx + tt * tt * tx, (1 - tt) ** 2 * sy + 2 * (1 - tt) * tt * my + tt * tt * ty))
        orb(d, x, y, 6, r.random() * 6, trail)
    return glow(im, layer, PURPLE, 6, 1.0)


def guard():
    im = bg()
    d0 = ImageDraw.Draw(im)
    mage(d0, 180, 150)
    mob(d0, 300, 150)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for i in range(11):
        a = i / 12 * math.pi * 2 + 0.3
        orb(d, 180 + math.cos(a) * 70, 120 + math.sin(a) * 18, 6, a)
    orb(d, 262, 128, 6, 1.0, [(248, 124), (236, 121), (226, 119)])  # um saiu em quem chegou perto
    return glow(im, layer, PURPLE, 6, 1.0)


def bite():
    im = bg()
    d0 = ImageDraw.Draw(im)
    mob(d0, 200, 150)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    c = (195, 120)
    d.ellipse([c[0] - 30, c[1] - 30, c[0] + 30, c[1] + 30], fill=WHITE + (255,))
    d.ellipse([c[0] - 26, c[1] - 26, c[0] + 26, c[1] + 26], fill=PURPLE + (255,))
    d.ellipse([c[0] - 19, c[1] - 19, c[0] + 19, c[1] + 19], fill=VOID + (255,))
    for k in range(4):
        a = k * math.pi / 2 + 0.6
        x, y = c[0] + math.cos(a) * 44, c[1] + math.sin(a) * 44
        pts = [(x + math.cos(a + j * math.pi / 2) * 5, y + math.sin(a + j * math.pi / 2) * 5) for j in range(4)]
        d.polygon(pts, fill=GLASS + (180,), outline=WHITE + (255,))
    return glow(im, layer, PURPLE, 8, 1.0)


def main(out):
    frames = [("1. orbe de perto", close_up()), ("2. revoada (toque)", swarm()), ("3. guarda (Shift)", guard()), ("4. mordida", bite())]
    sheet = Image.new("RGBA", (W * 2 + 30, (H + 28) * 2 + 10), (24, 26, 30, 255))
    d = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 16)
    except OSError:
        font = ImageFont.load_default()
    for i, (name, im) in enumerate(frames):
        x, y = 10 + (i % 2) * (W + 10), 10 + (i // 2) * (H + 28)
        sheet.paste(im, (x, y + 22))
        d.text((x, y), name, fill=(220, 240, 255, 255), font=font)
    sheet.convert("RGB").save(out)


if __name__ == "__main__":
    main(sys.argv[1])
