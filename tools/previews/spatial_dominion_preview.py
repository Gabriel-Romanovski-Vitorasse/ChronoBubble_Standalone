"""Prévia do Domínio do Espaço (antes de entrar no jogo).

Uso (na raiz): python3 tools/previews/spatial_dominion_preview.py SAIDA.png
Seis quadros: a barreira (casca de placas quadradas de vidro girando devagar) e ela trincando onde um projétil some;
o Dissipar (o cubo se desenha e varre de fora para dentro, com cacos); o Levar (o corte vertical abrindo na frente
do mago, e o portal aberto com o do destino ao lado). Mesmas cores do ClientSpatialFx.
"""
import math
import random
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

CYAN, WHITE, GLASS, PURPLE, VOID = (127, 232, 255), (240, 252, 255), (190, 236, 255), (150, 80, 230), (24, 10, 40)
W, H = 360, 260


def proj(p):
    """Vista oblíqua: x para a direita, y para cima, z (profundidade) para o fundo."""
    return (180 + p[0] * 26 + p[2] * 10, 200 - p[1] * 26 - p[2] * 7)


def bg():
    im = Image.new("RGBA", (W, H), (52, 60, 80, 255))
    d = ImageDraw.Draw(im)
    d.polygon([proj((-7, 0, -4)), proj((7, 0, -4)), proj((7, 0, 7)), proj((-7, 0, 7))], fill=(64, 84, 58, 255))
    for gx in range(-7, 8):
        d.line([proj((gx, 0, -4)), proj((gx, 0, 7))], fill=(76, 98, 66, 255))
    for gz in range(-4, 8):
        d.line([proj((-7, 0, gz)), proj((7, 0, gz))], fill=(76, 98, 66, 255))
    return im


def glow(im, layer, color, radius=6, strength=1.0):
    a = layer.split()[3].filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", im.size, color + (0,))
    g.putalpha(a.point(lambda v: int(min(255, v * strength))))
    return Image.alpha_composite(Image.alpha_composite(im, g), layer)


def mage(d, x=0.0, z=0.0):
    d.polygon([proj((x - 0.3, 0, z)), proj((x + 0.3, 0, z)), proj((x + 0.3, 1.5, z)), proj((x - 0.3, 1.5, z))], fill=(60, 60, 140, 255))
    c = proj((x, 1.75, z))
    d.ellipse([c[0] - 8, c[1] - 8, c[0] + 8, c[1] + 8], fill=(210, 170, 140, 255))


def zombie(d, x, z):
    d.polygon([proj((x - 0.3, 0, z)), proj((x + 0.3, 0, z)), proj((x + 0.3, 1.5, z)), proj((x - 0.3, 1.5, z))], fill=(50, 110, 70, 255))
    c = proj((x, 1.75, z))
    d.rectangle([c[0] - 7, c[1] - 7, c[0] + 7, c[1] + 7], fill=(80, 150, 90, 255))


def plate(d, c, n, half, ang, fill, edge, w=1):
    """Placa quadrada centrada em c, de frente para a normal n, girada de ang."""
    up = (0, 1, 0) if abs(n[1]) < 0.9 else (1, 0, 0)
    a = (n[1] * up[2] - n[2] * up[1], n[2] * up[0] - n[0] * up[2], n[0] * up[1] - n[1] * up[0])
    la = math.sqrt(sum(v * v for v in a)); a = tuple(v / la for v in a)
    b = (n[1] * a[2] - n[2] * a[1], n[2] * a[0] - n[0] * a[2], n[0] * a[1] - n[1] * a[0])
    pts = []
    for i in range(4):
        t = ang + i * math.pi / 2 + math.pi / 4
        pts.append(proj(tuple(c[k] + (a[k] * math.cos(t) + b[k] * math.sin(t)) * half * math.sqrt(2) for k in range(3))))
    if fill:
        d.polygon(pts, fill=fill)
    d.line(pts + [pts[0]], fill=edge, width=w)


