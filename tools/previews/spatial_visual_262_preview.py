"""Prévia do visual novo da Magia Espacial (2.6.2), antes de entrar no jogo.

Uso (na raiz): python3 tools/previews/spatial_visual_262_preview.py SAIDA.png [TERCO.gif CUBO.gif]
Em perspectiva, com a mesma geometria do cliente (quads, fitas de frente para a câmera, cubos) e as cores do ClientSpatialFx.
Quatro linhas: a rachadura, o cubo engolindo, o Terço do Céu atacando e a barreira trincando / a cela esmagada.
"""
import math
import random
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

CYAN, WHITE, GLASS, PURPLE, VOID = (127, 232, 255), (240, 252, 255), (190, 236, 255), (150, 80, 230), (24, 10, 40)
GLOW = [CYAN, WHITE, PURPLE]   # as cores que brilham em volta
W, H, SS = 480, 330, 2
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf"


def V(*a):
    return np.array(a, float)


def unit(v):
    n = np.linalg.norm(v)
    return v / n if n > 1e-9 else v


def clamp(x):
    return max(0.0, min(1.0, x))


def ease(x):
    x = clamp(x)
    return x * x * (3 - 2 * x)


class Scene:
    def __init__(self, eye, at, fov=55, ground=9):
        self.eye, self.q = V(*eye), []
        f = unit(V(*at) - self.eye)
        r = unit(np.cross(f, V(0, 1, 0)))
        self.m, self.f = np.array([r, np.cross(r, f), f]), H * SS / 2 / math.tan(math.radians(fov / 2))
        self.solid = []
        for x in range(-ground, ground):
            for z in range(-ground, ground):
                c = (74, 104, 62) if (x + z) % 2 else (68, 97, 57)
                self.solid.append(([V(x, 0, z), V(x + 1, 0, z), V(x + 1, 0, z + 1), V(x, 0, z + 1)], c + (255,)))

    def add(self, pts, rgb, a, solid=False):
        if a >= 3:
            self.q.append((pts, tuple(rgb) + (int(max(0, min(255, a))),)))

    def ribbon(self, a, b, w, rgb, al):
        s = np.cross(b - a, (a + b) / 2 - self.eye)
        if np.linalg.norm(s) < 1e-9:
            return
        s = unit(s) * w / 2
        self.add([a + s, b + s, b - s, a - s], rgb, al)

    def cube(self, c, half, yaw, pitch, face, fa, edge, ea, solid=False):
        v = []
        for i in range(8):
            x, y, z = [half if i >> k & 1 else -half for k in range(3)]
            y, z = y * math.cos(pitch) - z * math.sin(pitch), y * math.sin(pitch) + z * math.cos(pitch)
            v.append(c + V(x * math.cos(yaw) + z * math.sin(yaw), y, -x * math.sin(yaw) + z * math.cos(yaw)))
        for f in FACES:
            self.add([v[i] for i in f], face, fa)
        for a, b in EDGES:
            self.ribbon(v[a], v[b], half * 0.22, edge, ea)

    def box(self, lo, hi, rgb):
        """Caixa sólida (corpo de criatura) com sombra por face."""
        v = [V(*[(hi if i >> k & 1 else lo)[k] for k in range(3)]) for i in range(8)]
        for f, s in zip(FACES, (0.7, 0.85, 0.5, 1.12, 0.62, 0.78)):
            self.add([v[i] for i in f], tuple(int(min(255, c * s)) for c in rgb), 255)

    def ring(self, c, n, r, w, rgb, al, seg=40):
        u, v = basis(n)
        p = [c + u * math.cos(t) * r + v * math.sin(t) * r for t in np.linspace(0, 2 * math.pi, seg + 1)]
        for a, b in zip(p, p[1:]):
            self.ribbon(a, b, w, rgb, al)

    def disc(self, c, r, rgb, al, lift=0.0, seg=28):
        n = unit(self.eye - c)
        u, v = basis(n)
        c = c + n * lift
        self.add([c + u * math.cos(t) * r + v * math.sin(t) * r for t in np.linspace(0, 2 * math.pi, seg)], rgb, al)

    def render(self):
        w, h = W * SS, H * SS
        base = Image.new("RGB", (w, h))
        d = ImageDraw.Draw(base)
        for y in range(h):
            k = y / h
            d.line([(0, y), (w, y)], fill=(int(38 + 40 * k), int(46 + 48 * k), int(72 + 50 * k)))
        light = Image.new("RGB", (w, h))
        d, g = ImageDraw.Draw(base, "RGBA"), ImageDraw.Draw(light, "RGBA")
        order = sorted(self.solid, key=lambda q: -self.depth(q[0])) + sorted(self.q, key=lambda q: -self.depth(q[0]))
        for pts, col in order:
            c = [self.m @ (p - self.eye) for p in pts]
            if any(p[2] < 0.15 for p in c):
                continue
            s = [(w / 2 + p[0] / p[2] * self.f, h / 2 - p[1] / p[2] * self.f) for p in c]
            d.polygon(s, fill=col)
            if col[:3] in GLOW:
                g.polygon(s, fill=col)
            elif col[3] > 200:
                g.polygon(s, fill=(0, 0, 0, 255))
        glow = light.filter(ImageFilter.GaussianBlur(9))
        out = np.clip(np.asarray(base, float) + np.asarray(glow, float) * 0.45, 0, 255).astype("uint8")
        return Image.fromarray(out).resize((W, H), Image.LANCZOS)

    def depth(self, pts):
        return np.linalg.norm(sum(pts) / len(pts) - self.eye)


