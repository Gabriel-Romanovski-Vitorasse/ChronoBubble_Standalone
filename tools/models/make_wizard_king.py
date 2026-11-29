"""Modelo 3D do conjunto do Rei Mago: gera o JSON do modelo e a textura 128x64.

Uso (na raiz do repositório, depois de tools/textures/make_robe.py): python3 tools/models/make_wizard_king.py

Saídas:
- assets/chrono_bubble/armor/wizard_king.json: as caixas de cada peça (o jogo monta o modelo a partir dele);
- assets/chrono_bubble/textures/entity/equipment/wizard_king_3d.png: a textura de todas as peças.

Coordenadas em pixels do modelo do Minecraft: y para baixo, frente em -z. Cada grupo fica preso numa parte do corpo
(head, body, right_arm, left_arm, right_leg, left_leg) e se mexe junto com ela. As caixas "copy" usam as UVs normais
de armadura e copiam a roupa tirada da skin (texturas planas de make_robe.py); as outras são pintadas aqui.
"""
import json
import random
from PIL import Image

A = "src/main/resources/assets/chrono_bubble/"
TEX_W, TEX_H = 128, 64

MAROON, MAROON_D = (94, 40, 40), (75, 26, 26)
FUR, FUR_D = (250, 250, 250), (222, 222, 228)
GOLD, GOLD_D = (219, 185, 102), (184, 148, 80)
CREAM = (222, 216, 202)
NAVY = (27, 32, 82)
BROWN = (68, 55, 24)
GEM = (58, 109, 51)
STAR_DARK, STAR_LIGHT = (29, 35, 84), (150, 170, 225)


def box(frm, size, mat, inflate=0.0, uv=None, mirror=False):
    return {"from": list(frm), "size": list(size), "inflate": inflate, "mat": mat, "uv": uv, "mirror": mirror}


def group(parent, boxes, pivot=(0, 0, 0), rotation=(0, 0, 0), name=None):
    return {"parent": parent, "pivot": list(pivot), "rotation": list(rotation), "boxes": boxes, "name": name}


FUR_C, FUR_CD = (238, 230, 210), (214, 204, 182)


def chain(points, z):
    """Corrente: um elo de 1 pixel (encolhido) em cada ponto."""
    return [box((x - 0.5, y - 0.5, z), (1, 1, 1), "gold", -0.2) for x, y in points]