def shell_points(r, center, spin):
    out = []
    for la in range(-3, 4):
        lat = la * math.pi / 8
        ring = max(1, round(12 * math.cos(lat)))
        for i in range(ring):
            lon = 2 * math.pi * i / ring + spin + la * 0.3
            n = (math.cos(lat) * math.cos(lon), math.sin(lat), math.cos(lat) * math.sin(lon))
            out.append((tuple(center[k] + n[k] * r for k in range(3)), n))
    return out


def barrier(crack):
    im = bg(); d = ImageDraw.Draw(im); mage(d)
    if crack:
        zombie(d, 5.5, 0); 
        a, b = proj((4.6, 1.4, 0)), proj((3.4, 1.0, 0))
        d.line([a, b], fill=(130, 90, 60, 255), width=2)              # flecha batendo e caindo
    layer = Image.new("RGBA", im.size, (0, 0, 0, 0)); ld = ImageDraw.Draw(layer)
    center = (0, 0.9, 0)
    pts = sorted(shell_points(3.0, center, 0.25), key=lambda p: -p[0][2])
    hit = (2.9, 1.0, 0)
    for c, n in pts:
        near = math.dist(c, hit)
        if crack and near < 0.9:
            plate(ld, c, n, 0.36, 0.4, GLASS + (70,), WHITE + (255,), 2)
            rnd = random.Random(int(c[1] * 100))
            for _ in range(4):                                         # trincas na placa
                p0 = proj(c); ang = rnd.uniform(0, 6.28); ln = rnd.uniform(8, 16)
                ld.line([p0, (p0[0] + math.cos(ang) * ln, p0[1] + math.sin(ang) * ln)], fill=WHITE + (240,), width=1)
        else:
            front = n[2] < 0.2
            plate(ld, c, n, 0.32, 0.4, GLASS + (28 if front else 14,), CYAN + (150 if front else 70,))
    if crack:
        p = proj(hit)
        ld.ellipse([p[0] - 7, p[1] - 7, p[0] + 7, p[1] + 7], fill=PURPLE + (255,))
        ld.ellipse([p[0] - 4, p[1] - 4, p[0] + 4, p[1] + 4], fill=VOID + (255,))
    return glow(im, layer, CYAN, 4, 1.2)


def cube_edges(lo, hi):
    v = [(lo[0] if i & 1 == 0 else hi[0], lo[1] if i & 2 == 0 else hi[1], lo[2] if i & 4 == 0 else hi[2]) for i in range(8)]
    E = [(0, 1), (2, 3), (4, 5), (6, 7), (0, 2), (1, 3), (4, 6), (5, 7), (0, 4), (1, 5), (2, 6), (3, 7)]
    return v, E


def dissipate(k):
    im = bg(); d = ImageDraw.Draw(im); mage(d, -5.5, 0)
    zombie(d, 1.5, 1)
    layer = Image.new("RGBA", im.size, (0, 0, 0, 0)); ld = ImageDraw.Draw(layer)
    c, half = (1.0, 2.0, 1.0), 2.4                                     # 8 blocos no jogo; menor aqui para caber
    if k < 0.35:                                                       # o cubo se desenha aresta por aresta
        g = k / 0.35
        lo, hi = tuple(c[i] - half for i in range(3)), tuple(c[i] + half for i in range(3))
        v, E = cube_edges(lo, hi)
        for i, (a, b) in enumerate(E):
            t = max(0.0, min(1.0, g * 12 - i))
            if t <= 0: continue
            pa = proj(v[a]); pb = proj(tuple(v[a][j] + (v[b][j] - v[a][j]) * t for j in range(3)))
            ld.line([pa, pb], fill=WHITE + (255,), width=2)
    else:                                                              # varre de fora para dentro: cascas encolhendo
        s = (k - 0.35) / 0.65
        for j in range(3):
            h = half * max(0.05, 1 - s - j * 0.18)
            if h <= 0.06: continue
            lo, hi = tuple(c[i] - h for i in range(3)), tuple(c[i] + h for i in range(3))
            v, E = cube_edges(lo, hi)
            al = int(255 * (1 - j * 0.3) * (1 - s * 0.5))
            for f in [(0, 1, 3, 2), (4, 5, 7, 6), (0, 2, 6, 4), (1, 3, 7, 5)]:
                ld.polygon([proj(v[i]) for i in f], fill=GLASS + (int(22 * (1 - j * 0.3)),))
            for a, b in E:
                ld.line([proj(v[a]), proj(v[b])], fill=(WHITE if j == 0 else CYAN) + (al,), width=2 if j == 0 else 1)
        rnd = random.Random(4)
        for i in range(14):                                            # cacos onde algo foi desfeito
            p = (1.5 + rnd.gauss(0, 0.7), 1.0 + rnd.gauss(0, 0.6) + s, 1 + rnd.gauss(0, 0.7))
            q = proj(p); r = rnd.uniform(2, 4)
            ld.polygon([(q[0], q[1] - r), (q[0] + r, q[1]), (q[0], q[1] + r), (q[0] - r, q[1])], fill=GLASS + (200,), outline=WHITE + (255,))
    return glow(im, layer, CYAN, 4, 1.2)


