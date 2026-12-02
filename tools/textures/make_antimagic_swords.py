"""As quatro espadas da Antimagia como desenhos em alta resolução (128x128), do jeito das espadas do jogo: o desenho
fica na diagonal (ponta em cima, à direita) e o jogo dá espessura a ele. Desenhadas em pé, grandes, com
contornos suaves, e depois giradas e reduzidas.

Uso (na raiz): python3 tools/textures/make_antimagic_swords.py [--preview ARQUIVO]
  textures/item/demon_slayer_sword.png     Espada Matadora de Demônios
  textures/item/demon_dweller_sword.png    Espada Habitadora de Demônios
  textures/item/demon_destroyer_sword.png  Espada Destruidora de Demônios
  textures/item/demon_slasher_katana.png   Katana Retalhadora de Demônios
"""
import math
import os
import sys
from PIL import Image, ImageDraw, ImageFilter

OUT = "src/main/resources/assets/chrono_bubble/textures/item/%s.png"
W, H = 700, 1500          # tela do desenho em pé (a espada vai de y = 1450, o pomo, até y = 50, a ponta)
CX = W // 2
SIZE = 128
GAP = 28                 # distância da lâmina até a guarda (no desenho em pé; ~3 pixels na textura)
HEAD = "axe"             # topo da Destruidora: "wide" (cabeça redonda mais larga) ou "round" (semicírculo da largura da lâmina)

INK = (14, 13, 17)
BLACK = (30, 29, 34)
BLACK_2 = (44, 43, 50)
BLACK_3 = (64, 63, 72)
SHINE = (104, 102, 114)
GRAY = (150, 151, 158)
GRAY_L = (188, 189, 196)
GRAY_D = (108, 109, 118)
IRON = (48, 47, 54)          # Destruidora: ferro quase negro, no tom da Matadora e da Retalhadora
IRON_L = (64, 63, 72)
IRON_D = (34, 33, 39)
IRON_DD = (22, 21, 26)
BRONZE = (150, 108, 56)
BRONZE_L = (200, 156, 88)
BRONZE_D = (96, 66, 34)
RED = (156, 30, 38)
RED_D = (96, 16, 22)


def canvas():
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)


def bevel(d, left, right, top, bottom, c_left, c_right, c_mid=None, mid_w=0):
    """Lâmina reta com dois lados de tons diferentes (dá a sensação de chanfro)."""
    d.polygon([(left, bottom), (CX, bottom), (CX, top), (left, top)], fill=c_left)
    d.polygon([(CX, bottom), (right, bottom), (right, top), (CX, top)], fill=c_right)
    if c_mid:
        d.rectangle([CX - mid_w, top, CX + mid_w, bottom], fill=c_mid)


def star(d, x, y, r, col):
    """Estrelinha de quatro pontas."""
    t = r * 0.28
    d.polygon([(x, y - r), (x + t, y - t), (x + r, y), (x + t, y + t), (x, y + r), (x - t, y + t), (x - r, y), (x - t, y - t)], fill=col)


