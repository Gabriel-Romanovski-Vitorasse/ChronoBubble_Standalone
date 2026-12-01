"""Cavaleiro do Vazio (chefe da Masmorra Arcana): modelo 3D próprio, em caixas, e a prévia.

Uso (na raiz): python3 tools/models/make_void_knight.py previa.png

Medidas em pixels do modelo (16 = 1 bloco), pés em y = 0, frente para -z. Uns 3,7 blocos de altura (o Steve tem 2).
Desenho nosso: armadura negra de placas com fendas roxas brilhando, elmo fechado com uma fenda de visão roxa e dois
chifres curvos para trás, ombreiras grandes com espinhos, capa rasgada e uma espada grande de lâmina negra rachada
de luz roxa, apoiada no chão à frente.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import make_light_katana as k  # noqa: E402  (reaproveita o desenho com z-buffer)

from PIL import Image, ImageDraw  # noqa: E402

STEEL = (44, 42, 56)
PLATE = (66, 62, 84)
EDGE = (92, 86, 116)
VOID = (16, 10, 26)
GLOW = (176, 96, 255)
CAPE = (34, 18, 44)
CAPE_IN = (70, 30, 90)


def b(x0, y0, z0, x1, y1, z1, color, rot=None, glow=False):
    e = k.box(x0, y0, z0, x1, y1, z1, color, rot)
    e["__emit"] = 1 if glow else 0
    return e


def build():
    p = []
    for s in (-1, 1):                                                       # pernas, joelheiras e botas
        x0, x1 = (1, 7) if s > 0 else (-7, -1)
        p.append(b(x0, 4, -3, x1, 24, 3, STEEL))
        p.append(b(x0 - 0.5, 0, -4.5, x1 + 0.5, 4.5, 3.5, PLATE))
        p.append(b(x0 - 0.3, 11, -3.8, x1 + 0.3, 15, -2.6, EDGE))
        p.append(b(x0 + 2, 12, -4.0, x1 - 2, 14, -3.7, GLOW, glow=True))
    p.append(b(-9, 24, -4.5, 9, 27, 4.5, PLATE))                            # cinturão e saiote de placas
    p.append(b(-2, 24.5, -4.9, 2, 26.5, -4.4, GLOW, glow=True))
    for x0 in (-8, -3, 2):
        p.append(b(x0, 16, -5, x0 + 5, 25, -4, EDGE))
        p.append(b(x0, 16, 4, x0 + 5, 25, 5, EDGE))
    p.append(b(-9, 27, -5, 9, 44, 5, STEEL))                                # tronco e peitoral
    p.append(b(-8, 30, -6.2, 8, 43, -5, PLATE))
    p.append(b(-0.6, 30.5, -6.6, 0.6, 42.5, -6.1, GLOW, glow=True))         # fenda roxa no peito
    for y in (34, 38):
        p.append(b(-6, y, -6.5, -1.2, y + 0.8, -6.1, GLOW, glow=True))
        p.append(b(1.2, y, -6.5, 6, y + 0.8, -6.1, GLOW, glow=True))
    for s in (-1, 1):                                                       # ombreiras com espinhos, braços, manoplas
        x0, x1 = (8, 16) if s > 0 else (-16, -8)
        cx = 12 * s
        p.append(b(x0, 40, -6, x1, 47, 6, PLATE, {"origin": [cx, 44, 0], "axis": "z", "angle": -12 * s}))
        p.append(b(x0 + 1, 39, -6.4, x1 - 1, 40.5, 6.4, EDGE, {"origin": [cx, 44, 0], "axis": "z", "angle": -12 * s}))
        for z in (-3, 1):
            p.append(b(cx - 1, 46, z, cx + 1, 52, z + 2, EDGE, {"origin": [cx, 46, z + 1], "axis": "z", "angle": -25 * s}))
        ax0, ax1 = (10, 15) if s > 0 else (-15, -10)
        p.append(b(ax0, 28, -3, ax1, 41, 3, STEEL))
        p.append(b(ax0 - 0.7, 23, -3.8, ax1 + 0.7, 30, 3.8, PLATE))
        p.append(b(ax0, 26, -4.1, ax1, 27, -3.8, GLOW, glow=True))
    p.append(b(-5, 44, -5, 5, 47, 5, EDGE))                                 # gorjal
    p.append(b(-6.5, 46, -6.5, 6.5, 59, 6.5, STEEL))                        # elmo fechado
    p.append(b(-7, 50, -7.2, 7, 54, -6.4, PLATE))
    p.append(b(-5, 51.5, -7.5, 5, 52.6, -7.1, GLOW, glow=True))             # fenda de visão
    p.append(b(-1, 46, -7.3, 1, 51, -6.5, PLATE))                           # nariz do elmo
    p.append(b(-1, 58, -5, 1, 61, 6, EDGE))                                 # crista
    for s in (-1, 1):                                                       # chifres curvos para trás
        x = 6.5 * s
        p.append(b(x - 1.2, 54, -1.5, x + 1.2, 60, 1.5, VOID, {"origin": [x, 54, 0], "axis": "z", "angle": -20 * s}))
        p.append(b(x + 1.0 * s - 1, 58, 0, x + 1.0 * s + 1, 63, 2.5, VOID, {"origin": [x, 58, 1], "axis": "x", "angle": 35}))
        p.append(b(x + 1.0 * s - 0.6, 61, 3, x + 1.0 * s + 0.6, 65, 4.5, VOID, {"origin": [x, 61, 3], "axis": "x", "angle": 60}))
    # capa rasgada: faixas de comprimentos diferentes, um pouco afastada das costas
    for i, (x0, bottom) in enumerate([(-11, 6), (-7, 2), (-3, 8), (1, 3), (5, 5), (9, 9)]):
        p.append(b(x0, bottom, 5.5, x0 + 4, 45, 6.6, CAPE, {"origin": [0, 45, 6], "axis": "x", "angle": 7}))
        p.append(b(x0 + 0.5, bottom + 1, 5.3, x0 + 3.5, 44, 5.5, CAPE_IN, {"origin": [0, 45, 6], "axis": "x", "angle": 7}))
    # espada grande apoiada no chão, à frente e à direita, segura pela mão direita
    sx, sz = 15.5, -9
    p.append(b(sx - 2.2, 1, sz - 0.6, sx + 2.2, 24, sz + 0.6, VOID))        # lâmina negra
    p.append(b(sx - 0.5, 0, sz - 0.4, sx + 0.5, 1.5, sz + 0.4, VOID))       # ponta
    for y0, x0 in ((4, -0.8), (9, 0.4), (14, -0.6), (19, 0.2)):              # rachaduras de luz roxa
        p.append(b(sx + x0, y0, sz - 0.8, sx + x0 + 0.6, y0 + 3.2, sz + 0.8, GLOW, glow=True))
    p.append(b(sx - 0.25, 2, sz - 0.75, sx + 0.25, 23, sz + 0.75, GLOW, glow=True))   # fio
    p.append(b(sx - 6, 24, sz - 1.2, sx + 6, 26.2, sz + 1.2, PLATE))        # guarda
    p.append(b(sx - 6.5, 24.6, sz - 1.4, sx - 5, 25.6, sz + 1.4, GLOW, glow=True))
    p.append(b(sx + 5, 24.6, sz - 1.4, sx + 6.5, 25.6, sz + 1.4, GLOW, glow=True))
    p.append(b(sx - 1, 26.2, sz - 1, sx + 1, 33, sz + 1, STEEL))            # cabo
    p.append(b(sx - 1.6, 33, sz - 1.6, sx + 1.6, 35, sz + 1.6, GLOW, glow=True))   # pomo
    # braço direito levemente para a frente, até o cabo
    return p


def steve(dx):
    skin, shirt, pants, hair = (200, 150, 110), (60, 170, 190), (60, 60, 150), (70, 45, 30)
    return [b(dx - 4, 0, -2, dx, 12, 2, pants), b(dx, 0, -2, dx + 4, 12, 2, (50, 50, 130)), b(dx - 4, 12, -2, dx + 4, 24, 2, shirt),
            b(dx - 8, 12, -2, dx - 4, 24, 2, shirt), b(dx + 4, 12, -2, dx + 8, 24, 2, shirt), b(dx - 4, 24, -4, dx + 4, 32, 4, skin),
            b(dx - 4.1, 30, -4.1, dx + 4.1, 32.2, 4.1, hair)]


if __name__ == "__main__":
    parts = build()
    views = [("3/4 de frente", 205, -10, (0, 32, 0), 7.5), ("de lado", 270, -6, (0, 32, 0), 7.5), ("de costas", 30, -10, (0, 32, 0), 7.5)]
    W, H = 470, 600
    sheet = Image.new("RGB", (W * 4, H), (24, 22, 30))
    for i, (title, yaw, pitch, center, px) in enumerate(views):
        sheet.paste(k.render(parts, yaw, pitch, 0, px, (W, H), title, center), (i * W, 0))
    both = parts + steve(-34)
    sheet.paste(k.render(both, 200, -8, 0, 6.2, (W, H), "tamanho: Steve ao lado", (-14, 30, 0)), (3 * W, 0))
    sheet.save(sys.argv[1])
