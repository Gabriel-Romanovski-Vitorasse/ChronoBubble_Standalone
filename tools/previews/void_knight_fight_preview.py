"""Prévia dos golpes do Cavaleiro do Vazio: a arena vista de cima, com o aviso de cada golpe no chão.

Uso (na raiz): python3 tools/previews/void_knight_fight_preview.py SAIDA.png
Mesmas medidas da peça boss_room (29x29, trono ao sul, porta ao norte, seis pilares). Roxo = onde o golpe acerta.
"""
import math
import sys

from PIL import Image, ImageDraw, ImageFont

S, TOP, W = 15, 66, 29 * 15
GLOW, HOT, SAFE = (176, 96, 255), (232, 196, 255), (110, 235, 170)
C = 14


def font(n):
    try:
        return ImageFont.truetype("DejaVuSans.ttf", n)
    except OSError:
        return ImageFont.load_default(n)


def pt(x, z):
    return x * S, TOP + z * S


def disc(d, x, z, r, **kw):
    a, b = pt(x, z)
    d.ellipse([a - r * S, b - r * S, a + r * S, b + r * S], **kw)


def arena():
    im = Image.new("RGBA", (W, TOP + W), (24, 22, 30, 255))
    d = ImageDraw.Draw(im)
    disc(d, C + .5, C + .5, 13.6, fill=(70, 66, 78, 255))
    disc(d, C + .5, C + .5, 12.8, fill=(46, 44, 54, 255))
    for r in (10, 6):
        disc(d, C + .5, C + .5, r, outline=(92, 62, 128, 255), width=2)
    d.rectangle([*pt(12, 12), *pt(17, 17)], fill=(58, 54, 66, 255))
    for i in range(6):
        a = math.pi / 6 + i * math.pi / 3
        x, z = round(C + math.cos(a) * 9.5), round(C + math.sin(a) * 9.5)
        d.rectangle([*pt(x, z), *pt(x + 2, z + 2)], fill=(104, 100, 116, 255), outline=(20, 18, 24, 255))
    d.rectangle([*pt(10, 21), *pt(19, 27)], fill=(62, 56, 66, 255))
    d.rectangle([*pt(13, 25), *pt(16, 26)], fill=(30, 26, 34, 255))
    d.rectangle([*pt(13, 0), *pt(16, 1.3)], fill=(150, 80, 230, 255))
    return im


def over(im, fn):
    lay = Image.new("RGBA", im.size, (0, 0, 0, 0))
    fn(ImageDraw.Draw(lay))
    im.alpha_composite(lay)


def who(d, x, z, boss=False, ghost=False):
    a = 90 if ghost else 255
    disc(d, x, z, 1.0 if boss else .55, fill=((16, 10, 26, a) if boss else (60, 190, 215, a)), outline=(GLOW if boss else (255, 255, 255)) + (a,), width=3)


def wedge(d, x, z, r, mid, half, col):
    a, b = pt(x, z)
    d.pieslice([a - r * S, b - r * S, a + r * S, b + r * S], mid - half, mid + half, fill=col, outline=HOT + (255,), width=2)


def arrow(d, a, b, col, w=4):
    a, b = pt(*a), pt(*b)
    d.line([a, b], fill=col, width=w)
    t = math.atan2(b[1] - a[1], b[0] - a[0])
    d.polygon([b, *[(b[0] - 13 * math.cos(t + s), b[1] - 13 * math.sin(t + s)) for s in (-.45, .45)]], fill=col)


HIT = GLOW + (110,)


def slash(d):
    wedge(d, 14.5, 13, 5, 270, 65, HIT); who(d, 14.5, 13, True); who(d, 14.5, 9.6); arrow(d, (14.5, 9), (14.5, 6.6), SAFE)


def lunge(d):
    d.rectangle([*pt(13.3, 7), *pt(15.7, 17)], fill=HIT, outline=HOT, width=2)
    who(d, 14.5, 17, True); arrow(d, (14.5, 15.6), (14.5, 8), HOT); who(d, 14.5, 7.6); arrow(d, (15.2, 7.6), (18, 7.6), SAFE)


def quake(d):
    for r, a in ((3, 200), (5.5, 150), (8, 90)):
        disc(d, 14.5, 14.5, r, outline=GLOW + (a,), width=9)
    who(d, 14.5, 14.5, True); who(d, 19.2, 11.6)
    d.text(pt(20, 10.4), "pule a onda", font=font(13), fill=SAFE)


