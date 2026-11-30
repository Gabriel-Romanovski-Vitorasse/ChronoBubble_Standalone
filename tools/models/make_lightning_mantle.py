"""Manto de Raios (magia do relâmpago): garras e grevas de energia, em 3D. Gera o JSON do modelo e a textura.

Uso (na raiz do repositório): python3 tools/models/make_lightning_mantle.py

Saídas:
- assets/chrono_bubble/armor/lightning_mantle.json (mesmo formato do conjunto do Rei Mago; peça "mantle");
- assets/chrono_bubble/textures/entity/lightning_mantle.png (64x64, translúcida: o jogo desenha brilhando).

Placas angulares de energia ciano nos antebraços e nas canelas, ombreiras, três garras curvas em cada mão, espinho no
cotovelo e no joelho, garras no bico dos pés e dois "chifres" de raio em zigue-zague subindo das costas, com galhos.
Desenho nosso, só inspirado na ideia de "garras, grevas e chifres de raio".
"""
import json
import math
import os
from PIL import Image

A = "src/main/resources/assets/chrono_bubble/"
TEX = 64
PLATE, PLATE_EDGE, SPIKE, CORE = (70, 210, 255, 80), (140, 240, 255, 230), (150, 240, 255, 230), (235, 252, 255, 255)


def box(frm, size, mat, inflate=0.0):
    return {"from": list(frm), "size": list(size), "inflate": inflate, "mat": mat, "uv": None, "mirror": False}


def group(parent, boxes, pivot=(0, 0, 0), rotation=(0, 0, 0), name=None):
    return {"parent": parent, "pivot": list(pivot), "rotation": list(rotation), "boxes": boxes, "name": name}


def arm(parent, x0):
    """Um braço: x0 = canto esquerdo da caixa do braço (-3 no direito, -1 no esquerdo)."""
    out_x = x0 - 1.2 if parent == "right_arm" else x0 + 4.2      # lado de fora do braço
    return [
        group(parent, [box((x0, -2.6, -2), (4, 2, 4), "plate", 0.75),               # ombreira
                       box((x0, 3, -2), (4, 7, 4), "plate", 0.7),                  # manopla do antebraço
                       box((out_x, 2.5, -0.5), (1, 3, 1), "spike", 0.05),           # espinho do cotovelo
                       box((x0, 9.6, -2), (4, 1, 4), "edge", 0.85)]),             # aro do punho
        # três garras curvadas para a frente, saindo da mão
        group(parent, [box((x0 + 0.2 + i * 1.3, 0, -0.5), (1, 5, 1), "spike", -0.1) for i in range(3)],
              pivot=(0, 10.5, -1.6), rotation=(-28, 0, 0)),
    ]


def leg(parent):
    return [
        group(parent, [box((-2, 4, -2), (4, 7, 4), "plate", 0.65),                 # grevas da canela
                       box((-0.5, 3, -3.4), (1, 2, 1), "spike", 0.1),               # espinho do joelho
                       box((-2, 10.6, -2), (4, 1, 4), "edge", 0.75)]),           # aro do tornozelo
        # garras no bico do pé
        group(parent, [box((-1.8 + i * 1.6, 0, 0), (1, 1, 2), "spike", 0.0) for i in range(3)],
              pivot=(0, 11, -3.2), rotation=(12, 0, 0)),
    ]


def segment(a, b, mat="spike", inflate=-0.15):
    """Um pedaço reto de raio de a até b: uma caixa fina girada (o jogo gira em Z, depois Y, depois X)."""
    dx, dy, dz = b[0] - a[0], b[1] - a[1], b[2] - a[2]
    length = math.sqrt(dx * dx + dy * dy + dz * dz)
    ux, uy, uz = dx / length, dy / length, dz / length
    # a caixa aponta para -y (para cima); acha os ângulos que levam (0, -1, 0) até a direção do pedaço
    bx = math.degrees(math.asin(max(-1.0, min(1.0, -uz))))
    az = math.degrees(math.atan2(ux, -uy))
    n = max(1, round(length))
    return group("body", [box((-0.5, -n, -0.5), (1, n, 1), mat, inflate)], pivot=a, rotation=(bx, 0, az))


def bolt_path(points, mat="spike", inflate=-0.15):
    return [segment(points[i], points[i + 1], mat, inflate) for i in range(len(points) - 1)]


def horn(sign):
    """Chifre de raio nas costas: ponta principal em zigue-zague subindo e galhos saindo para fora. sign: -1 = direita."""
    def p(x, y, z):
        return (sign * x, y, z)
    main = [p(3, 1, 2.6), p(5, -6, 3.4), p(4, -12, 3.9), p(6.5, -19, 4.4), p(5.5, -25, 4.9)]
    groups = bolt_path(main, "spike", 0.05)                        # a ponta principal, mais grossa
    groups += bolt_path([main[1], p(8, -9, 3.6), p(9.5, -14, 3.9)])   # galho de fora, embaixo
    groups += bolt_path([main[2], p(2, -16, 4.1), p(2.5, -19, 4.2)])  # galhinho de dentro
    groups += bolt_path([main[3], p(9, -22, 4.6), p(9.5, -26, 4.8)])  # galho de fora, em cima
    return groups


PIECES = {"mantle": arm("right_arm", -3) + arm("left_arm", -1) + leg("right_leg") + leg("left_leg") + horn(-1) + horn(1)}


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
                        edge = xx in (0, w - 1) or yy in (0, h - 1)
                        if b["mat"] == "plate":
                            # placa: miolo translúcido, borda clara e uma linha diagonal de "energia"
                            c = PLATE_EDGE if edge else (CORE if (xx + yy) % 5 == 0 else PLATE)
                        elif b["mat"] == "edge":
                            c = PLATE_EDGE
                        else:
                            c = CORE if not edge else SPIKE
                        img.putpixel((x + xx, y + yy), c)

img.save(A + "textures/entity/lightning_mantle.png")
out = {"texture_size": [TEX, TEX], "pieces": {k: [
    {"parent": g["parent"], "name": g["name"], "pivot": g["pivot"], "rotation": g["rotation"],
     "boxes": [{"uv": b["uv"], "from": b["from"], "size": b["size"], "inflate": b["inflate"], "mirror": b["mirror"]} for b in g["boxes"]]}
    for g in v] for k, v in PIECES.items()}}
os.makedirs(A + "armor", exist_ok=True)
with open(A + "armor/lightning_mantle.json", "w") as f:
    json.dump(out, f, indent=1)
