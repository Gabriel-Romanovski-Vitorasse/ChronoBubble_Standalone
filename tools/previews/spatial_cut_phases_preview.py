"""Prévia das fases do Corte Espacial (tensão → corte → fenda aberta → fechamento → cicatriz).

Uso (na raiz): python3 tools/previews/spatial_cut_phases_preview.py SAIDA.png
Mesma linha do tempo do CutTimeline.java e as mesmas cores do ClientSpatialFx. Vista de lado: o mago à esquerda, o
corte indo para a direita.
"""
import math
import random
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

CYAN, WHITE, GLASS, PURPLE, VOID = (127, 232, 255), (240, 252, 255), (190, 236, 255), (150, 80, 230), (24, 10, 40)
W, H = 360, 240
A, B = (70, 118), (330, 104)                       # começo e fim do corte (na tela)
SNAP, OPEN_END, CLOSE_END, TOTAL = 2, 18, 32, 40   # ticks (igual ao CutTimeline)


def clamp(v):
    return max(0.0, min(1.0, v))


def bg():
    im = Image.new("RGBA", (W, H), (58, 70, 62, 255))
    d = ImageDraw.Draw(im)
    for y in range(H // 2 + 20, H):
        d.line([(0, y), (W, y)], fill=(70 + (y % 7), 96 + (y % 5), 60, 255))
    for i in range(4):
        x = 150 + i * 52
        d.rectangle([x, H // 2 - 50, x + 48, H // 2 + 20], fill=(118, 118, 120, 255), outline=(90, 90, 92, 255))
    d.rectangle([40, 96, 58, 160], fill=(60, 60, 140, 255))          # o mago (silhueta)
    d.ellipse([39, 78, 59, 98], fill=(210, 170, 140, 255))
    return im


def glow(im, layer, color, radius=8, strength=1.0):
    a = layer.split()[3].filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", im.size, color + (0,))
    g.putalpha(a.point(lambda v: int(min(255, v * strength))))
    return Image.alpha_composite(Image.alpha_composite(im, g), layer)


def at(t):
    return (A[0] + (B[0] - A[0]) * t, A[1] + (B[1] - A[1]) * t)


def normal():
    dx, dy = B[0] - A[0], B[1] - A[1]
    ln = math.hypot(dx, dy)
    return -dy / ln, dx / ln


def lens(d, t0, t1, width, fill, jag=0.0, seed=0):
    """Lente entre as frações t0..t1 do corte; jag deixa a borda serrilhada (espaço rachando)."""
    r = random.Random(seed)
    nx, ny = normal()
    top, bot = [], []
    n = 24
    for i in range(n + 1):
        t = t0 + (t1 - t0) * i / n
        w = math.sin((i / n) * math.pi) * width
        j1 = 1 + jag * (r.random() - 0.5)
        j2 = 1 + jag * (r.random() - 0.5)
        x, y = at(t)
        top.append((x + nx * w * j1, y + ny * w * j1))
        bot.append((x - nx * w * j2, y - ny * w * j2))
    d.polygon(top + bot[::-1], fill=fill)


def cracks(d, grow, alpha, seed=5):
    """Rachaduras em zigue-zague saindo da linha (crescem com 'grow')."""
    r = random.Random(seed)
    nx, ny = normal()
    for k in range(7):
        t = 0.12 + k * 0.12 + r.uniform(-0.03, 0.03)
        side = 1 if k % 2 == 0 else -1
        x, y = at(t)
        pts = [(x, y)]
        length = r.uniform(14, 26) * grow
        for s in range(3):
            ang = r.uniform(-0.7, 0.7)
            step = length / 3
            x += (nx * side * math.cos(ang) + (B[0] - A[0]) / 260 * math.sin(ang)) * step
            y += (ny * side * math.cos(ang) + (B[1] - A[1]) / 260 * math.sin(ang)) * step
            pts.append((x, y))
        d.line(pts, fill=WHITE + (int(alpha),), width=1)


def square(d, c, s, ang, col, width=1):
    pts = [(c[0] + math.cos(ang + k * math.pi / 2) * s, c[1] + math.sin(ang + k * math.pi / 2) * s) for k in range(4)]
    d.line(pts + [pts[0]], fill=col, width=width)


def tension(k):
    im = bg()
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    grow = clamp(k * 1.3)
    d.line([A, at(grow)], fill=WHITE + (int(120 + 120 * k),), width=1)      # fio-guia crescendo
    cracks(d, grow * k, 90 + 150 * k)
    hand = (62, 116)
    for i in range(3):                                                        # ondulação na mão (lente)
        rr = 6 + i * 7 + k * 6
        d.ellipse([hand[0] - rr, hand[1] - rr, hand[0] + rr, hand[1] + rr], outline=CYAN + (int(160 * (1 - i / 3) * (0.4 + k)),))
    square(d, hand, 20 * (1 - k) + 5, k * 2.4, WHITE + (int(220 * k),))       # quadro geométrico fechando
    return glow(im, layer, CYAN, 5, 0.8)


def cut(t):
    """t em ticks desde o estalo."""
    im = bg()
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    width = 16 * clamp(t / SNAP) * (1.0 if t < OPEN_END else 0.85)
    ext = 1.0 if t < OPEN_END else 1.0 - clamp((t - OPEN_END) / (CLOSE_END - OPEN_END))
    t0, t1 = 0.5 - 0.5 * ext, 0.5 + 0.5 * ext
    shear = math.sin(clamp(t / 14) * math.pi) * 5 if t < 14 else 0
    nx, ny = normal()
    if shear > 0.2:                                                            # o espaço deslizando (vidro desalinhado)
        for side in (1, -1):
            off = side * shear
            pts = [at(0.02), at(0.98)]
            band = [(pts[0][0] + nx * side * 22 + off, pts[0][1] + ny * side * 22), (pts[1][0] + nx * side * 22 + off, pts[1][1] + ny * side * 22),
                    (pts[1][0] + off, pts[1][1]), (pts[0][0] + off, pts[0][1])]
            d.polygon(band, fill=GLASS + (40,), outline=WHITE + (110,))
    if ext > 0.01:
        jag = 0.35 if t > SNAP else 0.0
        lens(d, t0, t1, width * 1.25, WHITE + (255,), jag, 1)
        lens(d, t0, t1, width, CYAN + (230,), jag, 2)
        lens(d, t0, t1, width * 0.7, PURPLE + (255,), jag * 0.5, 3)
        lens(d, t0, t1, width * 0.45, VOID + (255,), 0, 4)
        if t < OPEN_END + 4:
            cracks(d, 1.0, 200 * (1 - clamp((t - OPEN_END) / 4)))
    if t < SNAP * 2:                                                           # o clarão do estalo
        d.line([A, B], fill=WHITE + (255,), width=int(6 * (1 - t / (SNAP * 2))) + 2)
    r = random.Random(9)
    for i in range(9):                                                         # cacos voando
        if t > 14:
            break
        s = r.uniform(0.15, 0.85)
        x, y = at(s)
        side = 1 if i % 2 else -1
        dist = t * r.uniform(3, 5)
        square(d, (x + nx * side * dist, y + ny * side * dist + t * t * 0.08), 4, t * 0.5 + i, WHITE + (int(240 * (1 - t / 14)),))
    r = random.Random(11)
    for i in range(5):                                                         # cubinhos se soltando da fenda (Wahlberg)
        born = 3 + i * 3
        age = t - born
        if age < 0 or age > 18:
            continue
        x, y = at(r.uniform(0.2, 0.8))
        a = 1 - age / 18
        square(d, (x, y - age * 1.6), 3.5, age * 0.3 + i, CYAN + (int(230 * a),))
    if t >= OPEN_END:                                                          # cicatriz
        scar = 1.0 if t < CLOSE_END else 1.0 - clamp((t - CLOSE_END) / (TOTAL - CLOSE_END))
        d.line([A, B], fill=CYAN + (int(150 * scar),), width=1)
    return glow(im, layer, CYAN, 8, 1.0)


def main(out):
    frames = [("1. tensão (início)", tension(0.35)), ("2. tensão (fim)", tension(0.95)), ("3. estalo + dano", cut(1)),
              ("4. espaço desliza", cut(6)), ("5. fenda aberta", cut(14)), ("6. fechando (zíper)", cut(25)),
              ("7. cicatriz", cut(36)), ("", None)]
    sheet = Image.new("RGBA", (W * 4 + 50, (H + 28) * 2 + 10), (24, 26, 30, 255))
    d = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 16)
    except OSError:
        font = ImageFont.load_default()
    for i, (name, im) in enumerate(frames):
        x, y = 10 + (i % 4) * (W + 10), 10 + (i // 4) * (H + 28)
        if im is None:
            d.text((x + 10, y + 60), "0,25 s de tensão\n(o dano sai no estalo)\n\nfenda: ~0,8 s\nfechamento: ~0,7 s\ncicatriz: ~0,4 s",
                   fill=(220, 230, 240, 255), font=font)
            continue
        sheet.paste(im, (x, y + 22))
        d.text((x, y), name, fill=(220, 240, 255, 255), font=font)
    sheet.convert("RGB").save(out)


if __name__ == "__main__":
    main(sys.argv[1])
