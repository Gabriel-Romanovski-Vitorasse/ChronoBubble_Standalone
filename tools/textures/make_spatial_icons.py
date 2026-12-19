"""Ícones da Magia Espacial na combat bar e no menu (16x16), desenhados grandes e reduzidos.

Uso (na raiz): python3 tools/textures/make_spatial_icons.py
Corte (fenda diagonal com borda de vidro ciano e o vazio roxo dentro), Orbes do Arcanjo (bolinhas roxas),
Sacrifício do Cubo (cubo de vidro trincado), Domínio do Espaço (escudo de placas de vidro) e Terço do Céu (anel com um
cubo no centro).
"""
import math
from PIL import Image, ImageDraw, ImageFilter

GUI = "src/main/resources/assets/chrono_bubble/textures/gui/spell_%s.png"
K = 16
S = 16 * K
CYAN, WHITE, PURPLE, VOID, GLASS = (127, 232, 255), (240, 252, 255), (150, 80, 230), (24, 10, 40), (190, 236, 255)


def aura(im, color, strength=0.7):
    a = im.split()[3].filter(ImageFilter.MaxFilter(K + 1)).filter(ImageFilter.GaussianBlur(K * 1.1))
    g = Image.new("RGBA", im.size, color + (0,))
    g.putalpha(a.point(lambda v: int(v * strength)))
    return Image.alpha_composite(g, im)


def cut():
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    a, b = (2.5 * K, 13.5 * K), (13.5 * K, 2.5 * K)
    nx, ny = 0.7071, 0.7071
    w = 2.2 * K
    edge = [(a[0], a[1]), (a[0] + (b[0] - a[0]) / 2 + nx * w, a[1] + (b[1] - a[1]) / 2 + ny * w), (b[0], b[1]),
            (a[0] + (b[0] - a[0]) / 2 - nx * w, a[1] + (b[1] - a[1]) / 2 - ny * w)]
    d.polygon(edge, fill=WHITE + (255,))
    inner = [(x * 0.78 + S / 2 * 0.22, y * 0.78 + S / 2 * 0.22) for x, y in edge]
    d.polygon(inner, fill=CYAN + (255,))
    core = [(x * 0.55 + S / 2 * 0.45, y * 0.55 + S / 2 * 0.45) for x, y in edge]
    d.polygon(core, fill=VOID + (255,))
    for (x, y) in ((3, 4), (12, 11), (4, 12)):                              # cacos de vidro
        d.rectangle([x * K, y * K, x * K + K * 1.2, y * K + K * 1.2], fill=GLASS + (255,))
    return aura(im, PURPLE, 0.6)


def orbs():
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    for (x, y, r) in ((8, 4, 2.4), (4, 8, 2.0), (12, 8, 2.0), (6, 12.5, 1.7), (10.5, 12.5, 1.7)):
        d.ellipse([(x - r) * K, (y - r) * K, (x + r) * K, (y + r) * K], fill=PURPLE + (255,))
        d.ellipse([(x - r * 0.5) * K, (y - r * 0.5) * K, (x + r * 0.5) * K, (y + r * 0.5) * K], fill=VOID + (255,))
        d.ellipse([(x - r * 0.75) * K, (y - r * 0.85) * K, (x - r * 0.35) * K, (y - r * 0.45) * K], fill=(230, 200, 255, 255))
    return aura(im, PURPLE, 0.8)


def cube():
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    c = S / 2
    top = [(c, 2 * K), (13 * K, 5.5 * K), (c, 9 * K), (3 * K, 5.5 * K)]
    left = [(3 * K, 5.5 * K), (c, 9 * K), (c, 14.5 * K), (3 * K, 11 * K)]
    right = [(c, 9 * K), (13 * K, 5.5 * K), (13 * K, 11 * K), (c, 14.5 * K)]
    d.polygon(top, fill=WHITE + (235,))
    d.polygon(left, fill=GLASS + (235,))
    d.polygon(right, fill=CYAN + (235,))
    d.polygon([(c - 2 * K, 8 * K), (c, 7 * K), (c + 2 * K, 8 * K), (c + 2 * K, 11 * K), (c, 12 * K), (c - 2 * K, 11 * K)],
              fill=VOID + (255,))
    for poly in (top, left, right):
        d.line(poly + [poly[0]], fill=(60, 140, 190, 255), width=K // 2)
    d.line([(4 * K, 7 * K), (6 * K, 9.5 * K), (5.5 * K, 11.5 * K)], fill=VOID + (255,), width=K // 2)   # trinca
    return aura(im, CYAN, 0.6)


def dominion():
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    for i, (x, y) in enumerate(((3, 3), (8.2, 3), (3, 8.2), (8.2, 8.2))):  # quatro placas de vidro
        col = (WHITE, GLASS, GLASS, CYAN)[i]
        d.rectangle([x * K, y * K, (x + 4.6) * K, (y + 4.6) * K], fill=col + (220,), outline=(60, 140, 190, 255), width=K // 2)
    d.ellipse([6.3 * K, 6.3 * K, 9.7 * K, 9.7 * K], fill=VOID + (255,), outline=PURPLE + (255,), width=K // 2)
    return aura(im, CYAN, 0.7)


def third():
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.ellipse([1.5 * K, 1.5 * K, 14.5 * K, 14.5 * K], outline=CYAN + (255,), width=int(K * 1.2))
    d.ellipse([3.5 * K, 3.5 * K, 12.5 * K, 12.5 * K], outline=WHITE + (200,), width=K // 2)
    for i in range(8):                                                     # dentes do anel
        a = i * math.pi / 4
        x, y = S / 2 + math.cos(a) * 6.8 * K, S / 2 + math.sin(a) * 6.8 * K
        d.rectangle([x - K * 0.7, y - K * 0.7, x + K * 0.7, y + K * 0.7], fill=WHITE + (255,))
    c = S / 2
    d.polygon([(c, c - 2.6 * K), (c + 2.6 * K, c), (c, c + 2.6 * K), (c - 2.6 * K, c)], fill=PURPLE + (255,))
    d.polygon([(c, c - 1.3 * K), (c + 1.3 * K, c), (c, c + 1.3 * K), (c - 1.3 * K, c)], fill=VOID + (255,))
    return aura(im, PURPLE, 0.6)


for name, fn in (("spatial_cut", cut), ("archangel_orbs", orbs), ("space_cube", cube), ("space_dominion", dominion),
                 ("heaven_third", third)):
    fn().resize((16, 16), Image.LANCZOS).save(GUI % name)
