"""Ícones da Antimagia na combat bar e no menu (16x16): as quatro espadas (reduzidas das texturas 128x128) e o
Modo Negro (silhueta com aura negra, um chifre e o olho vermelho).

Uso (na raiz): python3 tools/textures/make_antimagic_icons.py  (depois de make_antimagic_swords.py)
"""
from PIL import Image, ImageDraw, ImageFilter

ITEM = "src/main/resources/assets/chrono_bubble/textures/item/%s.png"
GUI = "src/main/resources/assets/chrono_bubble/textures/gui/spell_%s.png"
K = 16


def aura(im, color, strength=0.8):
    a = im.split()[3].filter(ImageFilter.MaxFilter(K + 1)).filter(ImageFilter.GaussianBlur(K * 1.2))
    g = Image.new("RGBA", im.size, color + (0,))
    g.putalpha(a.point(lambda v: int(v * strength)))
    return Image.alpha_composite(g, im)


for item, name in (("demon_slayer_sword", "demon_slayer"), ("demon_dweller_sword", "demon_dweller"),
                   ("demon_destroyer_sword", "demon_destroyer"), ("demon_slasher_katana", "demon_slasher")):
    big = Image.open(ITEM % item).convert("RGBA").resize((16 * K, 16 * K), Image.NEAREST)
    big = aura(big, (150, 20, 40), 0.55)                       # brilho vermelho-escuro em volta (lê no fundo escuro)
    big.resize((16, 16), Image.LANCZOS).save(GUI % name)

# Modo Negro: cabeça e ombros em silhueta negra, um chifre, o olho vermelho e fiapos de aura
W = 16 * K
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
ink = (16, 12, 18, 255)
d.ellipse([W * 0.30, W * 0.22, W * 0.70, W * 0.62], fill=ink)                        # cabeça
d.polygon([(W * 0.12, W * 0.98), (W * 0.28, W * 0.62), (W * 0.72, W * 0.62), (W * 0.88, W * 0.98)], fill=ink)   # ombros
d.polygon([(W * 0.36, W * 0.30), (W * 0.22, W * 0.04), (W * 0.46, W * 0.24)], fill=ink)                         # chifre
d.polygon([(W * 0.42, W * 0.40), (W * 0.56, W * 0.37), (W * 0.54, W * 0.44), (W * 0.43, W * 0.45)], fill=(230, 40, 50, 255))  # olho
for x, y, r in ((0.80, 0.30, 0.07), (0.88, 0.50, 0.05), (0.15, 0.40, 0.06), (0.76, 0.10, 0.04)):
    d.ellipse([W * (x - r), W * (y - r), W * (x + r), W * (y + r)], fill=ink)
im = aura(im, (170, 24, 44), 0.9)
im.resize((16, 16), Image.LANCZOS).save(GUI % "black_form")
