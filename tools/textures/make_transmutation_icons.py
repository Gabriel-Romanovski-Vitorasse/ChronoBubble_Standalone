"""Ícones das magias da transmutação (textures/gui/spell_*.png), 32x32.

Uso (na raiz do repositório): python3 tools/textures/make_transmutation_icons.py
Feitiço do Sapo: cara de sapo verde com olhos grandes e uma estrelinha mágica rosa.
Disfarce: uma máscara roxa de baile com brilho. Alquimia: um frasco sobre um círculo de transmutação.
Golem de Matéria: a cara de um golem de pedra com olhos roxos brilhando. Tamanho: um bonequinho com setas para fora (cresce) e para dentro.
Também gera os ícones 18x18 dos efeitos (mob_effect/): forma de sapo, disfarce, gigante, minúsculo e encolhido.
"""
from PIL import Image, ImageDraw, ImageFilter

S, K = 32, 8
W = S * K
OUT = "src/main/resources/assets/chrono_bubble/textures/gui/spell_%s.png"
GREEN, GREEN_D, GREEN_L = (110, 186, 74), (62, 120, 44), (160, 216, 110)
PINK, WHITE, BLACK = (255, 128, 196), (250, 250, 240), (24, 24, 24)

im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.ellipse([W * 0.12, W * 0.36, W * 0.88, W * 0.9], fill=GREEN + (255,), outline=GREEN_D + (255,), width=K * 2)   # cabeça
for ex in (0.3, 0.7):                                                                                     # olhos
    d.ellipse([W * (ex - 0.16), W * 0.18, W * (ex + 0.16), W * 0.5], fill=GREEN + (255,), outline=GREEN_D + (255,), width=K * 2)
    d.ellipse([W * (ex - 0.1), W * 0.24, W * (ex + 0.1), W * 0.44], fill=WHITE + (255,))
    d.ellipse([W * (ex - 0.04), W * 0.3, W * (ex + 0.05), W * 0.41], fill=BLACK + (255,))
d.arc([W * 0.3, W * 0.5, W * 0.7, W * 0.75], 20, 160, fill=GREEN_D + (255,), width=K * 2)                 # sorriso
for cx, cy in ((0.3, 0.68), (0.7, 0.68)):
    d.ellipse([W * (cx - 0.05), W * (cy - 0.03), W * (cx + 0.05), W * (cy + 0.03)], fill=PINK + (200,))     # bochechas
# estrelinha mágica rosa no canto
cx, cy, r, q = W * 0.84, W * 0.16, W * 0.13, W * 0.035
d.polygon([(cx, cy - r), (cx + q, cy - q), (cx + r, cy), (cx + q, cy + q), (cx, cy + r), (cx - q, cy + q), (cx - r, cy), (cx - q, cy - q)],
          fill=PINK + (255,))
a = im.split()[3].filter(ImageFilter.MaxFilter(K + 1)).filter(ImageFilter.GaussianBlur(K * 1.3))
glow = Image.new("RGBA", im.size, PINK + (0,))
glow.putalpha(a.point(lambda v: int(v * 0.55)))
Image.alpha_composite(glow, im).resize((S, S), Image.LANCZOS).save(OUT % "frog_hex")


PURPLE, PURPLE_D, GOLD = (178, 112, 220), (110, 60, 150), (255, 214, 102)


def finish(im, color):
    a = im.split()[3].filter(ImageFilter.MaxFilter(K + 1)).filter(ImageFilter.GaussianBlur(K * 1.3))
    glow = Image.new("RGBA", im.size, color + (0,))
    glow.putalpha(a.point(lambda v: int(v * 0.55)))
    return Image.alpha_composite(glow, im).resize((S, S), Image.LANCZOS)


# Disfarce: máscara de baile
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.polygon([(W * 0.08, W * 0.38), (W * 0.5, W * 0.3), (W * 0.92, W * 0.38), (W * 0.85, W * 0.62), (W * 0.62, W * 0.68),
           (W * 0.5, W * 0.58), (W * 0.38, W * 0.68), (W * 0.15, W * 0.62)], fill=PURPLE + (255,), outline=PURPLE_D + (255,))
for ex in (0.31, 0.69):
    d.ellipse([W * (ex - 0.11), W * 0.4, W * (ex + 0.11), W * 0.56], fill=(30, 20, 40, 255))
