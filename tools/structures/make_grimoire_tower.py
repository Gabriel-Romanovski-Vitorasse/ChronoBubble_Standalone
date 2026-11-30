"""Gera a Torre dos Grimórios (data/chrono_bubble/structure/grimoire_tower.nbt).

Uso (na raiz do repositório): python3 tools/structures/make_grimoire_tower.py
Prévia sem abrir o jogo: python3 tools/structures/preview_structure.py <o .nbt> saida.png

Torre octogonal (15x15, quase redonda) com:
- fundação que entra 8 blocos no chão (o jogo ainda preenche o terreno em volta: "beard_box"), então ela não flutua;
- pátio de pedra em volta e porta larga em arco ao sul;
- quatro níveis ligados por uma escada em espiral SÓ DE DEGRAUS em volta de uma coluna central (sem bloco inteiro no
  caminho, então ninguém precisa pular): salão de entrada, biblioteca (com um baú de livros), sala de estudo e o salão
  do altar, alto, com janelas grandes, um tablado com o Altar dos Grimórios, um círculo de runas no chão, cristais de
  ametista e cristais flutuando;
- varanda em volta do salão do altar, telhado em cone e uma agulha com luzes na ponta.
As vidraças e cercas são gravadas já ligadas aos vizinhos (o jogo não recalcula isso ao colocar a estrutura; sem isso
elas apareciam como postes soltos).

Para mexer: as alturas dos andares estão em FLOORS / HALL_TOP; o tamanho em R_OUT; a decoração em cada seção abaixo.
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(__file__))
import nbt  # noqa: E402

OUT = "src/main/resources/data/chrono_bubble/structure/grimoire_tower.nbt"
DATA_VERSION = 5023                     # Minecraft 26.3
W = D = 17                              # pátio incluído
C = 8                                   # centro
R_OUT = 7                               # parede externa: |dx|, |dz| <= 7 e |dx| + |dz| <= 10 (octógono)
GROUND = 8                              # chão do térreo (abaixo disso, a fundação)
FLOORS = [8, 16, 24, 32]                # piso de cada nível (o último é o salão do altar)
HALL_TOP = 44                           # topo das paredes do salão do altar
H = 76
rnd = random.Random(42)

blocks = {}                             # (x, y, z) -> (nome, {propriedades})


def put(x, y, z, name, **props):
    blocks[(x, y, z)] = (name, {k: str(v).lower() if isinstance(v, bool) else str(v) for k, v in props.items()})


def get(x, y, z):
    return blocks.get((x, y, z), ("air", {}))[0]


def octo(dx, dz, r):
    """Dentro do octógono de "raio" r (cantos cortados)."""
    return abs(dx) <= r and abs(dz) <= r and abs(dx) + abs(dz) <= r + 3


def brick():
    r = rnd.random()
    return "mossy_stone_bricks" if r < 0.14 else "cracked_stone_bricks" if r < 0.26 else "stone_bricks"


def stairs(x, y, z, name, facing, half="bottom"):
    put(x, y, z, name, facing=facing, half=half, shape="straight", waterlogged=False)


cells = [(dx, dz) for dx in range(-C, C + 1) for dz in range(-C, C + 1)]

# ---------- fundação (enterrada) e pátio ----------
for dx, dz in cells:
    x, z = C + dx, C + dz
    if octo(dx, dz, R_OUT):
        for y in range(0, GROUND):
            put(x, y, z, "cobblestone" if rnd.random() < 0.3 else "stone")
    if octo(dx, dz, R_OUT + 1) and not octo(dx, dz, R_OUT):              # pátio em volta (no nível do chão)
        for y in range(GROUND - 3, GROUND):
            put(x, y, z, "stone")
        put(x, GROUND, z, "polished_andesite" if (dx + dz) % 2 else "andesite")

# ---------- paredes, pilares nos cantos e faixas ----------
for dx, dz in cells:
    if not octo(dx, dz, R_OUT):
        continue
    x, z = C + dx, C + dz
    wall = not octo(dx, dz, R_OUT - 1)
    corner = wall and (abs(dx) + abs(dz) == R_OUT + 3 or (abs(dx) == R_OUT and abs(dz) == 3) or (abs(dz) == R_OUT and abs(dx) == 3))
    put(x, GROUND, z, "polished_andesite")                              # piso do térreo
    for y in range(GROUND + 1, HALL_TOP + 1):
        if wall:
            if corner:
                put(x, y, z, "chiseled_deepslate" if y % 8 == 0 else "deepslate_bricks")
            elif y in FLOORS[1:] or y == HALL_TOP:
                put(x, y, z, "chiseled_stone_bricks")
            elif y == GROUND + 1:
                put(x, y, z, "deepslate_bricks")                        # rodapé escuro
            else:
                put(x, y, z, brick())
        else:
            put(x, y, z, "air")

# ---------- pisos dos andares, com o poço da escada aberto ----------
WELL = 2                                 # poço: |dx|, |dz| <= 2 (coluna no meio: <= 1)
for fy in FLOORS[1:]:
    for dx, dz in cells:
        if octo(dx, dz, R_OUT - 1) and max(abs(dx), abs(dz)) > WELL:
            put(C + dx, fy, C + dz, "spruce_planks" if fy < FLOORS[-1] else "polished_deepslate")

# ---------- escada em espiral (só degraus) em volta da coluna central ----------
RING = [(0, 2), (1, 2), (2, 2), (2, 1), (2, 0), (2, -1), (2, -2), (1, -2), (0, -2), (-1, -2), (-2, -2), (-2, -1),
        (-2, 0), (-2, 1), (-2, 2), (-1, 2)]
FACING = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}
STEPS = FLOORS[-1] - GROUND              # um degrau por bloco de altura, do térreo até o salão do altar
for k in range(STEPS):
    dx, dz = RING[k % 16]
    nx, nz = RING[(k + 1) % 16]
    y = GROUND + 1 + k
    stairs(C + dx, y, C + dz, "stone_brick_stairs", FACING[(nx - dx, nz - dz)])
    for yy in (y + 1, y + 2, y + 3):                                     # espaço livre em cima de cada degrau
        if (C + dx, yy, C + dz) in blocks and yy < FLOORS[-1] + 3 and blocks[(C + dx, yy, C + dz)][0] != "stone_brick_stairs":
            del blocks[(C + dx, yy, C + dz)]
for y in range(GROUND + 1, FLOORS[-1]):                                  # coluna central
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            put(C + dx, y, C + dz, "chiseled_stone_bricks" if (y - GROUND) % 8 == 0 else "polished_andesite")
# no salão do altar, o poço fica tampado, menos onde a escada chega
last = [RING[k % 16] for k in range(STEPS - 4, STEPS)]
for dx in range(-WELL, WELL + 1):
    for dz in range(-WELL, WELL + 1):
        if (dx, dz) not in last:
            put(C + dx, FLOORS[-1], C + dz, "polished_deepslate")
# guarda-corpo em volta do poço nos andares do meio (aberto onde a escada sai e entra)
for i, fy in enumerate(FLOORS[1:-1]):
    k_land = fy - GROUND - 1                                             # degrau que fica no nível do piso
    lx, lz = RING[k_land % 16]
    nx, nz = RING[(k_land + 1) % 16]
    for dx, dz in cells:
        if max(abs(dx), abs(dz)) != WELL + 1:
            continue
        near = min(max(abs(dx - lx), abs(dz - lz)), max(abs(dx - nx), abs(dz - nz))) <= 1
        if not near:
            put(C + dx, fy + 1, C + dz, "dark_oak_fence")

# ---------- portas e janelas ----------
S = C + R_OUT                                                            # parede sul
for dx in (-1, 0, 1):
    for y in range(GROUND + 1, GROUND + 5):
        put(C + dx, y, S, "air")
stairs(C - 1, GROUND + 4, S, "stone_brick_stairs", "east", "top")        # arco
stairs(C + 1, GROUND + 4, S, "stone_brick_stairs", "west", "top")
put(C, GROUND + 5, S, "chiseled_stone_bricks")


def window(face, y0, y1, half):
    """Janela no meio de uma face reta: face = 'n', 's', 'e' ou 'w'; largura 2*half+1."""
    for i in range(-half, half + 1):
        for y in range(y0, y1 + 1):
            x, z = {"n": (C + i, C - R_OUT), "s": (C + i, C + R_OUT), "e": (C + R_OUT, C + i), "w": (C - R_OUT, C + i)}[face]
            put(x, y, z, "glass_pane")


for f in "new":
    window(f, GROUND + 3, GROUND + 5, 0)                                 # térreo
for fy in FLOORS[1:3]:
    for f in "nsew":
        window(f, fy + 3, fy + 5, 1)                                     # biblioteca e estudo
for f in "nsew":
    window(f, FLOORS[-1] + 3, HALL_TOP - 3, 1)                           # salão do altar: janelas altas

# ---------- térreo: salão de entrada ----------
fy = GROUND
for dx, dz in cells:
    if not octo(dx, dz, R_OUT - 1) or octo(dx, dz, R_OUT - 2):
        continue                                                         # só junto à parede
    if dz >= R_OUT - 2 and abs(dx) <= 2:
        continue                                                         # entrada livre
    if abs(dx) <= 1 or abs(dz) <= 1:
        continue                                                         # embaixo das janelas
    for y in range(fy + 1, fy + 4):
        put(C + dx, y, C + dz, "bookshelf")
for dz in range(3, R_OUT):                                               # tapete da porta até a escada
    for dx in (-1, 0, 1):
        put(C + dx, fy + 1, C + dz, "red_carpet")
for (dx, dz) in ((4, 4), (-4, 4), (4, -4), (-4, -4)):
    put(C + dx, fy + 1, C + dz, "lantern", hanging=False, waterlogged=False)
put(C + 4, fy + 1, C, "lectern", facing="west", has_book=False, powered=False)
put(C - 4, fy + 1, C, "lectern", facing="east", has_book=False, powered=False)

# ---------- biblioteca ----------
fy = FLOORS[1]
for dx, dz in cells:
    if octo(dx, dz, R_OUT - 1) and not octo(dx, dz, R_OUT - 2) and not (abs(dx) <= 1 or abs(dz) <= 1):
        for y in range(fy + 1, fy + 5):
            put(C + dx, y, C + dz, "bookshelf")
for dx, dz in ((4, 0), (-4, 0), (0, 4), (0, -4)):                        # estantes em ilha
    for y in range(fy + 1, fy + 3):
        put(C + dx, y, C + dz, "bookshelf")
put(C + 4, fy + 1, C + 4, "enchanting_table")
put(C - 4, fy + 1, C - 4, "chest", facing="south", type="single", waterlogged=False)
for (dx, dz) in ((4, -4), (-4, 4)):
    put(C + dx, fy + 1, C + dz, "candle", candles=3, lit=True, waterlogged=False)
put(C, fy + 1, C + 5, "lantern", hanging=False, waterlogged=False)

# ---------- sala de estudo ----------
fy = FLOORS[2]
put(C + 4, fy + 1, C + 3, "cartography_table")
put(C + 4, fy + 1, C + 4, "crafting_table")
put(C - 4, fy + 1, C + 4, "brewing_stand", has_bottle_0=False, has_bottle_1=False, has_bottle_2=False)
for (dx, dz) in ((-5, -2), (-5, -1), (-5, 1), (-5, 2)):
    put(C + dx, fy + 1, C + dz, "barrel", facing="up", open=False)
for (dx, dz) in ((5, -2), (5, 2), (-2, -5), (2, -5)):
    for y in range(fy + 1, fy + 4):
        put(C + dx, y, C + dz, "bookshelf")
for (dx, dz) in ((4, -4), (-4, -4), (4, 4)):
    put(C + dx, fy + 1, C + dz, "lantern", hanging=False, waterlogged=False)
for (dx, dz) in ((-3, 4), (3, -5)):
    put(C + dx, fy + 2, C + dz, "cobweb")

# ---------- salão do altar ----------
fy = FLOORS[-1]
for dx, dz in cells:                                                     # círculo de runas no chão
    r = math.hypot(dx, dz)
    if octo(dx, dz, R_OUT - 1) and 3.6 <= r <= 4.4:
        put(C + dx, fy, C + dz, "crying_obsidian" if (dx * 3 + dz) % 4 == 0 else "polished_blackstone_bricks")
for dx in (-1, 0, 1):                                                    # tablado
    for dz in (-1, 0, 1):
        put(C + dx, fy + 1, C + dz, "chiseled_deepslate" if dx == 0 and dz == 0 else "polished_deepslate")
for (dx, dz, f) in ((0, -2, "south"), (0, 2, "north"), (-2, 0, "east"), (2, 0, "west")):
    if (dx, dz) not in last:
        stairs(C + dx, fy + 1, C + dz, "polished_deepslate_stairs", f)   # degraus de subir no tablado
put(C, fy + 2, C, "chrono_bubble:grimoire_altar")
for a in range(8):                                                       # cristais de ametista em volta
    ang = a * math.pi / 4
    dx, dz = round(math.cos(ang) * 5), round(math.sin(ang) * 5)
    if octo(dx, dz, R_OUT - 1) and (dx, dz) not in last:
        put(C + dx, fy + 1, C + dz, "amethyst_cluster", facing="up", waterlogged=False)
for (dx, dz) in ((5, 5), (-5, 5), (5, -5), (-5, -5)):
    if octo(dx, dz, R_OUT - 1):
        put(C + dx, fy + 1, C + dz, "lantern", hanging=False, waterlogged=False)
# varanda em volta, do lado de fora
for dx, dz in cells:
    if octo(dx, dz, R_OUT + 1) and not octo(dx, dz, R_OUT):
        put(C + dx, fy, C + dz, "polished_deepslate")
        put(C + dx, fy + 1, C + dz, "dark_oak_fence")
        put(C + dx, fy - 1, C + dz, "deepslate_brick_stairs" if False else "deepslate_bricks")
for dx in (-1, 0, 1):                                                    # porta para a varanda (sul)
    for y in (fy + 1, fy + 2, fy + 3):
        put(C + dx, y, S, "air")
    put(C + dx, fy + 1, S + 1, "dark_oak_fence")

# ---------- telhado em cone e agulha ----------
ROOF = 18                                                                # o raio diminui 1 a cada 2 blocos: cone pontudo
for i in range(ROOF):
    y = HALL_TOP + 1 + i
    r = R_OUT + 1 - i // 2
    for dx, dz in cells:
        if r >= 0 and octo(dx, dz, r) and not octo(dx, dz, r - 2):
            put(C + dx, y, C + dz, "deepslate_tiles" if (i // 2) % 2 == 0 else "deepslate_bricks")
TIP = HALL_TOP + ROOF + 1
for y in range(TIP, TIP + 4):
    put(C, y, C, "polished_deepslate")
put(C, TIP + 4, C, "chiseled_deepslate")
for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
    put(C + dx, TIP + 4, C + dz, "lantern", hanging=False, waterlogged=False)
for y in range(TIP + 5, TIP + 9):
    put(C, y, C, "end_rod", facing="up")

# ---------- liga vidraças e cercas aos vizinhos ----------
CONNECT = ("glass_pane", "iron_bars")
NOT_SOLID = ("air", "glass_pane", "fence", "lantern", "carpet", "stairs", "slab", "candle", "cobweb", "end_rod",
             "amethyst_cluster", "lectern", "chest", "brewing_stand", "enchanting_table", "grimoire_altar", "iron_bars")


def solid(name):
    return name not in ("air",) and not any(k in name for k in NOT_SOLID)


for (x, y, z), (name, props) in list(blocks.items()):
    is_pane = name in CONNECT
    is_fence = name.endswith("_fence")
    if not (is_pane or is_fence):
        continue
    for side, (ox, oz) in (("north", (0, -1)), ("south", (0, 1)), ("east", (1, 0)), ("west", (-1, 0))):
        other = get(x + ox, y, z + oz)
        if is_pane:
            link = other in CONNECT or solid(other)
        else:
            link = other.endswith("_fence") or solid(other)
        props[side] = "true" if link else "false"
    props["waterlogged"] = "false"

# ---------- grava ----------
palette, index = [], {}
blist = []
for (x, y, z), (name, props) in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
    key = (name, tuple(sorted(props.items())))
    if key not in index:
        entry = {"id": name if ":" in name else "minecraft:" + name}       # formato da 26.3: "id" e "properties"
        if props:
            entry["properties"] = dict(props)
        index[key] = len(palette)
        palette.append(entry)
    b = {"pos": [x, y, z], "state": index[key]}
    if name == "chest":
        b["nbt"] = {"id": "minecraft:chest", "LootTable": "minecraft:chests/stronghold_library"}
    blist.append(b)


def display(item, pos, scale, block=None):
    return {
        "pos": [pos[0], pos[1], pos[2]],
        "blockPos": block or [int(pos[0]), int(pos[1]), int(pos[2])],
        "nbt": {
            "id": "minecraft:item_display",
            "item": {"id": item, "count": 1},
            "item_display": "ground",
            "billboard": "vertical",
            "brightness": {"sky": 15, "block": 15},
            "transformation": {
                "left_rotation": [nbt.Float(0.0), nbt.Float(0.0), nbt.Float(0.0), nbt.Float(1.0)],
                "right_rotation": [nbt.Float(0.0), nbt.Float(0.0), nbt.Float(0.0), nbt.Float(1.0)],
                "translation": [nbt.Float(0.0), nbt.Float(0.0), nbt.Float(0.0)],
                "scale": [nbt.Float(scale), nbt.Float(scale), nbt.Float(scale)],
            },
        },
    }


fy = FLOORS[-1]
entities = [display("chrono_bubble:time_grimoire", (C + 0.5, fy + 3.4, C + 0.5), 1.6)]
for a in range(4):                                                       # cristais flutuando
    ang = a * math.pi / 2 + math.pi / 4
    entities.append(display("minecraft:amethyst_cluster", (C + 0.5 + math.cos(ang) * 3, fy + 6.5, C + 0.5 + math.sin(ang) * 3), 1.4))

root = {"DataVersion": DATA_VERSION, "size": [W, H, D], "palette": palette, "blocks": blist, "entities": entities}
os.makedirs(os.path.dirname(OUT), exist_ok=True)
nbt.save(OUT, root)
print("blocos:", len(blist), "paleta:", len(palette))