# ---------------------------------------------------------------------------------------------------------------
def dweller(blade_only=False):
    """Habitadora: lâmina longa e afilada, negra com sulcos e estrelinhas; guarda de bronze em chifres.
    Com {@code blade_only}, só a lâmina (no jogo, a guarda, o cabo e o pomo são peças 3D)."""
    im, d = canvas()
    top, base = 60, 1080
    half = 78
    # lâmina: lados quase retos que afinam devagar e uma ponta longa
    blade = [(CX - half, base), (CX - half + 10, 380), (CX, top), (CX + half - 10, 380), (CX + half, base)]
    d.polygon(blade, fill=BLACK_2)
    d.polygon([(CX, top), (CX + half - 10, 380), (CX + half, base), (CX, base)], fill=BLACK)
    d.polygon([(CX - 38, base), (CX - 33, 420), (CX, 150), (CX + 33, 420), (CX + 38, base)], fill=INK)
    for off in (-55, 55):                                                       # sulcos que correm até a ponta
        d.line([(CX + off, base - 20), (CX + off * 0.85, 420), (CX, 120)], fill=BLACK_3, width=5)
    d.line([(CX, 170), (CX, base)], fill=SHINE, width=12)        # fio do meio, mais grosso
    star(d, CX, 250, 22, GRAY_L)                                               # a marca perto da ponta
    d.rectangle([CX - 3, 250, CX + 3, 300], fill=GRAY_L)
    for row in range(3):                                                        # seis estrelinhas
        for sx in (-17, 17):
            star(d, CX + sx, 810 + row * 70, 17, GRAY_L)
    if blade_only:
        return im
    # guarda de bronze: chifres que saem para os lados e descem, enrolando para dentro na ponta
    for sgn in (-1, 1):
        ctrl = [(30, 28), (80, 22), (118, 40), (132, 82), (120, 122), (96, 136), (84, 118)]
        pts = []
        for i in range(len(ctrl) - 1):
            (x0, y0), (x1, y1) = ctrl[i], ctrl[i + 1]
            for t in range(6):
                f = t / 6
                pts.append((CX + sgn * (x0 + (x1 - x0) * f), base + y0 + (y1 - y0) * f))
        pts.append((CX + sgn * ctrl[-1][0], base + ctrl[-1][1]))
        d.line(pts, fill=BRONZE, width=34, joint="curve")
        d.line(pts[:-8], fill=BRONZE_L, width=10, joint="curve")
        ex, ey = pts[-1]
        d.ellipse([ex - 18, ey - 18, ex + 18, ey + 18], fill=BRONZE_D)
    d.rounded_rectangle([CX - 52, base, CX + 52, base + 60], radius=16, fill=BRONZE)
    d.ellipse([CX - 20, base + 10, CX + 20, base + 50], fill=BRONZE_D)
    # cabo com anéis e pomo
    d.rectangle([CX - 26, base + 60, CX + 26, 1390], fill=BRONZE_D)
    for y in range(base + 80, 1390, 34):
        d.rectangle([CX - 26, y, CX + 26, y + 10], fill=BRONZE)
    d.ellipse([CX - 40, 1380, CX + 40, 1450], fill=BRONZE)
    d.ellipse([CX - 18, 1398, CX + 18, 1432], fill=BRONZE_L)
    return im


