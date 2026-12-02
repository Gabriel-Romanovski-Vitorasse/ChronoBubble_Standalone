"""Gera o círculo mágico de relógio das magias de Tempo (mostrador + ponteiros) e a prévia.

Saídas:
  textures/effect/clock_circle.png  mostrador sem o anel de engrenagem (dourado em fundo transparente)
  textures/effect/clock_gear.png    só o anel de engrenagem e as runas (gira ao contrário no jogo)
  textures/effect/clock_hands.png   ponteiros (metade esquerda: hora; metade direita: minuto)
  e, com --preview DIR, imagens de prévia.
"""
import math, sys, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageChops

S = 512
C = S / 2
OUT = os.path.join(os.path.dirname(__file__), "../../src/main/resources/assets/chrono_bubble/textures/effect")
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf"
GOLD = (255, 214, 110)
PALE = (255, 244, 205)
ROMAN = ["XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI"]


def ring(d, r, w, col):
    d.ellipse([C - r, C - r, C + r, C + r], outline=col, width=w)


def polar(r, a):
    # a em graus, 0 = topo (12 h), sentido horário
    t = math.radians(a)
    return C + r * math.sin(t), C - r * math.cos(t)


def dial():
    big = Image.new("RGBA", (S * 2, S * 2), (0, 0, 0, 0))   # desenha em 2x e reduz (bordas suaves)
    global C
    C0 = C
    C = S
    d = ImageDraw.Draw(big)
    k = 2
    # anéis externos
    ring(d, 250 * k, 5 * k, GOLD + (255,))
    ring(d, 240 * k, 2 * k, PALE + (230,))
    ring(d, 192 * k, 2 * k, PALE + (230,))
    ring(d, 184 * k, 4 * k, GOLD + (255,))
    # marcas de minuto
    for m in range(60):
        a = m * 6
        hour = m % 5 == 0
        x0, y0 = polar((240 if hour else 240) * k, a)
        x1, y1 = polar((226 if hour else 233) * k, a)
        d.line([x0, y0, x1, y1], fill=(GOLD if hour else PALE) + (255,), width=(4 if hour else 2) * k)
    # numerais romanos, virados para fora (base para o centro)
    font = ImageFont.truetype(FONT, 30 * k)
    for i, txt in enumerate(ROMAN):
        a = i * 30
        tw = d.textbbox((0, 0), txt, font=font)
        w, h = tw[2] - tw[0], tw[3] - tw[1]
        g = Image.new("RGBA", (w + 8 * k, h + 8 * k), (0, 0, 0, 0))
        ImageDraw.Draw(g).text((4 * k - tw[0], 4 * k - tw[1]), txt, font=font, fill=PALE + (255,))
        g = g.rotate(-a, resample=Image.BICUBIC, expand=True)
        x, y = polar(208 * k, a)
        big.alpha_composite(g, (int(x - g.width / 2), int(y - g.height / 2)))
    # anel de engrenagem
    r0, r1, teeth = 150 * k, 162 * k, 36
    pts = []
    for t in range(teeth * 4):
        a = t * 360 / (teeth * 4)
        r = r1 if (t % 4) in (1, 2) else r0
        pts.append(polar(r, a))
    d.polygon(pts, outline=GOLD + (255,), width=3 * k)
    ring(d, 140 * k, 2 * k, PALE + (220,))
    # runas do tempo (glifos simples, inventados) entre 140 e 108
    for i in range(24):
        a = i * 15 + 7.5
        cx, cy = polar(124 * k, a)
        g = Image.new("RGBA", (28 * k, 28 * k), (0, 0, 0, 0))
        gd = ImageDraw.Draw(g)
        m = 14 * k
        kind = i % 4
        col = PALE + (240,)
        if kind == 0:     # ampulheta
            gd.polygon([(m - 7 * k, m - 9 * k), (m + 7 * k, m - 9 * k), (m - 7 * k, m + 9 * k), (m + 7 * k, m + 9 * k)], outline=col, width=2 * k)
        elif kind == 1:   # seta para trás em arco
            gd.arc([m - 8 * k, m - 8 * k, m + 8 * k, m + 8 * k], 200, 520, fill=col, width=2 * k)
            gd.polygon([(m - 9 * k, m - 2 * k), (m - 3 * k, m - 4 * k), (m - 8 * k, m + 4 * k)], fill=col)
        elif kind == 2:   # losango com ponto
            gd.polygon([(m, m - 9 * k), (m + 7 * k, m), (m, m + 9 * k), (m - 7 * k, m)], outline=col, width=2 * k)
            gd.ellipse([m - 2 * k, m - 2 * k, m + 2 * k, m + 2 * k], fill=col)
        else:             # traço com dois círculos
            gd.line([m, m - 9 * k, m, m + 9 * k], fill=col, width=2 * k)
            gd.ellipse([m - 4 * k, m - 9 * k, m + 4 * k, m - 1 * k], outline=col, width=2 * k)
            gd.ellipse([m - 3 * k, m + 3 * k, m + 3 * k, m + 9 * k], outline=col, width=2 * k)
        g = g.rotate(-a, resample=Image.BICUBIC)
        big.alpha_composite(g, (int(cx - g.width / 2), int(cy - g.height / 2)))
    ring(d, 106 * k, 3 * k, GOLD + (255,))
    # estrela de 12 pontas fininha no miolo
    for i in range(12):
        a, b = i * 30, i * 30 + 150
        d.line([*polar(100 * k, a), *polar(100 * k, b)], fill=PALE + (110,), width=2 * k)
    ring(d, 34 * k, 3 * k, GOLD + (255,))
    ring(d, 14 * k, 6 * k, GOLD + (255,))
    C = C0
    return big.resize((S, S), Image.LANCZOS)


