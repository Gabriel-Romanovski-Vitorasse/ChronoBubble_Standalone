"""Prévia do Sino de Luz (quinto ataque da magia da luz), sem abrir o jogo.

Uso: python3 tools/models/preview_light_bell.py saida.png
Mesma geometria do ClientLightFx: perfil do sino (PROFILE), três faixas de runas (a de baixo, uma fina no meio e a de
cima, acendendo numa onda), filigrana de losangos entre as faixas, nervuras, borda rendada, coroa de 8 pontas, alça,
páginas de grimório flutuando em volta e o círculo mágico no chão (quatro anéis, estrela de seis pontas e marcas).
Desenha: o sino descendo, o sino sobre o mago e um detalhe de perto.
"""
import math
import sys
from PIL import Image, ImageDraw, ImageFilter

PROFILE = [(0.0, 2.75), (0.15, 2.62), (0.45, 2.42), (0.9, 2.28), (1.6, 2.18), (2.4, 2.08), (3.1, 1.92), (3.6, 1.68),
           (4.0, 1.32), (4.3, 0.92), (4.45, 0.55), (4.5, 0.0)]
SEG = 64
BAND_LOW, BAND_MID, BAND_HIGH = (0.18, 0.62), (1.85, 2.05), (3.15, 3.5)
GOLD, GOLD_L, GOLD_B, PAGE, INK = (255, 200, 80), (255, 226, 140), (255, 232, 154), (255, 246, 220), (224, 160, 48)


def radius(h):
    for (h0, r0), (h1, r1) in zip(PROFILE, PROFILE[1:]):
        if h0 <= h <= h1:
            return r0 + (r1 - r0) * (h - h0) / (h1 - h0)
    return 0.0


