"""Gera a Torre dos Grimórios (data/chrono_bubble/structure/grimoire_tower.nbt).

Uso (na raiz do repositório): python3 tools/structures/make_grimoire_tower.py

Torre quadrada de pedra (11x11), com porta ao sul, estantes no térreo, escada em espiral pelas paredes até a sala do
topo, onde fica o Altar dos Grimórios com um grimório flutuando em cima (uma entidade item_display), janelas e um
telhado em pirâmide com uma ponta luminosa. Os blocos de pedra variam (musgo, rachado) para parecer antiga.
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(__file__))
import nbt  # noqa: E402

OUT = "src/main/resources/data/chrono_bubble/structure/grimoire_tower.nbt"
DATA_VERSION = 5023                     # Minecraft 26.3
W, H = 11, 26
rnd = random.Random(42)

palette, index, blocks = [], {}, {}


def state(name, **props):
    key = (name, tuple(sorted(props.items())))
    if key not in index:
        entry = {"id": "minecraft:" + name if ":" not in name else name}
        if props:
            entry["properties"] = {k: str(v) for k, v in props.items()}
        index[key] = len(palette)
        palette.append(entry)
    return index[key]


def put(x, y, z, name, **props):
    blocks[(x, y, z)] = state(name, **props)


def brick():
    r = rnd.random()
    return "mossy_stone_bricks" if r < 0.18 else "cracked_stone_bricks" if r < 0.30 else "stone_bricks"


WALL_TOP = 20
# ---------- casca: chão, paredes, pilares de canto ----------
for x in range(W):
    for z in range(W):
        put(x, 0, z, "polished_andesite" if 1 <= x <= 9 and 1 <= z <= 9 else "stone_bricks")
        for y in range(1, WALL_TOP + 1):
            edge = x in (0, W - 1) or z in (0, W - 1)
            corner = x in (0, W - 1) and z in (0, W - 1)
            if corner:
                put(x, y, z, "deepslate_bricks" if y % 6 else "chiseled_deepslate")
            elif edge:
                put(x, y, z, brick())
            else:
                put(x, y, z, "air")

# faixas de pedra lavrada em volta (a cada 5 blocos)
for y in (5, 10, 15):
    for i in range(1, W - 1):
        for x, z in ((i, 0), (i, W - 1), (0, i), (W - 1, i)):
            put(x, y, z, "chiseled_stone_bricks")

# janelas (vidraças) no meio de cada parede
for y in (6, 7, 11, 12):
    for x, z in ((5, 0), (0, 5), (W - 1, 5)):
        put(x, y, z, "glass_pane")
# porta ao sul (x=5): vão de 2 de altura com arco
put(5, 1, W - 1, "air"); put(5, 2, W - 1, "air")
put(4, 3, W - 1, "stone_brick_stairs", facing="east", half="top", shape="straight", waterlogged="false")
put(6, 3, W - 1, "stone_brick_stairs", facing="west", half="top", shape="straight", waterlogged="false")

# ---------- escada em espiral pelas paredes (térreo -> sala do topo) ----------
path = [(4, 9), (3, 9), (2, 9), (1, 9), (1, 8), (1, 7), (1, 6), (1, 5), (1, 4), (1, 3), (1, 2), (1, 1),
        (2, 1), (3, 1), (4, 1), (5, 1)]
for k, (x, z) in enumerate(path):
    y = k + 1
    if k + 1 < len(path):
        nx, nz = path[k + 1]
    else:
        nx, nz = x + 1, z
    dx, dz = nx - x, nz - z
    turning = k > 0 and (x - path[k - 1][0], z - path[k - 1][1]) != (dx, dz)
    facing = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}[(dx, dz)]
    if turning:
        put(x, y, z, "stone_bricks")
    else:
        put(x, y, z, "stone_brick_stairs", facing=facing, half="bottom", shape="straight", waterlogged="false")
    for yy in range(1, y):                                  # base maciça embaixo de cada degrau
        put(x, yy, z, brick())

# estantes, atril e luzes no térreo (lado leste e norte, longe da escada)
for z in range(2, 9):
    for y in range(1, 4):
        put(9, y, z, "bookshelf")
for x in range(6, 9):
    for y in range(1, 4):
        put(x, y, 1, "bookshelf")
put(5, 1, 4, "lectern", facing="south", has_book="false", powered="false")
put(8, 1, 8, "lantern", hanging="false", waterlogged="false")
put(2, 1, 6, "lantern", hanging="false", waterlogged="false")
for (x, y, z) in ((7, 4, 6), (3, 9, 7), (8, 12, 4)):
    put(x, y, z, "cobweb")
for y in (6, 11):                                           # lanternas presas nas paredes da subida
    put(9, y, 9, "lantern", hanging="false", waterlogged="false")
    put(8, y - 1, 9, "stone_bricks")
    put(9, y - 1, 9, "stone_bricks")

# ---------- piso da sala do topo (y=16), com o vão por onde a escada chega ----------
FLOOR = 16
for x in range(1, W - 1):
    for z in range(1, W - 1):
        if (x, z) in ((3, 1), (4, 1), (5, 1)):
            continue
        put(x, FLOOR, z, "dark_oak_planks" if (x + z) % 2 else "spruce_planks")
put(5, FLOOR, 1, "stone_brick_stairs", facing="east", half="bottom", shape="straight", waterlogged="false")

# sala do topo: janelas largas, altar no meio sobre um anel de pedra lavrada
for y in (17, 18, 19):
    for i in range(3, 8):
        for x, z in ((i, 0), (i, W - 1), (0, i), (W - 1, i)):
            put(x, y, z, "glass_pane")
for x in range(4, 7):
    for z in range(4, 7):
        put(x, FLOOR, z, "chiseled_stone_bricks")
put(5, FLOOR + 1, 5, "chrono_bubble:grimoire_altar")
for x, z in ((2, 2), (8, 2), (2, 8), (8, 8)):
    put(x, FLOOR + 1, z, "lantern", hanging="false", waterlogged="false")
for x, z in ((4, 3), (6, 3), (3, 4), (7, 4), (3, 6), (7, 6), (4, 7), (6, 7)):
    put(x, FLOOR + 1, z, "red_carpet")

# ---------- telhado em pirâmide com ponta luminosa ----------
for x in range(W):
    for z in range(W):
        put(x, WALL_TOP + 1, z, "deepslate_tiles")
for layer, lo in enumerate((1, 3, 4)):
    y = WALL_TOP + 2 + layer
    for x in range(lo, W - lo):
        for z in range(lo, W - lo):
            put(x, y, z, "deepslate_tiles" if layer < 2 else "chiseled_deepslate")
put(5, WALL_TOP + 5, 5, "end_rod", facing="up")

# ---------- grava ----------
size = [W, H, W]
blist = [{"pos": [x, y, z], "state": s} for (x, y, z), s in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0]))]
entities = [{
    "pos": [5.5, FLOOR + 2.4, 5.5],
    "blockPos": [5, FLOOR + 2, 5],
    "nbt": {
        "id": "minecraft:item_display",
        "item": {"id": "chrono_bubble:time_grimoire", "count": 1},
        "item_display": "ground",
        "billboard": "vertical",
        "brightness": {"sky": 15, "block": 15},
        "transformation": {
            "left_rotation": [nbt.Float(0.0), nbt.Float(0.0), nbt.Float(0.0), nbt.Float(1.0)],
            "right_rotation": [nbt.Float(0.0), nbt.Float(0.0), nbt.Float(0.0), nbt.Float(1.0)],
            "translation": [nbt.Float(0.0), nbt.Float(0.0), nbt.Float(0.0)],
            "scale": [nbt.Float(1.6), nbt.Float(1.6), nbt.Float(1.6)],
        },
    },
}]
root = {"DataVersion": DATA_VERSION, "size": size, "palette": palette, "blocks": blist, "entities": entities}
os.makedirs(os.path.dirname(OUT), exist_ok=True)
nbt.save(OUT, root)
print("blocos:", len(blist), "paleta:", len(palette))