EDGES = [(0, 1), (2, 3), (4, 5), (6, 7), (0, 2), (1, 3), (4, 6), (5, 7), (0, 4), (1, 5), (2, 6), (3, 7)]
FACES = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]


def basis(n):
    n = unit(n)
    u = unit(np.cross(n, V(0, 1, 0) if abs(n[1]) < 0.9 else V(1, 0, 0)))
    return u, np.cross(n, u)


def zombie(s, x, z, skin=(88, 140, 78), shirt=(52, 120, 128), legs=(62, 56, 120), arms=True):
    s.box((x - .25, 0, z - .13), (x + .25, .75, z + .13), legs)
    s.box((x - .25, .75, z - .13), (x + .25, 1.45, z + .13), shirt)
    s.box((x - .25, 1.45, z - .25), (x + .25, 1.95, z + .25), skin)
    for k in (-1, 1):
        a, b = sorted((x + k * .25, x + k * .45))
        if arms:
            s.box((a, 1.2, z - .1), (b, 1.42, z + .7), skin)
        else:
            s.box((a, .75, z - .1), (b, 1.42, z + .1), shirt)


def crack_line(c, side, seed):
    """O zigue-zague da rachadura atravessando o corpo na diagonal."""
    r = random.Random(seed)
    up = V(0, 1, 0)
    return [c + side * (-.5 + i / 6) + up * (-.55 + 1.1 * i / 6 + (r.uniform(-.14, .14) if 0 < i < 6 else 0)) for i in range(7)]


def crack(s, c, open_, alpha, shift=1.0, seed=4):
    """Fenda com o vazio dentro, galhos, e duas placas de vidro escorregadas em sentidos opostos."""
    n = unit((s.eye - c) * V(1, 0, 1))
    side = unit(np.cross(V(0, 1, 0), n))
    c = c + n * 0.42
    pts = crack_line(c, side, seed)
    along = unit(pts[-1] - pts[0])
    nor = unit(np.cross(n, along))
    for k in (-1, 1):                                            # as placas deslocadas: o corpo parece cortado em dois
        off = along * k * 0.10 * shift + n * 0.02
        poly = [p + off + nor * k * 0.05 for p in pts]
        rim = [poly[-1] + nor * k * .20 - along * .10, poly[3] + nor * k * .36, poly[0] + nor * k * .20 + along * .10]
        s.add(poly + rim, GLASS, 62 * alpha)
        for a, b in zip(poly + rim, (poly + rim)[1:] + poly[:1]):
            s.ribbon(a, b, .02, WHITE, 150 * alpha)
    wide = [open_ * .11 * math.sin(i / 6 * math.pi) for i in range(7)]
    for m, lift, rgb, al in ((1.5, .04, CYAN, 110), (1.12, .05, WHITE, 240), (.9, .06, PURPLE, 255), (.62, .07, VOID, 255)):
        for i in range(6):                                       # uma lente serrilhada contínua, do claro para o vazio
            a, b, x, y = pts[i] + n * lift, pts[i + 1] + n * lift, nor * wide[i] * m, nor * wide[i + 1] * m
            s.add([a + x, b + y, b - y, a - x], rgb, al * alpha)
    r = random.Random(seed + 9)
    for i in range(1, 6):
        d = unit(nor * r.choice((-1, 1)) + along * r.uniform(-.6, .6))
        m = pts[i] + d * r.uniform(.12, .2)
        e = m + unit(d + along * r.uniform(-.8, .8)) * r.uniform(.08, .18)
        s.ribbon(pts[i] + n * .05, m + n * .05, .024 * open_ + .008, WHITE, 230 * alpha)
        s.ribbon(m + n * .05, e + n * .05, .014, CYAN, 210 * alpha)


