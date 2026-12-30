package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.LightningTimeline;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.gabriel.chronobubble.LightningTimeline.ease;
import static com.gabriel.chronobubble.client.ClientSpatialFx.basis;
import static com.gabriel.chronobubble.client.LightningBrush.BLUE;
import static com.gabriel.chronobubble.client.LightningBrush.CORE;
import static com.gabriel.chronobubble.client.LightningBrush.DEEP;
import static com.gabriel.chronobubble.client.LightningBrush.ICE;
import static com.gabriel.chronobubble.client.LightningBrush.SPARK;
import static com.gabriel.chronobubble.client.LightningBrush.X;
import static com.gabriel.chronobubble.client.LightningBrush.Y;
import static com.gabriel.chronobubble.client.LightningBrush.Z;
import static com.gabriel.chronobubble.client.LightningBrush.between;
import static com.gabriel.chronobubble.client.LightningBrush.clamp;
import static com.gabriel.chronobubble.client.LightningBrush.lerp;

/** Cada golpe do Relâmpago num quadro, montado com as peças do {@link LightningBrush}. {@code t} é o tempo do mundo. */
final class LightningScenes {
    private static final int[] BEAM = { DEEP, BLUE, ICE, CORE };
    private static final float[] BEAM_CLEAR = { 0.28F, 0.5F, 0.85F, 1.0F };

    private final LightningBrush brush;
    private final float t;
    /** O zigue-zague troca de forma a cada 2 ticks. */
    private final int frame;

    LightningScenes(LightningBrush brush, float t) {
        this.brush = brush;
        this.t = t;
        this.frame = (int) (t / 2.0F);
    }

    /** Um feixe grosso e reto, da borda azul ao miolo branco; {@code wide} é a largura do miolo. */
    private void thick(Vec3 a, Vec3 b, double wide, float al) {
        double[] w = { 3.8D, 2.6D, 1.65D, 1.0D };
        for (int m = 0; m < 4; m++) brush.line(a, b, wide * w[m], wide * w[m], BEAM[m], BEAM_CLEAR[m] * al, m);
    }

    // ---------------------------------------------------------------- Astrauza Celeste

    void warn(ClientLightningFx.Fx f, float age, float k) {
        Vec3 sky = f.a().add(0, LightningTimeline.SKY_HEIGHT, 0);
        brush.clouds(sky.add(0, 1.3D, 0), 8.2D - 3.0D * ease(k), t, 0.5D + 0.7D * ease(k), 0, clamp(age / 6.0F));
        brush.seal(sky, X, Z, LightningTimeline.sky(k), t, 20, clamp(k * 1.5F), true, 0, 1.0F);
        double r = f.size();
        Vec3 g = f.a().add(0, 0.05D, 0);
        float al = clamp(k * 2.0F);
        brush.hoop(g, X, Z, r, 0.05D, al);
        brush.ring(g, X, Z, r * 0.9D, 0.04D, CORE, al * 0.8F, 0);
        for (int j = 0; j < 4; j++) {
            double a = j * Math.PI / 2 + t * 0.03D;
            Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
            brush.line(g.add(d.scale(r * 1.25D)), g.add(d.scale(r * 0.72D)), 0.1D, 0.1D, CORE, al, 1);
        }
        Random q = new Random(frame * 97L + f.seed());
        for (int i = 0; i < Math.round(4 * k); i++) {                        // raios pulando de nuvem em nuvem
            double a = q.nextDouble() * 6.28D;
            Vec3 p = sky.add(Math.cos(a) * 5.5D, 0.6D, Math.sin(a) * 5.5D);
            brush.bolt(p, p.add(between(q, -3, 3), between(q, -0.8D, 0.8D), between(q, -3, 3)), 0.07D, q.nextInt(), 0.3D, 1, 1.0F);
        }
    }

