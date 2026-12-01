"""Texturas dos mobs da Masmorra Arcana, feitas a partir das texturas do próprio jogo (mesmo encaixe nos modelos).

Uso (na raiz): python3 tools/textures/make_dungeon_mobs.py caminho/do/client.jar [previa.png]

- Sentinela Rúnica  <- zumbi: pedra escura com runas roxas brilhando e olhos ciano.
- Espectro de Mana   <- vex: espírito violeta-ciano.
- Mago Renegado      <- evocador: túnica roxo-escura com acabamento violeta, pele cinza e olhos roxos.
- Lâmina Errante     <- esqueleto: ossos azul-fantasma com um pano escuro rasgado.
- Cavaleiro Rúnico   <- esqueleto wither: armadura de aço escuro com runas roxas.
"""
import colorsys
import io
import random
import sys
import zipfile

from PIL import Image, ImageDraw

OUT = "src/main/resources/assets/chrono_bubble/textures/entity/dungeon/"
BASES = {
    "runic_sentinel": "zombie/zombie", "mana_wraith": "illager/vex", "renegade_mage": "illager/evoker",
    "wandering_blade": "skeleton/skeleton", "runic_knight": "skeleton/wither_skeleton",
}
RUNE = (190, 110, 255, 255)
RUNE_HOT = (235, 200, 255, 255)


def load(jar, path):
    with zipfile.ZipFile(jar) as z:
        return Image.open(io.BytesIO(z.read("assets/minecraft/textures/entity/" + path + ".png"))).convert("RGBA")


