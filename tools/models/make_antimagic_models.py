"""Modelos 3D do jogo para a Espada Destruidora, a Espada Matadora e a Katana Retalhadora (a Habitadora tem o seu
próprio gerador, make_dweller_model.py, com a mesma ideia).

Uso (na raiz): python3 tools/models/make_antimagic_models.py [--preview PASTA]

Cada espada é montada em pé (ponta para +Y), como a Katana de Luz, e as poses de espada do jogo a deitam na diagonal:
  * a lâmina vem do desenho (tools/textures/make_antimagic_swords.py): cada linha de pixels vira uma caixa fina
    cujas faces da frente e de trás mostram aquela linha da textura;
  * a guarda, a espiga, o cabo e o pomo são caixas 3D de verdade, com volume.
O desenho em pé é convertido para o modelo pela mesma escala: a espada inteira tem ~46 unidades (de -15 a 31).
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "textures"))
import make_light_katana as k  # noqa: E402
import make_antimagic_swords as sw  # noqa: E402

from PIL import Image  # noqa: E402

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "chrono_bubble")
T = 256
LENGTH = 46.0
BOTTOM = -15.0
KATANA_LEN, KATANA_SIZE, KATANA_BLOCKS = 29.545 + 15.4, 0.62, 1.7      # referência: a Katana de Luz
OCT_Z = {"axis": "z", "angle": 45}
OCT_Y = {"axis": "y", "angle": 45}
OCT_X = {"axis": "x", "angle": 45}


def mirror_left(display):
    """O jogo espelha sozinho o item na mão esquerda: o lado esquerdo é o direito espelhado (x da translação e os giros
    em y e z trocam de sinal), senão a espada sai virada e longe do punho."""
    for side in ("thirdperson", "firstperson"):
        r = display[side + "_righthand"]
        display[side + "_lefthand"] = {"rotation": [r["rotation"][0], -r["rotation"][1], -r["rotation"][2]],
                                       "translation": [-r["translation"][0], r["translation"][1], r["translation"][2]],
                                       "scale": list(r["scale"])}
    return display


class Sword:
    """Uma espada: o desenho, a parte da lâmina, as cores da guarda e as peças 3D."""

    def __init__(self, name, draw, blade_box, cell, thick, blocks, colors):
        self.name, self.draw, self.cell, self.thick, self.blocks = name, draw, cell, thick, blocks
        full = draw(False)
        x0, self.top, x1, self.bottom = full.getbbox()
        self.M = LENGTH / (self.bottom - self.top)
        self.bx0, self.by0, self.bx1, self.by1 = blade_box           # região da lâmina no desenho (x de/até, y de/até)
        self.cols = round((self.bx1 - self.bx0) / cell)
        self.rows = round((self.by1 - self.by0) / cell)
        self.colors = colors                                         # nome -> (r, g, b)
        self.slot = {n: i for i, n in enumerate(colors)}
        self.els = []

    # ------------------------------------------------------------- conversão desenho -> modelo
    def X(self, cx):
        return 8 + (cx - sw.CX) * self.M

    def Y(self, cy):
        return BOTTOM + (self.bottom - cy) * self.M

    def L(self, n):
        return n * self.M

    # ------------------------------------------------------------- textura e UV
    def uv(self, px0, py0, px1, py1):
        return [round(px0 * 16 / T, 4), round(py0 * 16 / T, 4), round(px1 * 16 / T, 4), round(py1 * 16 / T, 4)]

    def swatch(self, name):
        i = self.slot[name]
        return self.uv(T - 3.5, i * 4 + 0.5, T - 0.5, i * 4 + 3.5)

    def texture(self):
        tall = self.draw(True)
        crop = tall.crop((self.bx0, self.by0, self.bx0 + round(self.cols * self.cell), self.by0 + round(self.rows * self.cell)))
        blade = crop.resize((self.cols, self.rows), Image.LANCZOS)
        blade.putalpha(blade.split()[3].point(lambda v: 255 if v > 110 else 0))
        img = Image.new("RGBA", (T, T), (0, 0, 0, 0))
        img.alpha_composite(blade, (0, 0))
        for name, i in self.slot.items():
            for y in range(4):
                for x in range(4):
                    img.putpixel((T - 4 + x, i * 4 + y), self.colors[name] + (255,))
        self.blade = blade
        return img

    # ------------------------------------------------------------- peças
    def add(self, frm, to, faces, rot=None, color=None):
        e = {"from": [round(c, 4) for c in frm], "to": [round(c, 4) for c in to], "faces": faces, "__part": "gold",
             "__color": color, "__emit": 0}
        if rot:
            e["rotation"] = rot
        self.els.append(e)

    def box(self, frm, to, name, rot=None):
        u = self.swatch(name)
        self.add(frm, to, {d: {"uv": u, "texture": "#tex"} for d in ("north", "south", "east", "west", "up", "down")}, rot,
                 self.colors[name])

    def cbox(self, cx, cy, hx, hy, hz, name, octo=None):
        """Caixa centrada em (cx, cy) do desenho, com meias-medidas (hx, hy, hz) em pixels do desenho; com {@code octo}
        ("x", "y" ou "z"), mais uma cópia girada 45 graus em volta desse eixo (fica octogonal)."""
        x, y = self.X(cx), self.Y(cy)
        frm, to = (x - self.L(hx), y - self.L(hy), 8 - self.L(hz)), (x + self.L(hx), y + self.L(hy), 8 + self.L(hz))
        self.box(frm, to, name)
        if octo:
            self.box(frm, to, name, {"origin": [round(x, 4), round(y, 4), 8], "axis": octo, "angle": 45})

    def blade_elements(self):
        c = self.cell * self.M
        x_left = self.X(self.bx0)
        for gy in range(self.rows):
            y1 = self.Y(self.by0 + gy * self.cell)
            y0 = y1 - c
            xs = [x for x in range(self.cols) if self.blade.getpixel((x, gy))[3] > 0]
            runs, start = [], None
            for x in range(self.cols + 1):
                on = x in xs
                if on and start is None:
                    start = x
                if not on and start is not None:
                    runs.append((start, x))
                    start = None
            for a, b in runs:
                row = self.uv(a, gy, b, gy + 1)
                faces = {"south": {"uv": row, "texture": "#tex"},
                         "north": {"uv": [row[2], row[1], row[0], row[3]], "texture": "#tex"},
                         "east": {"uv": self.uv(b - 1, gy, b, gy + 1), "texture": "#tex"},
                         "west": {"uv": self.uv(a, gy, a + 1, gy + 1), "texture": "#tex"},
                         "up": {"uv": row, "texture": "#tex"}, "down": {"uv": row, "texture": "#tex"}}
                px = [self.blade.getpixel((x, gy)) for x in range(a, b)]
                col = tuple(sum(p[i] for p in px) // len(px) for i in range(3))
                self.add((x_left + a * c, y0, 8 - self.thick), (x_left + b * c, y1, 8 + self.thick), faces, None, col)

    # ------------------------------------------------------------- saída
    def write(self, grip_cy):
        tex = "chrono_bubble:item/%s_model" % self.name
        self.texture().save(os.path.join(ROOT, "textures", "item", "%s_model.png" % self.name))
        self.blade_elements()
        self.guard()
        k.GRIP = [0.0, (self.Y(grip_cy) - 8.0) / 16.0, 0.0]
        k.SIZE = round(KATANA_SIZE * KATANA_LEN / LENGTH * self.blocks / KATANA_BLOCKS, 4)
        clean = [{key: v for key, v in e.items() if not key.startswith("__")} for e in self.els]
        model = {"textures": {"tex": tex, "particle": tex}, "gui_light": "front", "display": mirror_left(k.display()), "elements": clean}
        with open(os.path.join(ROOT, "models", "item", "%s.json" % self.name), "w") as f:
            json.dump(model, f, indent=1)
            f.write("\n")
        allc = [v for e in self.els for v in e["from"] + e["to"]]
        print(self.name, len(self.els), "elementos; de", round(min(allc), 2), "a", round(max(allc), 2), "; SIZE", k.SIZE)


class Destroyer(Sword):
    """Espada Destruidora: guarda em cruz com miolo redondo (furo escuro), braços em tubo e tampas; cabo longo."""

    def guard(self):
        base = 1080
        gy = base + 62 + sw.GAP
        self.cbox(sw.CX, (base + gy) / 2, 20, (gy - base) / 2 + 4, 20, "dark")               # espiga
        self.cbox(sw.CX, gy, 175, 22, 22, "mid", "x")                                        # braços em tubo
        for s in (-1, 1):
            self.cbox(sw.CX + s * 175, gy, 26, 34, 34, "dark", "x")                         # tampas
        self.cbox(sw.CX, gy, 62, 62, 26, "mid", "z")                                         # miolo redondo
        self.cbox(sw.CX, gy, 22, 22, 29, "hole", "z")                                        # o furo (escuro)
        self.cbox(sw.CX, (gy + 44 + 1390) / 2, 28, (1390 - gy - 44) / 2 + 44, 28, "dark", "y")   # cabo
        self.cbox(sw.CX, 1415, 44, 37, 44, "mid", "y")                                       # pomo


class Slayer(Sword):
    """Espada Matadora (o cutelo): guarda fina em cruz com as pontas viradas, miolo e cabo longo com pomo em ponta."""

    def guard(self):
        base = 1060
        self.cbox(sw.CX, base + (sw.GAP + 6) / 2, 16, (sw.GAP + 10) / 2, 16, "darkest")      # espiga
        gb = base + sw.GAP + 10
        self.cbox(sw.CX, gb + 7, 230, 17, 17, "dark", "x")                                   # barra da guarda
        for s in (-1, 1):                                                                     # pontas viradas para cima
            x, y = self.X(sw.CX + s * 250), self.Y(gb - 5)
            h = self.L(17)
            self.box((x - self.L(30), y - h, 8 - h), (x + self.L(30), y + h, 8 + h), "dark",
                     {"origin": [round(x, 4), round(y, 4), 8], "axis": "z", "angle": 35 * s})
        self.cbox(sw.CX, gb + 8, 34, 32, 24, "dark", "z")                                    # miolo
        self.cbox(sw.CX, (gb + 24 + 1400) / 2, 18, (1400 - gb - 24) / 2, 18, "darkest", "y")    # cabo
        for i, w in enumerate((30, 21, 12)):                                                  # pomo em ponta
            self.cbox(sw.CX, 1400 + 9 + i * 18, w, 9, w, "dark", "y")


class Slasher(Sword):
    """Katana Retalhadora: habaki dourado, tsuba redonda deitada, cabo com faixas vermelhas e pretas e kashira."""

    def guard(self):
        base = 1000
        self.cbox(sw.CX, base + 13, 28, 13, 18, "gold")                                      # habaki
        self.cbox(sw.CX, base + 39, 62, 17, 62, "ink", "y")                                  # tsuba (disco deitado)
        top_h, bot_h = base + 56, 1410
        self.cbox(sw.CX, (top_h + bot_h) / 2, 30, (bot_h - top_h) / 2, 30, "ink", "y")       # cabo
        y = top_h + 10
        while y < bot_h - 20:                                                                 # trama vermelha
            self.cbox(sw.CX, y + 11, 33, 11, 33, "red", "y")
            y += 44
        self.cbox(sw.CX, 1430, 34, 20, 34, "dark", "y")                                      # kashira


SWORDS = [
    (Destroyer("demon_destroyer_sword", sw.broad_black, (sw.CX - 205, 20, sw.CX + 205, 1080), 10.0, 0.55, 2.0,
               {"dark": sw.BLACK_2, "mid": sw.BLACK_3, "hole": (8, 8, 10)}), 1300, "Espada Destruidora de Demônios",
     "Demon-Destroyer Sword"),
    (Slayer("demon_slayer_sword", sw.giant_cleaver, (sw.CX - 180, 45, sw.CX + 180, 1060), 10.0, 0.6, 3.2,
            {"dark": sw.IRON_D, "darkest": sw.IRON_DD}), 1250, "Espada Matadora de Demônios", "Demon-Slayer Sword"),
    (Slasher("demon_slasher_katana", sw.slasher, (sw.CX - 30, 45, sw.CX + 86, 1000), 7.0, 0.35, 1.8,
             {"ink": sw.INK, "red": sw.RED, "gold": sw.BRONZE, "dark": sw.BLACK_2}), 1230, "Katana Retalhadora de Demônios",
     "Demon-Slasher Katana"),
]

if __name__ == "__main__":
    for s, grip, _, _ in SWORDS:
        s.write(grip)
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        os.makedirs(out, exist_ok=True)
        for s, _, _, _ in SWORDS:
            views = [("De frente", 180, -4, (8, 8, 8), 9.0), ("3/4", 215, -14, (8, 8, 8), 9.0),
                     ("De lado", 268, -6, (8, 8, 8), 9.0), ("Guarda de perto", 210, -18, (8, s.Y(1150), 8), 22)]
            W, H = 380, 560
            sheet = Image.new("RGB", (W * 4, H), (24, 22, 30))
            for i, (title, yaw, pitch, center, px) in enumerate(views):
                sheet.paste(k.render(s.els, yaw, pitch, 0, px, (W, H), title, center), (i * W, 0))
            sheet.save(os.path.join(out, s.name + ".png"))