def shards(s, c, age, n, spread, seed=2, half=.07):
    r = random.Random(seed)
    k = 1 - clamp(age / 16)
    for i in range(n):
        d = unit(V(r.gauss(0, 1), r.gauss(.3, .8), r.gauss(0, 1)))
        p = c + d * (spread * .4 + age * .1 * r.uniform(.5, 1.3)) + V(0, -.004 * age * age, 0)
        s.cube(p, half * r.uniform(.5, 1.3), age * .3 + i, age * .2 + i, GLASS, 150 * k, WHITE, 230 * k)


# ------------------------------------------------------------------ 1. a rachadura
def crack_cam():
    return Scene((1.3, 1.65, 3.2), (0, 1.02, 0), 43)


def r_today():
    s = crack_cam()
    zombie(s, 0, 0)
    c = V(0, 1, 0)
    n = unit(s.eye - c)
    side = unit(np.cross(V(0, 1, 0), n))
    r = random.Random(3)
    prev = c + n * .5 - side * .45
    for i in range(1, 5):
        nx = c + n * .5 + side * (-.45 + .9 * i / 4) + V(0, r.uniform(-.12, .12), 0)
        s.ribbon(prev, nx, .05, CYAN, 110)
        s.ribbon(prev, nx, .018, WHITE, 240)
        prev = nx
    u, v = basis(n)
    sq = [c + n * .5 + (u * a + v * b) * .13 for a, b in ((1, 1), (-1, 1), (-1, -1), (1, -1))]
    for a, b in zip(sq, sq[1:] + sq[:1]):
        s.ribbon(a, b, .02, CYAN, 200)
    return s


def r_new(open_, alpha=1.0, shift=1.0, orbs=False, burst=None):
    s = crack_cam()
    zombie(s, 0, 0)
    c = V(0, 1.05, 0)
    if burst is None:
        crack(s, c, open_, alpha, shift)
    if orbs:
        n = unit((s.eye - c) * V(1, 0, 1))
        for i in range(8):
            a = i * .8
            p = c + n * .6 + V(math.cos(a) * (.35 + .14 * i), .5 * math.sin(a * 1.3) + .1, .1 * i)
            s.disc(p, .13, WHITE, 230, .0)
            s.disc(p, .11, PURPLE, 255, .01)
            s.disc(p, .06, VOID, 255, .02)
    if burst is not None:
        shards(s, c + unit(s.eye - c) * .4, burst, 26, .5)
        s.ring(c + unit(s.eye - c) * .5, s.eye - c, .3 + burst * .07, .05, WHITE, 230)
        s.ring(c + unit(s.eye - c) * .5, s.eye - c, .2 + burst * .05, .04, PURPLE, 230)
    return s


