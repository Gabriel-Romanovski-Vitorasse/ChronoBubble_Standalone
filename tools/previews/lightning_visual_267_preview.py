"""Prévia do visual novo da Magia do Relâmpago (2.6.7), antes de entrar no jogo.

Uso (na raiz): python3 tools/previews/lightning_visual_267_preview.py SAIDA.png [ASTRAUZA.gif]
A mesma cena das prévias anteriores e as runas do Mana Method. Raios, aros, nuvens e esferas são quads desenhados por código.
"""
import math
import os
import random
import sys
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import mana_method_preview as mana
from mana_method_preview import X, Y, Z, base, runes
from spatial_visual_262_preview import FONT, Scene, V, basis, clamp, ease, unit, zombie

CORE, ICE, BLUE, DEEP = (244, 253, 255), (128, 226, 255), (52, 150, 255), (28, 70, 214)
SPARK = (255, 244, 150)
base.GLOW += [CORE, ICE, BLUE, SPARK]
INK = (CORE, BLUE)
W, H = base.W, base.H


def mage(s, x=0.0, z=0.0, arms=True):
    zombie(s, x, z, skin=(224, 176, 140), shirt=(70, 60, 120), legs=(44, 40, 76), arms=arms)


def husk(s, x, z):
    zombie(s, x, z, skin=(150, 132, 92), shirt=(120, 98, 62), legs=(96, 78, 52), arms=False)


# ---------------------------------------------------------------- peças

def path(a, b, amp, n, r):
    """Zigue-zague de ângulos secos entre a e b."""
    u, v = basis(b - a)
    p = [a]
    for i in range(1, n):
        k = (i + r.uniform(-.3, .3)) / n
        p.append(a + (b - a) * k + u * r.uniform(-amp, amp) + v * r.uniform(-amp, amp))
    return p + [b]


def strand(s, p, w, al, taper=True):
    """Uma linha de raio: borda azul, corpo ciano e miolo branco, afinando até virar ponta."""
    n = len(p) - 1
    for m, rgb, a in ((3.4, DEEP, .30), (2.1, BLUE, .62), (1.35, ICE, .85), (.7, CORE, 1)):
        for i in range(n):
            w0, w1 = (w * m * (1 - .8 * j / n if taper else 1) / 2 for j in (i, i + 1))
            side = base.np.cross(p[i + 1] - p[i], (p[i] + p[i + 1]) / 2 - s.eye)
            if base.np.linalg.norm(side) < 1e-9:
                continue
            side = unit(side)
            over = unit(p[i + 1] - p[i]) * w * m * .12
            s.add([p[i] + side * w0 - over, p[i + 1] + side * w1 + over, p[i + 1] - side * w1 + over, p[i] - side * w0 - over], rgb, 255 * a * al)


def bolt(s, a, b, w, seed, amp=.3, twigs=3, al=1.0, taper=False):
    """O raio com galhos afiados saindo dos cantos do zigue-zague."""
    r = random.Random(seed)
    n = max(4, int(base.np.linalg.norm(b - a) * 1.1))
    p = path(a, b, amp, n, r)
    d = unit(b - a)
    for _ in range(twigs):
        i = r.randrange(1, n)
        u, v = basis(d)
        t = r.random() * 6.28
        out = unit(d * r.uniform(.3, 1) + (u * math.cos(t) + v * math.sin(t)) * 1.1)
        L = r.uniform(.8, 2.2) * (amp / .3)
        strand(s, path(p[i], p[i] + out * L, amp * .45, 3, r), w * .5, al * .9)
    strand(s, p, w, al, taper)


def seal(s, c, u, v, r, t, al=255, count=None, inner=True, part=1.0, seed=0):
    """O círculo mágico: runas entre dois aros, e um aro menor girando ao contrário."""
    n = base.np.cross(u, v)
    size = r * .2
    for k, w in ((1.0, .035), (.74, .025)):
        s.ring(c, n, r * k, r * w * 1.9, BLUE, al * .7 * part)
        s.ring(c, n, r * k, r * w * .8, CORE, al * part)
    runes(s, c, u, v, r * .87, count or 16, size, INK, al, t * .04, part, seed=seed)
    if inner:
        s.ring(c, n, r * .5, r * .03, ICE, al * .9 * part)
        runes(s, c, u, v, r * .61, 9, size * .8, INK, al * .9, -t * .06, part, seed=seed + 3)
        for k in range(2):                                           # dois triângulos: a estrela de seis pontas no meio
            p = [c + (u * math.cos(a) + v * math.sin(a)) * r * .48 for a in (t * .03 + k * math.pi / 3 + j * 2.0944 for j in range(4))]
            for a, b in zip(p, p[1:]):
                s.ribbon(a, b, r * .03, ICE, al * .85 * part)


