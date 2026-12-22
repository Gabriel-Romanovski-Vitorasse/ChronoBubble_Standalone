"""O Sem-Nome (demônio do Grimório Negro): modelo 3D próprio, em caixas, e a prévia.

Uso (na raiz): python3 tools/models/make_grimoire_demon.py previa.png

Medidas em pixels do modelo (16 = 1 bloco), pés em y = 0, frente para -z; uns 2,9 blocos de altura.
Desenho nosso: um corpo alto e magro de tinta negra com rachaduras vermelhas, o rosto é uma página rasgada com cinco
olhos, uma coroa de cinco folhas flutua atrás da cabeça, e tiras de páginas do grimório caem da cintura e dos ombros.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import make_light_katana as k  # noqa: E402
import make_void_knight as vk  # noqa: E402

from PIL import Image  # noqa: E402

INK, INK_HI, INK_LO = (26, 22, 32), (44, 38, 54), (14, 11, 18)
RED, HOT = (214, 30, 44), (255, 120, 110)
PAGE, PAGE_LO, LINES = (222, 210, 182), (176, 160, 130), (96, 82, 74)
STEEL, STEEL_HI = (52, 50, 60), (128, 124, 138)
b = vk.b


def build(phase=1):
    p = []
    # pernas finas, joelheiras em ponta e pés em garra
    for s in (1, -1):
        c = 3.2 * s
        p.append(b(c - 1.6, 10, -1.7, c + 1.6, 21, 1.7, INK))
        p.append(b(c - 1.3, 1.5, -1.0, c + 1.3, 10, 1.8, INK_HI))
        p.append(b(c - 0.9, 9, -2.6, c + 0.9, 12.5, -1.2, INK_LO))
        p.append(b(c - 1.6, 0, -3.6, c + 1.6, 1.6, 2, INK_LO))
        for d in (-1.1, 0, 1.1):
            p.append(b(c + d - 0.3, 0, -5.2, c + d + 0.3, 0.9, -3.6, INK_HI))
        p.append(b(c - 0.25, 13, -1.85, c + 0.25, 19, -1.7, RED, glow=True))
    # tronco em ampulheta, costelas e a fenda no peito com as cinco folhas
    p.append(b(-3.6, 20, -2.2, 3.6, 24, 2.2, INK_HI))
    p.append(b(-2.8, 24, -1.9, 2.8, 28, 1.9, INK))
    p.append(b(-5.2, 28, -2.9, 5.2, 36.5, 2.9, INK))
    for s in (1, -1):
        for i in range(3):
            y = 29 + i * 2.1
            x0, x1 = (2.2, 5.0) if s > 0 else (-5.0, -2.2)
            p.append(b(x0, y, -3.3, x1, y + 0.8, -2.8, INK_HI))
    for i in range(5):
        a = math.radians(90 + 72 * i)
        x, y = 1.5 * math.cos(a), 32.6 + 1.5 * math.sin(a)
        p.append(b(x - 0.7, y - 0.7, -3.4, x + 0.7, y + 0.7, -2.9, RED if phase == 1 else HOT, glow=True))
    p.append(b(-0.25, 24.5, -2.1, 0.25, 30.6, -1.9, RED, glow=True))
    # saia de páginas rasgadas
    for i, (x, y0) in enumerate([(-4.4, 10), (-2.2, 6.5), (0, 8.5), (2.2, 5.5), (4.4, 11)]):
        for z, ang in ((-2.6, 7), (2.6, -9)):
            low = y0 + (2 if z > 0 else 0)
            r = {"origin": [x, 22, z], "axis": "x", "angle": ang}
            p.append(b(x - 1.0, low, z - 0.15, x + 1.0, 22, z + 0.15, PAGE if (i + (z > 0)) % 2 else PAGE_LO, r))
            for y in range(int(low) + 2, 21, 2):
                p.append(b(x - 0.7, y, z + (-0.25 if z < 0 else 0.15), x + 0.6, y + 0.5, z + (-0.15 if z < 0 else 0.25), LINES, r))
    p.append(b(-4.4, 21.4, -3.0, 4.4, 22.8, 3.0, INK_LO))
    # ombros com maços de páginas, braços longos e garras
    for s in (1, -1):
        c = 7.2 * s
        for i in range(3):
            p.append(b(c - 2.6 + 0.3 * i, 35.6 + 0.7 * i, -3 + 0.3 * i, c + 2.6 - 0.3 * i, 36.2 + 0.7 * i, 3 - 0.3 * i, PAGE if i % 2 else PAGE_LO,
                       {"origin": [5 * s, 36, 0], "axis": "z", "angle": -14 * s}))
        p.append(b(c - 1.5, 25, -1.6, c + 1.5, 35.6, 1.6, INK))
        p.append(b(c - 1.25, 14.5, -3.4, c + 1.25, 25.4, -0.7, INK_HI, {"origin": [c, 25, -1], "axis": "x", "angle": 14}))
        p.append(b(c - 0.3, 16, -3.6, c + 0.3, 24, -3.3, RED, {"origin": [c, 25, -1], "axis": "x", "angle": 14}, glow=True))
        for d in (-1.1, 0, 1.1):
            p.append(b(c + d - 0.35, 9.8, -6.4, c + d + 0.35, 14, -5.6, INK_LO, {"origin": [c, 14, -5], "axis": "x", "angle": 12}))
        p.append(b(c - 1.5, 13.2, -6.6, c + 1.5, 15.4, -4.0, INK_LO))
    # pescoço, cabeça e o rosto de página com cinco olhos
    p.append(b(-1.2, 36, -1.2, 1.2, 38.5, 1.2, INK_LO))
    p.append(b(-3.1, 38, -3.0, 3.1, 45.5, 3.2, INK))
    p.append(b(-2.9, 39.4, -3.5, 2.9, 45.2, -3.0, PAGE))
    p.append(b(-2.0, 37.8, -3.5, 0.6, 39.4, -3.0, PAGE))
    p.append(b(1.3, 38.6, -3.5, 2.2, 39.4, -3.0, PAGE_LO))
    for x, y, w in ((-1.5, 41.4, 0.8), (1.5, 41.4, 0.8), (-0.95, 43.1, 0.45), (0.95, 43.1, 0.45), (0, 44.3, 0.4)):
        p.append(b(x - w, y - 0.35, -3.75, x + w, y + 0.35, -3.45, RED, glow=True))
    p.append(b(-0.2, 37.9, -3.65, 0.2, 41, -3.45, LINES))
    # coroa de cinco folhas, em leque, atrás da cabeça
    for i in range(5):
        r = {"origin": [0, 43, 4.6], "axis": "z", "angle": 42 * (i - 2)}
        col = INK_LO if phase == 1 else RED
        p.append(b(-1.5, 48.5, 4.3, 1.5, 53, 4.9, col, r, glow=phase > 1))
        p.append(b(-0.9, 53, 4.3, 0.9, 54.6, 4.9, col, r, glow=phase > 1))
        p.append(b(-0.25, 47.6, 4.1, 0.25, 53.6, 5.1, RED if phase == 1 else HOT, r, glow=True))
    if phase == 1:
        # a espada larga, igual à do jogador, mas de tinta
        p.append(b(6.5, 14, -34, 8.0, 14.8, -4, STEEL))
        p.append(b(5.0, 11.2, -34, 9.4, 17.6, -11, STEEL))
        p.append(b(5.0, 10.6, -34, 9.4, 11.2, -11, STEEL_HI))
        p.append(b(4.8, 13.6, -30, 9.6, 15.0, -14, RED, glow=True))
    else:
        # fase final: asas de páginas e as quatro espadas girando em volta
        for s in (1, -1):
            for i in range(6):
                x0, x1 = (4, 25 - 2.2 * i) if s > 0 else (-(25 - 2.2 * i), -4)
                r = {"origin": [4 * s, 33, 4], "axis": "z", "angle": (38 - 16 * i) * s}
                p.append(b(x0, 32 - 0.4 * i, 4 + 0.25 * i, x1, 35.6 - 0.4 * i, 4.2 + 0.25 * i, (PAGE_LO, INK_HI, PAGE)[i % 3], r))
        for i, (w, l) in enumerate(((2.4, 26), (1.2, 22), (1.9, 24), (0.7, 26))):
            x, z = [(-17, -8), (-10, -16), (10, -16), (17, -8)][i]
            p.append(b(x - w, 8, z - 0.4, x + w, 8 + l * 0.8, z + 0.4, STEEL))
            p.append(b(x - w - 0.4, 8, z - 0.3, x - w, 8 + l * 0.8, z + 0.3, STEEL_HI))
            p.append(b(x - w - 1, 8 + l * 0.8, z - 0.7, x + w + 1, 9.2 + l * 0.8, z + 0.7, RED, glow=True))
            p.append(b(x - 0.5, 9 + l * 0.8, z - 0.5, x + 0.5, 14 + l * 0.8, z + 0.5, INK_LO))
    return p


if __name__ == "__main__":
    W, H = 470, 620
    sheet = Image.new("RGB", (W * 4, H), (24, 22, 30))
    one, two = build(1), build(2)
    c = (0, 26, 0)
    for i, (parts, title, yaw, pitch, px, at) in enumerate([
            (one, "1a parte: 3/4 de frente", 205, -8, 9.0, (0, 26, -6)), (one, "de frente", 180, -4, 9.0, c), (two, "2a parte: as quatro espadas", 200, -6, 8.0, c),
            (one + vk.steve(-26), "tamanho: Steve ao lado", 200, -6, 8.0, (-12, 26, 0))]):
        sheet.paste(k.render(parts, yaw, pitch, 0, px, (W, H), title, at), (i * W, 0))
    sheet.save(sys.argv[1])
