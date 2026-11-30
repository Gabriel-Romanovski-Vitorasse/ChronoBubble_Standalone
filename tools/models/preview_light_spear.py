"""Prévia da Lança de Luz (Flecha de Luz) em 3D, sem abrir o jogo.

Uso: python3 tools/models/preview_light_spear.py saida.png
Medidas iguais às de LightSwordRenderer.SPEAR (em blocos; aponta para +Z). Uma haste fina com pontas nas duas
extremidades e espinhos cruzados (em X e em Y, para aparecer de qualquer ângulo) ao longo dela, como uma estrela
esticada. Desenha uma lança de perto e a rajada: 5 lanças paradas no ar atrás do mago, apontando para a mira.
"""
import math
import sys
from PIL import Image, ImageDraw, ImageFilter

WHITE, GLOW = (255, 252, 236, 255), (255, 226, 140, 80)
SHAFT = (0.045, -0.95, 1.15)                       # meia largura, começo (cauda) e fim (antes da ponta)
TIPS = ((1.15, 1.55), (-0.95, -1.25))              # ponta da frente e ponta de trás: (base, ponta)
# espinhos cruzados: (z, meio comprimento)
SPIKES = [(-0.65, 0.16), (-0.38, 0.30), (-0.08, 0.44), (0.24, 0.32), (0.52, 0.22), (0.80, 0.13)]


def box(x0, y0, z0, x1, y1, z1, c):
    v = [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]
    idx = [(0, 1, 2, 3), (4, 5, 6, 7), (0, 1, 5, 4), (2, 3, 7, 6), (1, 2, 6, 5), (0, 3, 7, 4)]
    return [([v[i] for i in f], c) for f in idx]


def spear_faces(glow=False):
    w, z0, z1 = SHAFT
    if glow:
        out = box(-0.12, -0.12, -1.3, 0.12, 0.12, 1.6, GLOW)
        for z, h in SPIKES:
            out += box(-h - 0.08, -0.08, z - 0.08, h + 0.08, 0.08, z + 0.08, GLOW)
            out += box(-0.08, -h - 0.08, z - 0.08, 0.08, h + 0.08, z + 0.08, GLOW)
        return out
    out = box(-w, -w, z0, w, w, z1, WHITE)
    for base, tip in TIPS:
        b = [(-w, -w, base), (w, -w, base), (w, w, base), (-w, w, base)]
        out += [([b[i], b[(i + 1) % 4], (0, 0, tip)], WHITE) for i in range(4)]
    for z, h in SPIKES:                             # losangos finos: em X e em Y
        out += [([(-h, 0, z), (0, 0.035, z - 0.045), (h, 0, z), (0, -0.035, z + 0.045)], WHITE),
                ([(0, -h, z), (0.035, 0, z - 0.045), (0, h, z), (-0.035, 0, z + 0.045)], WHITE)]
    return out


def rot(p, yaw, pitch):
    x, y, z = p
    cp, sp = math.cos(pitch), math.sin(pitch)
    y, z = y * cp - z * sp, y * sp + z * cp
    cy, sy = math.cos(yaw), math.sin(yaw)
    return x * cy + z * sy, y, -x * sy + z * cy


def draw(img, faces, yaw, pitch, cx, cy, px):
    d = ImageDraw.Draw(img, "RGBA")
    proj = []
    for f, c in faces:
        pts = [rot(p, yaw, pitch) for p in f]
        proj.append((sum(p[2] for p in pts) / len(pts), [(cx + p[0] * px, cy - p[1] * px) for p in pts], c))
    for _, poly, c in sorted(proj, key=lambda t: -t[0]):
        d.polygon(poly, fill=c)


W, H = 1400, 560
img = Image.new("RGBA", (W, H), (60, 36, 30, 255))
glow, solid = Image.new("RGBA", (W, H), (0, 0, 0, 0)), Image.new("RGBA", (W, H), (0, 0, 0, 0))
VIEWS = [(0, math.radians(-90), 230, 290, 165)]                       # uma lança de pé, de perto
for i in range(5):                                                     # a rajada: leque atrás do mago
    x = 650 + i * 150
    y = 300 - abs(i - 2) * -25 - 60
    VIEWS.append((math.radians(20), math.radians(-75), x, y, 95))
for yaw, pitch, x, y, px in VIEWS:
    draw(glow, spear_faces(True), yaw, pitch, x, y, px)
    draw(solid, spear_faces(), yaw, pitch, x, y, px)
d = ImageDraw.Draw(img)
d.rectangle([925, 430, 975, 560], fill=(30, 30, 40, 255))              # o mago (silhueta)
d.ellipse([925, 385, 975, 435], fill=(30, 30, 40, 255))
img = Image.alpha_composite(img, glow.filter(ImageFilter.GaussianBlur(12)))
img = Image.alpha_composite(img, glow.filter(ImageFilter.GaussianBlur(3)))
img = Image.alpha_composite(img, solid.filter(ImageFilter.GaussianBlur(0.6)))
img.save(sys.argv[1])
