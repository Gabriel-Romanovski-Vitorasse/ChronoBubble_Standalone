"""Prévia animada da luta do contrato: cada quadro mostra um golpe com o aviso no chão e a resposta do jogador.

Uso (na raiz): python3 tools/previews/grimoire_demon_fight_preview.py 1 parte1.gif      (ou 2 parte2.gif)
Velocidade real: 1 quadro = 2 ticks (0,1 s). 16 unidades = 1 bloco. O jogador (Steve) está em -z, na frente dele.
"""
import math
import os
import sys
from multiprocessing import Pool

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "models"))
import make_grimoire_demon as d  # noqa: E402
import make_light_katana as k  # noqa: E402
import make_void_knight as vk  # noqa: E402
from PIL import Image, ImageDraw, ImageFont  # noqa: E402

B = 16
W, H = 460, 380
STONE, STONE_LO, WARN, HIT, SAFE = (74, 68, 82), (60, 55, 68), (150, 34, 40), (255, 70, 60), (90, 200, 230)


def lerp(keys, t):
    """Valor no tick t a partir de [(tick, v...)]."""
    if t <= keys[0][0]:
        return keys[0][1:]
    for a, c in zip(keys, keys[1:]):
        if t <= c[0]:
            f = (t - a[0]) / (c[0] - a[0])
            return tuple(u + (v - u) * f for u, v in zip(a[1:], c[1:]))
    return keys[-1][1:]


def ground(pts, y, color, glow=False, res=4):
    p = []
    d.cut(p, [(x * B, z * B) for x, z in pts], 0, color, res, 1.0, glow, lambda q: (q[0], y + q[2], q[1]))
    return p


def circle(x, z, r, a0=0, a1=360):
    pts = [(x + r * math.cos(math.radians(a)), z + r * math.sin(math.radians(a))) for a in range(int(a0), int(a1) + 1, 10)]
    return pts if a1 - a0 >= 360 else [(x, z)] + pts


def ring(x, z, r, y, color):
    p = []
    for i in range(24):
        a, c = math.radians(15 * i), math.radians(15 * i + 15)
        d.prism(p, ((x + r * math.cos(a)) * B, y, (z + r * math.sin(a)) * B), ((x + r * math.cos(c)) * B, y, (z + r * math.sin(c)) * B), 1.4, 1.4, color, 0.6, 0.6, True)
    return p


def steve(x, z, y=0, lean=0):
    return [k.moved(e, lambda q: (q[0] + x * B, q[1] + y * B, q[2] + z * B)) for e in vk.steve(0)]


def mark(shape, t, start, hit):
    """O aviso: vermelho escuro crescendo até o golpe, um clarão quando acerta."""
    if start <= t < hit:
        return ground(shape, 0.8, WARN, False, 2)
    return ground(shape, 0.9, HIT, True, 2) if hit <= t < hit + 5 else []


def boss(name, t, at=(0, 0), up=0, yaw=0, weapon=None):
    return d.posed(d.at_tick(name, t), (at[0] * B, up * B, at[1] * B), yaw, weapon)


def floor(r=6, z=-2):
    return ground(circle(0, z, r), 0, STONE, False, 8) + ring(0, z, r * 0.97, 0.2, (120, 30, 40))


# ---------- cenas: (título, texto, ticks, escala, centro, função) ----------
def intro(t):
    return floor(4.5, -1) + boss("INTRO", t) + steve(0, -4)


def claw(t):
    z, = lerp([(0, -2.4), (9, -2.4), (14, -4.2), (30, -4.2), (40, -2.4)], t)
    return floor(5, -1.5) + mark(circle(0, 0, 3.5, 220, 320), t, 4, 14) + mark(circle(0, -0.5, 3.5, 220, 320), t, 19, 22) + boss("CLAW", t) + steve(0, z)