    void strike(ClientLightningFx.Fx f, float age) {
        float end = clamp(1.0F - (age - 10.0F) / 12.0F);
        brush.clouds(f.a().add(0, 1.3D, 0), 5.2D, t, 1.2D, clamp(1.0F - age / 8.0F), end);
        brush.seal(f.a(), X, Z, LightningTimeline.sky(1), t, 20, 1.0F, true, 0, clamp(1.0F - (age - 6.0F) / 10.0F));
        float al = LightningTimeline.beam(age);
        if (al <= 0) return;
        thick(f.a(), f.b(), age < 4 ? 0.8D : 0.4D, al);
        long seed = f.seed() + frame;
        for (int j = 0; j < 3; j++) brush.bolt(f.a(), f.b(), 0.16D, seed * 5 + j, 0.8D, 5, al);
        brush.spikes(f.b().add(0, 0.25D, 0), f.size() * 1.35D * ease((age + 2) / 5.0F), 16, 0.2D, seed, 0.75D, al);
        brush.hoop(f.b().add(0, 0.12D, 0), X, Z, f.size() * (0.4D + 1.05D * ease(age / 6.0F)), 0.09D, al);
    }

    /** Um raio da Tempestade: o mesmo, mais fino e sem o círculo. */
    void storm(ClientLightningFx.Fx f, float age, float k) {
        float al = 1.0F - k;
        thick(f.a(), f.b(), age < 3 ? 0.22D : 0.12D, al * 0.8F);
        for (int j = 0; j < 2; j++) brush.bolt(f.a(), f.b(), 0.1D, f.seed() + frame * 3L + j, 0.6D, 5, al);
        brush.spikes(f.b().add(0, 0.2D, 0), 1.9D * ease((age + 2) / 5.0F), 10, 0.12D, f.seed() + frame, 0.75D, al);
    }

