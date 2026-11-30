"""Prévia do conjunto do Rei Mago em 3D, sem abrir o jogo.

Uso: python3 tools/models/preview_wizard_king.py saida.png [skin.png] [modelo.json textura.png]
Monta as caixas igual ao Minecraft (mesmas UVs da classe ModelPart.Cube) e desenha de frente, de lado, de costas
e andando. Com a skin, o jogador aparece por baixo da armadura.
"""
import json
import math
import sys
import numpy as np
from PIL import Image

A = "src/main/resources/assets/chrono_bubble/"
SCALE = 10


def rot(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def cube_faces(frm, size, inflate, uv, mirror):
    x0, y0, z0 = frm
    w, h, d = size
    x1, y1, z1 = x0 + w, y0 + h, z0 + d
    x0, y0, z0, x1, y1, z1 = x0 - inflate, y0 - inflate, z0 - inflate, x1 + inflate, y1 + inflate, z1 + inflate
    if mirror:
        x0, x1 = x1, x0
    t0, t1, t2, t3 = (x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)
    l0, l1, l2, l3 = (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)
    u, v = uv
    u0, u1, u2, u22, u3, u4 = u, u + d, u + d + w, u + d + 2 * w, u + 2 * d + w, u + 2 * d + 2 * w
    v0, v1, v2 = v, v + d, v + d + h
    polys = [([l1, l0, t0, t1], u1, v0, u2, v1), ([t2, t3, l3, l2], u2, v1, u22, v0), ([t0, l0, l3, t3], u0, v1, u1, v2),
             ([t1, t0, t3, t2], u1, v1, u2, v2), ([l1, t1, t2, l2], u2, v1, u3, v2), ([l0, l1, l2, l3], u3, v1, u4, v2)]
    out = []
    for verts, a0, b0, a1, b1 in polys:
        uvs = [(a1, b0), (a0, b0), (a0, b1), (a1, b1)]
        out.append((verts, uvs))
    return out


def render(parts, view_yaw, size=(34, 48)):
    W, H = size[0] * SCALE, size[1] * SCALE
    color = np.zeros((H, W, 4), np.uint8)
    color[..., :3] = (44, 48, 60)
    color[..., 3] = 255
    zbuf = np.full((H, W), np.inf)
    V = rot(0, math.radians(view_yaw), 0)
    light = np.array([0.4, -0.7, -0.6]) / np.linalg.norm([0.4, -0.7, -0.6])
    ys, xs = np.mgrid[0:H, 0:W]
    px = (xs + 0.5) / SCALE - size[0] / 2
    py = (ys + 0.5) / SCALE - 20
    for M, T, tex, faces in parts:
        tw, th = tex.shape[1], tex.shape[0]
        for verts, uvs in faces:
            P = np.array([V @ (M @ np.array(p) + T) for p in verts])
            A_, B_, D_ = P[1], P[0], P[2]
            e1, e2 = B_ - A_, D_ - A_
            n = np.cross(e1, e2)
            det = e1[0] * e2[1] - e1[1] * e2[0]
            if abs(det) < 1e-6:
                continue
            x0, x1 = int(max(0, (min(P[:, 0]) + size[0] / 2) * SCALE)), int(min(W, (max(P[:, 0]) + size[0] / 2) * SCALE + 1))
            y0, y1 = int(max(0, (min(P[:, 1]) + 20) * SCALE)), int(min(H, (max(P[:, 1]) + 20) * SCALE + 1))
            if x0 >= x1 or y0 >= y1:
                continue
            qx, qy = px[y0:y1, x0:x1] - A_[0], py[y0:y1, x0:x1] - A_[1]
            s = (qx * e2[1] - qy * e2[0]) / det
            t = (e1[0] * qy - e1[1] * qx) / det
            inside = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1)
            z = A_[2] + s * e1[2] + t * e2[2]
            (ua, va), (ub, vb), (ud, vd) = uvs[1], uvs[0], uvs[2]
            U = ua + s * (ub - ua) + t * (ud - ua)
            Vv = va + s * (vb - va) + t * (vd - va)
            ui = np.clip(np.floor(U).astype(int), 0, tw - 1)
            vi = np.clip(np.floor(Vv).astype(int), 0, th - 1)
            texel = tex[vi, ui]
            ok = inside & (texel[..., 3] > 0) & (z < zbuf[y0:y1, x0:x1])
            nn = n / (np.linalg.norm(n) + 1e-9)
            shade = 0.55 + 0.45 * abs(float(nn @ light))
            region = color[y0:y1, x0:x1]
            alpha = texel[..., 3:4] / 255.0
            mixed = texel[..., :3] * shade * alpha + region[..., :3] * (1 - alpha)
            region[ok, :3] = mixed[ok].astype(np.uint8)
            zbuf[y0:y1, x0:x1][ok] = z[ok]
    return Image.fromarray(color)


