package com.gabriel.chronobubble.client;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.gabriel.chronobubble.client.ClientSpatialFx.argb;
import static com.gabriel.chronobubble.client.ClientSpatialFx.basis;

/**
 * As peças do desenho do Relâmpago: linha de raio (borda azul, corpo ciano, miolo branco), raio com galhos, círculo de
 * runas, esfera, pontas e nuvem em blocos. O que passa colado na câmera vai sumindo, para não tapar a visão.
 */
final class LightningBrush {
    static final int CORE = 0xF4FDFF, ICE = 0x80E2FF, BLUE = 0x3496FF, DEEP = 0x1C46D6, SPARK = 0xFFF496;
    static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);
    private static final int[] TONES = { DEEP, BLUE, ICE, CORE };
    private static final double[] WIDE = { 3.4D, 2.1D, 1.35D, 0.7D };
    private static final float[] CLEAR = { 0.30F, 0.62F, 0.85F, 1.0F };
    private static final double[] ORB_WIDE = { 1.5D, 1.18D, 0.92D, 0.62D };
    private static final float[] ORB_CLEAR = { 0.16F, 0.32F, 0.6F, 1.0F };

    final List<ClientSpatialFx.Quad> quads = new ArrayList<>();
    final Vec3 cam;
    private final ClientManaCircles.Pen pen;

    LightningBrush(Vec3 cam) {
        this.cam = cam;
        this.pen = new ClientManaCircles.Pen(quads, cam);
    }

    static float clamp(double v) {
        return (float) Math.max(0.0D, Math.min(1.0D, v));
    }

    static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return a.add(b.subtract(a).scale(k));
    }

    static Vec3 random(Random r) {
        return new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
    }

    static double between(Random r, double a, double b) {
        return a + (b - a) * r.nextDouble();
    }

    /** Quanto se vê do que está em {@code p}: some a menos de meio bloco da câmera. */
    private float near(Vec3 p) {
        return clamp((p.distanceTo(cam) - 0.45D) / 1.1D);
    }

    /** A menos de 4 blocos da câmera as linhas afinam: o raio que sai da própria mão não toma a tela. */
    private double slim(Vec3 p) {
        return Math.max(0.2D, Math.min(1.0D, p.distanceTo(cam) / 4.0D));
    }

    /** Um trecho reto, com largura diferente em cada ponta; {@code layer} põe as camadas claras à frente das escuras. */
    void line(Vec3 a, Vec3 b, double w0, double w1, int rgb, float al, int layer) {
        Vec3 mid = a.add(b).scale(0.5D), side = b.subtract(a).cross(mid.subtract(cam));
        int alpha = (int) (255 * clamp(al) * near(mid));
        if (alpha < 3 || side.lengthSqr() < 1.0E-10D) return;
        side = side.normalize();
        w0 *= slim(a);
        w1 *= slim(b);
        Vec3 lift = cam.subtract(mid).scale(0.004D * layer);
        a = a.add(lift);
        b = b.add(lift);
        ClientSpatialFx.add(quads, a.add(side.scale(w0 / 2)), b.add(side.scale(w1 / 2)), b.subtract(side.scale(w1 / 2)), a.subtract(side.scale(w0 / 2)),
                argb(alpha, rgb), mid.distanceToSqr(cam) - layer * 0.02D, cam);
    }

    /** Uma linha de raio pelos pontos; {@code taper}: afina até virar ponta. */
    void strand(List<Vec3> p, double w, float al, boolean taper) {
        int n = p.size() - 1;
        for (int m = 0; m < 4; m++) {
            for (int i = 0; i < n; i++) {
                double k0 = taper ? 1 - 0.8D * i / n : 1, k1 = taper ? 1 - 0.8D * (i + 1) / n : 1;
                Vec3 d = p.get(i + 1).subtract(p.get(i));
                double len = d.length();
                if (len < 1.0E-5D) continue;
                Vec3 over = d.scale(w * WIDE[m] * 0.12D / len);
                line(p.get(i).subtract(over), p.get(i + 1).add(over), w * WIDE[m] * k0, w * WIDE[m] * k1, TONES[m], CLEAR[m] * al, m);
            }
        }
    }

    /** Zigue-zague de ângulos secos entre {@code a} e {@code b}. */
    static List<Vec3> path(Vec3 a, Vec3 b, double amp, int n, Random r) {
        Vec3 d = b.subtract(a);
        Vec3[] uv = basis(d.lengthSqr() < 1.0E-8D ? Y : d);
        List<Vec3> p = new ArrayList<>();
        p.add(a);
        for (int i = 1; i < n; i++)
            p.add(a.add(d.scale((i + between(r, -0.3D, 0.3D)) / n)).add(uv[0].scale(between(r, -amp, amp))).add(uv[1].scale(between(r, -amp, amp))));
        p.add(b);
        return p;
    }

    /** O raio, com galhos afiados saindo dos cantos do zigue-zague. */
    void bolt(Vec3 a, Vec3 b, double w, long seed, double amp, int twigs, float al) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1.0E-6D) return;
        Random r = new Random(seed * 7919L);
        int n = Math.max(3, Math.min(28, (int) (d.length() * 1.1D)));
        List<Vec3> p = path(a, b, amp, n, r);
        Vec3 dir = d.normalize();
        for (int k = 0; k < twigs; k++) {
            Vec3 from = p.get(1 + r.nextInt(n - 1)), out = dir.scale(between(r, 0.3D, 1.0D)).add(random(r).scale(1.1D)).normalize();
            strand(path(from, from.add(out.scale(between(r, 0.8D, 2.0D) * amp / 0.3D)), amp * 0.45D, 3, r), w * 0.5D, al * 0.9F, true);
        }
        strand(p, w, al, false);
    }

    /** Pontas afiadas estourando de {@code c}; {@code up} de 0 (para todo lado) a 1 (só para cima). */
    void spikes(Vec3 c, double r, int n, double w, long seed, double up, float al) {
        Random q = new Random(seed * 31L + 7);
        for (int i = 0; i < n; i++) {
            Vec3 v = random(q), d = new Vec3(v.x, Math.abs(v.y) * up + v.y * (1 - up), v.z).normalize();
            strand(path(c.add(d.scale(r * 0.15D)), c.add(d.scale(r * between(q, 0.6D, 1.1D))), r * 0.07D, 3, q), w, al, true);
        }
    }

    void ring(Vec3 c, Vec3 u, Vec3 v, double r, double w, int rgb, float al, int layer) {
        int n = (int) Math.max(28, Math.min(64, r * 9.0D));
        Vec3 prev = c.add(u.scale(r));
        for (int i = 1; i <= n; i++) {
            double a = i * Math.PI * 2 / n;
            Vec3 p = c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
            line(prev, p, w, w, rgb, al, layer);
            prev = p;
        }
    }

    /** Aro de luz: azul por baixo, branco por cima. */
    void hoop(Vec3 c, Vec3 u, Vec3 v, double r, double w, float al) {
        ring(c, u, v, r, w * 2.4D, BLUE, al * 0.75F, 0);
        ring(c, u, v, r, w, CORE, al, 1);
    }

    void runes(Vec3 c, Vec3 u, Vec3 v, double r, int count, double size, double spin, float part, int seed, float al) {
        pen.color(CORE, BLUE, 255 * clamp(al));
        ClientManaCircles.circle(pen, c, u, v, r, count, size, spin, part, false, seed);
    }

    /** O círculo mágico: runas entre dois aros; {@code inner}: e um aro menor ao contrário, com a estrela de seis pontas. */
    void seal(Vec3 c, Vec3 u, Vec3 v, double r, double t, int count, float part, boolean inner, int seed, float al) {
        hoop(c, u, v, r, r * 0.028D, al * part);
        hoop(c, u, v, r * 0.74D, r * 0.02D, al * part);
        runes(c, u, v, r * 0.87D, count, r * 0.2D, t * 0.04D, part, seed, al);
        if (!inner) return;
        ring(c, u, v, r * 0.5D, r * 0.03D, ICE, al * 0.9F * part, 0);
        runes(c, u, v, r * 0.61D, 9, r * 0.16D, -t * 0.06D, part, seed + 3, al * 0.9F);
        for (int k = 0; k < 2; k++) {
            Vec3 prev = null;
            for (int j = 0; j < 4; j++) {
                double a = t * 0.03D + k * Math.PI / 3 + j * Math.PI * 2 / 3;
                Vec3 p = c.add(u.scale(Math.cos(a) * r * 0.48D)).add(v.scale(Math.sin(a) * r * 0.48D));
                if (prev != null) line(prev, p, r * 0.03D, r * 0.03D, ICE, al * 0.85F * part, 0);
                prev = p;
            }
        }
    }

    /** Disco virado para a câmera, com lados bastantes para parecer redondo de perto. */
    private void disc(Vec3 c, double r, int rgb, float al, int layer) {
        Vec3 to = cam.subtract(c);
        if (to.lengthSqr() < 1.0E-6D) return;
        Vec3[] uv = basis(to);
        int n = (int) Math.max(12, Math.min(48, 16 + r * 20));
        Vec3 prev = c.add(uv[0].scale(r));
        for (int i = 1; i <= n; i++) {
            double a = i * Math.PI * 2 / n;
            Vec3 p = c.add(uv[0].scale(Math.cos(a) * r)).add(uv[1].scale(Math.sin(a) * r));
            face(c, prev, p, p, rgb, al, layer * 2);
            prev = p;
        }
    }

    /** Bola de luz: do azul por fora ao branco no meio. */
    void halo(Vec3 c, double r, float al) {
        float clear = al * near(c);
        for (int i = 0; i < 4; i++) disc(c, r * ORB_WIDE[i], TONES[i], ORB_CLEAR[i] * clear, i);
    }

    /** Esfera de raios: a bola de luz com arcos passando por fora. */
    void orb(Vec3 c, double r, int arcs, long seed, float al) {
        halo(c, r, al);
        Random q = new Random(seed * 131L);
        for (int k = 0; k < arcs; k++) {
            Vec3 a = random(q), b = random(q);
            List<Vec3> p = new ArrayList<>();
            for (int j = 0; j < 7; j++) p.add(c.add(lerp(a, b, j / 6.0D).normalize().scale(r * between(q, 1.0D, 1.22D))));
            strand(p, r * 0.055D, al, true);
        }
    }

    /** Nuvens de tempestade em blocos, girando em volta de {@code c}; {@code lit}: acesas por baixo pelo raio. */
    void clouds(Vec3 c, double r, float t, double size, float lit, float al) {
        Random q = new Random(2);
        for (int i = 0; i < 46; i++) {
            double a = q.nextDouble() * 6.28D + t * 0.03D, d = r * (1 + 0.75D * q.nextDouble()), h = q.nextDouble();
            Vec3 at = c.add(Math.cos(a) * d, 1.3D * h, Math.sin(a) * d);
            block(at, between(q, 0.7D, 1.5D) * size, between(q, 0.4D, 0.8D) * size, between(q, 0.7D, 1.5D) * size, 46 + 30 * h, lit, al);
        }
    }

    private void block(Vec3 c, double x, double y, double z, double grey, float lit, float al) {
        int alpha = (int) (255 * clamp(al) * near(c));
        if (alpha < 3) return;
        double[] half = { x, y, z };
        Vec3[] axis = { X, Y, Z };
        Vec3 to = cam.subtract(c);
        double[] see = { to.x, to.y, to.z };
        for (int i = 0; i < 3; i++) {
            if (Math.abs(see[i]) <= half[i]) continue;                       // só as faces viradas para a câmera
            double way = Math.signum(see[i]);
            Vec3 f = c.add(axis[i].scale(way * half[i])), u = axis[(i + 1) % 3].scale(half[(i + 1) % 3]), v = axis[(i + 2) % 3].scale(half[(i + 2) % 3]);
            double shade = i == 1 ? way > 0 ? 1.1D : 0.75D : i == 0 ? 0.95D : 0.85D, glow = i == 1 && way > 0 ? lit * 0.4D : lit;
            int rgb = tone(grey * shade + 24 * glow) << 16 | tone((grey + 4) * shade + 62 * glow) << 8 | tone((grey + 18) * shade + 118 * glow);
            ClientSpatialFx.add(quads, f.add(u).add(v), f.subtract(u).add(v), f.subtract(u).subtract(v), f.add(u).subtract(v), argb(alpha, rgb), cam);
        }
    }

    private static int tone(double v) {
        return (int) Math.max(0, Math.min(255, v));
    }

    /** Uma face solta (a marca no chão, o raio sobre a cabeça), com a camada à frente das de baixo. */
    void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float al, int layer) {
        int alpha = (int) (255 * clamp(al));
        if (alpha < 3) return;
        Vec3 lift = cam.subtract(a).scale(0.003D * layer);
        ClientSpatialFx.add(quads, a.add(lift), b.add(lift), c.add(lift), d.add(lift), argb(alpha, rgb), a.distanceToSqr(cam) - layer * 0.02D, cam);
    }
}
