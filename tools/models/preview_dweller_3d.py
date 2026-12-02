"""Prévia 3D da Espada Habitadora de Demônios: a lâmina com a espessura que o jogo dá ao desenho (cada pixel vira
um cubinho) e a guarda de chifres, o cabo e o pomo como peças 3D de verdade, com volume.

Uso (na raiz): python3 tools/models/preview_dweller_3d.py previa.png
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "textures"))
import make_light_katana as k  # noqa: E402
import make_antimagic_swords as sw  # noqa: E402

from PIL import Image, ImageDraw, ImageFont  # noqa: E402

U = 23.4            # pixels do desenho por unidade do modelo (16 unidades = 1 bloco)
CELL = 0.5          # tamanho do "pixel" da lâmina no modelo


def b(x0, y0, z0, x1, y1, z1, color, rot=None):
    e = k.box(x0, y0, z0, x1, y1, z1, color, rot)
    e["__emit"] = 0
    return e


def blade():
    """A lâmina do desenho, em cubinhos (linhas de mesma cor juntas numa caixa só)."""
    im = sw.dweller()
    base = 1080
    crop = im.crop((sw.CX - 70, 50, sw.CX + 70, base))
    gw, gh = round(crop.width / (U * CELL)), round(crop.height / (U * CELL))
    small = crop.resize((gw, gh), Image.LANCZOS)
    out = []
    for gy in range(gh):
        y1 = (gh - gy) * CELL
        y0 = y1 - CELL
        run, start = None, 0
        for gx in range(gw + 1):
            c = None
            if gx < gw:
                r, g, bb, a = small.getpixel((gx, gy))
                if a > 120:
                    c = (r // 12 * 12, g // 12 * 12, bb // 12 * 12)
            if c != run:
                if run is not None:
                    x0 = (start - gw / 2) * CELL
                    x1 = (gx - gw / 2) * CELL
                    t = 0.55 if run[0] < 40 else 0.35          # o miolo negro é mais grosso que o fio
                    out.append(b(x0, y0, -t, x1, y1, t, run))
                run, start = c, gx
    return out


def tube(pts, w, col, light=None):
    """Um "tubo" quadrado passando pelos pontos (segmentos girados em z)."""
    out = []
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        ln = math.hypot(x1 - x0, y1 - y0)
        ang = math.degrees(math.atan2(y1 - y0, x1 - x0))
        rot = {"origin": [x0, y0, 0], "axis": "z", "angle": ang}
        out.append(b(x0 - w * 0.15, y0 - w / 2, -w / 2, x0 + ln + w * 0.15, y0 + w / 2, w / 2, col, rot))
        if light:
            out.append(b(x0, y0 - w * 0.15, w / 2 - 0.05, x0 + ln, y0 + w * 0.15, w / 2 + 0.12, light, rot))
    return out


def guard():
    out = []
    ctrl = [(30, 28), (80, 22), (118, 40), (132, 82), (120, 122), (96, 136), (84, 118)]
    for s in (-1, 1):
        pts = []
        for i in range(len(ctrl) - 1):
            (x0, y0), (x1, y1) = ctrl[i], ctrl[i + 1]
            for t in range(3):
                f = t / 3
                pts.append((s * (x0 + (x1 - x0) * f) / U, -(y0 + (y1 - y0) * f) / U))
        pts.append((s * ctrl[-1][0] / U, -ctrl[-1][1] / U))
        out += tube(pts, 1.4, sw.BRONZE, sw.BRONZE_L)
        ex, ey = pts[-1]
        out.append(b(ex - 0.85, ey - 0.85, -0.85, ex + 0.85, ey + 0.85, 0.85, sw.BRONZE_D))
    # miolo da guarda com uma gema escura dos dois lados
    out.append(b(-2.3, -2.6, -1.25, 2.3, 0.2, 1.25, sw.BRONZE))
    out.append(b(-1.8, -2.2, -1.4, 1.8, -0.2, 1.4, sw.BRONZE_L))
    out.append(b(-0.8, -1.8, -1.6, 0.8, -0.6, 1.6, (40, 26, 16)))
    # cabo octogonal com anéis
    for rot in (None, {"origin": [0, 0, 0], "axis": "y", "angle": 45}):
        out.append(b(-1.05, -14.6, -1.05, 1.05, -2.6, 1.05, sw.BRONZE_D, rot))
    y = -3.4
    while y > -14.2:
        for rot in (None, {"origin": [0, 0, 0], "axis": "y", "angle": 45}):
            out.append(b(-1.2, y - 0.4, -1.2, 1.2, y, 1.2, sw.BRONZE, rot))
        y -= 1.45
    # pomo
    for rot in (None, {"origin": [0, 0, 0], "axis": "y", "angle": 45}):
        out.append(b(-1.6, -17.2, -1.6, 1.6, -14.6, 1.6, sw.BRONZE, rot))
    out.append(b(-0.9, -17.6, -0.9, 0.9, -16.8, 0.9, sw.BRONZE_L))
    return out


if __name__ == "__main__":
    parts = blade() + guard()
    f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 18)
    views = [("De frente", 180, -4, (0, 13, 0), 7.6), ("3/4", 215, -14, (0, 13, 0), 7.6), ("De lado", 268, -6, (0, 13, 0), 7.6),
             ("Guarda de perto", 210, -18, (0, -5, 0), 22)]
    Wd, Hd = 380, 620
    sheet = Image.new("RGB", (Wd * 4, Hd), (24, 22, 30))
    for i, (title, yaw, pitch, center, px) in enumerate(views):
        img = k.render(parts, yaw, pitch, 0, px, (Wd, Hd), "", center)
        ImageDraw.Draw(img).text((12, 10), title, font=f, fill=(235, 235, 235))
        sheet.paste(img, (i * Wd, 0))
    sheet.save(sys.argv[1])
