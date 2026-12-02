"""Ícones dos itens da Dungeon Arcana (16x16, pixel a pixel, no estilo dos itens do jogo).

Uso (na raiz do repositório): python3 tools/textures/make_dungeon_items.py [--preview ARQUIVO]
  seal_stone_{sentinel,wraith,mage}.png  as três Pedras de Selo (uma por sala lateral; a cor da runa muda)
  arcane_key.png                         Chave Arcana (abre o cofre da biblioteca)
  black_grimoire_fragment.png            Fragmento do Grimório Negro
  void_crystal.png                       Cristal do Vazio
  void_knight_sword.png                  Espada do Cavaleiro (do Vazio)
"""
import os, sys
from PIL import Image, ImageDraw, ImageFont

OUT = "src/main/resources/assets/chrono_bubble/textures/item/%s.png"


def new():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def px(im, pts, c):
    for x, y in pts:
        if 0 <= x < 16 and 0 <= y < 16:
            im.putpixel((x, y), c + (255,) if len(c) == 3 else c)


def outline(im, col):
    """Contorno escuro de 1 pixel em volta do que já foi desenhado (por fora)."""
    a = im.split()[3]
    add = []
    for y in range(16):
        for x in range(16):
            if a.getpixel((x, y)) == 0 and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and a.getpixel((x + dx, y + dy)) > 0
                                                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                add.append((x, y))
    px(im, add, col)


# ------------------------------------------------------------------ Pedra de Selo
def seal(rune, glow):
    im = new()
    base, light, dark = (112, 114, 128), (146, 149, 164), (78, 80, 92)
    for y in range(3, 13):
        for x in range(3, 13):
            cut = min(x - 3, 12 - x) + min(y - 3, 12 - y)
            if cut < 2:
                continue
            c = base
            if x + y < 12:
                c = light
            elif x + y > 18:
                c = dark
            px(im, [(x, y)], c)
    px(im, [(5, 9), (6, 10), (10, 5)], dark)                    # rachaduras
    # runa: losango com um traço no meio e um ponto em cima
    glyph = [(7, 5), (8, 5), (6, 6), (9, 6), (5, 7), (10, 7), (5, 8), (10, 8), (6, 9), (9, 9), (7, 10), (8, 10),
             (7, 7), (8, 7), (7, 8), (8, 8)]
    halo = [(7, 4), (8, 4), (4, 7), (4, 8), (11, 7), (11, 8), (7, 11), (8, 11)]
    px(im, halo, glow)
    px(im, glyph, rune)
    px(im, [(7, 7), (8, 8)], (255, 255, 255))
    outline(im, (36, 36, 44))
    return im


# ------------------------------------------------------------------ Chave Arcana
def key():
    im = new()
    gold, gold_l, gold_d = (232, 182, 62), (255, 226, 120), (156, 104, 30)
    # argola (embaixo, à esquerda)
    ring = [(2, 10), (2, 11), (2, 12), (3, 9), (4, 9), (5, 9), (6, 10), (6, 11), (6, 12), (3, 13), (4, 13), (5, 13)]
    px(im, ring, gold)
    px(im, [(3, 9), (2, 10)], gold_l)
    px(im, [(6, 12), (5, 13)], gold_d)
    px(im, [(3, 10), (4, 10), (5, 10), (3, 11), (5, 11), (3, 12), (4, 12), (5, 12)], (80, 40, 120))
    px(im, [(4, 11)], (200, 120, 255))                                         # gema arcana
    # haste na diagonal
    shaft = [(6 + i, 9 - i) for i in range(7)]
    px(im, shaft, gold)
    px(im, [(7 + i, 9 - i) for i in range(6)], gold_d)
    px(im, [(6 + i, 8 - i) for i in range(6)], gold_l)
    # dentes no fim da haste
    px(im, [(12, 3), (13, 2), (12, 5), (13, 4), (14, 5), (11, 4)], gold)
    px(im, [(13, 5), (14, 6)], gold_d)
    outline(im, (60, 36, 12))
    return im


# ------------------------------------------------------------------ Fragmento do Grimório Negro
def fragment():
    im = new()
    page, page_l, page_d = (44, 36, 50), (70, 58, 78), (26, 20, 30)
    # folha inclinada, rasgada embaixo e à direita
    rows = {2: (5, 12), 3: (4, 12), 4: (4, 13), 5: (4, 13), 6: (3, 13), 7: (3, 12), 8: (3, 13), 9: (3, 12), 10: (2, 11), 11: (2, 12), 12: (2, 10), 13: (3, 8)}
    for y, (a, b) in rows.items():
        for x in range(a, b + 1):
            c = page_l if (y == 2 or x == a) else page_d if x == b else page
            px(im, [(x, y)], c)
    px(im, [(11, 12), (9, 13)], page_d)
    # linhas de escrita (finas, interrompidas)
    red, red_d = (186, 40, 56), (118, 24, 38)
    import random
    random.seed(11)
    for y in (4, 6, 8, 10):
        a, b = rows[y]
        for x in range(a + 2, b - 1):
            if random.random() < 0.7:
                px(im, [(x, y)], red_d)
    # trevo de cinco folhas pequeno no canto de cima (o símbolo do grimório)
    px(im, [(6, 3), (5, 4), (7, 4), (6, 5)], red)
    px(im, [(6, 4)], (255, 140, 140))
    outline(im, (10, 6, 12))
    return im


