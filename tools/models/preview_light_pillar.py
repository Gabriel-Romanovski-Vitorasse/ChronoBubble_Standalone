"""Prévia do Pilar de Luz (Alt do quinto ataque da magia da luz), sem abrir o jogo.

Uso: python3 tools/models/preview_light_pillar.py saida.png
Mesma geometria do ClientLightFx: aviso (círculo de runas crescendo e girando, fio de luz descendo do céu) e impacto
(coluna com miolo branco e duas camadas douradas, três anéis de runas descendo e a onda no chão).
"""
import math
import sys
from PIL import Image, ImageDraw, ImageFilter

R = 3.0                                                     # raio do pilar (config pillar_radius)


def project(p, yaw=0.3, pitch=0.22):
    x, y, z = p
    x, z = x * math.cos(yaw) - z * math.sin(yaw), x * math.sin(yaw) + z * math.cos(yaw)
    y, z = y * math.cos(pitch) - z * math.sin(pitch), y * math.sin(pitch) + z * math.cos(pitch)
    return x, y, z


def quads_ring(c, r0, r1, rgba, n=64):
    out = []
    for i in range(n):
        a0, a1 = i * 2 * math.pi / n, (i + 1) * 2 * math.pi / n
        out.append(([(c[0] + math.cos(a0) * r0, c[1], c[2] + math.sin(a0) * r0), (c[0] + math.cos(a1) * r0, c[1], c[2] + math.sin(a1) * r0),
                     (c[0] + math.cos(a1) * r1, c[1], c[2] + math.sin(a1) * r1), (c[0] + math.cos(a0) * r1, c[1], c[2] + math.sin(a0) * r1)], rgba))
    return out


def ground_circle(r, spin, alpha):
    out = quads_ring((0, 0.03, 0), r, r - 0.12, (255, 226, 140, alpha))
    out += quads_ring((0, 0.03, 0), r * 0.92, r * 0.92 - 0.06, (255, 226, 140, alpha))
    out += quads_ring((0, 0.03, 0), r * 0.4, r * 0.4 - 0.06, (255, 226, 140, alpha))
    for i in range(12):
        a = spin + i * math.pi / 6
        dx, dz, sx, sz = math.cos(a), math.sin(a), -math.sin(a) * 0.05, math.cos(a) * 0.05
        p0, p1 = (dx * r * 0.42, 0.03, dz * r * 0.42), (dx * r * 0.9, 0.03, dz * r * 0.9)
        out.append(([(p0[0] - sx, p0[1], p0[2] - sz), (p1[0] - sx, p1[1], p1[2] - sz), (p1[0] + sx, p1[1], p1[2] + sz),
                     (p0[0] + sx, p0[1], p0[2] + sz)], (255, 226, 140, int(alpha * 0.8))))
    return out


def cylinder(base_y, r, h, rgba, n=24, parts=6):
    """Lateral de um cilindro; fica mais transparente para cima (some no céu)."""
    out = []
    for i in range(n):
        a0, a1 = i * 2 * math.pi / n, (i + 1) * 2 * math.pi / n
        for k in range(parts):
            y0, y1 = base_y + h * k / parts, base_y + h * (k + 1) / parts
            c = rgba[:3] + (int(rgba[3] * (1 - 0.65 * k / parts)),)
            out.append(([(math.cos(a0) * r, y0, math.sin(a0) * r), (math.cos(a1) * r, y0, math.sin(a1) * r),
                         (math.cos(a1) * r, y1, math.sin(a1) * r), (math.cos(a0) * r, y1, math.sin(a0) * r)], c))
    return out


def rune_ring(y, r, spin, alpha):
    out = []
    n = 40
    for i in range(n):
        if i % 5 == 4:
            continue
        a0, a1 = spin + i * 2 * math.pi / n, spin + (i + 0.8) * 2 * math.pi / n
        w = 0.28 if i % 5 == 2 else 0.16
        out.append(([(math.cos(a0) * r, y - w / 2, math.sin(a0) * r), (math.cos(a1) * r, y - w / 2, math.sin(a1) * r),
                     (math.cos(a1) * r, y + w / 2, math.sin(a1) * r), (math.cos(a0) * r, y + w / 2, math.sin(a0) * r)],
                    (255, 226, 140, alpha)))
    return out


def scene(kind, age, w=440, h=620):
    img = Image.new("RGBA", (w, h), (70, 110, 60, 255))
    ImageDraw.Draw(img).rectangle([0, 0, w, h * 0.55], fill=(120, 170, 220, 255))
    px, cx, cy = 34, w / 2, h * 0.86
    q = []
    if kind == "warn":
        p = min(1.0, age / 20)
        q += ground_circle(R * (0.3 + 0.7 * p), math.radians(age * 9), int(120 + 120 * p))
        hh = 40 * p
        q += cylinder(40 - hh, 0.08 + 0.1 * p, hh, (255, 244, 200, int(160 * p)), 12)
    else:
        life = 34
        fade = 1.0 if age < life / 2 else 1 - (age - life / 2) / (life / 2)
        g = min(1.0, age / 3)
        q += cylinder(0, R * 0.35 * g, 48, (255, 255, 244, int(255 * fade)), 20)
        q += cylinder(0, R * 0.7 * g, 48, (255, 220, 110, int(70 * fade)), 24)
        q += cylinder(0, R * 1.05 * g, 48, (255, 200, 80, int(28 * fade)), 28)
        for i in range(3):
            y = (8 + i * 6 - age * 0.5) % 18
            q += rune_ring(y + 0.3, R * (1.25 + 0.15 * i), math.radians(age * (8 if i % 2 == 0 else -8)), int(200 * fade))
        wave = min(1.0, age / (life * 0.6))
        q += quads_ring((0, 0.05, 0), R * (1 + 2.5 * wave), R * (1 + 2.5 * wave) - 0.35, (255, 226, 140, int(220 * (1 - wave))))
        q += ground_circle(R * 1.15, math.radians(age * 4), int(220 * fade))
    base = img.copy()
    ld = ImageDraw.Draw(img, "RGBA")                                       # direto sobre o fundo (mistura certa)
    polys = []
    for pts, c in q:
        sp = [project(p) for p in pts]
        polys.append((sum(p[2] for p in sp) / 4, [(cx + p[0] * px, cy - p[1] * px) for p in sp], c))
    for _, poly, c in sorted(polys, key=lambda t: (-t[0])):
        ld.polygon(poly, fill=c)
    glow = Image.blend(base, img, 1.0).filter(ImageFilter.GaussianBlur(10))   # brilho em volta
    return Image.blend(Image.alpha_composite(img, Image.new("RGBA", img.size, (0, 0, 0, 0))), glow, 0.3)


views = [scene("warn", 10), scene("warn", 19), scene("strike", 6), scene("strike", 22)]
sheet = Image.new("RGBA", (sum(v.width for v in views) + 30, views[0].height), (20, 20, 24, 255))
x = 0
for v in views:
    sheet.paste(v, (x, 0))
    x += v.width + 10
sheet.save(sys.argv[1])
