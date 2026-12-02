"""Prévia 3D da Espada Destruidora de Demônios: a lâmina com a espessura que o jogo dá ao desenho e a guarda (miolo
redondo com furo, braços em tubo com tampas), o cabo e o pomo como peças 3D.

Uso (na raiz): python3 tools/models/preview_destroyer_3d.py previa.png
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "textures"))
import make_light_katana as k  # noqa: E402
import make_antimagic_swords as sw  # noqa: E402
from preview_dweller_3d import b, U, CELL  # noqa: E402

from PIL import Image, ImageDraw, ImageFont  # noqa: E402

OCT = [None, {"origin": [0, 0, 0], "axis": "y", "angle": 45}]


def blade():
    im = sw.broad_black()
    base = 1080
    crop = im.crop((sw.CX - 200, 40, sw.CX + 200, base))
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
                    c = (r // 10 * 10, g // 10 * 10, bb // 10 * 10)
            if c != run:
                if run is not None:
                    out.append(b((start - gw / 2) * CELL, y0, -0.7, (gx - gw / 2) * CELL, y1, 0.7, run))
                run, start = c, gx
    return out


def guard():
    out = []
    gy = -1.3
    # braços em tubo (octogonais, girando em volta do eixo x) e tampas
    for rot in (None, {"origin": [0, gy, 0], "axis": "x", "angle": 45}):
        out.append(b(-7.5, gy - 0.95, -0.95, 7.5, gy + 0.95, 0.95, sw.BLACK_3, rot))
    for s in (-1, 1):
        for rot in (None, {"origin": [s * 7.5, gy, 0], "axis": "x", "angle": 45}):
            out.append(b(min(s * 6.5, s * 8.6), gy - 1.45, -1.45, max(s * 6.5, s * 8.6), gy + 1.45, 1.45, sw.BLACK_2, rot))
    # miolo redondo (disco octogonal de frente) com o furo escuro dos dois lados
    for rot in (None, {"origin": [0, gy, 0], "axis": "z", "angle": 45}):
        out.append(b(-2.4, gy - 2.4, -1.2, 2.4, gy + 2.4, 1.2, sw.BLACK_3, rot))
    for rot in (None, {"origin": [0, gy, 0], "axis": "z", "angle": 45}):
        out.append(b(-0.9, gy - 0.9, -1.3, 0.9, gy + 0.9, 1.3, (10, 10, 12), rot))
    # cabo octogonal longo e pomo
    for rot in OCT:
        out.append(b(-1.0, -15.5, -1.0, 1.0, -3.6, 1.0, sw.BLACK_2, rot))
    for rot in OCT:
        out.append(b(-1.6, -18, -1.6, 1.6, -15.5, 1.6, sw.BLACK_3, rot))
    return out


if __name__ == "__main__":
    parts = blade() + guard()
    f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 18)
    views = [("De frente", 180, -4, (0, 14, 0), 6.6), ("3/4", 215, -14, (0, 14, 0), 6.6), ("De lado", 268, -6, (0, 14, 0), 6.6),
             ("Guarda de perto", 210, -18, (0, -3, 0), 20)]
    Wd, Hd = 380, 620
    sheet = Image.new("RGB", (Wd * 4, Hd), (150, 152, 160))
    for i, (title, yaw, pitch, center, px) in enumerate(views):
        img = k.render(parts, yaw, pitch, 0, px, (Wd, Hd), "", center)
        ImageDraw.Draw(img).text((12, 10), title, font=f, fill=(235, 235, 235))
        sheet.paste(img, (i * Wd, 0))
    sheet.save(sys.argv[1])
