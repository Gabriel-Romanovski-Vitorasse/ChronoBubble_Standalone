"""Asas e auréola de luz (magia da luz), em 3D. Gera o JSON do modelo e a textura.

Uso (na raiz do repositório): python3 tools/models/make_light_wings.py

Saídas:
- assets/chrono_bubble/armor/light_wings.json (mesmo formato do conjunto do Rei Mago; peça "light"). As peças
  "wing_right", "wing_left" e "halo" são vazias e seguram o resto, para o jogo bater as asas e girar a auréola;
- assets/chrono_bubble/textures/entity/light_wings.png (64x64, opaca: o jogo desenha acesa, sem sombra).

Cada asa tem um "osso" que sobe das costas para fora e uma fileira de penas largas e chatas penduradas nele (as de
dentro curtas e para baixo, as de fora longas e abertas). A auréola é um anel de 16 pedaços sobre a cabeça.
Desenho nosso, só inspirado na ideia de "asas e auréola de luz".

Para mexer: WING_SPAN (abertura), FEATHERS (quantas penas), FEATHER_W (largura) e HALO_RADIUS / HALO_HEIGHT.
"""
import json
import math
import os
from PIL import Image

A = "src/main/resources/assets/chrono_bubble/"
TEX = 64
WING_SPAN = 12.0          # até onde a ponta do osso vai para o lado (pixels do modelo)
FEATHERS = 7
FEATHER_W = 3
HALO_RADIUS, HALO_HEIGHT = 4.5, -11.0
# tudo opaco: o jogo desenha as asas sólidas e acesas (peças translúcidas de um mesmo modelo escondiam as de trás e
# deixavam "buracos" azuis mostrando o céu)
GOLD, GOLD_L, WHITE, WHITE_T = (255, 206, 84, 255), (255, 232, 150, 255), (255, 252, 238, 255), (246, 236, 206, 255)


def box(frm, size, mat, inflate=0.0):
    return {"from": list(frm), "size": list(size), "inflate": inflate, "mat": mat, "uv": None, "mirror": False}


def group(parent, boxes, pivot=(0, 0, 0), rotation=(0, 0, 0), name=None):
    return {"parent": parent, "pivot": list(pivot), "rotation": list(rotation), "boxes": boxes, "name": name}


def segment(a, b, mat, parent, width=1, inflate=0.0, name=None, origin=(0, 0, 0)):
    """Uma peça reta de a até b: uma caixa (largura x comprimento x 1) girada (o jogo gira em Z, depois Y, depois X)."""
    dx, dy, dz = b[0] - a[0], b[1] - a[1], b[2] - a[2]
    length = math.sqrt(dx * dx + dy * dy + dz * dz)
    ux, uy, uz = dx / length, dy / length, dz / length
    bx = math.degrees(math.asin(max(-1.0, min(1.0, -uz))))
    az = math.degrees(math.atan2(ux, -uy))
    n = max(1, round(length))
    local = tuple(a[i] - origin[i] for i in range(3))                  # posição dentro da peça-mãe
    return group(parent, [box((-width / 2, -n, -0.5), (width, n, 1), mat, inflate)], pivot=local, rotation=(bx, 0, az), name=name)


