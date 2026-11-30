"""Ícones da magia da luz (combat bar e menu, 16x16) e do efeito Reflexo de Luz (18x18).

Uso (na raiz do repositório): python3 tools/textures/make_light_icons.py
Flecha de Luz: um feixe dourado na diagonal com ponta de flecha. Passo de Luz: uma silhueta com rastro de luz.
Espadas do Julgamento: três espadas em leque. Luz Curativa: uma cruz com brilho. Clarão: um sol estourando.
Também a espada de luz que voa (textures/item/light_sword.png).
Desenha grande e reduz, com um brilho dourado em volta.
"""
from PIL import Image, ImageDraw, ImageFilter

S, K = 16, 16
W = S * K
OUT = "src/main/resources/assets/chrono_bubble/textures/gui/spell_%s.png"
EFFECT = "src/main/resources/assets/chrono_bubble/textures/mob_effect/%s.png"
GOLD, GOLD_D, WHITE = (255, 214, 92), (196, 146, 44), (255, 252, 236)


def finish(im):
    a = im.split()[3].filter(ImageFilter.MaxFilter(K + 1)).filter(ImageFilter.GaussianBlur(K * 1.3))
    glow = Image.new("RGBA", im.size, GOLD + (0,))
    glow.putalpha(a.point(lambda v: int(v * 0.7)))
    return Image.alpha_composite(glow, im).resize((S, S), Image.LANCZOS)


# Flecha de Luz
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.line([(W * 0.12, W * 0.88), (W * 0.78, W * 0.22)], fill=GOLD + (255,), width=K * 3)
d.line([(W * 0.12, W * 0.88), (W * 0.78, W * 0.22)], fill=WHITE + (255,), width=K)
d.polygon([(W * 0.92, W * 0.08), (W * 0.62, W * 0.2), (W * 0.8, W * 0.38)], fill=WHITE + (255,), outline=GOLD + (255,))
for x, y in ((0.3, 0.45), (0.55, 0.75)):                                  # faíscas
    d.line([(W * x, W * y - K * 1.5), (W * x, W * y + K * 1.5)], fill=GOLD + (255,), width=K // 2)
    d.line([(W * x - K * 1.5, W * y), (W * x + K * 1.5, W * y)], fill=GOLD + (255,), width=K // 2)
finish(im).save(OUT % "light_arrow")

# Passo de Luz
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
for i, a in enumerate((70, 120, 170)):                                     # rastro
    x = W * (0.1 + i * 0.12)
    d.rectangle([x, W * 0.35, x + K * 1.2, W * 0.8], fill=GOLD + (a,))
d.ellipse([W * 0.58, W * 0.14, W * 0.78, W * 0.34], fill=WHITE + (255,))   # cabeça
d.rectangle([W * 0.6, W * 0.36, W * 0.76, W * 0.66], fill=WHITE + (255,))  # corpo
d.line([(W * 0.64, W * 0.66), (W * 0.56, W * 0.9)], fill=WHITE + (255,), width=K * 2)   # pernas correndo
d.line([(W * 0.72, W * 0.66), (W * 0.86, W * 0.86)], fill=WHITE + (255,), width=K * 2)
d.line([(W * 0.62, W * 0.42), (W * 0.48, W * 0.56)], fill=WHITE + (255,), width=K * 2)  # braço
finish(im).save(OUT % "light_step")

# efeito Reflexo de Luz: o ícone do passo em 18x18
Image.open(OUT % "light_step").resize((18, 18), Image.LANCZOS).save(EFFECT % "light_reflex")


def sword(d, x0, y0, x1, y1, w):
    """Uma espada de luz de (x0, y0) (cabo) a (x1, y1) (ponta)."""
    d.line([(x0, y0), (x1, y1)], fill=GOLD + (255,), width=w * 2)
    d.line([(x0, y0), (x1, y1)], fill=WHITE + (255,), width=w)
    mx, my = x0 + (x1 - x0) * 0.22, y0 + (y1 - y0) * 0.22                  # guarda
    nx, ny = -(y1 - y0), (x1 - x0)
    n = (nx * nx + ny * ny) ** 0.5
    nx, ny = nx / n * w * 2.5, ny / n * w * 2.5
    d.line([(mx - nx, my - ny), (mx + nx, my + ny)], fill=GOLD_D + (255,), width=w)


# Espadas do Julgamento
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
sword(d, W * 0.5, W * 0.95, W * 0.5, W * 0.08, K)
sword(d, W * 0.3, W * 0.92, W * 0.12, W * 0.2, K)
sword(d, W * 0.7, W * 0.92, W * 0.88, W * 0.2, K)
finish(im).save(OUT % "judgment_swords")

# Luz Curativa
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.rectangle([W * 0.38, W * 0.12, W * 0.62, W * 0.88], fill=WHITE + (255,), outline=GOLD + (255,), width=K)
d.rectangle([W * 0.12, W * 0.38, W * 0.88, W * 0.62], fill=WHITE + (255,), outline=GOLD + (255,), width=K)
d.rectangle([W * 0.39, W * 0.39, W * 0.61, W * 0.61], fill=WHITE + (255,))
d.ellipse([W * 0.44, W * 0.44, W * 0.56, W * 0.56], fill=(140, 230, 120, 255))
finish(im).save(OUT % "healing_light")

# Clarão
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
import math
for i in range(12):
    a = i * math.pi / 6
    r0, r1 = W * 0.22, W * (0.46 if i % 2 == 0 else 0.36)
    d.line([(W / 2 + math.cos(a) * r0, W / 2 + math.sin(a) * r0), (W / 2 + math.cos(a) * r1, W / 2 + math.sin(a) * r1)],
           fill=GOLD + (255,), width=K * 2)
d.ellipse([W * 0.28, W * 0.28, W * 0.72, W * 0.72], fill=GOLD + (255,))
d.ellipse([W * 0.34, W * 0.34, W * 0.66, W * 0.66], fill=WHITE + (255,))
finish(im).save(OUT % "flash")

# a espada de luz que voa (item só para o desenho): na diagonal, como as espadas do jogo
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
sword(d, W * 0.12, W * 0.88, W * 0.9, W * 0.1, K)
finish(im).save("src/main/resources/assets/chrono_bubble/textures/item/light_sword.png")
