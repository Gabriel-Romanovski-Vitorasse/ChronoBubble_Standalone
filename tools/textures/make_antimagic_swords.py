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

INK = (14, 13, 17)
BLACK = (30, 29, 34)
BLACK_2 = (44, 43, 50)
BLACK_3 = (64, 63, 72)
SHINE = (104, 102, 114)
GRAY = (150, 151, 158)
GRAY_L = (188, 189, 196)
GRAY_D = (108, 109, 118)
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
def dweller():
    """Habitadora: lâmina longa e afilada, cinza com faixa negra no meio, estrelinhas; guarda de bronze em chifres."""
    im, d = canvas()
    top, base = 60, 1080
    half = 62
    # lâmina: lados quase retos que afinam devagar e uma ponta longa
    blade = [(CX - half, base), (CX - half + 10, 380), (CX, top), (CX + half - 10, 380), (CX + half, base)]
    d.polygon(blade, fill=GRAY)
    d.polygon([(CX, top), (CX + half - 10, 380), (CX + half, base), (CX, base)], fill=GRAY_D)
    # faixa negra do meio (o "miolo" da lâmina), afinando até perto da ponta
    d.polygon([(CX - 30, base), (CX - 26, 420), (CX, 150), (CX + 26, 420), (CX + 30, base)], fill=INK)
    d.line([(CX, 170), (CX, base)], fill=BLACK_3, width=6)                     # sulco
    star(d, CX, 250, 22, GRAY_L)                                               # a marca perto da ponta
    d.rectangle([CX - 3, 250, CX + 3, 300], fill=GRAY_L)
    for row in range(3):                                                        # seis estrelinhas
        for sx in (-14, 14):
            star(d, CX + sx, 810 + row * 70, 17, GRAY_L)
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


def slayer():
    """Matadora: lâmina larga e negra que se abre no topo em ombros arredondados, com um furo em cruz; base rasgada."""
    im, d = canvas()
    top, base = 70, 1060
    half = 135
    # corpo da lâmina
    d.polygon([(CX - half, base), (CX - half, 340), (CX + half, 340), (CX + half, base)], fill=BLACK)
    d.polygon([(CX, 340), (CX + half, 340), (CX + half, base), (CX, base)], fill=BLACK_2)
    # topo: abre em ombros arredondados e termina numa borda levemente côncava
    d.polygon([(CX - half, 360), (CX - 205, 190), (CX - 210, 110), (CX - 120, 92), (CX, 112), (CX + 120, 92),
               (CX + 210, 110), (CX + 205, 190), (CX + half, 360)], fill=BLACK)
    d.ellipse([CX - 230, 70, CX - 150, 200], fill=BLACK)
    d.ellipse([CX + 150, 70, CX + 230, 200], fill=BLACK)
    d.polygon([(CX, 112), (CX + 120, 92), (CX + 210, 110), (CX + 205, 190), (CX + half, 360), (CX, 360)], fill=BLACK_2)
    d.line([(CX - 210, 112), (CX - 120, 94), (CX, 114), (CX + 120, 94), (CX + 210, 112)], fill=SHINE, width=8)
    d.line([(CX - half + 6, 360), (CX - half + 6, base)], fill=BLACK_3, width=8)     # fio
    # furo em cruz com cabeça redonda (a "fechadura")
    hole = Image.new("L", (W, H), 0)
    hd = ImageDraw.Draw(hole)
    hd.ellipse([CX - 30, 180, CX + 30, 240], fill=255)
    hd.rectangle([CX - 13, 200, CX + 13, 380], fill=255)
    hd.rectangle([CX - 55, 262, CX + 55, 288], fill=255)
    im.putalpha(Image.fromarray(__import__("numpy").minimum(__import__("numpy").array(im.split()[3]),
                                                            255 - __import__("numpy").array(hole))))
    d = ImageDraw.Draw(im)
    # base rasgada (dentes irregulares no pé da lâmina, como na foto)
    jag = [(CX - half, base), (CX - half, 900), (CX - 100, 930), (CX - 120, 960), (CX - 70, 985), (CX - 95, 1020),
           (CX - 40, 1035), (CX - 30, base)]
    d.polygon(jag, fill=INK)
    jag2 = [(CX + half, base), (CX + half, 940), (CX + 110, 975), (CX + 125, 1010), (CX + 80, 1030), (CX + 40, base)]
    d.polygon(jag2, fill=INK)
    # guarda reta com pontas arredondadas
    d.rounded_rectangle([CX - 175, base, CX + 175, base + 52], radius=20, fill=BLACK_3)
    d.ellipse([CX - 205, base - 10, CX - 150, base + 62], fill=BLACK_2)
    d.ellipse([CX + 150, base - 10, CX + 205, base + 62], fill=BLACK_2)
    # cabo e pomo
    d.rectangle([CX - 30, base + 52, CX + 30, 1380], fill=BLACK_2)
    d.rectangle([CX - 30, base + 52, CX - 8, 1380], fill=BLACK_3)
    d.rounded_rectangle([CX - 45, 1370, CX + 45, 1450], radius=14, fill=BLACK_3)
    return im


def destroyer():
    """Destruidora: cutelo enorme cinza, reto, com a ponta em pirâmide inclinada; guarda fina em cruz bem embaixo."""
    im, d = canvas()
    half = 175
    top_side, base = 230, 1060
    # corpo
    d.polygon([(CX - half, base), (CX - half, top_side), (CX, 50), (CX, base)], fill=GRAY_L)
    d.polygon([(CX, 50), (CX + half, top_side), (CX + half, base), (CX, base)], fill=GRAY)
    d.polygon([(CX + 60, base), (CX + 60, 300), (CX + half, top_side), (CX + half, base)], fill=GRAY_D)   # face de trás
    d.line([(CX, 50), (CX, base)], fill=GRAY_D, width=4)
    # guarda em cruz fina, com as pontas viradas
    d.rectangle([CX - 230, base - 10, CX + 230, base + 24], fill=GRAY_D)
    for s in (-1, 1):
        d.polygon([(CX + s * 230, base - 10), (CX + s * 275, base - 40), (CX + s * 265, base + 30), (CX + s * 230, base + 24)], fill=GRAY_D)
    d.ellipse([CX - 34, base - 24, CX + 34, base + 40], fill=GRAY_D)
    # cabo longo e fino
    d.rectangle([CX - 18, base + 24, CX + 18, 1400], fill=(92, 92, 100))
    d.rectangle([CX - 18, base + 24, CX - 4, 1400], fill=(120, 120, 128))
    d.polygon([(CX - 30, 1400), (CX + 30, 1400), (CX, 1455)], fill=GRAY_D)
    return im


def slasher():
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
    ("demon_slayer_sword", slayer, "Espada Matadora"),
    ("demon_slasher_katana", slasher, "Katana Retalhadora"),
    ("demon_destroyer_sword", destroyer, "Espada Destruidora"),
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
        sheet.save(sys.argv[sys.argv.index("--preview") + 1])
