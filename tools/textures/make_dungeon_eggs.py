"""Ovos de spawn dos mobs da Masmorra Arcana (16x16): o ovo do jogo, com a cor da casca e das pintas de cada mob.

Uso (na raiz): python3 tools/textures/make_dungeon_eggs.py
"""
from PIL import Image

OUT = "src/main/resources/assets/chrono_bubble/textures/item/%s_spawn_egg.png"
EGGS = {  # casca, pintas
    "runic_sentinel": ((70, 66, 78), (180, 100, 255)),
    "mana_wraith": ((120, 90, 200), (120, 230, 255)),
    "renegade_mage": ((60, 30, 80), (200, 120, 255)),
    "wandering_blade": ((150, 180, 210), (30, 34, 50)),
    "runic_knight": ((36, 36, 44), (170, 90, 240)),
}
# formato do ovo (linhas de cima para baixo: início e fim em x)
ROWS = {2: (6, 9), 3: (5, 10), 4: (4, 11), 5: (4, 11), 6: (3, 12), 7: (3, 12), 8: (3, 12), 9: (3, 12), 10: (3, 12), 11: (4, 11),
        12: (4, 11), 13: (5, 10), 14: (6, 9)}
SPOTS = [(6, 4), (9, 6), (5, 8), (8, 9), (10, 11), (6, 12)]


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


for name, (shell, spot) in EGGS.items():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, (a, b) in ROWS.items():
        for x in range(a, b + 1):
            f = 1.15 if x < (a + b) / 2 - 1 and y < 9 else 0.8 if x > (a + b) / 2 + 1 or y > 11 else 1.0
            im.putpixel((x, y), shade(shell, f) + (255,))
        im.putpixel((a, y), shade(shell, 0.55) + (255,))
        im.putpixel((b, y), shade(shell, 0.55) + (255,))
    for x in range(6, 10):
        im.putpixel((x, 1), shade(shell, 0.55) + (255,))
        im.putpixel((x, 15), shade(shell, 0.55) + (255,))
    for x, y in SPOTS:
        im.putpixel((x, y), spot + (255,))
        im.putpixel((x + 1, y), shade(spot, 0.8) + (255,))
    im.putpixel((5, 4), (255, 255, 255, 200))
    im.save(OUT % name)
