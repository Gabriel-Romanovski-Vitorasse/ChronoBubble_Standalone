"""Grimórios em forma de livro (Relâmpago, Transmutação, Luz, Antimagia e Espaço): textura do modelo 3D e ícone do item.

Uso (na raiz do repositório): python3 tools/textures/make_book_grimoires.py
Relâmpago: azul-gelo com selo de raio. Transmutação: verde-musgo com detalhes rosa e um selo de olhinhos de sapo.
Luz: branco-marfim com moldura dourada e um selo de sol.

- textures/entity/lightning_grimoire_book.png (64x32): textura nossa no formato do modelo de livro do Minecraft (o da
  mesa de encantamento: capas, lombada, blocos de páginas e as duas páginas que viram). O GrimoireRenderer usa esse
  modelo do jogo com esta textura para o livro aberto flutuando ao lado do mago;
- textures/item/lightning_grimoire.png (32x32): o ícone, o mesmo livro visto de frente com a lombada.
Capa azul-gelo com moldura prateada, um selo de losangos com um raio no meio e raios em zigue-zague na lombada.
"""
import random
from PIL import Image, ImageDraw, ImageFilter

A = "src/main/resources/assets/chrono_bubble/textures/"
rnd = random.Random(5)
PALETTES = {
    # capa (normal, escura, clara), moldura (clara, escura), destaque e fundo do selo
    "lightning": ((196, 228, 246), (150, 196, 228), (226, 244, 255), (236, 244, 250), (150, 170, 190), (90, 230, 255), (40, 120, 175)),
    "transmutation": ((118, 168, 86), (84, 128, 62), (156, 200, 118), (255, 196, 224), (196, 118, 160), (255, 128, 196), (44, 84, 42)),
    "light": ((246, 240, 222), (226, 214, 184), (255, 252, 240), (255, 214, 92), (196, 146, 44), (255, 236, 140), (150, 104, 30)),
    # Grimório Negro (Antimagia): capa negra gasta, moldura de ferro escuro e um trevo de cinco folhas vermelho-escuro
    "antimagic": ((30, 28, 34), (18, 16, 22), (46, 42, 52), (96, 92, 104), (54, 52, 60), (176, 30, 44), (10, 8, 12)),
    # Grimório do Espaço: capa branco-gelo como vidro, moldura ciano, selo de cubo com o vazio roxo no miolo
    "spatial": ((226, 240, 248), (196, 220, 236), (246, 252, 255), (127, 232, 255), (64, 150, 196), (150, 80, 230), (28, 14, 48)),
}
EMBLEM = "lightning"
ICE, ICE_D, ICE_L, SILVER, SILVER_D, CYAN, DEEP = PALETTES["lightning"]
PAGE, PAGE_D = (246, 244, 236), (210, 206, 196)


def cover(w, h, front=True):
    im = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(im)
    for y in range(h):
        for x in range(w):
            c = ICE if rnd.random() > 0.25 else (ICE_D if rnd.random() > 0.5 else ICE_L)
            im.putpixel((x, y), c + (255,))
    d.rectangle([0, 0, w - 1, h - 1], outline=SILVER_D + (255,))
    d.rectangle([1, 1, w - 2, h - 2], outline=SILVER + (255,))
    d.rectangle([3, 3, w - 4, h - 4], outline=SILVER_D + (255,))
    for cx, cy in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):      # cantos
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=SILVER + (255,))
    cx, cy = w // 2, h // 2
    if front:
        r = min(w, h) // 3
        d.polygon([(cx, cy - r), (cx + r * 0.7, cy), (cx, cy + r), (cx - r * 0.7, cy)], outline=SILVER + (255,))
        d.polygon([(cx, cy - r + 3), (cx + r * 0.7 - 3, cy), (cx, cy + r - 3), (cx - r * 0.7 + 3, cy)], fill=DEEP + (255,))
        if EMBLEM == "light":                                               # sol: miolo e raios
            d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=CYAN + (255,))
            for dx, dy in ((0, -5), (0, 5), (-4, 0), (4, 0), (-3, -3), (3, -3), (-3, 3), (3, 3)):
                d.point((cx + dx, cy + dy), fill=CYAN + (255,))
        elif EMBLEM == "antimagic":                                         # trevo de cinco folhas
            for i in range(5):
                a = -1.5708 + i * 6.2832 / 5
                fx, fy = cx + 3 * __import__("math").cos(a), cy + 3 * __import__("math").sin(a)
                d.ellipse([fx - 1.5, fy - 1.5, fx + 1.5, fy + 1.5], fill=CYAN + (255,))
            d.point((cx, cy), fill=(255, 120, 120, 255))
        elif EMBLEM == "spatial":                                           # cubo de vidro com o vazio roxo dentro
            d.polygon([(cx, cy - 5), (cx + 4, cy - 3), (cx + 4, cy + 2), (cx, cy + 4), (cx - 4, cy + 2), (cx - 4, cy - 3)],
                      outline=SILVER + (255,))
            d.line([(cx - 4, cy - 3), (cx, cy - 1), (cx + 4, cy - 3)], fill=SILVER + (255,))
            d.line([(cx, cy - 1), (cx, cy + 4)], fill=SILVER + (255,))
            d.point((cx - 2, cy + 1), fill=CYAN + (255,))
            d.point((cx + 2, cy + 1), fill=CYAN + (255,))
        elif EMBLEM == "transmutation":                                     # olhinhos de sapo
            for ex in (cx - 3, cx + 1):
                d.ellipse([ex, cy - 2, ex + 2, cy + 0], fill=(250, 250, 240, 255))
                d.point((ex + 1, cy - 1), fill=(20, 20, 20, 255))
            d.line([(cx - 2, cy + 3), (cx + 2, cy + 3)], fill=CYAN + (255,))
        else:
            d.line([(cx + 2, cy - 6), (cx - 2, cy), (cx + 1, cy), (cx - 2, cy + 6)], fill=CYAN + (255,), width=1)
        for dy in (-r - 3, r + 3):                                          # pontas de cima e de baixo
            d.line([(cx, cy + dy - 1), (cx, cy + dy + 1)], fill=SILVER + (255,))
    else:
        d.ellipse([cx - 4, cy - 4, cx + 4, cy + 4], outline=SILVER + (255,))
        d.point((cx, cy), fill=CYAN + (255,))
    return im


