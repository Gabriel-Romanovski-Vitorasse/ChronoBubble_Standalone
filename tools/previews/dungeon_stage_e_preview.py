"""Prévia da etapa E da masmorra: o desabamento da arena e o lugar do contrato (dentro do Grimório Negro).

Uso (na raiz): python3 tools/previews/dungeon_stage_e_preview.py desabamento.png contrato.png
Escala: 1 bloco = 4 unidades do desenhista de caixas.
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "models"))
import make_grimoire_demon as demon  # noqa: E402
import make_light_katana as k  # noqa: E402
import make_void_knight as vk  # noqa: E402
from PIL import Image  # noqa: E402

U = 4
STONES = [(62, 58, 74), (54, 50, 66), (70, 66, 82)]


def block(x, y, z, c, glow=False, w=1, h=1, d=1):
    return vk.b(x * U, y * U, z * U, (x + w) * U, (y + h) * U, (z + d) * U, c, None, glow)


def small(parts, at, f=U / 16):
    """Um modelo em pixels (16 = 1 bloco) na escala da cena."""
    out = []
    for e in parts:
        q = dict(e)
        if "__pts" in e:
            q["__pts"] = [tuple(v * f + at[i] * U for i, v in enumerate(c)) for c in e["__pts"]]
            out.append(q)
            continue
        q["from"] = [v * f + at[i] * U for i, v in enumerate(e["from"])]
        q["to"] = [v * f + at[i] * U for i, v in enumerate(e["to"])]
        if e.get("rotation"):
            q["rotation"] = dict(e["rotation"], origin=[v * f + at[i] * U for i, v in enumerate(e["rotation"]["origin"])])
        out.append(q)
    return out


def collapse(step):
    """Arena vista de cima, com a saída na frente (-z). step 0..2: aviso, meio, quase no fim."""
    rnd, p = random.Random(4), []
    eaten = (0, 0.42, 0.8)[step]
    for x in range(-12, 13):
        for z in range(-12, 13):
            r = math.hypot(x, z)
            if r > 12.4:
                continue
            path = abs(x) <= 1 and z < 2
            far = (z + 12) / 24                                              # o chão some do trono para a saída
            if not path and far + rnd.uniform(-0.16, 0.16) > 1 - eaten:
                continue
            crack = step < 2 and not path and far + rnd.uniform(-0.1, 0.1) > 1 - eaten - 0.14
            p.append(block(x, -0.6, z, (120, 50, 190) if crack else rnd.choice(STONES), glow=crack, h=0.6))
    for x in (-3, 3):
        p.append(block(x - 0.5, 0, -13, (84, 78, 100), h=5))
    p.append(block(-3.5, 5, -13, (84, 78, 100), w=7))
    p.append(block(-2.4, 0, -12.8, (90, 200, 255), glow=True, w=4.8, h=0.15, d=0.4))
    for _ in range((3, 7, 9)[step]):                                         # sombra vermelha no chão e a pedra que cai nela
        z = rnd.uniform(-10, 10 - 20 * eaten)
        x = rnd.uniform(-7, 7)
        p.append(block(x - 1.2, 0.02, z - 1.2, (230, 60, 60), glow=True, w=2.4, h=0.06, d=2.4))
        y = rnd.uniform(3, 7)
        p.append(block(x - 0.9, y, z - 0.9, (92, 86, 100), w=1.8, h=1.5, d=1.8))
    p += small(vk.steve(0), (0.3, 0, (-1, -5, -10)[step]))
    return p


def contract():
    """Ilha redonda com cinco pétalas de pedra negra, páginas gigantes de pé em volta e o vazio embaixo."""
    rnd, p = random.Random(9), []
    for x in range(-22, 23):
        for z in range(-22, 23):
            r, a = math.hypot(x, z), math.atan2(z, x)
            edge = 14.5 + 5.0 * abs(math.cos(2.5 * (a + math.pi / 2)))
            if r > edge:
                continue
            vein = abs(math.cos(2.5 * (a + math.pi / 2))) > 0.985 and r > 4 or 9.3 < r < 10.1
            p.append(block(x, -0.6, z, (190, 26, 40) if vein else rnd.choice([(34, 30, 40), (28, 24, 33), (40, 36, 48)]), glow=vein, h=0.6))
    for i in range(10):                                                      # páginas gigantes flutuando
        a = math.radians(36 * i + 18)
        x, z, h = 27 * math.cos(a), 27 * math.sin(a), 9 + 3 * (i % 3)
        if z < -14:
            continue
        r = {"origin": [x * U, 0, z * U], "axis": "y", "angle": -math.degrees(a) + 90}
        p.append(vk.b((x - 4) * U, 2 * U, (z - 0.15) * U, (x + 4) * U, (2 + h) * U, (z + 0.15) * U, (206, 192, 160), r))
        for j in range(3, h + 1, 2):
            p.append(vk.b((x - 3.2) * U, j * U, (z - 0.3) * U, (x + 3) * U, (j + 0.5) * U, (z - 0.15) * U, (110, 96, 86), r))
    p += small(demon.build(2), (0, 0, 7))
    p += small(vk.steve(0), (0, 0, -8))
    return p


if __name__ == "__main__":
    W, H = 620, 520
    sheet = Image.new("RGB", (W * 3, H), (24, 22, 30))
    for i, t in enumerate(("0 a 10 s: rachaduras e as primeiras pedras", "30 s: o chao some do trono para a saida", "55 s: sobra o caminho ate a porta")):
        sheet.paste(k.render(collapse(i), 200, 42, 0, 5.2, (W, H), t, (0, 4, 0)), (i * W, 0))
    sheet.save(sys.argv[1])
    k.render(contract(), 200, 26, 0, 6.2, (1300, 760), "Dentro do Grimorio Negro", (0, 14, 0)).save(sys.argv[2])
