"""Grimório do Relâmpago como livro: textura do modelo 3D e ícone do item.

Uso (na raiz do repositório): python3 tools/textures/make_lightning_book.py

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
ICE, ICE_D, ICE_L = (196, 228, 246), (150, 196, 228), (226, 244, 255)
SILVER, SILVER_D = (236, 244, 250), (150, 170, 190)
CYAN, DEEP = (90, 230, 255), (40, 120, 175)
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


model_texture().save(A + "entity/lightning_grimoire_book.png")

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
for sx, sy in ((2 * K, 6 * K), (29 * K, 27 * K)):                          # faíscas
    d.line([(sx, sy), (sx + K * 2, sy + K * 1.5), (sx + K * 0.5, sy + K * 2.5), (sx + K * 2.5, sy + K * 4)], fill=CYAN + (255,), width=K)
out.resize((32, 32), Image.LANCZOS).save(A + "item/lightning_grimoire.png")
