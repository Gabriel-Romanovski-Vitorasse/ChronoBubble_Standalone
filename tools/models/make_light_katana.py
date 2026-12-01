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
    els.append(element((CX - 1.3, -14.0, CZ - 1.1), (CX + 1.3, -2.0, CZ + 1.1), "grip"))
    for y in (-11.5, -8.5, -5.5):                                     # amarrações douradas entre os gomos
        els.append(element((CX - 1.45, y - 0.3, CZ - 1.25), (CX + 1.45, y + 0.3, CZ + 1.25), "dark"))
    els.append(element((CX - 1.5, -15.4, CZ - 1.3), (CX + 1.5, -13.8, CZ + 1.3), "gold"))   # kashira
    # ---- tsuba em trevo: três discos de sol em volta da lâmina (cada disco = octógono dourado com um sol gravado)
    els.append(element((CX - 1.7, -2.5, CZ - 1.7), (CX + 1.7, -1.1, CZ + 1.7), "dark"))      # miolo
    for i in range(3):
        t = math.radians(90 + 120 * i)                              # um disco para cada lado do fio e um para trás
        dx, dz = CX + math.cos(t) * 2.7, CZ + math.sin(t) * 2.7
        for ang in (0.0, 45.0):                                      # disco
            els.append(element((dx - 2.1, -2.2, dz - 2.1), (dx + 2.1, -1.4, dz + 2.1), "gold",
                               {"origin": [round(dx, 3), -1.8, round(dz, 3)], "axis": "y", "angle": ang}))
        for ang in (22.5, -22.5):                                    # anel gravado
            els.append(element((dx - 1.3, -2.35, dz - 1.3), (dx + 1.3, -1.25, dz + 1.3), "dark",
                               {"origin": [round(dx, 3), -1.8, round(dz, 3)], "axis": "y", "angle": ang}))
        els.append(element((dx - 0.7, -2.45, dz - 0.7), (dx + 0.7, -1.15, dz + 0.7), "gold",   # sol no meio
                           {"origin": [round(dx, 3), -1.8, round(dz, 3)], "axis": "y", "angle": 45.0}))
    # ---- habaki (colar da lâmina)
    els.append(element((CX - 1.5, -1.4, CZ - 0.75), (CX + 1.3, 0.8, CZ + 0.75), "gold"))
    # ---- lâmina curva: segmentos inclinando aos poucos para trás (-X); o fio fica em +X
    n, length, total = 9, 3.3, 11.0                                   # 9 segmentos, curva total de 11°
    x, y, a = CX, 0.4, 0.0
    for i in range(n):
        a = total * (i + 0.5) / n                                    # inclinação deste segmento
        w = 2.9 - 0.9 * i / (n - 1)                                  # afina para a ponta
        last = i == n - 1
        seg = length * (0.7 if last else 1.0)
        rot = {"origin": [round(x, 3), round(y, 3), CZ], "axis": "z", "angle": round(a, 2)}
        els.append(element((x - w * 0.55, y, CZ - 0.45), (x + w * 0.2, y + seg + 0.15, CZ + 0.45), "core", rot))
        els.append(element((x + w * 0.2, y, CZ - 0.28), (x + w * 0.45, y + seg + 0.15, CZ + 0.28), "edge", rot))
        r = math.radians(a)
        x, y = x - seg * math.sin(r), y + seg * math.cos(r)
    # ponta (kissaki): uma cunha estreita, mais inclinada
    # ponta (kissaki): um losango (quadrado girado 45°) meio enterrado no fim da lâmina
    tx, ty = x - 0.25, y - 0.3
    rot = {"origin": [round(tx, 3), round(ty, 3), CZ], "axis": "z", "angle": round(45.0 + total, 2)}
    els.append(element((tx - 0.9, ty - 0.9, CZ - 0.35), (tx + 0.9, ty + 0.9, CZ + 0.35), "edge", rot))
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
    if "__pts" in e:
        return e["__pts"]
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
        col = e.get("__color") or UV[e["__part"]][1]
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


def box(x0, y0, z0, x1, y1, z1, color, rot=None):
    e = {"from": [x0, y0, z0], "to": [x1, y1, z1], "__part": "gold", "__color": color}
    if rot:
        e["rotation"] = rot
    return e


def moved(e, fn):
    """Uma cópia do elemento já com os cantos transformados (vira uma 'caixa' de 8 pontos livres)."""
    return {"__pts": [fn(p) for p in corners(e)], "__part": e["__part"], "__color": e.get("__color")}


def steve_scene(els, sword):
    """Steve padrão (2 blocos = 32 px) segurando a espada: braço direito para a frente, espada inclinada para cima."""
    skin, shirt, pants, hair = (200, 150, 110), (60, 170, 190), (60, 60, 150), (70, 45, 30)
    out = [box(-4, 0, -2, 0, 12, 2, pants), box(0, 0, -2, 4, 12, 2, (50, 50, 130)), box(-4, 12, -2, 4, 24, 2, shirt),
           box(-4, 24, -4, 4, 32, 4, skin), box(-4.1, 30, -4.1, 4.1, 32.2, 4.1, hair),
           box(-8, 12, -2, -4, 24, 2, shirt)]
    shoulder = (6.0, 22.0, 0.0)
    arm = box(4, 12, -2, 8, 24, 2, shirt, {"origin": list(shoulder), "axis": "x", "angle": -70})
    out.append(arm)
    hand = apply(rx(-70), [0, -10.0, 0])
    hand = [shoulder[i] + hand[i] for i in range(3)]
    for e in sword:
        def fn(p, e=e):
            q = [(p[0] - e["__grip"][0]) * e["__s"], (p[1] - e["__grip"][1]) * e["__s"], (p[2] - e["__grip"][2]) * e["__s"]]
            q = apply(rx(50), q)                                     # lâmina para a frente e para cima
            return tuple(hand[i] + q[i] for i in range(3))
        out.append(moved(e, fn))
    return out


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
        # escala: Steve com a katana (tamanho na mão em 3ª pessoa) e Steve com uma espada de ferro do lado
        s = 0.85 * SIZE                                                # escala da pose de 3ª pessoa
        kat = [dict(e, __grip=(8.0, -1.0, 8.0), __s=s) for e in els]
        iron = [dict(box(7.4, -1, 7.5, 8.6, 3, 8.5, (120, 90, 60)), __grip=(8, 0, 8), __s=0.85),
                dict(box(5.5, 3, 7.5, 10.5, 4, 8.5, (90, 90, 90)), __grip=(8, 0, 8), __s=0.85),
                dict(box(7.2, 4, 7.7, 8.8, 15, 8.3, (215, 215, 220)), __grip=(8, 0, 8), __s=0.85)]
        a = render(steve_scene(els, kat), 70, -12, 0, 11, (620, 640), "Steve + Katana de Luz (~1,7 bloco)", (0, 20, 12))
        b = render(steve_scene(els, iron), 70, -12, 0, 11, (620, 640), "Steve + espada de ferro (para comparar)", (0, 20, 12))
        scale = Image.new("RGB", (1240, 640), (24, 22, 30))
        scale.paste(a, (0, 0))
        scale.paste(b, (620, 0))
        scale.save(sys.argv[1].replace(".png", "_steve.png"))