def lum(c):
    return (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255


def remap(img, fn):
    out = img.copy()
    px = out.load()
    for y in range(img.height):
        for x in range(img.width):
            c = px[x, y]
            if c[3]:
                px[x, y] = fn(c, x, y)
    return out


def hls(h, l, s, a=255):
    r, g, b = colorsys.hls_to_rgb(h, max(0, min(1, l)), max(0, min(1, s)))
    return int(r * 255), int(g * 255), int(b * 255), a


def runes(img, rect, seed, density=0.22):
    """Linhas de runa (zigue-zague e pontos) dentro de um retângulo da textura."""
    r = random.Random(seed)
    d = ImageDraw.Draw(img)
    x0, y0, w, h = rect
    for _ in range(max(1, int(w * h * density / 6))):
        x, y = x0 + r.randrange(w), y0 + r.randrange(h)
        if r.random() < 0.5:
            d.line([(x, y), (min(x0 + w - 1, x + r.randint(1, 2)), y)], fill=RUNE)
        else:
            d.line([(x, y), (x, min(y0 + h - 1, y + r.randint(1, 2)))], fill=RUNE)
        if r.random() < 0.3:
            d.point((x, y), fill=RUNE_HOT)


def sentinel(img):
    def f(c, x, y):
        l = lum(c)
        return hls(0.68, 0.22 + l * 0.35, 0.12)                                           # pedra escura azulada
    out = remap(img, f)
    for i, rect in enumerate([(20, 20, 8, 12), (44, 20, 4, 12), (36, 52, 4, 12), (4, 20, 4, 12), (20, 52, 4, 12), (8, 8, 8, 8)]):
        runes(out, rect, 10 + i)
    d = ImageDraw.Draw(out)
    d.rectangle([9, 12, 10, 12], fill=(120, 255, 255, 255))                             # olhos ciano
    d.rectangle([13, 12, 14, 12], fill=(120, 255, 255, 255))
    return out


def wraith(img):
    return remap(img, lambda c, x, y: hls(0.72 + 0.08 * (1 - lum(c)), 0.45 + lum(c) * 0.4, 0.7, c[3]))


def mage(img):
    def f(c, x, y):
        l = lum(c)
        r, g, b = c[:3]
        if r > 150 and g > 110 and b < 90:                                                 # acabamento dourado -> violeta
            return hls(0.78, 0.7, 0.9)
        if l < 0.22:                                                                       # túnica preta -> roxo escuro
            return hls(0.76, 0.1 + l * 0.6, 0.55)
        if 0 <= y < 20 and l > 0.4:                                                        # pele -> cinza azulado
            return hls(0.62, 0.35 + l * 0.35, 0.12)
        return hls(0.76, 0.18 + l * 0.4, 0.4)
    out = remap(img, f)
    d = ImageDraw.Draw(out)
    d.point([(9, 13), (14, 13)], fill=(230, 120, 255, 255))                                # olhos roxos
    return out


def blade(img):
    out = remap(img, lambda c, x, y: hls(0.58, 0.45 + lum(c) * 0.42, 0.35))
    d = ImageDraw.Draw(out)
    r = random.Random(4)
    for x in range(16, 40):                                                                # pano rasgado no tronco
        for y in range(20, 32):
            if out.getpixel((x, y))[3] and r.random() < 0.75:
                out.putpixel((x, y), hls(0.7, 0.12 + 0.06 * r.random(), 0.3))
    for x in range(20, 28, 2):
        d.point((x, 31), fill=(0, 0, 0, 0))                                                 # barra rasgada
    d.point([(9, 12), (14, 12)], fill=(150, 220, 255, 255))
    return out


def knight(img):
    out = remap(img, lambda c, x, y: hls(0.66, 0.16 + lum(c) * 0.5, 0.18))
    for i, rect in enumerate([(20, 20, 8, 12), (40, 16, 8, 16), (0, 16, 8, 16), (8, 8, 8, 8)]):
        runes(out, rect, 30 + i, 0.18)
    d = ImageDraw.Draw(out)
    d.point([(9, 12), (14, 12)], fill=(220, 150, 255, 255))
    return out


MAKERS = {"runic_sentinel": sentinel, "mana_wraith": wraith, "renegade_mage": mage, "wandering_blade": blade, "runic_knight": knight}


def front(name, tex):
    """Vista de frente aproximada (cabeça, tronco, braços e pernas) para a prévia."""
    def crop(x, y, w, h):
        return tex.crop((x, y, x + w, y + h))
    if name in ("runic_sentinel",):
        arm, leg = crop(44, 20, 4, 12), crop(4, 20, 4, 12)                                  # o lado esquerdo espelha o direito
        parts = [(crop(8, 8, 8, 8), 4, 0), (crop(20, 20, 8, 12), 4, 8), (arm, 0, 8), (arm.transpose(Image.FLIP_LEFT_RIGHT), 12, 8),
                 (leg, 4, 20), (leg.transpose(Image.FLIP_LEFT_RIGHT), 8, 20)]
        size = (16, 32)
    elif name in ("wandering_blade", "runic_knight"):
        parts = [(crop(8, 8, 8, 8), 4, 0), (crop(20, 20, 8, 12), 4, 8), (crop(42, 20, 2, 12), 2, 8), (crop(42, 20, 2, 12), 12, 8),
                 (crop(2, 20, 2, 12), 5, 20), (crop(2, 20, 2, 12), 9, 20)]
        size = (16, 32)
    elif name == "renegade_mage":
        parts = [(crop(8, 10, 8, 10), 4, 0), (crop(6, 44, 8, 18), 4, 10), (crop(44, 22, 8, 4), 4, 13)]
        size = (16, 30)
    else:
        return tex
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    for p, x, y in parts:
        img.alpha_composite(p, (x, y))
    return img


if __name__ == "__main__":
    jar = sys.argv[1]
    made = {}
    import os
    os.makedirs(OUT, exist_ok=True)
    for name, base in BASES.items():
        tex = MAKERS[name](load(jar, base))
        tex.save(OUT + name + ".png")
        made[name] = tex
    if len(sys.argv) > 2:
        cell = 260
        sheet = Image.new("RGB", (cell * 5, 520), (30, 28, 40))
        d = ImageDraw.Draw(sheet)
        titles = {"runic_sentinel": "Sentinela Runica", "mana_wraith": "Espectro de Mana", "renegade_mage": "Mago Renegado",
                  "wandering_blade": "Lamina Errante", "runic_knight": "Cavaleiro Runico"}
        for i, (name, tex) in enumerate(made.items()):
            f = front(name, tex)
            k = min(200 // max(f.width, 1), 230 // max(f.height, 1))
            fv = f.resize((f.width * k, f.height * k), Image.NEAREST)
            sheet.paste(fv, (i * cell + (cell - fv.width) // 2, 30), fv)
            t = tex.resize((tex.width * 3, tex.height * 3), Image.NEAREST)
            sheet.paste(t, (i * cell + (cell - t.width) // 2, 290), t)
            d.text((i * cell + 10, 8), titles[name], fill=(230, 230, 255))
        sheet.save(sys.argv[2])