def halo(s, c, r, al, layers=((1.5, DEEP, .16), (1.18, BLUE, .32), (.92, ICE, .6), (.62, CORE, 1))):
    for i, (k, rgb, a) in enumerate(layers):
        s.disc(c, r * k, rgb, 255 * a * al, .01 * i)


def orb(s, c, r, seed, al=1.0, arcs=7):
    """Esfera de raios: núcleo claro, casca azul e arcos secos passando por fora."""
    q = random.Random(seed)
    halo(s, c, r, al)
    for _ in range(arcs):
        a, b = (unit(V(q.gauss(0, 1), q.gauss(0, 1), q.gauss(0, 1))) for _ in range(2))
        p = [c + unit(a * (1 - k / 8) + b * k / 8) * r * q.uniform(1.0, 1.22) for k in range(9)]
        strand(s, p, r * .055, al)


def spikes(s, c, r, n, w, seed, up=0.0, al=1.0):
    """Pontas afiadas estourando de um ponto."""
    q = random.Random(seed)
    for _ in range(n):
        d = unit(V(q.gauss(0, 1), abs(q.gauss(0, 1)) * up + q.gauss(0, 1) * (1 - up), q.gauss(0, 1)))
        strand(s, path(c + d * r * .15, c + d * r * q.uniform(.6, 1.1), r * .07, 3, q), w, al)


def clouds(s, y, r, t, dark=1.0, lit=0.0, n=46, seed=2):
    """Nuvens de tempestade em blocos, girando em volta do círculo; acendem por baixo no raio."""
    q = random.Random(seed)
    for _ in range(n):
        a, d, h = q.random() * 6.28 + t * .02, r * (1 + .75 * q.random()), q.random()
        c = V(math.cos(a) * d, y + 1.0 + 1.3 * h, math.sin(a) * d)
        e = V(q.uniform(.7, 1.5), q.uniform(.4, .8), q.uniform(.7, 1.5)) * dark
        g = 46 + 30 * h
        s.box(tuple(c - e), tuple(c + e), (g + 24 * lit, g + 4 + 62 * lit, g + 18 + 118 * lit))


def ground_mark(s, c, r, t, al):
    """O aviso no chão: o reflexo do círculo do céu, com quatro riscos fechando."""
    s.ring(c + V(0, .05, 0), Y, r, .09, ICE, 230 * al)
    s.ring(c + V(0, .05, 0), Y, r * .9, .04, CORE, 200 * al)
    for j in range(4):
        a = j * math.pi / 2 + t * .03
        d = V(math.cos(a), 0, math.sin(a))
        s.ribbon(c + d * r * 1.25 + V(0, .06, 0), c + d * r * .72 + V(0, .06, 0), .1, CORE, 240 * al)


# ---------------------------------------------------------------- Astrauza Celeste

SKY = dict(eye=(5.5, 3.4, 16.5), at=(0, 8.1, 0), fov=74, ground=22)


