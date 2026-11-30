"""Prévia do Sino de Luz (quinto ataque da magia da luz), sem abrir o jogo.

Uso: python3 tools/models/preview_light_bell.py saida.png
O sino é uma superfície de revolução: o perfil (raio em cada altura, em blocos) está em PROFILE, o mesmo que o
LightBellRenderer usa. Tem uma faixa de runas embaixo e outra em cima (desenho nosso: sóis, losangos e cruzes),
8 nervuras verticais e uma alça em arco no topo. Desenha: o sino descendo, o sino sobre o mago e o sino se partindo.
"""
import math
import random
import sys
from PIL import Image, ImageDraw, ImageFilter

# perfil do sino: (altura, raio)
PROFILE = [(0.0, 2.75), (0.15, 2.62), (0.45, 2.42), (0.9, 2.28), (1.6, 2.18), (2.4, 2.08), (3.1, 1.92), (3.6, 1.68),
           (4.0, 1.32), (4.3, 0.92), (4.45, 0.55), (4.5, 0.0)]
SEG = 96
BAND_LOW, BAND_HIGH = (0.18, 0.62), (3.15, 3.5)            # faixas de runas (de/até que altura)
GOLD, GOLD_L, WHITE = (255, 200, 80), (255, 226, 140), (255, 250, 230)


def radius(h):
    for (h0, r0), (h1, r1) in zip(PROFILE, PROFILE[1:]):
        if h0 <= h <= h1:
            return r0 + (r1 - r0) * (h - h0) / (h1 - h0)
    return 0.0


