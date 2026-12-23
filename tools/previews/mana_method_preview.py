"""Prévia do Mana Method (círculo de runas) e do Sacrifício do Cubo ampliado, antes de entrar no jogo.

Uso (na raiz): python3 tools/previews/mana_method_preview.py SAIDA.png [CIRCULO.gif]
A mesma cena e as mesmas peças da prévia da 2.6.2; as runas são desenhos próprios, feitos de traços.
"""
import math
import os
import random
import sys
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import spatial_visual_262_preview as base
from spatial_visual_262_preview import CYAN, WHITE, GLASS, PURPLE, VOID, FONT, Scene, V, clamp, ease, zombie

NATURE, GOLD, AMBER = (150, 240, 150), (255, 240, 120), (240, 130, 20)
SPACE = (225, 250, 255)
base.GLOW += [GOLD, AMBER, SPACE]
W, H = base.W, base.H


def arc(cx, cy, r, a, b, n=7):
    return [(cx + r * math.cos(math.radians(a + (b - a) * i / n)), cy + r * math.sin(math.radians(a + (b - a) * i / n))) for i in range(n + 1)]


# Runas próprias, de traço grosso e curvo, numa caixa de -1 a 1 (cada rune: linhas; uma linha de um ponto só é um pingo).
RUNES = [
    [[(-.9, .9), (-.6, .5), (-.6, -.2)] + arc(0, -.2, .6, 180, 360) + [(.6, .5), (.9, .9)], [(0, .75), (0, .05)]],
    [[(-.8, .5), (0, .9), (.8, .5)], [(0, .9), (-.5, 0), (.5, -.2), (-.2, -.9)], [(.75, -.8)]],
    [arc(0, .2, .65, -50, 230) + [(-.8, -.8)], [(.45, -.35), (.8, -.8)]],
    [[(-.5, -.9), (-.5, .9), (.7, .4)], [(-.9, .1), (.3, .1), (.3, -.5), (.8, -.9)]],
    [arc(-.1, .45, .45, -20, 250), [(-.8, -.25), (.8, -.25)], arc(.1, -.25, .6, 180, 350), [(.75, .6)]],
    [[(-.8, .9), (.8, .9)], [(-.4, .9), (-.4, -.9), (.1, -.5)], [(.4, .9), (.4, .1), (.85, -.4)]],
    [[(-.8, -.9), (-.1, .2), (.8, -.9)], [(-.1, .2), (-.1, .9), (.5, .6)], [(0, -.75)]],
    [[(-.7, .8), (-.1, .1), (-.7, -.8)], [(.1, .8), (.7, .1), (.1, -.8)]],
    [arc(-.35, 0, .45, 60, 300), [(0, .5), (.8, -.8)], [(0, -.5), (.8, .8)]],
    [[(-.7, .3), (.7, .3)], [(-.3, .9), (-.3, -.9)], [(.35, .9), (.35, -.4), (.8, -.9)]],
    [arc(0, 0, .8, 40, 320), [(0, 0)], [(.75, .1), (.75, -.35)]],
    [[(-.8, -.4), (-.4, .4), (0, -.4), (.4, .4), (.8, -.4)], [(-.5, .9), (.5, .9)], [(0, -.95)]],
]


def rune(s, k, c, tan, up, size, inner, outer, a):
    """Uma rune de pé no plano (tan, up): o contorno aceso por baixo e o traço claro por cima."""
    n = base.unit(base.np.cross(tan, up))
    n = n if float(n @ (s.eye - c)) > 0 else -n
    for w, rgb, al, lift in ((.52, outer, a * .9, 0), (.24, inner, a, .03)):
        for line in RUNES[k % len(RUNES)]:
            p = [c + n * lift + (tan * x + up * y) * size * .5 for x, y in line]
            if len(p) == 1:
                q, h = p[0], size * .5 * w * .8
                s.add([q + tan * h, q + up * h, q - tan * h, q - up * h], rgb, al)
            for q, r in zip(p, p[1:]):
                d = base.unit(r - q)
                m, e = base.np.cross(d, n) * size * .25 * w, d * size * .1 * w
                s.add([q + m - e, r + m + e, r - m + e, q - m - e], rgb, al)


def runes(s, c, u, v, r, count, size, colors, a, spin=0.0, part=1.0, band=False, seed=0):
    """Um círculo de runas soltas (sem linhas): no plano (u, v), ou em faixa de pé em volta do mago (band)."""
    for j in range(int(count * part)):
        fresh = clamp(1 - (part * count - j) / 3) if part < 1 else 0
        t = spin + 2 * math.pi * j / count
        out, tan = u * math.cos(t) + v * math.sin(t), -u * math.sin(t) + v * math.cos(t)
        up = V(0, 1, 0) if band else out
        rune(s, j * 5 + seed, c + out * (r + .5 * fresh) + V(0, .25 * fresh, 0), -tan if band else tan, up, size * (1 + .5 * fresh), *colors, a * (1 - .5 * fresh))