def astrauza(t):
    """t em ticks: 0 a 30 o aviso, 30 o raio, depois a marca queimada."""
    s = Scene(**SKY)
    k = clamp(t / 30)
    after = t - 30
    lit = clamp(1 - after / 8) if after >= 0 else 0
    clouds(s, 15.4, 8.2 - 3.0 * ease(k), t * 1.5, .5 + .7 * ease(k), lit)
    fade = clamp(1 - (after - 6) / 10) if after > 0 else 1
    if fade > 0:
        seal(s, V(0, 15.0, 0), X, Z, 1.2 + 3.6 * ease(k), t * 1.6, 255 * fade, 20, part=clamp(k * 1.5))
    if after < 0:
        ground_mark(s, V(0, 0, 0), 2.5, t, clamp(k * 2))
        q = random.Random(int(t / 2))
        for _ in range(int(4 * k + .5)):                             # raios pulando de nuvem em nuvem
            a = q.random() * 6.28
            p = V(math.cos(a) * 5.5, 15.6, math.sin(a) * 5.5)
            bolt(s, p, p + V(q.uniform(-3, 3), q.uniform(-.8, .8), q.uniform(-3, 3)), .07, q.random(), .3, 1)
    else:
        burn(s, clamp(after / 3), after)
        al = clamp(1 - after / 9)
        if al > 0:
            wide = 1.0 if after < 5 else .5
            top, bot = V(0, 15, 0), V(0, 0, 0)
            for w, rgb, a in ((2.6, DEEP, .25), (1.7, BLUE, .45), (1.05, ICE, .85), (.62, CORE, 1)):
                s.ribbon(top, bot, w * 1.25 * wide, rgb, 255 * a * al)
            seed = int(after / 2)
            for j in range(3):
                bolt(s, V(0, 15, 0), V(0, 0, 0), .16, 40 + j + seed * 7, .8, 5, al)
            spikes(s, V(0, .25, 0), 3.4 * ease((after + 2) / 5), 16, .2, 5 + seed, .75, al)
            s.ring(V(0, .12, 0), Y, 1 + 2.6 * ease(after / 6), .22, ICE, 255 * al)
            s.ring(V(0, .12, 0), Y, 1 + 2.6 * ease(after / 6), .08, CORE, 255 * al)
    husk(s, .5, .3)
    husk(s, -4.6, 1.4)
    mage(s, -3.4, 7.6, False)
    return s


def burn(s, k, after):
    """A marca queimada no chão: uma estrela torta de fuligem com rachaduras finas que ainda brilham."""
    q = random.Random(12)
    hot = clamp(1 - after / 40)
    for size, rgb, al in ((1.0, (44, 40, 38), 150), (.68, (20, 18, 24), 235)):
        pts = []
        for i in range(44):
            a = i * 2 * math.pi / 44
            d = (q.uniform(1.75, 2.5) if i % 4 == 0 else q.uniform(.95, 1.35)) * size * k
            pts.append(V(math.cos(a) * d, .02 + .01 * (size < 1), math.sin(a) * d))
        for i in range(44):
            s.add([V(0, pts[0][1], 0), pts[i], pts[(i + 1) % 44]], rgb, al)
    for i in range(11):
        a = i * .571 + q.uniform(-.2, .2)
        p = [V(math.cos(a), 0, math.sin(a)) * .12]
        for _ in range(5):
            a += q.uniform(-.8, .8)
            p.append(p[-1] + V(math.cos(a), 0, math.sin(a)) * q.uniform(.22, .42) * k)
        for j, (u, v) in enumerate(zip(p, p[1:])):
            n = unit(base.np.cross(v - u, Y))
            for w, rgb, y in ((.1 - .016 * j, BLUE, .05), (.045 - .007 * j, CORE, .06)):
                s.add([u + n * w / 2 + Y * y, v + n * w / 2.4 + Y * y, v - n * w / 2.4 + Y * y, u - n * w / 2 + Y * y], rgb, 255 * hot)


def burn_scene():
    s = Scene((3.2, 3.6, 5.4), (0, .2, 0), fov=52, ground=12)
    burn(s, 1, 10)
    q = random.Random(4)
    for _ in range(5):
        a = q.random() * 6.28
        p = V(math.cos(a), 0, math.sin(a)) * q.uniform(.6, 2.2) + V(0, .06, 0)
        bolt(s, p, p + V(q.uniform(-.7, .7), q.uniform(.1, .6), q.uniform(-.7, .7)), .035, q.random(), .12, 1)
    return s


# ---------------------------------------------------------------- Keraunos

def keraunos_ready():
    s = Scene((4.6, 2.7, 4.6), (0, 1.0, 0), fov=50, ground=12)
    for i in range(5):                                               # cinco anéis empilhados, abrindo para baixo
        seal(s, V(0, .06 + .27 * i, 0), X, Z, 2.1 - .32 * i, 20 + i * 17, 255 - 12 * i, 18 - 2 * i, inner=i == 0, seed=i * 3)
    for j in range(4):
        a = j * 1.57 + .5
        bolt(s, V(math.cos(a) * 1.5, .1, math.sin(a) * 1.5), V(math.cos(a) * .3, 1.4, math.sin(a) * .3), .05, j + 3, .2, 1)
    mage(s, arms=False)
    return s


