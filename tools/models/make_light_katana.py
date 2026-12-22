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


def mirror(els):
    """Espelha em X (em volta do eixo da espada): o fio e a curva trocam de lado. Assim, na mão, o fio fica para baixo
    (a pose de espada do jogo deixa o +X do modelo para cima); na bainha o hip_map compensa e o fio fica para cima."""
    out = []
    for e in els:
        e = dict(e)
        x0, x1 = e["from"][0], e["to"][0]
        e["from"] = [round(2 * CX - x1, 3)] + e["from"][1:]
        e["to"] = [round(2 * CX - x0, 3)] + e["to"][1:]
        r = e.get("rotation")
        if r:
            r = dict(r)
            r["origin"] = [round(2 * CX - r["origin"][0], 3)] + r["origin"][1:]
            if r["axis"] in ("y", "z"):
                r["angle"] = -r["angle"]
            e["rotation"] = r
        out.append(e)
    return out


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
    return mirror(els)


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
GRIP = [0.0, (-6.0 - 8.0) / 16.0, 0.0]  # ponto da mão: no cabo (y = -14..-2), um pouco abaixo da tsuba; relativo ao centro (8, 8, 8), em blocos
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


BACK = (24, 22, 30)             # cor de fundo das prévias


def render(els, yaw, pitch, roll, px, size, title, center=(8, 8, 8)):
    """Desenho com z-buffer (numpy): cada face vira dois triângulos; só as peças que brilham ganham o halo."""
    import numpy as np
    W, H = size
    color = np.zeros((H, W, 3), np.float32)
    color[:] = BACK
    zbuf = np.full((H, W), -1e9, np.float32)
    emit = np.zeros((H, W), np.float32)
    view = mat_mul(mat_mul(rx(pitch), ry(yaw)), rz(roll))
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    for e in els:
        pts = [apply(view, [p[i] - center[i] for i in range(3)]) for p in corners(e)]
        col = np.array(e.get("__color") or UV[e["__part"]][1], np.float32)
        glows = 1.0 if e.get("__emit", 1) else 0.0
        for f in FACES:
            q = [pts[i] for i in f]
            ax = [q[1][i] - q[0][i] for i in range(3)]
            bx = [q[3][i] - q[0][i] for i in range(3)]
            n = (ax[1] * bx[2] - ax[2] * bx[1], ax[2] * bx[0] - ax[0] * bx[2], ax[0] * bx[1] - ax[1] * bx[0])
            nl = math.sqrt(sum(c * c for c in n)) or 1
            shade = 0.62 + 0.38 * abs(n[2] / nl) if not glows else 0.85 + 0.15 * abs(n[2] / nl)
            sp = [(W / 2 + p[0] * px, H / 2 - p[1] * px, p[2]) for p in q]
            for tri in ((sp[0], sp[1], sp[2]), (sp[0], sp[2], sp[3])):
                (x0, y0, z0), (x1, y1, z1), (x2, y2, z2) = tri
                den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
                if abs(den) < 1e-9:
                    continue
                bx0, bx1 = int(max(0, min(x0, x1, x2))), int(min(W - 1, max(x0, x1, x2)) + 1)
                by0, by1 = int(max(0, min(y0, y1, y2))), int(min(H - 1, max(y0, y1, y2)) + 1)
                if bx0 >= bx1 or by0 >= by1:
                    continue
                X, Y = xx[by0:by1, bx0:bx1] + 0.5, yy[by0:by1, bx0:bx1] + 0.5
                l0 = ((y1 - y2) * (X - x2) + (x2 - x1) * (Y - y2)) / den
                l1 = ((y2 - y0) * (X - x2) + (x0 - x2) * (Y - y2)) / den
                l2 = 1 - l0 - l1
                inside = (l0 >= -1e-4) & (l1 >= -1e-4) & (l2 >= -1e-4)
                z = l0 * z0 + l1 * z1 + l2 * z2
                zb = zbuf[by0:by1, bx0:bx1]
                win = inside & (z > zb)
                zb[win] = z[win]
                color[by0:by1, bx0:bx1][win] = col * shade
                emit[by0:by1, bx0:bx1][win] = glows
    img = Image.fromarray(np.clip(color, 0, 255).astype(np.uint8))
    glow = Image.fromarray((emit * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(px * 1.4))
    halo = Image.merge("RGB", [glow.point(lambda v: int(v * 0.55)), glow.point(lambda v: int(v * 0.45)),
                               glow.point(lambda v: int(v * 0.22))])
    img = _add(img, halo)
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


# ---------- bainha (saya) ----------
SAYA_DARK, SAYA_GOLD, SAYA_LINE = (34, 30, 44), (230, 180, 64), (255, 222, 140)


def build_saya():
    """A bainha acompanha a curva da lâmina, um pouco mais larga e grossa (esconde a lâmina guardada): laca escura,
    boca, duas braçadeiras e ponteira douradas, e um fio de luz dourado no dorso."""
    out = []
    n, length, total = 9, 3.3, 11.0
    x, y = CX, 0.4
    for i in range(n):
        a = total * (i + 0.5) / n
        w = 2.9 - 0.9 * i / (n - 1) + 1.0
        seg = length * (0.7 if i == n - 1 else 1.0) + (1.4 if i == n - 1 else 0.0)
        rot = {"origin": [round(x, 3), round(y, 3), CZ], "axis": "z", "angle": round(a, 2)}
        out.append(dict(element((x - w * 0.58, y, CZ - 0.85), (x + w * 0.42, y + seg + 0.15, CZ + 0.85), "core", rot, 0),
                        __color=SAYA_DARK, __emit=0))
        out.append(dict(element((x - w * 0.58 - 0.12, y, CZ - 0.2), (x - w * 0.58 + 0.25, y + seg + 0.15, CZ + 0.2), "core", rot),
                        __color=SAYA_LINE, __emit=1))                              # fio de luz no dorso
        if i in (0, 2, 4) or i == n - 1:                                         # boca, braçadeiras, ponteira
            y0, y1 = (y, y + 1.0) if i == 0 else ((y + seg - 1.2, y + seg + 0.2) if i == n - 1 else (y + 1.0, y + 1.7))
            out.append(dict(element((x - w * 0.58 - 0.18, y0, CZ - 1.0), (x + w * 0.42 + 0.18, y1, CZ + 1.0), "gold", rot, 0),
                            __color=SAYA_GOLD, __emit=0))
        r = math.radians(a)
        x, y = x - seg * math.sin(r), y + seg * math.cos(r)
    return mirror(out)


# Onde a bainha fica no corpo (pixels do modelo do jogador, y para baixo, frente = -z): na cintura esquerda, cabo para a
# frente e para cima, ponta para trás e para baixo. O Java (SheathLayer) usa exatamente estas contas.
HIP = (4.9, 9.0, -3.0)
SHEATH_DIR = (0.0, 0.42, 1.0)          # +Y do modelo (a lâmina) aponta para trás e para baixo
SHEATH_SCALE = 0.53                     # pixels do jogador por unidade do modelo (o mesmo tamanho da mão)
BLADE_BASE = 0.4                        # y do modelo na boca da bainha


def norm(v):
    l = math.sqrt(sum(c * c for c in v))
    return [c / l for c in v]


def hip_map(p, slide=0.0):
    """Ponto do modelo (unidades da katana) -> ponto no corpo; slide desloca ao longo da lâmina (negativo = para fora)."""
    d = norm(SHEATH_DIR)
    e = norm([0.0, d[2], -d[1]])                                       # -X do modelo (o fio, depois do espelho) para cima
    nrm = [1.0, 0.0, 0.0]                                              # lado chato da lâmina para fora
    q = [(p[0] - CX), (p[1] - BLADE_BASE + slide), (p[2] - CZ)]
    return tuple(HIP[i] + SHEATH_SCALE * (q[0] * e[i] + q[1] * d[i] + q[2] * nrm[i]) for i in range(3))


def write_java(katana, saya):
    """Exporta as caixas para o Java: x0 y0 z0 x1 y1 z1 eixo(-1/0/1/2) ângulo ox oy oz cor brilho."""
    def rows(els):
        out = []
        for e in els:
            r = e.get("rotation")
            axis = {"x": 0, "y": 1, "z": 2}[r["axis"]] if r else -1
            ang, o = (r["angle"], r["origin"]) if r else (0, [0, 0, 0])
            c = e.get("__color") or UV[e["__part"]][1]
            emit = e.get("__emit", 1)
            vals = list(e["from"]) + list(e["to"]) + [axis, ang] + list(o) + [(c[0] << 16) | (c[1] << 8) | c[2], emit]
            out.append("            {" + ", ".join(f"{float(v)}F" for v in vals) + "},")
        return "\n".join(out)
    d = norm(SHEATH_DIR)
    java = f"""package com.gabriel.chronobubble.client;

/** Gerado por tools/models/make_light_katana.py: caixas da Katana de Luz e da bainha (n\u00e3o editar \u00e0 m\u00e3o). */
final class KatanaGeometry {{
    static final float[] HIP = {{{HIP[0]}F, {HIP[1]}F, {HIP[2]}F}};
    static final float[] DIR = {{{d[0]}F, {d[1]}F, {d[2]}F}};
    static final float SCALE = {SHEATH_SCALE}F, CX = {CX}F, CZ = {CZ}F, BASE = {BLADE_BASE}F;
    static final float[][] KATANA = {{
{rows(katana)}
    }};
    static final float[][] SAYA = {{
{rows(saya)}
    }};

    private KatanaGeometry() {{
    }}
}}
"""
    path = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "java", "com", "gabriel", "chronobubble", "client",
                        "KatanaGeometry.java")
    with open(path, "w") as f:
        f.write(java)


