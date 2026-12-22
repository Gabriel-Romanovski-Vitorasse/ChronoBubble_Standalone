"""Demônio do Grimório Negro: modelo 3D próprio e a prévia.

Uso (na raiz): python3 tools/models/make_grimoire_demon.py previa.png

Medidas em pixels do modelo (16 = 1 bloco), pés em y = 0, frente para -z; uns 2,6 blocos até o alto da cabeça.
As peças têm 8 cantos livres (afinam e curvam), e as formas planas (asas, rosto, gola) são recortes em linhas de pixels.
Segue de perto a referência escolhida pelo autor do mod: corpo negro e esguio, cabelo branco em pontas, chifres de
carneiro nas têmporas, lágrimas negras, sorriso fino de dentes pontudos, gola rasgada com a linha negra até o queixo,
braço direito rachado de vermelho, asas em V com a barra roída e cauda com ponta de âncora.
- build(1): o demônio.  - build(2): o mesmo, com as quatro espadas em volta (segunda parte da luta).
- small(): a forma pequena, depois do contrato.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import make_light_katana as k  # noqa: E402
import make_void_knight as vk  # noqa: E402

from PIL import Image  # noqa: E402

INK, INK_HI, INK_LO, RIM = (22, 20, 20), (34, 32, 30), (10, 9, 10), (66, 64, 44)
SKIN, SKIN_SH, SKIN_LO = (240, 230, 218), (146, 130, 130), (112, 98, 98)
HAIR, HAIR_MID, HAIR_LO = (252, 250, 244), (212, 206, 192), (158, 150, 136)
RED, RED_LO = (196, 14, 26), (128, 10, 20)
HORN, HORN_LO = (76, 70, 47), (62, 57, 38)
TOOTH, STEEL, STEEL_HI = (250, 248, 240), (52, 50, 60), (128, 124, 138)


# junta de cada parte (onde ela gira) e em quem ela está presa; _r é o lado direito dele (x > 0)
JOINTS = {
    "hips": ((0, 18, 0), None), "torso": ((0, 20.4, 0), "hips"), "head": ((0, 32.4, 0), "torso"),
    "arm_r": ((5.2, 29.4, 0), "torso"), "fore_r": ((6.6, 22.4, 0), "arm_r"), "hand_r": ((7.3, 15.6, 0), "fore_r"), "weapon": ((7.35, 13.2, -0.4), "hand_r"),
    "arm_l": ((-5.2, 29.4, 0), "torso"), "fore_l": ((-6.6, 22.4, 0), "arm_l"), "hand_l": ((-7.3, 15.6, 0), "fore_l"),
    "leg_r": ((2.0, 17.6, 0), "hips"), "shin_r": ((2.6, 9.3, 0), "leg_r"), "leg_l": ((-2.0, 17.6, 0), "hips"), "shin_l": ((-2.6, 9.3, 0), "leg_l"),
    "wing_r": ((2.5, 28.8, 2.2), "torso"), "tip_r": ((12.0, 44.0, 5.6), "wing_r"), "wing_l": ((-2.5, 28.8, 2.2), "torso"), "tip_l": ((-12.0, 44.0, 5.6), "wing_l"),
    "tail": ((0, 18.8, 1.8), "hips"), "tail_2": ((-8, 24.6, 4.6), "tail"), "tail_3": ((-16, 22.8, 6.0), "tail_2"),
}
TAG = [None]                                                                                              # membro que está sendo desenhado


# ---------- peças ----------
def piece(p, pts, color, glow=False):
    p.append({"__pts": pts, "__part": "gold", "__color": color, "__emit": 1 if glow else 0, "__tag": TAG[0]})


def joint_of(e):
    """A junta de uma peça, pelo membro e pelo lugar dela."""
    x, y, _ = [sum(q[i] for q in e["__pts"]) / 8 for i in range(3)]
    side, t = "_r" if x > 0 else "_l", e["__tag"]
    if t == "arm":
        return ("arm" if y > 22.4 else "fore" if y > 15.5 else "hand") + side
    if t == "leg":
        return ("leg" if y > 9.3 else "shin") + side
    if t == "wing":
        return ("tip" if abs(x) > 12.0 else "wing") + side
    if t == "tail":
        return "tail" if x > -8 else "tail_2" if x > -16 else "tail_3"
    return t or ("torso" if y > 20.4 else "hips")


def prism(p, a, c, wa, wc, color, da=None, dc=None, glow=False):
    """Tronco de pirâmide de a até c: meia largura wa e wc, meia profundidade da e dc."""
    da, dc = wa if da is None else da, wc if dc is None else dc
    d = [c[i] - a[i] for i in range(3)]
    n = math.sqrt(sum(v * v for v in d)) or 1
    d = [v / n for v in d]
    u = (d[1], -d[0], 0) if abs(d[2]) < 0.95 else (1, 0, 0)
    n = math.sqrt(sum(v * v for v in u))
    u = [v / n for v in u]
    v = (d[1] * u[2] - d[2] * u[1], d[2] * u[0] - d[0] * u[2], d[0] * u[1] - d[1] * u[0])
    piece(p, [tuple(q[i] + sx * w * u[i] + sz * e * v[i] for i in range(3)) for sx in (-1, 1) for q, w, e in ((a, wa, da), (c, wc, dc)) for sz in (-1, 1)], color, glow)


def chain(p, pts, color, glow=False, flat=None):
    """Tubo por pontos (x, y, z, meia largura[, meia profundidade])."""
    for q, r in zip(pts, pts[1:]):
        dq, dr = (flat, flat) if flat else (q[4] if len(q) > 4 else q[3], r[4] if len(r) > 4 else r[3])
        prism(p, q[:3], r[:3], q[3], r[3], color, dq, dr, glow)


def spike(p, a, tip, w, color, bend=(0, 0, 0), d=None):
    """Mecha ou chama: do pé a até a ponta, com uma leve curva."""
    d = w if d is None else d
    m = [a[i] + (tip[i] - a[i]) * 0.5 + bend[i] for i in range(3)]
    prism(p, a, m, w, w * 0.6, color, d, d * 0.6)
    prism(p, m, tip, w * 0.6, 0.04, color, d * 0.6, 0.04)


def loft(p, rows, color, front=None):
    """Corpo por cortes (y, centro x, meia largura, meia profundidade); front prende a face da frente nesse z."""
    for (y0, x0, w0, d0), (y1, x1, w1, d1) in zip(rows, rows[1:]):
        f0, f1 = (front, front) if front is not None else (-d0, -d1)
        piece(p, [(x + sx * w, y, z) for sx in (-1, 1) for x, w, y, zs in ((x0, w0, y0, (f0, d0)), (x1, w1, y1, (f1, d1))) for z in zs], color)


def cut(p, pts, z, color, res=0.15, depth=0.1, glow=False, turn=None):
    """Recorte plano: o polígono (x, y) em linhas de pixels, na frente do plano z. turn: função para inclinar a peça."""
    lo, hi = min(q[1] for q in pts), max(q[1] for q in pts)
    for i in range(max(1, round((hi - lo) / res))):
        y0 = lo + i * res
        y, xs = y0 + res / 2, []
        for (xa, ya), (xb, yb) in zip(pts, pts[1:] + pts[:1]):
            if (ya > y) != (yb > y):
                xs.append(xa + (y - ya) * (xb - xa) / (yb - ya))
        xs.sort()
        for x0, x1 in zip(xs[::2], xs[1::2]):
            x0, x1 = round(x0 / res) * res, round(x1 / res) * res
            if x1 - x0 < res / 2:
                x1 = x0 + res
            q = [(x, yy, zz) for x in (x0, x1) for yy in (y0, y0 + res) for zz in (z - depth, z)]
            piece(p, [turn(c) for c in q] if turn else q, color, glow)


def both(pts):
    return pts, [(-x, y) for x, y in pts]


# ---------- partes ----------
def head(p, y, black=False):
    """Cabeça com o queixo em y. black: a forma pequena, de rosto negro e olhos brancos."""
    skin, shade = (INK, INK) if black else (SKIN, SKIN_SH)
    f = -3.2
    loft(p, [(y, 0, 0.35, -2.0), (y + 0.7, 0, 1.1, -0.6), (y + 1.7, 0, 2.05, 0.8), (y + 2.9, 0, 2.8, 2.0), (y + 4.4, 0, 3.15, 2.8), (y + 7.4, 0, 3.2, 3.1), (y + 9, 0, 2.6, 2.6)], skin, f)
    if not black:                                                                                         # a franja faz sombra na testa
        cut(p, [(-3.0, y + 3.9), (-1.9, y + 3.3), (-0.7, y + 3.55), (0, y + 2.9), (0.7, y + 3.55), (1.9, y + 3.3), (3.0, y + 3.9), (3.15, y + 7), (-3.15, y + 7)], f, shade)
        cut(p, [(-0.12, y + 2.35), (0.3, y + 2.25), (0.1, y + 2.75)], f, SKIN_LO)
        cut(p, [(-0.35, y + 2.2), (-0.1, y + 2.35), (-0.3, y + 2.5)], f, SKIN_LO)
    for s in (1, -1):
        def m(pts):
            return [(x * s, y + h) for x, h in pts]
        if black:
            cut(p, m([(0.6, 3.5), (1.4, 3.15), (2.5, 3.5), (2.75, 4.6), (1.7, 4.2)]), f - 0.05, TOOTH, glow=True)
        else:
            # olho em amêndoa inclinada, íris vermelha, a marca que sobe e a lágrima que desce
            cut(p, m([(0.45, 3.55), (0.95, 3.35), (1.9, 3.4), (2.75, 3.75), (3.1, 4.6), (2.3, 4.45), (1.5, 4.15), (0.9, 3.8)]), f - 0.05, INK_LO)
            cut(p, m([(1.3, 3.55), (1.85, 3.55), (2.0, 3.95), (1.6, 4.05), (1.25, 3.85)]), f - 0.12, RED, glow=True)
            cut(p, m([(1.5, 3.68), (1.72, 3.68), (1.72, 3.86), (1.5, 3.86)]), f - 0.19, INK_LO)
            cut(p, m([(1.55, 4.1), (2.1, 4.3), (1.75, 4.85), (1.95, 5.3), (1.5, 5.9), (1.6, 5.1), (1.35, 4.7)]), f - 0.05, INK_LO)
            cut(p, m([(1.95, 3.5), (2.6, 3.6), (2.3, 3.05), (2.45, 2.6), (2.2, 2.2), (2.2, 1.75), (1.95, 2.2), (2.1, 2.6), (1.85, 3.05)]), f - 0.05, INK_LO)
        prism(p, (3.0 * s, y + 3.5, -0.4), (4.5 * s, y + 4.5, 0.2), 0.75, 0.1, skin if black else SKIN_LO, 0.35, 0.1)          # orelha
        prism(p, (3.05 * s, y + 3.5, -0.75), (4.1 * s, y + 4.2, -0.2), 0.42, 0.06, skin, 0.1, 0.05)
    # sorriso: um risco fino que sobe nos cantos, com duas fileiras de dentes em ponta
    n = 24
    xs = [-2.3 + 4.6 * i / n for i in range(n + 1)]
    up, low = [(x, y + 1.62 + 0.15 * x * x) for x in xs], [(x, y + 1.02 + 0.265 * x * x) for x in xs]
    cut(p, [(-2.6, y + 2.75)] + [(x, h + 0.13) for x, h in up] + [(2.6, y + 2.75)] + [(x, h - 0.13) for x, h in reversed(low)], f - 0.05, INK_LO, 0.12)
    cut(p, up[2:-2] + low[2:-2][::-1], f - 0.12, TOOTH, 0.1)
    for i in range(9):
        x = -1.72 + i * 0.43
        a, c = y + 1.62 + 0.15 * x * x, y + 1.02 + 0.265 * x * x
        for t in (1, -1):
            prism(p, (x, a if i % 2 else c, f - 0.24), (x + 0.215 * t, c if i % 2 else a, f - 0.24), 0.045, 0.045, SKIN_LO, 0.03, 0.03)
    # cabelo: a massa, a franja em cunhas e as pontas; atrás de cada mecha, uma cinza que faz o contorno
    loft(p, [(y + 5.4, 0, 3.55, 3.5), (y + 7.0, 0, 3.75, 3.7), (y + 8.8, 0, 3.3, 3.3), (y + 9.8, 0, 2.2, 2.2)], HAIR, -3.5)
    loft(p, [(y + 1.6, 0, 2.6, 3.3), (y + 5.6, 0, 3.4, 3.9)], HAIR_LO, 0.9)
    for x0, x1, tx, ty in ((-3.7, -2.0, -2.75, 4.3), (-2.6, -0.7, -1.45, 4.55), (-1.25, 1.15, 0.05, 2.75), (0.6, 2.3, 1.35, 4.4), (1.9, 3.7, 2.8, 4.2)):
        cut(p, [(x0, y + 6.2), (tx - 0.1, y + ty - 0.35), (x1, y + 6.2)], -3.52, HAIR_LO, depth=0.12)
        cut(p, [(x0, y + 7), (tx, y + ty), (x1, y + 7)], -3.66, HAIR, depth=0.16)
    prism(p, (0.35, y + 6.5, -3.86), (0.12, y + 3.6, -3.86), 0.06, 0.03, HAIR_MID, 0.04, 0.03)
    for bx, by, tx, ty, w in ((0.1, 8.6, 0.25, 15.2, 1.75), (-1.8, 8.3, -3.1, 13.7, 1.6), (1.9, 8.3, 3.4, 13.5, 1.6), (-2.9, 7.2, -5.2, 11.2, 1.35), (2.9, 7.2, 5.3, 10.9, 1.35),
                              (1.1, 8.8, 1.55, 13.9, 0.8), (-1.0, 8.8, -1.3, 13.0, 0.8)):
        prism(p, (bx, y + by, -1.6), (tx, y + ty, -0.4), w * 1.1, 0.03, HAIR, w, 0.03)
        prism(p, (bx * 1.08, y + by, -0.5), (tx * 1.09, y + ty + 0.3, 0.7), w * 1.22, 0.03, HAIR_LO, w, 0.03)
        for o in (0.32, -0.3):                                                                            # fios
            prism(p, (bx + (tx - bx) * 0.45 + o * w, y + by + (ty - by) * 0.45, -2.05 + 0.2 * (w < 1)), (tx, y + ty - 0.5, -0.62), 0.07, 0.02, HAIR_MID, 0.12, 0.03)
    for bx, by, bz, tx, ty, tz in ((0, 8.4, 1.4, 0, 13.6, 3.6), (-2.2, 7.8, 1.6, -4.3, 12.0, 3.4), (2.2, 7.8, 1.6, 4.3, 12.0, 3.4), (-1.6, 6.2, 2.8, -2.6, 8.2, 7.2), (1.6, 6.2, 2.8, 2.6, 8.2, 7.2),
                                    (0, 5, 3.0, 0, 5.2, 7.4), (-1.8, 3.6, 2.9, -2.8, 2.0, 6.0), (1.8, 3.6, 2.9, 2.8, 2.0, 6.0)):
        spike(p, (bx, y + by, bz), (tx, y + ty, tz), 1.6, HAIR_MID)
    for s in (1, -1):                                                                                     # mechas soltas dos lados
        for by, tx, ty, w, c in ((5.0, 5.9, 4.9, 0.8, HAIR), (4.0, 5.6, 3.2, 0.85, HAIR_MID), (3.0, 4.9, 1.7, 0.8, HAIR_LO), (2.2, 3.9, 0.6, 0.7, HAIR_LO)):
            spike(p, (2.8 * s, y + by, 0.9), (tx * s, y + ty, 0.5), w, c, (0, 0.35, 0))
        # chifre de carneiro na têmpora: sai do cabelo, passa por cima, desce por fora e fecha o anel
        cx, cy, ring = 4.55, y + 6.9, []
        for i in range(17):
            a, rad = math.radians(168 - 24 * i), 1.95 - 0.045 * i
            ring.append(((cx + rad * math.cos(a)) * s, cy + rad * 1.22 * math.sin(a), -2.5 - 0.06 * i, 0.98 - 0.052 * i))
        for i, (q, r) in enumerate(zip(ring, ring[1:])):
            prism(p, q[:3], r[:3], q[3] * (1.04 if i % 2 else 1), r[3] * (1.04 if i % 2 else 1), HORN_LO if i % 2 else HORN)
        cut(p, [((cx + 1.1 * math.cos(math.radians(t))) * s, cy + 1.2 * math.sin(math.radians(t))) for t in range(0, 360, 30)], -2.95, INK_LO, 0.25)


def wing_shape():
    """Contorno da asa direita: a frente sobe em curva, a barra volta em mordidas redondas entre pontinhas."""
    top = [(2.5, 29.5), (5.4, 31.6), (8.0, 35.0), (10.2, 39.5), (12.0, 44.5), (13.8, 49.0), (16.4, 52.8), (20.0, 55.4), (25.0, 56.6)]
    cusps = [(25.0, 56.6), (26.2, 51.0), (24.6, 46.2), (21.8, 42.2), (18.4, 38.8), (15.0, 35.6), (11.8, 32.4), (8.6, 29.6), (5.4, 27.6), (2.5, 27.0)]
    more = []
    for i, ((xa, ya), (xb, yb)) in enumerate(zip(cusps, cusps[1:])):                                      # pontinhas desiguais
        t = 0.44 + 0.14 * (i % 2)
        more += [(xa, ya), (xa + (xb - xa) * t, ya + (yb - ya) * t)]
    cusps = more + cusps[-1:]
    pts = list(top)
    for (xa, ya), (xb, yb) in zip(cusps, cusps[1:]):
        dx, dy = xb - xa, yb - ya
        n = math.hypot(dx, dy)
        nx, ny = dy / n, -dx / n                                                                          # para dentro da asa
        for i in range(1, 9):
            t = i / 8
            h = 0.5 * n * math.sin(math.pi * t) ** 0.55 if t < 1 else 0
            pts.append((xa + dx * t + nx * h, ya + dy * t + ny * h))
    return pts


def wings(p):
    shape = wing_shape()
    for s in (1, -1):
        a = math.radians(20)

        def turn(q, s=s, a=a):
            x = q[0] - 2.5
            return (s * (2.5 + x * math.cos(a) - q[2] * 0), q[1], 2.2 + x * math.sin(a) + q[2])
        cut(p, shape, 0, INK_LO, 0.25, 0.4, turn=turn)
        bone = [(2.6, 28.6), (5.6, 31.2), (8.2, 34.6), (10.4, 39.2), (12.2, 44.2), (14.0, 48.6), (16.6, 52.3), (20.1, 54.9), (24.8, 56.3)]
        chain(p, [turn((x, h, -0.1)) + (1.0 - 0.09 * i,) for i, (x, h) in enumerate(bone)], INK_HI)
        for (x0, h0), (x1, h1) in (((10.4, 39.2), (18.2, 38.9)), ((12.2, 44.2), (24.4, 46.3)), ((8.2, 34.6), (11.7, 32.6))):
            chain(p, [turn((x0, h0, -0.35)) + (0.4,), turn(((x0 + x1) / 2, (h0 + h1) / 2 + 0.9, -0.35)) + (0.28,), turn((x1, h1, -0.35)) + (0.1,)], INK_HI)


def tail(p):
    pts = []
    for i in range(23):
        t = i / 22
        pts.append((-23 * t, 19 + 7.2 * math.sin(math.pi * t * 0.86) - 2.4 * t, 2 + 4.5 * math.sin(math.pi * min(1, t * 1.3) / 1.6), 0.62 - 0.25 * t))
    chain(p, pts, INK)
    x, y, z = pts[-1][:3]
    prism(p, (x + 0.4, y + 0.5, z), (x - 3.6, y - 4.6, z), 0.85, 0.05, INK_LO, 0.4, 0.05)                 # ponta de âncora
    for bx, by, tx, ty in ((-0.4, 1.6, -2.9, 0.6), (-1.5, -1.0, 0.2, -4.4)):
        chain(p, [(x, y, z, 0.6), (x + (bx - 0.6 if by > 0 else bx + 1.4), y + by, z, 0.5), (x + tx, y + ty, z, 0.05)], INK_LO, flat=0.35)


def flames(p, spots):
    """A tinta que se solta do contorno: linguinhas curvas e gotas."""
    for i, (x, y, dx, h, w) in enumerate(spots):
        for s in (1, -1):
            spike(p, (x * s, y, 0.4), ((x + dx) * s, y + h, 0.6), w, INK_LO, (0.45 * s, 0, 0), 0.25)
            if i % 2 == 0:
                spike(p, ((x + dx + 0.3) * s, y + h + 0.5, 0.6), ((x + dx + 0.5) * s, y + h + 1.7, 0.6), 0.26, INK_LO, (0.12 * s, 0, 0), 0.15)


def body(p):
    for s in (1, -1):
        TAG[0] = "leg"
        # perna longa: quadril, coxa, joelho, panturrilha, tornozelo; pé com garras
        loft(p, [(1.0, 2.75 * s, 0.85, 0.9), (3.0, 2.75 * s, 0.9, 1.0), (6.5, 2.7 * s, 1.35, 1.45), (9.3, 2.6 * s, 1.2, 1.25), (12.5, 2.4 * s, 1.75, 1.7), (15.8, 2.15 * s, 2.1, 1.95), (17.8, 1.95 * s, 2.05, 1.9)], INK)
        loft(p, [(0, 2.8 * s, 1.15, 1.2), (1.3, 2.75 * s, 0.9, 1.0)], INK_LO, -2.0)
        for d in (-0.75, 0, 0.75):
            prism(p, ((2.8 + d) * s, 0.45, -1.8), ((2.8 + d * 1.25) * s, 0.12, -3.6), 0.33, 0.05, INK_LO)
        prism(p, (3.72 * s, 12.5, -1.0), (4.12 * s, 15.8, -1.0), 0.1, 0.1, RIM, 0.9, 0.9)                 # contorno de luz verde-oliva
        prism(p, (3.6 * s, 3.4, -0.6), (4.0 * s, 6.6, -0.8), 0.07, 0.08, RIM, 0.6, 0.6)
    TAG[0] = None
    loft(p, [(16.6, 0, 3.7, 1.9), (18.6, 0, 3.75, 2.0), (20.4, 0, 3.05, 1.75), (22.4, 0, 2.95, 1.7), (25.0, 0, 3.8, 2.1), (27.6, 0, 4.7, 2.35), (29.6, 0, 5.0, 2.15), (30.6, 0, 3.7, 1.8), (31.6, 0, 1.9, 1.4)], INK)
    for s in (1, -1):
        prism(p, (2.95 * s, 22.4, -1.0), (4.6 * s, 27.4, -1.4), 0.1, 0.1, RIM, 0.8, 0.8)
    # pescoço com a sombra do queixo; gola rasgada em pingos, clavículas e a linha negra
    loft(p, [(29.6, 0, 1.6, 1.3), (32, 0, 1.35, 1.3), (34, 0, 1.4, 1.3)], SKIN_SH, -1.75)
    cut(p, [(-1.3, 32.0), (-1.6, 29.8), (1.6, 29.8), (1.3, 32.0), (0.7, 31.2), (-0.7, 31.2)], -1.75, SKIN)
    half = [(0, 30.9), (1.5, 31.4), (2.5, 31.1), (3.5, 30.6), (3.75, 29.7), (3.35, 29.1), (3.2, 29.6), (2.95, 29.0), (2.75, 28.0), (2.5, 28.7), (2.2, 28.3), (1.95, 27.0), (1.65, 27.9), (1.35, 27.5), (1.1, 26.5), (0.8, 27.3), (0.45, 26.7), (0, 26.9)]
    for pts in both(half):
        cut(p, pts, -2.36, SKIN, 0.2, 0.14)
    for s in (1, -1):
        cut(p, [(0.5 * s, 29.0), (1.6 * s, 29.6), (2.6 * s, 29.7), (2.2 * s, 29.1), (1.2 * s, 28.5)], -2.5, SKIN_SH, 0.15, 0.05)   # clavícula
        cut(p, [(1.75 * s, 31.4), (2.15 * s, 31.2), (2.55 * s, 28.6), (2.3 * s, 28.4)], -2.5, INK, 0.15, 0.05)
        prism(p, (2.3 * s, 31.9, -0.6), (4.1 * s, 30.95, -0.6), 0.13, 0.1, SKIN, 0.5, 0.4)
    cut(p, [(-0.34, 26.2), (0.34, 26.2), (0.28, 33.4), (-0.28, 33.4)], -2.52, INK_LO, 0.2, 0.08)
    TAG[0] = "arm"
    # braços soltos ao lado do corpo; o direito (x > 0) é mais grosso, rachado e com a mão vermelha
    for s in (1, -1):
        g = 1.22 if s > 0 else 1.0
        arm = [(30.0, 4.9, 1.0), (29.0, 5.5, 1.55), (26.6, 5.95, 1.6), (24.0, 6.3, 1.35), (22.4, 6.6, 1.12), (20.4, 6.95, 1.38), (18.0, 7.2, 1.15), (15.6, 7.3, 0.78)]
        loft(p, [(y, x * s, w * g, w * g * 0.95) for y, x, w in reversed(arm)], INK)
        if s < 0:
            for (y0, x0, w0), (y1, x1, w1) in zip(arm[2:], arm[3:]):
                prism(p, ((x0 + w0) * s, y0, -0.7), ((x1 + w1) * s, y1, -0.7), 0.08, 0.08, RIM, 0.5, 0.5)
        hand, tipc = (RED_LO, RED) if s > 0 else (INK_LO, INK_LO)
        loft(p, [(12.8, 7.35 * s, 1.0 * g, 0.55), (14.4, 7.35 * s, 1.1 * g, 0.65), (15.8, 7.3 * s, 0.78 * g, 0.7)], hand)
        for d, l in ((-0.75, 3.1), (-0.25, 3.7), (0.27, 3.6), (0.78, 2.9)):
            chain(p, [((7.35 + d * g) * s, 13.0, 0, 0.3), ((7.45 + d * g * 1.25) * s, 13.0 - l * 0.5, -0.5, 0.26), ((7.3 + d * g * 1.2) * s, 13.0 - l, -0.9, 0.04)], hand)
        chain(p, [((7.35 - 1.0 * g) * s, 14.4, -0.3, 0.32), ((7.35 - 1.75 * g) * s, 13.0, -0.8, 0.27), ((7.35 - 1.5 * g) * s, 11.2, -1.1, 0.04)], hand)
        if s > 0:
            # um raio grosso desce o braço de lado a lado, com galhos que afinam para fora
            main = [(29.6, 5.6), (28.2, 6.1), (27.0, 5.5), (25.6, 6.5), (24.2, 5.7), (22.7, 7.1), (21.2, 6.3), (19.8, 7.5), (18.4, 6.7), (17.0, 7.6), (15.6, 7.1), (14.2, 7.5)]
            chain(p, [(x, y, -2.0 + (0 if y > 22 else 0.25 + (22 - y) * 0.11), 0.36 if i % 2 else 0.27) for i, (y, x) in enumerate(main)], RED, True, 0.12)
            for y, x, ty, tx in ((28.2, 6.1, 29.3, 7.2), (27.0, 5.5, 27.6, 4.3), (25.6, 6.5, 26.9, 7.8), (24.2, 5.7, 24.9, 4.8), (22.7, 7.1, 24.2, 8.0), (21.2, 6.3, 22.3, 5.3), (19.8, 7.5, 21.2, 8.6), (18.4, 6.7, 19.3, 5.7), (17.0, 7.6, 18.2, 8.5)):
                z = -2.0 + (0 if y > 22 else 0.25 + (22 - y) * 0.11)
                chain(p, [(x, y, z, 0.24), ((x + tx) / 2, (y + ty) / 2 - 0.25, z, 0.17), (tx, ty, z + 0.35, 0.03)], RED, True, 0.1)
            for y in (28.0, 25.4, 22.6, 19.8, 17.4):                                                      # e dá a volta pelo lado de fora
                w = {28.0: 7.65, 25.4: 7.95, 22.6: 7.98, 19.8: 8.6, 17.4: 8.55}[y]
                chain(p, [(w, y + 1.0, -1.3, 0.1), (w, y, -0.2, 0.1), (w, y + 0.7, 1.2, 0.03)], RED, True, 0.22)
            for d in (-0.8, -0.2, 0.4, 0.9):
                chain(p, [(7.35 + d * 0.6, 15.4, -0.98, 0.12), (7.35 + d, 13.2, -0.8, 0.14), (7.45 + d * 1.3, 11.4, -0.85, 0.03)], RED, True, 0.08)
    for s in (1, -1):                                                                                     # cotovelos e joelhos cheios, para dobrar sem abrir
        prism(p, (6.6 * s, 23.4, 0), (6.6 * s, 21.4, 0), 1.0, 1.0, INK)
        prism(p, (7.3 * s, 16.3, 0), (7.3 * s, 14.9, 0), 0.75, 0.75, INK)
    flames(p, [(7.3, 26.6, 0.8, 2.6, 0.4), (7.9, 20.4, 0.7, 2.2, 0.34)])
    TAG[0] = "leg"
    for s in (1, -1):
        prism(p, (2.6 * s, 10.4, 0), (2.6 * s, 8.2, 0), 1.15, 1.1, INK)
    flames(p, [(4.0, 14.0, 0.8, 2.2, 0.36), (3.7, 6.0, 0.7, 2.2, 0.34), (3.3, 2.2, 0.8, 2.0, 0.32)])
    TAG[0] = None
    flames(p, [(3.7, 17.2, 0.9, 3.0, 0.42), (3.6, 31.0, 0.5, 2.4, 0.36)])


# meia largura e comprimento da lâmina; no jogo entram os modelos das espadas do jogador
SWORDS = {"slayer": (2.3, 30), "dweller": (1.0, 24), "destroyer": (1.7, 27), "slasher": (0.5, 28)}


def sword(p, kind, at):
    """Espada de pé, com a ponta para baixo e a guarda em at."""
    (w, l), (x, y, z) = SWORDS[kind], at
    prism(p, (x, y, z), (x, y - l * 0.86, z), w, w, STEEL, 0.3, 0.25)
    prism(p, (x, y - l * 0.86, z), (x + (0 if kind == "dweller" else w * 0.8), y - l, z), w, 0.08, STEEL, 0.25, 0.05)
    prism(p, (x + w, y, z), (x + w, y - l * 0.86, z), 0.22, 0.22, STEEL_HI, 0.2, 0.15)
    prism(p, (x - w * 0.1, y - 1.5, z), (x - w * 0.1, y - l * 0.8, z), 0.13, 0.13, RED, 0.36, 0.31, True)
    prism(p, (x - w - 1.0, y + 0.4, z), (x + w + 1.0, y + 0.4, z), 0.45, 0.45, INK_HI, 0.6, 0.6)
    prism(p, (x, y + 0.6, z), (x, y + 5.4, z), 0.42, 0.42, INK_LO)


def held(kind):
    """A espada na mão direita, com a lâmina apontada para a frente."""
    p = []
    sword(p, kind, (0, -1.4, 0))
    ox, oy, oz = JOINTS["weapon"][0]
    return [dict(e, __pts=[(ox + z, oy + x, oz + y - 0.6) for x, y, z in e["__pts"]]) for e in p]


def orbit(angle, radius=17, height=33):
    """As quatro espadas em volta dele, de pé."""
    p = []
    for i, kind in enumerate(SWORDS):
        a = angle + i * math.pi / 2
        q = []
        sword(q, kind, (0, 0, 0))
        c, n = math.cos(a), math.sin(a)
        p += [dict(e, __pts=[(radius * c - z * c - x * n, height + y, radius * n - z * n + x * c) for x, y, z in e["__pts"]]) for e in q]
    return p


_BODY = {}


def split():
    """As peças de cada junta."""
    if not _BODY:
        for name in JOINTS:
            _BODY[name] = []
        for tag, make in ((None, body), ("head", lambda p: head(p, 33.0)), ("wing", wings), ("tail", tail)):
            p, TAG[0] = [], tag
            make(p)
            for e in p:
                _BODY[joint_of(e)].append(e)
        TAG[0] = None
    return _BODY


def posed(pose=None, at=(0, 0, 0), yaw=0, weapon=None, size=1.0):
    """Aplica a pose: {junta: (rx, ry, rz)} em graus e "root": deslocamento em pixels. Cada junta herda o giro da de cima."""
    pose, out, face = pose or {}, [], k.ry(yaw)
    root = pose.get("root", (0, 0, 0))
    mats = {n: k.mat_mul(k.mat_mul(k.rz(v[2]), k.ry(v[1])), k.rx(v[0])) for n, v in ((n, pose.get(n, (0, 0, 0))) for n in JOINTS)}
    for name, pieces in split().items():
        if name == "weapon" and weapon:
            pieces = held(weapon)
        steps, n = [], name
        while n:
            if any(pose.get(n, (0, 0, 0))):
                steps.append((mats[n], JOINTS[n][0]))
            n = JOINTS[n][1]

        def fn(q):
            for m, o in steps:
                w = k.apply(m, [q[i] - o[i] for i in range(3)])
                q = [w[i] + o[i] for i in range(3)]
            q = k.apply(face, [(q[i] + root[i]) * size for i in range(3)])
            return tuple(q[i] + at[i] for i in range(3))
        out += [dict(e, __pts=[fn(q) for q in e["__pts"]]) for e in pieces]
    return out


def build(phase=1):
    return posed() + (orbit(math.pi / 4, 20) if phase == 2 else [])


# ---------- animações ----------
def pose(base=None, wings=None, **kw):
    """Pose a partir de outra. wings = (levantar, para trás, dobrar a ponta), igual dos dois lados."""
    q = dict(base or {})
    if wings:
        up, back, fold = wings
        q.update(wing_r=(0, -back, up), wing_l=(0, back, -up), tip_r=(0, 0, -fold), tip_l=(0, 0, fold))
    q.update(kw)
    return q


# de pé, meio curvado, braços soltos e asas recolhidas
IDLE = pose(wings=(-14, 44, 34), root=(0, -0.7, 0), torso=(-9, 0, 0), head=(7, 0, 0), arm_r=(9, 0, 9), fore_r=(16, 0, 0), arm_l=(4, 0, -9), fore_l=(16, 0, 0),
            leg_r=(9, 0, 5), shin_r=(-14, 0, 0), leg_l=(3, 0, -5), shin_l=(-12, 0, 0), tail=(0, 10, -6))
LAUGH = pose(IDLE, wings=(6, 20, 8), torso=(12, 0, 0), head=(24, 0, 0), arm_r=(-14, 0, 34), fore_r=(40, 0, 0), arm_l=(-14, 0, -34), fore_l=(40, 0, 0))
LAUGH2 = pose(LAUGH, torso=(4, 0, 0), head=(14, 0, 0))
WRAP = pose(root=(0, 9, 0), wings=(-34, -80, 70), torso=(-24, 0, 0), head=(-26, 0, 0), arm_r=(48, 0, -18), fore_r=(80, 0, 0), arm_l=(48, 0, 18), fore_l=(80, 0, 0),
            leg_r=(50, 0, 0), shin_r=(-80, 0, 0), leg_l=(58, 0, 0), shin_l=(-90, 0, 0), tail=(0, 0, -30))
BURST = pose(wings=(14, 4, -8), root=(0, 6, 0), torso=(16, 0, 0), head=(20, 0, 0), arm_r=(-20, 0, 62), fore_r=(24, 0, 0), arm_l=(-20, 0, -62), fore_l=(24, 0, 0),
             leg_r=(-10, 0, 8), shin_r=(-24, 0, 0), leg_l=(14, 0, -8), shin_l=(-34, 0, 0), tail=(0, 0, 14))
# garras: a mão vermelha rasga de fora para dentro, e a outra volta no contrário
CLAW_A = pose(IDLE, torso=(-6, -42, 0), head=(4, 34, 0), arm_r=(62, -30, 62), fore_r=(46, 0, 0), arm_l=(20, 0, -20), root=(0, -2, 0))
CLAW_B = pose(IDLE, torso=(-20, 46, 0), head=(10, -36, 0), arm_r=(72, 40, -10), fore_r=(12, 0, 0), arm_l=(44, 30, -66), fore_l=(48, 0, 0), root=(0, -2.5, -3))
CLAW_C = pose(IDLE, torso=(-22, -44, 0), head=(10, 34, 0), arm_l=(72, -40, 10), fore_l=(10, 0, 0), arm_r=(-10, 0, 26), root=(0, -2.5, -5))
# Matadora: salta com a espada atrás da cabeça e bate no chão
CROUCH = pose(IDLE, wings=(20, 30, 10), root=(0, -6, 0), torso=(-26, 0, 0), head=(20, 0, 0), leg_r=(62, 0, 6), shin_r=(-92, 0, 0), leg_l=(48, 0, -6), shin_l=(-86, 0, 0), arm_r=(30, 0, 14), arm_l=(20, 0, -20))
LEAP = pose(wings=(26, 12, -10), torso=(20, 0, 0), head=(-14, 0, 0), arm_r=(168, 0, -10), fore_r=(38, 0, 0), arm_l=(160, 0, 12), fore_l=(44, 0, 0), weapon=(-20, 0, 0),
            leg_r=(26, 0, 4), shin_r=(-60, 0, 0), leg_l=(6, 0, -4), shin_l=(-50, 0, 0), tail=(0, 0, 20))
SLAM = pose(wings=(-22, 18, 0), root=(0, -8, -2), torso=(-52, 0, 0), head=(34, 0, 0), arm_r=(82, 0, -16), fore_r=(8, 0, 0), arm_l=(76, 0, 18), fore_l=(14, 0, 0), weapon=(-34, 0, 0),
            leg_r=(82, 0, 8), shin_r=(-98, 0, 0), leg_l=(20, 0, -8), shin_l=(-88, 0, 0), tail=(0, 0, 26))
# Habitadora: lâmina atravessada na frente, à espera
GUARD = pose(IDLE, torso=(-4, 20, 0), head=(2, -20, 0), arm_r=(66, 24, 0), fore_r=(44, 0, 0), hand_r=(0, 60, 0), weapon=(-20, 0, 0), arm_l=(58, -16, -6), fore_l=(66, 0, 0), root=(0, -2.4, 0),
             leg_r=(26, 0, 8), shin_r=(-34, 0, 0), leg_l=(-8, 0, -8), shin_l=(-20, 0, 0))
GUARD_HIT = pose(GUARD, root=(0, -3, 2), torso=(8, 20, 0), head=(12, -20, 0))
RETURN_A = pose(IDLE, torso=(4, -50, 0), head=(2, 40, 0), arm_r=(120, -40, 40), fore_r=(40, 0, 0), weapon=(-10, 0, 0), arm_l=(30, 0, -30), root=(0, -2, 1))
RETURN_B = pose(IDLE, torso=(-26, 34, 0), head=(16, -26, 0), arm_r=(58, 24, -6), fore_r=(4, 0, 0), weapon=(-58, 0, 0), arm_l=(-24, 0, -34), root=(0, -4, -4), leg_r=(44, 0, 4), shin_r=(-44, 0, 0), leg_l=(-22, 0, -4))
TIRED = pose(IDLE, wings=(-34, 40, 40), root=(0, -4, 0), torso=(-34, 0, 0), head=(-8, 0, 0), arm_r=(34, 0, 4), fore_r=(6, 0, 0), arm_l=(34, 0, -4), fore_l=(6, 0, 0), weapon=(-40, 0, 0), leg_r=(34, 0, 6), shin_r=(-56, 0, 0), leg_l=(20, 0, -6), shin_l=(-46, 0, 0))
TIRED2 = pose(TIRED, torso=(-29, 0, 0), root=(0, -3.4, 0))
# Destruidora: leque largo na altura da cintura
FAN_A = pose(IDLE, torso=(-4, -62, 0), head=(4, 52, 0), arm_r=(70, -34, 40), fore_r=(10, 0, 0), weapon=(-70, 0, 0), arm_l=(50, -20, 0), fore_l=(40, 0, 0), root=(0, -3, 1), leg_r=(-10, 0, 10), leg_l=(26, 0, -10), shin_l=(-32, 0, 0))
FAN_B = pose(IDLE, wings=(4, 20, 0), torso=(-14, 64, 0), head=(8, -52, 0), arm_r=(74, 44, -8), fore_r=(6, 0, 0), weapon=(-76, 0, 0), arm_l=(-20, 0, -40), root=(0, -4, -3), leg_r=(30, 0, 10), shin_r=(-36, 0, 0), leg_l=(-14, 0, -10))
# Katana: agacha, some para a frente e termina de costas para o golpe
DRAW_A = pose(IDLE, wings=(-26, 60, 50), root=(0, -5.5, 2), torso=(-34, 38, 0), head=(26, -34, 0), arm_r=(38, 60, -30), fore_r=(50, 0, 0), weapon=(0, 0, 0), arm_l=(34, 0, 10), fore_l=(60, 0, 0), leg_r=(66, 0, 4), shin_r=(-70, 0, 0), leg_l=(-14, 0, -8), shin_l=(-40, 0, 0))
DRAW_B = pose(IDLE, wings=(-20, 64, 30), root=(0, -5, -3), torso=(-40, -46, 0), head=(34, 40, 0), arm_r=(84, -50, 40), fore_r=(0, 0, 0), weapon=(-80, 0, 0), arm_l=(-40, 0, -20), leg_r=(70, 0, 4), shin_r=(-60, 0, 0), leg_l=(-34, 0, -6), shin_l=(-20, 0, 0))
# no ar, na 2a parte: abre os braços e manda as espadas uma a uma
HOVER = pose(wings=(16, 14, 0), torso=(-6, 0, 0), head=(-10, 0, 0), arm_r=(-6, 0, 40), fore_r=(30, 0, 0), arm_l=(-6, 0, -40), fore_l=(30, 0, 0), leg_r=(16, 0, 3), shin_r=(-36, 0, 0), leg_l=(4, 0, -3), shin_l=(-24, 0, 0), tail=(0, 0, 12))
HOVER2 = pose(HOVER, wings=(-20, 14, 14))
POINT = pose(HOVER, arm_r=(82, 10, 6), fore_r=(4, 0, 0), torso=(-14, 24, 0), head=(-8, -20, 0))
POINT2 = pose(POINT, wings=(-20, 14, 14), arm_r=(120, 0, 20))
# fim: de joelhos, estende a mão; o contrato é um aperto de mão
KNEEL = pose(IDLE, wings=(-40, 36, 44), root=(0, -8.6, 0), torso=(-20, 0, 0), head=(-14, 0, 0), leg_r=(84, 0, 6), shin_r=(-84, 0, 0), leg_l=(6, 0, -4), shin_l=(-96, 0, 0), arm_r=(20, 0, 8), fore_r=(20, 0, 0), arm_l=(30, 0, -4), fore_l=(10, 0, 0))
OFFER = pose(KNEEL, torso=(-10, 0, 0), head=(6, 0, 0), arm_r=(74, 0, -4), fore_r=(12, 0, 0), hand_r=(10, 0, 0))
SHAKE = pose(OFFER, arm_r=(66, 0, -4), fore_r=(4, 0, 0))

# golpe: poses-chave (tick, pose), espada na mão e o deslocamento (tick, para a frente, para cima) em blocos
ANIMS = {
    "IDLE": [(0, IDLE), (24, pose(IDLE, torso=(-6, 0, 0), root=(0, -0.2, 0), tail=(0, 16, 4))), (48, IDLE)],
    "INTRO": [(0, WRAP), (30, WRAP), (38, BURST), (56, BURST), (66, LAUGH), (70, LAUGH2), (74, LAUGH), (78, LAUGH2), (82, LAUGH), (96, IDLE)],
    "CLAW": [(0, IDLE), (8, CLAW_A), (11, CLAW_A), (14, CLAW_B), (19, CLAW_B), (22, CLAW_C), (28, CLAW_C), (36, IDLE)],
    "SLAYER": [(0, IDLE), (8, CROUCH), (12, CROUCH), (18, LEAP), (25, LEAP), (28, SLAM), (56, SLAM), (66, IDLE)],
    "DWELLER": [(0, IDLE), (8, GUARD), (62, GUARD), (70, TIRED), (80, TIRED2), (90, TIRED), (100, TIRED2), (110, IDLE)],
    "RETURN": [(0, GUARD), (2, GUARD_HIT), (6, GUARD), (14, RETURN_A), (20, RETURN_A), (23, RETURN_B), (38, RETURN_B), (48, IDLE)],
    "DESTROYER": [(0, IDLE), (10, FAN_A), (16, FAN_A), (20, FAN_B), (34, FAN_B), (44, IDLE)],
    "SLASHER": [(0, IDLE), (8, DRAW_A), (19, DRAW_A), (22, DRAW_B), (40, DRAW_B), (50, IDLE)],
    "CHANGE": [(0, IDLE), (8, WRAP), (26, WRAP), (32, BURST), (52, BURST), (60, IDLE)],
    "RAIN": [(0, CROUCH), (8, HOVER), (14, POINT), (24, POINT2), (32, POINT), (42, POINT2), (50, POINT), (60, POINT2), (68, POINT), (80, HOVER2), (88, CROUCH), (98, IDLE)],
    "KNEEL": [(0, IDLE), (12, KNEEL), (36, KNEEL), (48, OFFER)],
    "SEAL": [(0, OFFER), (6, SHAKE), (10, OFFER), (14, SHAKE), (18, OFFER), (40, OFFER)],
}


def at_tick(name, t):
    """A pose no tick t, com a mesma suavização do jogo."""
    keys = ANIMS[name]
    i = max(j for j in range(len(keys)) if keys[j][0] <= t) if t > 0 else 0
    (ta, a), (tb, c) = keys[i], keys[min(i + 1, len(keys) - 1)]
    f = min(1, max(0, (t - ta) / (tb - ta))) if tb > ta else 0
    f = f * f * (3 - 2 * f)
    z = (0, 0, 0)
    return {n: tuple(u + (v - u) * f for u, v in zip(a.get(n, z), c.get(n, z))) for n in set(a) | set(c)}


def small():
    """Forma pequena: a mesma cabeça, de rosto negro e olhos brancos, num corpo miúdo com asinhas e cauda."""
    p = []
    head(p, 5.2, True)
    loft(p, [(2.2, 0, 1.15, 0.8), (4.4, 0, 1.45, 0.9), (6.2, 0, 0.8, 0.7)], INK)
    shape = [((x - 2.5) * 0.24 + 1.0, (y - 28) * 0.2 + 3.6) for x, y in wing_shape()]
    for s in (1, -1):
        loft(p, [(0, 0.75 * s, 0.5, 0.6), (2.6, 0.65 * s, 0.6, 0.6)], INK)
        chain(p, [(1.2 * s, 5.0, 0, 0.42), (2.3 * s, 3.6, 0, 0.36), (2.7 * s, 2.2, -0.3, 0.3)], INK)
        for d in (-0.3, 0, 0.3):
            prism(p, ((2.7 + d) * s, 2.3, -0.3), ((2.85 + d * 1.6) * s, 1.3, -0.5), 0.13, 0.03, INK_LO)
        cut(p, [(x * s, y) for x, y in shape], 1.6, INK_LO, 0.25, 0.2)
    pts = [(-7.5 * t, 2.8 + 2.0 * math.sin(t * 2.6) + 3.2 * t * t, 1 + 1.5 * t, 0.26) for t in (i / 12 for i in range(13))]
    chain(p, pts, INK)
    x, y, z = pts[-1][:3]
    prism(p, (x, y, z), (x - 0.5, y + 2.6, z), 0.9, 0.05, INK_LO, 0.2, 0.05)
    return p


def keys_sheet(path):
    """Um quadro por pose-chave, para conferir os movimentos."""
    arms = {"SLAYER": "slayer", "DWELLER": "dweller", "RETURN": "dweller", "DESTROYER": "destroyer", "SLASHER": "slasher"}
    shown = [(n, t, q) for n, keys in ANIMS.items() for i, (t, q) in enumerate(keys) if i == 0 or q is not IDLE and all(q is not o for _, o in keys[:i])]
    S, cols = 300, 9
    sheet = Image.new("RGB", (S * cols, S * math.ceil(len(shown) / cols)))
    for q, (name, t, ps) in enumerate(shown):
        sheet.paste(k.render(posed(ps, weapon=arms.get(name)), 218, 8, 0, 4.0, (S, S), "%s t=%d" % (name, t), (0, 26, 0)), (q % cols * S, q // cols * S))
    sheet.save(path)


def export(path):
    """O modelo e as animações para o mod: {juntas, peças por junta (8 cantos, cor, brilho), forma pequena, poses-chave}."""
    def pieces(els):
        return [[round(v, 2) for q in e["__pts"] for v in q] + ["%02x%02x%02x" % tuple(e["__color"]), int(bool(e.get("__emit")))] for e in els]
    data = {"joints": [[n, list(o), up or ""] for n, (o, up) in JOINTS.items()],
            "pieces": {n: pieces(e) for n, e in split().items() if e}, "small": pieces(small()),
            "anims": {n: [[t, {j: list(v) for j, v in q.items() if any(v)}] for t, q in keys] for n, keys in ANIMS.items()}}
    with open(path, "w") as f:
        json.dump(data, f, separators=(",", ":"))


if __name__ == "__main__":
    W, H = 640, 760
    if sys.argv[1] == "--export":
        export(sys.argv[2])
        sys.exit()
    k.BACK = (104, 88, 74)                                                                                # fundo claro: o corpo é negro
    if sys.argv[1] == "--keys":
        keys_sheet(sys.argv[2])
        sys.exit()
    one, two, tiny = build(1), build(2), small()
    print(len(one), "peças;", len(tiny), "na forma pequena")
    views = [(one, "de frente", 180, 2, 15, (0, 33, 0)), (one, "rosto", 180, 2, 41, (0, 38.5, 0)), (one, "3/4", 212, 5, 12.4, (0, 28, 0)),
             (one, "de lado", 262, 4, 12.4, (0, 28, 4)), (one + vk.steve(-26), "corpo inteiro, Steve ao lado", 186, 4, 11, (-4, 28, 0)),
             (two, "2a parte: o mesmo, com as quatro espadas", 192, 6, 11, (0, 28, 0)), (tiny, "forma pequena, depois do contrato", 194, 5, 30, (0, 9.5, 0)),
             (one, "de costas", 20, 5, 11, (0, 28, 0))]
    sheet = Image.new("RGB", (W * 4, H * 2))
    for i, (parts, title, yaw, pitch, px, at) in enumerate(views):
        sheet.paste(k.render(parts, yaw, pitch, 0, px, (W, H), title, at), (i % 4 * W, i // 4 * H))
    sheet.save(sys.argv[1])