d.line([(W * 0.92, W * 0.38), (W * 0.98, W * 0.2)], fill=GOLD + (255,), width=K * 2)             # cabo
for x, y in ((0.2, 0.2), (0.5, 0.82), (0.8, 0.8)):
    d.ellipse([W * x - K, W * y - K, W * x + K, W * y + K], fill=PINK + (255,))                    # brilhos
finish(im, PURPLE).save(OUT % "disguise")

# Tamanho: bonequinho com setas
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.ellipse([W * 0.42, W * 0.3, W * 0.58, W * 0.46], fill=GREEN_L + (255,))
d.rectangle([W * 0.43, W * 0.47, W * 0.57, W * 0.7], fill=GREEN + (255,))
for (x0, y0, x1, y1) in ((0.3, 0.3, 0.1, 0.1), (0.7, 0.3, 0.9, 0.1), (0.3, 0.75, 0.1, 0.95), (0.7, 0.75, 0.9, 0.95)):
    d.line([(W * x0, W * y0), (W * x1, W * y1)], fill=PURPLE + (255,), width=K * 3)
    d.ellipse([W * x1 - K * 2.5, W * y1 - K * 2.5, W * x1 + K * 2.5, W * y1 + K * 2.5], fill=PURPLE + (255,))
finish(im, PURPLE).save(OUT % "size")

# ícones dos efeitos (18x18)
EFFECT = "src/main/resources/assets/chrono_bubble/textures/mob_effect/%s.png"
Image.open(OUT % "disguise").resize((18, 18), Image.LANCZOS).save(EFFECT % "disguise")
size_icon = Image.open(OUT % "size")
size_icon.resize((18, 18), Image.LANCZOS).save(EFFECT % "giant")
size_icon.resize((12, 12), Image.LANCZOS).crop((-3, -3, 15, 15)).save(EFFECT % "tiny")
small = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
small.alpha_composite(size_icon.resize((10, 10), Image.LANCZOS), (4, 4))
small.save(EFFECT % "shrunk")


# Alquimia: círculo de transmutação com um frasco
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.ellipse([W * 0.06, W * 0.06, W * 0.94, W * 0.94], outline=GOLD + (255,), width=K * 2)
d.polygon([(W * 0.5, W * 0.1), (W * 0.88, W * 0.72), (W * 0.12, W * 0.72)], outline=GOLD + (200,), width=K)
d.rectangle([W * 0.44, W * 0.26, W * 0.56, W * 0.44], fill=(200, 230, 240, 255))                 # gargalo
d.ellipse([W * 0.28, W * 0.38, W * 0.72, W * 0.82], fill=(200, 230, 240, 255))                    # vidro
d.ellipse([W * 0.32, W * 0.52, W * 0.68, W * 0.78], fill=PURPLE + (255,))                          # poção
d.rectangle([W * 0.42, W * 0.22, W * 0.58, W * 0.27], fill=(140, 90, 50, 255))                    # rolha
d.ellipse([W * 0.38, W * 0.56, W * 0.46, W * 0.62], fill=(255, 255, 255, 220))                    # brilho
finish(im, PURPLE).save(OUT % "alchemy")

# Golem de Matéria: cara de golem de pedra
im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
STONE, STONE_D = (150, 150, 150), (95, 95, 100)
d.rectangle([W * 0.18, W * 0.14, W * 0.82, W * 0.86], fill=STONE + (255,), outline=STONE_D + (255,), width=K * 2)
for (x0, y0, x1, y1) in ((0.24, 0.24, 0.4, 0.32), (0.55, 0.7, 0.75, 0.78), (0.6, 0.2, 0.74, 0.26)):
    d.rectangle([W * x0, W * y0, W * x1, W * y1], fill=STONE_D + (255,))                          # rachaduras
d.rectangle([W * 0.18, W * 0.36, W * 0.82, W * 0.46], fill=STONE_D + (255,))                      # testa
for ex in (0.34, 0.66):
    d.rectangle([W * (ex - 0.08), W * 0.48, W * (ex + 0.08), W * 0.58], fill=PINK + (255,))       # olhos
d.rectangle([W * 0.44, W * 0.5, W * 0.56, W * 0.72], fill=STONE_D + (255,))                       # nariz
d.rectangle([W * 0.3, W * 0.76, W * 0.7, W * 0.8], fill=(60, 60, 64, 255))                        # boca
finish(im, PURPLE).save(OUT % "matter_golem")