def hands():
    W, H = 128, 512
    img = Image.new("RGBA", (W * 2, H), (0, 0, 0, 0))
    for idx, (length, width) in enumerate([(0.55, 22), (0.92, 16)]):
        g = Image.new("RGBA", (W * 2, H * 2), (0, 0, 0, 0))
        d = ImageDraw.Draw(g)
        cx, base = W, H * 2 - 2 * 0           # eixo no pé da imagem (centro do mostrador = base)
        top = base - length * H * 2
        w = width * 2
        # haste em losango alongado
        d.polygon([(cx, top), (cx + w / 2, top + (base - top) * 0.28), (cx + w * 0.18, base - 30),
                   (cx - w * 0.18, base - 30), (cx - w / 2, top + (base - top) * 0.28)], fill=GOLD + (255,))
        d.polygon([(cx, top + 18), (cx + w / 4, top + (base - top) * 0.28), (cx, base - 60),
                   (cx - w / 4, top + (base - top) * 0.28)], fill=PALE + (255,))
        # olho ornamental (anel) perto da ponta
        ey = top + (base - top) * 0.28
        d.ellipse([cx - w * 0.9, ey - w * 0.9, cx + w * 0.9, ey + w * 0.9], outline=GOLD + (255,), width=6)
        # contrapeso
        d.ellipse([cx - 26, base - 52, cx + 26, base], outline=GOLD + (255,), width=8)
        g = g.resize((W, H), Image.LANCZOS)
        img.alpha_composite(g, (idx * W, 0))
    return img


def glow(img, radius, strength):
    a = img.split()[3].filter(ImageFilter.GaussianBlur(radius))
    a = a.point(lambda v: min(255, int(v * strength)))
    g = Image.new("RGBA", img.size, GOLD + (0,))
    g.putalpha(a)
    return g


def lit(img):
    out = glow(img, 10, 1.4)
    out.alpha_composite(glow(img, 3, 1.2))
    out.alpha_composite(img)
    return out


def with_hands(face, hrs, mins, hands_img):
    out = face.copy()
    W, H = 128, 512
    for idx, ang in enumerate([hrs, mins]):
        hand = hands_img.crop((idx * W, 0, idx * W + W, H))
        # coloca o eixo (pé da imagem) no centro
        canvas = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        scale = S / 2 / H
        hand = hand.resize((int(W * scale), int(H * scale)), Image.LANCZOS)
        canvas.alpha_composite(hand, (int(C - hand.width / 2), int(C - hand.height)))
        canvas = canvas.rotate(-ang, center=(C, C), resample=Image.BICUBIC)
        out.alpha_composite(canvas)
    return out


