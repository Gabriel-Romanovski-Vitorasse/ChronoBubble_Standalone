"""Demônio do Grimório Negro: modelo 3D próprio, em caixas, e a prévia das três formas.

Uso (na raiz): python3 tools/models/make_grimoire_demon.py previa.png

Medidas em pixels do modelo (16 = 1 bloco), pés em y = 0, frente para -z.
- build(1): o demônio, uns 2,3 blocos: corpo negro e magro, cabelo claro espetado, chifres enrolados, lágrimas negras,
  sorriso de dentes pontudos, braço direito rachado de vermelho, asas rasgadas e cauda.
- build(2): a segunda parte da luta: cabelo e chifres negros, marca vermelha na testa, casaco de fumaça, asas maiores e as
  quatro espadas em volta.
- small(): a forma pequena, de quem já fez o contrato (menos de 1 bloco).
Nosso, para não ser igual à inspiração: as cinco folhas no peito, a faixa de páginas rasgadas na cintura, a ponta da
cauda em folha e o anel vermelho nos chifres.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import make_light_katana as k  # noqa: E402
import make_void_knight as vk  # noqa: E402

from PIL import Image  # noqa: E402

INK, INK_HI, INK_LO = (24, 22, 28), (40, 37, 46), (13, 12, 16)
SKIN, SKIN_LO, HAIR, HAIR_LO = (226, 220, 210), (190, 182, 174), (232, 228, 212), (184, 178, 160)
RED, HOT = (214, 26, 38), (255, 96, 86)
HORN, HORN_LO = (122, 100, 76), (84, 68, 54)
PAGE, PAGE_LO = (222, 210, 182), (176, 160, 130)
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


def head(p, y, hair, hair_lo, dark):
    """Cabeça de 7x7,5x7 com o queixo em y."""
    p.append(b(-3.5, y + 1, -3.5, 3.5, y + 7.5, 3.5, SKIN))
    p.append(b(-2.4, y, -3.4, 2.4, y + 1, 2.0, SKIN))
    for s in (1, -1):
        p.append(b(1.75 * s - 1.35, y + 3.7, -3.75, 1.75 * s + 1.35, y + 5.1, -3.4, INK_LO))            # olho fundo
        p.append(b(1.7 * s - 0.55, y + 4.05, -3.95, 1.7 * s + 0.55, y + 4.75, -3.7, RED, glow=True))
        p.append(b(2.1 * s - 0.3, y + 0.6, -3.72, 2.1 * s + 0.3, y + 3.8, -3.4, INK_LO))                 # lágrima negra
        p.append(b(2.1 * s - 0.25, y + 5.0, -3.72, 2.1 * s + 0.25, y + 6.2, -3.4, INK_LO))
        p.append(b(3.4 * s - 0.5, y + 3, -0.9, 3.4 * s + 0.9 * s + 0.5, y + 4.6, 0.3, SKIN_LO, turn(3.4 * s, y + 3.4, 0, "z", -24 * s)))
    p.append(b(-1.9, y + 1.0, -3.7, 1.9, y + 2.2, -3.4, INK_LO))                                         # sorriso
    for i in range(6):
        x = -1.75 + i * 0.6
        p.append(b(x, y + (1.6 if i % 2 else 1.05), -3.85, x + 0.45, y + (2.15 if i % 2 else 1.65), -3.65, TOOTH))
    # cabelo: topo, franja em pontas e as mechas para cima e para trás
    p.append(b(-3.8, y + 6.3, -3.8, 3.8, y + 8.4, 3.9, hair))
    p.append(b(-3.8, y + 2.6, 0.8, 3.8, y + 6.6, 3.9, hair_lo))
    for x, l in ((-3.0, 1.0), (-1.6, 0.2), (0.0, 1.5), (1.5, 0.3), (3.0, 0.9)):
        p.append(b(x - 0.75, y + 6.4 - l, -4.1, x + 0.75, y + 7.2, -3.5, hair))
        p.append(b(x - 0.35, y + 5.8 - l, -4.05, x + 0.35, y + 6.5 - l, -3.55, hair_lo))
    for x, a, l, z in ((-3.2, 54, 4.2, 0.5), (-2.4, 32, 6.0, -1.5), (-0.9, 11, 7.2, -1.6), (0.9, -9, 7.0, -1.6), (2.4, -32, 6.2, -1.5), (3.2, -54, 4.2, 0.5),
                       (-2.8, 44, 5.8, 2), (0, 2, 6.6, 1.6), (2.8, -44, 5.8, 2)):
        spike(p, x, y + 6.8, z, a, l + 0.8, 1.75, hair if z < 0 else hair_lo)
    for x in (-2.2, 0, 2.2):
        spike(p, x, y + 6, 3, 66, 5, 1.2, hair_lo, "x")
    # chifres de carneiro enrolados dos lados, com um anel vermelho perto da raiz
    for s in (1, -1):
        for i in range(12):
            a, rad, w = 150 - 33 * i, 2.35 - 0.13 * i, 1.25 - 0.075 * i
            x, cy = (6.0 - rad * math.cos(math.radians(180 - a)) * -1) * s, y + 4.9 + rad * math.sin(math.radians(a))
            z = -1.6 - 0.16 * i
            col = RED if i == 2 else dark if dark and i % 2 else (HORN, HORN_LO)[i % 2] if not dark else INK_HI
            p.append(b(x - 0.75, cy - w, z - w, x + 0.75, cy + w, z + w, col, turn(x, cy, z, "z", (a - 90) * s), glow=i == 2))


def wing(p, y, z, span, color, vein=None):
    """Asa de morcego rasgada: colunas com o alto em arco e a barra em gomos."""
    for s in (1, -1):
        n = int(span / 1.5)
        for i in range(n):
            t = i / (n - 1)
            x = 2.2 + i * 1.5
            top = y + 9.5 * math.sin(math.pi * min(1, t * 0.62 + 0.08)) + 7 * t
            low = y - 7 * (1 - t) - 3 + 15 * t * t + 3.2 * abs(math.sin(t * math.pi * 3.5))
            if low > top - 1.2:
                low = top - 1.2
            zz = z + 4.5 * t
            x0, x1 = sorted((x * s, (x + 1.55) * s))
            p.append(b(x0, low, zz - 0.2, x1, top, zz + 0.2, color))
            p.append(b(x0, top - 0.6, zz - 0.55, x1, top + 0.7, zz + 0.55, INK_HI))
            if vein and i % 4 == 2:
                p.append(b(x0 + 0.5, low + 1, zz - 0.35, x0 + 1.0, top - 1, zz - 0.18, vein, glow=True))
        x = (2.2 + n * 1.5) * s
        spike(p, x, top - 0.5, z + 4.5, -52 * s, 4, 0.7, INK_HI)


def tail(p, y, length, size=1.0):
    x, yy, z = 0.0, y, 2.0
    for i in range(length):
        a = i / (length - 1)
        nx, ny, nz = x + 1.45 * size * math.sin(a * 3.4) * 1.1, yy + size * (-1.0 + 2.3 * a), z + 1.05 * size * math.cos(a * 2.2)
        p.append(b(min(x, nx) - 0.42 * size, min(yy, ny) - 0.42 * size, min(z, nz) - 0.42 * size, max(x, nx) + 0.42 * size, max(yy, ny) + 0.42 * size,
                   max(z, nz) + 0.42 * size, INK))
        x, yy, z = nx, ny, nz
    for i, (w, h) in enumerate(((0.9, 0), (2.0, 1), (2.2, 2), (1.4, 3), (0.6, 4))):                       # ponta em folha
        p.append(b(x - w * size, yy + h * size, z - 0.35 * size, x + w * size, yy + (h + 1) * size, z + 0.35 * size, INK_LO))
    p.append(b(x - 0.2 * size, yy + 0.5 * size, z - 0.5 * size, x + 0.2 * size, yy + 4 * size, z + 0.5 * size, RED, glow=True))


def cracks(p, x, z, y0, y1, seed):
    """Rachadura vermelha em zigue-zague na frente e do lado de um membro."""
    n, side = 5, 1
    h = (y1 - y0) / n
    for i in range(n):
        o = 0.55 * side
        p.append(b(x + o - 0.3, y0 + i * h, z - 0.22, x + o + 0.3, y0 + (i + 1) * h, z + 0.1, RED, glow=True))
        p.append(b(x - 0.8, y0 + (i + 1) * h - 0.45, z - 0.22, x + 0.8, y0 + (i + 1) * h, z + 0.1, RED, glow=True))
        if (i + seed) % 2:
            p.append(b(x + 0.6 * side, y0 + (i + 0.4) * h, z - 0.22, x + 1.3 * side + 0.3, y0 + (i + 0.4) * h + 0.45, z + 0.1, RED, glow=True))
        side = -side


def body(p, phase):
    for s in (1, -1):
        c = 2.1 * s
        p.append(b(c - 1.7, 6.5, -1.7, c + 1.7, 14.5, 1.7, INK))
        p.append(b(c - 1.35, 0, -1.3, c + 1.35, 6.8, 1.5, INK))
        p.append(b(c - 1.5, 0, -2.8, c + 1.5, 1.2, 1.6, INK_LO))
        for d in (-1, 0, 1):
            p.append(b(c + d - 0.28, 0, -3.8, c + d + 0.28, 0.7, -2.8, INK_HI))
        spike(p, 3.7 * s, 6, 0.4, -28 * s, 2.6, 0.5, INK)                                                # contorno que esfumaça
    p.append(b(-3.4, 13.5, -1.8, 3.4, 18, 1.8, INK))
    p.append(b(-2.9, 17.5, -1.7, 2.9, 20, 1.7, INK))
    p.append(b(-4.2, 19.5, -2.1, 4.2, 26, 2.1, INK))
    # pescoço e peito claros, com a tinta subindo em pontas e uma linha até o queixo
    p.append(b(-1.5, 25.5, -1.4, 1.5, 28, 1.4, SKIN_LO))
    for y0, y1, w in ((25.0, 26.1, 3.0), (24.0, 25.0, 2.3), (23.2, 24.0, 1.5), (22.5, 23.2, 0.8)):          # decote em V
        p.append(b(-w, y0, -2.3, w, y1, -1.9, SKIN))
    p.append(b(-0.3, 22.0, -2.45, 0.3, 28.2, -1.35, INK_LO))
    for x in (-2.5, 2.5):
        p.append(b(x - 0.3, 24.6, -2.45, x + 0.3, 25.6, -2.2, INK))
    for i in range(5):                                                                                    # as cinco folhas
        a = math.radians(90 + 72 * i)
        x, y = 1.05 * math.cos(a), 20.6 + 1.05 * math.sin(a)
        p.append(b(x - 0.45, y - 0.45, -2.4, x + 0.45, y + 0.45, -2.0, RED if phase == 1 else HOT, glow=True))
    # faixa de páginas rasgadas na cintura
    p.append(b(-3.7, 13.6, -2.1, 3.7, 14.6, 2.1, INK_LO))
    for x, l in ((-2.8, 4.5), (-1.0, 6.5), (1.4, 3.6), (3.0, 5.6)):
        r = turn(x, 14, -2, "x", 6)
        p.append(b(x - 0.8, 14 - l, -2.35, x + 0.8, 14, -2.1, PAGE if l > 5 else PAGE_LO, r))
        for y in range(1, int(l), 2):
            p.append(b(x - 0.5, 14 - y - 0.6, -2.45, x + 0.4, 14 - y - 0.25, -2.3, (96, 82, 74), r))
    # braços; o direito (x > 0) é maior e rachado de vermelho
    for s in (1, -1):
        big = 0.35 if s > 0 or phase == 2 else 0
        c = 5.7 * s
        p.append(b(c - 1.4 - big, 19.5, -1.5 - big, c + 1.4 + big, 26, 1.5 + big, INK))
        p.append(b(c - 1.15 - big, 13.4, -1.4 - big, c + 1.15 + big, 19.7, 1.2 + big, INK_HI if s > 0 else INK))
        p.append(b(c - 1.3, 11.4, -1.5, c + 1.3, 13.5, 1.0, RED if s > 0 and phase == 1 else INK_LO))
        for d in (-0.95, 0, 0.95):
            p.append(b(c + d - 0.27, 9.0, -1.4, c + d + 0.27, 11.5, -0.8, RED if s > 0 and phase == 1 else INK_LO))
        if big:
            cracks(p, c, -1.5 - big, 13.6, 25.6, 0 if s > 0 else 1)
        spike(p, c + 1.3 * s, 22, 0.5, -30 * s, 3, 0.5, INK)
        spike(p, c + 1.1 * s, 16, 0.5, -34 * s, 2.4, 0.4, INK)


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
        wing(p, 22, 2.6, 22, INK_LO)
        tail(p, 14, 13)
        return p
    head(p, 27.5, INK_HI, INK, INK_LO)
    for i in range(6):                                                                                    # marca em zigue-zague na testa
        p.append(b(-3.3 + i * 1.1, 33.7 + 0.8 * (i % 2), -4.35, -2.1 + i * 1.1, 34.7 + 0.8 * (i % 2), -4.05, RED, glow=True))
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
    wing(p, 23, 3, 30, INK_LO, RED)
    tail(p, 14, 13)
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
    tail(p, 3.4, 9, 0.6)
    return p


if __name__ == "__main__":
    W, H = 470, 560
    k.BACK = (104, 90, 80)                                                   # fundo claro: o corpo é negro
    sheet = Image.new("RGB", (W * 4, H * 2), (24, 22, 30))
    one, two, tiny = build(1), build(2), small()
    c = (0, 21, 0)
    views = [(one, "1a parte: de frente", 180, 4, 9.5, c), (one, "3/4", 212, 6, 9.5, c), (one, "de lado", 268, 4, 9.5, (0, 21, 4)),
             (one + vk.steve(-26), "tamanho: Steve ao lado", 190, 5, 8.0, (-10, 20, 0)),
             (two, "2a parte: de frente", 180, 4, 8.0, c), (two, "3/4", 212, 8, 8.0, c), (tiny, "forma pequena, depois do contrato", 200, 8, 22, (0, 9, 0)),
             (tiny + vk.steve(-16), "forma pequena e Steve", 190, 5, 11, (-8, 16, 0))]
    for i, (parts, title, yaw, pitch, px, at) in enumerate(views):
        sheet.paste(k.render(parts, yaw, pitch, 0, px, (W, H), title, at), (i % 4 * W, i // 4 * H))
    sheet.save(sys.argv[1])