# Justo no corpo (como a skin): manto e mangas 0.35 acima da pele, vestes 0.25/0.45, botas 0.35.
FRONT = -2.95                                       # frente dos detalhes do peito (o manto fica em -2.35)
PIECES = {
    # estrela na testa: uma cruz em relevo no lugar do pixel azul da skin
    "star": [
        group("head", [box((2, -7, -4.6), (1, 3, 1), "star_v"), box((1, -6, -4.5), (3, 1, 1), "star_h")]),
    ],
    "robe": [
        group("body", [box((-4, 0, -2), (8, 12, 4), "copy", 0.35, uv=(16, 16))]),
        group("right_arm", [box((-3, -2, -2), (4, 12, 4), "copy", 0.35, uv=(40, 16)),
                            box((-3, -2.4, -2), (4, 2, 4), "fur", 0.55),           # pele por cima do ombro
                            box((-3, 8, -2), (4, 2, 4), "fur_c", 0.6),             # punho de pele
                            box((-4.15, -1, -0.5), (1, 9, 1), "gold", -0.3),        # cordão dourado
                            box((-4.15, 8, -0.5), (1, 2, 1), "tassel", 0.0)]),     # borla
        group("left_arm", [box((-1, -2, -2), (4, 12, 4), "copy", 0.35, uv=(40, 16), mirror=True),
                           box((-1, -2.4, -2), (4, 2, 4), "fur", 0.55),
                           box((-1, 8, -2), (4, 2, 4), "fur_c", 0.6)]),
        # gola de pele alta em volta do pescoço
        group("body", [box((-4, -1.5, -3), (8, 3, 1), "fur", 0.15), box((-4, -1.5, 2), (8, 3, 1), "fur", 0.15),
                       box((-5, -1.5, -3), (1, 3, 6), "fur", 0.15), box((4, -1.5, -3), (1, 3, 6), "fur", 0.15)]),
        # broches (vermelho à direita dele, verde à esquerda), a corrente e a cruz
        group("body", [box((-3.6, 1.2, FRONT), (2, 2, 1), "brooch_red", -0.1),
                       box((1.6, 1.2, FRONT), (2, 2, 1), "brooch", -0.1)]
              + chain([(-2.3, 3.4), (-1.8, 4.3), (-1.0, 4.9), (0.0, 5.1), (1.0, 4.9), (1.8, 4.3), (2.3, 3.4)], FRONT + 0.1)
              + [box((-0.5, 5.5, FRONT + 0.05), (1, 2, 1), "gold", -0.2), box((-1, 5.9, FRONT + 0.1), (2, 1, 1), "gold", -0.3)]),
        # faixa de pele creme na abertura do manto
        group("body", [box((1, 3.5, FRONT + 0.2), (1, 9, 1), "fur_c", 0.0)]),
        # capa curta e rente às costas (levanta quando anda; veja WizardKingModel)
        group("body", [box((-4, 0, 0), (8, 18, 1), "cape", -0.1)], pivot=(0, 0, 2.45), rotation=(3, 0, 0), name="cape"),
    ],
    "legs": [
        group("right_leg", [box((-2, 0, -2), (4, 12, 4), "copy_legs", 0.25, uv=(0, 16)),
                            box((-2, 2, -2), (4, 9, 4), "skirt", 0.45),            # o manto até perto dos pés
                            box((-2, 10, -2), (4, 1, 4), "fur_c", 0.6)]),          # barra de pele
        group("left_leg", [box((-2, 0, -2), (4, 12, 4), "copy_legs", 0.25, uv=(0, 16), mirror=True),
                           box((-2, 2, -2), (4, 9, 4), "skirt", 0.45),
                           box((-2, 10, -2), (4, 1, 4), "fur_c", 0.6),
                           box((-1.1, 0, -3.0), (1, 11, 1), "fur_c", 0.0)]),     # faixa creme continua na barra
        group("body", [box((-4, 10, -2), (8, 2, 4), "sash", 0.45)]),                 # faixa azul na cintura
    ],
    "boots": [
        group("right_leg", [box((-2, 9, -2), (4, 3, 4), "boot", 0.35), box((-2, 10.6, -3.1), (4, 1, 1), "toe", 0.2)]),
        group("left_leg", [box((-2, 9, -2), (4, 3, 4), "boot", 0.35), box((-2, 10.6, -3.1), (4, 1, 1), "toe", 0.2)]),
    ],
}


def uv_size(size):
    w, h, d = (int(round(s)) for s in size)
    return 2 * (d + w), d + h


# ---------- encaixe das UVs (as caixas "copy" ficam nas UVs normais; o resto vai para o espaço livre) ----------
used = [[False] * TEX_W for _ in range(TEX_H)]


def mark(x, y, w, h):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            used[yy][xx] = True


mark(0, 16, 56, 16)                                  # pernas, corpo e braços no layout normal de armadura


def free(x, y, w, h):
    if x + w > TEX_W or y + h > TEX_H:
        return False
    return not any(used[yy][xx] for yy in range(y, y + h) for xx in range(x, x + w))


def place(w, h):
    for y in range(TEX_H):
        for x in range(TEX_W):
            if free(x, y, w, h):
                mark(x, y, w, h)
                return x, y
    raise SystemExit("textura cheia")


shared = {}                                          # a mesma caixa nos dois lados usa a mesma UV
for piece, groups in PIECES.items():
    for g in groups:
        for b in sorted(g["boxes"], key=lambda b: -uv_size(b["size"])[0] * uv_size(b["size"])[1]):
            if b["uv"] is None:
                key = (b["mat"], tuple(b["size"]), b["inflate"])
                if key not in shared:
                    shared[key] = place(*uv_size(b["size"]))
                b["uv"] = list(shared[key])

# ---------- pintura ----------
img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
rnd = random.Random(7)
flat_robe = Image.open(A + "textures/entity/equipment/humanoid/wizard_king.png").convert("RGBA")
flat_legs = Image.open(A + "textures/entity/equipment/humanoid_leggings/wizard_king.png").convert("RGBA")
img.alpha_composite(flat_robe.crop((16, 16, 56, 32)), (16, 16))
img.alpha_composite(flat_legs.crop((0, 16, 16, 32)), (0, 16))


