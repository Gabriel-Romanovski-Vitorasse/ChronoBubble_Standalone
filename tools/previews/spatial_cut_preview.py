"""Prévia do visual da Magia Espacial (antes de entrar no jogo).

Uso (na raiz): python3 tools/previews/spatial_cut_preview.py SAIDA.png
Três quadros: o Corte (a fenda abrindo, com borda de vidro ciano e branco e o vazio roxo-negro dentro, e cacos de
vidro se soltando), o Passo (uma fenda vertical na saída e outra na chegada, ligadas por uma linha fina) e um bloco
voltando (o quadrado de vidro piscando na face). Mesmas cores do ClientSpatialFx.
"""
import math
import random
import sys
from PIL import Image, ImageDraw, ImageFilter

CYAN, WHITE, GLASS, PURPLE, VOID = (127, 232, 255), (240, 252, 255), (190, 236, 255), (150, 80, 230), (24, 10, 40)
W, H = 420, 300
rnd = random.Random(3)


def bg():
    im = Image.new("RGBA", (W, H), (58, 70, 62, 255))
    d = ImageDraw.Draw(im)
    for y in range(H // 2, H):                                          # chão de grama/terra
        d.line([(0, y), (W, y)], fill=(70 + (y % 7), 96 + (y % 5), 60, 255))
    for i in range(6):                                                  # blocos de pedra ao fundo
        x = 20 + i * 70
        d.rectangle([x, H // 2 - 60, x + 60, H // 2], fill=(118, 118, 120, 255), outline=(90, 90, 92, 255))
    return im


def glow(im, layer, color, radius=10, strength=0.9):
    a = layer.split()[3].filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", im.size, color + (0,))
    g.putalpha(a.point(lambda v: int(min(255, v * strength))))
    return Image.alpha_composite(Image.alpha_composite(im, g), layer)


def lens(d, a, b, width, fill):
    ax, ay = a
    bx, by = b
    dx, dy = bx - ax, by - ay
    ln = math.hypot(dx, dy)
    nx, ny = -dy / ln, dx / ln
    pts = []
    for i in range(21):
        t = i / 20
        w = math.sin(t * math.pi) * width
        pts.append((ax + dx * t + nx * w, ay + dy * t + ny * w))
    for i in range(20, -1, -1):
        t = i / 20
        w = math.sin(t * math.pi) * width
        pts.append((ax + dx * t - nx * w, ay + dy * t - ny * w))
    d.polygon(pts, fill=fill)


def shard(d, x, y, s, ang, col):
    pts = [(x + math.cos(ang + k * math.pi / 2) * s, y + math.sin(ang + k * math.pi / 2) * s) for k in range(4)]
    d.polygon(pts, fill=col, outline=WHITE + (255,))


def cut_frame():
    im = bg()
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    a, b = (60, 210), (370, 70)
    lens(d, a, b, 34, WHITE + (255,))
    lens(d, a, b, 27, CYAN + (235,))
    lens(d, a, b, 19, PURPLE + (255,))
    lens(d, a, b, 13, VOID + (255,))
    for _ in range(9):                                                  # cacos de vidro saindo
        t = rnd.uniform(0.15, 0.85)
        x, y = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
        off = rnd.uniform(30, 60) * (1 if rnd.random() > 0.5 else -1)
        shard(d, x + off * 0.45, y + off * 0.9, rnd.uniform(4, 8), rnd.uniform(0, 6), GLASS + (210,))
    return glow(im, layer, CYAN, 12)


def step_frame():
    im = bg()
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for cx in (90, 330):
        lens(d, (cx, 80), (cx, 240), 22, WHITE + (255,))
        lens(d, (cx, 80), (cx, 240), 16, CYAN + (235,))
        lens(d, (cx, 80), (cx, 240), 10, VOID + (255,))
    d.line([(90, 165), (330, 165)], fill=WHITE + (230,), width=3)
    d.line([(90, 165), (330, 165)], fill=CYAN + (160,), width=7)
    for x in (140, 200, 260):
        shard(d, x, 165 + rnd.uniform(-12, 12), 4, rnd.uniform(0, 6), GLASS + (200,))
    return glow(im, layer, CYAN, 10)


def seam_frame():
    im = bg()
    d0 = ImageDraw.Draw(im)
    d0.rectangle([150, 90, 270, 210], fill=(118, 118, 120, 255), outline=(90, 90, 92, 255))
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rectangle([146, 86, 274, 214], outline=WHITE + (255,), width=4)
    d.rectangle([152, 92, 268, 208], fill=CYAN + (70,))
    for (x, y) in ((156, 96), (262, 96), (156, 202), (262, 202)):
        d.rectangle([x - 5, y - 5, x + 5, y + 5], fill=WHITE + (255,))
    return glow(im, layer, CYAN, 10, 0.7)


def frag_frame():
    im = bg()
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rectangle([190, 80, 230, 250], fill=(70, 50, 90, 255))           # o mago (silhueta)
    d.ellipse([186, 40, 234, 88], fill=(70, 50, 90, 255))
    for i in range(9):
        a = i * 2 * math.pi / 9
        x, y = 210 + math.cos(a) * 90, 150 + math.sin(a) * 22
        shard(d, x, y, 9, a * 1.7, GLASS + (190,))
    return glow(im, layer, CYAN, 8, 0.8)


frames = [("Corte", cut_frame()), ("Passo", step_frame()), ("Bloco voltando", seam_frame()), ("Fragmentos", frag_frame())]
sheet = Image.new("RGBA", (W * 2 + 30, (H + 30) * 2 + 10), (24, 24, 30, 255))
for i, (label, f) in enumerate(frames):
    x, y = 10 + (i % 2) * (W + 10), 10 + (i // 2) * (H + 30)
    sheet.alpha_composite(f, (x, y + 20))
    ImageDraw.Draw(sheet).text((x, y + 4), label, fill=(230, 230, 240, 255))
sheet.save(sys.argv[1] if len(sys.argv) > 1 else "spatial_cut_preview.png")