def broad_black(blade_only=False):
    """Destruidora: lâmina longa, larga e negra, que só no alto se abre em dois lóbulos arredondados com a borda de
    cima côncava; um trevo escuro gravado perto do topo e o pé da lâmina rasgado de um lado."""
    import numpy as np
    im, d = canvas()
    base = 1080
    half = 112
    # lado de fora da lâmina: reto até a cabeça. HEAD = "axe": cabeça de machado (um arco de círculo por cima e, das
    # pontas do arco, os lados descem em linha reta até a lâmina); "wide": semicírculo mais largo com concordância
    # curva; "round": semicírculo da largura da lâmina
    left, top = [], []
    if HEAD == "axe":
        # da lâmina, os lados abrem em linha reta até uma ponta de cada lado; das pontas para cima, um domo
        # arredondado (meia elipse larga e baixa), como no desenho de referência
        y_join, ycen, ax, by, theta = 255, 170, 212, 112, math.radians(8)
        ex, ey = ax * math.cos(theta), ycen + by * math.sin(theta)
        R, yc = ax, ycen
    elif HEAD == "wide":
        R, yc, y_join, theta = half + 48, 250, 330, 0.0
    else:
        R, yc, y_join, theta = half, 200, 200, 0.0
    for i in range(61):
        left.append((CX - half, base - i * (base - y_join) / 60))
    if HEAD == "axe":
        left.append((CX - ex, ey))                                    # linha reta da lâmina até a ponta do arco
    elif HEAD == "wide":                                              # concordância côncava da lâmina até a cabeça
        for i in range(1, 21):
            t = i / 20
            left.append((CX - half - (R - half) * (1 - math.cos(t * math.pi / 2)), y_join - (y_join - yc) * math.sin(t * math.pi / 2)))
    if HEAD == "axe":
        for i in range(81):                                           # domo: meia elipse, da ponta esquerda à direita
            t = math.pi + theta - i * (math.pi + 2 * theta) / 80
            top.append((CX + ax * math.cos(t), ycen - by * math.sin(t)))
    else:
        for i in range(81):                                           # arco de cima, da esquerda para a direita
            a = math.pi + theta - i * (math.pi + 2 * theta) / 80
            top.append((CX + R * math.cos(a), yc - R * math.sin(a)))
    right = [(2 * CX - x, y) for x, y in left]
    outline = left + top[1:-1] + right[::-1]
    d.polygon(outline, fill=BLACK)
    # metade direita mais escura (chanfro)
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).polygon(outline, fill=255)
    m = np.array(mask)
    m[:, :CX] = 0
    shade = Image.new("RGBA", (W, H), BLACK_2 + (255,))
    im.paste(shade, (0, 0), Image.fromarray(m))
    d = ImageDraw.Draw(im)
    d.line(top, fill=SHINE, width=7)
    emb = 172 if HEAD == "axe" else yc - (R * 0.15 if HEAD == "wide" else -40)
    d.line([(CX - half + 6, base), (CX - half + 6, 300)], fill=BLACK_3, width=8)    # fio
    # trevo gravado (três folhas e o cabinho), escuro
    for dx, dy in ((0, -34), (-30, 0), (30, 0)):
        d.ellipse([CX + dx - 26, emb + dy - 26, CX + dx + 26, emb + dy + 26], fill=INK)
    d.polygon([(CX - 8, emb + 12), (CX + 8, emb + 12), (CX + 14, emb + 80), (CX - 14, emb + 80)], fill=INK)
    # pé da lâmina rasgado do lado direito (como na foto)
    jag = [(CX + half, base), (CX + half, 880), (CX + 70, 905), (CX + 96, 935), (CX + 40, 960), (CX + 78, 995),
           (CX + 20, 1020), (CX + 46, 1050), (CX, base)]
    d.polygon(jag, fill=INK)
    if blade_only:
        return im
    # guarda em cruz: miolo redondo com um furo, braços em tubo e tampas nas pontas (como na imagem)
    # espiga: um pedaço estreito entre a lâmina e a guarda (uns 3 pixels na textura), para não parecerem grudadas
    gy = base + 62 + GAP
    d.rectangle([CX - 20, base - 4, CX + 20, gy], fill=BLACK_2)
    d.rectangle([CX - 175, gy - 22, CX + 175, gy + 22], fill=BLACK_3)
    for sgn in (-1, 1):
        d.rounded_rectangle([CX + sgn * 175 - 26, gy - 34, CX + sgn * 175 + 26, gy + 34], radius=10, fill=BLACK_2)
    d.ellipse([CX - 62, gy - 62, CX + 62, gy + 62], fill=BLACK_3)
    d.ellipse([CX - 22, gy - 22, CX + 22, gy + 22], fill=(0, 0, 0, 0))
    base = gy
    # cabo longo (duas mãos) e pomo
    d.rectangle([CX - 28, base + 44, CX + 28, 1390], fill=BLACK_2)
    d.rectangle([CX - 28, base + 44, CX - 8, 1390], fill=BLACK_3)
    d.ellipse([CX - 44, 1378, CX + 44, 1452], fill=BLACK_3)
    return im


