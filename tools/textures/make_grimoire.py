"""Ícone do Grimório do Tempo (assets/chrono_bubble/textures/item/time_grimoire.png), 32x32.

Uso (na raiz do repositório): python3 tools/textures/make_grimoire.py
Versão em ícone do modelo 3D do jogo (GrimoireRenderer): cilindro de páginas creme, o redemoinho das páginas
visto no topo, a estrela no centro e o brilho azulado em volta. Desenhado em 8x e reduzido.
Gera os dois: Tempo (creme, estrela) e Relâmpago (azul-gelo, raio em zigue-zague, brilho ciano).
"""
import math
from PIL import Image, ImageDraw, ImageFilter

S, K = 32, 8
OUT = "src/main/resources/assets/chrono_bubble/textures/item/%s_grimoire.png"
W = S * K
CX = W / 2
RX, RY = W * 0.36, W * 0.16          # elipse do topo/da base
TOP, BOTTOM = W * 0.30, W * 0.74     # centro das elipses
ARMS, TWIST = 12, 1.1                # linhas do redemoinho (o modelo tem 72 páginas; aqui, menos, para ler em 32px)


def draw(magic):
    lightning = magic == "lightning"
    CREAM = (226, 238, 250) if lightning else (246, 240, 224)
    SHADOW = (150, 190, 225) if lightning else (196, 184, 160)
    EDGE = (70, 110, 150) if lightning else (120, 104, 84)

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
    d.ellipse([CX - RX, TOP - RY, CX + RX, TOP + RY], fill=((240, 248, 255, 255) if lightning else (255, 252, 240, 255)), outline=EDGE + (255,), width=K)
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
    halo = Image.new("RGBA", im.size, (90, 240, 255, 0) if lightning else (140, 205, 255, 0))
    halo.putalpha(alpha.point(lambda a: int(a * 0.7)))
    out = Image.alpha_composite(halo, im)

    # estrela no centro do topo
    d = ImageDraw.Draw(out)
    glow = Image.new("RGBA", out.size, (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse([CX - K * 4, TOP - K * 3, CX + K * 4, TOP + K * 3], fill=((120, 240, 255, 220) if lightning else (170, 220, 255, 200)))
    out = Image.alpha_composite(out, glow.filter(ImageFilter.GaussianBlur(K * 1.5)))
    d = ImageDraw.Draw(out)
    if lightning:
        # raio em zigue-zague (contorno ciano e miolo branco) no lugar da estrela, e duas faíscas na lateral
        bolt = [(CX + K * 2.5, TOP - K * 8), (CX - K * 4, TOP + K * 0.8), (CX + K * 0.3, TOP + K * 0.8),
                (CX - K * 2.5, TOP + K * 9), (CX + K * 4.5, TOP - K * 1.8), (CX + K * 0.6, TOP - K * 1.8)]
        d.polygon(bolt, fill=(110, 235, 255, 255), outline=(40, 120, 170, 255))
        inner = [((x - CX) * 0.55 + CX, (y - TOP) * 0.55 + TOP) for x, y in bolt]
        d.polygon(inner, fill=(255, 255, 255, 255))
        for sx, sy in ((CX - RX * 0.7, (TOP + BOTTOM) / 2), (CX + RX * 0.6, BOTTOM - K * 3)):
            d.line([(sx, sy), (sx + K * 2, sy + K * 1.5), (sx + K * 0.5, sy + K * 2.5), (sx + K * 2.5, sy + K * 4)],
                   fill=(120, 240, 255, 255), width=K)
    else:
        for (w, h, col) in ((K * 6.5, K * 1.6, (190, 228, 255, 255)), (K * 4.5, K * 0.9, (255, 255, 255, 255))):
            d.polygon([(CX - w, TOP), (CX - h, TOP - h), (CX, TOP - w * 0.9), (CX + h, TOP - h),
                       (CX + w, TOP), (CX + h, TOP + h), (CX, TOP + w * 0.9), (CX - h, TOP + h)], fill=col)

    out.resize((S, S), Image.LANCZOS).save(OUT % magic)


draw("time")      # o do Relâmpago é um livro: veja make_lightning_book.py
