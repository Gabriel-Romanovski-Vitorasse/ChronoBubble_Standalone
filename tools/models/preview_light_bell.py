"""Prévia do Sino de Luz (quinto ataque da magia da luz), sem abrir o jogo.

Uso: python3 tools/models/preview_light_bell.py saida.png
Mesma ideia do ClientLightFx: superfície lisa de barreira de luz (transparente de frente e brilhante nas bordas),
ondas de luz subindo, nervuras finas, duas faixas de runas (linhas e losangos lisos que pulsam) e a alça.
Desenha o sino sobre o mago em três momentos da onda e um detalhe de perto.
"""
import math
import sys
from PIL import Image, ImageDraw, ImageFilter

PROFILE = [(0.0, 2.75), (0.15, 2.62), (0.45, 2.42), (0.9, 2.28), (1.6, 2.18), (2.4, 2.08), (3.1, 1.92), (3.6, 1.68),
           (4.0, 1.32), (4.3, 0.92), (4.45, 0.55), (4.5, 0.0)]
BANDS = [(0.18, 0.62), (3.15, 3.5)]
YAW, PITCH = 0.35, 0.28


def radius(h):
    for (h0, r0), (h1, r1) in zip(PROFILE, PROFILE[1:]):
        if h0 <= h <= h1:
            return r0 + (r1 - r0) * (h - h0) / (h1 - h0)
    return 0.0


def rot(p):
    x, y, z = p
    x, z = x * math.cos(YAW) - z * math.sin(YAW), x * math.sin(YAW) + z * math.cos(YAW)
    y, z = y * math.cos(PITCH) - z * math.sin(PITCH), y * math.sin(PITCH) + z * math.cos(PITCH)
    return x, y, z


VIEW = rot((0, 0, -1)), (0, 0, -1)          # a câmera olha para +z depois de girar


def quads(age):
    q = []
    seg, step = 72, 0.12
    for a in range(seg):
        t0, t1 = a * 2 * math.pi / seg, (a + 1) * 2 * math.pi / seg
        tm = (t0 + t1) / 2
        h0 = 0.0
        while h0 < 4.5 - 1e-3:
            h1 = min(h0 + step, 4.5)
            hm = (h0 + h1) / 2
            r0, r1 = radius(h0), radius(h1)
            pts = [(math.cos(t0) * r0, h0, math.sin(t0) * r0), (math.cos(t1) * r0, h0, math.sin(t1) * r0),
                   (math.cos(t1) * r1, h1, math.sin(t1) * r1), (math.cos(t0) * r1, h1, math.sin(t0) * r1)]
            n = (math.cos(tm) * (h1 - h0), r0 - r1, math.sin(tm) * (h1 - h0))
            nl = math.sqrt(sum(v * v for v in n))
            nr = rot((n[0] / nl, n[1] / nl, n[2] / nl))
            facing = abs(nr[2])
            edge = (1 - facing) ** 2
            w = math.sin((hm * 2.2 - age * 0.12) * math.pi)
            wave = max(0, w) ** 2 * 55
            al = 22 + 150 * edge + wave
            q.append((pts, (255, 233, 168) if edge > 0.5 else (255, 208, 112), al))
            h0 = h1
    for k in range(8):                                                     # nervuras
        t = k * math.pi / 4
        sx, sz = -math.sin(t) * 0.035, math.cos(t) * 0.035
        h0 = 0.0
        while h0 < 4.4:
            h1 = min(h0 + 0.2, 4.45)
            r0, r1 = radius(h0) + 0.015, radius(h1) + 0.015
            a0 = (math.cos(t) * r0, h0, math.sin(t) * r0)
            a1 = (math.cos(t) * r1, h1, math.sin(t) * r1)
            q.append(([(a0[0] - sx, a0[1], a0[2] - sz), (a0[0] + sx, a0[1], a0[2] + sz), (a1[0] + sx, a1[1], a1[2] + sz),
                       (a1[0] - sx, a1[1], a1[2] - sz)], (255, 233, 168), 150))
            h0 = h1
    for lo, hi in BANDS:                                                   # faixas de runas lisas
        for line in (lo, hi):
            rl = radius(line) + 0.02
            for i in range(72):
                b0, b1 = i * 2 * math.pi / 72, (i + 1) * 2 * math.pi / 72
                q.append(([(math.cos(b0) * rl, line - 0.015, math.sin(b0) * rl), (math.cos(b1) * rl, line - 0.015, math.sin(b1) * rl),
                           (math.cos(b1) * rl, line + 0.015, math.sin(b1) * rl), (math.cos(b0) * rl, line + 0.015, math.sin(b0) * rl)],
                          (255, 233, 168), 200))
        hc, hh = (lo + hi) / 2, (hi - lo) / 2
        for i in range(24):
            t = i * 2 * math.pi / 24
            pulse = 0.55 + 0.45 * math.sin(age * 0.2 - i * 0.5)
            rc = radius(hc) + 0.025
            c = (math.cos(t) * rc, hc, math.sin(t) * rc)
            sx, sz = -math.sin(t) * 0.13, math.cos(t) * 0.13
            q.append(([(c[0] - sx, c[1], c[2] - sz), (c[0], c[1] - hh * 0.8, c[2]), (c[0] + sx, c[1], c[2] + sz), (c[0], c[1] + hh * 0.8, c[2])],
                      (255, 242, 192), 230 * pulse))
    for i in range(20):                                                    # alça
        a0, a1 = math.pi * i / 20, math.pi * (i + 1) / 20
        p0 = (math.cos(a0) * 0.45, 4.5 + math.sin(a0) * 0.55)
        p1 = (math.cos(a1) * 0.45, 4.5 + math.sin(a1) * 0.55)
        q.append(([(p0[0], p0[1], -0.1), (p1[0], p1[1], -0.1), (p1[0], p1[1], 0.1), (p0[0], p0[1], 0.1)], (255, 233, 168), 220))
    r = 2.75 * 1.12                                                        # círculo no chão (o original)
    for rr, wd in ((r, 0.12 * r / 3), (r * 0.92, 0.06 * r / 3), (r * 0.4, 0.06 * r / 3)):
        for i in range(64):
            b0, b1 = i * 2 * math.pi / 64, (i + 1) * 2 * math.pi / 64
            q.append(([(math.cos(b0) * rr, 0.03, math.sin(b0) * rr), (math.cos(b1) * rr, 0.03, math.sin(b1) * rr),
                       (math.cos(b1) * (rr - wd), 0.03, math.sin(b1) * (rr - wd)), (math.cos(b0) * (rr - wd), 0.03, math.sin(b0) * (rr - wd))],
                      (255, 226, 140), 200))
    for i in range(12):
        a = math.radians(age * 0.6) + i * math.pi / 6
        dx, dz, sx, sz = math.cos(a), math.sin(a), -math.sin(a) * 0.05, math.cos(a) * 0.05
        q.append(([(dx * r * 0.42 - sx, 0.03, dz * r * 0.42 - sz), (dx * r * 0.9 - sx, 0.03, dz * r * 0.9 - sz),
                   (dx * r * 0.9 + sx, 0.03, dz * r * 0.9 + sz), (dx * r * 0.42 + sx, 0.03, dz * r * 0.42 + sz)], (255, 226, 140), 160))
    return q


