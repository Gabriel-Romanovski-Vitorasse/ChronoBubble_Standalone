"""Prévia do Sacrifício do Cubo (antes de entrar no jogo).

Uso (na raiz): python3 tools/previews/spatial_cube_preview.py SAIDA.png
Oito quadros em perspectiva: o poliedro 3×3×15 (tensão começando e terminando, estalo com a caixa de vidro e a
moldura de dentro, o vazio, o fechamento da ponta para a mão), o cubo grande, a prisão de vidro e ela se partindo.
Mesmas cores do ClientSpatialFx e mesma linha do tempo do CubeTimeline.
"""
import math
import random
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

CYAN, WHITE, GLASS, PURPLE, VOID = (127, 232, 255), (240, 252, 255), (190, 236, 255), (150, 80, 230), (24, 10, 40)
W, H = 360, 240


def proj(p):
    """Vista oblíqua de lado: z vai para a direita, y para cima e x (profundidade) para o fundo."""
    return (40 + p[2] * 19 + p[0] * 8, 185 - p[1] * 21 - p[0] * 6)


def bg():
    im = Image.new("RGBA", (W, H), (52, 60, 80, 255))
    d = ImageDraw.Draw(im)
    d.polygon([proj((-4, 0, -2)), proj((-4, 0, 18)), proj((5, 0, 18)), proj((5, 0, -2))], fill=(64, 84, 58, 255))
    for gx in range(-4, 6):                                      # chão quadriculado (blocos)
        d.line([proj((gx, 0, -2)), proj((gx, 0, 18))], fill=(76, 98, 66, 255))
    for gz in range(-2, 19):
        d.line([proj((-4, 0, gz)), proj((5, 0, gz))], fill=(76, 98, 66, 255))
    return im


def glow(im, layer, color, radius=7, strength=1.0):
    a = layer.split()[3].filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", im.size, color + (0,))
    g.putalpha(a.point(lambda v: int(min(255, v * strength))))
    return Image.alpha_composite(Image.alpha_composite(im, g), layer)


def mage(d):
    d.polygon([proj((-0.3, 0, 0)), proj((0.3, 0, 0)), proj((0.3, 1.5, 0)), proj((-0.3, 1.5, 0))], fill=(60, 60, 140, 255))
    c = proj((0, 1.75, 0))
    d.ellipse([c[0] - 9, c[1] - 9, c[0] + 9, c[1] + 9], fill=(210, 170, 140, 255))


def box_corners(o, l, w, h):
    """Caixa ao longo de +z: começa em o, comprimento l, largura w (x), altura h (y), seção centrada."""
    xs, ys, zs = (o[0] - w / 2, o[0] + w / 2), (o[1] - h / 2, o[1] + h / 2), (o[2], o[2] + l)
    return [(xs[i & 1], ys[(i >> 1) & 1], zs[(i >> 2) & 1]) for i in range(8)]


EDGES = [(0, 1), (2, 3), (4, 5), (6, 7), (0, 2), (1, 3), (4, 6), (5, 7), (0, 4), (1, 5), (2, 6), (3, 7)]
FACES = [(0, 1, 3, 2), (4, 5, 7, 6), (0, 1, 5, 4), (2, 3, 7, 6), (0, 2, 6, 4), (1, 3, 7, 5)]


def draw_box(d, v, face=None, edge=None, ew=2, grow=1.0):
    if face:
        for f in FACES:
            d.polygon([proj(v[i]) for i in f], fill=face)
    if edge:
        for a, b in EDGES:
            pa, pb = v[a], v[b]
            pb = tuple(pa[k] + (pb[k] - pa[k]) * grow for k in range(3))
            d.line([proj(pa), proj(pb)], fill=edge, width=ew)


def ring(d, c, r, col, w=2):
    pts = [proj((c[0] + math.cos(a) * r, c[1] + math.sin(a) * r, c[2])) for a in [i / 32 * math.pi * 2 for i in range(33)]]
    d.line(pts, fill=col, width=w)