def slayer(t):
    bz, up = lerp([(0, 0, 0), (12, 0, 0), (18, -1.6, 2.2), (24, -3.0, 2.4), (28, -3.6, 0), (66, -3.6, 0)], t)
    x, z = lerp([(0, 0, -5), (12, 0, -5), (26, 4.8, -6), (34, 4.8, -6), (44, 1.6, -5), (66, 1.6, -5)], t)
    p = floor(8, -4) + mark(circle(0, -5, 4), t, 10, 28)
    if 28 <= t < 36:
        p += ring(0, -5, 1.5 + (t - 28) * 0.35, 1.5, (230, 60, 60))
    return p + boss("SLAYER", t, (0, bz), up, 0, "slayer") + steve(x, z)


def dweller(t):
    # quem espera ganha a abertura; quem bate leva o corte de volta
    z, = lerp([(0, -4), (68, -4), (76, -1.7), (100, -1.7), (108, -4)], t)
    p = floor(5.5, -1.5) + boss("DWELLER", t, weapon="dweller") + steve(0, z)
    return p + (ring(0, 0, 1.6, 1.2, SAFE) if 8 <= t < 62 else [])


def returned(t):
    x, z = lerp([(0, 0, -2), (4, 0, -2), (10, 0, -3.4), (20, 2.4, -3.8), (50, 2.4, -3.8)], t)
    p = floor(7, -3.5) + mark([(-1, -0.6), (1, -0.6), (1, -10), (-1, -10)], t, 6, 23) + boss("RETURN", t, weapon="dweller") + steve(x, z)
    if 23 <= t < 31:
        far = -1.5 - (t - 23) * 1.1
        d.prism(p, (-1.0 * B, 14, far * B), (1.0 * B, 22, far * B), 3, 3, (20, 14, 20), 3, 3)
        d.prism(p, (-1.0 * B, 14, (far - 0.25) * B), (1.0 * B, 22, (far - 0.25) * B), 1, 1, HIT, 1, 1, True)
    return p


def destroyer(t):
    z, = lerp([(0, -3), (8, -3), (17, -6), (30, -6), (44, -3)], t)
    return floor(7, -2.5) + mark(circle(0, 0, 5, 210, 330), t, 4, 20) + boss("DESTROYER", t, weapon="destroyer") + steve(0, z)


def slasher(t):
    bz, = lerp([(0, 0), (19, 0), (22, -8), (60, -8)], t)
    x, z = lerp([(0, 0, -5), (10, 0, -5), (18, 2.4, -5), (28, 2.4, -5), (36, 1.4, -6.8), (60, 1.4, -6.8)], t)
    p = floor(7, -4) + mark([(-0.9, 0), (0.9, 0), (0.9, -8.6), (-0.9, -8.6)], t, 4, 21)
    return p + boss("SLASHER", t, (0, bz), 0, 0, "slasher") + steve(x, z)


def around(t, thrown=0):
    return d.orbit(t * 0.09, 21, 36) if not thrown else []


def change(t):
    p = floor(4.5, 0) + boss("CHANGE", t) + steve(0, -4)
    if t >= 30:
        r = min(1, (t - 30) / 10)
        p += d.orbit(t * 0.09, 6 + 16 * r, 20 + 16 * r)
        if t < 40:
            p += ring(0, 0, 0.5 + (t - 30) * 0.35, 1.5, HIT)
    return p


