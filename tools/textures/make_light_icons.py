"""Ícones da magia da luz (combat bar e menu, 16x16) e do efeito Reflexo de Luz (18x18).

Uso (na raiz do repositório): python3 tools/textures/make_light_icons.py
Flecha de Luz: um feixe dourado na diagonal com ponta de flecha. Passo de Luz: uma silhueta com rastro de luz.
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
