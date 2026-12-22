"""Texturas dos blocos da Masmorra Arcana (16x16, pixel a pixel, desenho nosso).

Uso (na raiz do repositório): python3 tools/textures/make_dungeon_blocks.py [--preview ARQUIVO] [--save]
  sealed_wall                       Parede Selada: pedra negra com a fenda do Vazio presa por três runas
  seal_pedestal_{side,top,top_lit}  Pedestal do Selo, com o encaixe da pedra
  arcane_door, arcane_door_keyhole  Porta Arcana do cofre
  order_bookshelf, _searched        Estante da Ordem (os livros têm um olho; revistada, fica vazia)
  guardian_rune, _spent             Runa do Guardião no chão
"""
import math
import random
import sys

from PIL import Image, ImageDraw, ImageFont

OUT = "src/main/resources/assets/chrono_bubble/textures/block/%s.png"
SEALS = {"sentinel": (110, 200, 255), "wraith": (190, 120, 255), "mage": (255, 110, 90)}


def noise(seed, tones):
    r = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), r.choice(tones) + (255,))
    return im


def dots(im, pts, c):
    for x, y in pts:
        im.putpixel((x, y), c + (255,))


BLACK = [(38, 33, 44), (44, 38, 51), (33, 28, 39)]
SLATE = [(74, 74, 84), (82, 82, 92), (67, 67, 77)]
GOLD, GOLD_L, GOLD_D = (214, 164, 54), (252, 214, 112), (138, 92, 28)


def bevel(im, light, dark):
    dots(im, [(i, 0) for i in range(16)] + [(0, i) for i in range(16)], light)
    dots(im, [(i, 15) for i in range(16)] + [(15, i) for i in range(16)], dark)


def sealed_wall():
    im = noise(1, BLACK)
    bevel(im, (56, 48, 66), (22, 18, 28))
    crack = [(8, 0), (8, 1), (7, 2), (7, 3), (8, 4), (9, 5), (8, 6), (7, 7), (7, 8), (8, 9), (9, 10), (8, 11), (7, 12), (7, 13), (8, 14), (8, 15)]
    dots(im, [(x - 1, y) for x, y in crack] + [(x + 1, y) for x, y in crack], (88, 36, 150))
    dots(im, crack, (214, 150, 255))
    for (cx, cy), c in zip(((3, 4), (12, 7), (3, 11)), SEALS.values()):
        dots(im, [(cx, cy - 1), (cx - 1, cy), (cx + 1, cy), (cx, cy + 1)], c)
    return im


def pedestal_side():
    im = noise(2, SLATE)
    dots(im, [(x, y) for y in (0, 1, 14, 15) for x in range(16)], (54, 48, 62))
    dots(im, [(x, 2) for x in range(16)] + [(x, 13) for x in range(16)], (104, 104, 116))
    dots(im, [(x, y) for x in (3, 12) for y in range(3, 13)], (52, 52, 60))
    dots(im, [(7, 5), (8, 5), (6, 6), (9, 6), (5, 7), (10, 7), (5, 8), (10, 8), (6, 9), (9, 9), (7, 10), (8, 10)], (150, 96, 210))
    return im


def pedestal_top(kind=None, lit=False):
    im = noise(3, SLATE)
    bevel(im, (108, 108, 120), (50, 50, 58))
    c = SEALS.get(kind, (120, 120, 132))
    for y in range(16):
        for x in range(16):
            r = abs(x - 7.5) + abs(y - 7.5)
            if r <= 4:
                dots(im, [(x, y)], tuple(min(255, int(v * (1.25 - r * 0.1))) for v in c) if lit else (24, 20, 30))
            elif r <= 5:
                dots(im, [(x, y)], c if lit else tuple(int(v * 0.6) for v in c))
    if lit:
        dots(im, [(7, 7), (8, 8), (7, 8), (8, 7)], (255, 255, 255))
    return im


def door(keyhole=False):
    im = noise(4, BLACK)
    bevel(im, GOLD_L, GOLD_D)
    dots(im, [(i, 1) for i in range(1, 15)] + [(1, i) for i in range(1, 15)] + [(i, 14) for i in range(1, 15)] + [(14, i) for i in range(1, 15)], GOLD)
    if keyhole:
        for y in range(16):
            for x in range(16):
                r = math.hypot(x - 7.5, y - 7.5)
                if r < 5:
                    dots(im, [(x, y)], GOLD_L if r > 4 else GOLD if r > 3.2 else (92, 44, 150))
        dots(im, [(7, 6), (8, 6), (7, 7), (8, 7), (7, 8), (8, 8), (7, 9), (8, 9)], (12, 8, 16))
    else:
        dots(im, [(3 + i, 3 + i) for i in range(10)] + [(12 - i, 3 + i) for i in range(10)], GOLD_D)
        dots(im, [(7, 7), (8, 8), (7, 8), (8, 7)], (170, 100, 240))
    return im