def box(x0, y0, z0, x1, y1, z1, color, rot=None):
    e = {"from": [x0, y0, z0], "to": [x1, y1, z1], "__part": "gold", "__color": color, "__emit": 0}
    if rot:
        e["rotation"] = rot
    return e


def moved(e, fn):
    """Uma cópia do elemento já com os cantos transformados (vira uma 'caixa' de 8 pontos livres)."""
    return {"__pts": [fn(p) for p in corners(e)], "__part": e["__part"], "__color": e.get("__color"), "__emit": e.get("__emit", 1)}


def steve_scene(els, sword, saya=None, slide=None, arm=-70):
    """Steve padrão (2 blocos = 32 px) segurando a espada: braço direito para a frente, espada inclinada para cima."""
    skin, shirt, pants, hair = (200, 150, 110), (60, 170, 190), (60, 60, 150), (70, 45, 30)
    out = [box(-4, 0, -2, 0, 12, 2, pants), box(0, 0, -2, 4, 12, 2, (50, 50, 130)), box(-4, 12, -2, 4, 24, 2, shirt),
           box(-4, 24, -4, 4, 32, 4, skin), box(-4.1, 30, -4.1, 4.1, 32.2, 4.1, hair),
           box(-8, 12, -2, -4, 24, 2, shirt)]
    shoulder = (6.0, 22.0, 0.0)
    out.append(box(4, 12, -2, 8, 24, 2, shirt, {"origin": list(shoulder), "axis": "x", "angle": arm}))
    hand = apply(rx(arm), [0, -10.0, 0])
    hand = [shoulder[i] + hand[i] for i in range(3)]
    def to_world(p):                                       # corpo (y para baixo, frente -z) -> cena (y para cima, frente +z)
        return (-p[0], 24.0 - p[1], -p[2])
    for e in (saya or []):
        out.append(moved(e, lambda p: to_world(hip_map(p))))
    if slide is not None:
        for e in els:
            out.append(moved(e, lambda p: to_world(hip_map(p, slide))))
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
    saya = build_saya()
    write_java(els, saya)
    print("elementos:", len(els), "bainha:", len(saya))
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
        kat = [dict(e, __grip=(8.0, -6.0, 8.0), __s=s) for e in els]
        iron = [dict(box(7.4, -1, 7.5, 8.6, 3, 8.5, (120, 90, 60)), __grip=(8, 0, 8), __s=0.85),
                dict(box(5.5, 3, 7.5, 10.5, 4, 8.5, (90, 90, 90)), __grip=(8, 0, 8), __s=0.85),
                dict(box(7.2, 4, 7.7, 8.8, 15, 8.3, (215, 215, 220)), __grip=(8, 0, 8), __s=0.85)]
        a = render(steve_scene(els, kat), 70, -12, 0, 11, (620, 640), "Steve + Katana de Luz (~1,7 bloco)", (0, 20, 12))
        b = render(steve_scene(els, iron), 70, -12, 0, 11, (620, 640), "Steve + espada de ferro (para comparar)", (0, 20, 12))
        scale = Image.new("RGB", (1240, 640), (24, 22, 30))
        scale.paste(a, (0, 0))
        scale.paste(b, (620, 0))
        scale.save(sys.argv[1].replace(".png", "_steve.png"))
        # bainha na cintura e a katana sendo guardada
        frames = [(None, "bainha na cintura (com a katana na mao)"), (-26.0, "guardando: saindo da boca"),
                  (-12.0, "guardando: entrando"), (0.0, "guardada (e some num brilho)")]
        sheet2 = Image.new("RGB", (4 * 460, 560), (24, 22, 30))
        for i, (sl, title) in enumerate(frames):
            sword = kat if sl is None else []
            img = render(steve_scene(els, sword, saya, sl, -70 if sl is None else -10), 125, -14, 0, 10, (460, 560), title, (0, 18, 2))
            sheet2.paste(img, (i * 460, 0))
        sheet2.save(sys.argv[1].replace(".png", "_bainha.png"))