def shards(d, c, spread, alpha, seed=3):
    r = random.Random(seed)
    for i in range(10):
        p = (c[0] + r.uniform(-1, 1) * spread, c[1] + r.uniform(-0.5, 1) * spread, c[2] + r.uniform(-1, 1) * spread)
        q = proj(p)
        s, a = r.uniform(3, 7), r.uniform(0, 6)
        pts = [(q[0] + math.cos(a + k * 2.1) * s, q[1] + math.sin(a + k * 2.1) * s) for k in range(3)]
        d.polygon(pts, fill=GLASS + (int(alpha * 0.7),), outline=WHITE + (int(alpha),))


O = (0, 1.6, 1.0)                                            # olho + direção × 1


def tension(k):
    im = bg()
    d0 = ImageDraw.Draw(im)
    mage(d0)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    grow = min(1.0, k / 0.8)
    draw_box(d, box_corners(O, 15, 3, 3), edge=WHITE + (int(140 + 110 * k),), ew=1, grow=grow)
    ring(d, (0, 1.5, 0.6), 0.4 + k * 0.6, WHITE + (int(220 * (1 - k * 0.5)),), 2)   # anel de choque na mão
    for c in box_corners(O, 15 * grow, 3, 3)[:4]:
        q = proj(c)
        s, a = 5, k * 4
        pts = [(q[0] + math.cos(a + j * math.pi / 2) * s, q[1] + math.sin(a + j * math.pi / 2) * s) for j in range(4)]
        d.line(pts + [pts[0]], fill=CYAN + (220,), width=1)
    return glow(im, layer, CYAN, 5, 0.9)


def snap(t):
    """t em ticks desde o estalo (SNAP=2, HOLD_END=10, COLLAPSE_END=18, TOTAL=26)."""
    im = bg()
    d0 = ImageDraw.Draw(im)
    mage(d0)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    collapse = max(0.0, min(1.0, (t - 10) / 8))
    length = 15 * (1 - collapse)
    if length > 0.05:
        v = box_corners(O, length, 3, 3)
        inner = box_corners((O[0], O[1], O[2] + 0.3), max(0.01, length - 0.6), 2.2, 2.2)
        if t < 5:                                                # vidro claro
            draw_box(d, v, face=GLASS + (60,), edge=WHITE + (255,), ew=3)
            draw_box(d, inner, edge=CYAN + (220,), ew=2)
        else:                                                    # o vazio dentro, borda serrilhada
            draw_box(d, v, face=CYAN + (40,), edge=WHITE + (240,), ew=2)
            r = random.Random(int(t))
            for f in FACES[2:]:
                pts = [proj(inner[i]) for i in f]
                cx = sum(p[0] for p in pts) / 4
                cy = sum(p[1] for p in pts) / 4
                jag = [(p[0] + (cx - p[0]) * r.uniform(0.0, 0.12), p[1] + (cy - p[1]) * r.uniform(0.0, 0.12)) for p in pts]
                d.polygon(jag, fill=VOID + (235,))
            draw_box(d, inner, edge=PURPLE + (255,), ew=2)
    flash = max(0.0, 1 - t / 4)
    if flash > 0:
        draw_box(d, box_corners(O, 15, 3.4, 3.4), edge=WHITE + (int(255 * flash),), ew=6)
    sh = max(0.0, 1 - (t - 2) / 24)
    if sh > 0 and t >= 2:
        shards(d, (0, 1.6, 8), 2 + t * 0.25, 255 * sh)
    return glow(im, layer, CYAN, 9, 1.0)


def big_cube():
    im = bg()
    d0 = ImageDraw.Draw(im)
    mage(d0)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    v = box_corners((0, 2.5, 8), 5, 5, 5)
    inner = box_corners((0, 2.5, 8.4), 4.2, 4.2, 4.2)
    draw_box(d, v, face=CYAN + (35,), edge=WHITE + (255,), ew=3)
    for f in FACES:
        d.polygon([proj(inner[i]) for i in f], fill=VOID + (120,))
    draw_box(d, inner, edge=PURPLE + (255,), ew=2)
    shards(d, (0, 2.5, 10.5), 3, 220, 7)
    return glow(im, layer, CYAN, 10, 1.0)


