"""Prévia do Terço do Céu (antes de entrar no jogo).

Uso (na raiz): python3 tools/previews/spatial_third_preview.py SAIDA.png
Seis quadros: a entidade se montando, de pé, vista de cima, o orbe do Apagar o Mundo voando, o clarão com a esfera
roxa e os anéis se partindo. Mesmas cores do ClientSpatialFx e mesma linha do tempo do ThirdTimeline.
"""
import math
import random
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

CYAN, WHITE, GLASS, PURPLE, VOID = (127, 232, 255), (240, 252, 255), (190, 236, 255), (150, 80, 230), (24, 10, 40)
W, H = 380, 300
CORE_Y = 7.0


def make_proj(top=False):
    if top:
        return lambda p: (190 + p[0] * 11 + p[2] * 3, 150 + p[2] * 9 - p[1] * 1.5)
    return lambda p: (190 + p[0] * 13 + p[2] * 5, 262 - p[1] * 15 - p[2] * 4)


def smooth(k):
    k = max(0.0, min(1.0, k))
    return k * k * (3 - 2 * k)


def bg(proj, area=12):
    im = Image.new("RGBA", (W, H), (40, 46, 66, 255))
    d = ImageDraw.Draw(im)
    pts = [proj((area * 1.4 * math.cos(a * math.pi / 2 + math.pi / 4), 0, area * 1.4 * math.sin(a * math.pi / 2 + math.pi / 4))) for a in range(4)]
    d.polygon(pts, fill=(60, 80, 56, 255))
    return im


def glow(im, layer, color, radius=6, strength=1.2):
    a = layer.split()[3].filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", im.size, color + (0,))
    g.putalpha(a.point(lambda v: int(min(255, v * strength))))
    return Image.alpha_composite(Image.alpha_composite(im, g), layer)


def rot(v, ax, ang):
    x, y, z = v
    c, s = math.cos(ang), math.sin(ang)
    if ax == 0: return (x, y * c - z * s, y * s + z * c)
    if ax == 1: return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def ring_plates(r, tilt_ax, tilt, spin, n=14):
    out = []
    for i in range(n):
        a = 2 * math.pi * i / n + spin
        p = (r * math.cos(a), 0, r * math.sin(a))
        p = rot(p, tilt_ax, tilt)
        out.append((p, a))
    return out