def jitter(c, amount):
    k = rnd.uniform(-amount, amount)
    return tuple(max(0, min(255, int(v * (1 + k)))) for v in c) + (255,)


def faces(b):
    """Retângulos (x, y, w, h) das faces na UV: top, bottom, west, front, east, back."""
    u, v = b["uv"]
    w, h, d = (int(round(s)) for s in b["size"])
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "west": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "east": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def fill(rect, fn):
    x, y, w, h = rect
    for yy in range(h):
        for xx in range(w):
            c = fn(xx, yy, w, h)
            if c:
                img.putpixel((x + xx, y + yy), c)


def paint(b):
    m = b["mat"]
    if m.startswith("copy"):
        return
    for name, rect in faces(b).items():
        if m == "fur":
            fill(rect, lambda x, y, w, h: jitter(FUR if rnd.random() > 0.3 else FUR_D, 0.03))
        elif m == "fur_c":
            fill(rect, lambda x, y, w, h: jitter(FUR_C if rnd.random() > 0.3 else FUR_CD, 0.03))
        elif m == "tassel":
            fill(rect, lambda x, y, w, h: jitter(GOLD_D if y % 2 else GOLD, 0.04))
        elif m == "brooch_red":
            fill(rect, lambda x, y, w, h: (168, 20, 20, 255) if name == "front" and (x, y) in ((0, 0), (1, 1)) else jitter(GOLD, 0.03))
        elif m == "gold":
            fill(rect, lambda x, y, w, h: jitter(GOLD if (x + y) % 3 else GOLD_D, 0.02))
        elif m == "cuff":
            fill(rect, lambda x, y, w, h: jitter(NAVY if y == h - 1 and name not in ("top", "bottom") else CREAM, 0.03))
        elif m == "brooch":
            fill(rect, lambda x, y, w, h: GEM + (255,) if name == "front" and (x + y) % 2 == 0 else jitter(GOLD, 0.03))
        elif m == "cape":
            # bordô com barra dourada embaixo e uma borda dourada nas laterais
            def cape(x, y, w, h):
                if name in ("top",):
                    return jitter(MAROON_D, 0.03)
                if y >= h - 2 or (name in ("front", "back") and (x == 0 or x == w - 1)):
                    return jitter(GOLD, 0.03)
                return jitter(MAROON if (y // 3 + x) % 5 else MAROON_D, 0.04)
            fill(rect, cape)
        elif m == "skirt":
            fill(rect, lambda x, y, w, h: jitter(MAROON if (y // 3 + x) % 5 else MAROON_D, 0.04))
        elif m == "sash":
            fill(rect, lambda x, y, w, h: jitter(GOLD if name not in ("top", "bottom") and y == 0 else NAVY, 0.03))
        elif m == "boot":
            rows = [GOLD_D, BROWN, BROWN]
            fill(rect, lambda x, y, w, h: jitter(BROWN if name in ("top", "bottom") else rows[min(y, 2)], 0.03))
        elif m == "toe":
            fill(rect, lambda x, y, w, h: jitter(BROWN, 0.05))
        elif m in ("star_v", "star_h"):
            def star(x, y, w, h):
                center = (name == "front" and ((m == "star_v" and y == 1) or (m == "star_h" and x == 1)))
                return (STAR_LIGHT if center else STAR_DARK) + (255,)
            fill(rect, star)


for groups in PIECES.values():
    for g in groups:
        for b in g["boxes"]:
            paint(b)

img.save(A + "textures/entity/equipment/wizard_king_3d.png")

out = {"texture_size": [TEX_W, TEX_H], "pieces": {}}
for piece, groups in PIECES.items():
    out["pieces"][piece] = [
        {"parent": g["parent"], "name": g["name"], "pivot": g["pivot"], "rotation": g["rotation"],
         "boxes": [{"uv": b["uv"], "from": b["from"], "size": b["size"], "inflate": b["inflate"], "mirror": b["mirror"]}
                   for b in g["boxes"]]}
        for g in groups]
import os
os.makedirs(A + "armor", exist_ok=True)
with open(A + "armor/wizard_king.json", "w") as f:
    json.dump(out, f, indent=1)
