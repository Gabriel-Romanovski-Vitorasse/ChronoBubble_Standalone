"""Ícones das magias da transmutação (textures/gui/spell_*.png), 32x32.

Uso (na raiz do repositório): python3 tools/textures/make_transmutation_icons.py
Feitiço do Sapo: cara de sapo verde com olhos grandes e uma estrelinha mágica rosa.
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