def step(d):
    who(d, 14.5, 18, True, True); who(d, 14.5, 12); wedge(d, 14.5, 9, 4.2, 90, 60, HIT); who(d, 14.5, 9, True)
    for i in range(5):
        disc(d, 14.5, 16.8 - i * 1.6, .16, fill=GLOW + (220,))
    arrow(d, (15.2, 12.2), (18.4, 13.8), SAFE)


def blades(d):
    for t in (-28, 0, 28):
        a = math.radians(270 + t)
        for q, al in ((4, 120), (7, 230)):
            x, z = 14.5 + math.cos(a) * q, 18 + math.sin(a) * q
            p, r = pt(x, z), 1.4 * S
            d.arc([p[0] - r, p[1] - r, p[0] + r, p[1] + r], 270 + t - 65, 270 + t + 65, fill=GLOW + (al,), width=6)
    who(d, 14.5, 18, True); who(d, 5, 7.4)
    d.text(pt(6.4, 6.4), "o pilar protege", font=font(13), fill=SAFE)


def rift(d):
    for r, a in ((7, 45), (4, 130)):
        disc(d, 14.5, 14.5, r, fill=GLOW + (a,), outline=HOT + (200,), width=2)
    disc(d, 14.5, 14.5, 1, fill=(10, 4, 18, 255), outline=HOT, width=3)
    for i in range(8):
        a = i * math.pi / 4 + .4
        arrow(d, (14.5 + 8.6 * math.cos(a), 14.5 + 8.6 * math.sin(a)), (14.5 + 6 * math.cos(a), 14.5 + 6 * math.sin(a)), HOT + (200,), 2)
    who(d, 14.5, 23.4, True); who(d, 20.4, 14.5); arrow(d, (21, 14.5), (24, 14.5), SAFE)


def cut(d):
    disc(d, C + .5, C + .5, 12.8, fill=(20, 6, 40, 130), outline=HOT, width=3)
    who(d, 14.5, 14.5, True)
    for x, z in ((9, 11), (18, 19)):
        who(d, x, z); a, b = pt(x, z)
        d.line([a - 13, b - 13, a + 13, b + 13], fill=(255, 90, 120), width=4); d.line([a - 13, b + 13, a + 13, b - 13], fill=(255, 90, 120), width=4)


def rain(d):
    for x, z in ((10, 9), (19, 12), (13, 16), (20.5, 18.5), (8, 16), (15.5, 7)):
        disc(d, x, z, 1.8, fill=HIT, outline=HOT, width=2); disc(d, x, z, .7, fill=HOT + (200,))
    who(d, 14.5, 20.6, True); who(d, 16.6, 11)


PANELS = [
    ("Corte largo · fases 1 a 3", "aviso 0,7 s · dano 10 · recue ou defenda", slash),
    ("Estocada · fases 1 a 3", "aviso 0,9 s · dano 12 · saia da linha", lunge),
    ("Golpe no chão · fases 1 a 3", "aviso 1 s · dano 8 · depois a espada fica presa 2 s", quake),
    ("Passo do Vazio · fases 2 e 3", "some e volta atrás de você · aviso 0,6 s · dano 10", step),
    ("Lâminas do Vazio · fases 2 e 3", "três lâminas · dano 7 cada · não atravessam pilares", blades),
    ("Fenda · fases 2 e 3", "puxa por 2,5 s e estoura no meio · dano 12", rift),
    ("Corte da Magia · só fase 3", "aviso 1,5 s · sem magia por 6 s · não dá dano", cut),
    ("Chuva do Vazio · só fase 3", "cai da fenda no teto · aviso 1,2 s · dano 8", rain),
]

if __name__ == "__main__":
    G = 14
    sheet = Image.new("RGB", (4 * (W + G) + G, 2 * (TOP + W + G) + G), (14, 12, 18))
    for i, (title, sub, fn) in enumerate(PANELS):
        im = arena()
        over(im, fn)
        d = ImageDraw.Draw(im)
        d.text((12, 8), title, font=font(20), fill=(236, 226, 250))
        d.text((12, 38), sub, font=font(14), fill=(186, 170, 208))
        sheet.paste(im.convert("RGB"), (G + i % 4 * (W + G), G + i // 4 * (TOP + W + G)))
    sheet.save(sys.argv[1])