def keraunos_run():
    s = Scene((3.6, 4.4, 10.4), (.2, 1.0, -1.0), fov=62, ground=18)
    a, b = V(-7.5, 1.05, 1.0), V(6.2, 1.15, -3.2)
    d = unit(b - a)
    u, v = basis(d)
    for i in range(5):                                               # os anéis ficam atrás, atravessados pelo raio
        seal(s, a + d * (.4 + .55 * i), u, v, 1.5 - .2 * i, i * 20, 235 - 25 * i, 14 - i, inner=False, seed=i)
    for w0, w1, rgb, al in ((.7, 4.2, DEEP, .3), (.5, 3.1, BLUE, .5), (.32, 2.2, ICE, .85), (.2, 1.5, CORE, 1)):
        side = unit(base.np.cross(d, (a + b) / 2 - s.eye))           # o rastro: um cone de luz que abre até o mago
        n = 14
        for i in range(n):
            p, q, x, y = a + (b - a) * i / n, a + (b - a) * (i + 1) / n, w0 + (w1 - w0) * i / n, w0 + (w1 - w0) * (i + 1) / n
            s.add([p + side * x / 2, q + side * y / 2, q - side * y / 2, p - side * x / 2], rgb, 255 * al * (.35 + .65 * (i + 1) / n))
    for j in range(4):
        bolt(s, a + d * j * 1.5, b, .11, 20 + j, .9, 4)
    spikes(s, b, 2.4, 16, .24, 8)
    mage(s, 7.3, -3.0)
    for x in (-3.2, .2, 3.2):
        z = 1.0 - 4.2 * (x + 7.5) / 13.7
        husk(s, x, z + 2.3)
        spikes(s, V(x, 1.1, z + 1.9), .9, 8, .08, int(x * 5) + 50)
    return s


# ---------------------------------------------------------------- Nadaras

def nadaras(fire):
    """Os círculos em pé em volta do mago; atirando, cada um solta um feixe grosso."""
    s = Scene((1.8, 4.6, 8.6), (0, 1.3, -.4), fov=62, ground=16)
    foes = [V(-6.4, 1.1, 1.0), V(6.2, 1.1, -.6), V(-2.2, 1.1, -6.4)]
    for i in range(5):
        a = i * 2 * math.pi / 5 + .35
        out = V(math.cos(a), 0, math.sin(a))
        c = out * 2.6 + V(0, 1.7 + .6 * math.sin(i * 1.7), 0)
        f = min(foes, key=lambda e: base.np.linalg.norm(e - c - out * 2))
        n = unit(f - c) if fire else unit(out + V(0, .12, 0))
        u, v = basis(n)
        hot = fire
        seal(s, c, u, v, .92, 10 * i + 12, 255, 13, seed=i * 2)
        if hot:                                                      # o centro acende e o feixe sai grosso, com pontas
            halo(s, c, .36, 1)
            for w, rgb, al in ((1.15, DEEP, .3), (.8, BLUE, .55), (.52, ICE, .9), (.32, CORE, 1)):
                s.ribbon(c, f, w, rgb, 255 * al)
            bolt(s, c, f, .08, i + 70, .5, 5)
            spikes(s, f, 1.0, 8, .08, i + 9)
        elif not fire:
            halo(s, c, .1 + .03 * i, .9)
    for f in foes:
        husk(s, f[0], f[2])
    mage(s)
    return s


# ---------------------------------------------------------------- esferas

def salim(k):
    s = Scene((5.0, 2.3, 3.4), (0, 1.35, 1.3), fov=52, ground=12)
    r = .22 + .78 * k
    c = V(0, 1.35 + .25 * k, 1.0 + r)
    orb(s, c, r, 3, arcs=int(5 + 9 * k))
    n = Z
    u, v = basis(n)
    seal(s, V(0, 1.35 + .25 * k, .95), u, v, .5 + .75 * k, 14, 235, 14, inner=False)
    q = random.Random(6)
    for j in range(int(2 + 5 * k)):                                  # raios puxados do chão e do ar para dentro
        a = q.random() * 6.28
        p = c + V(math.cos(a) * 1.9, q.uniform(-1.2, .9), math.sin(a) * 1.3) * (.5 + .6 * k)
        p[1] = max(.05, p[1])
        bolt(s, p, c + unit(p - c) * r, .045, j + 30, .16, 1)
    mage(s)
    return s