PIVOTS = {"head": (0, 0, 0), "body": (0, 0, 0), "right_arm": (-5, 2, 0), "left_arm": (5, 2, 0),
          "right_leg": (-1.9, 12, 0), "left_leg": (1.9, 12, 0)}


def build(skin, walk):
    pose = {k: (0, 0, 0) for k in PIVOTS}
    cape = 0.0
    if walk:
        pose.update(right_arm=(-0.6, 0, 0), left_arm=(0.6, 0, 0), right_leg=(0.6, 0, 0), left_leg=(-0.6, 0, 0))
        cape = 0.5
    parts = []

    def part_tf(name):
        return rot(*pose[name]), np.array(PIVOTS[name], float)

    if skin is not None:
        sk = np.array(skin)
        boxes = [("head", (-4, -8, -4), (8, 8, 8), 0, (0, 0), False), ("head", (-4, -8, -4), (8, 8, 8), 0.5, (32, 0), False),
                 ("body", (-4, 0, -2), (8, 12, 4), 0, (16, 16), False), ("body", (-4, 0, -2), (8, 12, 4), 0.25, (16, 32), False),
                 ("right_arm", (-3, -2, -2), (4, 12, 4), 0, (40, 16), False), ("right_arm", (-3, -2, -2), (4, 12, 4), 0.25, (40, 32), False),
                 ("left_arm", (-1, -2, -2), (4, 12, 4), 0, (32, 48), False), ("left_arm", (-1, -2, -2), (4, 12, 4), 0.25, (48, 48), False),
                 ("right_leg", (-2, 0, -2), (4, 12, 4), 0, (0, 16), False), ("right_leg", (-2, 0, -2), (4, 12, 4), 0.25, (0, 32), False),
                 ("left_leg", (-2, 0, -2), (4, 12, 4), 0, (16, 48), False), ("left_leg", (-2, 0, -2), (4, 12, 4), 0.25, (0, 48), False)]
        for name, frm, size, inf, uv, mir in boxes:
            R, T = part_tf(name)
            parts.append((R, T, sk, cube_faces(frm, size, inf, uv, mir)))
    model = json.load(open(MODEL))
    tex = np.array(Image.open(TEXTURE).convert("RGBA"))
    named = {}                                                            # peças com nome podem ser mães de outras
    for piece in model["pieces"].values():
        for g in piece:
            R, T = named[g["parent"]] if g["parent"] in named else part_tf(g["parent"])
            rx, ry, rz = (math.radians(a) for a in g["rotation"])
            if g.get("name") == "cape":
                rx += cape
            Rg = R @ rot(rx, ry, rz)
            Tg = T + R @ np.array(g["pivot"], float)
            if g.get("name"):
                named[g["name"]] = (Rg, Tg)
            for b in g["boxes"]:
                parts.append((Rg, Tg, tex, cube_faces(b["from"], b["size"], b["inflate"], b["uv"], b["mirror"])))
    return parts


skin = Image.open(sys.argv[2]).convert("RGBA") if len(sys.argv) > 2 else None
MODEL = sys.argv[3] if len(sys.argv) > 4 else A + "armor/wizard_king.json"
TEXTURE = sys.argv[4] if len(sys.argv) > 4 else A + "textures/entity/equipment/wizard_king_3d.png"
views = [render(build(skin, False), yaw) for yaw in (0, 60, 180)] + [render(build(skin, True), 90)]
sheet = Image.new("RGBA", (sum(v.width for v in views), views[0].height))
x = 0
for v in views:
    sheet.paste(v, (x, 0))
    x += v.width
sheet.save(sys.argv[1])
