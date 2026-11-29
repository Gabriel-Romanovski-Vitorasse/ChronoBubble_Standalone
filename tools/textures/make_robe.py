"""Texturas do conjunto do Rei Mago (estrela, manto, vestes e botas), tiradas da skin do Rei Mago feita pelo Gabriel.

Uso (na raiz do repositório): python3 tools/textures/make_robe.py caminho/da/skin.png
A skin (64x64) não fica no repositório; só a roupa sai dela:
- armadura (64x32, mesmo layout da metade de cima da skin): corpo + braços no manto, pernas nas vestes, com a
  camada de fora (jaqueta, mangas, calça) por cima da de dentro; pele e barba viram transparente;
- estrela (capacete): a marca de estrela na testa, de 4 pontas, em volta do pixel azul que já está na skin;
- botas: as 4 linhas de baixo das pernas (faixa azul, barra dourada e sapato) e a sola;
- ícones 16x16: a estrela, a frente do corpo com os braços (manto), a frente das pernas (vestes) e as botas.
"""
import sys
from PIL import Image

A = "src/main/resources/assets/chrono_bubble/textures/"
SKIN_TONES = {(244, 204, 180), (17, 17, 17), (36, 25, 20)}   # pele e barba (ficam de fora da roupa)

sk = Image.open(sys.argv[1]).convert("RGBA")


def layer(base_box, over_xy):
    """Recorte da camada de dentro com a de fora por cima, sem pele."""
    x0, y0, x1, y1 = base_box
    part = sk.crop(base_box)
    part.alpha_composite(sk.crop((over_xy[0], over_xy[1], over_xy[0] + x1 - x0, over_xy[1] + y1 - y0)))
    px = part.load()
    for y in range(part.height):
        for x in range(part.width):
            if px[x, y][3] and px[x, y][:3] in SKIN_TONES:
                px[x, y] = (0, 0, 0, 0)
    return part


body = layer((16, 16, 40, 32), (16, 32))
arm = layer((40, 16, 56, 32), (40, 32))
leg = layer((0, 16, 16, 32), (0, 32))

robe = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
robe.paste(body, (16, 16))
robe.paste(arm, (40, 16))
# estrela na testa (frente da cabeça = x 8..16, y 8..16 do layout); centro no pixel azul da skin
STAR_DARK, STAR_MID, STAR_LIGHT = (29, 35, 84, 255), (58, 70, 130, 255), (150, 170, 225, 255)
cx, cy = 14, 10
# estrela pequena: centro claro e 4 pontas de 1 pixel (3x3), metade da primeira vers\u00e3o
for (dx, dy), col in {(0, 0): STAR_LIGHT, (-1, 0): STAR_DARK, (1, 0): STAR_DARK, (0, -1): STAR_DARK, (0, 1): STAR_DARK}.items():
    if 8 <= cx + dx < 16:
        robe.putpixel((cx + dx, cy + dy), col)

# botas: na camada "humanoid", a região das pernas (0..16, 16..32) fica livre (as vestes usam outra camada)
base_leg = sk.crop((0, 16, 16, 32))
boots = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
boots.paste(base_leg.crop((0, 12, 16, 16)), (0, 12))          # 4 linhas de baixo, em volta da perna
boots.paste(base_leg.crop((8, 0, 12, 4)), (8, 0))             # sola
robe.paste(boots, (0, 16))
robe.save(A + "entity/equipment/humanoid/wizard_king.png")

legs = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
legs.paste(leg, (0, 16))
legs.save(A + "entity/equipment/humanoid_leggings/wizard_king.png")

OUTLINE = (40, 16, 16, 255)


def outlined(icon):
    out = icon.copy()
    src = icon.load()
    dst = out.load()
    for y in range(16):
        for x in range(16):
            if src[x, y][3]:
                continue
            if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and src[x + dx, y + dy][3] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                dst[x, y] = OUTLINE
    return out


# manto: frente do braço direito, do corpo e do braço esquerdo (espelho), 16x12, com os braços um pouco mais baixos
front_arm = arm.crop((4, 4, 8, 16))
icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
icon.alpha_composite(body.crop((4, 4, 12, 16)), (4, 1))
icon.alpha_composite(front_arm.crop((1, 0, 4, 12)), (1, 2))
icon.alpha_composite(front_arm.transpose(Image.FLIP_LEFT_RIGHT).crop((0, 0, 3, 12)), (12, 2))
outlined(icon).save(A + "item/wizard_king_robe.png")

# vestes: as duas pernas lado a lado
front_leg = leg.crop((4, 4, 8, 16))
icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
icon.alpha_composite(front_leg, (3, 2))
icon.alpha_composite(front_leg.transpose(Image.FLIP_LEFT_RIGHT), (9, 2))
icon.alpha_composite(body.crop((4, 11, 12, 12)), (4, 1))          # barra da cintura
outlined(icon).save(A + "item/wizard_king_leggings.png")

# estrela: 4 pontas, escura por fora e clara no meio
icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
c = 7.5
for y in range(16):
    for x in range(16):
        dx, dy = abs(x - c), abs(y - c)
        # losango alongado nas duas direções = estrela de 4 pontas
        r = min(dx * 0.45 + dy * 1.6, dx * 1.6 + dy * 0.45)
        if r < 7.2:
            icon.putpixel((x, y), STAR_LIGHT if r < 2.2 else STAR_MID if r < 4.6 else STAR_DARK)
outlined(icon).save(A + "item/wizard_king_star.png")

# botas: duas botas lado a lado (faixa azul, barra dourada, sapato), vistas de frente e um pouco de lado
front = base_leg.crop((4, 11, 8, 16))     # 5 linhas da frente: branco, azul, dourado, dourado, sapato
icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for bx in (2, 9):
    big = front.resize((4, 10), Image.NEAREST)
    icon.alpha_composite(big, (bx, 3))
    shoe = front.getpixel((0, 4))
    for x in range(bx, bx + 6):            # bico do sapato para a frente
        icon.putpixel((x, 13), shoe)
        icon.putpixel((x, 12), shoe)
outlined(icon).save(A + "item/wizard_king_boots.png")
