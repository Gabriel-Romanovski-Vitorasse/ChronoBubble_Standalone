"""Prévia de uma estrutura (.nbt) em 3D isométrico, sem abrir o jogo.

Uso (na raiz do repositório):
    python3 tools/structures/preview_structure.py estrutura.nbt saida.png [tamanho_do_bloco]

Desenha três vistas lado a lado: por fora (de sudeste), por fora (de noroeste) e cortada (sem o quarto da frente,
para ver o interior). Cada bloco vira um cubo de cor chapada (a cor vem do nome do bloco); vidros ficam azulados e
translúcidos. Serve para a Torre dos Grimórios, as dungeons e as outras estruturas.
"""
import os
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(__file__))
import nbt  # noqa: E402

# cor por pedaço do nome (o primeiro que bater vale)
COLORS = [
    ("sealed_wall", (150, 60, 230)), ("seal_pedestal", (110, 200, 255)), ("arcane_door", (232, 182, 62)),
    ("order_bookshelf", (220, 150, 60)), ("guardian_rune", (255, 90, 90)),
    ("grimoire_altar", (150, 110, 220)), ("end_rod", (250, 250, 240)), ("lantern", (255, 200, 90)),
    ("glowstone", (255, 220, 130)), ("sea_lantern", (210, 240, 235)), ("shroomlight", (250, 170, 80)),
    ("amethyst", (170, 120, 220)), ("gold", (240, 200, 60)), ("candle", (240, 230, 200)),
    ("glass", (170, 215, 240)), ("bookshelf", (150, 100, 60)), ("lectern", (160, 120, 70)),
    ("carpet", (170, 40, 40)), ("wool", (170, 40, 40)), ("banner", (60, 60, 150)),
    ("cobweb", (235, 235, 235)), ("chest", (170, 120, 50)), ("barrel", (140, 100, 60)),
    ("dark_oak", (70, 50, 35)), ("spruce", (110, 80, 50)), ("oak", (160, 125, 80)),
    ("crying_obsidian", (120, 40, 200)), ("magma", (200, 80, 30)), ("lava", (230, 120, 20)), ("soul_lantern", (90, 220, 230)), ("spawner", (40, 60, 70)), ("bone", (225, 220, 200)), ("stained_glass", (180, 120, 230)), ("dispenser", (110, 110, 110)), ("iron_bars", (170, 170, 175)), ("deepslate", (98, 98, 108)), ("blackstone", (70, 62, 78)), ("andesite", (135, 135, 135)),
    ("mossy", (100, 125, 85)), ("cracked", (110, 110, 110)), ("chiseled", (150, 150, 150)),
    ("cobble", (115, 115, 115)), ("stone_brick", (125, 125, 125)), ("stone", (128, 128, 128)),
    ("dirt", (120, 85, 55)), ("grass", (95, 140, 60)), ("quartz", (230, 225, 215)),
    ("calcite", (225, 225, 220)), ("prismarine", (90, 160, 150)), ("tuff", (105, 105, 95)),
]
SEE_THROUGH = ("iron_bars", "glass", "cobweb", "lantern", "end_rod", "candle", "carpet", "torch", "chain", "fence", "rail", "bars")


def color(name):
    for key, c in COLORS:
        if key in name:
            return c
    return (160, 160, 160)


def load(path):
    with open(path, "rb") as f:
        root = nbt.load(f.read())                                        # o leitor já descompacta
    names = [p["Name"] if "Name" in p else p.get("id") for p in root["palette"]]
    blocks = {}
    for b in root["blocks"]:
        name = names[b["state"]]
        if name in ("minecraft:air", "minecraft:structure_void", "minecraft:cave_air"):
            continue
        x, y, z = b["pos"]
        blocks[(x, y, z)] = name.split(":")[-1]
    return root["size"], blocks


def render(size, blocks, flip=False, cut=False, s=8, roofless=False):
    W, H, D = size
    if flip:                                                             # olha do outro canto
        blocks = {(W - 1 - x, y, D - 1 - z): n for (x, y, z), n in blocks.items()}
    if roofless:                                                         # sem o teto (para ver dentro das salas)
        blocks = {(x, y, z): n for (x, y, z), n in blocks.items() if y < H - 1}
    if cut:                                                              # tira o quarto da frente
        cx, cz = W // 2, D // 2
        blocks = {(x, y, z): n for (x, y, z), n in blocks.items() if not (x >= cx and z >= cz)}
    cw, ch = 0.866 * s, 0.5 * s
    img_w = int((W + D) * cw) + 20
    img_h = int((W + D) * ch + H * s) + 20
    img = Image.new("RGB", (img_w, img_h), (16, 18, 24))                # sem transparência: as cores misturam certo
    d = ImageDraw.Draw(img, "RGBA")
    ox, oy = D * cw + 10, H * s + 10

    def scr(x, y, z):
        return ox + (x - z) * cw, oy + (x + z) * ch - y * s

    def solid(p):
        n = blocks.get(p)
        return n is not None and not any(k in n for k in SEE_THROUGH)

    for (x, y, z) in sorted(blocks, key=lambda p: (p[0] + p[1] + p[2], p[1])):
        n = blocks[(x, y, z)]
        r, g, b = color(n)
        a = 120 if "glass" in n else 255
        faces = []
        if not solid((x, y + 1, z)):                                     # cima
            faces.append(([scr(x, y + 1, z), scr(x + 1, y + 1, z), scr(x + 1, y + 1, z + 1), scr(x, y + 1, z + 1)], 1.0))
        if not solid((x + 1, y, z)):                                     # leste
            faces.append(([scr(x + 1, y, z), scr(x + 1, y + 1, z), scr(x + 1, y + 1, z + 1), scr(x + 1, y, z + 1)], 0.8))
        if not solid((x, y, z + 1)):                                     # sul
            faces.append(([scr(x, y, z + 1), scr(x + 1, y, z + 1), scr(x + 1, y + 1, z + 1), scr(x, y + 1, z + 1)], 0.62))
        for poly, shade in faces:
            d.polygon(poly, fill=(int(r * shade), int(g * shade), int(b * shade), a), outline=(0, 0, 0, 70))
    return img


if __name__ == "__main__":
    size, blocks = load(sys.argv[1])
    s = int(sys.argv[3]) if len(sys.argv) > 3 else 8
    views = [render(size, blocks, False, False, s), render(size, blocks, True, False, s), render(size, blocks, False, True, s)]
    sheet = Image.new("RGBA", (sum(v.width for v in views), max(v.height for v in views)), (36, 40, 52, 255))
    x = 0
    for v in views:
        sheet.paste(v, (x, sheet.height - v.height))
        x += v.width
    sheet.save(sys.argv[2])
    print("blocos:", len(blocks), "tamanho:", size)