def prison(breaking=0.0):
    im = bg()
    d0 = ImageDraw.Draw(im)
    mage(d0)
    c = (0.5, 0, 9)
    d0.polygon([proj((c[0] - 0.3, 0, c[2])), proj((c[0] + 0.3, 0, c[2])), proj((c[0] + 0.3, 1.9, c[2])), proj((c[0] - 0.3, 1.9, c[2]))],
               fill=(70, 120, 70, 255))
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    lo, hi = (c[0] - 0.9, 0, c[2] - 0.9), (c[0] + 0.9, 2.3, c[2] + 0.9)
    v = [(lo[0] if i & 1 == 0 else hi[0], lo[1] if i & 2 == 0 else hi[1], lo[2] if i & 4 == 0 else hi[2]) for i in range(8)]
    if breaking <= 0:
        draw_box(d, v, face=GLASS + (45,), edge=WHITE + (255,), ew=2)
        for k in range(1, 4):                                     # grade quadriculada nas faces
            x = lo[0] + (hi[0] - lo[0]) * k / 4
            y = lo[1] + (hi[1] - lo[1]) * k / 4
            d.line([proj((x, lo[1], lo[2])), proj((x, hi[1], lo[2]))], fill=CYAN + (150,), width=1)
            d.line([proj((lo[0], y, lo[2])), proj((hi[0], y, lo[2]))], fill=CYAN + (150,), width=1)
            d.line([proj((lo[0], lo[1], lo[2] + (hi[2] - lo[2]) * k / 4)), proj((lo[0], hi[1], lo[2] + (hi[2] - lo[2]) * k / 4))], fill=CYAN + (150,), width=1)
            d.line([proj((lo[0], y, lo[2])), proj((lo[0], y, hi[2]))], fill=CYAN + (150,), width=1)
    else:
        r = random.Random(5)
        for i in range(14):                                       # placas caindo
            p = (r.uniform(lo[0], hi[0]), r.uniform(lo[1], hi[1]) - breaking * r.uniform(0.5, 1.5), r.uniform(lo[2], hi[2]))
            q = proj(p)
            s, a = r.uniform(6, 11), r.uniform(0, 6) + breaking * 3
            pts = [(q[0] + math.cos(a + j * math.pi / 2) * s, q[1] + math.sin(a + j * math.pi / 2) * s * 0.7) for j in range(4)]
            d.polygon(pts, fill=GLASS + (int(120 * (1 - breaking * 0.5)),), outline=WHITE + (int(230 * (1 - breaking * 0.5)),))
    return glow(im, layer, CYAN, 6, 0.9)


def main(out):
    frames = [("1. tensão (início)", tension(0.35)), ("2. tensão (fim)", tension(0.95)), ("3. estalo + dano", snap(1)),
              ("4. o vazio dentro", snap(8)), ("5. fechando (ponta→mão)", snap(14)), ("6. cubo grande (Alt)", big_cube()),
              ("7. prisão (Shift)", prison()), ("8. prisão se partindo", prison(0.6))]
    sheet = Image.new("RGBA", (W * 4 + 50, (H + 28) * 2 + 10), (24, 26, 30, 255))
    d = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 16)
    except OSError:
        font = ImageFont.load_default()
    for i, (name, im) in enumerate(frames):
        x, y = 10 + (i % 4) * (W + 10), 10 + (i // 4) * (H + 28)
        sheet.paste(im, (x, y + 22))
        d.text((x, y), name, fill=(220, 240, 255, 255), font=font)
    sheet.convert("RGB").save(out)


if __name__ == "__main__":
    main(sys.argv[1])