# ------------------------------------------------------------------ Cristal do Vazio
def crystal():
    im = new()
    dark, mid, light, core = (34, 16, 56), (86, 40, 140), (164, 96, 255), (246, 210, 255)
    body = {2: (8, 8), 3: (7, 9), 4: (7, 9), 5: (6, 10), 6: (6, 10), 7: (5, 10), 8: (5, 10), 9: (5, 10), 10: (6, 10), 11: (6, 9), 12: (7, 9), 13: (7, 8)}
    for y, (a, b) in body.items():
        for x in range(a, b + 1):
            mid_x = (a + b) / 2
            c = light if x < mid_x - 0.6 else mid if x <= mid_x + 0.6 else dark
            px(im, [(x, y)], c)
    px(im, [(7, 6), (7, 7), (8, 8), (7, 8)], core)                             # brilho do núcleo
    # lasca pequena ao lado
    px(im, [(11, 9), (11, 10), (12, 10), (11, 11), (12, 11), (12, 12)], mid)
    px(im, [(11, 10)], light)
    px(im, [(3, 11), (3, 12), (4, 12), (4, 13)], dark)
    px(im, [(3, 12)], mid)
    outline(im, (14, 6, 22))
    return im


# ------------------------------------------------------------------ Espada do Cavaleiro
def sword():
    im = new()
    blade, blade_d, edge = (58, 54, 74), (34, 30, 46), (186, 110, 255)
    # lâmina na diagonal (ponta em cima, à direita): miolo escuro e o fio roxo de um lado
    for i in range(9):
        x, y = 5 + i, 10 - i
        px(im, [(x, y)], blade_d if i % 3 else blade)
        px(im, [(x + 1, y)], edge if i < 8 else blade)
    px(im, [(14, 1), (13, 1), (14, 2)], (220, 170, 255))      # ponta
    # guarda
    guard = [(2, 9), (3, 10), (4, 11), (5, 12), (6, 13)]
    px(im, guard, (40, 30, 54))
    px(im, [(2, 9), (6, 13)], (110, 60, 160))
    px(im, [(4, 11)], (210, 140, 255))                         # gema
    # cabo e pomo
    px(im, [(3, 12), (2, 13)], (70, 40, 54))
    px(im, [(1, 14)], (150, 80, 220))
    outline(im, (8, 4, 12))
    return im


ITEMS = [
    ("seal_stone_sentinel", seal((110, 200, 255), (40, 90, 150)), "Pedra de Selo\n(Sentinela)"),
    ("seal_stone_wraith", seal((190, 120, 255), (80, 40, 130)), "Pedra de Selo\n(Espectro)"),
    ("seal_stone_mage", seal((255, 110, 90), (130, 40, 30)), "Pedra de Selo\n(Mago)"),
    ("arcane_key", key(), "Chave Arcana"),
    ("black_grimoire_fragment", fragment(), "Fragmento do\nGrimório Negro"),
    ("void_crystal", crystal(), "Cristal do Vazio"),
    ("void_knight_sword", sword(), "Espada do\nCavaleiro"),
]

if __name__ == "__main__":
    for name, im, _ in ITEMS:
        im.save(OUT % name)
    if "--preview" in sys.argv:
        Z = 12
        cell = 16 * Z + 40
        sheet = Image.new("RGBA", (cell * len(ITEMS), cell + 70), (139, 139, 139, 255))
        d = ImageDraw.Draw(sheet)
        f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 17)
        for i, (name, im, label) in enumerate(ITEMS):
            x0 = i * cell + 20
            d.rectangle([x0 - 6, 14, x0 + 16 * Z + 6, 26 + 16 * Z], fill=(198, 198, 198, 255), outline=(55, 55, 55, 255), width=3)
            sheet.alpha_composite(im.resize((16 * Z, 16 * Z), Image.NEAREST), (x0, 20))
            # tamanho real (como no inventário, 2x)
            sheet.alpha_composite(im.resize((32, 32), Image.NEAREST), (x0 + 16 * Z - 34, 20 + 16 * Z - 34))
            d.multiline_text((x0 + 8 * Z, 30 + 16 * Z), label, font=f, fill=(20, 20, 20, 255), anchor="ma", align="center")
        sheet.save(sys.argv[sys.argv.index("--preview") + 1])