def spine(w, h):
    im = Image.new("RGBA", (w, h), ICE_D + (255,))
    d = ImageDraw.Draw(im)
    d.line([(0, 0), (0, h)], fill=SILVER_D + (255,)); d.line([(w - 1, 0), (w - 1, h)], fill=SILVER_D + (255,))
    for y0 in (3, 12, 21):                                                   # três raios em zigue-zague
        pts = [(w // 2 + 2, y0), (w // 2 - 2, y0 + 3), (w // 2 + 1, y0 + 3), (w // 2 - 2, y0 + 7)]
        d.line(pts, fill=CYAN + (255,), width=1)
    for y in (1, h - 2):
        d.line([(1, y), (w - 2, y)], fill=SILVER + (255,))
    return im


def pages(w, h, vertical=True):
    im = Image.new("RGBA", (w, h), PAGE + (255,))
    for i in range(w if vertical else h):
        if i % 2:
            for j in range(h if vertical else w):
                im.putpixel((i, j) if vertical else (j, i), PAGE_D + (255,))
    return im


def page_face(w, h):
    """Página aberta: papel claro com linhas de escrita em ciano apagado e um pequeno raio no meio."""
    im = Image.new("RGBA", (w, h), PAGE + (255,))
    d = ImageDraw.Draw(im)
    for y in range(4, h - 3, 3):
        if 13 <= y <= 19:
            continue
        x0, x1 = 3 + rnd.randint(0, 1), w - 4 - rnd.randint(0, 4)
        d.line([(x0, y), (x1, y)], fill=(150, 200, 220, 255))
    cx, cy = w // 2, 16
    d.line([(cx + 2, cy - 3), (cx - 1, cy), (cx + 1, cy), (cx - 2, cy + 3)], fill=CYAN + (255,))
    d.rectangle([0, 0, w - 1, h - 1], outline=PAGE_D + (255,))
    return im


def model_texture():
    """Textura 64x32 no formato do BookModel do jogo (regiões das caixas: capas 6x10, lombada 2x10, páginas 5x8x1)."""
    t = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(t)

    def lid(x0):
        for y in range(10):
            for x in range(6):
                c = ICE if (x + y) % 3 else ICE_L
                if x in (0, 5) or y in (0, 9):
                    c = SILVER_D if (x + y) % 2 else SILVER
                t.putpixel((x0 + x, y), c + (255,))
        for cx, cy in ((0, 0), (5, 0), (0, 9), (5, 9)):                  # cantos de metal
            t.putpixel((x0 + cx, cy), (255, 255, 255, 255))
        if EMBLEM == "light":                                               # selo: um solzinho
            for (x, y) in ((2, 4), (3, 4), (2, 5), (3, 5), (2, 2), (3, 7), (1, 3), (4, 6), (4, 3), (1, 6)):
                t.putpixel((x0 + x, y), CYAN + (255,))
        elif EMBLEM == "spatial":                                           # selo: cubinho com miolo roxo
            for (x, y) in ((2, 2), (3, 2), (1, 3), (4, 3), (1, 4), (4, 4), (1, 5), (4, 5), (1, 6), (4, 6), (2, 7), (3, 7)):
                t.putpixel((x0 + x, y), SILVER_D + (255,))
            for (x, y) in ((2, 4), (3, 4), (2, 5), (3, 5)):
                t.putpixel((x0 + x, y), CYAN + (255,))
        elif EMBLEM == "transmutation":                                     # selo: dois olhinhos e a boca
            for (x, y, c) in ((1, 3, (250, 250, 240)), (4, 3, (250, 250, 240)), (1, 4, (20, 20, 20)), (4, 4, (20, 20, 20)),
                              (2, 6, CYAN), (3, 6, CYAN)):
                t.putpixel((x0 + x, y), c + (255,))
        else:
            for (x, y) in ((3, 2), (2, 3), (3, 3), (2, 4), (3, 5), (2, 6), (3, 6), (2, 7)):   # selo: raio no meio
                t.putpixel((x0 + x, y), CYAN + (255,))
        t.putpixel((x0 + 2, 1), SILVER + (255,)); t.putpixel((x0 + 3, 8), SILVER + (255,))

    for x0 in (0, 6, 16, 22):                                             # as duas faces das duas capas
        lid(x0)
    for y in range(10):                                                   # lombada (as duas faces)
        for x in range(4):
            c = DEEP if y not in (1, 8) else SILVER
            if y in (3, 6) and x % 2 == 0:
                c = CYAN
            t.putpixel((12 + x, y), c + (255,))

    def pages(u0):
        # bloco de páginas 5x8x1: topo/baixo (linha 10), lados e frente/trás (linhas 11..18)
        for x in range(u0, u0 + 12):
            t.putpixel((x, 10), PAGE_D + (255,))
        for y in range(11, 19):
            for x in range(u0, u0 + 12):
                rel = x - u0
                if rel in (0, 6):                                          # bordas das folhas
                    c = PAGE_D if y % 2 else PAGE
                else:
                    c = PAGE
                    if y in (12, 14, 17) and rel not in (1, 5, 7, 11):
                        c = (160, 205, 225)                                 # linhas de escrita
                    if y == 15 and rel in (3, 9):
                        c = CYAN                                            # runa de raio
                t.putpixel((x, y), c + (255,))

    pages(0)
    pages(12)
    for y in range(10, 18):                                               # a página que vira (as duas faces)
        for x in range(24, 34):
            c = PAGE
            if y in (11, 13, 16) and x not in (24, 28, 29, 33):
                c = (160, 205, 225)
            if y == 14 and x in (26, 31):
                c = CYAN
            t.putpixel((x, y), c + (255,))
    return t


def make(name):
    global ICE, ICE_D, ICE_L, SILVER, SILVER_D, CYAN, DEEP, EMBLEM
    ICE, ICE_D, ICE_L, SILVER, SILVER_D, CYAN, DEEP = PALETTES[name]
    EMBLEM = name
    rnd.seed(5)
    model_texture().save(A + "entity/%s_grimoire_book.png" % name)

    # ícone: a frente da capa um pouco de lado, com a lombada à esquerda e as páginas aparecendo à direita
    K = 8
    big = Image.new("RGBA", (32 * K, 32 * K), (0, 0, 0, 0))
    front = cover(24, 32, True).resize((20 * K, 26 * K), Image.NEAREST)
    side = spine(8, 32).resize((4 * K, 26 * K), Image.NEAREST)
    pg = pages(8, 32, True).resize((2 * K, 24 * K), Image.NEAREST)
    big.alpha_composite(side, (4 * K, 3 * K))
    big.alpha_composite(front, (8 * K, 3 * K))
    big.alpha_composite(pg, (27 * K, 4 * K))
    a = big.split()[3].filter(ImageFilter.MaxFilter(K + 1)).filter(ImageFilter.GaussianBlur(K * 1.4))
    g = Image.new("RGBA", big.size, CYAN + (0,))
    g.putalpha(a.point(lambda v: int(v * 0.8)))
    out = Image.alpha_composite(g, big)
    d = ImageDraw.Draw(out)
    for sx, sy in ((2 * K, 6 * K), (29 * K, 27 * K)):                          # faíscas (raio) ou bolhas (sapo)
        if name == "light":                                                     # estrelinhas de 4 pontas
            d.line([(sx + K * 1.2, sy), (sx + K * 1.2, sy + K * 2.4)], fill=CYAN + (255,), width=K // 2)
            d.line([(sx, sy + K * 1.2), (sx + K * 2.4, sy + K * 1.2)], fill=CYAN + (255,), width=K // 2)
        elif name == "transmutation":
            d.ellipse([sx, sy, sx + K * 2.5, sy + K * 2.5], outline=CYAN + (255,), width=K // 2)
        elif name == "spatial":                                                 # caquinhos de vidro
            d.polygon([(sx, sy + K), (sx + K * 1.5, sy), (sx + K * 2.5, sy + K * 1.8), (sx + K, sy + K * 2.6)], fill=SILVER + (255,))
        elif name == "antimagic":                                               # fiapos de aura negra
            d.ellipse([sx, sy, sx + K * 2, sy + K * 2], fill=(14, 10, 16, 255))
        else:
            d.line([(sx, sy), (sx + K * 2, sy + K * 1.5), (sx + K * 0.5, sy + K * 2.5), (sx + K * 2.5, sy + K * 4)], fill=CYAN + (255,), width=K)
    out.resize((32, 32), Image.LANCZOS).save(A + "item/%s_grimoire.png" % name)


for book in PALETTES:
    make(book)
