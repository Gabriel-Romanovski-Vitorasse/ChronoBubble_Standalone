"""Modelo 3D do jogo para a Espada Habitadora de Demônios.

Uso (na raiz): python3 tools/models/make_dweller_model.py [--preview ARQUIVO]

A espada é montada em pé (ponta para +Y), como a Katana de Luz, e as poses de espada do jogo a deitam na diagonal:
  * a lâmina vem do desenho (tools/textures/make_antimagic_swords.py): cada linha de pixels vira uma caixa fina
    cujas faces da frente e de trás mostram aquela linha da textura (a espessura fica igual à das espadas do jogo);
  * a guarda de chifres, o miolo com a gema, o cabo com anéis e o pomo são caixas 3D de verdade, com volume.
Saídas: models/item/demon_dweller_sword.json e textures/item/demon_dweller_sword_model.png (lâmina + cores da guarda).
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "textures"))
import make_light_katana as k  # noqa: E402
import make_antimagic_swords as sw  # noqa: E402
from make_antimagic_models import mirror_left  # noqa: E402

from PIL import Image  # noqa: E402

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "chrono_bubble")
MODEL = os.path.join(ROOT, "models", "item", "demon_dweller_sword.json")
TEX_NAME = "chrono_bubble:item/demon_dweller_sword_model"
TEXTURE = os.path.join(ROOT, "textures", "item", "demon_dweller_sword_model.png")

T = 256                         # textura 256x256 (a lâmina tem 24 pixels de largura)
M = 46.0 / 1390.0               # unidades do modelo por pixel do desenho em pé (a espada inteira tem ~46 unidades)
BASE_Y = -1.8                   # y do modelo no pé da lâmina (o pomo fica perto de -14 e a ponta perto de 32)
BLADE_TOP, BLADE_BASE = 50, 1080
COLS = 28                       # largura da lâmina em pixels da textura
CW = 164.0 / COLS               # pixels do desenho por pixel da textura
ROWS = round((BLADE_BASE - BLADE_TOP) / CW)
THICK = 0.5                     # meia espessura da lâmina (unidades)
# cores da guarda: quadradinhos 4x4 na coluna da direita da textura
SWATCH = {"bronze": (sw.BRONZE, 0), "bronze_l": (sw.BRONZE_L, 1), "bronze_d": (sw.BRONZE_D, 2), "gem": ((40, 26, 16), 3)}


def texture():
    tall = sw.dweller(blade_only=True)
    crop = tall.crop((sw.CX - 82, BLADE_TOP, sw.CX + 82, BLADE_TOP + round(ROWS * CW)))
    blade = crop.resize((COLS, ROWS), Image.LANCZOS)
    a = blade.split()[3].point(lambda v: 255 if v > 110 else 0)
    blade.putalpha(a)
    img = Image.new("RGBA", (T, T), (0, 0, 0, 0))
    img.alpha_composite(blade, (0, 0))
    for name, (col, i) in SWATCH.items():
        for y in range(4):
            for x in range(4):
                img.putpixel((T - 4 + x, i * 4 + y), col + (255,))
    return img, blade


def uv(px0, py0, px1, py1):
    return [round(px0 * 16 / T, 4), round(py0 * 16 / T, 4), round(px1 * 16 / T, 4), round(py1 * 16 / T, 4)]


def swatch_uv(name):
    i = SWATCH[name][1]
    return uv(T - 3.5, i * 4 + 0.5, T - 0.5, i * 4 + 3.5)


def elem(frm, to, faces, rot=None, color=None):
    e = {"from": [round(c, 4) for c in frm], "to": [round(c, 4) for c in to], "faces": faces, "__part": "gold",
         "__color": color, "__emit": 0}
    if rot:
        e["rotation"] = rot
    return e


def solid(frm, to, name, rot=None):
    u = swatch_uv(name)
    faces = {d: {"uv": u, "texture": "#tex"} for d in ("north", "south", "east", "west", "up", "down")}
    return elem(frm, to, faces, rot, SWATCH[name][0])


def blade_elements(blade):
    """Uma caixa por linha de pixels da lâmina (só a parte não transparente)."""
    out = []
    c = CW * M                                         # tamanho de um pixel da textura no modelo
    for gy in range(ROWS):
        xs = [x for x in range(COLS) if blade.getpixel((x, gy))[3] > 0]
        if not xs:
            continue
        a, b = min(xs), max(xs) + 1
        y1 = BASE_Y + (ROWS - gy) * c
        y0 = y1 - c
        x0, x1 = 8 - COLS / 2 * c + a * c, 8 - COLS / 2 * c + b * c
        row = uv(a, gy, b, gy + 1)
        faces = {
            "south": {"uv": row, "texture": "#tex"},
            "north": {"uv": [row[2], row[1], row[0], row[3]], "texture": "#tex"},   # espelhada: os dois lados batem
            "east": {"uv": uv(b - 1, gy, b, gy + 1), "texture": "#tex"},
            "west": {"uv": uv(a, gy, a + 1, gy + 1), "texture": "#tex"},
            "up": {"uv": row, "texture": "#tex"},
            "down": {"uv": row, "texture": "#tex"},
        }
        # cor média da linha (só para a prévia)
        px = [blade.getpixel((x, gy)) for x in range(a, b)]
        col = tuple(sum(p[i] for p in px) // len(px) for i in range(3))
        out.append(elem((x0, y0, 8 - THICK), (x1, y1, 8 + THICK), faces, None, col))
    # nervura central em relevo: uma caixa um pouco mais grossa a cada 4 linhas, afinando junto com a lâmina
    for g0 in range(0, ROWS, 4):
        rows = [gy for gy in range(g0, min(ROWS, g0 + 4))]
        widths = []
        for gy in rows:
            xs = [x for x in range(COLS) if blade.getpixel((x, gy))[3] > 0]
            widths.append(len(xs))
        if min(widths) < 6:
            continue
        half_w = 3 if min(widths) >= 14 else 2
        a, b = COLS // 2 - half_w, COLS // 2 + half_w
        y1 = BASE_Y + (ROWS - rows[0]) * c
        y0 = BASE_Y + (ROWS - rows[-1] - 1) * c
        x0, x1 = 8 - COLS / 2 * c + a * c, 8 - COLS / 2 * c + b * c
        reg = uv(a, rows[0], b, rows[-1] + 1)
        side = uv(a, rows[0], a + 1, rows[-1] + 1)
        faces = {"south": {"uv": reg, "texture": "#tex"}, "north": {"uv": [reg[2], reg[1], reg[0], reg[3]], "texture": "#tex"},
                 "east": {"uv": side, "texture": "#tex"}, "west": {"uv": side, "texture": "#tex"},
                 "up": {"uv": side, "texture": "#tex"}, "down": {"uv": side, "texture": "#tex"}}
        out.append(elem((x0, y0, 8 - THICK - 0.18), (x1, y1, 8 + THICK + 0.18), faces, None, sw.BLACK_3))
    return out


def guard_elements():
    out = []
    w = 34 * M                                         # grossura dos chifres
    ctrl = [(30, 28), (80, 22), (118, 40), (132, 82), (120, 122), (96, 136), (84, 118)]
    # quatro pontas em volta da mão (leste, oeste, sul, norte): saem do miolo, descem e enrolam para dentro
    curve = []
    for i in range(len(ctrl) - 1):
        (h0, v0), (h1, v1) = ctrl[i], ctrl[i + 1]
        for t in range(2):
            f = t / 2
            curve.append(((h0 + (h1 - h0) * f) * M, BASE_Y - (v0 + (v1 - v0) * f) * M))
    curve.append((ctrl[-1][0] * M, BASE_Y - ctrl[-1][1] * M))
    for axis, sgn in (("x", 1), ("x", -1), ("z", 1), ("z", -1)):
        for (h0, y0), (h1, y1) in zip(curve, curve[1:]):
            a0, a1 = 8 + sgn * h0, 8 + sgn * h1                     # coordenada no eixo da ponta (x ou z)
            ln = math.hypot(a1 - a0, y1 - y0)
            if axis == "x":                                           # gira em z; a caixa cresce em +x
                ang = math.degrees(math.atan2(y1 - y0, a1 - a0))
            else:                                                     # gira em x; a caixa cresce em +z
                ang = math.degrees(math.atan2(-(y1 - y0), a1 - a0))
            d = 1
            if ang > 90:
                ang, d = ang - 180, -1
            elif ang < -90:
                ang, d = ang + 180, -1
            lo, hi = sorted((a0 - d * w * 0.15, a0 + d * (ln + w * 0.15)))
            la, lb = sorted((a0, a0 + d * ln))
            if axis == "x":
                rot = {"origin": [round(a0, 4), round(y0, 4), 8], "axis": "z", "angle": round(ang, 2)}
                out.append(solid((lo, y0 - w / 2, 8 - w / 2), (hi, y0 + w / 2, 8 + w / 2), "bronze", rot))
                out.append(solid((la, y0 - w * 0.15, 8 + w / 2 - 0.02), (lb, y0 + w * 0.15, 8 + w / 2 + 0.08), "bronze_l", rot))
            else:
                rot = {"origin": [8, round(y0, 4), round(a0, 4)], "axis": "x", "angle": round(ang, 2)}
                out.append(solid((8 - w / 2, y0 - w / 2, lo), (8 + w / 2, y0 + w / 2, hi), "bronze", rot))
                out.append(solid((8 + w / 2 - 0.02, y0 - w * 0.15, la), (8 + w / 2 + 0.08, y0 + w * 0.15, lb), "bronze_l", rot))
        eh, ey = curve[-1]
        ex, ez = (8 + sgn * eh, 8) if axis == "x" else (8, 8 + sgn * eh)
        rr = 18 * M * 1.2
        out.append(solid((ex - rr, ey - rr, ez - rr), (ex + rr, ey + rr, ez + rr), "bronze_d"))
    g = 0.774 * 23.4 * M / 0.774                          # mesma escala das medidas da prévia (unidades da prévia -> modelo)
    sc = 23.4 * M

    def box(x0, y0, z0, x1, y1, z1, name, rot=None):
        return solid((8 + x0 * sc, BASE_Y + y0 * sc, 8 + z0 * sc), (8 + x1 * sc, BASE_Y + y1 * sc, 8 + z1 * sc), name, rot)

    out.append(box(-2.3, -2.6, -1.25, 2.3, 0.2, 1.25, "bronze"))                 # miolo da guarda
    out.append(box(-1.8, -2.2, -1.4, 1.8, -0.2, 1.4, "bronze_l"))
    out.append(box(-0.8, -1.8, -1.6, 0.8, -0.6, 1.6, "gem"))                    # gema dos dois lados
    out.append(box(-1.05, -14.6, -1.05, 1.05, -2.6, 1.05, "bronze_d"))          # cabo
    y = -3.4
    while y > -14.2:
        out.append(box(-1.2, y - 0.4, -1.2, 1.2, y, 1.2, "bronze"))            # anéis
        y -= 1.45
    yrot = {"origin": [8, round(BASE_Y - 15.9 * sc, 4), 8], "axis": "y", "angle": 45}
    out.append(box(-1.6, -17.2, -1.6, 1.6, -14.6, 1.6, "bronze"))               # pomo (octogonal)
    out.append(box(-1.6, -17.2, -1.6, 1.6, -14.6, 1.6, "bronze", yrot))
    out.append(box(-0.9, -17.6, -0.9, 0.9, -16.8, 0.9, "bronze_l"))
    del g
    return out


def write(els):
    k.GRIP = [0.0, (BASE_Y - 180 * M - 8.0) / 16.0, 0.0]            # a mão no meio do cabo
    katana_len, ours = 29.545 + 15.4, 1390 * M
    k.SIZE = round(0.62 * katana_len / ours, 4)                      # ~1,7 bloco na mão, como a katana de luz
    clean = [{key: v for key, v in e.items() if not key.startswith("__")} for e in els]
    model = {"textures": {"tex": TEX_NAME, "particle": TEX_NAME}, "gui_light": "front", "display": mirror_left(k.display()), "elements": clean}
    with open(MODEL, "w") as f:
        json.dump(model, f, indent=1)
        f.write("\n")


if __name__ == "__main__":
    img, blade = texture()
    img.save(TEXTURE)
    els = blade_elements(blade) + guard_elements()
    write(els)
    print(len(els), "elementos")
    if "--preview" in sys.argv:
        from PIL import ImageDraw
        views = [("De frente", 180, -4, (8, 8, 8), 9.0), ("3/4", 215, -14, (8, 8, 8), 9.0), ("De lado", 268, -6, (8, 8, 8), 9.0),
                 ("Guarda de perto", 210, -18, (8, BASE_Y - 4, 8), 26)]
        W, H = 380, 560
        sheet = Image.new("RGB", (W * 4, H), (24, 22, 30))
        for i, (title, yaw, pitch, center, px) in enumerate(views):
            sheet.paste(k.render(els, yaw, pitch, 0, px, (W, H), title, center), (i * W, 0))
        sheet.save(sys.argv[sys.argv.index("--preview") + 1])
