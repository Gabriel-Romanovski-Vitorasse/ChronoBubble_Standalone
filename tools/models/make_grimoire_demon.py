"""Demônio do Grimório Negro: modelo 3D próprio, em caixas, e a prévia das três formas.

Uso (na raiz): python3 tools/models/make_grimoire_demon.py previa.png

Medidas em pixels do modelo (16 = 1 bloco), pés em y = 0, frente para -z.
- build(1): o demônio, uns 2,3 blocos: corpo negro e magro, cabelo claro espetado, chifres enrolados, lágrimas negras,
  sorriso de dentes pontudos, braço direito rachado de vermelho, asas rasgadas e cauda.
- build(2): a segunda parte da luta: cabelo e chifres negros, marca vermelha na testa, casaco de fumaça, asas maiores e as
  quatro espadas em volta.
- small(): a forma pequena, de quem já fez o contrato (menos de 1 bloco).
Segue de perto a referência escolhida pelo autor do mod; na segunda parte, cinco folhas acendem no peito.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import make_light_katana as k  # noqa: E402
import make_void_knight as vk  # noqa: E402

from PIL import Image  # noqa: E402

INK, INK_HI, INK_LO = (24, 22, 28), (40, 37, 46), (13, 12, 16)
SKIN, SKIN_LO, HAIR, HAIR_LO = (208, 196, 186), (164, 152, 144), (240, 236, 220), (190, 184, 166)
RED, RED_LO, HOT = (206, 22, 34), (150, 20, 30), (255, 96, 86)
HORN, HORN_LO = (84, 76, 56), (52, 46, 34)
STEEL, STEEL_HI = (52, 50, 60), (128, 124, 138)
TOOTH = (246, 244, 236)
b = vk.b


def turn(x, y, z, axis, angle):
    return {"origin": [x, y, z], "axis": axis, "angle": angle}


def spike(p, x, y, z, angle, length, width, color, axis="z"):
    """Mecha ou espinho que afina: cinco caixas para cima, giradas em volta da raiz."""
    r = turn(x, y, z, axis, angle)
    for i, f in enumerate((1.0, 0.82, 0.62, 0.42, 0.2)):
        w = width * f
        p.append(b(x - w, y + length * i / 5, z - w, x + w, y + length * (i + 1) / 5 + 0.1, z + w, color, r))


def line(p, x0, y0, x1, y1, z, w, color, glow=False, d=0.12):
    """Traço reto de (x0, y0) a (x1, y1) na face da frente z."""
    n = math.hypot(x1 - x0, y1 - y0)
    p.append(b(x0 - w, y0, z - d, x0 + w, y0 + n, z + d, color, turn(x0, y0, z, "z", math.degrees(math.atan2(y1 - y0, x1 - x0)) - 90), glow=glow))


def path(p, pts, z, w, color, glow=False, d=0.12):
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        line(p, x0, y0, x1, y1, z, w, color, glow, d)


def head(p, y, hair, hair_lo, dark):
    """Cabeça com o queixo em y, uns 7 de largura; o rosto afina para baixo."""
    p.append(b(-3.4, y + 2.6, -3.4, 3.4, y + 7.5, 3.4, SKIN))
    p.append(b(-2.9, y + 1.2, -3.4, 2.9, y + 2.7, 2.8, SKIN))
    p.append(b(-1.9, y + 0.4, -3.3, 1.9, y + 1.3, 2.0, SKIN))
    p.append(b(-0.9, y - 0.1, -3.2, 0.9, y + 0.5, 1.0, SKIN))
    for s in (1, -1):
        # olho fundo inclinado, íris vermelha e a lágrima negra até o queixo
        path(p, [(0.75 * s, y + 3.95), (3.0 * s, y + 4.9)], -3.5, 0.48, INK_LO)
        path(p, [(1.35 * s, y + 4.2), (2.2 * s, y + 4.55)], -3.68, 0.24, RED, glow=True)
        path(p, [(2.3 * s, y + 4.3), (2.75 * s, y + 3.0), (2.55 * s, y + 1.9)], -3.5, 0.3, INK_LO)
        path(p, [(2.4 * s, y + 4.8), (2.9 * s, y + 6.6)], -3.5, 0.3, INK_LO)
        for i, w in enumerate((0.95, 0.6, 0.28)):                                                        # orelha pontuda
            p.append(b(min(3.2 * s, (3.2 + 0.9) * s) + 0.85 * i * s, y + 3.6 - w + 0.35 * i, -0.5, max(3.2 * s, 4.1 * s) + 0.85 * i * s, y + 3.6 + w + 0.35 * i, 0.2, SKIN_LO))
    line(p, 0, y + 2.75, 0, y + 3.3, -3.45, 0.2, SKIN_LO)                                                # nariz
    # sorriso largo que sobe nos cantos, com dentes em ponta
    grin = [(-2.35, y + 2.35), (-1.3, y + 1.55), (0, y + 1.35), (1.3, y + 1.55), (2.35, y + 2.35)]
    path(p, grin, -3.5, 0.62, INK_LO)
    path(p, [(-2.0, y + 2.1), (-1.2, y + 1.55), (0, y + 1.36), (1.2, y + 1.55), (2.0, y + 2.1)], -3.62, 0.4, TOOTH)
    for i in range(8):
        x = -1.85 + i * 0.46
        base = y + 1.0 + 0.2 * x * x
        line(p, x, base, x + 0.23, base + 0.72, -3.74, 0.06, INK_LO, d=0.06)
        line(p, x + 0.46, base, x + 0.23, base + 0.72, -3.74, 0.06, INK_LO, d=0.06)
    # cabelo: tufo alto e cheio, franja caindo em pontas entre os olhos e mechas soltas do lado
    p.append(b(-3.7, y + 6.2, -3.6, 3.7, y + 8.8, 3.7, hair))
    p.append(b(-3.7, y + 2.2, 0.9, 3.7, y + 6.4, 3.8, hair_lo))
    for x, a, l, w in ((-3.2, 170, 2.3, 0.8), (-1.9, 172, 1.8, 0.85), (-0.4, 177, 4.0, 0.85), (0.6, -172, 2.9, 0.8), (2.0, -172, 1.7, 0.85), (3.2, -168, 2.3, 0.8)):
        spike(p, x - 0.25, y + 7.2, -3.3, a, l + 0.35, w, hair_lo)                                       # contorno, para a franja se ler no rosto
        spike(p, x, y + 7.2, -3.6, a, l, w * 0.9, hair)
    for s in (1, -1):
        spike(p, 3.3 * s, y + 4.6, 0.9, -118 * s, 3.4, 1.1, hair)
        spike(p, 3.2 * s, y + 3.0, 1.3, -138 * s, 3.0, 1.0, hair_lo)
        spike(p, 2.9 * s, y + 7.6, 0.8, -62 * s, 4.2, 1.4, hair_lo)
        spike(p, 2.6 * s, y + 7.4, -1.2, -40 * s, 5.6, 1.6, hair)
        spike(p, 1.5 * s, y + 7.6, -1.6, -20 * s, 7.4, 1.7, hair)
        spike(p, 1.9 * s, y + 7.4, 1.8, -30 * s, 6.6, 1.7, hair_lo)
        spike(p, 0.6 * s, y + 7.8, 1.6, -9 * s, 7.8, 1.5, hair_lo)
    spike(p, 0.1, y + 7.8, -1.8, 1, 9.2, 1.7, hair)
    for x in (-2.0, 0, 2.0):
        spike(p, x, y + 6.4, 2.6, 58, 5, 1.4, hair_lo, "x")
    # chifres de carneiro: uma volta para fora e para baixo, com anéis
    for s in (1, -1):
        for i in range(13):
            a, rad, w = 140 - 30 * i, 1.75 - 0.085 * i, 1.05 - 0.055 * i
            x, cy = (4.7 + rad * math.cos(math.radians(a))) * s, y + 5.5 + rad * math.sin(math.radians(a))
            z = -2.0 - 0.17 * i
            col = (dark if i % 2 else INK_HI) if dark else (HORN, HORN_LO)[i % 2]
            p.append(b(x - 0.5, cy - w, z - w, x + 0.5, cy + w, z + w, col, turn(x, cy, z, "z", (a - 90) * s)))


def wing(p, y, z, span, color, vein=None):
    """Asa de morcego: sai fina do ombro, sobe para fora e a barra tem gomos arredondados."""
    step = 1.1
    n = int(span / step)
    for s in (1, -1):
        for i in range(n):
            t = i / (n - 1)
            top = y + 3 + 21 * t ** 1.5
            low = y - 8 + 9.5 * t ** 1.6
            bite = (t * 4.6) % 1
            low += 4.6 * math.sqrt(max(0, 1 - (2 * bite - 1) ** 2)) * (0.45 + 0.6 * t)                          # gomo
            if t > 0.87:
                low += (top - low) * ((t - 0.87) / 0.13) ** 1.4 * 0.92                                      # fecha na ponta
            x, zz = 2.0 + i * step, z + 5 * t
            x0, x1 = sorted((x * s, (x + step + 0.05) * s))
            p.append(b(x0, low, zz - 0.2, x1, top, zz + 0.2, color))
            p.append(b(x0, top - 0.9, zz - 0.5, x1, top + 0.5, zz + 0.5, INK_HI))
            if vein and i % 5 == 3:
                p.append(b(x0 + 0.4, low + 1, zz - 0.35, x0 + 0.8, top - 1, zz - 0.18, vein, glow=True))
        spike(p, (2.0 + n * step) * s, y + 23.4, z + 5, -28 * s, 4.5, 0.7, INK_HI)


def tail(p, y, size=1.0, tip=None):
    """Cauda comprida e fina que faz uma onda para o lado e termina em tridente."""
    tip = tip or INK_LO
    n, last = 26, None
    for i in range(n + 1):
        t = i / n
        q = (size * 23 * t, y + size * (-4.6 * math.sin(math.pi * t * 0.95) + 3.6 * t * t), 2.0 + size * 4.5 * math.sin(math.pi * min(1, t * 1.2)))
        if last:
            w = (0.55 - 0.2 * t) * size
            p.append(b(-max(q[0], last[0]) - w, min(q[1], last[1]) - w, min(q[2], last[2]) - w, -min(q[0], last[0]) + w, max(q[1], last[1]) + w, max(q[2], last[2]) + w, INK))
        last = q
    x, yy, z = -last[0], last[1], last[2]
    for a, l, w in ((62, 5.2, 0.6), (18, 3.4, 0.55), (106, 3.4, 0.55)):
        spike(p, x, yy, z, a, l * size, w * size, tip)


def cracks(p, c, z, s):
    """Rachadura que desce pelo braço com galhos para os dois lados, e a mesma na face de fora."""
    main = [(0.3, 26.0), (-0.5, 24.6), (0.4, 23.0), (-0.3, 21.4), (0.6, 19.8), (-0.3, 18.2), (0.4, 16.6), (-0.4, 15.0), (0.1, 13.4)]
    path(p, [(c + x * s, y) for x, y in main], z, 0.24, RED, glow=True)
    for i, (dx, dy) in enumerate(((1.0, 0.9), (1.0, 1.0), (-1.1, 0.8), (0.8, 1.1), (-0.9, 0.9), (0.9, 0.9), (-0.9, 0.9))):
        x, y = main[i + 1]
        path(p, [(c + x * s, y), (c + (x + dx) * s, y + dy)], z, 0.17, RED, glow=True)
    side = c + 1.8 * s
    for i in range(6):
        y, o = 24.6 - i * 1.9, 0.5 if i % 2 else -0.4
        p.append(b(side - 0.1, y - 1.9, o - 0.2, side + 0.1, y, o + 0.2, RED, glow=True))
        p.append(b(side - 0.1, y - 0.3, -0.7, side + 0.1, y + 0.05, 0.8, RED, glow=True))


def body(p, phase):
    for s in (1, -1):
        c = 2.0 * s
        p.append(b(c - 1.75, 8.5, -1.7, c + 1.75, 15.5, 1.7, INK))
        p.append(b(c - 1.4, 4.5, -1.4, c + 1.4, 8.7, 1.5, INK))
        p.append(b(c - 1.1, 0, -1.1, c + 1.1, 4.7, 1.3, INK))
        p.append(b(c - 1.3, 0, -2.6, c + 1.3, 1.0, 1.5, INK_LO))
        for d in (-0.9, 0, 0.9):
            p.append(b(c + d - 0.27, 0, -3.7, c + d + 0.27, 0.6, -2.6, INK_HI))
        # a tinta que esfumaça no contorno
        for x, y, a, l in ((3.5, 13.2, 14, 3.2), (3.3, 10, 22, 2.4), (3.1, 6, 18, 2.6), (3.0, 2.2, 26, 2.2)):
            spike(p, x * s, y, 0.4, -a * s, l, 0.5, INK)
    for y0, y1, w, d in ((14.6, 17.2, 3.5, 1.8), (17.0, 19.6, 3.0, 1.7), (19.4, 22.6, 3.6, 1.9), (22.4, 26.2, 4.3, 2.1)):
        p.append(b(-w, y0, -d, w, y1, d, INK))
    # pescoço e gola: a pele aparece no alto do peito e a tinta sobe em pingos, com uma linha até o queixo
    p.append(b(-1.5, 25.8, -1.4, 1.5, 28.2, 1.4, SKIN_LO))
    for x0, x1, y in ((-3.1, -2.4, 25.2), (-2.4, -1.7, 24.3), (-1.7, -1.0, 24.7), (-1.0, -0.3, 23.7), (0.3, 1.0, 23.7), (1.0, 1.7, 24.7), (1.7, 2.4, 24.3), (2.4, 3.1, 25.2)):
        p.append(b(x0, y, -2.3, x1, 26.3, -1.9, SKIN))
    p.append(b(-0.3, 23.2, -2.36, 0.3, 28.4, -1.36, INK_LO))
    for s in (1, -1):
        path(p, [(0.5 * s, 25.9), (2.6 * s, 25.7)], -2.36, 0.14, SKIN_LO, d=0.08)                        # clavícula
        path(p, [(1.0 * s, 28.0), (0.7 * s, 26.2)], -1.45, 0.12, INK_HI, d=0.08)
    if phase == 2:
        for i in range(5):                                                                                # as cinco folhas acendem
            a = math.radians(90 + 72 * i)
            x, y = 1.05 * math.cos(a), 20.8 + 1.05 * math.sin(a)
            p.append(b(x - 0.45, y - 0.45, -2.4, x + 0.45, y + 0.45, -1.8, HOT, glow=True))
    # braços; o direito (x > 0) é mais grosso, rachado, com a mão vermelha
    for s in (1, -1):
        big = 0.35 if s > 0 or phase == 2 else 0
        c = 5.8 * s
        p.append(b(c - 1.35 - big, 20.0, -1.4 - big, c + 1.35 + big, 26.2, 1.4 + big, INK))
        p.append(b(c - 1.1 - big, 13.4, -1.3 - big, c + 1.1 + big, 20.2, 1.2 + big, INK))
        red = s > 0 and phase == 1
        p.append(b(c - 1.2, 11.2, -1.4, c + 1.2, 13.5, 1.0, RED_LO if red else INK_LO))
        for d, l in ((-0.95, 2.6), (0, 3.2), (0.95, 2.7)):
            p.append(b(c + d - 0.27, 11.3 - l, -1.5, c + d + 0.27, 11.3, -0.9, RED_LO if red else INK_LO))
        p.append(b(c - 1.7 * s - 0.28, 10.4, -1.6, c - 1.7 * s + 0.28, 12.8, -1.0, RED_LO if red else INK_LO))
        if red:
            path(p, [(c - 0.6, 13.4), (c, 12.2), (c - 0.4, 11.3)], -1.5, 0.2, RED, glow=True)
            path(p, [(c + 0.7, 13.4), (c, 12.2)], -1.5, 0.2, RED, glow=True)
        if big:
            cracks(p, c, -1.78, s)
        for x, y, a, l in ((1.5, 23.6, 20, 3), (1.4, 18.2, 24, 2.6), (1.3, 14.4, 28, 2.2)):
            spike(p, c + x * s, y, 0.5, -a * s, l, 0.5, INK)


def sword(p, x, y, z, w, l):
    p.append(b(x - w, y, z - 0.35, x + w, y + l, z + 0.35, STEEL))
    p.append(b(x - w - 0.35, y, z - 0.25, x - w, y + l, z + 0.25, STEEL_HI))
    p.append(b(x - w - 0.8, y + l, z - 0.6, x + w + 0.8, y + l + 1, z + 0.6, INK_HI))
    p.append(b(x - 0.4, y + l + 1, z - 0.4, x + 0.4, y + l + 5, z + 0.4, INK_LO))
    p.append(b(x - 0.2, y + 1, z - 0.5, x + 0.2, y + l - 1, z + 0.5, RED, glow=True))


def build(phase=1):
    p = []
    body(p, phase)
    if phase == 1:
        head(p, 27.5, HAIR, HAIR_LO, None)
        wing(p, 22, 2.4, 25, INK_LO)
        tail(p, 15)
        return p
    head(p, 27.5, INK_HI, INK, INK_LO)
    for i in range(6):                                                                                    # marca em zigue-zague na testa
        p.append(b(-3.3 + i * 1.1, 33.9 + 0.8 * (i % 2), -4.35, -2.1 + i * 1.1, 34.7 + 0.8 * (i % 2), -4.05, RED, glow=True))
    for x, a, l in ((-1.7, 9, 7.5), (0, 0, 9.5), (1.7, -9, 7.5)):                                        # espinhos retos da coroa
        spike(p, x, 35, -2.6, a, l, 0.75, HORN_LO)
    for s in (1, -1):
        # ombreira em placas com a marca vermelha e as abas do casaco de fumaça
        c = 6.3 * s
        for i in range(3):
            p.append(b(c - 2.3 + 0.35 * i, 23.4 + 1.3 * i, -2.7 + 0.2 * i, c + 2.3 - 0.35 * i, 25 + 1.3 * i, 2.7 - 0.2 * i, INK_HI if i % 2 else INK,
                       turn(4 * s, 25, 0, "z", -10 * s)))
        p.append(b(c - 0.4, 23.4, -2.95, c + 0.4, 27, -2.5, RED, turn(4 * s, 25, 0, "z", -10 * s), glow=True))
        for i, (x, l) in enumerate(((3.2, 9.5), (4.6, 12), (5.8, 8))):
            r = turn(3 * s, 15, 1, "z", (10 + 9 * i) * s)
            x0, x1 = sorted(((x - 0.9) * s, (x + 0.9) * s))
            p.append(b(x0, 15 - l, 0.6 + 0.4 * i, x1, 15, 1.1 + 0.4 * i, INK_LO if i % 2 else INK, r))
            p.append(b(x0 + 0.5, 15 - l, 0.45 + 0.4 * i, x1 - 0.5, 15 - l + 2.5, 1.25 + 0.4 * i, RED, r, glow=True))
    wing(p, 23, 3, 32, INK_LO, RED)
    tail(p, 15)
    for x, z, w, l in ((-19, -7, 1.9, 21), (-11, -13, 0.9, 19), (11, -13, 1.5, 20), (19, -7, 0.55, 22)):
        sword(p, x, 5, z, w, l)
    return p


def small():
    """Forma pequena: cabeça grande, corpo miúdo todo negro, olhos brancos, asinhas e cauda."""
    p, q = [], []
    p.append(b(-1.5, 2.6, -1, 1.5, 6.4, 1, INK))
    for s in (1, -1):
        p.append(b(0.85 * s - 0.55, 0, -0.6, 0.85 * s + 0.55, 2.8, 0.6, INK))
        p.append(b(0.85 * s - 0.6, 0, -1.3, 0.85 * s + 0.6, 0.6, 0.6, INK_LO))
        p.append(b(2.1 * s - 0.5, 2.8, -0.5, 2.1 * s + 0.5, 6.0, 0.5, INK, turn(1.5 * s, 6, 0, "z", 16 * s)))
        for i in range(6):
            x0, x1 = sorted(((1 + 1.1 * i) * s, (2.1 + 1.1 * i) * s))
            p.append(b(x0, 3 + 0.7 * i + 0.8 * (i % 2), 1.2, x1, 6 + 0.75 * i, 1.5, INK_LO))
    head(q, 6.2, HAIR, HAIR_LO, None)
    skin = {tuple(SKIN), tuple(SKIN_LO)}
    for e in q:                                                                                           # rosto negro, olhos brancos
        if tuple(e["__color"]) in skin:
            e["__color"] = INK
        elif e["__emit"] and e["from"][2] < -3.5:
            e["__color"] = TOOTH
    p += q
    tail(p, 3.4, 0.42)
    return p


if __name__ == "__main__":
    W, H = 470, 560
    k.BACK = (104, 90, 80)                                                   # fundo claro: o corpo é negro
    sheet = Image.new("RGB", (W * 4, H * 2), (24, 22, 30))
    one, two, tiny = build(1), build(2), small()
    c = (0, 21, 0)
    views = [(one, "1a parte: de frente", 180, 4, 7.6, (0, 24, 0)), (one, "3/4", 208, 6, 9.5, (0, 24, 0)), (one, "rosto", 180, 2, 26, (0, 32, 0)),
             (one + vk.steve(-26), "tamanho: Steve ao lado", 190, 5, 8.0, (-10, 20, 0)),
             (two, "2a parte: de frente", 180, 4, 6.4, (0, 24, 0)), (two, "3/4", 212, 8, 8.0, c), (tiny, "forma pequena, depois do contrato", 200, 8, 22, (0, 9, 0)),
             (tiny + vk.steve(-16), "forma pequena e Steve", 190, 5, 11, (-8, 16, 0))]
    for i, (parts, title, yaw, pitch, px, at) in enumerate(views):
        sheet.paste(k.render(parts, yaw, pitch, 0, px, (W, H), title, at), (i % 4 * W, i // 4 * H))
    sheet.save(sys.argv[1])