def mark(s, ang, r, size, a, rise, colors):
    """As marcas grandes do lado de fora: runas em pé, flutuando sobre o chão."""
    out, tan = V(math.cos(ang), 0, math.sin(ang)), V(-math.sin(ang), 0, math.cos(ang))
    rune(s, int(ang * 9) + 3, out * r + V(0, .9 + rise, 0), -tan, V(0, 1, 0), size, *colors, a)


def nature(s, t, much, seed=5):
    """A mana natural: fios verdes e dourados saindo do chão e das plantas em volta e indo para o anel."""
    r = random.Random(seed)
    for i in range(int(46 * much)):
        a, d0, ph, v = r.random() * 2 * math.pi, 5 + 4 * r.random(), r.random(), r.random()
        k = (t * .035 + ph) % 1.0
        pts = []
        for j in range(5):
            q = clamp(k - j * .025)
            d = d0 * (1 - q) + 1.2 * q
            b = a + q * 1.3
            pts.append(V(math.cos(b) * d, .1 + 1.1 * math.sin(q * math.pi) * (.4 + v), math.sin(b) * d))
        al = 235 * math.sin(k * math.pi)
        for j in range(4):
            s.ribbon(pts[j], pts[j + 1], .075 - .014 * j, NATURE if i % 3 else GOLD, al * (1 - j / 5))


def plants(s, seed=9):
    r = random.Random(seed)
    for _ in range(46):
        a, d = r.random() * 2 * math.pi, 4.6 + 4.5 * r.random()
        c = V(math.cos(a) * d, 0, math.sin(a) * d)
        rgb = r.choice([(96, 160, 70), (120, 186, 80), (80, 140, 66)])
        for k in range(3):
            b = k * 2.1 + a
            s.add([c + V(math.cos(b) * .08, 0, math.sin(b) * .08), c - V(math.cos(b) * .08, 0, math.sin(b) * .08), c + V(math.cos(b) * .22, .55 + .2 * r.random(), math.sin(b) * .22)], rgb, 255)


def mage(s, cast=0.0):
    zombie(s, 0, 0, skin=(224, 176, 140), shirt=(70, 60, 120), legs=(44, 40, 76), arms=True)


X, Y, Z = V(1, 0, 0), V(0, 1, 0), V(0, 0, 1)
WRITING, READY = (GOLD, AMBER), (SPACE, PURPLE)


def circle(s, stage, t, grow=1.0, colors=WRITING):
    """Estágio 1: o círculo na frente das mãos; 2: a faixa em volta do corpo; 3: a matriz no chão, com as marcas grandes."""
    part = lambda i: 1.0 if i < stage else grow if i == stage else 0.0
    runes(s, V(0, 1.2, .95), X, Y, .62, 14, .27, colors, 255, t * .03, part(0))
    runes(s, V(0, 1.0, 0), X, Z, 1.75, 20, .46, colors, 255, -t * .02, part(1), band=True, seed=2)
    runes(s, V(0, .06, 0), X, Z, 3.0, 26, .62, colors, 255, t * .012, part(2), seed=4)
    runes(s, V(0, .06, 0), X, Z, 3.9, 34, .5, colors, 235, -t * .012, part(2), seed=7)
    if stage >= 3:
        for j in range(10):
            mark(s, j * 2 * math.pi / 10 - t * .012, 5.0, .95, 245, .12 * math.sin(t * .12 + j), colors)


def write_scene(t, much=1.0, cam=((1.6, 3.9, 8.2), (0, .8, 0))):
    s = Scene(*cam, fov=58, ground=12)
    if much > .5:
        plants(s)
    secs = t / 20
    stage = 3 if secs >= 3.5 else 2 if secs >= 2 else 1 if secs >= 1 else 0
    lo, hi = ((0, 1), (1, 2), (2, 3.5), (3.5, 9))[stage]
    nature(s, t, much)
    circle(s, stage, t, clamp((secs - lo) / (hi - lo)) if stage < 3 else 0)
    mage(s)
    return s


def close_scene():
    """De perto, para comparar com a referência: o círculo nas mãos e a faixa em volta."""
    s = Scene((.7, 1.9, 3.9), (0, 1.15, 0), fov=48, ground=12)
    nature(s, 50, .5)
    circle(s, 2, 50, 0)
    mage(s)
    return s


def ready_scene(t=20):
    s = Scene((1.1, 2.3, 4.9), (0, 1.0, 0), fov=52, ground=12)
    runes(s, V(0, 1.2, .95), X, Y, .62, 14, .27, READY, 255, t * .06)
    runes(s, V(0, .06, 0), X, Z, 1.35, 18, .4, READY, 255, -t * .04, seed=2)
    mage(s)
    return s