def rune(i, t):
    if t < 0.1 or t > 0.9:
        return True
    k, col = (i // 8) % 4, i % 8
    m = abs(t - 0.5)
    if col in (0, 7):
        return False
    c = abs(col - 3.5) / 3.5
    if k == 0:
        return c * c + (m * 2.4) ** 2 < 0.35 or (col in (1, 6) and m < 0.06)
    if k == 1:
        return abs(c + m * 2.2 - 0.85) < 0.18
    if k == 2:
        return abs(c - m * 2.2) < 0.2 and m < 0.36
    return c < 0.18 or m < 0.06


def bell_quads(age, drop=0.0):
    q = []
    hs = [i * 0.15 for i in range(31)]
    for a in range(SEG):
        t0, t1 = a * 2 * math.pi / SEG, (a + 1) * 2 * math.pi / SEG
        wave = 0.65 + 0.35 * math.sin(age * 0.25 - a * 0.35)
        for h0, h1 in zip(hs, hs[1:]):
            if h1 > 4.5:
                break
            hm = (h0 + h1) / 2
            c, al, band = GOLD, 42, False
            for lo, hi in (BAND_LOW, BAND_HIGH):
                if lo <= hm <= hi:
                    lit = rune(a, (hm - lo) / (hi - lo))
                    c, al, band = (GOLD_B, int(225 * wave), True) if lit else (GOLD, 85, True)
            if BAND_MID[0] <= hm <= BAND_MID[1]:
                c, al, band = GOLD_L, (int(200 * wave) if a % 2 == 0 else 70), True
            if not band and a % 8 == 4:
                c, al = GOLD_L, 160
            r0, r1 = radius(h0), radius(h1)
            q.append(([(math.cos(t0) * r0, h0 + drop, math.sin(t0) * r0), (math.cos(t1) * r0, h0 + drop, math.sin(t1) * r0),
                       (math.cos(t1) * r1, h1 + drop, math.sin(t1) * r1), (math.cos(t0) * r1, h1 + drop, math.sin(t0) * r1)], c + (al,)))
    for k in range(16):                                                   # filigrana: espirais que se cruzam
        for sgn in (-1, 1):
            hh = BAND_LOW[1]
            while hh < BAND_HIGH[0] - 0.01:
                hb = min(hh + 0.12, BAND_HIGH[0])
                if not (hh < BAND_MID[1] and hb > BAND_MID[0]):
                    ta = k * math.pi / 8 + sgn * (hh - BAND_LOW[1]) * 0.55
                    tb = k * math.pi / 8 + sgn * (hb - BAND_LOW[1]) * 0.55
                    ra, rb = radius(hh) + 0.01, radius(hb) + 0.01
                    wa = (-math.sin(ta) * 0.025, math.cos(ta) * 0.025)
                    wb = (-math.sin(tb) * 0.025, math.cos(tb) * 0.025)
                    pa = (math.cos(ta) * ra, hh + drop, math.sin(ta) * ra)
                    pb = (math.cos(tb) * rb, hb + drop, math.sin(tb) * rb)
                    q.append(([(pa[0] - wa[0], pa[1], pa[2] - wa[1]), (pa[0] + wa[0], pa[1], pa[2] + wa[1]),
                               (pb[0] + wb[0], pb[1], pb[2] + wb[1]), (pb[0] - wb[0], pb[1], pb[2] - wb[1])], (255, 220, 120, 150)))
                hh = hb
    rim = radius(0)
    for a in range(0, SEG, 2):                                            # borda rendada
        t0, tm, t1 = a * 2 * math.pi / SEG, (a + 1) * 2 * math.pi / SEG, (a + 2) * 2 * math.pi / SEG
        tip = (math.cos(tm) * (rim + 0.05), -0.22 + drop, math.sin(tm) * (rim + 0.05))
        q.append(([(math.cos(t0) * rim, drop, math.sin(t0) * rim), (math.cos(t1) * rim, drop, math.sin(t1) * rim), tip, tip], GOLD_L + (190,)))
    cr = radius(4.3)
    for i in range(8):                                                    # coroa
        a = i * math.pi / 4
        dx, dz, sx, sz = math.cos(a), math.sin(a), -math.sin(a) * 0.09, math.cos(a) * 0.09
        fx, fz = dx * cr, dz * cr
        tip = (fx + dx * 0.25, 4.3 + 0.55 + drop, fz + dz * 0.25)
        q.append(([(fx - sx, 4.3 + drop, fz - sz), (fx + sx, 4.3 + drop, fz + sz), tip, tip], GOLD_B + (230,)))
    for i in range(16):                                                   # alça
        a0, a1 = math.pi * i / 16, math.pi * (i + 1) / 16
        p0 = (math.cos(a0) * 0.45, 4.5 + math.sin(a0) * 0.6 + drop)
        p1 = (math.cos(a1) * 0.45, 4.5 + math.sin(a1) * 0.6 + drop)
        q.append(([(p0[0], p0[1], -0.13), (p1[0], p1[1], -0.13), (p1[0], p1[1], 0.13), (p0[0], p0[1], 0.13)], GOLD_L + (230,)))
    pr = radius(2.0) * 1.35
    for i in range(8):                                                    # páginas flutuando
        a = i * math.pi / 4 + age * 0.03
        y = 1.2 + 0.5 * math.sin(age * 0.06 + i * 1.3) + (i % 2) * 1.2 + drop
        cx, cz = math.cos(a) * pr, math.sin(a) * pr
        sx, sz = -math.sin(a) * 0.2, math.cos(a) * 0.2
        q.append(([(cx - sx, y - 0.28, cz - sz), (cx + sx, y - 0.28, cz + sz), (cx + sx, y + 0.28, cz + sz), (cx - sx, y + 0.28, cz - sz)], PAGE + (200,)))
        ox, oz = math.cos(a) * 0.02, math.sin(a) * 0.02
        q.append(([(cx - sx * 0.7 + ox, y - 0.05, cz - sz * 0.7 + oz), (cx + sx * 0.7 + ox, y - 0.05, cz + sz * 0.7 + oz),
                   (cx + sx * 0.7 + ox, y + 0.05, cz + sz * 0.7 + oz), (cx - sx * 0.7 + ox, y + 0.05, cz - sz * 0.7 + oz)], INK + (230,)))
    return q


def ring(r0, r1, al, c=GOLD_L, n=64, y=0.03):
    out = []
    for i in range(n):
        a0, a1 = i * 2 * math.pi / n, (i + 1) * 2 * math.pi / n
        out.append(([(math.cos(a0) * r0, y, math.sin(a0) * r0), (math.cos(a1) * r0, y, math.sin(a1) * r0),
                     (math.cos(a1) * r1, y, math.sin(a1) * r1), (math.cos(a0) * r1, y, math.sin(a0) * r1)], c + (al,)))
    return out


def magic_circle(r, age, al=210):
    w = 0.05 * r / 3
    q = ring(r, r - 2 * w, al) + ring(r * 0.9, r * 0.9 - w, al) + ring(r * 0.62, r * 0.62 - w, al) + ring(r * 0.25, r * 0.25 - w, al)
    so, si = math.radians(age * 0.6), -math.radians(age * 1.1)
    for i in range(24):
        a = so + i * math.pi / 12
        ln = 0.08 if i % 3 == 0 else 0.04
        dx, dz, sx, sz = math.cos(a), math.sin(a), -math.sin(a) * ln * r * 0.5, math.cos(a) * ln * r * 0.5
        r0, r1 = r * 0.91, r * (0.99 if i % 3 == 0 else 0.96)
        q.append(([(dx * r0 - sx, 0.03, dz * r0 - sz), (dx * r1 - sx, 0.03, dz * r1 - sz), (dx * r1 + sx, 0.03, dz * r1 + sz),
                   (dx * r0 + sx, 0.03, dz * r0 + sz)], GOLD_L + (int(al * 0.9),)))
    for t in range(2):
        for k in range(3):
            a0 = si + t * math.pi / 3 + k * 2 * math.pi / 3
            a1 = a0 + 2 * math.pi / 3
            p0, p1 = (math.cos(a0) * r * 0.61, math.sin(a0) * r * 0.61), (math.cos(a1) * r * 0.61, math.sin(a1) * r * 0.61)
            d = (p1[0] - p0[0], p1[1] - p0[1])
            n = math.hypot(*d)
            sx, sz = -d[1] / n * w, d[0] / n * w
            q.append(([(p0[0] - sx, 0.03, p0[1] - sz), (p1[0] - sx, 0.03, p1[1] - sz), (p1[0] + sx, 0.03, p1[1] + sz),
                       (p0[0] + sx, 0.03, p0[1] + sz)], GOLD_L + (al,)))
    return q + ring(r * 0.18, 0.0, int(al * 0.5), (255, 244, 200))


def project(p, yaw=0.35, pitch=0.28):
    x, y, z = p
    x, z = x * math.cos(yaw) - z * math.sin(yaw), x * math.sin(yaw) + z * math.cos(yaw)
    y, z = y * math.cos(pitch) - z * math.sin(pitch), y * math.sin(pitch) + z * math.cos(pitch)
    return x, y, z


def scene(age, drop=0.0, w=440, h=600, px=58, cy_frac=0.8, center=0.0):
    img = Image.new("RGB", (w, h), (70, 110, 60))
    d = ImageDraw.Draw(img, "RGBA")
    d.rectangle([0, 0, w, h * 0.45], fill=(120, 170, 220))
    cx, cy = w / 2, h * cy_frac
    q = magic_circle(2.75 * 1.15, age) + bell_quads(age, drop)
    polys = []
    for pts, c in q:
        sp = [project(p) for p in pts]
        polys.append((sum(p[2] for p in sp) / len(sp), [(cx + p[0] * px, cy - (p[1] - center) * px) for p in sp], c))
    # o mago (silhueta) no meio, desenhado na ordem certa
    mage = [(-0.3, 0, 0.3, 1.4, (230, 230, 225, 255)), (-0.25, 1.4, 0.25, 1.85, (240, 220, 200, 255))]
    for x0, y0, x1, y1, c in mage:
        a, b = project((x0, y0, 0)), project((x1, y1, 0))
        polys.append((0.0, [(cx + a[0] * px, cy - (a[1] - center) * px), (cx + b[0] * px, cy - (a[1] - center) * px),
                            (cx + b[0] * px, cy - (b[1] - center) * px), (cx + a[0] * px, cy - (b[1] - center) * px)], c))
    base = img.copy()
    for _, poly, c in sorted(polys, key=lambda t: -t[0]):
        d.polygon(poly, fill=c)
    glow = Image.blend(base, img, 1.0).filter(ImageFilter.GaussianBlur(8))
    return Image.blend(img, glow, 0.25)


views = [scene(10, drop=2.0), scene(40), scene(70, px=105, cy_frac=0.78, center=1.6)]
sheet = Image.new("RGB", (sum(v.width for v in views) + 20, views[0].height), (20, 20, 24))
x = 0
for v in views:
    sheet.paste(v, (x, 0))
    x += v.width + 10
sheet.save(sys.argv[1])