# ------------------------------------------------------------------ 2. o cubo que engole
def cube_scene(t):
    """t em ticks desde o estalo: 0-4 clarão, 4-9 as linhas do corte, 9-18 os cubinhos sugados, 18-24 fecha num ponto."""
    s = Scene((5.6, 4.2, 6.6), (0, 1.9, 0), 52)
    c, h = V(0, 2.5, 0), 2.5
    pull = clamp((t - 7) / 11)
    zombie(s, -4.0, 1.5)
    fade = 1 - clamp((t - 9) / 9)
    v = [c + V(*[(h if i >> k & 1 else -h) for k in range(3)]) for i in range(8)]
    if t < 18:
        for f in FACES:
            s.add([v[i] for i in f], GLASS, 34 * fade + 8)
        for a, b in EDGES:
            s.ribbon(v[a], v[b], .07, WHITE, 70 + 180 * fade)
            s.ribbon(v[a], v[b], .22, CYAN, 60 * fade)
        cuts = clamp((t - 2) / 4) * (1 - clamp((t - 9) / 4))      # as linhas que fatiam o volume em cubinhos
        for k in range(1, 5):
            o = -h + k
            for ax in (0, 1, 2):
                for sd in (1,):
                    for ay in range(3):
                        if ay == ax:
                            continue
                        az = 3 - ax - ay
                        a, b = [0, 0, 0], [0, 0, 0]
                        a[ax] = b[ax] = o
                        a[az] = b[az] = h * sd
                        a[ay], b[ay] = -h, -h + 2 * h * clamp((t - 2) / 3)
                        s.ribbon(c + V(*a), c + V(*b), .025, CYAN, 230 * cuts)
    r = random.Random(5)
    if t > 5:                                                     # os cubinhos: somem de fora para dentro, em espiral
        for x in range(-2, 3):
            for y in range(-2, 3):
                for z in range(-2, 3):
                    jit = r.random()
                    if max(abs(x), abs(y), abs(z)) < 2 or jit < .35:
                        continue
                    k = clamp((t - 7 - jit * 4) / 8)
                    if k >= 1:
                        continue
                    k2 = k * k
                    p = V(x, y, z) * (1 - k2)
                    ang = k2 * 2.6
                    p = V(p[0] * math.cos(ang) - p[2] * math.sin(ang), p[1], p[0] * math.sin(ang) + p[2] * math.cos(ang))
                    col = [GLASS, CYAN, PURPLE][int(jit * 30) % 3]
                    s.cube(c + p, .40 * (1 - .75 * k2), ang * 1.5 + k * jit * 2, k * 2 * jit, col, 70, WHITE if k > .55 else col, 120)
    core = ease((t - 4) / 6) * (1 - ease((t - 18) / 4))
    if core > 0:                                                  # o buraco no meio, com o anel que puxa
        s.disc(c, 1.28 * core, WHITE, 230, .0)
        s.disc(c, 1.2 * core, PURPLE, 255, .02)
        s.disc(c, 1.0 * core, VOID, 255, .04)
        for i in range(3):
            q = (t * .09 + i / 3) % 1
            s.ring(c, V(.25, 1, .15 * i), 2.6 * (1 - q) + .9, .045, CYAN, 210 * q * core)
    if t >= 20:                                                   # o ponto final: um risco de luz e cacos
        k = 1 - clamp((t - 20) / 8)
        for d in (V(1, 0, 0), V(0, 1, 0), V(0, 0, 1)):
            s.ribbon(c - d * 2.6 * k, c + d * 2.6 * k, .10 * k, WHITE, 255 * k)
        shards(s, c, t - 20, 18, .6, half=.1)
    if t < 4:
        for a, b in EDGES:
            s.ribbon(v[a], v[b], .35 * (1 - t / 4), WHITE, 255 * (1 - t / 4))
    return s


