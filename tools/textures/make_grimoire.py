"""Ícone do Grimório do Tempo (assets/chrono_bubble/textures/item/time_grimoire.png), 32x32.

Uso (na raiz do repositório): python3 tools/textures/make_grimoire.py
Versão em ícone do modelo 3D do jogo (GrimoireRenderer): cilindro de páginas creme, o redemoinho das páginas
visto no topo, a estrela no centro e o brilho azulado em volta. Desenhado em 8x e reduzido.
"""
import math
from PIL import Image, ImageDraw, ImageFilter

S, K = 32, 8
OUT = "src/main/resources/assets/chrono_bubble/textures/item/time_grimoire.png"
W = S * K
CX = W / 2
RX, RY = W * 0.36, W * 0.16          # elipse do topo/da base
TOP, BOTTOM = W * 0.30, W * 0.74     # centro das elipses
ARMS, TWIST = 12, 1.1                # linhas do redemoinho (o modelo tem 72 páginas; aqui, menos, para ler em 32px)

CREAM = (246, 240, 224)
SHADOW = (196, 184, 160)
EDGE = (120, 104, 84)

im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(im)

# corpo: faixa vertical com degradê (luz da esquerda) e as bordas das páginas
for x in range(int(CX - RX), int(CX + RX) + 1):
    t = (x - (CX - RX)) / (2 * RX)
    k = 1.0 - 0.28 * t
    col = tuple(int(c * k) for c in CREAM) + (255,)
    dy = RY * math.sqrt(max(0.0, 1 - ((x - CX) / RX) ** 2))
    d.line([(x, TOP), (x, BOTTOM + dy)], fill=col)
for i in range(1, 9):                # bordas das páginas na lateral
    a = math.pi * i / 9
    x = CX - RX * math.cos(a)
    dy = RY * math.sin(a)
    d.line([(x, TOP + dy), (x, BOTTOM + dy)], fill=SHADOW + (255,), width=K // 2)
d.arc([CX - RX, BOTTOM - RY, CX + RX, BOTTOM + RY], 0, 180, fill=EDGE + (255,), width=K)

# topo: elipse clara com o redemoinho das páginas
d.ellipse([CX - RX, TOP - RY, CX + RX, TOP + RY], fill=(255, 252, 240, 255), outline=EDGE + (255,), width=K)
for i in range(ARMS):
    base = 2 * math.pi * i / ARMS
    pts = []
    for s in range(13):
        f = s / 12
        r = 0.08 + 0.9 * f
        a = base + TWIST * f
        pts.append((CX + RX * r * math.cos(a), TOP + RY * r * math.sin(a)))
    d.line(pts, fill=SHADOW + (255,), width=K // 2)
d.line([(CX - RX + K / 2, TOP), (CX - RX + K / 2, BOTTOM)], fill=EDGE + (255,), width=K)
d.line([(CX + RX - K / 2, TOP), (CX + RX - K / 2, BOTTOM)], fill=EDGE + (255,), width=K)

# brilho azulado em volta
alpha = im.split()[3].filter(ImageFilter.MaxFilter(K * 2 + 1)).filter(ImageFilter.GaussianBlur(K * 1.2))
halo = Image.new("RGBA", im.size, (140, 205, 255, 0))
halo.putalpha(alpha.point(lambda a: int(a * 0.7)))
out = Image.alpha_composite(halo, im)

# estrela no centro do topo
d = ImageDraw.Draw(out)
glow = Image.new("RGBA", out.size, (0, 0, 0, 0))
ImageDraw.Draw(glow).ellipse([CX - K * 4, TOP - K * 3, CX + K * 4, TOP + K * 3], fill=(170, 220, 255, 200))
out = Image.alpha_composite(out, glow.filter(ImageFilter.GaussianBlur(K * 1.5)))
d = ImageDraw.Draw(out)
for (w, h, col) in ((K * 6.5, K * 1.6, (190, 228, 255, 255)), (K * 4.5, K * 0.9, (255, 255, 255, 255))):
    d.polygon([(CX - w, TOP), (CX - h, TOP - h), (CX, TOP - w * 0.9), (CX + h, TOP - h),
               (CX + w, TOP), (CX + h, TOP + h), (CX, TOP + w * 0.9), (CX - h, TOP + h)], fill=col)

out.resize((S, S), Image.LANCZOS).save(OUT)
