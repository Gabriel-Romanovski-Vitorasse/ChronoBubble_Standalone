package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Efeitos grandes da magia da luz, desenhados em 3D no mundo (o servidor avisa onde e quando):
 * <ul>
 *   <li><b>Sino de Luz</b>: um sino dourado translúcido desce do céu sobre um círculo de luz no chão, com duas faixas
 *   de runas, nervuras e uma alça; no fim se parte em pedaços que voam para fora. Perfil e runas iguais aos de
 *   tools/models/preview_light_bell.py.</li>
 *   <li><b>Pilar de Luz</b>: primeiro o aviso (círculo de runas girando e crescendo, um fio de luz descendo do céu);
 *   depois a coluna (miolo branco e duas camadas douradas), três anéis de runas descendo e uma onda no chão.</li>
 * </ul>
 * As faces translúcidas são ordenadas de trás para frente a cada quadro (senão umas escondem as outras).
 */
final class ClientLightFx {
    static final int BELL = 0, PILLAR_WARN = 1, PILLAR = 2;
    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/effect/white.png"));
    private static final float[][] PROFILE = { { 0.0F, 2.75F }, { 0.15F, 2.62F }, { 0.45F, 2.42F }, { 0.9F, 2.28F }, { 1.6F, 2.18F },
            { 2.4F, 2.08F }, { 3.1F, 1.92F }, { 3.6F, 1.68F }, { 4.0F, 1.32F }, { 4.3F, 0.92F }, { 4.45F, 0.55F }, { 4.5F, 0.0F } };
    private static final int SEG = 64;
    private static final float BAND_LOW0 = 0.18F, BAND_LOW1 = 0.62F, BAND_HIGH0 = 3.15F, BAND_HIGH1 = 3.5F;
    private static final float DROP_TICKS = 10.0F, SHATTER_TICKS = 24.0F;

    private static final class Fx {
        final int kind, id;
        final Vec3 at;
        final float radius;
        final long born;
        float life;                                  // ticks (sino: Float.MAX_VALUE até o servidor mandar quebrar)
        long shatterAt = -1;

        Fx(int kind, int id, Vec3 at, float radius, long born, float life) {
            this.kind = kind;
            this.id = id;
            this.at = at;
            this.radius = radius;
            this.born = born;
            this.life = life;
        }
    }

    private static final List<Fx> FX = new ArrayList<>();

    private ClientLightFx() {
    }

    /** Novo efeito; para o sino, {@code ticks} = 0 quer dizer "quebre agora" o sino {@code id}. */
    static void add(int kind, int id, Vec3 at, float radius, int ticks, long now) {
        if (kind == BELL && ticks <= 0) {
            for (Fx f : FX) {
                if (f.kind == BELL && f.id == id && f.shatterAt < 0) f.shatterAt = now;
            }
            return;
        }
        FX.add(new Fx(kind, id, at, radius, now, kind == BELL ? Float.MAX_VALUE : ticks));
    }

