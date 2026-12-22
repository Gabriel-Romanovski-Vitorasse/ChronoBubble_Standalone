"""Prévia da tela do Arquivista (conversa, trocas e fragmentos), com a fonte do jogo e no tamanho real da interface.

Uso (na raiz): python3 tools/previews/archivist_screen_preview.py minecraft-client.jar saida.png
A fonte e os ícones do jogo são lidos do jar só para a prévia; nada dele entra no repositório.
"""
import io
import json
import os
import sys
import zipfile

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "models"))
import make_archivist as arq  # noqa: E402
import make_light_katana as k  # noqa: E402

from PIL import Image, ImageDraw  # noqa: E402

JAR = zipfile.ZipFile(sys.argv[1])
TEX = "src/main/resources/assets/chrono_bubble/textures/item/"
Z = 3                                        # pixels da imagem por pixel da interface
W, H, SIDE = 340, 200, 92
INK, SOFT, GOLD, BLUE = (232, 226, 208), (150, 146, 160), (240, 206, 120), (120, 210, 255)
EDGE, BACK, LINE, CARD = (176, 150, 96), (18, 20, 36), (58, 58, 88), (30, 33, 56)
GLYPHS = {}


def fonts():
    for name in ("default", "include/default"):
        for p in json.loads(JAR.read("assets/minecraft/font/%s.json" % name))["providers"]:
            if p["type"] != "bitmap":
                continue
            im = Image.open(io.BytesIO(JAR.read("assets/minecraft/textures/" + p["file"].split(":")[1]))).convert("RGBA")
            rows = p["chars"]
            cw, ch = im.width // len(rows[0]), im.height // len(rows)
            for y, row in enumerate(rows):
                for x, c in enumerate(row):
                    if c in GLYPHS or c == "\0":
                        continue
                    g = im.crop((x * cw, y * ch, (x + 1) * cw, (y + 1) * ch)).getchannel("A")
                    box = g.getbbox()
                    GLYPHS[c] = (g, (box[2] if box else 3) + 1, p.get("ascent", 7))


def width(s):
    return sum(4 if c == " " else GLYPHS[c][1] for c in s)


