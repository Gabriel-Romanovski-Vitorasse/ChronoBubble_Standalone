"""Arquivista (NPC da Masmorra Arcana): modelo 3D próprio, em caixas, e a prévia.

Uso (na raiz): python3 tools/models/make_archivist.py previa.png

Medidas em pixels do modelo (16 = 1 bloco), pés em y = 0, frente para -z; uns 2,1 blocos de altura (um pouco encurvado).
Desenho nosso: um velho mago-escriba de túnica longa azul-noite com bordas de pergaminho, capuz fundo (só a barba branca
e dois olhos azuis aparecem), um livro aberto numa mão e uma pena na outra, uma lanterna de alma pendurada na cintura,
bolsas de pergaminhos e três livros flutuando em volta dele.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import make_light_katana as k  # noqa: E402
import make_void_knight as vk  # noqa: E402

from PIL import Image  # noqa: E402

ROBE = (34, 42, 78)
ROBE_DARK = (24, 28, 54)
TRIM = (214, 196, 150)          # pergaminho
SKIN = (176, 140, 112)
BEARD = (232, 230, 222)
SHADOW = (10, 10, 18)
EYES = (120, 210, 255)
LEATHER = (96, 64, 40)
SOUL = (90, 220, 255)
GOLD = (220, 178, 70)
BOOKS = [(120, 40, 40), (40, 90, 60), (70, 50, 120)]


def b(*a, **kw):
    return vk.b(*a, **kw)


def build():
    p = []
    # túnica longa (saia larga embaixo) e bordas de pergaminho
    p.append(b(-6, 0, -4.5, 6, 14, 4.5, ROBE))
    p.append(b(-6.3, 0, -4.8, 6.3, 1.2, 4.8, TRIM))
    p.append(b(-0.7, 1, -4.9, 0.7, 14, -4.5, TRIM))                        # faixa da frente
    p.append(b(-5, 14, -3.5, 5, 24, 3.5, ROBE))                             # tronco
    p.append(b(-5.2, 14, -3.8, 5.2, 15.5, 3.8, LEATHER))                   # cinto
    p.append(b(-1, 14.2, -4.0, 1, 15.3, -3.8, GOLD))                       # fivela
    for x0 in (-5.6, 3.6):                                                 # bolsas de pergaminho no cinto
        p.append(b(x0, 11, -2.5, x0 + 2, 14.5, 0, LEATHER))
        p.append(b(x0 + 0.3, 14.5, -2.2, x0 + 0.9, 16, -1.6, TRIM))
    # lanterna de alma pendurada do lado esquerdo
    p.append(b(5.4, 12.5, -1, 5.8, 14.5, -0.6, (60, 60, 70)))
    p.append(b(4.6, 9, -1.8, 6.6, 12.5, 0.2, (40, 40, 50)))
    p.append(b(4.9, 9.5, -1.5, 6.3, 12, -0.1, SOUL, glow=True))
    # mangas largas e mãos
    for s in (-1, 1):
        x0, x1 = (5, 9) if s > 0 else (-9, -5)
        p.append(b(x0, 15, -3, x1, 23, 3, ROBE, {"origin": [7 * s, 23, 0], "axis": "x", "angle": -35}))
        p.append(b(x0 - 0.5, 13.5, -3.5, x1 + 0.5, 16, 3.5, TRIM, {"origin": [7 * s, 23, 0], "axis": "x", "angle": -35}))
    p.append(b(-8, 12, -9.5, -5.5, 14, -7.5, SKIN))                         # mão direita
    p.append(b(5.5, 12, -9.5, 8, 14, -7.5, SKIN))                           # mão esquerda
    # livro aberto na mão direita e pena na esquerda
    p.append(b(-12, 13.5, -12, -6, 14.3, -7.5, (90, 30, 30), {"origin": [-9, 14, -9.5], "axis": "x", "angle": -25}))
    p.append(b(-11.6, 14.3, -11.6, -9.1, 14.7, -7.9, (236, 226, 200), {"origin": [-9, 14, -9.5], "axis": "x", "angle": -25}))
    p.append(b(-8.9, 14.3, -11.6, -6.4, 14.7, -7.9, (236, 226, 200), {"origin": [-9, 14, -9.5], "axis": "x", "angle": -25}))
    p.append(b(6.2, 13, -9.2, 6.8, 21, -8.6, (240, 240, 240), {"origin": [6.5, 13, -9], "axis": "z", "angle": -15}))
    # cabeça no capuz: sombra, olhos, nariz e barba longa
    p.append(b(-4, 24, -4, 4, 31, 4, SHADOW))
    p.append(b(-2.8, 27.3, -4.2, -1.3, 28.1, -4.0, EYES, glow=True))
    p.append(b(1.3, 27.3, -4.2, 2.8, 28.1, -4.0, EYES, glow=True))
    p.append(b(-0.7, 25.8, -4.6, 0.7, 27.4, -4.0, SKIN))
    p.append(b(-3, 18, -4.6, 3, 26, -3.6, BEARD))                          # barba até o peito
    p.append(b(-1.8, 15.5, -4.4, 1.8, 18, -3.6, BEARD))
    # capuz (maior que a cabeça, com a ponta caída para trás) e gola
    p.append(b(-5, 23, -5.2, 5, 32.5, 4.8, ROBE_DARK))
    p.append(b(-4.2, 23.5, -5.4, 4.2, 31.6, -5.0, SHADOW))                 # abertura escura do capuz
    p.append(b(-3, 24.5, -5.6, 3, 29.5, -5.3, SHADOW))
    p.append(b(-2.8, 27.3, -5.8, -1.3, 28.1, -5.6, EYES, glow=True))
    p.append(b(1.3, 27.3, -5.8, 2.8, 28.1, -5.6, EYES, glow=True))
    p.append(b(-3, 18, -5.9, 3, 26.5, -5.6, BEARD))
    p.append(b(-1.8, 15.5, -5.8, 1.8, 18, -5.5, BEARD))
    p.append(b(-5.3, 22.5, -5.5, 5.3, 24, 5.1, TRIM))
    p.append(b(-2.5, 31, 3, 2.5, 34, 8, ROBE_DARK, {"origin": [0, 31, 4], "axis": "x", "angle": 30}))
    # três livros flutuando em volta, abertos, um pouco inclinados
    for i, (x, y, z, ang) in enumerate([(13, 26, -2, 20), (-14, 30, 4, -15), (9, 34, 8, 35)]):
        c = BOOKS[i]
        p.append(b(x - 3, y, z - 2.2, x + 3, y + 0.8, z + 2.2, c, {"origin": [x, y, z], "axis": "z", "angle": ang}))
        p.append(b(x - 2.7, y + 0.8, z - 1.9, x + 2.7, y + 1.2, z + 1.9, (236, 226, 200), {"origin": [x, y, z], "axis": "z", "angle": ang}))
        p.append(b(x - 0.3, y + 1.2, z - 1.9, x + 0.3, y + 1.5, z + 1.9, SOUL, {"origin": [x, y, z], "axis": "z", "angle": ang}, glow=True))
    return p


if __name__ == "__main__":
    parts = build()
    W, H = 470, 560
    views = [("3/4 de frente", 205, -12, (0, 18, 0), 9.5), ("de frente", 180, -6, (0, 18, 0), 9.5), ("de lado", 270, -8, (0, 18, 0), 9.5)]
    sheet = Image.new("RGB", (W * 4, H), (24, 22, 30))
    for i, (title, yaw, pitch, center, px) in enumerate(views):
        sheet.paste(k.render(parts, yaw, pitch, 0, px, (W, H), title, center), (i * W, 0))
    both = parts + vk.steve(-24)
    sheet.paste(k.render(both, 200, -8, 0, 8.0, (W, H), "tamanho: Steve ao lado", (-10, 18, 0)), (3 * W, 0))
    sheet.save(sys.argv[1])