def shelf(searched=False):
    im = Image.new("RGBA", (16, 16), (70, 50, 36, 255))
    r = random.Random(5)
    dots(im, [(x, y) for y in (0, 7, 8, 15) for x in range(16)], (98, 70, 46))
    for y0 in (1, 9):
        x = 1
        while x < 15:
            w = r.choice((1, 2, 2))
            c = r.choice([(104, 40, 52), (52, 60, 104), (62, 84, 62), (96, 76, 44), (72, 44, 96)])
            for i in range(min(w, 15 - x)):
                for y in range(y0 + r.choice((0, 0, 1)), y0 + 6):
                    dots(im, [(x + i, y)], (26, 18, 16) if searched else tuple(int(v * (1 if i == 0 else 0.8)) for v in c))
            x += w
    if not searched:                                      # o olho entre os livros: dá para notar de perto
        dots(im, [(6, 11), (7, 10), (8, 10), (9, 11), (7, 12), (8, 12)], (30, 14, 40))
        dots(im, [(7, 11), (8, 11)], (232, 182, 62))
    return im


def rune(spent=False):
    im = noise(6, BLACK)
    c, l = ((92, 80, 100), (112, 100, 120)) if spent else ((210, 50, 60), (255, 150, 130))
    for y in range(16):
        for x in range(16):
            if 5.6 < math.hypot(x - 7.5, y - 7.5) < 6.8:
                dots(im, [(x, y)], c)
    # espada apontada para baixo sobre um losango: "guardião"
    dots(im, [(7, y) for y in range(3, 13)] + [(8, y) for y in range(3, 13)] + [(x, 5) for x in range(5, 11)], c)
    dots(im, [(5, 7), (10, 7), (4, 8), (11, 8), (5, 9), (10, 9), (6, 10), (9, 10)], c)
    dots(im, [(7, 7), (8, 7), (7, 8), (8, 8)], l)
    return im


BLOCKS = [("sealed_wall", sealed_wall(), "Parede Selada"), ("seal_pedestal_side", pedestal_side(), "Pedestal (lado)")]
BLOCKS += [("seal_pedestal_top_" + k, pedestal_top(k), "Encaixe\n" + n) for k, n in (("sentinel", "Sentinela"), ("wraith", "Espectro"), ("mage", "Mago"))]
BLOCKS += [("seal_pedestal_top_" + k + "_lit", pedestal_top(k, True), "Com a pedra\n" + n) for k, n in (("sentinel", "Sentinela"), ("wraith", "Espectro"), ("mage", "Mago"))]
BLOCKS += [("arcane_door", door(), "Porta Arcana"), ("arcane_door_keyhole", door(True), "Porta Arcana\n(fechadura)"),
           ("order_bookshelf", shelf(), "Estante da Ordem"), ("order_bookshelf_searched", shelf(True), "Estante\nrevistada"),
           ("guardian_rune", rune(), "Runa do Guardião"), ("guardian_rune_spent", rune(True), "Runa apagada")]

if __name__ == "__main__":
    if "--save" in sys.argv:
        for name, im, _ in BLOCKS:
            im.save(OUT % name)
    if "--preview" in sys.argv:
        z, cols = 11, 7
        cell = 16 * z + 24
        rows = (len(BLOCKS) + cols - 1) // cols
        sheet = Image.new("RGBA", (cell * cols, (cell + 40) * rows), (30, 32, 40, 255))
        d = ImageDraw.Draw(sheet)
        f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 15)
        for i, (_, im, label) in enumerate(BLOCKS):
            x, y = i % cols * cell + 12, i // cols * (cell + 40) + 12
            sheet.paste(im.resize((16 * z, 16 * z), Image.NEAREST), (x, y))
            d.multiline_text((x + 8 * z, y + 16 * z + 5), label, font=f, fill=(235, 235, 240), anchor="ma", align="center")
        sheet.save(sys.argv[sys.argv.index("--preview") + 1])