def giant_cleaver(blade_only=False):
    """Matadora: cutelo enorme cinza, reto, com a ponta em pirâmide inclinada; guarda fina em cruz bem embaixo."""
    im, d = canvas()
    half = 175
    top_side, base = 230, 1060
    # corpo
    d.polygon([(CX - half, base), (CX - half, top_side), (CX, 50), (CX, base)], fill=IRON_L)
    d.polygon([(CX, 50), (CX + half, top_side), (CX + half, base), (CX, base)], fill=IRON)
    d.polygon([(CX + 60, base), (CX + 60, 300), (CX + half, top_side), (CX + half, base)], fill=IRON_D)   # face de trás
    d.line([(CX, 50), (CX, base)], fill=IRON_DD, width=4)
    if blade_only:
        return im
    # guarda em cruz fina, com as pontas viradas
    # espiga: um pedaço estreito entre a lâmina e a guarda (uns 3 pixels na textura), para não parecerem grudadas
    d.rectangle([CX - 16, base - 4, CX + 16, base + GAP + 6], fill=IRON_DD)
    base = base + GAP + 10
    d.rectangle([CX - 230, base - 10, CX + 230, base + 24], fill=IRON_D)
    for s in (-1, 1):
        d.polygon([(CX + s * 230, base - 10), (CX + s * 275, base - 40), (CX + s * 265, base + 30), (CX + s * 230, base + 24)], fill=IRON_D)
    d.ellipse([CX - 34, base - 24, CX + 34, base + 40], fill=IRON_D)
    # cabo longo e fino
    d.rectangle([CX - 18, base + 24, CX + 18, 1400], fill=IRON_DD)
    d.rectangle([CX - 18, base + 24, CX - 4, 1400], fill=IRON_D)
    d.polygon([(CX - 30, 1400), (CX + 30, 1400), (CX, 1455)], fill=IRON_D)
    return im


def slasher(blade_only=False):
    """Retalhadora: katana negra, fina e levemente curva; tsuba pequena e cabo com trama vermelha."""
    im, d = canvas()
    base = 1000
    # lâmina curva: o dorso e o fio seguem uma curva suave para a direita perto da ponta
    pts_back, pts_edge = [], []
    for i in range(41):
        t = i / 40
        y = base - t * 930
        bend = 70 * t * t
        pts_back.append((CX - 22 + bend, y))
        pts_edge.append((CX + 22 + bend - 18 * t, y))
    tip = (CX + 70 + 10, base - 950)
    d.polygon(pts_back + [tip] + pts_edge[::-1], fill=BLACK)
    d.line(pts_edge + [tip], fill=BLACK_3, width=8)                 # fio claro
    d.line([(x + 8, y) for x, y in pts_back[:36]], fill=INK, width=6)
    if blade_only:
        return im
    # habaki e tsuba
    d.rectangle([CX - 28, base, CX + 28, base + 26], fill=BRONZE)
    d.ellipse([CX - 62, base + 22, CX + 62, base + 56], fill=INK)
    # cabo com trama em losangos vermelhos
    top_h, bot_h = base + 56, 1410
    d.rectangle([CX - 30, top_h, CX + 30, bot_h], fill=INK)
    for y in range(top_h + 6, bot_h - 20, 44):
        d.polygon([(CX - 26, y), (CX, y + 20), (CX + 26, y), (CX + 26, y + 10), (CX, y + 30), (CX - 26, y + 10)], fill=RED)
        d.polygon([(CX - 6, y + 22), (CX, y + 30), (CX + 6, y + 22), (CX, y + 14)], fill=RED_D)
    d.rounded_rectangle([CX - 34, bot_h, CX + 34, 1450], radius=8, fill=BLACK_2)
    return im