def salim_burst():
    s = Scene((6.6, 4.6, 9.4), (0, 1.6, 0), fov=60, ground=18)
    c = V(0, 1.4, 0)
    halo(s, c, 1.7, .95)
    for k, w in ((3.1, .12), (4.3, .07)):
        s.ring(V(0, .1, 0), Y, k, w * 2.6, BLUE, 210)
        s.ring(V(0, .1, 0), Y, k, w, CORE, 255)
    spikes(s, c, 4.6, 24, .22, 17, .35)
    for x, z in ((-4.4, 1.2), (3.6, 2.6), (2.6, -4.2)):
        husk(s, x, z)
        bolt(s, c, V(x, 1.1, z), .06, int(x * 9) + 60, .3, 2)
    return s


def pull_orb():
    s = Scene((1.0, 3.0, 5.4), (0, 1.0, 0), fov=54, ground=12)
    c = V(0, 1.2, 0)
    orb(s, c, .42, 8, arcs=9)
    q = random.Random(9)
    for j in range(3):                                               # anéis encolhendo para dentro: o colapso que puxa
        n = unit(V(q.gauss(0, 1), 1.2, q.gauss(0, 1)))
        s.ring(c, n, .9 + .55 * j, .09, BLUE, 220 - 55 * j)
        s.ring(c, n, .9 + .55 * j, .035, CORE, 250 - 55 * j)
    for x, z in ((-2.1, .3), (.5, -2.0), (2.1, .2)):
        husk(s, x, z)
        a = V(x, 1.1, z)
        bolt(s, a, c, .05, int(x * 7) + 90, .22, 1)
        for h in (.5, 1.6):
            p = V(x, h, z)
            s.ribbon(p, p + (c - p) * .45, .05, ICE, 190)
    return s


# ---------------------------------------------------------------- campo e marca

def field():
    s = Scene((7.4, 4.8, 10.2), (0, 1.8, 0), fov=60, ground=18)
    q, R, c = random.Random(5), 5.0, V(0, .9, 0)
    s.ring(V(0, .06, 0), Y, R, .2, BLUE, 200)
    s.ring(V(0, .06, 0), Y, R, .07, CORE, 245)
    runes(s, V(0, .06, 0), X, Z, R - .5, 30, .62, INK, 235, .1, seed=5)
    for k in range(34):                                              # arcos correndo pela casca
        a = unit(V(q.gauss(0, 1), abs(q.gauss(0, 1)), q.gauss(0, 1)))
        b = unit(a + V(q.gauss(0, 1), q.gauss(0, 1), q.gauss(0, 1)) * .5)
        p = [c + unit(a * (1 - j / 6) + b * j / 6 + V(q.gauss(0, 1), q.gauss(0, 1), q.gauss(0, 1)) * .035) * R for j in range(7)]
        if min(h[1] for h in p) > .05:
            strand(s, p, .075, .9)
    for x, z in ((-2.8, 1.6), (2.7, -1.6)):
        husk(s, x, z)
        bolt(s, V(0, 1.1, 0), V(x, 1.1, z), .05, int(x * 5) + 20, .25, 2)
        charged(s, x, z, 3)
    mage(s)
    return s


def charged(s, x, z, seed):
    """Eletrizado: arcos subindo em espiral pelo corpo e um raio pequeno sobre a cabeça."""
    q = random.Random(seed)
    for j in range(3):
        a0, y0 = j * 2.09 + q.random(), q.uniform(.1, .5)
        p = [V(x + math.cos(a0 + i * .75) * .5, y0 + i * .24, z + math.sin(a0 + i * .75) * .42) for i in range(6)]
        p = [w + V(q.uniform(-.07, .07), q.uniform(-.07, .07), q.uniform(-.07, .07)) for w in p]
        strand(s, p, .045, 1)
    c = V(x, 2.42, z)
    side = unit(base.np.cross(Y, s.eye - c))
    pts = [(.08, .3), (-.16, -.02), (0, -.02), (-.08, -.3), (.17, .06), (.01, .06)]
    n = unit(s.eye - c)
    s.add([c + side * a * 1.35 + Y * b * 1.35 for a, b in pts], BLUE, 235)
    s.add([c + side * a + Y * b + n * .03 for a, b in pts], SPARK, 255)


