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


# ---------- peças ----------
def piece(p, pts, color, glow=False):
    p.append({"__pts": pts, "__part": "gold", "__color": color, "__emit": 1 if glow else 0})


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
        # perna longa: quadril, coxa, joelho, panturrilha, tornozelo; pé com garras
        loft(p, [(1.0, 2.75 * s, 0.85, 0.9), (3.0, 2.75 * s, 0.9, 1.0), (6.5, 2.7 * s, 1.35, 1.45), (9.3, 2.6 * s, 1.2, 1.25), (12.5, 2.4 * s, 1.75, 1.7), (15.8, 2.15 * s, 2.1, 1.95), (17.8, 1.95 * s, 2.05, 1.9)], INK)
        loft(p, [(0, 2.8 * s, 1.15, 1.2), (1.3, 2.75 * s, 0.9, 1.0)], INK_LO, -2.0)
        for d in (-0.75, 0, 0.75):
            prism(p, ((2.8 + d) * s, 0.45, -1.8), ((2.8 + d * 1.25) * s, 0.12, -3.6), 0.33, 0.05, INK_LO)
        prism(p, (3.72 * s, 12.5, -1.0), (4.12 * s, 15.8, -1.0), 0.1, 0.1, RIM, 0.9, 0.9)                 # contorno de luz verde-oliva
        prism(p, (3.6 * s, 3.4, -0.6), (4.0 * s, 6.6, -0.8), 0.07, 0.08, RIM, 0.6, 0.6)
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
    flames(p, [(3.7, 17.2, 0.9, 3.0, 0.42), (4.0, 14.0, 0.8, 2.2, 0.36), (3.7, 6.0, 0.7, 2.2, 0.34), (3.3, 2.2, 0.8, 2.0, 0.32), (7.3, 26.6, 0.8, 2.6, 0.4), (7.9, 20.4, 0.7, 2.2, 0.34), (3.6, 31.0, 0.5, 2.4, 0.36)])


def sword(p, x, y, z, w, l):
    b = vk.b
    p.append(b(x - w, y, z - 0.35, x + w, y + l, z + 0.35, STEEL))
    p.append(b(x - w - 0.35, y, z - 0.25, x - w, y + l, z + 0.25, STEEL_HI))
    p.append(b(x - w - 0.8, y + l, z - 0.6, x + w + 0.8, y + l + 1, z + 0.6, INK_HI))
    p.append(b(x - 0.4, y + l + 1, z - 0.4, x + 0.4, y + l + 5, z + 0.4, INK_LO))


def build(phase=1):
    p = []
    body(p)
    head(p, 33.0)
    wings(p)
    tail(p)
    if phase == 2:
        for x, z, w, l in ((-21, -7, 1.9, 21), (-13, -13, 0.9, 19), (13, -13, 1.5, 20), (21, -7, 0.55, 22)):
            sword(p, x, 5, z, w, l)
    return p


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


if __name__ == "__main__":
    W, H = 640, 760
    k.BACK = (104, 88, 74)                                                                                # fundo claro: o corpo é negro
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