def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def wing(sign):
    """Uma asa (sign = -1: lado direito do jogador). Coordenadas do corpo: topo y = 0, costas em z = +2.
    O osso sobe das costas até acima da cabeça; as penas grandes descem dele em leque (as de fora mais compridas e
    abertas) e uma fileira de penas pequenas cobre a base, como numa asa de verdade."""
    name = "wing_right" if sign < 0 else "wing_left"
    root = (sign * 1.5, 2.5, 2.6)
    # o "ombro" da asa: uma peça vazia presa nas costas; tudo da asa fica preso nela, então girar o ombro bate a asa
    out = [group("body", [], pivot=root, name=name)]
    elbow = (sign * 6.5, -4.0, 4.0)
    tip = (sign * WING_SPAN, -10.0, 5.2)
    out += [segment(root, elbow, "bone", name, 2, 0.0, None, root), segment(elbow, tip, "bone", name, 1, 0.15, None, root)]
    for i in range(FEATHERS):                                             # penas grandes
        t = i / (FEATHERS - 1)
        base = lerp(root, elbow, t * 2) if t < 0.5 else lerp(elbow, tip, (t - 0.5) * 2)
        angle = math.radians(4 + 34 * t)
        length = 8 + 9 * t
        end = (base[0] + sign * math.sin(angle) * length, base[1] + math.cos(angle) * length, base[2] + 0.8)
        out.append(segment(base, end, "feather", name, FEATHER_W, 0.0, None, root))
    for i in range(FEATHERS - 2):                                         # penas pequenas por cima da base
        t = (i + 0.5) / (FEATHERS - 2)
        base = lerp(root, elbow, t * 2) if t < 0.5 else lerp(elbow, tip, (t - 0.5) * 2)
        angle = math.radians(10 + 30 * t)
        end = (base[0] + sign * math.sin(angle) * 5, base[1] + math.cos(angle) * 5, base[2] + 1.6)
        out.append(segment(base, end, "covert", name, 2, 0.0, None, root))
    return out


def halo():
    pts = []
    for i in range(16):
        a = i * math.pi * 2 / 16
        pts.append((math.cos(a) * HALO_RADIUS, HALO_HEIGHT + math.sin(a) * 0.9, math.sin(a) * HALO_RADIUS + 0.8))
    center = (0.0, HALO_HEIGHT, 0.8)                                      # a auréola gira em volta do centro
    return [group("head", [], pivot=center, name="halo")] + [
        segment(pts[i], pts[(i + 1) % 16], "halo", "halo", 1, 0.05, None, center) for i in range(16)]


PIECES = {"light": wing(-1) + wing(1) + halo()}


def uv_size(size):
    w, h, d = (int(round(s)) for s in size)
    return 2 * (d + w), d + h


used = [[False] * TEX for _ in range(TEX)]


def place(w, h):
    for y in range(TEX - h + 1):
        for x in range(TEX - w + 1):
            if not any(used[yy][xx] for yy in range(y, y + h) for xx in range(x, x + w)):
                for yy in range(y, y + h):
                    for xx in range(x, x + w):
                        used[yy][xx] = True
                return x, y
    raise SystemExit("textura cheia")


shared = {}
for groups in PIECES.values():
    for g in groups:
        for b in g["boxes"]:
            key = (b["mat"], tuple(b["size"]))
            if key not in shared:
                shared[key] = place(*uv_size(b["size"]))
            b["uv"] = list(shared[key])

img = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))


def faces(b):
    u, v = b["uv"]
    w, h, d = (int(round(s)) for s in b["size"])
    return [(u + d, v, w, d), (u + d + w, v, w, d), (u, v + d, d, h), (u + d, v + d, w, h), (u + d + w, v + d, d, h),
            (u + 2 * d + w, v + d, w, h)]


for groups in PIECES.values():
    for g in groups:
        for b in g["boxes"]:
            for (x, y, w, h) in faces(b):
                for yy in range(h):
                    for xx in range(w):
                        edge = xx in (0, w - 1)
                        if b["mat"] == "feather":
                            # pena: borda dourada, miolo branco translúcido, uma haste clara no meio
                            c = GOLD if edge else (WHITE if xx == w // 2 or yy == h - 1 else WHITE_T)
                        elif b["mat"] == "covert":
                            c = GOLD_L if edge else WHITE
                        elif b["mat"] == "bone":
                            c = GOLD_L if (yy % 3) else WHITE
                        else:
                            c = GOLD if (yy % 2) else GOLD_L
                        img.putpixel((x + xx, y + yy), c)

img.save(A + "textures/entity/light_wings.png")
out = {"texture_size": [TEX, TEX], "pieces": {k: [
    {"parent": g["parent"], "name": g["name"], "pivot": g["pivot"], "rotation": g["rotation"],
     "boxes": [{"uv": b["uv"], "from": b["from"], "size": b["size"], "inflate": b["inflate"], "mirror": b["mirror"]} for b in g["boxes"]]}
    for g in v] for k, v in PIECES.items()}}
os.makedirs(A + "armor", exist_ok=True)
with open(A + "armor/light_wings.json", "w") as f:
    json.dump(out, f, indent=1)
