package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.ThirdTimeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.gabriel.chronobubble.client.ClientSpatialFx.CYAN;
import static com.gabriel.chronobubble.client.ClientSpatialFx.GLASS;
import static com.gabriel.chronobubble.client.ClientSpatialFx.PURPLE;
import static com.gabriel.chronobubble.client.ClientSpatialFx.VOID;
import static com.gabriel.chronobubble.client.ClientSpatialFx.WHITE;
import static com.gabriel.chronobubble.client.ClientSpatialFx.argb;

/**
 * O corpo do Terço do Céu: um gigante de vidro de uns 14 blocos (cabeça em losango, olho no peito, braços de mangueira
 * e punhos de blocos), todo em geometria. As faces são sólidas (gravam profundidade); os contornos, o olho e os brilhos
 * vão para a lista de quads translúcidos do {@link ClientSpatialFx}. Não guarda estado: {@link ClientHeavenThird} diz
 * para onde ele olha e onde está cada punho. Eixos dele: x para o lado direito, y para cima, z para a frente.
 */
final class GlassGiant {
    private static final RenderType SOLID = RenderTypes.entityCutout(ChronoBubble.id("textures/effect/white.png"));
    private static final int BODY = 0xE6F1FC, PALE = 0xCFE9FA, SHADE = 0xA3B5DC, DARK = 0x2C1A4A, INK = 0x5C68A0;
    /** Altura do olho (a mesma do núcleo no servidor) e de quanto em quanto o corpo sobe e desce. */
    static final double EYE_Y = 7.0D;

