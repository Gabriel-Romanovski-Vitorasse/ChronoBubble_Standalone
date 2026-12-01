"""Katana de Luz (Espada de Luz do Alt 1): gera o modelo 3D do item, a textura e uma prévia.

Uso (na raiz do repositório):
    python3 tools/models/make_light_katana.py            # escreve modelo + textura
    python3 tools/models/make_light_katana.py prev.png   # também desenha a prévia

O modelo é feito de caixas (elementos de modelo de bloco). O Minecraft 26.3 aceita rotação em qualquer ângulo, então a
lâmina curva é uma sequência de segmentos cada um um pouco mais inclinado. Tudo brilha sozinho (light_emission 15):
a espada é feita de luz.

Desenho original: lâmina longa e fina, curva para trás, com o fio branco e o corpo dourado-claro; habaki dourado;
tsuba em forma de sol (disco octogonal com oito raios); cabo com trama branca e losangos dourados; kashira dourada.
O cabo fica em y = -14..-2 e a lâmina sobe até y ~ 30 (o modelo pode ir de -16 a 32).
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "chrono_bubble")
MODEL = os.path.join(ROOT, "models", "item", "light_blade.json")
TEXTURE = os.path.join(ROOT, "textures", "item", "light_katana.png")

# regiões da textura 16x16 (u0, v0, u1, v1) e a cor média usada na prévia
UV = {
    "core": ((0, 0, 4, 16), (255, 214, 120)),    # corpo da lâmina: dourado claro
    "edge": ((4, 0, 6, 16), (255, 255, 246)),    # fio: quase branco
    "gold": ((6, 0, 10, 16), (240, 190, 70)),    # tsuba, habaki, kashira
    "dark": ((10, 0, 12, 16), (196, 140, 40)),   # detalhes mais escuros
    "grip": ((12, 0, 16, 16), (250, 246, 232)),  # trama do cabo (branca com losangos dourados)
}
CX, CZ = 8.0, 8.0                                 # eixo da espada


def element(frm, to, part, rot=None, emission=15):
    (u0, v0, u1, v1), _ = UV[part]
    faces = {d: {"uv": [u0, v0, u1, v1], "texture": "#tex"} for d in ("north", "south", "east", "west", "up", "down")}
    e = {"from": [round(c, 3) for c in frm], "to": [round(c, 3) for c in to], "light_emission": emission, "faces": faces,
         "__part": part}
    if rot:
        e["rotation"] = rot
    return e


def build():
    els = []
    # ---- cabo (tsuka): trama em 4 gomos + kashira
    els.append(element((CX - 0.9, -14.0, CZ - 0.75), (CX + 0.9, -2.0, CZ + 0.75), "grip"))
    for y in (-11.5, -8.5, -5.5):                                     # amarrações douradas entre os gomos
        els.append(element((CX - 1.0, y - 0.25, CZ - 0.85), (CX + 1.0, y + 0.25, CZ + 0.85), "dark"))
    els.append(element((CX - 1.05, -15.2, CZ - 0.9), (CX + 1.05, -13.8, CZ + 0.9), "gold"))   # kashira
    # ---- tsuba de sol: octógono (dois quadrados, um girado 45°) + oito raios
    for ang in (0.0, 45.0):
        els.append(element((CX - 2.4, -2.2, CZ - 2.4), (CX + 2.4, -1.4, CZ + 2.4), "gold",
                           {"origin": [CX, -1.8, CZ], "axis": "y", "angle": ang}))
    for i in range(8):
        ang = i * 45.0 + 22.5
        els.append(element((CX + 2.0, -2.0, CZ - 0.35), (CX + 3.5, -1.6, CZ + 0.35), "dark",
                           {"origin": [CX, -1.8, CZ], "axis": "y", "angle": ang if ang <= 180 else ang - 360}))
    els.append(element((CX - 1.2, -2.4, CZ - 1.2), (CX + 1.2, -1.2, CZ + 1.2), "dark"))      # miolo do sol
    # ---- habaki (colar da lâmina)
    els.append(element((CX - 1.0, -1.4, CZ - 0.55), (CX + 1.0, 0.6, CZ + 0.55), "gold"))
    # ---- lâmina curva: segmentos inclinando aos poucos para trás (-X); o fio fica em +X
    n, length, total = 9, 3.3, 11.0                                   # 9 segmentos, curva total de 11°
    x, y, a = CX, 0.4, 0.0
    for i in range(n):
        a = total * (i + 0.5) / n                                    # inclinação deste segmento
        w = 1.9 - 0.6 * i / (n - 1)                                  # afina para a ponta
        last = i == n - 1
        seg = length * (0.7 if last else 1.0)
        rot = {"origin": [round(x, 3), round(y, 3), CZ], "axis": "z", "angle": round(a, 2)}
        els.append(element((x - w * 0.55, y, CZ - 0.3), (x + w * 0.2, y + seg + 0.15, CZ + 0.3), "core", rot))
        els.append(element((x + w * 0.2, y, CZ - 0.18), (x + w * 0.45, y + seg + 0.15, CZ + 0.18), "edge", rot))
        r = math.radians(a)
        x, y = x - seg * math.sin(r), y + seg * math.cos(r)
    # ponta (kissaki): uma cunha estreita, mais inclinada
    # ponta (kissaki): um losango (quadrado girado 45°) meio enterrado no fim da lâmina
    tx, ty = x - 0.15, y - 0.2
    rot = {"origin": [round(tx, 3), round(ty, 3), CZ], "axis": "z", "angle": round(45.0 + total, 2)}
    els.append(element((tx - 0.6, ty - 0.6, CZ - 0.25), (tx + 0.6, ty + 0.6, CZ + 0.25), "edge", rot))
    return els


# ---------- transformações de exibição ----------

def mat_mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def rx(d):
    c, s = math.cos(math.radians(d)), math.sin(math.radians(d))
    return [[1, 0, 0], [0, c, -s], [0, s, c]]


def ry(d):
    c, s = math.cos(math.radians(d)), math.sin(math.radians(d))
    return [[c, 0, s], [0, 1, 0], [-s, 0, c]]


def rz(d):
    c, s = math.cos(math.radians(d)), math.sin(math.radians(d))
    return [[c, -s, 0], [s, c, 0], [0, 0, 1]]


def euler_xyz(m):
    """Ângulos (x, y, z) tais que m = Rx * Ry * Rz (o rotationXYZ do JOML)."""
    sy = max(-1.0, min(1.0, m[0][2]))
    y = math.asin(sy)
    if abs(sy) < 0.9999:
        x = math.atan2(-m[1][2], m[2][2])
        z = math.atan2(-m[0][1], m[0][0])
    else:
        x, z = math.atan2(m[2][1], m[1][1]), 0.0
    return [round(math.degrees(v), 2) for v in (x, y, z)]


def apply(m, v):
    return [sum(m[i][k] * v[k] for k in range(3)) for i in range(3)]


# a espada de sprite (handheld) tem a lâmina na diagonal (+1, +1) e o cabo perto do pixel (2, 2): para usar as poses de
# espada do jogo, primeiro deitamos a katana nessa diagonal e pomos o cabo onde ficaria o cabo do sprite.
HANDHELD = {
    "thirdperson_righthand": ([0, -90, 55], [0, 4.0, 0.5], 0.85),
    "thirdperson_lefthand": ([0, 90, -55], [0, 4.0, 0.5], 0.85),
    "firstperson_righthand": ([0, -90, 25], [1.13, 3.2, 1.13], 0.68),
    "firstperson_lefthand": ([0, 90, -25], [1.13, 3.2, 1.13], 0.68),
}
GRIP = [0.0, -9.0 / 16.0, 0.0]          # ponto da mão no nosso modelo, relativo ao centro (8, 8, 8), em blocos
SPRITE_GRIP = [-5.0 / 16.0, -5.0 / 16.0, 0.0]
SIZE = 0.62                              # a katana fica ~1,7 bloco na mão (a espada de ferro tem ~1,1)


def display():
    out = {}
    lay = rz(-45)                                                    # lâmina para a diagonal do sprite
    for k, (rot, tr, sc) in HANDHELD.items():
        r = mat_mul(mat_mul(rx(rot[0]), ry(rot[1])), rz(rot[2]))
        full = mat_mul(r, lay)
        s = sc * SIZE
        # onde o sprite punha o cabo (em blocos) e onde fica o nosso: a translação acerta a diferença
        want = [t / 16.0 + c * sc for t, c in zip(tr, apply(r, SPRITE_GRIP))]
        have = [c * s for c in apply(full, GRIP)]
        out[k] = {"rotation": euler_xyz(full), "translation": [round((w - h) * 16.0, 2) for w, h in zip(want, have)],
                  "scale": [round(s, 3)] * 3}
    out["gui"] = {"rotation": [-20, 25, -45], "translation": [0.5, 0.5, 0], "scale": [0.36, 0.36, 0.36]}
    out["ground"] = {"rotation": [0, 0, -45], "translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]}
    out["fixed"] = {"rotation": [0, 180, -45], "translation": [0, 0, 0], "scale": [0.42, 0.42, 0.42]}
    out["head"] = {"rotation": [0, 0, -45], "translation": [0, 8, 0], "scale": [0.5, 0.5, 0.5]}
    return out


def write_model(els):
    clean = [{k: v for k, v in e.items() if not k.startswith("__")} for e in els]
    model = {"textures": {"tex": "chrono_bubble:item/light_katana", "particle": "chrono_bubble:item/light_katana"},
             "gui_light": "front", "display": display(), "elements": clean}
    with open(MODEL, "w") as f:
        json.dump(model, f, indent=1)
        f.write("\n")


def write_texture():
    img = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(img)
    for y in range(16):                                              # corpo: dourado claro, mais branco no meio
        t = 1.0 - abs(y - 7.5) / 7.5
        d.line([(0, y), (3, y)], fill=(255, 206 + int(20 * t), 108 + int(40 * t), 255))
    d.rectangle([4, 0, 5, 15], fill=(255, 255, 246, 255))            # fio
    d.rectangle([6, 0, 9, 15], fill=(240, 190, 70, 255))             # ouro
    d.point([(7, 3), (8, 9), (6, 13)], fill=(255, 226, 130, 255))
    d.rectangle([10, 0, 11, 15], fill=(196, 140, 40, 255))           # ouro escuro
    d.rectangle([12, 0, 15, 15], fill=(250, 246, 232, 255))          # trama: branca com losangos dourados
    for y in range(0, 16, 4):
        d.polygon([(13.5, y), (15, y + 2), (13.5, y + 4), (12, y + 2)], fill=(232, 182, 64, 255))
    img.save(TEXTURE)


# ---------- prévia ----------

def corners(e):
    (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
    pts = [(x, y, z) for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]
    r = e.get("rotation")
    if r:
        o, ang = r["origin"], r["angle"]
        m = {"x": rx, "y": ry, "z": rz}[r["axis"]](ang)
        pts = [tuple(a + b for a, b in zip(apply(m, [p[i] - o[i] for i in range(3)]), o)) for p in pts]
    return pts


FACES = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]


def render(els, yaw, pitch, roll, px, size, title, center=(8, 8, 8)):
    img = Image.new("RGB", size, (24, 22, 30))
    glow = Image.new("RGB", size, (0, 0, 0))
    view = mat_mul(mat_mul(rx(pitch), ry(yaw)), rz(roll))
    polys = []
    for e in els:
        pts = [apply(view, [p[i] - center[i] for i in range(3)]) for p in corners(e)]
        col = UV[e["__part"]][1]
        for f in FACES:
            q = [pts[i] for i in f]
            # normal para sombrear
            ax = [q[1][i] - q[0][i] for i in range(3)]
            bx = [q[3][i] - q[0][i] for i in range(3)]
            nz = ax[0] * bx[1] - ax[1] * bx[0]
            nl = math.sqrt(sum(c * c for c in (ax[1] * bx[2] - ax[2] * bx[1], ax[2] * bx[0] - ax[0] * bx[2], nz))) or 1
            shade = 0.72 + 0.28 * abs(nz / nl)
            depth = sum(p[2] for p in q) / 4
            polys.append((depth, [(size[0] / 2 + p[0] * px, size[1] / 2 - p[1] * px) for p in q],
                          tuple(int(c * shade) for c in col)))
    polys.sort(key=lambda t: t[0])
    d, g = ImageDraw.Draw(img), ImageDraw.Draw(glow)
    for _, poly, c in polys:
        g.polygon(poly, fill=(255, 210, 110))
        d.polygon(poly, fill=c)
    glow = glow.filter(ImageFilter.GaussianBlur(px * 1.6))
    img = _add(img, Image.eval(glow, lambda v: int(v * 0.45)))
    ImageDraw.Draw(img).text((10, 8), title, fill=(230, 230, 230))
    return img


def _add(a, b):
    from PIL import ImageChops
    return ImageChops.add(a, b)


def trail(size, title):
    """O rastro do golpe: uma fita de luz curva, grossa no meio e fina nas pontas, que se apaga."""
    img = Image.new("RGB", size, (24, 22, 30))
    glow = Image.new("RGB", size, (0, 0, 0))
    d, g = ImageDraw.Draw(img), ImageDraw.Draw(glow)
    w, h = size
    pts = []
    for i in range(61):
        t = i / 60
        a = math.radians(200 - 150 * t)
        r = 0.38 * w * (1 + 0.15 * math.sin(t * math.pi))
        pts.append((w * 0.5 + math.cos(a) * r, h * 0.62 - math.sin(a) * r * 0.55, t))
    for i in range(60):
        (x0, y0, t), (x1, y1, _) = pts[i], pts[i + 1]
        th = 2 + 9 * math.sin(t * math.pi) * (0.4 + 0.6 * t)
        fade = 0.35 + 0.65 * t
        col = (int(255 * fade), int(240 * fade), int(180 * fade))
        g.line([(x0, y0), (x1, y1)], fill=(255, 205, 100), width=int(th * 3))
        d.line([(x0, y0), (x1, y1)], fill=col, width=int(th))
    glow = glow.filter(ImageFilter.GaussianBlur(9))
    img = _add(img, Image.eval(glow, lambda v: int(v * 0.6)))
    ImageDraw.Draw(img).text((10, 8), title, fill=(230, 230, 230))
    return img


if __name__ == "__main__":
    els = build()
    write_model(els)
    write_texture()
    print("elementos:", len(els))
    if len(sys.argv) > 1:
        views = [
            render(els, 0, 0, 0, 13, (520, 640), "de lado"),
            render(els, 35, -15, -35, 13, (520, 640), "3/4"),
            render(els, 60, -30, 0, 34, (520, 640), "tsuba e cabo (perto)"),
            render(els, 25, -20, -45, 7, (300, 300), "icone"),
        ]
        views[2] = render([e for e in els if e["from"][1] < 5], 40, -30, 0, 26, (520, 640), "tsuba e cabo (perto)", (8, -6, 8))
        sheet = Image.new("RGB", (520 * 3 + 300, 640), (24, 22, 30))
        x = 0
        for v in views[:3]:
            sheet.paste(v, (x, 0))
            x += 520
        sheet.paste(views[3], (x, 0))
        sheet.paste(trail((300, 340), "rastro do golpe"), (x, 300))
        sheet.save(sys.argv[1])