def broken_scene():
    s = Scene((1.6, 3.9, 8.2), (0, .8, 0), fov=58, ground=12)
    r = random.Random(3)
    for j in range(46):
        a, d = r.random() * 2 * math.pi, 1.0 + 2.4 * r.random()
        tilt = r.random() * 6.28
        tan, up = V(math.cos(tilt), math.sin(tilt), 0), V(-math.sin(tilt), math.cos(tilt), 0)
        rune(s, j, V(math.cos(a) * d, .2 + 1.9 * r.random(), math.sin(a) * d), tan, up, .2 + .25 * r.random(), GOLD, AMBER, 90 + 130 * r.random())
    mage(s)
    zombie(s, 1.0, -.7)
    return s


def outline(s, lo, hi, rgb, a, w):
    v = [V(*[(hi if i >> k & 1 else lo)[k] for k in range(3)]) for i in range(8)]
    for f in base.FACES:
        s.add([v[i] for i in f], GLASS, 24)
    for p, q in base.EDGES:
        s.ribbon(v[p], v[q], w, rgb, a)


def cubes(s, lo, n, fade=66, seed=4):
    """A caixa fatiada em cubinhos de um bloco (só a casca)."""
    r = random.Random(seed)
    for x in range(n[0]):
        for y in range(n[1]):
            for z in range(n[2]):
                if 0 < x < n[0] - 1 and 0 < y < n[1] - 1 and 0 < z < n[2] - 1:
                    continue
                c = r.choice([GLASS, CYAN, PURPLE])
                s.cube(V(lo[0] + x + .5, lo[1] + y + .5, lo[2] + z + .5), .42, 0, 0, c, fade, c, 120)


def size_scene(big):
    s = Scene((9.5, 7.5, 13.5), (0, 3.2, 0), fov=52, ground=12)
    if big:
        cubes(s, (-4, 0, -4), (8, 8, 8))
        outline(s, (-4, 0, -4), (4, 8, 4), WHITE, 250, .1)
    else:
        cubes(s, (-2.5, 0, -2.5), (5, 5, 5))
        outline(s, (-2.5, 0, -2.5), (2.5, 5, 2.5), WHITE, 250, .1)
    zombie(s, 0, 0)
    zombie(s, 6.5, 6, skin=(224, 176, 140), shirt=(70, 60, 120), legs=(44, 40, 76), arms=False)
    return s


def prism_scene(big):
    s = Scene((17, 13, 6), (0, 0, -9), fov=62, ground=34)
    n = (4, 4, 32) if big else (3, 3, 15)
    lo = (-n[0] / 2, 0, -n[2] + 7)
    cubes(s, lo, n, 80)
    outline(s, lo, (n[0] / 2, n[1], 7), WHITE, 250, .12)
    zombie(s, 0, 8.6, skin=(224, 176, 140), shirt=(70, 60, 120), legs=(44, 40, 76), arms=False)
    return s


SHEET = [
    ("Escrevendo (segurar V): a mana natural sai da terra e das plantas e vira runas", [
        ("Estágio 1: círculo na frente das mãos", lambda: write_scene(22)), ("Estágio 2: faixa em volta do corpo", lambda: write_scene(42)),
        ("Estágio 3: a matriz gigante no chão", lambda: write_scene(80))]),
    ("De perto e depois", [
        ("De perto, no estágio 2", close_scene), ("Pronto: as runas tomam a cor do Espaço (6 s)", ready_scene),
        ("Levou dano escrevendo: quebra", broken_scene)]),
    ("Sacrifício do Cubo", [
        ("Cubo grande hoje: 5x5x5 = 125", lambda: size_scene(False)), ("Com o estágio 3: 8x8x8 = 512", lambda: size_scene(True)),
        ("Poliedro no estágio 3: 4x4x32 = 512", lambda: prism_scene(True))]),
]


def sheet(path):
    big, small = ImageFont.truetype(FONT % "-Bold", 24), ImageFont.truetype(FONT % "", 17)
    im = Image.new("RGB", (W * 3 + 40, (H + 74) * 3 + 10), (18, 20, 30))
    d = ImageDraw.Draw(im)
    for r, (title, cells) in enumerate(SHEET):
        y = 10 + r * (H + 74)
        d.text((12, y), title, font=big, fill=CYAN)
        for c, (cap, fn) in enumerate(cells):
            x = 10 + c * (W + 10)
            im.paste(fn().render(), (x, y + 34))
            d.text((x + 2, y + 34 + H + 5), cap, font=small, fill=(225, 230, 240))
    im.save(path)


if __name__ == "__main__":
    sheet(sys.argv[1])
    if len(sys.argv) > 2:
        fr = [write_scene(t).render().quantize(128) for t in range(0, 96, 2)]
        fr[0].save(sys.argv[2], save_all=True, append_images=fr[1:], duration=100, loop=0)