def rain(t):
    up, = lerp([(0, 0), (8, 3.2), (80, 3.2), (90, 0), (98, 0)], t)
    spots = [(0, -4.2), (2.2, -4.6), (0.6, -6.4), (-1.8, -5.2)]
    x, z = lerp([(0, 0, -4.2), (18, 0, -4.2), (26, 2.2, -4.6), (36, 2.2, -4.6), (44, 0.6, -6.4), (54, 0.6, -6.4), (62, -1.8, -5.2), (70, -1.8, -5.2), (78, 0, -4.2), (98, 0, -4.2)], t)
    p = floor(6.5, -2.5) + boss("RAIN", t, up=up) + steve(x, z)
    left = []
    for i, (kind, (sx, sz)) in enumerate(zip(d.SWORDS, spots)):
        hit = 26 + 18 * i
        if t >= hit - 14:
            p += mark(circle(sx, sz, 1.4), t, hit - 14, hit)
        if t < hit - 4:
            left.append(i)
        elif t < 84:
            y, = lerp([(hit - 4, 5.0), (hit, 1.7)], t)
            d.sword(p, kind, (sx * B, y * B, sz * B))
        else:
            left.append(i)
    q = d.orbit(t * 0.09, 21, 36 + up * B)
    n = len(q) // 4
    for i in left:
        p += q[i * n:(i + 1) * n]
    return p


def island(a):
    return 7.2 + 2.6 * abs(math.cos(2.5 * (a + math.pi / 2)))