def plate(ld, proj, c, size, fill, edge):
    pts = [proj((c[0] + dx * size, c[1] + dy * size, c[2])) for dx, dy in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
    ld.polygon(pts, fill=fill, outline=edge)


def cube(ld, proj, c, h, fill, edge):
    v = [(c[0] + (h if i & 1 else -h), c[1] + (h if i & 2 else -h), c[2] + (h if i & 4 else -h)) for i in range(8)]
    for f in ((0, 1, 3, 2), (4, 5, 7, 6), (0, 2, 6, 4), (1, 3, 7, 5), (2, 3, 7, 6)):
        ld.polygon([proj(v[i]) for i in f], fill=fill, outline=edge)


def entity(proj, age, alpha=1.0, broken=0.0, area_ring=True):
    im = bg(proj)
    layer = Image.new("RGBA", im.size, (0, 0, 0, 0)); ld = ImageDraw.Draw(layer)
    k = smooth(age / 20.0)
    a = lambda v: int(v * alpha)
    if area_ring:                                                    # contorno da área no chão
        pts = [proj((12 * math.cos(t / 48 * 2 * math.pi), 0.02, 12 * math.sin(t / 48 * 2 * math.pi))) for t in range(49)]
        ld.line(pts, fill=CYAN + (a(150),), width=1)
    top = proj((0, CORE_Y * 2 * k + 0.1, 0)); bot = proj((0, 0, 0))   # coluna de luz
    ld.line([bot, top], fill=WHITE + (a(200),), width=3)
    ld.line([bot, top], fill=CYAN + (a(90),), width=9)
    core = (0, CORE_Y, 0)
    for ri, (r, ax, tilt) in enumerate(((3.5, 0, 0.55), (5.0, 2, -0.6), (6.5, 0, -0.2))):
        if broken == 0:                                              # o aro fino de cada anel
            pts = []
            for t in range(65):
                q = rot((r * k * math.cos(t / 64 * 2 * math.pi), 0, r * k * math.sin(t / 64 * 2 * math.pi)), ax, tilt)
                pts.append(proj((q[0] + core[0], q[1] + core[1], q[2] + core[2])))
            ld.line(pts, fill=WHITE + (a(200),), width=2)
        for p, ang in ring_plates(r * k, ax, tilt, age * 0.03 * (1 if ri % 2 == 0 else -1) + ri, n=10 + ri * 2):
            c = (p[0] + core[0], p[1] + core[1], p[2] + core[2])
            if broken > 0:
                rnd = random.Random(int(ang * 1000))
                c = (c[0] * (1 + broken * 0.8) + rnd.gauss(0, broken), c[1] - broken * broken * 4 + rnd.gauss(0, broken), c[2] * (1 + broken * 0.8))
            plate(ld, proj, c, 0.45, GLASS + (a(60 * (1 - broken)),), CYAN + (a(220 * (1 - broken * 0.7)),))
    rnd = random.Random(2)                                           # coroa de cubos se montando de baixo para cima
    for i in range(16):
        ang = 2 * math.pi * i / 16
        goal = (1.6 * math.cos(ang), CORE_Y + 4.6 + 0.5 * math.sin(ang * 3), 1.6 * math.sin(ang))
        start = (goal[0] * 4, 0, goal[2] * 4)
        kk = smooth(age / 20.0 * 1.3 - i * 0.02)
        c = tuple(start[j] + (goal[j] - start[j]) * kk for j in range(3))
        if broken > 0:
            c = (c[0] * (1 + broken), c[1] - broken * broken * 6, c[2] * (1 + broken))
        cube(ld, proj, c, 0.35, GLASS + (a(110 * (1 - broken)),), WHITE + (a(230 * (1 - broken * 0.6)),))
    if broken == 0:
        p = proj(core); rc = 18 * k
        ld.ellipse([p[0] - rc * 1.2, p[1] - rc * 1.2, p[0] + rc * 1.2, p[1] + rc * 1.2], fill=WHITE + (a(255),))
        ld.ellipse([p[0] - rc, p[1] - rc, p[0] + rc, p[1] + rc], fill=PURPLE + (a(255),))
        ld.ellipse([p[0] - rc * 0.6, p[1] - rc * 0.6, p[0] + rc * 0.6, p[1] + rc * 0.6], fill=VOID + (a(255),))
    return im, layer, ld


def mage(d, proj, x, z):
    d.polygon([proj((x - 0.3, 0, z)), proj((x + 0.3, 0, z)), proj((x + 0.3, 1.5, z)), proj((x - 0.3, 1.5, z))], fill=(60, 60, 140, 255))
    c = proj((x, 1.75, z)); d.ellipse([c[0] - 6, c[1] - 6, c[0] + 6, c[1] + 6], fill=(210, 170, 140, 255))


def frame(kind):
    proj = make_proj(kind == "top")
    if kind == "assemble":
        im, layer, ld = entity(proj, 9)
    elif kind in ("standing", "top"):
        im, layer, ld = entity(proj, 40)
    elif kind == "orb":
        im, layer, ld = entity(proj, 60)
        s, e = (-9, 1.4, -3), (0, CORE_Y, 0)
        k = 0.62 ** 2
        for j in range(8):                                           # rastro
            kk = max(0, k - j * 0.04)
            p = proj(tuple(s[i] + (e[i] - s[i]) * kk for i in range(3)))
            r = 6 - j * 0.6
            ld.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=PURPLE + (int(220 - j * 25),))
        p = proj(tuple(s[i] + (e[i] - s[i]) * k for i in range(3)))
        ld.ellipse([p[0] - 4, p[1] - 4, p[0] + 4, p[1] + 4], fill=WHITE + (255,))
    elif kind == "flash":
        im, layer, ld = entity(proj, 70, alpha=0.5)
        p = proj((0, CORE_Y, 0)); r = 7.0 * 13
        ld.ellipse([p[0] - r, p[1] - r * 0.9, p[0] + r, p[1] + r * 0.9], fill=PURPLE + (150,), outline=WHITE + (255,), width=3)
        ld.ellipse([p[0] - r * 0.7, p[1] - r * 0.63, p[0] + r * 0.7, p[1] + r * 0.63], fill=VOID + (230,))
    else:
        im, layer, ld = entity(proj, 80, broken=0.6, area_ring=False)
    d = ImageDraw.Draw(im)
    if kind != "top":
        mage(d, proj, -9, -3)
    return glow(im, layer, PURPLE if kind in ("flash", "orb") else CYAN, 7, 1.1)


def main(out):
    frames = [("Montando (0,5 s)", frame("assemble")), ("De pé (30 s, área de 12)", frame("standing")),
              ("Vista de cima", frame("top")), ("Apagar o Mundo: o orbe voa", frame("orb")),
              ("Clarão e a esfera roxa", frame("flash")), ("Os anéis se partem", frame("shatter"))]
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
    main(sys.argv[1] if len(sys.argv) > 1 else "spatial_third_preview.png")
