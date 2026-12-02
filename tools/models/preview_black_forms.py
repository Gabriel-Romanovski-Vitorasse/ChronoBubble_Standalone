"""Prévia das formas da Antimagia sobre um jogador (medidas em pixels do modelo do jogador, pés em y = 0, frente -z).

Uso (na raiz): python3 tools/models/preview_black_forms.py previa.png

  * Forma Negra: o braço da espada (o direito) negro até o ombro, com rachaduras vermelhas; um chifre curvo do lado
    esquerdo da cabeça; o olho desse lado vermelho; fiapos de aura negra com bordas vermelhas em volta.
  * Forma União: o corpo todo negro com linhas vermelhas, dois chifres, asas de demônio grandes e uma capa rasgada.
Desenho nosso, inspirado nas referências da obra.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import make_light_katana as k  # noqa: E402

from PIL import Image, ImageDraw, ImageFont  # noqa: E402

SKIN, SHIRT, PANTS, HAIR = (200, 150, 110), (40, 46, 70), (30, 30, 44), (200, 200, 210)
BLACK, BLACK_L, RED, RED_D = (22, 18, 26), (44, 38, 50), (230, 40, 56), (120, 16, 30)


def b(x0, y0, z0, x1, y1, z1, color, rot=None, glow=False):
    e = k.box(x0, y0, z0, x1, y1, z1, color, rot)
    e["__emit"] = 1 if glow else 0
    return e


def zr(ox, oy, oz, ang):
    return {"origin": [ox, oy, oz], "axis": "z", "angle": ang}


def xr(ox, oy, oz, ang):
    return {"origin": [ox, oy, oz], "axis": "x", "angle": ang}


def yr(ox, oy, oz, ang):
    return {"origin": [ox, oy, oz], "axis": "y", "angle": ang}


def body(dx, union):
    """O jogador (Steve de cabelo claro arrepiado); na União, tudo negro com linhas vermelhas."""
    shirt = BLACK if union else SHIRT
    pants = BLACK if union else PANTS
    p = [b(dx - 4, 0, -2, dx, 12, 2, pants), b(dx, 0, -2, dx + 4, 12, 2, pants),
         b(dx - 4, 12, -2, dx + 4, 24, 2, shirt), b(dx - 4, 24, -4, dx + 4, 32, 4, SKIN)]
    # cabelo arrepiado
    p.append(b(dx - 4.2, 29.5, -4.2, dx + 4.2, 32.4, 4.2, HAIR))
    for i, (hx, hz, h) in enumerate(((-3, -2, 3), (0, -3, 4), (3, -1, 3), (-2, 2, 3), (2, 2, 4))):
        p.append(b(dx + hx - 1, 32, hz - 1, dx + hx + 1, 32 + h, hz + 1, HAIR, zr(dx + hx, 32, hz, (i - 2) * 12)))
    # braço esquerdo (do jogador; no desenho fica à direita de quem olha de frente)
    p.append(b(dx + 4, 12, -2, dx + 8, 24, 2, BLACK if union else shirt))
    if not union:
        p.append(b(dx + 4, 12, -2, dx + 8, 15, 2, SKIN))
    # braço direito: o da espada, NEGRO nas duas formas, levantado para a frente segurando a espada
    arm = xr(dx - 6, 22, 0, -60)
    p.append(b(dx - 8.2, 10, -2.2, dx - 3.8, 24, 2.2, BLACK, arm))
    for y0, y1, xo in ((12, 16, -8.25), (17, 21, -8.25), (14, 19, -3.75)):          # rachaduras vermelhas
        p.append(b(dx + xo - 0.15, y0, -0.3, dx + xo + 0.15, y1, 0.3, RED, arm, glow=True))
    # a espada (lâmina negra simples, para dar a pose)
    sw = xr(dx - 6, 22, 0, -60)
    p.append(b(dx - 6.8, -10, -1.4, dx - 5.2, 10, 1.4, BLACK_L, sw))
    p.append(b(dx - 9, 9, -1, dx - 3, 10.5, 1, BLACK, sw))
    # olho vermelho do lado do chifre
    p.append(b(dx + 1, 28, -4.15, dx + 3, 29, -4.05, RED, glow=True))
    if union:
        p.append(b(dx - 3, 28, -4.15, dx - 1, 29, -4.05, RED, glow=True))
        # linhas vermelhas no peito (um "X" de veias) e nas pernas
        for ang in (35, -35):
            p.append(b(dx - 0.25, 14, -2.15, dx + 0.25, 23, -2.05, RED, zr(dx, 18.5, -2.1, ang), glow=True))
        for lx in (-2, 2):
            p.append(b(dx + lx - 0.2, 2, -2.15, dx + lx + 0.2, 10, -2.05, RED_D))
    return p


def horn(dx, side, big=1.0):
    """Chifre curvo: três segmentos subindo e virando para trás, afinando."""
    p = []
    x, y, z = dx + side * 3.2, 31.5, -1.0
    ang = -side * 20
    for i, (ln, w) in enumerate(((3.6, 2.0), (3.2, 1.5), (2.8, 1.0))):
        ln *= big
        rot = {"origin": [x, y, z], "axis": "x", "angle": 25 + i * 22}
        p.append(b(x - w / 2, y, z - w / 2, x + w / 2, y + ln, z + w / 2, BLACK, rot))
        a = math.radians(25 + i * 22)
        y += ln * math.cos(a)
        z += ln * math.sin(a)
        x += side * 0.6
    p.append(b(x - 0.3, y - 0.2, z - 0.3, x + 0.3, y + 0.6, z + 0.3, RED_D))
    return p


def aura(dx, seed=3):
    """Fiapos de aura negra com a borda vermelha subindo em volta do corpo."""
    import random
    random.seed(seed)
    p = []
    for _ in range(9):
        a = random.random() * math.tau
        r = 8 + random.random() * 3
        x, z = dx + math.cos(a) * r, math.sin(a) * r
        y = random.random() * 26
        h = 3 + random.random() * 4
        rot = {"origin": [x, y, z], "axis": "z", "angle": random.uniform(-20, 20)}
        p.append(b(x - 0.6, y, z - 0.6, x + 0.6, y + h, z + 0.6, BLACK, rot))
        p.append(b(x - 0.2, y + h, z - 0.2, x + 0.2, y + h + 1.2, z + 0.2, RED, rot, glow=True))
    return p


def wings(dx):
    """Asas de demônio: um osso que sobe das costas, três dedos que abrem e a membrana em placas finas."""
    p = []
    for s in (-1, 1):
        root = (dx + s * 2, 22, 2.2)
        # osso principal, subindo e abrindo para o lado
        p.append(b(root[0], root[1] - 0.8, root[2], root[0] + s * 16, root[1] + 0.8, root[2] + 1.4, BLACK,
                   zr(root[0], root[1], root[2], s * 28)))
        tip = (root[0] + s * 16 * math.cos(math.radians(28)), root[1] + 16 * math.sin(math.radians(28)), root[2])
        for i, (ang, ln) in enumerate(((-70, 14), (-95, 16), (-120, 12))):        # dedos para baixo e para fora
            a = math.radians(ang)
            rot = zr(tip[0], tip[1], tip[2] + 0.4, s * ang if s > 0 else -ang - 180)
            p.append(b(tip[0], tip[1] - 0.5, tip[2], tip[0] + ln, tip[1] + 0.5, tip[2] + 1.0, BLACK_L, rot))
        # membrana: placas finas entre os dedos, um pouco atrás
        for j in range(8):
            t = j / 8
            px = root[0] + s * (1 + 14 * t)
            top = root[1] + 14 * t * 0.5 + 4
            ln = 10 + 10 * math.sin(t * math.pi)
            p.append(b(min(px, px + s * 2.4), top - ln, root[2] + 0.4, max(px, px + s * 2.4), top, root[2] + 0.8, (30, 22, 34)))
            p.append(b(min(px, px + s * 2.4), top - ln - 0.6, root[2] + 0.4, max(px, px + s * 2.4), top - ln, root[2] + 0.8, RED_D))
    return p


def cape(dx):
    p = [b(dx - 4.5, 23, 2.1, dx + 4.5, 24.5, 2.8, BLACK)]
    for i in range(6):                                                         # tiras rasgadas, de tamanhos diferentes
        x0 = dx - 4.5 + i * 1.5
        low = 4 + (i * 7) % 5
        p.append(b(x0, low, 2.2, x0 + 1.5, 23, 2.7, BLACK, xr(x0, 23, 2.4, 8)))
        p.append(b(x0, low - 0.5, 2.2, x0 + 1.5, low, 2.7, RED_D, xr(x0, 23, 2.4, 8)))
    return p


def black_form(dx):
    return body(dx, False) + horn(dx, 1, 1.6) + aura(dx)


def union_form(dx):
    return body(dx, True) + horn(dx, 1, 1.4) + horn(dx, -1, 1.4) + wings(dx) + cape(dx) + aura(dx, 7)


if __name__ == "__main__":
    f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 18)
    W, H = 420, 560
    views = [("Forma Negra — frente", black_form, 200, -8), ("Forma Negra — costas", black_form, 20, -8),
             ("Forma União — frente", union_form, 200, -8), ("Forma União — costas", union_form, 20, -10)]
    sheet = Image.new("RGB", (W * 4, H), (24, 22, 30))
    for i, (title, fn, yaw, pitch) in enumerate(views):
        img = k.render(fn(0), yaw, pitch, 0, 9.0, (W, H), "", (0, 20, 0))
        ImageDraw.Draw(img).text((12, 10), title, font=f, fill=(235, 235, 235))
        sheet.paste(img, (i * W, 0))
    sheet.save(sys.argv[1])