def petal(t):
    """Uma pétala acende por 2 s, some por 8 s (aqui encurtado) e volta."""
    p = []
    for i in range(5):
        mid = -90 + 72 * i
        pts = [(0, 0)] + [(island(math.radians(a)) * math.cos(math.radians(a)), island(math.radians(a)) * math.sin(math.radians(a))) for a in range(mid - 36, mid + 37, 6)]
        if i == 0 and 48 <= t < 86:
            pts = [(q[0], q[1]) for q in circle(0, 0, 2.6, mid - 36, mid + 36)]
        warn = i == 0 and 8 <= t < 48
        p += ground(pts, 0, ((190, 40, 44) if (t // 4) % 2 else WARN) if warn else (STONE if i % 2 else STONE_LO), warn and (t // 4) % 2 == 1, 8)
    x, z = lerp([(0, 0, -5.5), (18, 0, -5.5), (42, 4.6, -1.8), (100, 4.6, -1.8)], t)
    a, = lerp([(0, 0), (20, 0), (44, -65), (100, -65)], t)
    return p + d.posed(d.at_tick("IDLE", t % 48), (0, 0, 0), a) + d.orbit(t * 0.09, 21, 36) + steve(x, z)


def combo(t):
    """Leque e, sem pausa, o avanço da katana."""
    if t < 28:
        return floor(7, -4) + mark(circle(0, 0, 5, 210, 330), t, 4, 20) + boss("DESTROYER", t, weapon="destroyer") + steve(*lerp([(0, 0, -3), (8, 0, -3), (17, 0, -6), (28, 0, -6)], t)) + d.orbit(t * 0.09, 21, 36)[:0]
    q = t - 28
    bz, = lerp([(0, 0), (19, 0), (22, -8), (60, -8)], q)
    p = floor(7, -4) + mark([(-0.9, 0), (0.9, 0), (0.9, -8.6), (-0.9, -8.6)], q, 4, 21)
    return p + boss("SLASHER", q, (0, bz), 0, 0, "slasher") + steve(*lerp([(0, 0, -6), (8, 0, -6), (17, 2.4, -6), (60, 2.4, -6)], q))


def kneel(t):
    z, = lerp([(0, -4), (60, -4), (78, -1.75), (100, -1.75)], t)
    return floor(4, -1.5) + boss("KNEEL", min(t, 48)) + steve(0.35, z)


def seal(t):
    p = floor(4, -1.5) + steve(0.35, -1.75)
    if t < 26:
        return p + boss("SEAL", t) + (ring(0, -0.9, 0.4 + 0.12 * (t % 13), 1.5, HIT) if t > 4 else [])
    if t < 36:
        f = (t - 26) / 10
        return p + d.posed(d.at_tick("SEAL", 40), (0, 0, 0), 0, None, 1 - 0.65 * f)
    y = 14 + 2.5 * math.sin((t - 36) * 0.18)
    y = 14 * min(1, (t - 36) / 8) + (y - 14)
    x = min(1, (t - 36) / 14) * -1.5 * B
    return p + [k.moved(e, lambda q: (q[0] + x, q[1] + y, q[2] - min(1, (t - 36) / 14) * 1.2 * B)) for e in d.small()]


SCENES = {
    "1": [("Chegada", "abre as asas e ri", 110, 3.1, (0, 24, -26), intro), ("Garras", "recue dois passos", 44, 3.1, (0, 24, -22), claw),
          ("Matadora: salto", "saia do circulo; ele fica preso 1,4 s", 72, 2.0, (0, 18, -66), slayer), ("Habitadora: guarda", "espere: ele cansa e abre a guarda", 110, 2.9, (0, 22, -24), dweller),
          ("Habitadora: devolver", "bateu na guarda? o corte volta reto", 56, 2.3, (0, 18, -50), returned), ("Destruidora: leque", "saia do alcance (5 blocos)", 50, 2.5, (0, 20, -40), destroyer)],
    "2": [("Katana: avanco", "saia da linha; as costas dele ficam abertas", 60, 2.1, (0, 16, -62), slasher), ("Metade da vida", "as quatro espadas saem dele", 66, 2.6, (0, 28, -14), change),
          ("Chuva de espadas", "ande sempre; elas voltam no fim", 100, 2.0, (0, 50, -38), rain), ("Petala que se apaga", "2 s de aviso (sumico encurtado aqui)", 100, 1.55, (0, 14, 0), petal),
          ("Sequencia", "leque e avanco sem pausa", 86, 2.1, (0, 16, -62), combo), ("O contrato", "ajoelha, estende a mao, aperto e forma pequena", 180, 3.4, (0, 18, -14), lambda t: kneel(t) if t < 90 else seal(t - 90))],
}


def font(n):
    try:
        return ImageFont.truetype("DejaVuSans-Bold.ttf", n)
    except OSError:
        return ImageFont.load_default(n)


def frame(job):
    part, i, t = job
    k.BACK = (112, 98, 86)
    title, text, ticks, px, center, fn = SCENES[part][i]
    im = k.render(fn(t), 236, 20, 0, px, (W, H), "", center)
    g = ImageDraw.Draw(im)
    g.text((10, 8), title, font=font(17), fill=(255, 255, 255))
    g.text((10, 30), text, font=font(12), fill=(240, 224, 196))
    return im


if __name__ == "__main__":
    part, out = sys.argv[1:3]
    scenes = SCENES[part]
    jobs = [(part, i, t) for i, s in enumerate(scenes) for t in range(0, s[2], 2)]
    with Pool(2) as pool:
        done = dict(zip([(i, t) for _, i, t in jobs], pool.map(frame, jobs, 6)))
    total = max(s[2] for s in scenes)
    sheets = []
    for t in range(0, total, 2):
        sheet = Image.new("RGB", (W * 3, H * 2))
        for i, s in enumerate(scenes):
            sheet.paste(done[i, t % s[2]], (i % 3 * W, i // 3 * H))
        sheets.append(sheet)
    picks = sheets[2::max(1, len(sheets) // 6)][:6]                       # a paleta sai de vários momentos, mais as cores dos avisos
    base = Image.new("RGB", (W * 3, H * len(picks) + 90))
    for i, q in enumerate(picks):
        base.paste(q.resize((W * 3, H)), (0, i * H))
    for i, c in enumerate((WARN, HIT, (150, 20, 30), (196, 14, 26), SAFE)):
        base.paste(c, (i * W * 3 // 5, H * len(picks), (i + 1) * W * 3 // 5, H * len(picks) + 90))
    pal = base.quantize(128)
    small = [q.quantize(palette=pal, dither=Image.Dither.NONE) for q in sheets]
    small[0].save(out, save_all=True, append_images=small[1:], duration=100, loop=0, optimize=False)
    print(len(sheets), "quadros")
