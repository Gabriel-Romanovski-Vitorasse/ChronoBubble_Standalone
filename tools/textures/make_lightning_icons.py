"""Ícones das magias do relâmpago na combat bar e no menu (textures/gui/spell_*.png), 32x32.

Uso (na raiz do repositório): python3 tools/textures/make_lightning_icons.py
Ciano elétrico com miolo branco, no mesmo estilo dos ícones do tempo (desenhado em 8x e reduzido).
"""
import math
from PIL import Image, ImageDraw, ImageFilter

S, K = 32, 8
W = S * K
OUT = "src/main/resources/assets/chrono_bubble/textures/gui/spell_%s.png"
CYAN, DEEP, WHITE, CLOUD = (90, 230, 255), (30, 110, 170), (240, 252, 255), (120, 130, 160)


def canvas():
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)


def glow(im, radius=K * 1.6, alpha=0.75):
    a = im.split()[3].filter(ImageFilter.MaxFilter(K + 1)).filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", im.size, CYAN + (0,))
    g.putalpha(a.point(lambda v: int(v * alpha)))
    return Image.alpha_composite(g, im)


def bolt(d, pts, width):
    d.line(pts, fill=DEEP + (255,), width=int(width * 1.6), joint="curve")
    d.line(pts, fill=CYAN + (255,), width=int(width), joint="curve")
    d.line(pts, fill=WHITE + (255,), width=max(2, int(width * 0.4)), joint="curve")


def save(im, name):
    glow(im).resize((S, S), Image.LANCZOS).save(OUT % name)


def zig(x0, y0, x1, y1, n, amp, seed=0):
    pts = []
    for i in range(n + 1):
        t = i / n
        x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t
        if 0 < i < n:
            nx, ny = -(y1 - y0), (x1 - x0)
            ln = math.hypot(nx, ny)
            off = amp * (1 if (i + seed) % 2 else -1)
            x, y = x + nx / ln * off, y + ny / ln * off
        pts.append((x, y))
    return pts


# 1. Descarga: raio em linha, saindo da mão (canto inferior esquerdo) para o alvo
im, d = canvas()
shape = [(W * 0.62, W * 0.04), (W * 0.22, W * 0.55), (W * 0.47, W * 0.55), (W * 0.33, W * 0.96),
         (W * 0.8, W * 0.4), (W * 0.54, W * 0.4), (W * 0.72, W * 0.04)]
d.polygon(shape, fill=CYAN + (255,), outline=DEEP + (255,), width=K * 2)
d.polygon([((x - W * 0.5) * 0.5 + W * 0.5, (y - W * 0.5) * 0.6 + W * 0.5) for x, y in shape], fill=WHITE + (255,))
save(im, "discharge")

# 2. Passo Relâmpago: raio curto com rastro de linhas de velocidade
im, d = canvas()
for i, y in enumerate((0.35, 0.5, 0.65)):
    d.line([(W * 0.05, W * y), (W * (0.45 - i * 0.05), W * y)], fill=CYAN + (200,), width=K * 2)
bolt(d, [(W * 0.7, W * 0.1), (W * 0.48, W * 0.5), (W * 0.66, W * 0.5), (W * 0.44, W * 0.92)], K * 3)
save(im, "flash_step")

# 3. Manto de Raios: garra de energia (três lâminas curvas) com arcos
im, d = canvas()
for i, dx in enumerate((-0.22, 0.0, 0.22)):
    pts = [(W * (0.5 + dx * 0.6), W * 0.8), (W * (0.5 + dx * 0.9), W * 0.5), (W * (0.5 + dx * 1.4), W * 0.15)]
    d.line(pts, fill=DEEP + (255,), width=K * 5, joint="curve")
    d.line(pts, fill=CYAN + (255,), width=K * 3, joint="curve")
    d.line(pts, fill=WHITE + (255,), width=K, joint="curve")
d.rectangle([W * 0.3, W * 0.76, W * 0.7, W * 0.95], fill=CYAN + (255,), outline=DEEP + (255,), width=K)
save(im, "mantle")

# 4. Campo Estático: anel com faíscas para dentro
im, d = canvas()
d.ellipse([W * 0.1, W * 0.1, W * 0.9, W * 0.9], outline=CYAN + (255,), width=K * 3)
d.ellipse([W * 0.1, W * 0.1, W * 0.9, W * 0.9], outline=WHITE + (255,), width=K)
for a in range(0, 360, 60):
    t = math.radians(a)
    x0, y0 = W / 2 + math.cos(t) * W * 0.38, W / 2 + math.sin(t) * W * 0.38
    x1, y1 = W / 2 + math.cos(t) * W * 0.12, W / 2 + math.sin(t) * W * 0.12
    bolt(d, zig(x0, y0, x1, y1, 3, K * 1.2, a // 60), K * 1.4)
save(im, "static_field")

# 5. Tempestade: nuvem com três raios caindo
im, d = canvas()
for x, y, r in ((0.3, 0.32, 0.17), (0.5, 0.24, 0.2), (0.7, 0.32, 0.17), (0.5, 0.38, 0.18)):
    d.ellipse([W * (x - r), W * (y - r), W * (x + r), W * (y + r)], fill=CLOUD + (255,))
for x in (0.3, 0.52, 0.72):
    bolt(d, zig(W * x, W * 0.5, W * (x - 0.08), W * 0.95, 3, K * 1.5, int(x * 10)), K * 1.8)
save(im, "storm")