# ------------------------------------------------------------------ 3. o Terço do Céu ataca
def third_scene(t):
    """t: 0-10 vira e marca, 10-20 ergue a placa, 20-24 ela desce, 24-34 o corte e a placa volta."""
    s = Scene((11.5, 5.5, 13.5), (0.9, 6.0, 0), 58, 13)
    core, foe = V(0, 7, 0), V(6.2, 0, 0.8)
    zombie(s, foe[0], foe[2])
    turn = ease(t / 9)
    up = V(0, 1, 0)
    s.ring(V(0, .06, 0), up, 11, .08, CYAN, 140, 70)
    s.ribbon(V(0, 0, 0), V(0, 14, 0), .5, CYAN, 60)
    s.ribbon(V(0, 0, 0), V(0, 14, 0), .12, WHITE, 210)
    to = unit(foe + V(0, 1, 0) - core)
    lift = ease((t - 9) / 9)
    fall = clamp((t - 20) / 3) ** 2
    back = ease((t - 28) / 8)
    raised = core + unit(V(to[0], 0, to[2])) * 5.6 + V(0, 2.2, 0)
    for ri, (rad, tilt, ax) in enumerate(((3.5, .55, 0), (5.0, -.6, 2), (6.5, -.2, 0))):
        n0 = V(0, math.cos(tilt), math.sin(tilt)) if ax == 0 else V(math.sin(tilt), math.cos(tilt), 0)
        n = unit(n0 * (1 - .55 * turn) + to * (.55 * turn if ri == 0 else .18 * turn))   # o anel de dentro mira o inimigo
        s.ring(core, n, rad, .07, WHITE, 200, 56)
        u, v = basis(n)
        cnt = 10 + ri * 2
        for i in range(cnt):
            a = t * .02 * (1 if ri % 2 == 0 else -1) + ri + 2 * math.pi * i / cnt
            rd = u * math.cos(a) + v * math.sin(a)
            tg, nn, at, sz = np.cross(n, rd), n, core + rd * rad, .45
            hero = ri == 1 and i == 7
            if hero:
                k = lift * (1 - back)
                at = at * (1 - k) + raised * k
                aim = unit(foe + V(0, .9, 0) - raised)
                at = at + (foe + V(0, 1.0, 0) - raised) * fall * (1 - back)
                sz = .45 + .75 * k
                nn, tg = unit(nn * (1 - k) + aim * k), unit(tg * (1 - k) + unit(np.cross(aim, up)) * k)
                tip = nn * sz * (1 + 1.1 * k)                     # a placa se alonga numa lâmina
                p = [at + tip, at + tg * sz * (1 - .45 * k), at - nn * sz, at - tg * sz * (1 - .45 * k)] if k > .3 else \
                    [at - tg * sz - nn * sz, at + tg * sz - nn * sz, at + tg * sz + nn * sz, at - tg * sz + nn * sz]
                s.add(p, GLASS if k < .3 else PURPLE, 90 + 90 * k)
                for x, y in zip(p, p[1:] + p[:1]):
                    s.ribbon(x, y, .05 + .07 * k, WHITE, 245)
                    s.ribbon(x, y, .2 * k, CYAN, 90)
                if 20 <= t < 27:
                    s.ribbon(raised, at, .5, CYAN, 90)
                    s.ribbon(raised, at, .16, WHITE, 220)
                continue
            p = [at - tg * sz - nn * sz, at + tg * sz - nn * sz, at + tg * sz + nn * sz, at - tg * sz + nn * sz]
            s.add(p, GLASS, 55)
            for x, y in zip(p, p[1:] + p[:1]):
                s.ribbon(x, y, .05, CYAN, 220)
    for i in range(16):
        a = 2 * math.pi * i / 16
        s.cube(core + V(1.6 * math.cos(a), 4.6 + .5 * math.sin(a * 3), 1.6 * math.sin(a)), .35, t * .04 + i, i * .6, GLASS, 110, WHITE, 230)
    s.disc(core, 1.56, WHITE, 255)
    s.disc(core, 1.3, PURPLE, 255, .05)
    n = unit(s.eye - core)                                        # o olho: a pupila de vazio anda para o lado do inimigo
    look = to - n * float(np.dot(to, n))
    pc = core + unit(look) * .42 * turn
    s.disc(pc + n * .1, .74, VOID, 255, .0)
    s.ring(pc + n * .13, n, .74, .06, CYAN, 230 * turn, 30)
    s.disc(pc + n * .16 + unit(look) * .1, .16, WHITE, 255 * turn)
    if t < 24:                                                    # o aviso no chão, como hoje
        s.ring(V(foe[0], .05, foe[2]), up, 1.5, .1, PURPLE, 240 * clamp(t / 4))
        s.ring(V(foe[0], .05, foe[2]), up, 1.5 * clamp(t / 23), .06, WHITE, 230 * clamp(t / 4))
    if t >= 23:
        a = t - 23
        k = 1 - clamp(a / 12)
        u = unit(np.cross(to, up))
        g = V(foe[0], .07, foe[2])
        for q in range(8):
            d = u * math.cos(q * math.pi / 4) + unit(np.cross(up, u)) * math.sin(q * math.pi / 4)
            e = g + d * (1.1 + .5 * (q % 2)) * clamp(a / 2 + .5)
            s.ribbon(g, e, .16 * k, PURPLE, 255 * k)
            s.ribbon(g, e, .07 * k, WHITE, 255 * k)
        shards(s, foe + V(0, 1, 0), a, 16, .7, half=.12)
        s.ring(g, up, 1.5 + a * .06, .1, WHITE, 230 * k)
    return s