    static void clear() {
        FX.clear();
    }

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, double dist) {
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        if (FX.isEmpty()) return;
        float t = now + partial;
        List<Quad> quads = new ArrayList<>();
        for (Iterator<Fx> it = FX.iterator(); it.hasNext(); ) {
            Fx f = it.next();
            float age = t - f.born;
            if (f.kind == BELL) {
                if (f.shatterAt >= 0 && t - f.shatterAt > SHATTER_TICKS) {
                    it.remove();
                    continue;
                }
                bell(quads, f, age, f.shatterAt >= 0 ? (t - f.shatterAt) / SHATTER_TICKS : 0.0F, cam);
            } else {
                if (age > f.life) {
                    it.remove();
                    continue;
                }
                if (f.kind == PILLAR_WARN) warn(quads, f, age, cam);
                else pillar(quads, f, age, cam);
            }
        }
        if (quads.isEmpty()) return;
        quads.sort((a, b) -> Double.compare(b.dist, a.dist));                   // de trás para frente
        out.submitCustomGeometry(stack, TYPE, (pose, buf) -> {
            for (Quad q : quads) {
                v(buf, pose, q.a.subtract(cam), q.argb);
                v(buf, pose, q.b.subtract(cam), q.argb);
                v(buf, pose, q.c.subtract(cam), q.argb);
                v(buf, pose, q.d.subtract(cam), q.argb);
            }
        });
    }

    private static void add(List<Quad> quads, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, Vec3 cam) {
        if ((argb >>> 24) < 4) return;
        Vec3 mid = a.add(b).add(c).add(d).scale(0.25D);
        double dist = mid.distanceToSqr(cam);
        quads.add(new Quad(a, b, c, d, argb, dist));
        quads.add(new Quad(d, c, b, a, argb, dist));                         // os dois lados (de dentro e de fora)
    }

    private static int argb(int a, int rgb) {
        return (Math.max(0, Math.min(255, a)) << 24) | rgb;
    }

    // ---------- Sino de Luz ----------

    private static float radius(float h) {
        for (int i = 0; i + 1 < PROFILE.length; i++) {
            float[] p0 = PROFILE[i], p1 = PROFILE[i + 1];
            if (h >= p0[0] && h <= p1[0]) return p0[1] + (p1[1] - p0[1]) * (h - p0[0]) / (p1[0] - p0[0]);
        }
        return 0.0F;
    }

    /** As runas do sino (desenho nosso: sol, losango, ampulheta e estrela). */
    private static boolean rune(int i, float t) {
        if (t < 0.1F || t > 0.9F) return true;
        int k = (i / 8) % 4, col = i % 8;
        float m = Math.abs(t - 0.5F);
        if (col == 0 || col == 7) return false;
        float c = Math.abs(col - 3.5F) / 3.5F;
        return switch (k) {
            case 0 -> c * c + (m * 2.4F) * (m * 2.4F) < 0.35F || (col == 1 || col == 6) && m < 0.06F;
            case 1 -> Math.abs(c + m * 2.2F - 0.85F) < 0.18F;
            case 2 -> Math.abs(c - m * 2.2F) < 0.2F && m < 0.36F;
            default -> c < 0.18F || m < 0.06F;
        };
    }

    private static void bell(List<Quad> quads, Fx f, float age, float shatter, Vec3 cam) {
        float s = f.radius / 2.75F;
        float drop = Math.max(0.0F, 1.0F - age / DROP_TICKS);
        drop = drop * drop * 4.0F;                                            // desce do céu, freando no fim
        float fade = shatter > 0 ? 1.0F - shatter : 1.0F;
        float pulse = 0.85F + 0.15F * (float) Math.sin(age * 0.2D);
        Random rnd = new Random(f.id * 31L);
        float[] hs = new float[31];
        for (int i = 0; i < hs.length; i++) hs[i] = i * 0.15F;
        for (int a = 0; a < SEG; a++) {
            double t0 = a * Math.PI * 2 / SEG, t1 = (a + 1) * Math.PI * 2 / SEG;
            for (int j = 0; j + 1 < hs.length; j++) {
                float h0 = hs[j], h1 = hs[j + 1];
                if (h1 > 4.5F) break;
                float hm = (h0 + h1) * 0.5F;
                int rgb = 0xFFC850, alpha = 50;                              // vidro dourado
                if (hm >= BAND_LOW0 && hm <= BAND_LOW1) {
                    boolean lit = rune(a, (hm - BAND_LOW0) / (BAND_LOW1 - BAND_LOW0));
                    rgb = lit ? 0xFFE28C : 0xFFC850;
                    alpha = lit ? 215 : 85;
                } else if (hm >= BAND_HIGH0 && hm <= BAND_HIGH1) {
                    boolean lit = rune(a, (hm - BAND_HIGH0) / (BAND_HIGH1 - BAND_HIGH0));
                    rgb = lit ? 0xFFE28C : 0xFFC850;
                    alpha = lit ? 215 : 85;
                }
                if (a % 8 == 4) {
                    rgb = 0xFFE28C;
                    alpha = 150;                                             // nervuras
                }
                float r0 = radius(h0) * s, r1 = radius(h1) * s;
                Vec3 off = Vec3.ZERO;
                if (shatter > 0) {                                           // partindo: pedaços voam para fora
                    if (rnd.nextFloat() < 0.45F) continue;
                    double ang = (t0 + t1) * 0.5D;
                    float out = shatter * (1.5F + rnd.nextFloat() * 3.0F) * s;
                    off = new Vec3(Math.cos(ang) * out, shatter * rnd.nextFloat() * 2.0F, Math.sin(ang) * out);
                }
                Vec3 base = f.at.add(off).add(0, (drop + 0) * s, 0);
                add(quads,
                        base.add(Math.cos(t0) * r0, h0 * s, Math.sin(t0) * r0), base.add(Math.cos(t1) * r0, h0 * s, Math.sin(t1) * r0),
                        base.add(Math.cos(t1) * r1, h1 * s, Math.sin(t1) * r1), base.add(Math.cos(t0) * r1, h1 * s, Math.sin(t0) * r1),
                        argb((int) (alpha * fade * (alpha > 100 ? pulse : 1.0F)), rgb), cam);
            }
        }
        if (shatter <= 0) {                                                  // alça em arco no topo
            Vec3 top = f.at.add(0, (drop + 4.5F) * s, 0);
            for (int i = 0; i < 16; i++) {
                double a0 = Math.PI * i / 16, a1 = Math.PI * (i + 1) / 16;
                Vec3 p0 = top.add(Math.cos(a0) * 0.45D * s, Math.sin(a0) * 0.55D * s, 0), p1 = top.add(Math.cos(a1) * 0.45D * s, Math.sin(a1) * 0.55D * s, 0);
                add(quads, p0.add(0, 0, -0.1D * s), p1.add(0, 0, -0.1D * s), p1.add(0, 0, 0.1D * s), p0.add(0, 0, 0.1D * s), argb(220, 0xFFE28C), cam);
            }
        }
        groundCircle(quads, f.at, f.radius * 1.12F, age * 0.6F, (int) (200 * fade), cam);
    }

    /** Círculo de luz no chão: dois anéis e 12 marcas entre eles, girando devagar. */
    private static void groundCircle(List<Quad> quads, Vec3 c, float r, float spinDeg, int alpha, Vec3 cam) {
        Vec3 o = c.add(0, 0.03D, 0);
        ring(quads, o, r, r - 0.12F * r / 3, alpha, 0xFFE28C, cam);
        ring(quads, o, r * 0.92F, r * 0.92F - 0.06F * r / 3, alpha, 0xFFE28C, cam);
        ring(quads, o, r * 0.4F, r * 0.4F - 0.06F * r / 3, alpha, 0xFFE28C, cam);
        double spin = Math.toRadians(spinDeg);
        for (int i = 0; i < 12; i++) {
            double a = spin + i * Math.PI / 6;
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a)), side = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(0.03D * r / 3 + 0.02D);
            Vec3 p0 = o.add(dir.scale(r * 0.42F)), p1 = o.add(dir.scale(r * 0.9F));
            add(quads, p0.subtract(side), p1.subtract(side), p1.add(side), p0.add(side), argb((int) (alpha * 0.8F), 0xFFE28C), cam);
        }
    }

    /** Um anel achatado (no plano horizontal) entre os raios {@code r0} e {@code r1}. */
    private static void ring(List<Quad> quads, Vec3 c, float r0, float r1, int alpha, int rgb, Vec3 cam) {
        int n = 48;
        for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
            add(quads, c.add(Math.cos(a0) * r0, 0, Math.sin(a0) * r0), c.add(Math.cos(a1) * r0, 0, Math.sin(a1) * r0),
                    c.add(Math.cos(a1) * r1, 0, Math.sin(a1) * r1), c.add(Math.cos(a0) * r1, 0, Math.sin(a0) * r1), argb(alpha, rgb), cam);
        }
    }

    // ---------- Pilar de Luz ----------

    /** Aviso: o círculo de runas cresce girando e um fio de luz desce do céu. */
    private static void warn(List<Quad> quads, Fx f, float age, Vec3 cam) {
        float p = Math.min(1.0F, age / f.life);
        groundCircle(quads, f.at, f.radius * (0.3F + 0.7F * p), age * 9.0F, (int) (120 + 120 * p), cam);
        float h = 40.0F * p;
        cylinder(quads, f.at.add(0, 40.0F - h, 0), 0.08F + 0.1F * p, h, argb((int) (160 * p), 0xFFF4C8), 12, cam);
    }

    /** O impacto: coluna em três camadas, anéis de runas descendo e a onda no chão. */
    private static void pillar(List<Quad> quads, Fx f, float age, Vec3 cam) {
        float grow = Math.min(1.0F, age / 3.0F);
        float fade = age < f.life * 0.5F ? 1.0F : 1.0F - (age - f.life * 0.5F) / (f.life * 0.5F);
        float r = f.radius;
        float wobble = 1.0F + 0.06F * (float) Math.sin(age * 1.3D);
        cylinder(quads, f.at, r * 0.35F * grow * wobble, 48.0F, argb((int) (255 * fade), 0xFFFFF4), 20, cam);   // miolo branco
        cylinder(quads, f.at, r * 0.7F * grow * wobble, 48.0F, argb((int) (70 * fade), 0xFFDC6E), 24, cam);    // dourado
        cylinder(quads, f.at, r * 1.05F * grow, 48.0F, argb((int) (28 * fade), 0xFFC850), 28, cam);            // brilho de fora
        for (int i = 0; i < 3; i++) {                                         // anéis de runas descendo
            float y = (float) ((8.0D + i * 6.0D - age * 0.5D) % 18.0D);
            if (y < 0) y += 18.0F;
            float rr = r * (1.25F + 0.15F * i);
            ringRunes(quads, f.at.add(0, y + 0.3D, 0), rr, age * (i % 2 == 0 ? 8.0F : -8.0F), (int) (200 * fade), cam);
        }
        float wave = Math.min(1.0F, age / (f.life * 0.6F));                   // onda no chão
        ring(quads, f.at.add(0, 0.05D, 0), r * (1.0F + 2.5F * wave), r * (1.0F + 2.5F * wave) - 0.35F, (int) (220 * (1.0F - wave)), 0xFFE28C, cam);
        groundCircle(quads, f.at, r * 1.15F, age * 4.0F, (int) (220 * fade), cam);
    }

    /** Um anel de runas: segmentos acesos e apagados, girando. */
    private static void ringRunes(List<Quad> quads, Vec3 c, float r, float spinDeg, int alpha, Vec3 cam) {
        int n = 40;
        double spin = Math.toRadians(spinDeg);
        for (int i = 0; i < n; i++) {
            if (i % 5 == 4) continue;                                        // espaços entre as runas
            double a0 = spin + i * Math.PI * 2 / n, a1 = spin + (i + 0.8D) * Math.PI * 2 / n;
            float w = i % 5 == 2 ? 0.28F : 0.16F;
            add(quads, c.add(Math.cos(a0) * r, -w * 0.5F, Math.sin(a0) * r), c.add(Math.cos(a1) * r, -w * 0.5F, Math.sin(a1) * r),
                    c.add(Math.cos(a1) * r, w * 0.5F, Math.sin(a1) * r), c.add(Math.cos(a0) * r, w * 0.5F, Math.sin(a0) * r),
                    argb(alpha, 0xFFE28C), cam);
        }
    }

    /** Um cilindro de luz em pé (só a lateral), de {@code base} até {@code height} acima. */
    private static void cylinder(List<Quad> quads, Vec3 base, float r, float height, int argb, int n, Vec3 cam) {
        if (r <= 0.01F) return;
        int parts = 6;                                                        // em pedaços, para ordenar melhor
        for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
            for (int k = 0; k < parts; k++) {
                float y0 = height * k / parts, y1 = height * (k + 1) / parts;
                int a = (int) ((argb >>> 24) * (1.0F - 0.65F * k / parts));       // some aos poucos no c\u00e9u
                add(quads, base.add(Math.cos(a0) * r, y0, Math.sin(a0) * r), base.add(Math.cos(a1) * r, y0, Math.sin(a1) * r),
                        base.add(Math.cos(a1) * r, y1, Math.sin(a1) * r), base.add(Math.cos(a0) * r, y1, Math.sin(a0) * r),
                        (a << 24) | (argb & 0xFFFFFF), cam);
            }
        }
    }

    private static void v(VertexConsumer buf, PoseStack.Pose pose, Vec3 p, int argb) {
        buf.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
