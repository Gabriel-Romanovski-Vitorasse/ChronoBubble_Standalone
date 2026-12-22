"""Gera as peças da Masmorra Arcana (data/chrono_bubble/structure/dungeon/*.nbt) — ESBOÇO.

Uso (na raiz do repositório): python3 tools/structures/make_dungeon.py [pasta_das_previas]
Com a pasta, também desenha cada peça (preview_structure) e um exemplo de dungeon montada (layout.png).

Tema: ruínas mágicas antigas embaixo da terra — ardósia escura e pedra negra, runas de obsidiana chorona (brilho roxo),
cristais de ametista e lanternas de alma (luz azul). Desenho nosso.

Módulo: salas de 15x15 (altura 9: piso em y=0, teto em y=8), corredores de 5 de largura (3 por dentro, altura 4 por
dentro). As passagens ficam no meio de cada lado (x ou z de 6 a 8, y de 1 a 4), então as peças se encaixam umas nas
outras. Nesta etapa (esboço) ainda não há os blocos de encaixe do jogo (jigsaw): eles entram quando o desenho for aprovado.

Peças: entrada (ruína na superfície com escada em espiral descendo), corredor reto, cruzamento, curva, sala de
armadilhas, sala de selos, sala de monstros, biblioteca perdida, cofre e a arena do chefe.
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(__file__))
import nbt  # noqa: E402

OUT = "src/main/resources/data/chrono_bubble/structure/dungeon/"
DATA_VERSION = 5023                     # Minecraft 26.3
R, H = 15, 9                            # sala: 15x15, altura 9
DOOR = (6, 8)                           # passagem: do 6 ao 8 (3 de largura)
DOOR_H = 4
NS = "chrono_bubble:"
MAIN = 10                               # o caminho principal (at\u00e9 o chefe) \u00e9 montado antes das salas dos lados

NOT_SOLID = ("air", "glass_pane", "fence", "lantern", "carpet", "stairs", "slab", "candle", "cobweb", "end_rod",
             "amethyst_cluster", "lectern", "chest", "iron_bars", "chain", "torch", "button", "pressure_plate")


class Piece:
    def __init__(self, name, w, h, d, seed=1):
        self.name, self.w, self.h, self.d = name, w, h, d
        self.blocks = {}
        self.rnd = random.Random(seed)
        self.chests = {}                                                 # posição -> tabela de loot
        self.jigsaws = {}                                                # posição -> dados do bloco de encaixe

    def put(self, x, y, z, name, **props):
        if 0 <= x < self.w and 0 <= y < self.h and 0 <= z < self.d:
            self.blocks[(x, y, z)] = (name, {k: str(v).lower() if isinstance(v, bool) else str(v) for k, v in props.items()})

    def get(self, x, y, z):
        return self.blocks.get((x, y, z), ("air", {}))[0]

    def fill(self, x0, y0, z0, x1, y1, z1, name, **props):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.put(x, y, z, name, **props)

    # ---------- materiais com variação (para parecer antigo) ----------
    def wall(self):
        r = self.rnd.random()
        return "cracked_deepslate_bricks" if r < 0.18 else "deepslate_tiles" if r < 0.3 else "deepslate_bricks"

    def floor(self):
        r = self.rnd.random()
        return "cracked_polished_blackstone_bricks" if r < 0.2 else "polished_blackstone_bricks"

    def stairs(self, x, y, z, facing, half="bottom", name="deepslate_brick_stairs"):
        self.put(x, y, z, name, facing=facing, half=half, shape="straight", waterlogged=False)

    # ---------- casca de uma sala ----------
    def room_shell(self, doors="nsew", h=H):
        """Sala oca: piso, paredes, teto, pilares nos cantos e as passagens pedidas (n, s, e, w)."""
        w, d = self.w, self.d
        for x in range(w):
            for z in range(d):
                self.put(x, 0, z, self.floor())
                self.put(x, h - 1, z, "deepslate_tiles")
                for y in range(1, h - 1):
                    edge = x in (0, w - 1) or z in (0, d - 1)
                    self.put(x, y, z, self.wall() if edge else "air")
        for cx, cz in ((1, 1), (w - 2, 1), (1, d - 2), (w - 2, d - 2)):    # pilares nos cantos
            for y in range(1, h - 1):
                self.put(cx, y, cz, "chiseled_deepslate" if y % 3 == 0 else "polished_deepslate")
        for y in (1, h - 2):                                               # rodapé e faixa do teto
            for i in range(1, w - 1):
                for (x, z) in ((i, 0), (i, d - 1)):
                    if self.get(x, y, z) != "air":
                        self.put(x, y, z, "polished_deepslate")
            for i in range(1, d - 1):
                for (x, z) in ((0, i), (w - 1, i)):
                    if self.get(x, y, z) != "air":
                        self.put(x, y, z, "polished_deepslate")
        self.doors(doors)

    def doors(self, which):
        mx, mz = self.w // 2, self.d // 2
        for side in which:
            for i in range(-1, 2):
                for y in range(1, DOOR_H + 1):
                    x, z = {"n": (mx + i, 0), "s": (mx + i, self.d - 1), "w": (0, mz + i), "e": (self.w - 1, mz + i)}[side]
                    self.put(x, y, z, "air")
            # arco por cima da passagem
            x, z = {"n": (mx, 0), "s": (mx, self.d - 1), "w": (0, mz), "e": (self.w - 1, mz)}[side]
            self.put(x, DOOR_H + 1, z, "chiseled_deepslate")

    def rune_floor(self, cx, cz, r, rune="crying_obsidian"):
        """Círculo de runas no chão (anel com marcas)."""
        for x in range(self.w):
            for z in range(self.d):
                dist = math.hypot(x - cx, z - cz)
                if r - 0.5 <= dist <= r + 0.5:
                    self.put(x, 0, z, rune if (x * 3 + z) % 4 == 0 else "polished_blackstone")

    def light(self, x, y, z):
        self.put(x, y, z, "soul_lantern", hanging=False, waterlogged=False)

    def webs(self, n):
        for _ in range(n):
            x, y, z = self.rnd.randrange(1, self.w - 1), self.rnd.randrange(1, self.h - 1), self.rnd.randrange(1, self.d - 1)
            if self.get(x, y, z) == "air" and self.get(x, y - 1, z) != "air":
                self.put(x, y, z, "cobweb")

    def jig(self, x, y, z, facing, name, target="minecraft:empty", pool="minecraft:empty", final="minecraft:air", priority=0):
        """Bloco de encaixe (jigsaw): por ele o jogo liga esta peça a outra. {@code name} é o tipo deste encaixe; daqui
        sai uma peça de {@code pool} que tenha um encaixe chamado {@code target}. Depois vira {@code final}."""
        self.put(x, y, z, "jigsaw", orientation=facing + "_up")
        self.jigsaws[(x, y, z)] = {"id": "minecraft:jigsaw", "name": name, "target": target, "pool": pool,
                                   "final_state": final, "joint": "aligned", "placement_priority": priority, "selection_priority": 0}

    def door_jig(self, side, name, target="minecraft:empty", pool="minecraft:empty", final="minecraft:air", priority=0):
        """Encaixe no meio de uma passagem (n, s, e, w), no nível do chão + 1, virado para fora."""
        mx, mz = self.w // 2, self.d // 2
        x, z, f = {"n": (mx, 0, "north"), "s": (mx, self.d - 1, "south"), "w": (0, mz, "west"), "e": (self.w - 1, mz, "east")}[side]
        self.jig(x, 1, z, f, name, target, pool, final, priority)

    def room_doors(self, sides):
        """Portas comuns de sala: qualquer uma pode ser a de entrada; as outras levam a corredores."""
        for side in sides:
            self.door_jig(side, NS + "room_in", NS + "door", NS + "dungeon/corridors")

    def chest(self, x, y, z, facing, loot):
        self.put(x, y, z, "chest", facing=facing, type="single", waterlogged=False)
        self.chests[(x, y, z)] = loot

    # ---------- grava ----------
    def connect(self):
        """Liga vidraças, barras e cercas aos vizinhos (o jogo não recalcula ao colocar a estrutura)."""
        for (x, y, z), (name, props) in list(self.blocks.items()):
            pane, fence = name in ("glass_pane", "iron_bars") or name.endswith("stained_glass_pane"), name.endswith("_fence")
            if not (pane or fence):
                continue
            for side, (ox, oz) in (("north", (0, -1)), ("south", (0, 1)), ("east", (1, 0)), ("west", (-1, 0))):
                o = self.get(x + ox, y, z + oz)
                solid = o != "air" and not any(k in o for k in NOT_SOLID)
                props[side] = "true" if (o == name or solid or (pane and "pane" in o)) else "false"
            props["waterlogged"] = "false"

    def save(self):
        self.connect()
        palette, index, blist = [], {}, []
        for (x, y, z), (name, props) in sorted(self.blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
            key = (name, tuple(sorted(props.items())))
            if key not in index:
                entry = {"id": name if ":" in name else "minecraft:" + name}
                if props:
                    entry["properties"] = dict(props)
                index[key] = len(palette)
                palette.append(entry)
            b = {"pos": [x, y, z], "state": index[key]}
            if (x, y, z) in self.chests:
                b["nbt"] = {"id": "minecraft:chest", "LootTable": self.chests[(x, y, z)]}
            if (x, y, z) in self.jigsaws:
                b["nbt"] = self.jigsaws[(x, y, z)]
            if name == "spawner":
                # _mob: um ou mais ids separados por vírgula ("zombie" vira "minecraft:zombie"); com mais de um, o
                # spawner sorteia entre eles a cada leva
                mobs = [m if ":" in m else "minecraft:" + m for m in props.pop("_mob", "zombie").split(",")]
                b["nbt"] = {"id": "minecraft:mob_spawner", "SpawnData": {"entity": {"id": mobs[0]}},
                            "SpawnPotentials": [{"data": {"entity": {"id": m}}, "weight": 1} for m in mobs]}
            blist.append(b)
        root = {"DataVersion": DATA_VERSION, "size": [self.w, self.h, self.d], "palette": palette, "blocks": blist, "entities": []}
        os.makedirs(OUT, exist_ok=True)
        nbt.save(OUT + self.name + ".nbt", root)
        return OUT + self.name + ".nbt"


# ======================================================================================================================
# peças
# ======================================================================================================================

def entrance():
    """Ruína na superfície (pilares quebrados em volta de um poço) e uma escada em espiral descendo até o salão de
    entrada, lá embaixo. A saída do salão é a passagem sul."""
    depth = 20                                       # quanto o salão fica abaixo da superfície
    p = Piece("entrance", R, depth + H + 6, R, seed=11)
    top = depth + H - 1                              # nível do chão lá em cima
    # salão de baixo
    sub = Piece("tmp", R, H, R, seed=12)
    sub.room_shell("s")
    for k, v in sub.blocks.items():
        p.blocks[k] = v
    # poço da escada: do teto do salão até a superfície
    for y in range(H - 1, top + 1):
        for x in range(3, 12):
            for z in range(3, 12):
                edge = x in (3, 11) or z in (3, 11)
                p.put(x, y, z, p.wall() if edge else "air")
    for y in range(1, top + 1):                       # coluna central
        for x in (6, 7, 8):
            for z in (6, 7, 8):
                p.put(x, y, z, "polished_deepslate" if y % 4 else "chiseled_deepslate")
    ring = [(0, 2), (1, 2), (2, 2), (2, 1), (2, 0), (2, -1), (2, -2), (1, -2), (0, -2), (-1, -2), (-2, -2), (-2, -1),
            (-2, 0), (-2, 1), (-2, 2), (-1, 2)]
    facing = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}
    # descendo da superfície: o degrau k fica em y = top - k
    for k in range(top):
        dx, dz = ring[k % 16]
        px, pz = ring[(k - 1) % 16]
        y = top - k
        if y < 1:
            break
        # o degrau "sobe" para o lado de onde se vem (quem desce anda para o próximo)
        p.stairs(7 + dx, y, 7 + dz, facing[(px - dx, pz - dz)] if k else "south")
        for yy in (y + 1, y + 2, y + 3):
            if p.get(7 + dx, yy, 7 + dz) not in ("air",) and "stairs" not in p.get(7 + dx, yy, 7 + dz) and yy <= top:
                p.put(7 + dx, yy, 7 + dz, "air")
    for y in range(H - 1, top + 1, 4):               # luz no poço
        p.light(4, y + 1, 4)
    # ruína em cima: chão rachado, pilares quebrados e arcos
    for x in range(R):
        for z in range(R):
            dist = math.hypot(x - 7, z - 7)
            if dist <= 7.3 and not (3 < x < 11 and 3 < z < 11):
                p.put(x, top, z, "cracked_stone_bricks" if p.rnd.random() < 0.4 else "mossy_stone_bricks")
    for a in range(8):
        ang = a * math.pi / 4
        x, z = round(7 + math.cos(ang) * 6), round(7 + math.sin(ang) * 6)
        for y in range(top + 1, top + 2 + (a * 5) % 5):                  # alturas diferentes (quebrados)
            p.put(x, y, z, "chiseled_stone_bricks" if y == top + 1 else "stone_bricks")
    for x in range(4, 11):                                               # arco sobre o poço
        p.put(x, top + 5, 3, "stone_bricks")
        p.put(x, top + 5, 11, "mossy_stone_bricks")
    for y in range(top + 1, top + 5):
        for x, z in ((3, 3), (11, 3), (3, 11), (11, 11)):
            p.put(x, y, z, "stone_bricks")
    p.put(7, top + 1, 2, "crying_obsidian")                              # uma runa que brilha na ruína
    p.webs(10)
    p.door_jig("s", NS + "entrance", NS + "door", NS + "dungeon/to_hub", priority=MAIN)   # sai sempre para o cruzamento
    return p


def corridor(name="corridor", target=NS + "room_in", pool=NS + "dungeon/rooms"):
    """Corredor reto. A ponta norte (encaixe "door") liga na peça de onde ele sai; a ponta sul leva a {@code pool}.
    As variantes levam sempre ao cruzamento, à sala de selos ou à arena do chefe (o caminho garantido)."""
    p = Piece(name, 5, DOOR_H + 2, R, seed=21)
    for z in range(R):
        for x in range(5):
            p.put(x, 0, z, p.floor())
            p.put(x, DOOR_H + 1, z, "deepslate_tiles")
            for y in range(1, DOOR_H + 1):
                p.put(x, y, z, p.wall() if x in (0, 4) else "air")
    for z in (3, 11):                                                    # arcos e luzes
        for y in range(1, DOOR_H + 1):
            p.put(0, y, z, "polished_deepslate")
            p.put(4, y, z, "polished_deepslate")
        p.put(1, DOOR_H, z, "deepslate_brick_slab", type="top", waterlogged=False)
        p.put(3, DOOR_H, z, "deepslate_brick_slab", type="top", waterlogged=False)
    p.light(1, 1, 7)
    p.put(4, 2, 7, "crying_obsidian")
    p.webs(3)
    p.jig(2, 1, 0, "north", NS + "door")
    p.jig(2, 1, R - 1, "south", NS + "corridor_out", target, pool, priority=0 if name == "corridor" else MAIN)
    return p


def crossing(name="crossing", hub=None):
    """Cruzamento. Os dois do caminho principal ficam colados: o primeiro ({@code hub="a"}) leva às câmaras da Sentinela
    (leste) e do Espectro (oeste); o segundo ("b"), à câmara do Mago (leste) e à biblioteca da Ordem (oeste), e segue
    para os selos. O comum (crossroom, sem hub) é uma sala qualquer de 4 portas."""
    p = Piece(name, R, H, R, seed=31)
    p.room_shell("nsew")
    p.rune_floor(7, 7, 3)
    for x, z in ((4, 4), (10, 4), (4, 10), (10, 10)):
        for y in range(1, H - 1):
            p.put(x, y, z, "polished_deepslate")
        p.light(x, 1, z + (1 if z < 7 else -1))
    p.put(7, 0, 7, "crying_obsidian")
    p.webs(6)
    if hub:
        east, west = ("sentinel", "wraith") if hub == "a" else ("mage", "order")
        p.door_jig("n", NS + ("hub_in" if hub == "a" else "hub2_in"))
        if hub == "a":
            p.door_jig("s", NS + "hub_out", NS + "hub2_in", NS + "dungeon/hub2", priority=MAIN)
        else:
            p.door_jig("s", NS + "hub_out", NS + "door", NS + "dungeon/to_seal", priority=MAIN)
        p.door_jig("e", NS + "hub_side", NS + "door", NS + "dungeon/to_" + east, priority=MAIN - 1)
        p.door_jig("w", NS + "hub_side", NS + "door", NS + "dungeon/to_" + west, priority=MAIN - 1)
    else:
        p.room_doors("nsew")
    return p


def corner():
    p = Piece("corner", R, H, R, seed=41)
    p.room_shell("se")
    for x in range(2, 13):                                               # entulho de um desabamento no canto
        for z in range(2, 13):
            if x + z < 8:
                for y in range(1, 1 + max(0, 8 - (x + z))):
                    p.put(x, y, z, "cobbled_deepslate" if p.rnd.random() < 0.6 else "tuff")
    p.light(10, 1, 10)
    p.webs(8)
    p.room_doors("se")
    return p


def trap_room():
    """Armadilhas: um fosso de magma no meio com uma passarela estreita, placas de pressão que disparam flechas dos
    dispensers nas paredes, e grades."""
    p = Piece("trap_room", R, H, R, seed=51)
    p.room_shell("ns")
    for x in range(3, 12):                                               # fosso
        for z in range(3, 12):
            if x != 7:
                p.put(x, 0, z, "magma_block")
                p.put(x, -1, z, "lava")
    for z in range(2, 13):                                               # passarela
        p.put(7, 0, z, "polished_blackstone_bricks")
        if z % 3 == 0:
            p.put(7, 1, z, "polished_blackstone_pressure_plate", powered=False)
    for z in (3, 6, 9, 12):                                              # dispensers nas paredes, mirando a passarela
        p.put(0, 2, z, "dispenser", facing="east", triggered=False)
        p.put(14, 2, z, "dispenser", facing="west", triggered=False)
    for x in (2, 12):
        for y in range(1, 4):
            p.put(x, y, 2, "iron_bars")
            p.put(x, y, 12, "iron_bars")
    p.light(2, 1, 7)
    p.light(12, 1, 7)
    p.put(7, 5, 11, "spawner", _mob="chrono_bubble:mana_wraith")         # espectros voando sobre o fosso
    p.room_doors("ns")
    return p


def guardian_room(kind):
    """Câmara de um guardião: a sala de um dos três minichefes que guardam as Pedras de Selo. No centro, a Runa do
    Guardião o invoca quando alguém entra. A porta oeste (local) liga ao cruzamento; a leste segue para salas sorteadas."""
    p = Piece("guardian_" + kind, R, H, R, seed={"sentinel": 121, "wraith": 122, "mage": 123}[kind])
    p.room_shell("ew")
    p.rune_floor(7, 7, 4)
    p.put(7, 0, 7, NS + "guardian_rune", guardian=kind)
    if kind == "sentinel":                                               # salão de estátuas: blocos pesados, espaço aberto
        for z in (2, 12):
            for x in (4, 7, 10):
                p.put(x, 1, z, "polished_blackstone")
                p.put(x, 2, z, "chiseled_deepslate")
                p.put(x, 3, z, "deepslate_brick_wall", up=True, north="none", south="none", east="none", west="none", waterlogged=False)
        for x, z in ((3, 4), (11, 4), (3, 10), (11, 10)):
            p.light(x, 1, z)
    elif kind == "wraith":                                               # cripta: colunas e cristais, para quebrar a visão
        for x, z in ((4, 4), (10, 4), (4, 10), (10, 10)):
            for y in range(1, H - 1):
                p.put(x, y, z, "amethyst_block" if y % 3 == 2 else "polished_deepslate")
        for x, z in ((2, 5), (12, 9), (5, 12), (9, 2)):
            p.put(x, 1, z, "amethyst_cluster", facing="up", waterlogged=False)
        p.light(2, 1, 2 + 1)
        p.light(12, 1, 11)
        p.webs(14)
    else:                                                                # escritório saqueado: estantes e um tablado
        for x in range(3, 12):
            if x != 7:
                for y in range(1, 4):
                    p.put(x, y, 2, "bookshelf" if (x + y) % 4 else "cobweb")
        for x in range(4, 11):
            p.put(x, 1, 12, "polished_deepslate")
        p.put(7, 2, 12, "lectern", facing="north", has_book=False, powered=False)
        for x in (4, 10):
            p.put(x, 2, 12, "candle", candles=4, lit=True, waterlogged=False)
        p.light(2, 1, 11)
        p.light(12, 1, 11)
    p.door_jig("w", NS + kind + "_in")
    p.door_jig("e", NS + "guardian_out", NS + "door", NS + "dungeon/corridors")
    return p


def seal_room():
    """Selos: a passagem sul é fechada pela Parede Selada (não quebra). Três pedestais, um para cada Pedra de Selo
    (Sentinela, Espectro, Mago); com as três no lugar, a parede se desfaz e a arena do chefe se abre."""
    p = Piece("seal_room", R, H, R, seed=61)
    p.room_shell("ns")
    for i in range(-1, 2):                                               # a parede selada (no lugar da porta sul)
        for y in range(1, DOOR_H + 1):
            p.put(7 + i, y, R - 1, NS + "sealed_wall")
    p.rune_floor(7, 7, 5)
    p.rune_floor(7, 7, 2)
    for (x, z, kind) in ((3, 8, "sentinel"), (7, 5, "wraith"), (11, 8, "mage")):
        p.put(x, 1, z, NS + "seal_pedestal", seal=kind, filled=False)
    for x in (3, 11):
        for y in range(1, 4):                                            # moldura da parede selada
            p.put(x, y, 12, "chiseled_deepslate" if y == 3 else "polished_deepslate")
        p.put(x, 4, 12, "amethyst_cluster", facing="up", waterlogged=False)
    p.light(2, 1, 4)
    p.light(12, 1, 4)
    p.door_jig("n", NS + "seal_in")
    p.door_jig("s", NS + "seal_out", NS + "boss_in", NS + "dungeon/boss", final=NS + "sealed_wall", priority=MAIN)
    return p


def monster_room():
    """Monstros: uma jaula com um spawner no meio, pilares para se esconder e ossos e teias pelo chão."""
    p = Piece("monster_room", R, H, R, seed=71)
    p.room_shell("nsew")
    p.put(7, 2, 7, "spawner", _mob="chrono_bubble:wandering_blade,chrono_bubble:runic_knight,chrono_bubble:runic_sentinel")
    p.put(7, 1, 7, "chiseled_polished_blackstone")
    for x in (5, 9):                                                     # jaula
        for z in range(5, 10):
            for y in range(1, 5):
                p.put(x, y, z, "iron_bars")
    for z in (5, 9):
        for x in range(5, 10):
            for y in range(1, 5):
                p.put(x, y, z, "iron_bars")
    for y in range(1, 5):
        p.put(7, y, 5, "air")                                            # a jaula está aberta na frente
    for x, z in ((3, 3), (11, 3), (3, 11), (11, 11)):
        for y in range(1, H - 1):
            p.put(x, y, z, "deepslate_bricks")
    for _ in range(10):
        x, z = p.rnd.randrange(2, 13), p.rnd.randrange(2, 13)
        if p.get(x, 1, z) == "air":
            p.put(x, 1, z, "bone_block", axis="x")
    p.webs(12)
    p.light(2, 1, 12)
    p.room_doors("nsew")
    return p


def library():
    """Biblioteca perdida: estantes altas, atris, velas, um baú de livros e uma mesa de encantamento quebrada."""
    p = Piece("library", R, H, R, seed=81)
    p.room_shell("nsew")
    for x in (2, 12):                                                    # estantes nas paredes
        for z in range(2, 13):
            if 6 <= z <= 8:
                continue
            for y in range(1, 6):
                p.put(x, y, z, "bookshelf")
    for z in (4, 10):                                                    # estantes em ilha
        for x in range(4, 11):
            if x == 7:
                continue
            for y in range(1, 3):
                p.put(x, y, z, "bookshelf")
    p.put(7, 1, 7, "enchanting_table")
    p.put(5, 1, 7, "lectern", facing="east", has_book=False, powered=False)
    p.put(9, 1, 7, "lectern", facing="west", has_book=False, powered=False)
    for x, z in ((4, 6), (10, 8), (4, 12)):
        p.put(x, 1, z, "candle", candles=3, lit=True, waterlogged=False)
    p.chest(11, 1, 12, "west", "minecraft:chests/stronghold_library")
    p.webs(10)
    p.room_doors("nsew")
    return p


def order_library():
    """Biblioteca da Ordem (sempre existe): quatro Estantes da Ordem escondem a Chave Arcana (só uma a tem; as outras
    mordem). A porta oeste dá no cofre, atrás da Porta Arcana."""
    p = Piece("order_library", R, H, R, seed=131)
    p.room_shell("ew")
    for z in (1, 13):                                                    # estantes altas nas paredes norte e sul
        for x in range(2, 13):
            for y in range(1, 6):
                p.put(x, y, z, "bookshelf")
    for x in (4, 10):                                                    # estantes em ilha
        for z in (3, 4, 5, 9, 10, 11):
            for y in range(1, 4):
                p.put(x, y, z, "bookshelf")
    for x, y, z in ((3, 2, 1), (11, 2, 1), (3, 2, 13), (11, 2, 13)):
        p.put(x, y, z, NS + "order_bookshelf", facing="south" if z == 1 else "north", searched=False)
    p.rune_floor(7, 7, 2)
    p.put(7, 1, 4, "lectern", facing="south", has_book=False, powered=False)
    for x, z in ((6, 4), (8, 4), (7, 11)):
        p.put(x, 1, z, "candle", candles=3, lit=True, waterlogged=False)
    p.light(2, 1, 10)
    p.light(12, 1, 4)
    p.webs(6)
    p.door_jig("e", NS + "order_in")
    p.door_jig("w", NS + "order_out", NS + "vault_in", NS + "dungeon/vault", priority=MAIN - 1)
    return p


def vault():
    """Cofre da Ordem, atrás da biblioteca: a Porta Arcana (não quebra) só abre com a Chave Arcana desta masmorra."""
    p = Piece("vault", R, H, R, seed=91)
    p.room_shell("e")
    for i in range(-1, 2):
        for y in range(1, DOOR_H + 1):
            p.put(R - 1, y, 7 + i, NS + "arcane_door", keyhole=(i == 0 and y == 2))
    for x in range(3, 8):                                                # tablado
        for z in range(4, 11):
            p.put(x, 1, z, "polished_deepslate")
    for z in (5, 7, 9):
        p.chest(4, 2, z, "east", NS + "chests/dungeon_vault")
    for x, z in ((3, 3), (9, 3), (3, 11), (9, 11)):
        p.put(x, 1, z, "amethyst_cluster", facing="up", waterlogged=False)
    p.rune_floor(10, 7, 2)
    p.light(12, 1, 2)
    p.light(12, 1, 12)
    p.door_jig("e", NS + "vault_in", final=NS + "arcane_door[keyhole=false]")
    return p


def boss_room():
    """Arena do chefe (Cavaleiro do Vazio): sal\u00e3o redondo de ~27 blocos com c\u00fapula. No ch\u00e3o, dois c\u00edrculos de runas
    roxas e um tablado no centro; seis pilares quebrados em volta (de alturas diferentes, com entulho) para se esconder;
    no fundo (sul) um trono vazio sobre degraus; no alto da c\u00fapula, uma fenda do vazio selada (na fase 3 do chefe ela
    se abre). Luz fraca de lanternas de alma. A porta fica ao norte."""
    w, h = 29, 17
    c = 14
    p = Piece("boss_room", w, h, w, seed=101)
    R = 13.0
    for x in range(w):
        for z in range(w):
            d = math.hypot(x - c, z - c)
            if d > R + 1.2:                                                  # cantos: pedra maci\u00e7a
                for y in range(h):
                    p.put(x, y, z, "deepslate_tiles")
                continue
            p.put(x, 0, z, p.floor())
            top = int(round(7 + math.sqrt(max(0.0, R * R - min(d, R) ** 2)) * 0.62))   # altura da c\u00fapula aqui
            for y in range(1, h):
                if d > R:                                                    # parede redonda
                    p.put(x, y, z, "polished_deepslate" if y in (1, 6) else p.wall())
                elif y >= top:
                    p.put(x, y, z, "deepslate_tiles" if y == top else "deepslate_tiles")
                else:
                    p.put(x, y, z, "air")
    p.rune_floor(c, c, 10)
    p.rune_floor(c, c, 6)
    for x in range(c - 2, c + 3):                                            # tablado do centro
        for z in range(c - 2, c + 3):
            p.put(x, 0, z, "chiseled_deepslate" if (x + z) % 2 else "polished_blackstone")
    p.put(c, 0, c, "crying_obsidian")
    # seis pilares quebrados com entulho
    heights = [12, 7, 10, 5, 11, 8]
    for i in range(6):
        ang = math.pi / 6 + i * math.pi / 3
        x, z = round(c + math.cos(ang) * 9.5), round(c + math.sin(ang) * 9.5)
        for dx in (0, 1):
            for dz in (0, 1):
                for y in range(1, heights[i] + (1 if (dx + dz) % 2 else 0)):
                    p.put(x + dx, y, z + dz, "chiseled_deepslate" if y % 4 == 0 else "deepslate_bricks")
        for _ in range(4):                                                   # entulho em volta da base
            rx, rz = x + p.rnd.choice((-1, 2)), z + p.rnd.randint(-1, 2)
            if p.get(rx, 1, rz) == "air":
                p.put(rx, 1, rz, p.rnd.choice(["cobbled_deepslate", "deepslate_brick_slab", "cracked_deepslate_bricks"]))
        p.light(x + (2 if x < c else -1), 1, z)
    # trono vazio no fundo (sul), sobre tr\u00eas degraus
    tz = 23
    for step in range(3):
        for x in range(c - 4 + step, c + 5 - step):
            for z in range(tz - 2 + step, tz + 4):
                p.put(x, step + 1, z, "polished_blackstone_bricks")
    for x in range(c - 1, c + 2):
        p.put(x, 4, tz + 1, "polished_blackstone")                           # assento
        for y in range(4, 10):
            p.put(x, y, tz + 2, "polished_blackstone" if y < 9 else "chiseled_polished_blackstone")   # encosto alto
    p.put(c, 7, tz + 1, "crying_obsidian")
    for x in (c - 2, c + 2):                                                 # bra\u00e7os do trono
        p.put(x, 4, tz + 1, "polished_blackstone_wall", up=True, north="none", south="none", east="none", west="none", waterlogged=False)
        p.put(x, 5, tz + 1, "amethyst_cluster", facing="up", waterlogged=False)
    # fenda do vazio selada no alto da c\u00fapula
    for x in range(w):
        for z in range(w):
            d = math.hypot(x - c, z - c)
            if d <= 2.6:
                for y in range(h - 1, 0, -1):
                    if p.get(x, y - 1, z) == "air" and p.get(x, y, z) != "air":
                        p.put(x, y, z, "crying_obsidian" if d > 1.4 else "obsidian")
                        break
    for i in range(6):                                                       # lanternas penduradas na c\u00fapula
        ang = i * math.pi / 3
        x, z = round(c + math.cos(ang) * 6), round(c + math.sin(ang) * 6)
        for y in range(h - 1, 0, -1):
            if p.get(x, y, z) != "air" and p.get(x, y - 1, z) == "air":
                p.put(x, y - 1, z, "chain", axis="y", waterlogged=False)
                p.put(x, y - 2, z, "soul_lantern", hanging=True, waterlogged=False)
                break
    # passagem norte (atravessa a parede redonda)
    for x in range(c - 1, c + 2):
        for z in range(0, 3):
            for y in range(1, DOOR_H + 1):
                p.put(x, y, z, "air")
    p.put(c, DOOR_H + 1, 0, "chiseled_deepslate")
    p.webs(10)
    p.door_jig("n", NS + "boss_in")
    return p


def cap(name):
    """Tampa: uma parede que fecha uma passagem que ficou sem nada (quando não cabe outra peça)."""
    p = Piece("cap_" + name.split(":")[-1], 5, DOOR_H + 2, 1, seed=111)
    for x in range(5):
        for y in range(DOOR_H + 2):
            p.put(x, y, 0, p.wall())
    p.jig(2, 1, 0, "south", name, final="minecraft:deepslate_bricks")
    return p


PIECES = [entrance, corridor, lambda: crossing("crossing", "a"), corner, trap_room, seal_room, monster_room, library, vault,
          boss_room, order_library, *[(lambda k=k: guardian_room(k)) for k in ("sentinel", "wraith", "mage")],
          lambda: crossing("crossing2", "b"),
          *[(lambda k=k: corridor("corridor_" + k, NS + k + "_in", NS + "dungeon/" + k)) for k in ("sentinel", "wraith", "mage", "order")],
          lambda: corridor("corridor_hub", NS + "hub_in", NS + "dungeon/hub"),
          lambda: corridor("corridor_seal", NS + "seal_in", NS + "dungeon/seal"),
          lambda: crossing("crossroom"),
          lambda: cap(NS + "door"), lambda: cap(NS + "room_in")]

# grupos de peças (template pools): nome -> ([(peça, peso)], grupo reserva)
POOLS = {
    "start": ([("entrance", 1)], "minecraft:empty"),
    "to_hub": ([("corridor_hub", 1)], "minecraft:empty"),
    "hub": ([("crossing", 1)], "minecraft:empty"),
    "corridors": ([("corridor", 1)], NS + "dungeon/caps_door"),
    "rooms": ([("crossroom", 2), ("corner", 2), ("trap_room", 2), ("monster_room", 3), ("library", 2)],
              NS + "dungeon/caps_room"),
    "hub2": ([("crossing2", 1)], "minecraft:empty"),
    **{"to_" + k: ([("corridor_" + k, 1)], NS + "dungeon/caps_door") for k in ("sentinel", "wraith", "mage", "order")},
    **{k: ([("guardian_" + k, 1)], NS + "dungeon/caps_room") for k in ("sentinel", "wraith", "mage")},
    "order": ([("order_library", 1)], NS + "dungeon/caps_room"),
    "vault": ([("vault", 1)], NS + "dungeon/caps_room"),
    "to_seal": ([("corridor_seal", 1)], NS + "dungeon/caps_door"),
    "seal": ([("seal_room", 1)], NS + "dungeon/caps_room"),
    "boss": ([("boss_room", 1)], NS + "dungeon/caps_room"),
    "caps_door": ([("cap_door", 1)], "minecraft:empty"),
    "caps_room": ([("cap_room_in", 1)], "minecraft:empty"),
}
WORLDGEN = "src/main/resources/data/chrono_bubble/worldgen/"


def write_worldgen():
    """Grava os grupos de peças, a estrutura, o conjunto (onde/quão longe) e a lista de biomas."""
    import json
    for pool, (elements, fallback) in POOLS.items():
        data = {"fallback": fallback, "elements": [{"weight": w, "element": {
            "element_type": "minecraft:single_pool_element", "location": NS + "dungeon/" + name,
            "processors": {"processors": []}, "projection": "rigid"}} for name, w in elements]}
        path = WORLDGEN + "template_pool/dungeon/" + pool + ".json"
        os.makedirs(os.path.dirname(path), exist_ok=True)
        json.dump(data, open(path, "w"), indent=2)
    structure = {
        "type": "minecraft:jigsaw", "biomes": "#chrono_bubble:has_structure/arcane_dungeon",
        "step": "underground_structures", "spawn_overrides": {}, "terrain_adaptation": "beard_thin",
        "start_pool": NS + "dungeon/start", "size": 7, "max_distance_from_center": 116,   # + 12 do terreno = 128
        # a ruína (y = 28 da peça da entrada) fica no nível do chão; o resto, embaixo da terra
        "start_height": {"absolute": -28}, "project_start_to_heightmap": "WORLD_SURFACE_WG", "use_expansion_hack": False,
    }
    json.dump(structure, open(WORLDGEN + "structure/arcane_dungeon.json", "w"), indent=2)
    json.dump({"structures": [{"structure": NS + "arcane_dungeon", "weight": 1}],
               "placement": {"type": "minecraft:random_spread", "spacing": 48, "separation": 20, "salt": 918273645}},
              open(WORLDGEN + "structure_set/arcane_dungeons.json", "w"), indent=2)
    tag = "src/main/resources/data/chrono_bubble/tags/worldgen/biome/has_structure/arcane_dungeon.json"
    biomes = ["plains", "sunflower_plains", "forest", "birch_forest", "dark_forest", "flower_forest", "taiga",
              "old_growth_pine_taiga", "savanna", "meadow", "cherry_grove", "desert", "badlands", "snowy_plains",
              "jungle", "swamp", "windswept_hills", "grove", "snowy_taiga"]
    json.dump({"replace": False, "values": ["minecraft:" + b for b in biomes]}, open(tag, "w"), indent=2)


def rotated(piece):
    """A peça girada 90° (troca x com z): um corredor norte-sul vira leste-oeste."""
    q = Piece(piece.name + "_ew", piece.d, piece.h, piece.w)
    q.blocks = {(z, y, x): v for (x, y, z), v in piece.blocks.items()}
    return q


# dungeon de exemplo (só para a prévia): (peça, x, z) — salas de 15 com corredores de 15 entre elas
EXAMPLE = [("entrance", 0, 0), ("corridor", 5, 15), ("crossing", 0, 30), ("crossing2", 0, 45),
           ("corridor_ew", 15, 35), ("guardian_sentinel", 30, 30), ("corridor_ew", -15, 35), ("guardian_wraith", -30, 30),
           ("corridor_ew", 15, 50), ("guardian_mage", 30, 45), ("corridor_ew", -15, 50), ("order_library", -30, 45),
           ("vault", -45, 45), ("corridor_ew", 45, 35), ("monster_room", 60, 30), ("corridor_ew", -45, 35),
           ("library", -60, 30), ("corridor", 5, 60), ("seal_room", 0, 75), ("boss_room", -7, 90)]
LABELS = {"entrance": "Entrada", "crossing": "Cruzamento 1", "crossing2": "Cruzamento 2", "guardian_sentinel": "Sentinela",
          "guardian_wraith": "Espectro", "guardian_mage": "Mago", "order_library": "Bibl. da Ordem", "vault": "Cofre",
          "monster_room": "(sorteada)", "library": "(sorteada)", "seal_room": "Selos", "boss_room": "Chefe"}


def layout(pieces):
    """Monta a dungeon de exemplo: devolve (tamanho, blocos sem o teto, posições das etiquetas)."""
    by = {p.name: p for p in pieces}
    by["corridor_ew"] = rotated(by["corridor"])
    blocks, labels = {}, []
    for name, ox, oz in EXAMPLE:
        piece = by[name]
        for (x, y, z), (n, _) in piece.blocks.items():
            if n != "air" and y < piece.h - 1 and y < H - 1:              # sem ar, sem teto e sem o alto da entrada
                blocks[(x + ox, y, z + oz)] = n
        if name in LABELS:
            labels.append((LABELS[name], ox + piece.w / 2, oz + piece.d / 2))
    xs = [k[0] for k in blocks]
    zs = [k[2] for k in blocks]
    mx, mz = min(xs), min(zs)
    blocks = {(x - mx, y, z - mz): n for (x, y, z), n in blocks.items()}
    labels = [(t, x - mx, z - mz) for t, x, z in labels]
    return [max(xs) - mx + 1, H, max(zs) - mz + 1], blocks, labels


def floor_plan(size, blocks, labels, px=5):
    """Mapa visto de cima: paredes escuras, chão mais claro, coisas importantes coloridas e o nome de cada sala."""
    from PIL import Image, ImageDraw
    from preview_structure import color
    w, _, d = size
    img = Image.new("RGB", (w * px, d * px), (16, 18, 24))
    dr = ImageDraw.Draw(img)
    top = {}
    for (x, y, z), n in blocks.items():
        if (x, z) not in top or y > top[(x, z)][0]:
            top[(x, z)] = (y, n)
    for (x, z), (y, n) in top.items():
        r, g, b = color(n)
        k = 0.55 + 0.08 * y
        dr.rectangle([x * px, z * px, x * px + px - 1, z * px + px - 1], fill=(int(min(255, r * k)), int(min(255, g * k)), int(min(255, b * k))))
    for t, x, z in labels:
        dr.text((x * px - len(t) * 3, z * px - 5), t, fill=(255, 255, 255))
    return img


if __name__ == "__main__":
    built = [f() for f in PIECES]
    for p in built:
        print("peça:", p.name, "tamanho:", (p.w, p.h, p.d), "arquivo:", p.save())
    write_worldgen()
    if len(sys.argv) > 1:
        from preview_structure import load, render
        from PIL import Image, ImageDraw
        out = sys.argv[1]
        os.makedirs(out, exist_ok=True)
        imgs = []
        for p in built[:10]:
            size, blocks = load(OUT + p.name + ".nbt")
            img = render(size, blocks, False, True, 7 if p.name != "boss_room" else 5, roofless=p.name != "entrance")
            ImageDraw.Draw(img).text((8, 8), p.name, fill=(255, 255, 255, 255))
            imgs.append(img)
        # folha com todas as peças
        cols = 5
        cw = max(i.width for i in imgs)
        rows = [imgs[i:i + cols] for i in range(0, len(imgs), cols)]
        sheet = Image.new("RGBA", (cw * cols, sum(max(i.height for i in r) for r in rows)), (16, 18, 24, 255))
        y = 0
        for r in rows:
            for c, im in enumerate(r):
                sheet.paste(im, (c * cw, y))
            y += max(i.height for i in r)
        sheet.save(os.path.join(out, "pieces.png"))
        size, blocks, labels = layout(built)
        render(size, blocks, False, False, 5).save(os.path.join(out, "layout.png"))
        floor_plan(size, blocks, labels).save(os.path.join(out, "map.png"))
        print("prévias em", out)