# ------------------------------------------------------------------ 4. barreira e cela
def hexes(r):
    out = []
    for la in range(-1, 5):
        th = la * math.pi / 9 + .1
        n = max(4, int(13 * math.cos(th)))
        for i in range(n):
            a = 2 * math.pi * (i + (la % 2) * .5) / n
            d = V(math.cos(th) * math.cos(a), math.sin(th), math.cos(th) * math.sin(a))
            out.append((d * r, d, 2.5 * math.pi * math.cos(th) * r / n / 2.6))
    return out


def barrier_scene(t, back=0.0):
    s = Scene((3.4, 3.0, 8.0), (0.5, 1.3, 0.3), 50)
    zombie(s, 0, 0, (210, 170, 140), (70, 60, 150), (50, 44, 100), False)
    hit = unit(V(.80, .30, .52))
    push = ease(t / 8) if t is not None else 0
    fz = V(3.1, 0, 1.0) + V(1, 0, .15) * push * 1.0
    zombie(s, fz[0], fz[2])
    for p, d, half in hexes(3.0):
        near = float(np.dot(d, hit))
        hurt = 0 if t is None else clamp((near - .62) / .33) * (1 - back)
        u, v = basis(d)
        q = p + V(0, .2, 0)
        if hurt > .62:                                            # a placa atingida se parte: falta um pedaço
            q = q + d * -.25 * hurt
            s.add([q + u * half * .5, q + v * half * .5, q - u * half * .5], PURPLE, 150)
            continue
        pts = [q + (u * math.cos(a) + v * math.sin(a)) * half * (1 - .12 * hurt) for a in np.linspace(0, 2 * math.pi, 7)[:-1]]
        s.add(pts, GLASS, 26 + 60 * hurt)
        for a, b in zip(pts, pts[1:] + pts[:1]):
            s.ribbon(a, b, .025 + .02 * hurt, CYAN if hurt < .3 else WHITE, 95 + 150 * hurt)
        if back and near > .62:
            for a, b in zip(pts, pts[1:] + pts[:1]):
                s.ribbon(a, b, .06, WHITE, 240)
    if t is not None and back < 1:
        c = hit * 3.02 + V(0, .2, 0)
        u, v = basis(hit)
        r = random.Random(8)
        for i in range(11):                                       # as rachaduras correm pela casca, seguindo a curva
            a, prev = 2 * math.pi * i / 11 + r.uniform(-.2, .2), c
            for j in range(1, 4):
                a += r.uniform(-.35, .35)
                nx = unit(hit * 3 + (u * math.cos(a) + v * math.sin(a)) * j * .62 * clamp(t / 3)) * 3.04 + V(0, .2, 0)
                s.ribbon(prev, nx, .07 / j, WHITE, 240 * (1 - back))
                s.ribbon(prev, nx, .16 / j, PURPLE, 110 * (1 - back))
                prev = nx
        if back < .5:
            shards(s, c, t, 12, .4)
    return s