def slit(ld, base, height, width, phase):
    """Corte vertical (a fenda do Corte em pé): branco, ciano, roxo e o vazio no meio."""
    n = 18
    for col, wf in ((WHITE, 1.25), (CYAN, 1.0), (PURPLE, 0.7), (VOID, 0.45)):
        left, right = [], []
        rnd = random.Random(phase)
        for i in range(n + 1):
            t = i / n
            w = math.sin(t * math.pi) * width * wf * (1 + 0.25 * (rnd.random() - 0.5))
            p = (base[0], base[1] + t * height, base[2])
            left.append(proj((p[0] - w, p[1], p[2]))); right.append(proj((p[0] + w, p[1], p[2])))
        ld.polygon(left + right[::-1], fill=col + (255,))


def portal(k):
    im = bg(); d = ImageDraw.Draw(im)
    layer = Image.new("RGBA", im.size, (0, 0, 0, 0)); ld = ImageDraw.Draw(layer)
    h = 2.2 * min(1.0, k)
    w = 0.55 * min(1.0, k)
    if h > 0.05:
        slit(ld, (-1.6, 0.0, 0.0), h, w, 3)
        if k >= 1:                                                     # o destino, longe, com o mesmo corte
            slit(ld, (3.6, 0.0, 2.5), h, w, 5)
            a = b = proj((3.6, 0, 2.5))
            ld.text((a[0] - 30, b[1] + 6), "destino", fill=WHITE + (220,))
        rnd = random.Random(7)                                         # trincas em volta
        for i in range(6):
            y = rnd.uniform(0.3, 2.0) * min(1, k)
            p0 = proj((-1.6 + (0.4 if i % 2 else -0.4) * min(1, k), y, 0.0))
            ld.line([p0, (p0[0] + (10 if i % 2 else -10), p0[1] - rnd.uniform(-8, 8))], fill=WHITE + (220,), width=1)
    mage(d, -3.0, -0.2)
    return glow(im, layer, PURPLE, 6, 1.0)


def main(out):
    frames = [("Barreira ligada", barrier(False)), ("Barreira: flecha bate e cai", barrier(True)),
              ("Dissipar: o cubo se desenha", dissipate(0.25)), ("Dissipar: varre para dentro", dissipate(0.7)),
              ("Levar: abrindo (1,5 s)", portal(0.55)), ("Levar: aberto + destino", portal(1.0))]
    sheet = Image.new("RGBA", (W * 3, (H + 22) * 2), (20, 24, 34, 255))
    sd = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 14)
    except OSError:
        font = ImageFont.load_default()
    for i, (title, im) in enumerate(frames):
        x, y = (i % 3) * W, (i // 3) * (H + 22)
        sheet.paste(im, (x, y + 22))
        sd.text((x + 8, y + 3), title, fill=(230, 236, 248), font=font)
    sheet.convert("RGB").save(out)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "spatial_dominion_preview.png")
