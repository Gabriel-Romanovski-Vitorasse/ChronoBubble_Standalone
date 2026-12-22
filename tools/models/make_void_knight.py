"""Cavaleiro do Vazio (chefe da Masmorra Arcana): modelo 3D próprio, em caixas com juntas, e a prévia.

Uso (na raiz): python3 tools/models/make_void_knight.py previa.png            a prévia das poses
               python3 tools/models/make_void_knight.py --frames previa.png   os quadros de cada golpe
               python3 tools/models/make_void_knight.py --export              modelo (JSON) e texturas do jogo

Medidas em pixels do modelo (16 = 1 bloco), pés em y = 0, frente para -z, mão direita em +x. Uns 3,7 blocos de altura
(o Steve tem 2). Cada parte (tronco, cabeça, braços, coxas, canelas, capa, espada) gira na sua junta, então as poses
daqui são as mesmas que o jogo vai animar. O corpo muda por fase:
  1 armadura negra fechada, fendas roxas fracas;
  2 fendas largas e acesas, rachaduras nas pernas e nos braços, lâmina em chama roxa e lascas girando em volta;
  3 elmo partido ao meio com o Vazio e um olho dentro, um chifre quebrado, sem a ombreira esquerda, capa em frangalhos.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import make_light_katana as k  # noqa: E402  (reaproveita o desenho com z-buffer)

from PIL import Image  # noqa: E402

STEEL = (44, 42, 56)
PLATE = (66, 62, 84)
EDGE = (92, 86, 116)
VOID = (16, 10, 26)
DIM = (112, 62, 168)
GLOW = (176, 96, 255)
HOT = (232, 196, 255)
CAPE = (46, 24, 60)
CAPE_IN = (78, 34, 100)
SEAT = (58, 54, 62)

# junta de cada parte (onde ela gira) e em quem ela está presa
JOINTS = {
    "hips": ((0, 24, 0), None), "torso": ((0, 26, 0), "hips"), "head": ((0, 46, 0), "torso"),
    "arm_r": ((12.5, 41, 0), "torso"), "arm_l": ((-12.5, 41, 0), "torso"),
    "fore_r": ((12.5, 31, 0), "arm_r"), "fore_l": ((-12.5, 31, 0), "arm_l"),
    "sword": ((12.5, 23, -1), "fore_r"), "cape": ((0, 45, 5.5), "torso"),
    "leg_r": ((4, 24, 0), "hips"), "leg_l": ((-4, 24, 0), "hips"),
    "shards": ((0, 0, 0), None), "shin_r": ((4, 13, 0), "leg_r"), "shin_l": ((-4, 13, 0), "leg_l"),
}


def b(x0, y0, z0, x1, y1, z1, color, rot=None, glow=False):
    e = k.box(x0, y0, z0, x1, y1, z1, color, rot)
    e["__emit"] = 1 if glow else 0
    return e


def rot(ox, oy, oz, axis, angle):
    return {"origin": [ox, oy, oz], "axis": axis, "angle": angle}


def parts(phase=1):
    """As caixas de cada parte, na pose neutra (de pé, braços caídos, espada apontando para a frente)."""
    lit = DIM if phase == 1 else GLOW
    wide = 0 if phase == 1 else 0.35
    out = {n: [] for n in JOINTS}

    def g(part, *a, color=None, r=None):
        out[part].append(b(*a, color or lit, r, True))

    for s, side in ((1, "r"), (-1, "l")):                                   # pernas, joelheiras e botas
        x0, x1 = (1, 7) if s > 0 else (-7, -1)
        leg, shin = out["leg_" + side], out["shin_" + side]
        leg.append(b(x0, 12, -3, x1, 24, 3, STEEL))
        leg.append(b(x0 - 0.4, 15, -4, x1 + 0.4, 23, -2.8, PLATE))
        shin.append(b(x0 + 0.2, 3, -2.8, x1 - 0.2, 13, 2.8, STEEL))
        shin.append(b(x0 - 0.3, 4, -3.8, x1 + 0.3, 11, -2.6, PLATE))
        shin.append(b(x0 - 0.5, 0, -5.5, x1 + 0.5, 4, 3.5, PLATE))
        shin.append(b(x0 - 0.5, 10.5, -4.6, x1 + 0.5, 15, -2.9, EDGE))
        g("shin_" + side, x0 + 2, 11.7, -4.9, x1 - 2, 13.7, -4.5)
        if phase > 1:
            g("leg_" + side, x0 + 2.2, 16, -4.3, x0 + 3.0, 22, -3.9)
            g("shin_" + side, x0 + 3.2, 5, -4.1, x0 + 3.9, 9.5, -3.7)

    h = out["hips"]                                                         # cinturão e saiote de placas soltas
    h.append(b(-8.5, 23.5, -4.5, 8.5, 27, 4.5, PLATE))
    g("hips", -2, 24.2, -5.1, 2, 26.4, -4.4)
    for x0, low in ((-8.6, 15.5), (3.6, 15.5)):
        h.append(b(x0, low, -5, x0 + 5, 25, -4, EDGE, rot(0, 25, -4.5, "x", -6)))
    h.append(b(-2.6, 13, -5.4, 2.6, 24, -4.6, PLATE, rot(0, 25, -4.5, "x", -6)))
    for x0 in (-8.6, 3.6):
        h.append(b(x0, 16, 4, x0 + 5, 25, 5, EDGE, rot(0, 25, 4.5, "x", 6)))

    t = out["torso"]                                                        # cintura fina, peito largo
    t.append(b(-7, 26, -4, 7, 33, 4, STEEL))
    t.append(b(-9, 32, -5, 9, 45, 5, STEEL))
    t.append(b(-8.3, 33.5, -6.4, -0.5, 44, -4.9, PLATE, rot(-4, 39, -5.6, "y", 6)))
    t.append(b(0.5, 33.5, -6.4, 8.3, 44, -4.9, PLATE, rot(4, 39, -5.6, "y", -6)))
    t.append(b(-5.5, 27, -4.8, 5.5, 32.6, -3.9, PLATE))
    g("torso", -0.6 - wide, 28, -6.9, 0.6 + wide, 43.5, -4.7)
    for y in (35, 39.5):
        for s in (-1, 1):
            a, c = sorted((1.3 * s, 6.4 * s))
            g("torso", a, y, -7.0, c, y + 0.8 + wide, -6.3, r=rot(0, y, -6.6, "z", 12 * s))
    t.append(b(-5.5, 44, -5.2, 5.5, 47.5, 5.2, EDGE))                        # gorjal

    for s, side in ((1, "r"), (-1, "l")):                                   # ombreiras, braços e manoplas
        cx, arm, fore = 12.5 * s, out["arm_" + side], out["fore_" + side]
        arm.append(b(cx - 2.6, 30, -2.8, cx + 2.6, 42, 2.8, STEEL))
        if not (phase == 3 and s < 0):
            tilt = rot(cx, 43, 0, "z", -10 * s)
            arm.append(b(cx - 4.4, 40.5, -5.8, cx + 4.4, 46, 5.8, PLATE, tilt))
            arm.append(b(cx - 5, 38.6, -6.3, cx + 5, 41, 6.3, EDGE, tilt))
            for z, h2 in ((-4, 50), (-0.8, 53), (2.4, 50)):
                arm.append(b(cx - 0.9, 45, z, cx + 0.9, h2, z + 1.8, EDGE, rot(cx, 45, z + 1, "z", -24 * s)))
        else:                                                               # ombro arrancado: só o Vazio
            arm.append(b(cx - 3, 40, -3.2, cx + 3, 43.5, 3.2, VOID))
            for x, y in ((-1.8, 43), (0.2, 44.5), (1.4, 42.6)):
                g("arm_l", cx + x, y, -1.5, cx + x + 1.3, y + 2.2, 0.8, color=GLOW)
        fore.append(b(cx - 2.4, 22, -2.6, cx + 2.4, 31.5, 2.6, STEEL))
        fore.append(b(cx - 3.2, 24.5, -3.4, cx + 3.2, 31, 3.4, PLATE))
        fore.append(b(cx - 3.6, 29.6, -3.9, cx + 3.6, 31.6, 3.9, EDGE))
        fore.append(b(cx - 2.7, 20.5, -3, cx + 2.7, 24.5, 3, EDGE))
        g("fore_" + side, cx - 2.4, 26.6, -3.8, cx + 2.4, 27.5 + wide, -3.3)
        if phase > 1:
            g("arm_" + side, cx - 0.4, 32, -3.2, cx + 0.4, 38, -2.7)

    hd = out["head"]                                                        # elmo
    if phase < 3:
        hd.append(b(-6, 46, -6, 6, 59, 6, STEEL))
        hd.append(b(-6.7, 49.5, -7.2, 6.7, 55, -5.8, PLATE))
        hd.append(b(-4.6, 45, -7.4, 4.6, 49.6, -5.6, EDGE))
        hd.append(b(-1, 45, -8.2, 1, 51.4, -7, PLATE))
        hd.append(b(-6.9, 54.4, -7.8, 6.9, 56.4, -5.8, EDGE))
        g("head", -5, 52, -7.6, 5, 53.2 + wide, -7.1, color=GLOW)
        hd.append(b(-1, 58, -6, 1, 61.5, 6.5, EDGE))
        horns = ((1, 1.0), (-1, 1.0))
    else:                                                                   # metade esquerda arrancada
        hd.append(b(-0.5, 46, -6, 6, 59, 6, STEEL))
        hd.append(b(-0.3, 49.5, -7.2, 6.7, 55, -5.8, PLATE))
        hd.append(b(0, 45, -7.4, 4.6, 49.6, -5.6, EDGE))
        hd.append(b(0.6, 54.4, -7.8, 6.9, 56.4, -5.8, EDGE))
        hd.append(b(0, 58, -6, 1.2, 61.5, 6.5, EDGE))
        hd.append(b(-6, 46, -1, -0.5, 55, 6, STEEL))
        hd.append(b(-5.2, 46.5, -5, -0.5, 57, 5, VOID))
        g("head", 0.6, 52, -7.6, 5, 53.4, -7.1, color=GLOW)
        g("head", -4.2, 51.4, -5.6, -1.6, 54, -4.9, color=HOT)              # o olho do Vazio
        for x, y, z in ((-6.4, 56, -3), (-4.2, 59, 0), (-2.4, 57.6, -4), (-6.8, 53, 1), (-3, 61.5, 3)):
            g("head", x, y, z, x + 1.4, y + 1.6, z + 1.4)
        horns = ((1, 1.0), (-1, 0.35))
    for s, size in horns:                                                   # chifres curvos para trás
        x = 6.2 * s
        hd.append(b(x - 1.4, 54, -2.5, x + 1.4, 54 + 7 * size, 0.5, VOID, rot(x, 54, -1, "z", -32 * s)))
        if size == 1.0:
            hd.append(b(x + 3.3 * s - 1.1, 58.5, -2, x + 3.3 * s + 1.1, 65, 0.4, VOID, rot(x + 3.3 * s, 58.5, -1, "x", 28)))
            hd.append(b(x + 3.3 * s - 0.7, 63.4, 2.0, x + 3.3 * s + 0.7, 68, 3.6, EDGE, rot(x + 3.3 * s, 63.4, 2.6, "x", 52)))

    lows = {1: (8, 4, 9, 5, 7, 11), 2: (12, 6, 14, 8, 10, 15), 3: (24, 13, 30, 17, 27, 21)}[phase]    # capa em faixas
    for i, low in enumerate(lows):
        x0 = -10.5 + i * 3.5
        out["cape"].append(b(x0, low, 5.5, x0 + 3.5, 45, 6.4, CAPE))
        out["cape"].append(b(x0 + 0.2, low + 0.6, 5.1, x0 + 3.3, 44, 5.6, CAPE_IN))
        if phase > 1:
            g("cape", x0 + 0.2, low - 0.6, 5.3, x0 + 3.3, low + 0.5, 6.5)

    sx, sy, sz = JOINTS["sword"][0]                                         # espada: cabo na mão, lâmina para -z
    w = out["sword"]
    w.append(b(sx - 0.9, sy - 0.9, sz - 5, sx + 0.9, sy + 0.9, sz + 7, STEEL))
    w.append(b(sx - 1.5, sy - 1.5, sz + 7, sx + 1.5, sy + 1.5, sz + 9.4, EDGE))
    w.append(b(sx - 1.4, sy - 7, sz - 7.4, sx + 1.4, sy + 7, sz - 5, PLATE))
    for s in (-1, 1):
        w.append(b(sx - 1.1, sy + s * 7 - 1, sz - 11, sx + 1.1, sy + s * 7 + 1, sz - 6, EDGE))
    w.append(b(sx - 0.8, sy - 3.4, sz - 40, sx + 0.8, sy + 3.4, sz - 7, VOID))
    w.append(b(sx - 0.7, sy - 2.2, sz - 45, sx + 0.7, sy + 2.2, sz - 40, VOID))
    w.append(b(sx - 0.6, sy - 1, sz - 48, sx + 0.6, sy + 1, sz - 45, VOID))
    g("sword", sx - 1.6, sy - 1, sz - 7.9, sx + 1.6, sy + 1, sz - 4.8)
    g("sword", sx - 1.0, sy - 0.35 - wide, sz - 43, sx + 1.0, sy + 0.35 + wide, sz - 8)
    for z, y in ((-15, 1), (-22, -2.2), (-29, 0.8), (-36, -1.8)):
        g("sword", sx - 1.0, sy + y, sz + z, sx + 1.0, sy + y + 1.6, sz + z + 0.9)
    if phase > 1:                                                           # chama roxa nos dois fios
        for i, z in enumerate(range(-44, -10, 4)):
            for s in (-1, 1):
                far = 3.4 + (1.6 if (i + s) % 2 else 0.8) + (0.8 if phase == 3 else 0)
                a, c = sorted((s * 3.2, s * far))
                g("sword", sx - 0.5, sy + a, sz + z, sx + 0.5, sy + c, sz + z + 3, color=HOT if i % 3 == 0 else GLOW)
        n = 7 if phase == 2 else 12                                         # lascas do Vazio girando em volta
        for i in range(n):
            a = 2 * math.pi * i / n
            x, z, y = math.cos(a) * 23, math.sin(a) * 23, 24 + 14 * math.sin(i * 2.4)
            out["shards"].append(b(x - 1, y - 2, z - 1, x + 1, y + 2, z + 1, GLOW if i % 2 else VOID, rot(x, y, z, "z", i * 40), i % 2 == 1))
    return out


def posed(phase=1, pose=None, at=(0, 0, 0), yaw=0):
    """Aplica a pose: {parte: (rx, ry, rz)} em graus; cada junta herda o giro de quem a segura."""
    pose = pose or {}
    mats = {}

    def chain(name):
        if name not in mats:
            m = k.mat_mul(k.mat_mul(k.rz(pose.get(name, (0, 0, 0))[2]), k.ry(pose.get(name, (0, 0, 0))[1])), k.rx(pose.get(name, (0, 0, 0))[0]))
            mats[name] = m
        steps, n = [], name
        while n:
            if n not in mats:
                chain(n)
            steps.append((mats[n], JOINTS[n][0]))
            n = JOINTS[n][1]
        return steps

    els, face = [], k.ry(yaw)
    for name, boxes in parts(phase).items():
        steps = chain(name)

        def fn(p):
            for m, o in steps:
                q = k.apply(m, [p[i] - o[i] for i in range(3)])
                p = [q[i] + o[i] for i in range(3)]
            p = k.apply(face, [p[i] + (pose.get("root") or (0, 0, 0))[i] for i in range(3)])
            return tuple(p[i] + at[i] for i in range(3))
        els += [k.moved(e, fn) for e in boxes]
    return els


GUARD = {"torso": (-4, 14, 0), "head": (4, -10, 0), "arm_r": (24, 0, 22), "fore_r": (40, 0, 0), "sword": (14, 0, 12),
         "arm_l": (18, 0, -12), "fore_l": (35, 0, 0), "leg_r": (-12, 0, 3), "leg_l": (16, 0, -3), "shin_l": (-14, 0, 0), "shin_r": (-4, 0, 0),
         "cape": (8, 0, 0)}
THRONE = {"root": (0, -5, 0), "torso": (-8, 0, 0), "head": (-22, 0, 0), "leg_r": (76, 0, 4), "leg_l": (76, 0, -4), "shin_r": (-76, 0, 0),
          "shin_l": (-76, 0, 0), "arm_l": (20, 0, -8), "fore_l": (60, 0, 0), "arm_r": (30, 0, 10), "fore_r": (52, 0, 0), "sword": (-164, 0, 0)}
RISE = {"root": (0, -3, 0), "torso": (-26, 0, 0), "head": (14, 0, 0), "leg_r": (48, 0, 4), "leg_l": (58, 0, -4), "shin_r": (-52, 0, 0),
        "shin_l": (-64, 0, 0), "arm_l": (24, 0, -14), "fore_l": (30, 0, 0), "arm_r": (40, 0, 10), "fore_r": (26, 0, 0), "sword": (-140, 0, 0)}
SLASH = {"hips": (0, 0, 0), "torso": (-10, 52, 0), "head": (6, -40, 0), "arm_r": (78, -30, 40), "fore_r": (18, 0, 0), "sword": (8, 0, 0),
         "arm_l": (-24, 0, -24), "fore_l": (26, 0, 0), "leg_r": (-22, 0, 4), "leg_l": (28, 0, -4), "shin_l": (-26, 0, 0), "shin_r": (-10, 0, 0),
         "cape": (26, 0, 8)}
SMASH = {"torso": (10, 0, 0), "head": (-10, 0, 0), "arm_r": (150, 0, -12), "fore_r": (30, 0, 0), "sword": (40, 0, 0),
         "arm_l": (140, 0, 20), "fore_l": (36, 0, 0), "leg_r": (-14, 0, 4), "leg_l": (14, 0, -4), "shin_l": (-10, 0, 0), "shin_r": (-6, 0, 0),
         "cape": (18, 0, 0)}
CUT = {"torso": (4, -12, 0), "head": (-4, 10, 0), "arm_r": (168, 0, -6), "fore_r": (4, 0, 0), "sword": (-80, 0, 0),
       "arm_l": (60, 0, -42), "fore_l": (30, 0, 0), "leg_r": (-10, 0, 5), "leg_l": (12, 0, -5), "shin_l": (-8, 0, 0), "cape": (30, 0, 0)}


SLASH_HIT = {"torso": (-14, -50, 0), "head": (6, 38, 0), "arm_r": (74, 34, -14), "fore_r": (10, 0, 0), "sword": (-62, 0, 70),
             "arm_l": (-30, 0, -30), "fore_l": (20, 0, 0), "leg_r": (26, 0, 4), "leg_l": (-24, 0, -4), "shin_r": (-26, 0, 0), "shin_l": (-8, 0, 0),
             "cape": (30, 0, -10)}
LUNGE_WIND = {"root": (0, -2, 2), "torso": (-16, 34, 0), "head": (10, -30, 0), "arm_r": (-38, 0, 16), "fore_r": (84, 0, 0), "sword": (-46, -30, 0),
              "arm_l": (64, 0, -10), "fore_l": (24, 0, 0), "leg_r": (30, 0, 4), "leg_l": (-26, 0, -4), "shin_r": (-34, 0, 0), "shin_l": (-18, 0, 0),
              "cape": (10, 0, 0)}
LUNGE_HIT = {"root": (0, -4, -3), "torso": (-30, -26, 0), "head": (26, 24, 0), "arm_r": (96, 20, 0), "fore_r": (6, 0, 0), "sword": (-72, 0, 0),
             "arm_l": (-46, 0, -20), "fore_l": (14, 0, 0), "leg_r": (-34, 0, 4), "leg_l": (46, 0, -4), "shin_r": (-20, 0, 0), "shin_l": (-34, 0, 0),
             "cape": (58, 0, 0)}
SMASH_HIT = {"root": (0, -5, 0), "torso": (-44, 0, 0), "head": (24, 0, 0), "arm_r": (62, 0, -20), "fore_r": (16, 0, 0), "sword": (-84, 0, 0),
             "arm_l": (62, 0, 26), "fore_l": (22, 0, 0), "leg_r": (40, 0, 6), "leg_l": (-10, 0, -6), "shin_r": (-56, 0, 0), "shin_l": (-40, 0, 0),
             "cape": (40, 0, 0)}
RIFT = {"torso": (4, -24, 0), "head": (-4, 20, 0), "arm_l": (96, -10, 0), "fore_l": (8, 0, 0), "arm_r": (-14, 0, 26), "fore_r": (24, 0, 0),
        "sword": (-30, 0, 0), "leg_r": (16, 0, 4), "leg_l": (-14, 0, -4), "shin_r": (-14, 0, 0), "cape": (34, 0, 0)}
RIFT_HIT = {"torso": (-12, 20, 0), "head": (4, -16, 0), "arm_l": (40, 0, 20), "fore_l": (100, 0, 0), "arm_r": (-24, 0, 30), "fore_r": (20, 0, 0),
            "sword": (-30, 0, 0), "leg_r": (-12, 0, 4), "leg_l": (18, 0, -4), "shin_l": (-14, 0, 0), "cape": (50, 0, 0)}
ROAR = {"torso": (18, 0, 0), "head": (24, 0, 0), "arm_r": (-16, 0, 56), "fore_r": (24, 0, 0), "sword": (-20, 0, 0), "arm_l": (-16, 0, -56),
        "fore_l": (24, 0, 0), "leg_r": (-8, 0, 8), "leg_l": (-8, 0, -8), "cape": (44, 0, 0)}
KNEEL = {"root": (0, -10, 0), "torso": (-28, 0, 0), "head": (-26, 0, 0), "arm_r": (56, 0, 4), "fore_r": (30, 0, 0), "sword": (-168, 0, 0),
         "arm_l": (24, 0, -6), "fore_l": (10, 0, 0), "leg_r": (84, 0, 4), "leg_l": (6, 0, -4), "shin_r": (-84, 0, 0), "shin_l": (-88, 0, 0),
         "cape": (6, 0, 0)}

# quadros: (tick, pose). Os tempos batem com KnightAttack.java; entre dois quadros o jogo interpola os ângulos
ANIMS = {
    "SLEEP": [(0, THRONE)],
    "WAKE": [(0, THRONE), (28, THRONE), (44, RISE), (80, GUARD)],
    "GUARD": [(0, GUARD)],
    "CHANGE": [(0, GUARD), (8, ROAR), (32, ROAR), (40, GUARD)],
    "DEATH": [(0, GUARD), (14, KNEEL), (50, KNEEL)],
    "SLASH": [(0, GUARD), (9, SLASH), (13, SLASH), (16, SLASH_HIT), (21, SLASH_HIT), (30, GUARD)],
    "LUNGE": [(0, GUARD), (12, LUNGE_WIND), (18, LUNGE_WIND), (20, LUNGE_HIT), (28, LUNGE_HIT), (44, GUARD)],
    "SLAM": [(0, GUARD), (12, SMASH), (17, SMASH), (20, SMASH_HIT), (60, SMASH_HIT), (66, GUARD)],
    "STEP": [(0, GUARD), (8, SLASH), (18, SLASH), (21, SLASH_HIT), (26, SLASH_HIT), (36, GUARD)],
    "BLADES": [(0, GUARD), (10, SLASH), (15, SLASH), (18, SLASH_HIT), (24, SLASH_HIT), (34, GUARD)],
    "RIFT": [(0, GUARD), (10, RIFT), (47, RIFT), (51, RIFT_HIT), (57, RIFT_HIT), (64, GUARD)],
    "MAGIC_CUT": [(0, GUARD), (14, CUT), (27, CUT), (31, SMASH_HIT), (38, SMASH_HIT), (46, GUARD)],
    "RAIN": [(0, GUARD), (10, CUT), (26, CUT), (40, GUARD)],
}
OUT = "src/main/resources/assets/chrono_bubble/"
SIZE = 256


def mc_rot(v):
    """Ângulos daqui (y para cima, direita em +x) para os do modelo do jogo (y para baixo, direita em -x)."""
    return [-v[0], -v[1], v[2]]


def pack(joints, boxes, size, seed):
    """As partes no formato que o jogo lê (BoxModels.java), com as caixas já na textura: (grupos, cor, só o que brilha)."""
    import random
    base, lit = Image.new("RGBA", (size, size)), Image.new("RGBA", (size, size), (0, 0, 0, 0))
    rnd, todo, groups = random.Random(seed), [], []
    for name, (pivot, parent) in joints.items():
        up = joints[parent][0] if parent else (0, 24, 0)
        g = {"name": name, "parent": parent, "pivot": [-(pivot[0] - up[0]), -(pivot[1] - up[1]), pivot[2] - up[2]], "boxes": []}
        groups.append(g)
        for e in boxes[name]:
            r = e.get("rotation")
            o = r["origin"] if r else pivot
            f, t = e["from"], e["to"]
            dim = [round(t[i] - f[i], 3) for i in range(3)]
            j = {"from": [round(-(t[0] - o[0]), 3), round(-(t[1] - o[1]), 3), round(f[2] - o[2], 3)], "size": dim}
            if r:
                j["pivot"] = [round(-(o[0] - pivot[0]), 3), round(-(o[1] - pivot[1]), 3), round(o[2] - pivot[2], 3)]
                j["rot"] = mc_rot([r["angle"] if a == r["axis"] else 0 for a in "xyz"])
            g["boxes"].append(j)
            todo.append((j, e))
    x = y = row = 0
    for j, e in sorted(todo, key=lambda q: -math.ceil(q[0]["size"][1] + q[0]["size"][2])):       # em prateleiras
        w, h, d = j["size"]
        W, H = math.ceil(2 * (w + d)) + 1, math.ceil(h + d) + 1
        if x + W > size:
            x, y, row = 0, y + row, 0
        assert y + H <= size, "textura cheia"
        j["uv"] = [x, y]
        paint(base, lit, x, y, w, h, d, e["__color"], e["__emit"], rnd)
        x, row = x + W, max(row, H)
    return groups, base, lit


def export():
    """Escreve o modelo das três fases, as animações e duas texturas por fase (a cor e só o que brilha)."""
    import json
    out = {"texture_size": SIZE, "phases": [], "anims": {
        name: [{"t": t, **{part: [round(c, 3) for c in ((-v[0], -v[1], v[2]) if part == "root" else mc_rot(v))] for part, v in pose.items()}}
               for t, pose in keys] for name, keys in ANIMS.items()}}
    for phase in (1, 2, 3):
        groups, base, lit = pack(JOINTS, parts(phase), SIZE, phase)
        out["phases"].append(groups)
        os.makedirs(OUT + "textures/entity/dungeon", exist_ok=True)
        base.save(OUT + "textures/entity/dungeon/void_knight_%d.png" % phase)
        lit.save(OUT + "textures/entity/dungeon/void_knight_%d_glow.png" % phase)
    os.makedirs(OUT + "boss", exist_ok=True)
    with open(OUT + "boss/void_knight.json", "w") as f:
        json.dump(out, f, separators=(",", ":"))
    icons()
    return out


def paint(base, lit, u, v, w, h, d, color, glow, rnd):
    """As seis faces da caixa no desenho do jogo: metal com grão e borda gasta clara; o que brilha vai nas duas texturas."""
    faces = [(u + d, v, w, d, 1.12), (u + d + w, v, w, d, 0.7), (u, v + d, d, h, 0.88), (u + d, v + d, w, h, 1.0),
             (u + d + w, v + d, d, h, 0.88), (u + 2 * d + w, v + d, w, h, 0.94)]
    for fx, fy, fw, fh, shade in faces:
        x0, y0, x1, y1 = math.floor(fx), math.floor(fy), math.ceil(fx + fw), math.ceil(fy + fh)
        for py in range(y0, y1):
            for px in range(x0, x1):
                if glow:
                    c = color
                    lit.putpixel((px, py), tuple(c) + (255,))
                else:
                    edge = (x1 - x0 > 3 and y1 - y0 > 3) and (px in (x0, x1 - 1) or py in (y0, y1 - 1))
                    m = shade * (1.28 if edge and py == y0 else 1.14 if edge else 1.0) * rnd.uniform(0.9, 1.08)
                    m *= 0.72 if not edge and rnd.random() < 0.03 else 1.0                                  # arranhões
                    c = [max(0, min(255, int(q * m))) for q in color]
                base.putpixel((px, py), tuple(c) + (255,))


def icons():
    """Ícone do efeito Magia Cortada (18x18) e o ovo do criativo (o do Cavaleiro Rúnico, mais escuro e roxo)."""
    im = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    star = [(9, y) for y in range(2, 16)] + [(x, 9) for x in range(2, 16)] + [(8, y) for y in range(5, 13)] + [(10, y) for y in range(5, 13)] \
        + [(x, 8) for x in range(5, 13)] + [(x, 10) for x in range(5, 13)]
    for x, y in star:
        im.putpixel((x, y), GLOW + (255,) if abs(x - 9) + abs(y - 9) > 2 else HOT + (255,))
    for i in range(18):                                                     # o corte
        for q in (-1, 0, 1):
            if 0 <= 17 - i + q < 18:
                im.putpixel((i, 17 - i + q), (0, 0, 0, 0) if q else (24, 10, 36, 255))
    im.save(OUT + "textures/mob_effect/magic_cut.png")
    egg = Image.open(OUT + "textures/item/runic_knight_spawn_egg.png").convert("RGBA")
    egg.putdata([(int(r * 0.55 + 18), int(g * 0.4), min(255, int(bl * 0.75 + 34)), a) if a else (0, 0, 0, 0) for r, g, bl, a in egg.getdata()])
    egg.save(OUT + "textures/item/void_knight_spawn_egg.png")


def throne():
    """O trono da arena, em tamanho real (encosto, assento e braços)."""
    return [b(-24, -6, -14, 24, 13, 26, SEAT), b(-24, 13, -2, 24, 82, 26, (48, 45, 54)), b(-24, 82, -2, 24, 90, 26, (74, 70, 80)),
            b(-34, -6, -10, -25, 30, 6, SEAT), b(25, -6, -10, 34, 30, 6, SEAT)]


def steve(dx):
    skin, shirt, pants, hair = (200, 150, 110), (60, 170, 190), (60, 60, 150), (70, 45, 30)
    return [b(dx - 4, 0, -2, dx, 12, 2, pants), b(dx, 0, -2, dx + 4, 12, 2, (50, 50, 130)), b(dx - 4, 12, -2, dx + 4, 24, 2, shirt),
            b(dx - 8, 12, -2, dx - 4, 24, 2, shirt), b(dx + 4, 12, -2, dx + 8, 24, 2, shirt), b(dx - 4, 24, -4, dx + 4, 32, 4, skin),
            b(dx - 4.1, 30, -4.1, dx + 4.1, 32.2, 4.1, hair)]


def frames(path):
    """Um quadro por pose-chave de cada animação, para conferir os movimentos."""
    shown = [(n, i, t, p) for n, keys in ANIMS.items() for i, (t, p) in enumerate(keys) if i == 0 and len(keys) == 1 or i and p is not GUARD and p is not keys[i - 1][1]]
    S, cols = 300, 6
    sheet = Image.new("RGB", (S * cols, S * math.ceil(len(shown) / cols)), (24, 22, 30))
    for q, (name, i, t, pose) in enumerate(shown):
        phase = 3 if name in ("MAGIC_CUT", "RAIN", "DEATH") else 2 if name in ("STEP", "BLADES", "RIFT", "CHANGE") else 1
        sheet.paste(k.render(posed(phase, pose), 215, -10, 0, 2.7, (S, S), "%s t=%d" % (name, t), (0, 34, 0)), (q % cols * S, q // cols * S))
    sheet.save(path)


if __name__ == "__main__":
    if sys.argv[1] == "--export":
        export()
        sys.exit()
    if sys.argv[1] == "--frames":
        frames(sys.argv[2])
        sys.exit()
    W, H, C = 620, 620, (0, 34, 0)
    views = [
        ("dormindo no trono", posed(1, THRONE, (0, 0, -8)) + throne(), 212, -10, (0, 34, 0), 5.4),
        ("fase 1: a espada (em guarda; Steve ao lado)", posed(1, GUARD) + steve(-40), 205, -8, (-8, 34, 0), 6.0),
        ("fase 1: de costas", posed(1, GUARD), 30, -8, C, 6.4),
        ("fase 2: o vazio (corte largo)", posed(2, SLASH), 200, -8, (0, 34, 0), 5.8),
        ("fase 2: golpe no chao", posed(2, SMASH), 215, -8, (0, 42, 0), 5.4),
        ("fase 3: o desespero (Corte da Magia)", posed(3, CUT), 190, -8, (0, 52, 0), 5.2),
    ]
    sheet = Image.new("RGB", (W * 3, H * 2), (24, 22, 30))
    for i, (title, els, yaw, pitch, center, px) in enumerate(views):
        sheet.paste(k.render(els, yaw, pitch, 0, px, (W, H), title, center), (i % 3 * W, i // 3 * H))
    sheet.save(sys.argv[1])