def cell_scene(t):
    s = Scene((3.6, 2.4, 4.6), (0, 1.1, 0), 50)
    zombie(s, 0, 0)
    lo, hi = V(-.95, 0, -.95), V(.95, 2.35, .95)
    v = [V(*[(hi if i >> k & 1 else lo)[k] for k in range(3)]) for i in range(8)]
    if t is None:
        for f in FACES:
            s.add([v[i] for i in f], GLASS, 40)
        for a, b in EDGES:
            s.ribbon(v[a], v[b], .05, WHITE, 240)
        for a in range(3):
            y = .6 + a * .6
            for p, q in ((0, 1), (1, 5), (5, 4), (4, 0)):
                s.ribbon(V(v[p][0], y, v[p][2]), V(v[q][0], y, v[q][2]), .02, CYAN, 170)
        return s
    c = V(0, 1.15, 0)
    r = random.Random(12)                                         # cada parede vira cacos triangulares que voam para fora
    for f in FACES:
        p = [v[i] for i in f]
        mid = sum(p) / 4 + sum((r.uniform(-.2, .2) * (p[k] - p[0]) for k in range(1, 4)), V(0, 0, 0))
        out = unit(sum(p) / 4 - c)
        for i in range(4):
            tri = [p[i], p[(i + 1) % 4], mid]
            o = out * t * .13 * r.uniform(.7, 1.3) + (sum(tri) / 3 - sum(p) / 4) * t * .07
            m = sum(tri) / 3
            tri = [m + (x - m) * .86 + o for x in tri]
            k = 1 - clamp(t / 18)
            s.add(tri, GLASS, 110 * k)
            for a, b in zip(tri, tri[1:] + tri[:1]):
                s.ribbon(a, b, .035, WHITE, 250 * k)
    crack(s, c, 1.5, 1, 1.6, 7)
    s.ring(c, V(0, 1, 0), 1.2 + t * .1, .06, PURPLE, 230)
    return s


SHEET = [
    ("Rachadura: o Corte marca o corpo do alvo por 4 s", [
        ("HOJE: um risco claro e um quadradinho", r_today), ("NOVO: a fenda abre com o vazio dentro", lambda: r_new(1.5, 1, 1.4)),
        ("Fica no corpo; as placas ficam fora de lugar", lambda: r_new(.85, .85, .9)), ("Foco no alvo rachado: estoura em cacos", lambda: r_new(1, burst=5, orbs=True))]),
    ("Cubo: fatia tudo em cubinhos e engole", [
        ("Estalo e linhas de corte", lambda: cube_scene(5)), ("Os cubinhos se soltam", lambda: cube_scene(11)),
        ("Sugados em espiral para o vazio", lambda: cube_scene(15)), ("Fecha num ponto de luz", lambda: cube_scene(21.5))]),
    ("Terço do Céu: ele olha, ergue a placa e corta", [
        ("O núcleo vira olho e mira", lambda: third_scene(8)), ("Uma placa sai do anel e vira lâmina", lambda: third_scene(19)),
        ("A lâmina desce no lugar marcado", lambda: third_scene(22.4)), ("O chão racha e ela volta ao anel", lambda: third_scene(26))]),
    ("Barreira trincando e cela esmagada", [
        ("O golpe parte a placa e trinca a casca", lambda: barrier_scene(4)), ("Em 5 s as placas se refazem, acesas", lambda: barrier_scene(9, .97)),
        ("Prisão, como hoje", lambda: cell_scene(None)), ("Esmagar: as paredes viram cacos", lambda: cell_scene(5))]),
]


def sheet(path):
    big, small = ImageFont.truetype(FONT % "-Bold", 24), ImageFont.truetype(FONT % "", 17)
    im = Image.new("RGB", (W * 4 + 50, (H + 74) * 4 + 10), (18, 20, 30))
    d = ImageDraw.Draw(im)
    for r, (title, cells) in enumerate(SHEET):
        y = 10 + r * (H + 74)
        d.text((12, y), title, font=big, fill=CYAN)
        for c, (cap, fn) in enumerate(cells):
            x = 10 + c * (W + 10)
            im.paste(fn().render(), (x, y + 34))
            d.text((x + 2, y + 34 + H + 5), cap, font=small, fill=(225, 230, 240))
    im.save(path)


def gif(path, fn, end, hold):
    fr = [fn(t).render().quantize(128) for t in range(0, end)] + [fn(end).render().quantize(128)] * hold
    fr[0].save(path, save_all=True, append_images=fr[1:], duration=70, loop=0)   # um pouco mais lento que o jogo (50 ms)


if __name__ == "__main__":
    sheet(sys.argv[1])
    if len(sys.argv) > 3:
        gif(sys.argv[2], third_scene, 37, 6)
        gif(sys.argv[3], cube_scene, 28, 6)
