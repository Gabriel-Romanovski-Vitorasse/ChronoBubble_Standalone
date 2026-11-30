"""Prévia da Espada de Luz (Espadas do Julgamento) em 3D, sem abrir o jogo.

Uso: python3 tools/models/preview_light_sword.py saida.png
As medidas aqui são as mesmas de LightSwordRenderer.PARTS (em blocos; a lâmina aponta para +Z, a guarda fica em z = 0).
Desenha de lado, de frente na diagonal e a "chuva" (várias espadas grandes caindo), com um brilho em volta.
"""
import math
import sys
from PIL import Image, ImageDraw, ImageFilter

WHITE, GOLD, GLOW = (255, 252, 236, 255), (255, 206, 84, 255), (255, 214, 110, 70)
# (x0, y0, z0, x1, y1, z1, cor) — mesma lista do LightSwordRenderer
PARTS = [
    (-0.04, -0.04, -0.30, 0.04, 0.04, 0.00, GOLD),        # punho
    (-0.07, -0.07, -0.38, 0.07, 0.07, -0.30, GOLD),       # pomo
    (-0.32, -0.05, -0.04, 0.32, 0.05, 0.06, GOLD),        # guarda
    (-0.09, -0.025, 0.06, 0.09, 0.025, 1.50, WHITE),      # lâmina
    (-0.17, -0.03, 0.50, 0.17, 0.03, 0.56, WHITE),        # travessa de luz 1
    (-0.12, -0.03, 1.02, 0.12, 0.03, 1.07, WHITE),        # travessa de luz 2
]
TIP = (0.09, 0.025, 1.50, 1.82)                           # ponta: base (meia largura, meia espessura, z) até a ponta
GLOWS = [(-0.2, -0.08, -0.1, 0.2, 0.08, 1.95, GLOW), (-0.4, -0.1, -0.1, 0.4, 0.1, 0.12, GLOW)]


def box_faces(b):
    x0, y0, z0, x1, y1, z1, c = b
    v = [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]
    idx = [(0, 1, 2, 3), (4, 5, 6, 7), (0, 1, 5, 4), (2, 3, 7, 6), (1, 2, 6, 5), (0, 3, 7, 4)]
    return [([v[i] for i in f], c) for f in idx]


def tip_faces():
    w, t, z0, z1 = TIP
    base = [(-w, -t, z0), (w, -t, z0), (w, t, z0), (-w, t, z0)]
    p = (0, 0, z1)
    return [([base[i], base[(i + 1) % 4], p], WHITE) for i in range(4)]


def all_faces(scale=1.0, glow=False):
    out = []
    if glow:
        for b in GLOWS:
            out += box_faces(b)
    else:
        for b in PARTS:
            out += box_faces(b)
        out += tip_faces()
    return [([(x * scale, y * scale, z * scale) for x, y, z in f], c) for f, c in out]


def rot(p, yaw, pitch):
    x, y, z = p
    cp, sp = math.cos(pitch), math.sin(pitch)        # gira em X (aponta para cima/baixo)
    y, z = y * cp - z * sp, y * sp + z * cp
    cy, sy = math.cos(yaw), math.sin(yaw)            # gira em Y
    x, z = x * cy + z * sy, -x * sy + z * cy
    return x, y, z


def draw(img, faces, yaw, pitch, cx, cy, px, view_yaw):
    d = ImageDraw.Draw(img, "RGBA")
    proj = []
    for f, c in faces:
        pts = [rot(rot(p, yaw, pitch), view_yaw, 0) for p in f]
        depth = sum(p[2] for p in pts) / len(pts)
        proj.append((depth, [(cx + p[0] * px, cy - p[1] * px) for p in pts], c))
    for _, poly, c in sorted(proj, key=lambda t: -t[0]):
        d.polygon(poly, fill=c)


W, H = 1500, 560
img = Image.new("RGBA", (W, H), (40, 30, 34, 255))
glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
solid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
# (escala, guinada, inclinação, x, y, tamanho do pixel, giro da vista)
VIEWS = [(1.0, 0, math.radians(-90), 240, 470, 230, 0),                    # de frente, apontando para cima
         (1.0, math.radians(50), math.radians(-30), 560, 420, 170, math.radians(-30))]   # na diagonal, subindo
for i, x in enumerate((860, 1010, 1160, 1330)):                            # chuva: grandes, ponta para baixo
    VIEWS.append((2.5 if i % 2 == 0 else 2.0, 0, math.radians(90), x, 40 + (i % 2) * 50, 95, math.radians(15)))
for sc, yaw, pitch, x, y, px, vy in VIEWS:
    draw(glow, all_faces(sc, True), yaw, pitch, x, y, px, vy)
    draw(solid, all_faces(sc), yaw, pitch, x, y, px, vy)
img = Image.alpha_composite(img, glow.filter(ImageFilter.GaussianBlur(14)))
img = Image.alpha_composite(img, glow.filter(ImageFilter.GaussianBlur(4)))
img = Image.alpha_composite(img, solid.filter(ImageFilter.GaussianBlur(1)))
img.save(sys.argv[1])
