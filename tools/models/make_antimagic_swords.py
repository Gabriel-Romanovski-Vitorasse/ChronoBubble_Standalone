"""As quatro espadas da Antimagia (modelos 3D próprios, em caixas) e a prévia.

Uso (na raiz): python3 tools/models/make_antimagic_swords.py previa.png

Medidas em pixels (16 = 1 bloco); cada espada em pé, com a ponta para cima, o pé do cabo em y = 0 e a lâmina
no plano x-y (a espessura em z). Desenho nosso, inspirado nas referências:
  * Espada Matadora de Demônios: lâmina larga e negra que alarga no topo, com um furo em cruz perto da ponta e
    a base lascada; guarda reta e cabo grosso.
  * Espada Habitadora de Demônios: lâmina fina e pontuda, com sulco no meio e seis estrelinhas de quatro pontas
    perto da base; guarda dourada curva, como chifres, e cabo marrom com pomo dourado.
  * Espada Destruidora de Demônios: um cutelo enorme de lâmina reta e ponta em bisel, com uma guarda em cruz fina
    bem embaixo e um cabo longo.
  * Katana Retalhadora de Demônios: lâmina negra fina e levemente curva, tsuba redonda e cabo com trama vermelha.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import make_light_katana as k  # noqa: E402
from make_void_knight import steve  # noqa: E402

from PIL import Image, ImageDraw, ImageFont  # noqa: E402

FONT = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 18)


def titled(img, text):
    ImageDraw.Draw(img).text((12, 10), text, font=FONT, fill=(235, 235, 235))
    return img

BLACK = (30, 28, 34)
BLACK_L = (52, 50, 58)
EDGE = (78, 76, 86)
HOLE = (24, 22, 30)      # a cor do fundo da prévia (o furo "vaza")
GOLD = (196, 150, 64)
GOLD_D = (140, 100, 40)
BROWN = (96, 64, 40)
RED = (150, 28, 36)
GRAY = (120, 120, 126)
GRAY_D = (86, 86, 94)
STAR = (210, 210, 220)


def b(x0, y0, z0, x1, y1, z1, color, rot=None, glow=False):
    e = k.box(x0, y0, z0, x1, y1, z1, color, rot)
    e["__emit"] = 1 if glow else 0
    return e


def zrot(cx, cy, ang):
    return {"origin": [cx, cy, 0], "axis": "z", "angle": ang}


def slayer(x):
    """Espada Matadora de Demônios (a larga)."""
    p = []
    p.append(b(x - 1.4, 0, -1.4, x + 1.4, 2, 1.4, BLACK_L))               # pomo
    p.append(b(x - 1, 2, -1, x + 1, 9, 1, BLACK))                          # cabo
    for y in (3.5, 5.5, 7.5):
        p.append(b(x - 1.1, y, -1.1, x + 1.1, y + 0.6, 1.1, BLACK_L))      # voltas da faixa
    p.append(b(x - 5, 9, -1.2, x + 5, 10.5, 1.2, BLACK_L))                 # guarda
    p.append(b(x - 5.6, 8.6, -1.4, x - 4.4, 10.9, 1.4, EDGE))
    p.append(b(x + 4.4, 8.6, -1.4, x + 5.6, 10.9, 1.4, EDGE))
    # lâmina: base mais estreita, lascada, alargando até o topo
    p.append(b(x - 3, 10.5, -0.7, x + 2.4, 14, 0.7, BLACK))                # base (um lado lascado)
    p.append(b(x - 3.4, 14, -0.7, x + 3.4, 30, 0.7, BLACK))
    p.append(b(x - 4.2, 30, -0.7, x + 4.2, 36, 0.7, BLACK))                # topo largo
    p.append(b(x - 4.2, 36, -0.6, x + 4.2, 37, 0.6, EDGE))                 # topo reto
    p.append(b(x - 4.4, 29.4, -0.6, x - 3.4, 30.4, 0.6, BLACK, zrot(x - 3.4, 30, 45)))
    p.append(b(x + 3.4, 29.4, -0.6, x + 4.4, 30.4, 0.6, BLACK, zrot(x + 3.4, 30, -45)))
    p.append(b(x - 3.5, 14, -0.75, x - 3.0, 30, 0.75, EDGE))               # fio
    p.append(b(x + 3.0, 14, -0.75, x + 3.5, 30, 0.75, EDGE))
    # furo em cruz perto da ponta
    p.append(b(x - 0.5, 31, -0.8, x + 0.5, 35, 0.8, HOLE))
    p.append(b(x - 1.6, 33, -0.8, x + 1.6, 34, 0.8, HOLE))
    return p


def dweller(x):
    """Espada Habitadora de Demônios (a fina, de guarda dourada)."""
    p = []
    p.append(b(x - 1.2, 0, -1.2, x + 1.2, 1.6, 1.2, GOLD))                 # pomo
    p.append(b(x - 0.8, 1.6, -0.8, x + 0.8, 8, 0.8, BROWN))                # cabo
    p.append(b(x - 1, 7.4, -1, x + 1, 8.4, 1, GOLD))
    # guarda em chifres: dois arcos para baixo
    p.append(b(x - 2.5, 8.4, -1, x + 2.5, 9.6, 1, GOLD))
    p.append(b(x - 5, 8, -0.8, x - 2.5, 9.2, 0.8, GOLD, zrot(x - 2.5, 8.8, -25)))
    p.append(b(x + 2.5, 8, -0.8, x + 5, 9.2, 0.8, GOLD, zrot(x + 2.5, 8.8, 25)))
    p.append(b(x - 5.6, 6.6, -0.7, x - 4.4, 8.4, 0.7, GOLD_D))
    p.append(b(x + 4.4, 6.6, -0.7, x + 5.6, 8.4, 0.7, GOLD_D))
    # lâmina fina, afinando até a ponta
    p.append(b(x - 2.2, 9.6, -0.5, x + 2.2, 28, 0.5, BLACK))
    p.append(b(x - 1.6, 28, -0.5, x + 1.6, 30.5, 0.5, BLACK))
    p.append(b(x - 0.9, 30.5, -0.45, x + 0.9, 32.5, 0.45, BLACK))
    p.append(b(x - 0.4, 32.5, -0.4, x + 0.4, 34, 0.4, BLACK))
    p.append(b(x - 0.25, 11, -0.55, x + 0.25, 31, 0.55, BLACK_L))           # sulco do meio
    for sy in (12, 14.2, 16.4):                                             # estrelinhas (duas colunas)
        for sx in (-1.2, 1.2):
            p.append(b(x + sx - 0.15, sy - 0.6, -0.6, x + sx + 0.15, sy + 0.6, 0.6, STAR))
            p.append(b(x + sx - 0.6, sy - 0.15, -0.6, x + sx + 0.6, sy + 0.15, 0.6, STAR))
    p.append(b(x - 0.6, 26.5, -0.6, x + 0.6, 27.3, 0.6, STAR))             # marca perto da ponta
    return p


def destroyer(x):
    """Espada Destruidora de Demônios (o cutelo gigante)."""
    p = []
    p.append(b(x - 0.9, 0, -0.9, x + 0.9, 1.4, 0.9, GRAY_D))               # pomo
    p.append(b(x - 0.6, 1.4, -0.6, x + 0.6, 12, 0.6, GRAY_D))              # cabo longo
    p.append(b(x - 6.5, 10.5, -0.6, x + 6.5, 11.4, 0.6, GRAY_D))           # guarda em cruz fina
    p.append(b(x - 7.2, 10.2, -0.7, x - 6.3, 11.7, 0.7, GRAY))
    p.append(b(x + 6.3, 10.2, -0.7, x + 7.2, 11.7, 0.7, GRAY))
    # lâmina enorme: começa um pouco acima da guarda, reta, larga
    p.append(b(x - 5.2, 12, -0.9, x + 5.2, 42, 0.9, GRAY))
    p.append(b(x - 5.2, 12, -1.0, x - 4.4, 42, 1.0, GRAY_D))               # costas grossas
    p.append(b(x + 4.6, 12, -0.6, x + 5.4, 42, 0.6, (160, 160, 168)))      # fio
    # ponta em bisel (sobe de um lado)
    for i in range(6):                                                      # degraus: alto nas costas, baixo no fio
        p.append(b(x - 5.2, 42 + i, -0.9, x + 5.2 - i * 1.7, 43 + i, 0.9, GRAY))
        p.append(b(x + 4.6 - i * 1.7, 42 + i, -0.6, x + 5.4 - i * 1.7, 43 + i, 0.6, (160, 160, 168)))
    return p


def katana(x):
    """Katana Retalhadora de Demônios."""
    p = []
    p.append(b(x - 0.8, 0, -0.8, x + 0.8, 1, 0.8, BLACK_L))                # kashira
    for i in range(8):                                                       # cabo com trama vermelha
        y = 1 + i * 1.0
        p.append(b(x - 0.75, y, -0.75, x + 0.75, y + 1, 0.75, RED if i % 2 == 0 else BLACK))
        p.append(b(x - 0.8, y + 0.4, -0.8, x + 0.8, y + 0.6, 0.8, (200, 60, 60)))
    p.append(b(x - 2.2, 9, -2.2, x + 2.2, 9.6, 2.2, BLACK_L))               # tsuba redonda (quadrada no bloco)
    p.append(b(x - 0.9, 9.6, -0.6, x + 0.9, 10.6, 0.6, GOLD))               # habaki
    # lâmina fina, levemente curva (segmentos girando aos poucos)
    seg, y, cx, ang = 4.0, 10.6, x, 0.0
    for i in range(6):
        p.append(b(cx - 0.7, y, -0.35, cx + 0.7, y + seg + 0.2, 0.35, BLACK, zrot(cx, y, ang) if ang else None))
        p.append(b(cx + 0.45, y, -0.4, cx + 0.8, y + seg + 0.2, 0.4, EDGE, zrot(cx, y, ang) if ang else None))
        import math
        rad = math.radians(ang)
        cx -= math.sin(rad) * seg
        y += math.cos(rad) * seg
        ang += 2.2
    p.append(b(cx - 0.5, y, -0.3, cx + 0.5, y + 1.6, 0.3, EDGE, zrot(cx, y, ang + 10)))   # kissaki
    return p


SWORDS = [("Espada Matadora", slayer), ("Espada Habitadora", dweller),
          ("Espada Destruidora", destroyer), ("Katana Retalhadora", katana)]

if __name__ == "__main__":
    W, H = 360, 640
    sheet = Image.new("RGB", (W * 4 + 520, H), (24, 22, 30))
    for i, (name, fn) in enumerate(SWORDS):
        img = titled(k.render(fn(0), 200, -8, 0, 12.0, (W, H), "", (0, 24, 0)), name)
        sheet.paste(img, (i * W, 0))
    # todas lado a lado com o Steve, para o tamanho
    group = slayer(-36) + dweller(-18) + destroyer(2) + katana(20) + steve(36)
    sheet.paste(titled(k.render(group, 195, -6, 0, 5.6, (520, H), "", (0, 24, 0)), "Tamanho: Steve ao lado"), (W * 4, 0))
    sheet.save(sys.argv[1])