def ground_scene(face, size=(1100, 650), dial_w=760, tint=None):
    W, H = size
    bg = Image.new("RGB", (W, H))
    px = bg.load()
    for y in range(H):
        for x in range(W):
            if y < H * 0.36:
                t = y / (H * 0.36)
                px[x, y] = (int(120 + 50 * t), int(170 + 40 * t), int(235 - 10 * t))
            else:
                t = (y - H * 0.36) / (H * 0.64)
                n = ((x // 22 + y // 22) % 2) * 6 + ((x * 7 + y * 13) % 11)
                px[x, y] = (int(70 + 25 * t + n), int(120 + 30 * t + n), int(45 + 10 * t))
    bg = bg.convert("RGBA")
    # projeta o mostrador no chão (perspectiva simples: achata e afina em cima)
    lit_face = lit(face)
    if tint:
        r, g, b, a = lit_face.split()
        lit_face = Image.merge("RGBA", (r.point(lambda v: v * tint[0] // 255), g.point(lambda v: v * tint[1] // 255),
                                        b.point(lambda v: v * tint[2] // 255), a))
    dh = int(dial_w * 0.34)
    top_w = dial_w * 0.72
    cx, cy = W / 2, H * 0.70
    quad = [(cx - top_w / 2, cy - dh / 2), (cx - dial_w / 2, cy + dh / 2), (cx + dial_w / 2, cy + dh / 2), (cx + top_w / 2, cy - dh / 2)]
    coeffs = find_coeffs(quad, [(0, 0), (0, S), (S, S), (S, 0)])
    proj = lit_face.transform((W, H), Image.PERSPECTIVE, coeffs, Image.BICUBIC)
    bg = Image.alpha_composite(bg, proj)
    # jogador (silhueta em blocos) no centro
    d = ImageDraw.Draw(bg)
    px0 = cx
    feet = cy + 4
    u = 15
    d.rectangle([px0 - u, feet - 6 * u, px0 - 1, feet], fill=(52, 57, 140))
    d.rectangle([px0 + 1, feet - 6 * u, px0 + u, feet], fill=(48, 52, 130))
    d.rectangle([px0 - u, feet - 12 * u, px0 + u, feet - 6 * u], fill=(30, 150, 170))
    d.rectangle([px0 - 2 * u, feet - 12 * u, px0 - u - 1, feet - 6 * u], fill=(190, 140, 110))
    d.rectangle([px0 + u + 1, feet - 12 * u, px0 + 2 * u, feet - 6 * u], fill=(190, 140, 110))
    d.rectangle([px0 - u, feet - 16 * u, px0 + u, feet - 12 * u], fill=(200, 150, 120))
    d.rectangle([px0 - u, feet - 16 * u, px0 + u, feet - 15 * u], fill=(70, 45, 30))
    # partículas douradas subindo
    import random
    random.seed(3)
    for _ in range(70):
        a = random.random() * math.tau
        rr = random.random() ** 0.5 * dial_w / 2
        x = cx + math.cos(a) * rr
        y = cy + math.sin(a) * rr * 0.34 - random.random() * 120
        s = random.choice([2, 3, 4])
        d.rectangle([x, y, x + s, y + s], fill=(255, 225, 130))
    return bg


def find_coeffs(pa, pb):
    import numpy as np
    m = []
    for p1, p2 in zip(pa, pb):
        m.append([p1[0], p1[1], 1, 0, 0, 0, -p2[0] * p1[0], -p2[0] * p1[1]])
        m.append([0, 0, 0, p1[0], p1[1], 1, -p2[1] * p1[0], -p2[1] * p1[1]])
    A = np.array(m, dtype=float)
    B = np.array(pb, dtype=float).reshape(8)
    return np.linalg.solve(A, B).tolist()


if __name__ == "__main__":
    face = dial()
    hd = hands()
    import numpy as np
    arr = np.array(face)
    yy, xx = np.mgrid[0:S, 0:S]
    rr = np.hypot(xx + 0.5 - C, yy + 0.5 - C)
    band = (rr > 103) & (rr < 166)
    outer, gear = arr.copy(), arr.copy()
    outer[band, 3] = 0
    gear[~band, 3] = 0
    Image.fromarray(outer).save(os.path.join(OUT, "clock_circle.png"))
    Image.fromarray(gear).save(os.path.join(OUT, "clock_gear.png"))
    hd.save(os.path.join(OUT, "clock_hands.png"))
    if "--preview" in sys.argv:
        pdir = sys.argv[sys.argv.index("--preview") + 1]
        os.makedirs(pdir, exist_ok=True)
        full = with_hands(face, 300, 60, hd)
        dark = Image.new("RGBA", (S + 40, S + 40), (18, 16, 28, 255))
        dark.alpha_composite(lit(full), (20, 20))
        dark.save(os.path.join(pdir, "clock_flat.png"))
        ground_scene(full).save(os.path.join(pdir, "clock_ground.png"))