    private record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb) {
    }

    /** Um sistema de eixos local; os eixos já trazem a escala. */
    record Frame(Vec3 o, Vec3 x, Vec3 y, Vec3 z) {
        static Frame facing(Vec3 o, double yaw) {
            return new Frame(o, new Vec3(Math.cos(yaw), 0, -Math.sin(yaw)), new Vec3(0, 1, 0), new Vec3(Math.sin(yaw), 0, Math.cos(yaw)));
        }

        Vec3 at(double px, double py, double pz) {
            return o.add(dir(px, py, pz));
        }

        Vec3 dir(double px, double py, double pz) {
            return x.scale(px).add(y.scale(py)).add(z.scale(pz));
        }

        /** Uma parte chegando: menor e longe ({@code dx, dy, dz}) quando {@code away} é 1, no lugar quando é 0. */
        Frame part(double ax, double ay, double az, double dx, double dy, double dz, float away) {
            double s = 1.0D - away;
            Vec3 anchor = at(ax + dx * away, ay + dy * away, az + dz * away);
            return new Frame(anchor.subtract(dir(ax, ay, az).scale(s)), x.scale(s), y.scale(s), z.scale(s));
        }
    }

    /** Um punho no mundo: onde está, para onde soca, o "para cima" dele e se a mão está fechada (1) ou aberta (0). */
    record Hand(Vec3 pos, Vec3 dir, Vec3 up, float grip) {
    }

    private final List<Face> faces = new ArrayList<>();
    private final List<ClientSpatialFx.Quad> glow;
    private final Vec3 cam;

    GlassGiant(List<ClientSpatialFx.Quad> glow, Vec3 cam) {
        this.glow = glow;
        this.cam = cam;
    }

    // ---------------------------------------------------------------- peças

    private void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb) {
        faces.add(new Face(a, b, c, d, rgb));
    }

    /** Uma fita brilhante, um tiquinho mais perto da câmera que a face em que ela se apoia. */
    private void line(Vec3 a, Vec3 b, float width, int rgb, int alpha) {
        Vec3 lift = cam.subtract(a.add(b).scale(0.5D)).normalize().scale(0.045D);
        ClientSpatialFx.ribbon(glow, a.add(lift), b.add(lift), width, argb(alpha, rgb), cam);
    }

    private void loop(float width, int rgb, int alpha, Vec3... p) {
        for (int i = 0; i < p.length; i++) line(p[i], p[(i + 1) % p.length], width, rgb, alpha);
    }

    /** Sólido entre dois contornos de quatro pontos ({@code x, y, z} em sequência); {@code edge} 0 = sem contorno. */
    private void hull(Frame f, double[] front, double[] back, int rgb, int edge, float width) {
        Vec3[] a = points(f, front), b = points(f, back);
        face(a[0], a[1], a[2], a[3], rgb);
        face(b[0], b[1], b[2], b[3], rgb);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            face(a[i], a[j], b[j], b[i], rgb);
        }
        if (edge != 0) loop(width, edge, 235, a);
    }

    private static Vec3[] points(Frame f, double[] p) {
        Vec3[] v = new Vec3[p.length / 3];
        for (int i = 0; i < v.length; i++) v[i] = f.at(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]);
        return v;
    }

    /** Bloco com a face da frente menor (chanfrado). */
    private void block(Frame f, double x, double y, double z, double a, double b, double d, double taper, int rgb, int edge, float width) {
        double p = a * taper, q = b * taper;
        hull(f, new double[] { x - p, y - q, z + d, x + p, y - q, z + d, x + p, y + q, z + d, x - p, y + q, z + d },
                new double[] { x - a, y - b, z - d, x + a, y - b, z - d, x + a, y + b, z - d, x - a, y + b, z - d }, rgb, edge, width);
    }

    /** Losango facetado (octaedro esticado). */
    private void gem(Frame f, double x, double y, double z, double w, double h, double d, int rgb, int edge, float width) {
        Vec3 t = f.at(x, y + h, z), b = f.at(x, y - h, z), l = f.at(x - w, y, z), r = f.at(x + w, y, z);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 q = f.at(x, y, z + d * s);
            face(t, r, q, q, rgb);
            face(r, b, q, q, rgb);
            face(b, l, q, q, rgb);
            face(l, t, q, q, rgb);
        }
        if (edge != 0) loop(width, edge, 255, t, r, b, l);
    }

    /** Mangueira anelada: anéis grossos claros e finos escuros ao longo de uma curva de quatro pontos. */
    private void tube(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, double r, int n) {
        Vec3 a = p0;
        for (int i = 0; i < n; i++) {
            Vec3 b = bezier(p0, p1, p2, p3, (i + 1) / (double) n), d = b.subtract(a);
            Vec3 u = d.cross(new Vec3(0.13D, 0.3D, 1.0D)).normalize(), v = d.normalize().cross(u);
            boolean thick = i % 2 == 0;
            double q = thick ? r : r * 0.72D;
            Vec3[] ra = new Vec3[6], rb = new Vec3[6];
            for (int j = 0; j < 6; j++) {
                double t = j * Math.PI / 3;
                ra[j] = a.add(u.scale(Math.cos(t) * q)).add(v.scale(Math.sin(t) * q));
                rb[j] = ra[j].add(d);
            }
            for (int j = 0; j < 6; j++) face(ra[j], ra[(j + 1) % 6], rb[(j + 1) % 6], rb[j], thick ? BODY : DARK);
            if (thick) {
                for (Vec3[] cap : new Vec3[][] { ra, rb }) {
                    face(cap[0], cap[1], cap[2], cap[3], SHADE);
                    face(cap[3], cap[4], cap[5], cap[0], SHADE);
                }
            }
            a = b;
        }
    }

    private static Vec3 bezier(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double t) {
        double s = 1.0D - t;
        return a.scale(s * s * s).add(b.scale(3 * s * s * t)).add(c.scale(3 * s * t * t)).add(d.scale(t * t * t));
    }

    private static final double[] KNUCKLE = { 0.02D, 0.13D, 0.09D, -0.05D };

    /** O punho: palma, quatro dedos de três blocos, polegar e a pulseira com dentes, com o vazio dentro. */
    private void fist(Frame f, int side, float grip) {
        double k = 1.0D - grip;
        block(f, 0, 0, 0, 1.05D, 0.85D, 0.75D, 0.82D, BODY, INK, 0.04F);
        for (int i = 0; i < 4; i++) {
            double x = (-0.87D + i * 0.58D) * (1.0D + 0.12D * k), up = KNUCKLE[i];
            block(f, x, 0.62D + up + 0.35D * k, 0.95D + 0.15D * k, 0.25D, 0.33D, 0.42D, 0.74D, BODY, INK, 0.04F);
            block(f, x, 0.05D + up + 1.15D * k, 1.42D + 0.1D * k, 0.24D, 0.31D, 0.30D, 0.72D, PALE, INK, 0.04F);
            block(f, x, -0.50D + up + 2.1D * k, 1.18D + 0.2D * k, 0.23D, 0.24D, 0.32D, 0.82D, BODY, INK, 0.04F);
        }
        block(f, side * -0.98D, -0.32D, 0.85D, 0.26D, 0.27D, 0.62D, 0.82D, BODY, INK, 0.04F);
        block(f, side * -0.72D, -0.58D, 1.42D, 0.34D, 0.23D, 0.24D, 0.82D, BODY, INK, 0.04F);
        int n = 14;
        double o = 1.38D, q = 1.05D, z0 = -0.95D, z1 = -0.55D;
        Vec3 heart = f.at(0, 0, z1 - 0.02D);
        for (int i = 0; i < n; i++) {
            double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n, am = (a0 + a1) / 2;
            double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
            face(f.at(c0 * o, s0 * o, z0), f.at(c1 * o, s1 * o, z0), f.at(c1 * o, s1 * o, z1), f.at(c0 * o, s0 * o, z1), BODY);
            face(f.at(c0 * o, s0 * o, z1), f.at(c1 * o, s1 * o, z1), f.at(c1 * q, s1 * q, z1), f.at(c0 * q, s0 * q, z1), BODY);
            face(f.at(c0 * o, s0 * o, z0), f.at(c1 * o, s1 * o, z0), f.at(c1 * q, s1 * q, z0), f.at(c0 * q, s0 * q, z0), SHADE);
            face(f.at(c0 * q, s0 * q, z1 - 0.02D), f.at(c1 * q, s1 * q, z1 - 0.02D), heart, heart, VOID);
            line(f.at(c0 * q, s0 * q, z1), f.at(c1 * q, s1 * q, z1), 0.07F, PURPLE, 255);
            if (i % 2 == 0) {
                double cm = Math.cos(am), sm = Math.sin(am);
                Frame g = new Frame(f.at(cm * 1.55D, sm * 1.55D, -0.75D), f.dir(-sm, cm, 0), f.dir(cm, sm, 0), f.z);
                block(g, 0, 0, 0, 0.2D, 0.24D, 0.19D, 0.95D, BODY, CYAN, 0.03F);
            }
        }
    }

    // ---------------------------------------------------------------- o gigante

    /** O punho em repouso: ao lado do corpo, um pouco à frente. */
    static Hand rest(Frame f, int side, float age) {
        Vec3 dir = f.z.scale(0.92D).add(f.x.scale(side * -0.30D)).add(f.y.scale(-0.22D)).normalize();
        return new Hand(f.at(side * 5.1D, 4.1D + 0.15D * Math.sin(age * 0.08D + side), 2.1D), dir, f.y, 1.0F);
    }

    /** O sistema de eixos do corpo, flutuando devagar. */
    static Frame body(Vec3 center, double yaw, float age) {
        return Frame.facing(center.add(0, 0.12D * Math.sin(age * 0.08D), 0), yaw);
    }

    /**
     * Desenha o corpo. {@code built} é o tempo da montagem em ticks ({@link ThirdTimeline#away}): anda para trás quando ele
     * se desfaz. {@code lookX, lookY} (-1 a 1) movem a pupila; {@code swell} (0 a 1) incha o olho no Apagar o Mundo.
     */
    void draw(Frame f, float age, float built, double lookX, double lookY, Hand right, Hand left, float swell) {
        head(f.part(0, 11.1D, 0, 0, 5, 0, ThirdTimeline.away(built, 0.45F)), age);
        torso(f, ThirdTimeline.away(built, 0.25F));
        spike(f.part(0, 3, 0.5D, 0, -4, 0, ThirdTimeline.away(built, 0.0F)));
        eye(f.part(0, EYE_Y, 1, 0, 0, 5, ThirdTimeline.away(built, 0.6F)), age, lookX, lookY, swell);
        float arms = ThirdTimeline.away(built, 0.3F);
        arm(f, 1, right, arms);
        arm(f, -1, left, arms);
    }

    private static boolean gone(Frame f) {
        return f.y.lengthSqr() < 0.0025D;
    }

    private void head(Frame f, float age) {
        if (gone(f)) return;
        double y = 11.1D;
        gem(f, 0, y, -0.1D, 2.7D, 2.2D, 1.1D, BODY, CYAN, 0.07F);
        double[][] layers = { { 1.98D, 1.62D, 0.58D }, { 1.58D, 1.3D, 0.72D }, { 1.16D, 0.97D, 0.84D }, { 0.86D, 0.72D, 0.94D }, { 0.5D, 0.46D, 1.04D } };
        int[] colors = { DARK, BODY, PURPLE, VOID, GLASS };
        for (int i = 0; i < 5; i++) {                                     // as camadas afundando até o cristal
            double w = layers[i][0], h = layers[i][1], z = layers[i][2], c = y + 0.16D + i * 0.05D;
            Vec3 t = f.at(0, c + h, z), r = f.at(w, c, z), b = f.at(0, c - h, z), l = f.at(-w, c, z);
            face(b, r, t, l, colors[i]);
            loop(0.04F, i % 2 == 0 ? CYAN : WHITE, 230, t, r, b, l);
            if (i == 2 || i == 4) {
                Vec3 up = f.z.scale(0.02D);
                ClientSpatialFx.add(glow, t.add(up), r.add(up), b.add(up), l.add(up), argb(170, colors[i]), cam);
            }
        }
        block(f, 0, y + 2.32D, -0.1D, 0.32D, 0.16D, 0.32D, 0.82D, BODY, CYAN, 0.035F);
        gem(f, 0, y + 2.88D, -0.1D, 0.34D, 0.46D, 0.34D, PALE, WHITE, 0.03F);
        for (int i = 0; i < 8; i++) {                                     // a coroa de cubos, girando em volta da cabeça
            double a = age * 0.03D + i * Math.PI / 4;
            Vec3 at = f.at(2.9D * Math.cos(a), y + 1.9D + 0.25D * Math.sin(a * 2 + age * 0.05D), 2.9D * Math.sin(a) - 0.3D);
            ClientSpatialFx.cube(glow, at, (float) (0.24D * f.y.length()), (float) a + age * 0.05F, 0, argb(130, GLASS), argb(230, WHITE), cam);
        }
    }

    private void torso(Frame whole, float away) {
        Frame f = whole.part(0, 7, 0, 0, 0, -5, away);
        if (gone(f)) return;
        hull(f, new double[] { -1.5D, 9.4D, 0.25D, 1.5D, 9.4D, 0.25D, 1.1D, 5.2D, 0.45D, -1.1D, 5.2D, 0.45D },
                new double[] { -1.8D, 9.4D, -0.9D, 1.8D, 9.4D, -0.9D, 1.3D, 5.0D, -0.8D, -1.3D, 5.0D, -0.8D }, DARK, PURPLE, 0.04F);
        for (int s = -1; s <= 1; s += 2) {
            Frame p = whole.part(s * 2, 5, 0, s * 4, 0, 0, away);
            hull(p, m(s, 1.35, 9.5, .5, 2.7, 9.0, .2, 2.35, 6.6, .35, 1.55, 7.7, .6), m(s, 1.35, 9.5, -.8, 2.9, 9.1, -.9, 2.5, 6.4, -.7, 1.55, 7.7, -.6), BODY, CYAN, 0.045F);
            hull(p, m(s, 1.75, 6.5, .55, 2.45, 6.6, .3, 3.1, 1.9, .1, 2.45, 1.5, .3), m(s, 1.75, 6.5, .1, 2.45, 6.6, -.1, 3.1, 1.9, -.2, 2.45, 1.5, -.1), BODY, CYAN, 0.045F);
            hull(p, m(s, 1.05, 6.0, .75, 1.65, 6.4, .6, 1.95, 3.6, .55, 1.15, 4.3, .75), m(s, 1.05, 6.0, .2, 1.65, 6.4, .1, 1.95, 3.6, .1, 1.15, 4.3, .2), PALE, CYAN, 0.045F);
            hull(p, m(s, .35, 5.2, .1, 1.9, 5.6, -.1, 2.55, .95, -.5, 1.0, 2.0, -.1), m(s, .35, 5.2, -.5, 1.9, 5.6, -.7, 2.6, 1.0, -.9, 1.0, 2.0, -.6), DARK, PURPLE, 0.05F);
            Frame h = whole.part(s * 3.75D, 8.7D, 0, s * 6, 1, 0, away);
            gem(h, s * 3.75D, 8.7D, -0.3D, 1.35D, 1.25D, 1.2D, BODY, CYAN, 0.05F);
            gem(h, s * 4.0D, 10.9D, -0.7D, 0.38D, 1.05D, 0.38D, PALE, WHITE, 0.035F);
            horn(h, s);
        }
    }

    /** Os pontos, espelhados no lado {@code s}. */
    private static double[] m(int s, double... p) {
        for (int i = 0; i < p.length; i += 3) p[i] *= s;
        return p;
    }

    /** O chifre liso do ombro, curvando para fora e para cima. */
    private void horn(Frame f, int s) {
        Vec3 p0 = f.at(s * 3.45D, 9.2D, -0.3D), p1 = f.at(s * 2.65D, 10.6D, -0.4D), p2 = f.at(s * 4.95D, 11.4D, -0.5D), p3 = f.at(s * 4.65D, 13.2D, -0.6D);
        Vec3[] prev = null;
        for (int i = 0; i <= 7; i++) {
            Vec3 c = bezier(p0, p1, p2, p3, i / 7.0D), x = f.x.scale(0.46D - i * 0.035D), z = f.z.scale(0.22D);
            Vec3[] q = { c.add(x).add(z), c.subtract(x).add(z), c.subtract(x).subtract(z), c.add(x).subtract(z) };
            if (prev != null) for (int j = 0; j < 4; j++) face(prev[j], prev[(j + 1) % 4], q[(j + 1) % 4], q[j], BODY);
            prev = q;
        }
        face(prev[0], prev[1], prev[2], prev[3], BODY);
    }

    /** A ponta branca do meio, com o laço de vazio em cima. */
    private void spike(Frame f) {
        if (gone(f)) return;
        Vec3 top = f.at(0, 5.3D, 1.05D), l = f.at(-0.95D, 4.9D, 0.5D), r = f.at(0.95D, 4.9D, 0.5D), tip = f.at(0, 0.8D, 0.45D), back = f.at(0, 4.9D, 0.0D);
        face(top, tip, r, r, BODY);
        face(l, tip, top, top, BODY);
        face(l, back, tip, tip, SHADE);
        face(r, tip, back, back, SHADE);
        loop(0.05F, CYAN, 235, l, top, r, tip);
        line(top, tip, 0.04F, WHITE, 255);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 a = f.at(s * 0.75D, 5.1D, 0.85D);
            face(f.at(0, 5.55D, 1.0D), a, f.at(s * 0.75D, 6.05D, 0.85D), a, VOID);
        }
    }

    /** O losango atravessado no peito e o olho dentro dele. */
    private void eye(Frame f, float age, double lookX, double lookY, float swell) {
        if (gone(f)) return;
        double y = EYE_Y;
        Vec3[] out = points(f, new double[] { 0, y + 1.18D, 1.0D, 3.35D, y, 0.45D, 0, y - 1.18D, 1.0D, -3.35D, y, 0.45D });
        Vec3[] in = points(f, new double[] { 0, y + 0.8D, 1.12D, 2.35D, y, 0.75D, 0, y - 0.8D, 1.12D, -2.35D, y, 0.75D });
        Vec3 depth = f.z.scale(-0.75D);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            face(out[j], out[i], in[i], in[j], BODY);
            face(out[i], out[j], out[j].add(depth), out[i].add(depth), BODY);
        }
        face(in[0], in[2], in[1], in[1], VOID);
        face(in[0], in[3], in[2], in[2], VOID);
        loop(0.06F, CYAN, 235, out);
        loop(0.06F, PURPLE, 255, in);
        for (int s = -1; s <= 1; s += 2) line(f.at(s, y, 1.1D), f.at(s * 2.1D, y, 0.85D), 0.05F, PURPLE, 255);
        Vec3 c = f.at(lookX * 0.55D, y + lookY * 0.22D, 1.35D);
        float r = (float) ((0.74D + 0.05D * Math.sin(age * 0.2D) + 0.3D * swell) * f.y.length());
        ClientSpatialFx.disc(glow, c, r * 1.1F, argb(255, WHITE), cam, 0.05D);
        ClientSpatialFx.disc(glow, c, r * 0.95F, argb(255, PURPLE), cam, 0.12D);
        ClientSpatialFx.disc(glow, c, r * 0.6F, argb(255, VOID), cam, 0.2D);
        ClientSpatialFx.disc(glow, c.add(f.dir(lookX * 0.16D, lookY * 0.16D, 0)), r * 0.2F, argb(255, WHITE), cam, 0.3D);
    }

    private static final double[][] HOSES = { { 1.9D, 5.6D, 0.34D }, { 3.1D, 3.6D, 0.32D }, { 0.7D, 1.6D, 0.28D } };

    /** Três mangueiras do ombro, para cima e para trás, até a pulseira; e o punho. */
    private void arm(Frame f, int side, Hand hand, float away) {
        double size = 1.0D - away;
        if (size < 0.05D) return;
        Vec3 far = f.x.scale(side * 6.0D * away), d = hand.dir, pos = hand.pos.add(far);
        Vec3 up = hand.up.subtract(d.scale(hand.up.dot(d))).normalize();
        Frame h = new Frame(pos, up.cross(d).scale(size), up.scale(size), d.scale(size));
        Vec3 shoulder = f.at(side * 3.9D, 8.6D, -0.5D).add(far), back = pos.subtract(d.scale(size));
        double reach = back.distanceTo(shoulder);
        int n = (int) Math.max(18, Math.min(38, reach * 4.0D));
        if (cam.distanceToSqr(pos) > 48.0D * 48.0D) n /= 2;
        for (int j = 0; j < 3; j++) {
            double[] q = HOSES[j];
            Vec3 end = back.add(h.x.scale(0.45D * (j - 1))).add(h.y.scale(j == 1 ? 0.3D : -0.15D));
            tube(shoulder.add(f.x.scale(side * 0.25D * j)), shoulder.add(f.dir(side * q[0], q[1], -0.5D)),
                    back.add(f.dir(side * q[0] * 0.7D, 1.2D, 0)).subtract(d.scale(1.6D)), end, q[2] * size, n | 1);
        }
        fist(h, side, hand.grip);
    }

    // ---------------------------------------------------------------- envio

    /** As faces sólidas, iluminadas pela direção de cada uma (sem depender da luz do lugar nem da hora). */
    void submit(PoseStack stack, SubmitNodeCollector out) {
        if (faces.isEmpty()) return;
        out.submitCustomGeometry(stack, SOLID, (pose, buf) -> {
            for (Face q : faces) {
                Vec3 n = q.b.subtract(q.a).cross(q.c.subtract(q.a)).normalize();
                boolean behind = n.dot(cam.subtract(q.a)) < 0;             // sempre de frente para a câmera: o jogo escurece as costas
                int rgb = shade(q.rgb, behind ? n.scale(-1) : n);
                v(buf, pose, behind ? q.d : q.a, rgb);
                v(buf, pose, behind ? q.c : q.b, rgb);
                v(buf, pose, behind ? q.b : q.c, rgb);
                v(buf, pose, behind ? q.a : q.d, rgb);
            }
        });
    }

    /** Vidro claro: a sombra é azulada, não cinza (a normal enviada aponta para cima, para o jogo não escurecer de novo). */
    private static int shade(int rgb, Vec3 n) {
        double k = 0.76D + 0.15D * n.y + 0.13D * n.x + 0.08D * n.z;
        double r = (rgb >> 16 & 255) * Math.min(1.0D, k - 0.03D), g = (rgb >> 8 & 255) * Math.min(1.0D, k), b = (rgb & 255) * Math.min(1.0D, k + 0.12D);
        return (int) r << 16 | (int) g << 8 | (int) b;
    }

    private void v(VertexConsumer buf, PoseStack.Pose pose, Vec3 p, int rgb) {
        buf.addVertex(pose, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).setColor(0xFF000000 | rgb).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