    /** A marca no chão: uma estrela torta de fuligem, com rachaduras que esfriam. Só visual. */
    void burn(ClientLightningFx.Fx f, float age) {
        Random q = new Random(f.seed());
        double k = f.size() / 2.5D * ease(age / 3.0F);
        float al = LightningTimeline.burn(age), hot = clamp(1.0F - age / 40.0F);
        Vec3 c = f.a().add(0, 0.02D, 0);
        for (int m = 0; m < 2; m++) {
            Vec3 first = null, prev = null;
            for (int i = 0; i < 44; i++) {
                double a = i * Math.PI / 22, d = (i % 4 == 0 ? between(q, 1.75D, 2.5D) : between(q, 0.95D, 1.35D)) * k * (m == 0 ? 1.0D : 0.68D);
                Vec3 p = c.add(Math.cos(a) * d, 0, Math.sin(a) * d);
                if (prev != null) brush.face(c, prev, p, p, m == 0 ? 0x2C2826 : 0x141218, al * (m == 0 ? 0.6F : 0.9F), m + 1);
                else first = p;
                prev = p;
            }
            brush.face(c, prev, first, first, m == 0 ? 0x2C2826 : 0x141218, al * (m == 0 ? 0.6F : 0.9F), m + 1);
        }
        if (hot <= 0) return;
        for (int i = 0; i < 11; i++) {
            double a = i * 0.571D + between(q, -0.2D, 0.2D);
            Vec3 p = c.add(Math.cos(a) * 0.12D, 0, Math.sin(a) * 0.12D);
            for (int j = 0; j < 5; j++) {
                a += between(q, -0.8D, 0.8D);
                Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a)), n = new Vec3(-d.z, 0, d.x), to = p.add(d.scale(between(q, 0.22D, 0.42D) * k));
                for (int m = 0; m < 2; m++) {
                    Vec3 w = n.scale((m == 0 ? 0.05D - 0.008D * j : 0.0225D - 0.0035D * j));
                    brush.face(p.add(w), to.add(w), to.subtract(w), p.subtract(w), m == 0 ? BLUE : CORE, hot, 3 + m);
                }
                p = to;
            }
        }
        Random r = new Random(frame * 53L + f.seed());
        for (int i = 0; i < Math.round(3 * hot); i++) {
            double a = r.nextDouble() * 6.28D, d = between(r, 0.6D, 2.2D) * k;
            Vec3 p = c.add(Math.cos(a) * d, 0.06D, Math.sin(a) * d);
            brush.bolt(p, p.add(between(r, -0.7D, 0.7D), between(r, 0.1D, 0.6D), between(r, -0.7D, 0.7D)), 0.03D, r.nextInt(), 0.12D, 1, hot);
        }
    }

    // ---------------------------------------------------------------- Keraunos

    /** Cinco anéis de runas onde ele estava, cinco atravessados no caminho e o rastro, um cone de luz que abre até ele. */
    void keraunos(ClientLightningFx.Fx f, float k, boolean self) {
        float al = 1.0F - k;
        for (int i = 0; i < 5; i++)
            brush.seal(f.a().add(0, 0.06D + 0.27D * i + 0.3D * k * i, 0), X, Z, (2.1D - 0.32D * i) * (1.0D + 0.25D * k), t * 2 + i * 17, 18 - 2 * i, 1.0F, i == 0, i * 3, al);
        Vec3 mid = new Vec3(0, f.size(), 0), a = f.a().add(mid), b = f.b().add(mid), way = b.subtract(a);
        double len = way.length();
        if (len < 0.1D) return;
        Vec3 d = way.scale(1 / len);
        Vec3[] uv = basis(d);
        for (int i = 0; i < 5 && 1.4D + 0.55D * i < len; i++)
            brush.seal(a.add(d.scale(1.4D + 0.55D * i)), uv[0], uv[1], (1.5D - 0.2D * i) * (1.0D + 0.4D * k), t * 2 + i * 20, 14 - i, 1.0F, false, i, al * (0.9F - 0.1F * i));
        double[] from = { 0.7D, 0.5D, 0.32D, 0.2D }, to = { 3.4D, 2.5D, 1.75D, 1.15D };
        int n = (int) Math.max(6, Math.min(24, len));
        double open = Math.min(1.0D, len / 8.0D) * (1.0D - 0.6D * k);
        for (int m = 0; m < 4; m++) {
            for (int i = 0; i < n; i++) {
                double x = i / (double) n, y = (i + 1) / (double) n;
                brush.line(lerp(a, b, x), lerp(a, b, y), (from[m] + (to[m] - from[m]) * x) * open, (from[m] + (to[m] - from[m]) * y) * open, BEAM[m],
                        BEAM_CLEAR[m] * al * al * (float) (0.35D + 0.65D * y), m);
            }
        }
        for (int j = 0; j < 3; j++) brush.bolt(lerp(a, b, j * 0.12D), b, 0.1D, f.seed() + frame * 3L + j, 0.8D, 4, al);
        if (!self) brush.spikes(b, 2.2D * ease(k * 3 + 0.4F), 14, 0.2D, f.seed(), 0, al);
    }

    // ---------------------------------------------------------------- Nadaras

    void nadaras(Vec3 feet, int n, float age, Map<Integer, ClientLightningFx.Fx> shots, boolean self) {
        float in = clamp(age / 8.0F), out = clamp((LightningTimeline.NADARAS_TICKS - age) / 6.0F), al = out * (self ? 0.6F : 1.0F);
        for (int i = 0; i < n; i++) {
            double[] o = LightningTimeline.circle(i, n, t);
            Vec3 c = feet.add(o[0], o[1], o[2]), face = new Vec3(o[0], 0.3D, o[2]).normalize();
            ClientLightningFx.Fx shot = shots.get(i);
            float k = shot == null ? 1.0F : clamp((t - shot.born()) / shot.life());
            if (shot != null) face = lerp(shot.b().subtract(c).normalize(), face, k * k).normalize();
            Vec3[] uv = basis(face);
            brush.seal(c, uv[0], uv[1], 0.92D * (0.6D + 0.4D * ease(in)), t * 2 + 10 * i, 13, in, true, i * 2, al);
            float glow = Math.max(age < LightningTimeline.NADARAS_START ? 0 : LightningTimeline.glow(age, i), 1.0F - k);
            brush.halo(c, 0.08D + 0.28D * glow, al * (0.4F + 0.6F * glow));
            if (shot != null) beam(c, shot.b(), k, shot.seed(), self);
        }
    }

    void beam(Vec3 a, Vec3 b, float k, long seed, boolean self) {
        float al = (1.0F - k) * (self ? 0.7F : 1.0F);
        thick(a, b, (self ? 0.13D : 0.3D) * (1.0D - 0.6D * k), al);
        brush.bolt(a, b, 0.07D, seed + frame, 0.45D, 5, al);
        brush.spikes(b, 1.0D * ease(k * 2 + 0.4F), 8, 0.08D, seed, 0, al);
    }

    // ---------------------------------------------------------------- esferas

    /** Voando: a esfera e um rastro curto. */
    void orb(Vec3 at, Vec3 vel, double r, boolean big, int id) {
        Vec3 tail = at.subtract(vel.scale(big ? 2.5D : 1.6D));
        for (int j = 0; j < 2; j++) brush.bolt(at, tail, r * 0.12D, id * 71L + frame * 3L + j, r * 0.6D, 1, 0.8F);
        brush.orb(at, r, big ? 12 : 6, id * 17L + frame, 1.0F);
    }

    void orbBurst(ClientLightningFx.Fx f, float k) {
        float al = 1.0F - k;
        if (f.ticks() == 1) {                                                // o Salim explode para fora
            double r = f.size() * ease(k * 1.8F + 0.25F);
            brush.halo(f.a(), f.size() * 0.3D * (0.6D + 0.8D * k), al);
            brush.spikes(f.a(), r, 24, 0.035D * f.size(), f.seed(), 0.35D, al);
            brush.hoop(f.a(), X, Z, r * 0.95D, 0.1D, al);
            brush.hoop(f.a(), X, Z, r * 0.68D, 0.07D, al);
            return;
        }
        brush.orb(f.a(), 0.5D * (1.0D - 0.7D * k), 9, f.seed() + frame, 1.0F);   // a Esfera encolhe: anéis fechando para dentro
        Random q = new Random(f.seed());
        for (int j = 0; j < 3; j++) {
            Vec3[] uv = basis(LightningBrush.random(q).add(0, 1.2D, 0));
            float at = clamp(k * 1.2F - 0.1F * j) * 0.75F;
            brush.hoop(f.a(), uv[0], uv[1], f.size() * (0.55D + 0.15D * j) * (1.0D - ease(at)) + 0.1D, 0.05D, Math.min(1.0F, k * 6) * (1.0F - k));
        }
    }

    /** O Salim crescendo na frente da mão; para quem o carrega em primeira pessoa, menor, mais baixo e transparente. */
    void salim(Entity p, float partial, float k, double blast, boolean self) {
        Vec3 look = p.getViewVector(partial), right = look.cross(Y);
        right = right.lengthSqr() < 1.0E-6D ? X : right.normalize();
        Vec3 hand = p.getEyePosition(partial).add(look.scale(0.5D)).add(right.scale(0.35D)).add(0, -0.3D, 0);
        double r = LightningTimeline.salim(k, blast);
        float al = 1.0F;
        if (self) {
            r *= 0.42D;
            hand = hand.add(right.scale(0.45D)).add(right.cross(look).scale(-0.45D));
            al = 0.6F;
        }
        Vec3 c = hand.add(look.scale(0.8D + k * 0.8D));
        brush.orb(c, r, (int) (5 + 9 * k), p.getId() * 7L + frame, al);
        Vec3[] uv = basis(look);
        brush.seal(hand.add(look.scale(self ? 0.75D : 0.3D)), uv[0], uv[1], (0.5D + 0.75D * k) * (self ? 0.4D : 1.0D), t * 2, 14, clamp(k * 6 + 0.2F), false, 0, al * 0.9F);
        if (self) return;
        Random q = new Random(frame * 41L + p.getId());
        for (int j = 0; j < (int) (2 + 5 * k); j++) {                        // raios puxados do ar em volta
            Vec3 d = LightningBrush.random(q);
            brush.bolt(c.add(d.scale(r + 0.5D + 1.1D * q.nextDouble())), c.add(d.scale(r)), 0.04D, q.nextInt(), 0.16D, 1, 0.9F);
        }
    }

    // ---------------------------------------------------------------- corpo e campo

    /** Arcos subindo em espiral pelo corpo (Eletrizado e Manto). */
    void arcs(Entity e, float partial, int n, float al) {
        Random q = new Random(e.getId() * 13L + (int) (t / 3.0F));
        Vec3 feet = e.getPosition(partial);
        double h = e.getBbHeight(), w = e.getBbWidth() * 0.5D + 0.2D;
        for (int j = 0; j < n; j++) {
            double a = j * Math.PI * 2 / n + q.nextDouble() + t * 0.1D, y = between(q, 0.05D, 0.25D) * h;
            List<Vec3> p = new ArrayList<>();
            for (int i = 0; i < 6; i++)
                p.add(feet.add(Math.cos(a + i * 0.75D) * w + between(q, -0.07D, 0.07D), y + i * 0.12D * h + between(q, -0.07D, 0.07D), Math.sin(a + i * 0.75D) * w + between(q, -0.07D, 0.07D)));
            brush.strand(p, 0.03D + 0.008D * Math.min(3.0D, w * 2), al, true);
        }
    }

    private static final double[][] ICON = { { 0.08D, 0.3D }, { -0.16D, -0.02D }, { 0.0D, -0.02D }, { -0.08D, -0.3D }, { 0.17D, 0.06D }, { 0.01D, 0.06D } };

    /** O raio amarelo sobre a cabeça de quem o próprio mago marcou. */
    void mark(Vec3 c) {
        Vec3 side = Y.cross(brush.cam.subtract(c));
        side = side.lengthSqr() < 1.0E-6D ? X : side.normalize();
        c = c.add(0, 0.04D * Math.sin(t * 0.2D), 0);
        for (int m = 0; m < 2; m++) {
            Vec3[] p = new Vec3[6];
            for (int i = 0; i < 6; i++) p[i] = c.add(side.scale(ICON[i][0] * (m == 0 ? 1.35D : 1.0D))).add(0, ICON[i][1] * (m == 0 ? 1.35D : 1.0D), 0);
            brush.face(p[0], p[1], p[2], p[5], m == 0 ? BLUE : SPARK, m == 0 ? 0.9F : 1.0F, m * 3 + 1);
            brush.face(p[2], p[3], p[4], p[5], m == 0 ? BLUE : SPARK, m == 0 ? 0.9F : 1.0F, m * 3 + 1);
        }
    }

    /** O Campo Estático: círculo de runas no chão e arcos correndo pela casca. */
    void field(Entity e, float partial, double r, boolean self) {
        Vec3 feet = e.getPosition(partial).add(0, 0.06D, 0), c = feet.add(0, e.getBbHeight() * 0.5D, 0);
        float al = self ? 0.5F : 1.0F;
        brush.hoop(feet, X, Z, r, 0.07D, al);
        brush.runes(feet, X, Z, r - 0.5D, (int) Math.max(10, Math.min(48, r * 6)), 0.6D, t * 0.01D, 1.0F, 5, al);
        int arcs = (int) Math.max(10, Math.min(48, r * 8));
        for (int k = 0; k < arcs; k++) {                                     // cada arco troca de lugar no seu tempo, não todos juntos
            Random q = new Random(e.getId() * 7L + k * 101L + (int) ((t + k * 1.7F) / 5.0F) * 7919L);
            Vec3 a = LightningBrush.random(q);
            a = new Vec3(a.x, Math.abs(a.y), a.z);
            Vec3 b = a.add(LightningBrush.random(q).scale(0.75D)).normalize();
            List<Vec3> p = new ArrayList<>();
            for (int j = 0; j < 7; j++) {
                Vec3 h = c.add(lerp(a, b, j / 6.0D).add(LightningBrush.random(q).scale(0.05D)).normalize().scale(r));
                if (h.y > feet.y) p.add(h);
            }
            float fade = (float) Math.sin(Math.PI * ((t + k * 1.7F) % 5.0F) / 5.0F);
            if (p.size() > 2) brush.strand(p, 0.06D, al * (0.35F + 0.65F * fade), true);
        }
    }
}