def finish(im):
    """Gira para a diagonal (ponta em cima, à direita), reduz para 128x128 e deixa a borda dura (sem meio-transparente)."""
    box = im.getbbox()
    im = im.crop(box)
    im = im.rotate(-45, resample=Image.BICUBIC, expand=True)
    side = max(im.size)
    sq = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    sq.alpha_composite(im, ((side - im.width) // 2, (side - im.height) // 2))
    small = sq.resize((SIZE, SIZE), Image.LANCZOS)
    a = small.split()[3].point(lambda v: 255 if v > 110 else 0)
    small.putalpha(a)
    # contorno escuro de 1 pixel, como nas espadas do jogo
    edge = a.filter(ImageFilter.MaxFilter(3))
    out = Image.new("RGBA", small.size, INK + (0,))
    out.putalpha(edge)
    out.alpha_composite(small)
    return out


SWORDS = [
    ("demon_dweller_sword", dweller, "Espada Habitadora"),
    ("demon_destroyer_sword", broad_black, "Espada Destruidora"),
    ("demon_slasher_katana", slasher, "Katana Retalhadora"),
    ("demon_slayer_sword", giant_cleaver, "Espada Matadora"),
]

if __name__ == "__main__":
    made = []
    for name, fn, label in SWORDS:
        tall = fn()
        tex = finish(tall)
        tex.save(OUT % name)
        made.append((tall, tex, label))
    if "--preview" in sys.argv:
        from PIL import ImageFont
        f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 20)
        cw, ch = 260, 640
        sheet = Image.new("RGBA", (cw * 4, ch + 300), (205, 205, 210, 255))
        d = ImageDraw.Draw(sheet)
        for i, (tall, tex, label) in enumerate(made):
            t = tall.crop(tall.getbbox())
            sc = min((cw - 40) / t.width, (ch - 70) / t.height)
            t = t.resize((int(t.width * sc), int(t.height * sc)), Image.LANCZOS)
            sheet.alpha_composite(t, (i * cw + (cw - t.width) // 2, 50))
            d.text((i * cw + cw // 2, 14), label, font=f, fill=(30, 30, 30), anchor="ma")
            # a textura do jogo (128x128) ampliada 2x, na diagonal
            big = tex.resize((256, 256), Image.NEAREST)
            sheet.alpha_composite(big, (i * cw + 2, ch + 30))
        d.text((10, ch + 8), "Texturas do jogo (128x128, ampliadas), na diagonal como as espadas do Minecraft:", font=f, fill=(30, 30, 30))
        # tamanho na mão (em blocos), ao lado do Steve (2 blocos)
        LEN = {"Espada Habitadora": 1.7, "Espada Destruidora": 2.0, "Katana Retalhadora": 1.8, "Espada Matadora": 3.2}
        px = 150                                   # pixels por bloco
        cmp_ = Image.new("RGBA", (1040, int(3.4 * px) + 60), (205, 205, 210, 255))
        dc = ImageDraw.Draw(cmp_)
        dc.text((10, 8), "Tamanho na mão, ao lado do Steve (2 blocos):", font=f, fill=(30, 30, 30))
        ground = cmp_.height - 20
        sx = 60                                    # Steve em blocos simples
        u = px / 16
        for (x0, y0, x1, y1, c) in [(0, 0, 8, 12, (60, 60, 150)), (0, 12, 8, 24, (60, 170, 190)), (-4, 12, 0, 24, (60, 170, 190)),
                                    (8, 12, 12, 24, (60, 170, 190)), (0, 24, 8, 32, (200, 150, 110)), (0, 30, 8, 32, (70, 45, 30))]:
            dc.rectangle([sx + 4 * u + x0 * u, ground - y1 * u, sx + 4 * u + x1 * u, ground - y0 * u], fill=c)
        x = 260
        for tall, tex, label in made:
            t = tall.crop(tall.getbbox())
            h = int(LEN[label] * px)
            t = t.resize((max(1, int(t.width * h / t.height)), h), Image.LANCZOS)
            cmp_.alpha_composite(t, (x, ground - h))
            dc.text((x + t.width // 2, ground - h - 26), "%.1f" % LEN[label], font=f, fill=(30, 30, 30), anchor="ma")
            x += t.width + 90
        full = Image.new("RGBA", (sheet.width, sheet.height + cmp_.height), (205, 205, 210, 255))
        full.alpha_composite(sheet, (0, 0))
        full.alpha_composite(cmp_, (0, sheet.height))
        full.save(sys.argv[sys.argv.index("--preview") + 1])

