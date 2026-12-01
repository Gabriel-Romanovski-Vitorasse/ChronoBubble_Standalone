"""Prévia do gesto de guardar a Katana de Luz (mesmas contas de SheathPose e SheathLayer).

Uso (na raiz do repositório): python3 tools/models/preview_katana_sheath.py saida.png
"""
import sys, math
sys.path.insert(0, 'tools/models')
import make_light_katana as k
from PIL import Image
GRAB, SLID, SHRINK, START = 0.4, 0.7, 0.82, -10.0
def ease(t):
    t = max(0, min(1, t)); return 4*t**3 if t < .5 else 1-(-2*t+2)**3/2
def slide(q): return START*(1-ease((q-GRAB)/(SLID-GRAB)))
def grip(s): return k.hip_map((8.0, -6.0, 8.0), s)
def aim(s):
    g = grip(s); v = [g[0]+5, g[1]-2, g[2]]; l = math.sqrt(sum(c*c for c in v))
    return math.asin(v[2]/l), math.atan2(-v[0], v[1])
def arm_angles(q):
    rest = (-math.pi/10, 0.0)
    if q < GRAB:
        t = ease(q/GRAB); g = aim(START); return tuple(rest[i]+(g[i]-rest[i])*t for i in range(2))
    if q < SLID: return aim(slide(q))
    t = ease((q-SLID)/(1-SLID)); d = aim(0); return tuple(d[i]+(rest[i]-d[i])*t for i in range(2))
def to_world(p): return (-p[0], 24.0-p[1], -p[2])
def scene(q, els, saya):
    skin, shirt, pants, hair = (200,150,110), (60,170,190), (60,60,150), (70,45,30)
    out = [k.box(-4,0,-2,0,12,2,pants), k.box(0,0,-2,4,12,2,(50,50,130)), k.box(-4,12,-2,4,24,2,shirt),
           k.box(-4,24,-4,4,32,4,skin), k.box(-4.1,30,-4.1,4.1,32.2,4.1,hair), k.moved(k.box(4,0,-2,8,12,2,shirt), to_world)]  # braço esquerdo (corpo +x)
    xr, zr = arm_angles(q)
    def armfn(p):  # p em corpo (pixels), gira em volta do ombro (-5,2,0): Rz*Rx
        x, y, z = p[0]+5, p[1]-2, p[2]
        y, z = y*math.cos(xr)-z*math.sin(xr), y*math.sin(xr)+z*math.cos(xr)
        x, y = x*math.cos(zr)-y*math.sin(zr), x*math.sin(zr)+y*math.cos(zr)
        return to_world((x-5, y+2, z))
    out.append(k.moved(k.box(-8,0,-2,-4,12,2,shirt), armfn))
    sh = max(0, 1-(q-SHRINK)/(1-SHRINK)) if q > SHRINK else 1
    def body(p, s):
        b = k.hip_map(p, s); h = k.HIP
        return to_world(tuple(h[i]+(b[i]-h[i])*sh for i in range(3)))
    for e in saya: out.append(k.moved(e, lambda p: body(p, 0)))
    if q >= GRAB:
        s = slide(q)
        for e in els: out.append(k.moved(e, lambda p, s=s: body(p, s)))
    return out
els = k.build(); saya = k.build_saya()
frames = [0.0, 0.2, 0.4, 0.55, 0.7, 0.9]
W, H = 400, 520
sheet = Image.new('RGB', (W*len(frames), H*2), (24,22,30))
for i, q in enumerate(frames):
    for j, yaw in enumerate((125, 180)):
        img = k.render(scene(q, els, saya), yaw, -12, 0, 9, (W, H), f"k = {q:.2f}" + (" (lado)" if j == 0 else " (frente)"), (0, 18, 2))
        sheet.paste(img, (i*W, j*H))
sheet.save(sys.argv[1])