class Gui:
    def __init__(self):
        self.im = Image.new("RGB", (W + 12, H + 26), (44, 46, 54))
        self.d = ImageDraw.Draw(self.im)

    def box(self, x, y, w, h, c):
        self.d.rectangle((x, y, x + w - 1, y + h - 1), fill=c)

    def text(self, x, y, s, c=INK, shadow=True):
        for dx, col in (((1, tuple(v // 4 for v in c)), (0, c)) if shadow else ((0, c),)):
            at = x
            for ch in s:
                if ch != " ":
                    g, w, asc = GLYPHS[ch]
                    self.im.paste(Image.new("RGB", g.size, col), (at + dx, y + dx + 7 - asc), g)
                at += 4 if ch == " " else GLYPHS[ch][1]
        return x + width(s)

    def wrap(self, x, y, w, s, c=INK, step=10):
        line = ""
        for word in s.split():
            t = (line + " " + word).strip()
            if width(t) > w:
                self.text(x, y, line, c)
                y, line = y + step, word
            else:
                line = t
        self.text(x, y, line, c)
        return y + step

    def item(self, x, y, name, count=1, dim=False):
        im = (Image.open(TEX + name + ".png") if os.path.exists(TEX + name + ".png")
              else Image.open(io.BytesIO(JAR.read("assets/minecraft/textures/item/%s.png" % name)))).convert("RGBA")
        if name == "potion":                     # no jogo: ícone próprio, com o líquido azul da mana
            mask = Image.open(io.BytesIO(JAR.read("assets/minecraft/textures/item/potion_overlay.png"))).convert("RGBA")
            tint = Image.eval(mask.convert("L"), lambda v: v)
            im.paste(Image.merge("RGB", [tint.point(lambda v, c=c: v * c // 255) for c in (70, 140, 255)]), (0, 0), mask.getchannel("A"))
        im = im.crop((0, 0, im.width, im.width)).resize((16, 16), Image.NEAREST)
        if dim:
            im = Image.eval(im, lambda v: v)
            im.putalpha(im.getchannel("A").point(lambda v: v // 4))
        self.im.paste(im, (x, y), im)
        if count > 1:
            self.text(x + 17 - width(str(count)), y + 9, str(count), (255, 255, 255))

    def button(self, x, y, w, s, on=True, h=16):
        self.box(x, y, w, h, EDGE if on else LINE)
        self.box(x + 1, y + 1, w - 2, h - 2, (52, 48, 60) if on else (26, 27, 40))
        self.text(x + (w - width(s)) // 2, y + (h - 7) // 2, s, GOLD if on else (100, 98, 110))


def frame(tab):
    g = Gui()
    x, y = 6, 20
    for i, name in enumerate(("Conversa", "Trocas", "Fragmentos")):
        tx, on = x + SIDE + 6 + i * 78, i == tab
        g.box(tx, y - 14, 74, 15, EDGE)
        g.box(tx + 1, y - 13, 72, 15 if on else 13, BACK if on else (36, 34, 44))
        g.text(tx + (74 - width(name)) // 2, y - 9, name, GOLD if on else SOFT)
    g.box(x, y, W, H, EDGE)
    g.box(x + 1, y + 1, W - 2, H - 2, BACK)
    g.box(x + SIDE + 6 + tab * 78 + 1, y, 72, 1, BACK)
    g.box(x + 6, y + 6, SIDE - 8, H - 34, LINE)
    who = k.render(arq.build(), 200, -8, 0, 2.7 * Z, ((SIDE - 10) * Z, (H - 36) * Z), "", (0, 19, 0))
    g.who = (who, (x + 7) * Z, (y + 7) * Z)
    g.text(x + 6 + (SIDE - 8 - width("Arquivista")) // 2, y + H - 22, "Arquivista", GOLD)
    return g, x + SIDE + 6, y + 8, W - SIDE - 14


def done(g):
    im = g.im.resize((g.im.width * Z, g.im.height * Z), Image.NEAREST)
    im.paste(g.who[0], g.who[1:])
    return im


def talk():
    g, x, y, w = frame(0)
    y = g.wrap(x, y, w, "“O Espectro de Mana bebe magia. Lute com a lâmina, não com feitiços.”")
    g.box(x, y + 6, w, 1, LINE)
    g.text(x, y + 14, "O caminho nesta masmorra", GOLD)
    for i, (s, st) in enumerate((("Pedra da Sentinela", 2), ("Pedra do Espectro", 1), ("Pedra do Mago", 0), ("Cavaleiro do Vazio", 0), ("Cofre da Ordem", 0))):
        yy = y + 28 + i * 13
        g.box(x + 1, yy, 7, 7, (110, 220, 140) if st == 2 else GOLD if st else LINE)
        if st != 2:
            g.box(x + 2, yy + 1, 5, 5, BACK)
        g.text(x + 14, yy, s, SOFT if st == 0 else INK)
        g.text(x + w - width(("falta", "agora", "feito")[st]), yy, ("falta", "agora", "feito")[st], ((100, 98, 110), GOLD, (110, 220, 140))[st])
    yy = 20 + H - 24
    g.button(x, yy, 112, "Quem é você?")
    g.button(x + 118, yy, 112, "E o Cavaleiro?")
    return done(g)


def trades():
    g, x, y, w = frame(1)
    g.text(x, y, "Seus Cristais do Vazio: 6", BLUE)
    rows = (("void_crystal", 2, "potion", 1, "Poção de Mana", "+100 de mana", True),
            ("void_crystal", 4, "enchanted_book", 1, "Livro encantado", "nível 30, sorteado", True),
            ("void_crystal", 8, "filled_map", 1, "Mapa da Ordem", "outra masmorra", False),
            ("black_grimoire_fragment", 1, "void_crystal", 3, "Página repetida", "3 Cristais do Vazio", False))
    for i, (a, n, bb, m, t, sub, ok) in enumerate(rows):
        yy = y + 14 + i * 38
        g.box(x, yy, w, 34, LINE)
        g.box(x + 1, yy + 1, w - 2, 32, CARD)
        g.item(x + 7, yy + 9, a, n)
        g.text(x + 29, yy + 13, "→", SOFT)
        g.item(x + 42, yy + 9, bb, m)
        g.text(x + 66, yy + 8, t, INK if ok else SOFT)
        g.text(x + 66, yy + 19, sub, SOFT if ok else (100, 98, 110))
        g.button(x + w - 52, yy + 9, 46, "Trocar", ok)
    return done(g)


def fragments():
    g, x, y, w = frame(2)
    g.text(x, y, "Páginas lidas: 2/5", BLUE)
    for i, name in enumerate(("I", "II", "III", "IV", "V")):
        xx, got = x + i * 46, i in (0, 3)
        g.box(xx, y + 13, 42, 40, EDGE if i == 3 else LINE)
        g.box(xx + 1, y + 14, 40, 38, CARD)
        g.item(xx + 13, y + 17, "black_grimoire_fragment", dim=not got)
        g.text(xx + (42 - width(name)) // 2, y + 40, name, INK if got else (100, 98, 110))
    yy = g.wrap(x, y + 62, w, "“Abri a fenda. Só um pouco, só para ver. O Vazio não é escuro: é a ausência de tudo, até do tempo. "
                "Os Arquivistas falam em selar a sala. Falam em selar a mim.”")
    yy = 20 + H - 40
    g.box(x, yy - 6, w, 1, LINE)
    g.item(x, yy + 6, "black_grimoire_fragment")
    g.text(x + 20, yy + 11, "+", SOFT)
    g.item(x + 28, yy + 6, "void_crystal")
    g.text(x + 50, yy + 11, "Fragmento Ilegível", INK)
    g.button(x + w - 76, yy + 6, 76, "Pedir leitura")
    return done(g)


if __name__ == "__main__":
    fonts()
    shots = [talk(), trades(), fragments()]
    sheet = Image.new("RGB", (shots[0].width, sum(s.height + 12 for s in shots)), (24, 22, 30))
    y = 0
    for s in shots:
        sheet.paste(s, (0, y))
        y += s.height + 12
    sheet.save(sys.argv[2])
