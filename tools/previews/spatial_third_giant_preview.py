"""Prévia do Terço do Céu como gigante de vidro (2.6.2), antes de entrar no jogo.

Uso (na raiz): python3 tools/previews/spatial_third_giant_preview.py SAIDA.png [SOCO.gif]
Desenha com z-buffer a mesma geometria que o cliente faria (polígonos chatos, sem textura). Eixos do gigante: x para a
direita dele, y para cima, z para a frente. O olho fica a 7 blocos do chão, como o núcleo de hoje.
"""
import math
import random
import sys
from multiprocessing import Pool
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

CYAN, WHITE, GLASS, PURPLE, VOID = (127, 232, 255), (240, 252, 255), (190, 236, 255), (150, 80, 230), (24, 10, 40)
BODY, SHADE, DARK = (226, 238, 250), (150, 172, 214), (44, 26, 74)
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf"
SUN = np.array([.35, .75, .55]) / np.linalg.norm([.35, .75, .55])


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


def mix(a, b, k):
    return tuple(a[i] + (b[i] - a[i]) * k for i in range(3))


class Scene:
    def __init__(self, eye, at, fov, w, h, ss=2):
        self.w, self.h, self.ss = w, h, ss
        self.eye = V(*eye)
        f = unit(V(*at) - self.eye)
        r = unit(np.cross(f, V(0, 1, 0)))
        self.m = np.array([r, np.cross(r, f), f])
        self.f = h * ss / 2 / math.tan(math.radians(fov / 2))
        self.p = []

    def poly(self, pts, rgb, a=255, glow=0.0, lift=0.0):
        self.p.append((pts, rgb, a, glow, lift))

    def face(self, pts, rgb, a=255, glow=0.0):
        """Face com luz: clara para cima e para a frente, azulada na sombra."""
        n = unit(np.cross(pts[1] - pts[0], pts[2] - pts[0]))
        if np.dot(n, self.eye - pts[0]) < 0:
            n = -n
        k = .5 + .5 * float(np.dot(n, SUN))
        self.poly(pts, tuple(min(255, c * (.42 + .66 * k) + s * .10 * (1 - k)) for c, s in zip(rgb, (120, 120, 255))), a, glow)

    def line(self, a, b, w, rgb, al=255, glow=.5):
        s = np.cross(b - a, (a + b) / 2 - self.eye)
        if np.linalg.norm(s) < 1e-9:
            return
        s = unit(s) * w / 2
        self.poly([a + s, b + s, b - s, a - s], rgb, al, glow, .04)

    def loop(self, pts, w, rgb, al=255, glow=.5):
        for a, b in zip(pts, pts[1:] + pts[:1]):
            self.line(a, b, w, rgb, al, glow)

    def disc(self, c, n, r, rgb, al=255, glow=.6, lift=0.0, seg=32):
        n = unit(n)
        u = unit(np.cross(n, V(0, 1, 0) if abs(n[1]) < .9 else V(1, 0, 0)))
        v = np.cross(n, u)
        self.poly([c + (u * math.cos(t) + v * math.sin(t)) * r for t in np.linspace(0, 2 * math.pi, seg)[:-1]], rgb, al, glow, lift)

    def ring(self, c, n, r, w, rgb, al=255, glow=.6, seg=48):
        n = unit(n)
        u = unit(np.cross(n, V(0, 1, 0) if abs(n[1]) < .9 else V(1, 0, 0)))
        v = np.cross(n, u)
        q = [c + (u * math.cos(t) + v * math.sin(t)) * r for t in np.linspace(0, 2 * math.pi, seg + 1)]
        for a, b in zip(q, q[1:]):
            self.line(a, b, w, rgb, al, glow)

    def render(self, sky):
        W, H = self.w * self.ss, self.h * self.ss
        col = np.asarray(sky.resize((W, H)).convert("RGB"), float).copy()
        lum, zb = np.zeros((H, W, 3)), np.zeros((H, W))
        tris = []
        for pts, rgb, a, glow, lift in self.p:
            c = [self.m @ (q - self.eye) for q in pts]
            c = clip(c)
            if len(c) < 3:
                continue
            s = [(W / 2 + q[0] / q[2] * self.f, H / 2 - q[1] / q[2] * self.f, 1 / max(.05, q[2] - lift)) for q in c]
            tris.append((a < 250, -sum(q[2] for q in c) / len(c), s, rgb, a / 255, glow))
        tris.sort(key=lambda t: (t[0], t[1]))
        for trans, _, s, rgb, a, glow in tris:
            for i in range(1, len(s) - 1):
                raster(col, lum, zb, s[0], s[i], s[i + 1], np.array(rgb, float), a, glow, not trans)
        small = Image.fromarray(np.clip(lum, 0, 255).astype("uint8")).resize((W // 2, H // 2))
        bl = np.asarray(small.filter(ImageFilter.GaussianBlur(4 * self.ss)).resize((W, H)), float)
        return Image.fromarray(np.clip(col + bl * .75, 0, 255).astype("uint8")).resize((self.w, self.h), Image.LANCZOS)


def clip(c, near=.2):
    out = []
    for a, b in zip(c, c[1:] + c[:1]):
        if a[2] >= near:
            out.append(a)
        if (a[2] >= near) != (b[2] >= near):
            out.append(a + (b - a) * (near - a[2]) / (b[2] - a[2]))
    return out


def raster(col, lum, zb, a, b, c, rgb, al, glow, write):
    H, W = zb.shape
    x0, x1 = max(0, int(min(a[0], b[0], c[0]))), min(W, int(max(a[0], b[0], c[0])) + 2)
    y0, y1 = max(0, int(min(a[1], b[1], c[1]))), min(H, int(max(a[1], b[1], c[1])) + 2)
    det = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
    if x0 >= x1 or y0 >= y1 or abs(det) < 1e-6:
        return
    ys, xs = np.mgrid[y0:y1, x0:x1] + .5
    u = ((b[1] - c[1]) * (xs - c[0]) + (c[0] - b[0]) * (ys - c[1])) / det
    v = ((c[1] - a[1]) * (xs - c[0]) + (a[0] - c[0]) * (ys - c[1])) / det
    z = u * a[2] + v * b[2] + (1 - u - v) * c[2]
    m = (u >= 0) & (v >= 0) & (u + v <= 1) & (z >= zb[y0:y1, x0:x1])
    if not m.any():
        return
    p, l = col[y0:y1, x0:x1], lum[y0:y1, x0:x1]
    p[m] = p[m] * (1 - al) + rgb * al
    l[m] = l[m] * (1 - al) + rgb * al * glow
    if write:
        zb[y0:y1, x0:x1][m] = z[m]


# ------------------------------------------------------------------ peças
class Frame:
    """Um sistema de eixos local (origem, direita, cima, frente)."""

    def __init__(self, o, x, y, z):
        self.o, self.x, self.y, self.z = o, x, y, z

    def __call__(self, x, y, z):
        return self.o + self.x * x + self.y * y + self.z * z

    def sub(self, o, x, y, z):
        d = lambda v: self.x * v[0] + self.y * v[1] + self.z * v[2]
        return Frame(self(*o), unit(d(x)), unit(d(y)), unit(d(z)))


def facing(o, yaw, roll=0.0):
    z = V(math.sin(yaw), 0, math.cos(yaw))
    x = V(math.cos(yaw), 0, -math.sin(yaw))
    return Frame(o, x, V(0, 1, 0), z)


def hull(s, f, front, back, rgb, edge=CYAN, ew=.045, al=255, glow=.03):
    """Sólido entre dois contornos com o mesmo número de pontos (locais)."""
    a, b = [f(*p) for p in front], [f(*p) for p in back]
    s.face(a, rgb, al, glow)
    s.face(b, rgb, al, glow)
    n = len(a)
    for i in range(n):
        s.face([a[i], a[(i + 1) % n], b[(i + 1) % n], b[i]], rgb, al, glow)
    if ew:
        s.loop(a, ew, edge, 235, .55)


def block(s, f, c, h, rgb=BODY, edge=(92, 104, 160), ew=.04, al=255, taper=.82):
    """Bloco com a face da frente menor (chanfrado), como os dedos de pedra."""
    x, y, z = c
    a, b, d = h
    t = taper
    hull(s, f, [(x - a * t, y - b * t, z + d), (x + a * t, y - b * t, z + d), (x + a * t, y + b * t, z + d), (x - a * t, y + b * t, z + d)],
         [(x - a, y - b, z - d), (x + a, y - b, z - d), (x + a, y + b, z - d), (x - a, y + b, z - d)], rgb, edge, ew, al)


def gem(s, f, c, w, h, d, rgb, edge=WHITE, ew=.04, al=255, glow=.05):
    """Losango facetado (octaedro esticado)."""
    x, y, z = c
    t, b, l, r = (x, y + h, z), (x, y - h, z), (x - w, y, z), (x + w, y, z)
    for q in ((x, y, z + d), (x, y, z - d)):
        for i, j in ((t, r), (r, b), (b, l), (l, t)):
            s.face([f(*i), f(*j), f(*q)], rgb, al, glow)
    if ew:
        s.loop([f(*p) for p in (t, r, b, l)], ew, edge, 255, .6)


def tube(s, pts, r, n, rgb=BODY):
    """Mangueira anelada: discos quadrados alternando grosso e fino ao longo de uma curva."""
    path = bez(pts, n + 1)
    for i in range(n):
        a, b = path[i], path[i + 1]
        d = unit(b - a)
        u = unit(np.cross(d, V(.13, .3, 1)))
        v = np.cross(d, u)
        q = r * (1.0 if i % 2 == 0 else .72)
        col = rgb if i % 2 == 0 else DARK
        k = 6
        ra = [a + (u * math.cos(t) + v * math.sin(t)) * q for t in np.arange(k) * 2 * math.pi / k]
        rb = [x + (b - a) * 1.02 for x in ra]
        for j in range(k):
            s.face([ra[j], ra[(j + 1) % k], rb[(j + 1) % k], rb[j]], col, 255, .02)
        if i % 2 == 0:
            s.poly(ra, mix(col, SHADE, .55))
            s.poly(rb, mix(col, SHADE, .35))


def bez(p, n):
    out = []
    for t in np.linspace(0, 1, n):
        q = list(p)
        while len(q) > 1:
            q = [a + (b - a) * t for a, b in zip(q, q[1:])]
        out.append(q[0])
    return out


def fist(s, f, side, grip=1.0, charge=0.0):
    """Punho de blocos: a frente (z) é para onde ele soca. {@code grip} 0 = mão aberta."""
    k = 1 - grip
    block(s, f, (0, 0, 0), (1.05, .85, .75))
    for i in range(4):                                             # quatro dedos de três blocos, dobrados
        x = (-.87 + i * .58) * (1 + .12 * k)
        up = (.02, .13, .09, -.05)[i]
        block(s, f, (x, .62 + up + .35 * k, .95 + .15 * k), (.25, .33, .42), taper=.74)
        block(s, f, (x, .05 + up + 1.15 * k, 1.42 + .1 * k), (.24, .31, .30), mix(BODY, GLASS, .4), taper=.72)
        block(s, f, (x, -.50 + up + 2.1 * k, 1.18 + .2 * k), (.23, .24, .32))
        if charge > 0:
            a, b = f(x - .16, .3 + up, 1.72), f(x + .16, -.05 + up, 1.72)
            s.line(a, b, .07, PURPLE, 255 * charge, 1)
    block(s, f, (side * -.98, -.32, .85), (.26, .27, .62))          # polegar
    block(s, f, (side * -.72, -.58, 1.42), (.34, .23, .24))
    n = 14                                                         # pulseira: aro com dentes
    for ring_r, z0, z1, rgb in ((1.38, -.95, -.55, BODY),):
        for i in range(n):
            a0, a1 = 2 * math.pi * i / n, 2 * math.pi * (i + 1) / n
            c0, s0, c1, s1 = math.cos(a0), math.sin(a0), math.cos(a1), math.sin(a1)
            o, q = ring_r, ring_r * .76
            s.face([f(c0 * o, s0 * o, z0), f(c1 * o, s1 * o, z0), f(c1 * o, s1 * o, z1), f(c0 * o, s0 * o, z1)], rgb)
            s.face([f(c0 * o, s0 * o, z1), f(c1 * o, s1 * o, z1), f(c1 * q, s1 * q, z1), f(c0 * q, s0 * q, z1)], rgb)
            s.face([f(c0 * o, s0 * o, z0), f(c1 * o, s1 * o, z0), f(c1 * q, s1 * q, z0), f(c0 * q, s0 * q, z0)], mix(rgb, SHADE, .5))
            if i % 2 == 0:
                am = (a0 + a1) / 2
                g = f.sub((math.cos(am) * 1.55, math.sin(am) * 1.55, -.75), (-math.sin(am), math.cos(am), 0), (math.cos(am), math.sin(am), 0), (0, 0, 1))
                block(s, g, (0, 0, 0), (.2, .24, .19), BODY, CYAN, .03, 255, .95)
    s.disc(f(0, 0, -.56), f.z, 1.03, VOID, 255, 0)                 # o vazio dentro da pulseira
    s.ring(f(0, 0, -.53), f.z, 1.02, .07, PURPLE, 255, .8, 28)


# ------------------------------------------------------------------ o gigante
def giant(s, o, yaw=0.0, t=0.0, build=1.0, look=(0, 0), right=None, left=None, charge=0.0, orb=0.0, gripr=1.0, gripl=1.0):
    """{@code right}/{@code left}: (posição no mundo, direção do soco) de cada punho, ou None para o repouso."""
    f = facing(o, yaw)
    bob = .12 * math.sin(t * .08)
    f = Frame(o + V(0, bob, 0), f.x, f.y, f.z)
    ex = lambda k: 1 - ease((build - k) / .45)                     # cada parte chega de longe e encaixa

    # cabeça: losango alto, camadas em V afundando até o cristal
    e = ex(.45)
    hy = 11.1 + e * 5
    gem(s, f, (0, hy, -.1), 2.7, 2.2, 1.1, BODY, CYAN, .07)
    for i, (w, h, z, rgb) in enumerate(((1.98, 1.62, .34, DARK), (1.58, 1.3, .56, BODY), (1.16, .97, .72, PURPLE), (.86, .72, .86, VOID), (.5, .46, 1.0, GLASS))):
        c = (0, hy + .16 + i * .05, z)
        pts = [f(c[0] + x * w, c[1] + y * h, z) for x, y in ((0, 1), (1, 0), (0, -1), (-1, 0))]
        s.poly(pts, rgb if rgb in (VOID, DARK, PURPLE) else mix(rgb, SHADE, .1 * i), 255, .7 if rgb in (PURPLE, GLASS) else 0, .03 * i)
        s.loop(pts, .04, WHITE if i % 2 else CYAN, 230, .5)
    block(s, f, (0, hy + 2.32, -.1), (.32, .16, .32), BODY, CYAN)
    gem(s, f, (0, hy + 2.88, -.1), .34, .46, .34, GLASS, WHITE, .03, 235, .4)
    for i in range(8):                                             # a coroa de cubos de hoje, agora orbitando a cabeça
        a = t * .03 + i * math.pi / 4
        q = f(2.9 * math.cos(a), hy + 1.9 + .25 * math.sin(a * 2 + t * .05), 2.9 * math.sin(a) - .3)
        g = facing(q, a + t * .05)
        block(s, g, (0, 0, 0), (.24, .24, .24), GLASS, WHITE, .03, 190, 1)

    # pescoço, tórax e as faixas claras em volta do vazio
    e = ex(.25)
    hull(s, f, [(-1.5, 9.4, .25), (1.5, 9.4, .25), (1.1, 5.2, .45), (-1.1, 5.2, .45)], [(-1.8, 9.4, -.9), (1.8, 9.4, -.9), (1.3, 5.0, -.8), (-1.3, 5.0, -.8)], DARK, PURPLE, .04)
    for sd in (-1, 1):
        m = lambda *p: [(sd * x, y, z) for x, y, z in p]
        x = e * 3
        hull(s, f, m((1.35 + x, 9.5, .5), (2.7 + x, 9.0, .2), (2.35 + x, 6.6, .35), (1.55 + x, 7.7, .6)),
             m((1.35 + x, 9.5, -.8), (2.9 + x, 9.1, -.9), (2.5 + x, 6.4, -.7), (1.55 + x, 7.7, -.6)), BODY)                    # peitoral
        hull(s, f, m((1.75 + x, 6.5, .55), (2.45 + x, 6.6, .3), (3.1 + x, 1.9, .1), (2.45 + x, 1.5, .3)),
             m((1.75 + x, 6.5, .1), (2.45 + x, 6.6, -.1), (3.1 + x, 1.9, -.2), (2.45 + x, 1.5, -.1)), BODY)                    # painel de fora
        hull(s, f, m((1.05 + x, 6.0, .75), (1.65 + x, 6.4, .6), (1.95 + x, 3.6, .55), (1.15 + x, 4.3, .75)),
             m((1.05 + x, 6.0, .2), (1.65 + x, 6.4, .1), (1.95 + x, 3.6, .1), (1.15 + x, 4.3, .2)), mix(BODY, GLASS, .5))      # painel de dentro
        hull(s, f, m((.35 + x, 5.2, .1), (1.9 + x, 5.6, -.1), (2.55 + x, -.05 + 1.0, -.5), (1.0 + x, 2.0, -.1)),
             m((.35 + x, 5.2, -.5), (1.9 + x, 5.6, -.7), (2.6 + x, 1.0, -.9), (1.0 + x, 2.0, -.6)), DARK, PURPLE, .05)         # aba escura
        # ombro: bojo facetado e o cristal que sai dele
        sx = 3.75 + e * 5
        gem(s, f, (sd * sx, 8.7, -.3), 1.35, 1.25, 1.2, BODY, CYAN, .05)
        gem(s, f, (sd * (sx + .25), 10.9, -.7), .38, 1.05, .38, GLASS, WHITE, .035, 225, .35)
        # chifre liso, curvando para fora e para cima
        horn = bez([f(sd * (sx - .3), 9.2, -.3), f(sd * (sx - 1.1), 10.6, -.4), f(sd * (sx + 1.2), 11.4, -.5), f(sd * (sx + .9), 13.2, -.6)], 8)
        for i in range(7):
            w0, w1 = .46 - i * .035, .46 - (i + 1) * .035
            a, b = horn[i], horn[i + 1]
            for q in (f.z * .22, f.z * -.22):
                s.face([a + f.x * w0 + q, b + f.x * w1 + q, b - f.x * w1 + q, a - f.x * w0 + q], BODY)
            for q, w in ((1, w0), (-1, w0)):
                s.face([a + f.x * w * q + f.z * .22, b + f.x * w1 * q + f.z * .22, b + f.x * w1 * q - f.z * .22, a + f.x * w * q - f.z * .22], BODY)

    # a ponta branca do meio
    e = ex(0)
    y = -e * 4
    top, l, r_, tip = (0, 5.3 + y, 1.05), (-.95, 4.9 + y, .5), (.95, 4.9 + y, .5), (0, .8 + y, .45)
    for a, b, c in ((top, r_, tip), (l, top, tip)):
        s.face([f(*a), f(*b), f(*c)], BODY, 255, .12)
    s.loop([f(*p) for p in (l, top, r_, tip)], .05, CYAN)
    s.line(f(*top), f(*tip), .04, WHITE)
    for sd in (-1, 1):                                             # o laço de vazio acima da ponta
        s.poly([f(0, 5.55, 1.0), f(sd * .75, 6.05, .85), f(sd * .75, 5.1, .85)], VOID, 255, 0, .05)

    # o losango do olho, atravessado no peito
    e = ex(.6)
    cy, z = 7.0, 1.0 + e * 4
    W_, H_ = 3.35, 1.18
    out = [(0, cy + H_, z), (W_, cy, z - .55), (0, cy - H_, z), (-W_, cy, z - .55)]
    inn = [(0, cy + .80, z + .12), (2.35, cy, z - .25), (0, cy - .80, z + .12), (-2.35, cy, z - .25)]
    for i in range(4):
        j = (i + 1) % 4
        s.face([f(*out[i]), f(*out[j]), f(*inn[j]), f(*inn[i])], BODY, 255, .15)
        bi, bj = [(p[0], p[1], p[2] - .75) for p in (out[i], out[j])]
        s.face([f(*out[i]), f(*out[j]), f(*bj), f(*bi)], BODY)
    s.poly([f(*p) for p in inn], VOID, 255, 0, .02)
    s.loop([f(*p) for p in out], .06, CYAN)
    s.loop([f(*p) for p in inn], .06, PURPLE, 255, .9)
    for sd in (-1, 1):
        s.line(f(sd * 1.0, cy, z + .1), f(sd * 2.1, cy, z - .15), .05, PURPLE, 255, .9)
    c = f(look[0] * .55, cy + look[1] * .22, z + .35)
    rr = .74 + .05 * math.sin(t * .2) + .3 * orb
    for q, rgb, g, lf in ((1.1, WHITE, .8, .06), (.95, PURPLE, 1, .10), (.6, VOID, 0, .14)):
        s.disc(c, s.eye - c, rr * q, rgb, 255, g, lf)
    s.disc(c + (f.x * look[0] + f.y * look[1]) * .16 + f.z * .02, s.eye - c, rr * .2, WHITE, 255, 1, .2)

    # braços: três mangueiras por lado, do ombro para trás e para cima, descendo até a pulseira
    e = ex(.3)
    for sd, pose, grip in ((1, right, gripr), (-1, left, gripl)):
        rest = f(sd * (5.1 + e * 6), 4.1 + .15 * math.sin(t * .08 + sd), 2.1)
        pos, d = pose if pose else (rest, unit(f.z * .92 - f.x * sd * .30 - f.y * .22))
        up = unit(f.y - d * np.dot(f.y, d)) if abs(np.dot(f.y, d)) < .97 else f.z
        h = Frame(pos, np.cross(up, d), up, d)
        sh = f(sd * (3.9 + e * 5), 8.6, -.5)
        back = pos - d * 1.0
        reach = np.linalg.norm(back - sh)
        n = int(max(22, min(44, reach * 4.6)))
        for j, (ox, oy, r) in enumerate(((1.9, 5.6, .34), (3.1, 3.6, .32), (.7, 1.6, .28))):
            off = h.x * (.45 * (j - 1)) + h.y * (.3 if j == 1 else -.15)
            tube(s, [sh + f.x * sd * .25 * j, sh + f.x * sd * ox + f.y * oy - f.z * .5, back + f.x * sd * ox * .7 + f.y * 1.2 - d * 1.6, back + off], r, n)
        fist(s, h, sd, grip, charge if sd == 1 else 0)


# ------------------------------------------------------------------ cenário
def sky(w, h, broken=True, seed=3):
    im = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(im)
    for y in range(h):
        k = y / h
        d.line([(0, y), (w, y)], fill=(int(30 + 46 * k), int(36 + 54 * k), int(66 + 54 * k)))
    if broken:                                                     # o céu se quebrando em retângulos
        r = random.Random(seed)
        for i in range(46):
            x, y = r.uniform(-.05, 1) * w, r.uniform(-.05, .5) * h
            a, b = r.uniform(.03, .16) * w, r.uniform(.012, .05) * h
            base = im.getpixel((int(max(0, min(w - 1, x))), int(max(0, min(h - 1, y)))))
            dark = r.random() < .45
            d.rectangle([x, y, x + a, y + b], fill=tuple(int(v) for v in (mix(base, VOID, .8) if dark else mix(base, GLASS, .22))))
            if dark:
                for _ in range(5):
                    p, q = r.uniform(x, x + a), r.uniform(y, y + b)
                    d.point([(p, q)], fill=WHITE)
    return im


def ground(s, n=16, cx=0, cz=0):
    for x in range(-n, n):
        for z in range(-n, n):
            c = (74, 104, 62) if (x + z) % 2 else (68, 97, 57)
            s.poly([V(cx + x, 0, cz + z), V(cx + x + 1, 0, cz + z), V(cx + x + 1, 0, cz + z + 1), V(cx + x, 0, cz + z + 1)], c)


def body(s, x, z, yaw=0.0, skin=(88, 140, 78), shirt=(52, 120, 128), legs=(62, 56, 120), arms=True, lie=0):
    f = facing(V(x, 0, z), yaw)
    q = lambda c, h, rgb: block(s, f, c, h, rgb, rgb, 0, 255, 1)
    q((0, .37, 0), (.25, .37, .13), legs)
    q((0, 1.1, 0), (.25, .36, .13), shirt)
    q((0, 1.72, 0), (.25, .25, .25), skin)
    for k in (-1, 1):
        q((k * .35, 1.3, .3), (.1, .1, .4), skin) if arms else q((k * .35, 1.1, 0), (.1, .35, .1), shirt)


def mage(s, x, z, yaw):
    body(s, x, z, yaw, (212, 172, 142), (70, 60, 150), (50, 44, 100), False)


def warn(s, foe, k):
    s.ring(foe + V(0, .06, 0), V(0, 1, 0), 1.5, .13, PURPLE, 255 * clamp(k * 5), .9)
    s.ring(foe + V(0, .06, 0), V(0, 1, 0), 1.5 * clamp(k), .08, WHITE, 255 * clamp(k * 5), .8)


FOE = V(1.6, 0, 7.4)


def punch(t, w=480, h=360, ss=2, cam=None):
    """t: 0-10 mira, 10-20 arma o punho, 20-23 desce, 23-30 no chão, 30-40 volta."""
    s = Scene(*(cam or ((12.5, 4.6, 15.5), (.3, 6.2, 1.2), 56)), w, h, ss)
    ground(s)
    yaw = ease(t / 10) * math.atan2(FOE[0], FOE[2]) * .8
    hit = t >= 23
    if not (23 <= t):
        body(s, FOE[0], FOE[2], math.pi)
    f = facing(V(0, 0, 0), yaw)
    rest, up, low = f(5.1, 4.1, 2.1), f(5.6, 9.6, 3.4), FOE + V(0, 1.45, 0)
    a, b, c = ease((t - 9) / 9), clamp((t - 20) / 3) ** 2, ease((t - 30) / 9)
    pos = rest * (1 - a) + up * a
    pos = pos * (1 - b) + low * b
    pos = pos * (1 - c) + rest * c
    d0 = unit(f.z * .92 - f.x * .30 - f.y * .22)
    k = max(0, a - c)
    d = unit(d0 * (1 - k) + (unit(FOE - up) * (1 - b) + V(0, -1, .06) * b) * k)
    giant(s, V(0, 0, 0), yaw, t, right=(pos, d), look=(.25 * ease(t / 8), -.6 * ease(t / 8)), charge=k * (1 - c))
    s.ring(V(0, .06, 0), V(0, 1, 0), 12, .1, CYAN, 170)
    if t < 23:
        warn(s, FOE, t / 22)
    if 20 <= t < 26:
        for o in (V(-.6, 0, 0), V(0, 0, .5), V(.6, 0, 0), V(0, 0, -.5)):
            s.line(up + o, pos + o + V(0, .8, 0), .16, WHITE, 120 * (1 - clamp((t - 22) / 4)), .8)
    if hit:
        age, g = t - 23, FOE + V(0, .08, 0)
        k = 1 - clamp(age / 13)
        r = random.Random(4)
        for i in range(13):
            q, p = 2 * math.pi * i / 13 + r.uniform(-.15, .15), g
            for j in range(1, 4):
                q += r.uniform(-.3, .3)
                n = g + V(math.cos(q), 0, math.sin(q)) * j * .85 * clamp(age / 2 + .5)
                s.line(p, n, .26 / j, PURPLE, 255 * k, .9)
                s.line(p, n, .10 / j, WHITE, 255 * k, .9)
                p = n
        s.ring(g, V(0, 1, 0), 1.6 + age * .22, .16, WHITE, 255 * k, .9)
        for i in range(24):
            q, v = r.uniform(0, 6.28), r.uniform(.10, .24)
            c_ = g + V(math.cos(q) * (1.2 + v * age), max(0, r.uniform(.16, .34) * age - .018 * age * age), math.sin(q) * (1.2 + v * age))
            if k > .05:
                block(s, facing(c_, q + age * .2), (0, 0, 0), (.13,) * 3, GLASS, WHITE, .025, 220 * k, 1)
    return s, sky(w, h)


def still(kind, w, h, ss=2):
    if kind == "frente":
        s = Scene((0, 5.0, 21), (0, 6.6, 0), 46, w, h, ss)
        ground(s)
        giant(s, V(0, 0, 0), 0, 6)
        mage(s, -2.2, 5.2, 0)
    elif kind == "lado":
        s = Scene((14.5, 6.0, 14.0), (.4, 6.5, .4), 47, w, h, ss)
        ground(s)
        giant(s, V(0, 0, 0), 0, 20, look=(.6, -.2))
        mage(s, 0, 6.5, 0)
    elif kind == "baixo":
        s = Scene((-3.6, 2.2, 13.5), (0, 6.9, 0), 66, w, h, ss)
        ground(s)
        giant(s, V(0, 0, 0), -.25, 12, look=(-.4, -.8))
        mage(s, -2.6, 9.0, math.pi)
    elif kind == "costas":
        s = Scene((-11, 7.5, -16), (0, 6.7, 0), 47, w, h, ss)
        ground(s)
        giant(s, V(0, 0, 0), 0, 30)
    elif kind.startswith("monta"):
        s = Scene((9.5, 5.2, 18.5), (0, 6.6, 0), 48, w, h, ss)
        ground(s)
        b = float(kind[5:])
        giant(s, V(0, 0, 0), 0, b * 20, build=b)
        s.ring(V(0, .06, 0), V(0, 1, 0), 12 * ease(b * 1.6), .1, CYAN, 200)
    else:                                                          # apaga: as mãos abertas em volta do orbe
        s = Scene((9.5, 5.2, 18.5), (0, 6.6, 0), 48, w, h, ss)
        ground(s)
        c, k = V(0, 4.9, 5.0), 1.5
        d = lambda sd: unit(V(-sd, 0, .12))
        giant(s, V(0, 0, 0), 0, 9, look=(0, -.9), right=(V(3.5, 4.7, 4.6), d(1)), left=(V(-3.5, 4.7, 4.6), d(-1)), gripr=.25, gripl=.25, orb=.4)
        for q, rgb, g, lf in ((1.12, WHITE, 1, .0), (1.0, PURPLE, 1, .05), (.72, VOID, 0, .1)):
            s.disc(c, s.eye - c, k * q, rgb, 255, g, 1.5 + lf)
        for n, r in ((V(.2, 1, .1), 2.2), (V(1, .4, .2), 2.5)):
            s.ring(c, n, r, .07, CYAN, 230)
    return s, sky(w, h)


CELLS = [
    [("De frente (14 blocos de altura)", "frente"), ("De lado, com o mago ao pé", "lado"), ("Visto do chão, atrás do mago", "baixo")],
    [("Invocando: as partes chegam...", "monta0.45"), ("...e se encaixam", "monta0.72"), ("De costas", "costas")],
    [("O olho mira, o chão avisa, o punho sobe", 18), ("O punho desce", 22), ("Esmaga o lugar marcado e volta", 25)],
]
W, H = 640, 520


def draw(kind):
    s, bg = punch(kind, W, H) if isinstance(kind, (int, float)) else still(kind, W, H)
    return s.render(bg)


def frame(t):
    s, bg = punch(t, 480, 390)
    return s.render(bg).quantize(128)


if __name__ == "__main__":
    big, font = ImageFont.truetype(FONT % "-Bold", 26), ImageFont.truetype(FONT % "", 19)
    with Pool(4) as pool:
        ims = pool.map(draw, [k for row in CELLS for _, k in row] + ["apaga"], chunksize=1)
        sheet = Image.new("RGB", ((W + 10) * 3 + 10, 60 + (H + 38) * 3), (18, 20, 30))
        d = ImageDraw.Draw(sheet)
        d.text((14, 14), "Terço do Céu: o gigante de vidro", font=big, fill=CYAN)
        for i, (cap, _) in enumerate(c for row in CELLS for c in row):
            x, y = 10 + (i % 3) * (W + 10), 56 + (i // 3) * (H + 38)
            sheet.paste(ims[i], (x, y))
            d.text((x + 2, y + H + 6), cap, font=font, fill=(225, 230, 240))
        sheet.save(sys.argv[1])
        ims[-1].save(sys.argv[1].replace(".png", "_apagar.png"))
        if len(sys.argv) > 2:
            fr = pool.map(frame, list(range(0, 41)), chunksize=2)
            fr[0].save(sys.argv[2], save_all=True, append_images=fr[1:] + [fr[-1]] * 5, duration=70, loop=0)