def rune(i, t):
    """Desenho das runas (nosso): a cada 8 colunas, um símbolo — sol, losango, ampulheta ou estrela —, separados por
    traços. 1 = parte acesa. i = coluna (0..SEG-1), t = 0..1 dentro da faixa (0 = embaixo)."""
    if t < 0.1 or t > 0.9:
        return True                                        # bordas da faixa
    k, col = (i // 8) % 4, i % 8
    m = abs(t - 0.5)
    if col in (0, 7):
        return False
    c = abs(col - 3.5) / 3.5                               # 0 no meio do símbolo, 1 nas laterais
    if k == 0:                                             # sol: miolo redondo e raios
        return c * c + (m * 2.4) ** 2 < 0.35 or (col in (1, 6) and m < 0.06)
    if k == 1:                                             # losango vazado
        return abs(c + m * 2.2 - 0.85) < 0.18
    if k == 2:                                             # ampulheta
        return abs(c - m * 2.2) < 0.2 and m < 0.36
    return c < 0.18 or m < 0.06                            # estrela (cruz)


def faces(drop=0.0, shatter=0.0, seed=1):
    out = []
    hs = sorted(set([p[0] for p in PROFILE] + [BAND_LOW[0], BAND_LOW[1], BAND_HIGH[0], BAND_HIGH[1]]
                    + [x * 0.15 for x in range(31)]))
    rnd = random.Random(seed)
    for a in range(SEG):
        t0, t1 = a * 2 * math.pi / SEG, (a + 1) * 2 * math.pi / SEG
        for h0, h1 in zip(hs, hs[1:]):
            if h1 > 4.5:
                continue
            r0, r1 = radius(h0), radius(h1)
            pts = [(math.cos(t0) * r0, h0, math.sin(t0) * r0), (math.cos(t1) * r0, h0, math.sin(t1) * r0),
                   (math.cos(t1) * r1, h1, math.sin(t1) * r1), (math.cos(t0) * r1, h1, math.sin(t0) * r1)]
            hm = (h0 + h1) / 2
            c, al = GOLD, 55                               # vidro dourado
            for lo, hi in (BAND_LOW, BAND_HIGH):
                if lo <= hm <= hi:
                    c, al = (GOLD_L, 215) if rune(a, (hm - lo) / (hi - lo)) else (GOLD, 90)
            if a % 6 == 3:
                c, al = GOLD_L, 150                        # nervuras
            if shatter > 0:                                # partindo: cada pedaço voa para fora
                if rnd.random() < 0.55:
                    continue
                mx = sum(p[0] for p in pts) / 4
                mz = sum(p[2] for p in pts) / 4
                d = shatter * (1.5 + rnd.random() * 2.5)
                up = shatter * rnd.random() * 1.5
                pts = [(x + mx * d * 0.5, y + up, z + mz * d * 0.5) for x, y, z in pts]
                al = int(al * (1 - shatter * 0.6))
            out.append(([(x, y + drop, z) for x, y, z in pts], c, al))
    if shatter == 0:                                       # alça em arco no topo
        for i in range(16):
            a0, a1 = math.pi * i / 16, math.pi * (i + 1) / 16
            for w in (-0.08, 0.08):
                p0 = (math.cos(a0) * 0.45, 4.5 + math.sin(a0) * 0.55, w)
                p1 = (math.cos(a1) * 0.45, 4.5 + math.sin(a1) * 0.55, w)
                out.append(([(p0[0], p0[1] + drop, -0.1), (p1[0], p1[1] + drop, -0.1), (p1[0], p1[1] + drop, 0.1),
                             (p0[0], p0[1] + drop, 0.1)], GOLD_L, 220))
    return out


def project(p, yaw=0.35, pitch=0.28):
    x, y, z = p
    x, z = x * math.cos(yaw) - z * math.sin(yaw), x * math.sin(yaw) + z * math.cos(yaw)
    y, z = y * math.cos(pitch) - z * math.sin(pitch), y * math.sin(pitch) + z * math.cos(pitch)
    return x, y, z


def scene(drop=0.0, shatter=0.0, w=420, h=600):
    img = Image.new("RGBA", (w, h), (70, 110, 60, 255))
    d = ImageDraw.Draw(img, "RGBA")
    d.rectangle([0, 0, w, h * 0.45], fill=(120, 170, 220, 255))      # céu
    px, cx, cy = 58, w / 2, h * 0.8

    def scr(p):
        x, y, z = project(p)
        return cx + x * px, cy - y * px, z

    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))                    # círculo de luz no chão
    gd = ImageDraw.Draw(glow)
    for rr, wd in ((3.1, 4), (2.85, 2), (1.2, 2)):
        ring = [scr((math.cos(t) * rr, 0.02, math.sin(t) * rr)) for t in [i * 2 * math.pi / 96 for i in range(96)]]
        gd.line([(x, y) for x, y, _ in ring] + [(ring[0][0], ring[0][1])], fill=(255, 225, 140, 255), width=wd)
    for i in range(12):                                                # marcas entre os anéis
        t = i * math.pi / 6
        a, b = scr((math.cos(t) * 1.3, 0.02, math.sin(t) * 1.3)), scr((math.cos(t) * 2.8, 0.02, math.sin(t) * 2.8))
        gd.line([(a[0], a[1]), (b[0], b[1])], fill=(255, 225, 140, 200), width=2)
    img = Image.alpha_composite(img, glow.filter(ImageFilter.GaussianBlur(3)))
    img = Image.alpha_composite(img, glow)
    d = ImageDraw.Draw(img, "RGBA")
    # o mago (silhueta)
    for (x0, y0, x1, y1, c) in ((-0.3, 0, 0.3, 1.4, (230, 230, 225)), (-0.25, 1.4, 0.25, 1.85, (240, 220, 200))):
        a, b = scr((x0, y0, 0)), scr((x1, y1, 0))
        d.rectangle([a[0], b[1], b[0], a[1]], fill=c + (255,))
    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ld = ImageDraw.Draw(layer, "RGBA")
    polys = []
    for pts, c, al in faces(drop, shatter):
        sp = [scr(p) for p in pts]
        polys.append((sum(p[2] for p in sp) / len(sp), [(x, y) for x, y, _ in sp], c, al))
    for _, poly, c, al in sorted(polys, key=lambda t: -t[0]):
        ld.polygon(poly, fill=c + (al,))
    img = Image.alpha_composite(img, layer.filter(ImageFilter.GaussianBlur(6)))
    img = Image.alpha_composite(img, layer)
    return img


views = [scene(drop=2.5), scene(), scene(shatter=0.7)]
sheet = Image.new("RGBA", (sum(v.width for v in views) + 20, views[0].height), (20, 20, 24, 255))
x = 0
for v in views:
    sheet.paste(v, (x, 0))
    x += v.width + 10
sheet.save(sys.argv[1])