def charged_scene():
    s = Scene((2.6, 2.0, 4.0), (.2, 1.25, 0), fov=52, ground=12)
    charged(s, -.9, 0, 3)
    husk(s, -.9, 0)
    husk(s, 1.3, -.6)
    charged(s, 1.3, -.6, 8)
    return s


def discharge():
    """A Descarga nova: feixe com galhos, saltando do eletrizado para os outros."""
    s = Scene((4.6, 3.4, 7.8), (.6, 1.1, -1.4), fov=58, ground=16)
    a, b = V(-3.3, 1.25, 2.6), V(1.0, 1.15, -1.4)
    for w, rgb, al in ((.34, DEEP, .3), (.22, BLUE, .5)):
        s.ribbon(a, b, w, rgb, 255 * al)
    bolt(s, a, b, .13, 11, .3, 6)
    halo(s, a, .16, 1)
    spikes(s, b, .9, 9, .07, 4)
    for x, z in ((4.0, -3.8), (-1.6, -4.6)):
        bolt(s, b, V(x, 1.15, z), .075, int(x * 3) + 15, .35, 3)
        spikes(s, V(x, 1.15, z), .55, 6, .05, int(x) + 9)
        husk(s, x, z)
    husk(s, 1.0, -1.4)
    charged(s, 1.0, -1.4, 3)
    mage(s, -3.5, 2.0)
    return s


SHEET = [
    ("Astrauza Celeste (Alt 1)", [
        ("O aviso: círculo no céu, nuvens e marca no chão", lambda: astrauza(24)), ("O raio gigante", lambda: astrauza(32)), ("A marca queimada que fica no chão", burn_scene)]),
    ("Keraunos (Alt 2) e Descarga (1)", [
        ("Cinco anéis de runas sob os pés", keraunos_ready), ("Virando relâmpago e atravessando", keraunos_run), ("Descarga saltando do eletrizado", discharge)]),
    ("Nadaras (Shift 5), Campo Estático (4) e o Eletrizado", [
        ("Os cinco círculos atirando", lambda: nadaras(True)), ("O Campo: arcos correndo pela casca", field), ("Quem está eletrizado", charged_scene)]),
    ("Salim do Trovão (Alt 4) e Esfera Derrubadora (Shift 3)", [
        ("Salim carregado na mão", lambda: salim(1)), ("Salim explodindo", salim_burst), ("Esfera Derrubadora puxando", pull_orb)]),
]


def sheet(path_):
    big, small = ImageFont.truetype(FONT % "-Bold", 24), ImageFont.truetype(FONT % "", 17)
    im = Image.new("RGB", (W * 3 + 40, (H + 74) * len(SHEET) + 10), (18, 20, 30))
    d = ImageDraw.Draw(im)
    for r, (title, cells) in enumerate(SHEET):
        y = 10 + r * (H + 74)
        d.text((12, y), title, font=big, fill=ICE)
        for c, (cap, fn) in enumerate(cells):
            x = 10 + c * (W + 10)
            im.paste(fn().render(), (x, y + 34))
            d.text((x + 2, y + 34 + H + 5), cap, font=small, fill=(225, 230, 240))
    im.save(path_)


if __name__ == "__main__":
    sheet(sys.argv[1])
    if len(sys.argv) > 2:
        fr = [astrauza(t).render() for t in [*range(0, 30, 2), *range(30, 48)]]
        pal = Image.new("RGB", (W, H * 4))                           # uma paleta só, para as cores não oscilarem
        for i, k in enumerate((0, 12, 16, 32)):
            pal.paste(fr[k], (0, H * i))
        pal = pal.quantize(255, dither=Image.Dither.NONE)
        fr = [i.quantize(palette=pal, dither=Image.Dither.NONE) for i in fr]
        fr[0].save(sys.argv[2], save_all=True, append_images=fr[1:], duration=[100] * 15 + [50] * 17 + [900], loop=0)
