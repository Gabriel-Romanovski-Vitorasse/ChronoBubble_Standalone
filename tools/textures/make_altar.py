"""Texturas do Altar dos Grimórios (16x16): topo com o relógio dourado e laterais de pedra lavrada com friso de ouro.

Uso (na raiz do repositório): python3 tools/textures/make_altar.py
"""
import math
import random
from PIL import Image

OUT = "src/main/resources/assets/chrono_bubble/textures/block/grimoire_altar_%s.png"
rnd = random.Random(3)
STONE = [(122, 122, 128), (110, 110, 116), (134, 134, 140), (98, 98, 104)]
GOLD, GOLD_D, BLUE = (230, 190, 90), (180, 140, 60), (110, 190, 255)


def stone_px():
    return rnd.choice(STONE) + (255,)


top = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        top.putpixel((x, y), stone_px())
        r = math.hypot(x - 7.5, y - 7.5)
        if 5.2 < r < 6.6:
            top.putpixel((x, y), (GOLD if (x + y) % 3 else GOLD_D) + (255,))
        elif r < 5.2:
            top.putpixel((x, y), (28, 40, 70, 255))
for a in range(12):                                   # marcas das horas
    t = a / 12 * 2 * math.pi
    top.putpixel((round(7.5 + 4.3 * math.cos(t)), round(7.5 + 4.3 * math.sin(t))), BLUE + (255,))
for i in range(4):                                    # ponteiros
    top.putpixel((7 + (i > 1), 7 - i % 2 - (i > 1) * 0), GOLD + (255,))
for i in range(1, 4):
    top.putpixel((7, 7 - i), GOLD + (255,))
    top.putpixel((7 + i, 8), GOLD_D + (255,))
top.save(OUT % "top")

side = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        c = stone_px()
        if y in (0, 15) or x in (0, 15):
            c = (84, 84, 90, 255)
        if y in (2, 13) and 1 <= x <= 14:
            c = (GOLD if x % 2 else GOLD_D) + (255,)
        side.putpixel((x, y), c)
for y in range(5, 11):                                # grimório gravado no meio
    for x in range(5, 11):
        side.putpixel((x, y), (60, 40, 30, 255) if x in (5, 10) or y in (5, 10) else (150, 30, 30, 255))
side.putpixel((7, 7), GOLD + (255,)); side.putpixel((8, 8), GOLD + (255,))
side.save(OUT % "side")

bottom = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        bottom.putpixel((x, y), stone_px())
bottom.save(OUT % "bottom")