def scene(age, w=440, h=600, px=58, cy_frac=0.8, center=0.0):
    img = Image.new("RGB", (w, h), (70, 110, 60))
    d = ImageDraw.Draw(img, "RGBA")
    d.rectangle([0, 0, w, h * 0.45], fill=(120, 170, 220))
    cx, cy = w / 2, h * cy_frac
    polys = []
    for pts, c, al in quads(age):
        sp = [rot(p) for p in pts]
        polys.append((sum(p[2] for p in sp) / len(sp), [(cx + p[0] * px, cy - (p[1] - center) * px) for p in sp], c + (int(max(0, min(255, al))),)))
    for x0, y0, x1, y1, c in ((-0.3, 0, 0.3, 1.4, (230, 230, 225, 255)), (-0.25, 1.4, 0.25, 1.85, (240, 220, 200, 255))):
        a, b = rot((x0, y0, 0)), rot((x1, y1, 0))
        polys.append((0.0, [(cx + a[0] * px, cy - (a[1] - center) * px), (cx + b[0] * px, cy - (a[1] - center) * px),
                            (cx + b[0] * px, cy - (b[1] - center) * px), (cx + a[0] * px, cy - (b[1] - center) * px)], c))
    base = img.copy()
    for _, poly, c in sorted(polys, key=lambda t: -t[0]):
        d.polygon(poly, fill=c)
    glow = img.filter(ImageFilter.GaussianBlur(9))
    return Image.blend(img, glow, 0.28)


views = [scene(20), scene(28), scene(36), scene(44, px=105, cy_frac=0.78, center=1.6)]
sheet = Image.new("RGB", (sum(v.width for v in views) + 30, views[0].height), (20, 20, 24))
x = 0
for v in views:
    sheet.paste(v, (x, 0))
    x += v.width + 10
sheet.save(sys.argv[1])
