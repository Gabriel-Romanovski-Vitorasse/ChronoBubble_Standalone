package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.StarMagic;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Desenho da magia da Estrela: as estrelas paradas no ar (um miolo branco, halos coloridos e espinhos de luz finos saindo
 * para todos os lados, girando devagar e piscando), os feixes que elas atiram e a Estrela Cadente. Tudo de frente para a
 * câmera e ordenado de trás para frente (são translúcidos).
 */
final class ClientStarFx {
    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/effect/white.png"));
    private static final int SPIKES = 18;
    private static final float BIRTH = 6.0F, DEATH = 10.0F;

    private static final class Star {
        final int owner;
        final Vec3 at;
        final int color;
        final long born, until;
        final Vec3[] spikes = new Vec3[SPIKES];
        final float[] lengths = new float[SPIKES];
        long dyingAt = -1;
        boolean burst;

        Star(int id, int owner, Vec3 at, int color, long born, long until) {
            this.owner = owner;
            this.at = at;
            this.color = color;
            this.born = born;
            this.until = until;
            Random r = new Random(id * 7919L);
            for (int i = 0; i < SPIKES; i++) {                               // direções espalhadas pela esfera
                double y = 1.0D - 2.0D * (i + 0.5D) / SPIKES, rad = Math.sqrt(1.0D - y * y), a = i * 2.39996D + r.nextDouble() * 0.6D;
                spikes[i] = new Vec3(Math.cos(a) * rad, y, Math.sin(a) * rad);
                lengths[i] = 0.45F + r.nextFloat() * 0.5F;
            }
        }
    }

    private record Beam(Vec3 a, Vec3 b, int color, long born, int ticks) {
    }

    private record Fall(Vec3 at, int color, long born, int ticks) {
    }

    private static final Map<Integer, Star> STARS = new HashMap<>();
    private static final List<Beam> BEAMS = new ArrayList<>();
    private static final List<Fall> FALLS = new ArrayList<>();

    private ClientStarFx() {
    }

    static void handle(int kind, int id, int owner, Vec3 a, Vec3 b, int color, int ticks, long now) {
        switch (kind) {
            case StarMagic.FX_ADD -> STARS.put(id, new Star(id, owner, a, color, now, now + ticks));
            case StarMagic.FX_REMOVE -> {
                Star s = STARS.get(id);
                if (s != null && s.dyingAt < 0) {
                    s.dyingAt = now;
                    s.burst = ticks > 0;
                }
            }
            case StarMagic.FX_BEAM -> BEAMS.add(new Beam(a, b, color, now, ticks));
            case StarMagic.FX_FALL -> FALLS.add(new Fall(a, color, now, ticks));
            case StarMagic.FX_CLEAR -> clear();
            default -> {
            }
        }
    }

    /** Quantas estrelas deste jogador estão no ar (para o HUD). */
    static int countOf(int owner) {
        int n = 0;
        for (Star s : STARS.values()) if (s.owner == owner && s.dyingAt < 0) n++;
        return n;
    }

    static void clear() {
        STARS.clear();
        BEAMS.clear();
        FALLS.clear();
    }

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, double dist) {
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        if (STARS.isEmpty() && BEAMS.isEmpty() && FALLS.isEmpty()) return;
        float t = now + partial;
        List<Quad> quads = new ArrayList<>();
        for (Iterator<Star> it = STARS.values().iterator(); it.hasNext(); ) {
            Star s = it.next();
            float scale = Math.min(1.0F, (t - s.born) / BIRTH);
            float alpha = 1.0F;
            if (s.dyingAt >= 0) {
                float k = (t - s.dyingAt) / DEATH;
                if (k >= 1.0F) {
                    it.remove();
                    continue;
                }
                alpha = 1.0F - k;
                scale *= s.burst ? 1.0F + 1.4F * k : 1.0F - k;              // estoura para fora ou some encolhendo
            } else if (t > s.until + 20) {
                it.remove();                                               // o servidor não avisou: some sozinha
                continue;
            } else if (s.until - t < 60) {
                alpha = 0.55F + 0.45F * (float) Math.abs(Math.cos((s.until - t) * 0.35D));   // pisca no fim
            }
            star(quads, s.at, s.spikes, s.lengths, s.color, t, scale * 0.9F, alpha, cam);
        }
        for (Iterator<Beam> it = BEAMS.iterator(); it.hasNext(); ) {
            Beam b = it.next();
            float k = (t - b.born()) / b.ticks();
            if (k >= 1.0F) {
                it.remove();
                continue;
            }
            float alpha = 1.0F - k;
            ribbon(quads, b.a(), b.b(), 0.32F, argb((int) (70 * alpha), b.color()), cam);
            ribbon(quads, b.a(), b.b(), 0.09F, argb((int) (235 * alpha), 0xFFFFFF), cam);
        }
        for (Iterator<Fall> it = FALLS.iterator(); it.hasNext(); ) {
            Fall f = it.next();
            float k = (t - f.born()) / f.ticks();
            if (k >= 1.6F) {
                it.remove();
                continue;
            }
            Vec3 offset = new Vec3(-7.0D, 22.0D, 5.0D);
            if (k < 1.0F) {                                               // caindo, com um rastro
                Vec3 pos = f.at().add(offset.scale(1.0D - k * k));
                ribbon(quads, pos, pos.add(offset.normalize().scale(4.0D + 3.0D * k)), 0.5F, argb(90, f.color()), cam);
                ribbon(quads, pos, pos.add(offset.normalize().scale(3.0D)), 0.14F, argb(220, 0xFFFFFF), cam);
                star(quads, pos, null, null, f.color(), t, 1.6F, 1.0F, cam);
            } else {                                                      // o clarão da explosão
                float e = (k - 1.0F) / 0.6F;
                disc(quads, f.at().add(0, 0.6D, 0), 0.6F + 3.2F * e, argb((int) (150 * (1.0F - e)), f.color()), cam);
                disc(quads, f.at().add(0, 0.6D, 0), 0.3F + 1.2F * e, argb((int) (230 * (1.0F - e)), 0xFFFFFF), cam);
            }
        }
        if (quads.isEmpty()) return;
        quads.sort((a, b) -> Double.compare(b.dist, a.dist));
        out.submitCustomGeometry(stack, TYPE, (pose, buf) -> {
            for (Quad q : quads) {
                v(buf, pose, q.a.subtract(cam), q.argb);
                v(buf, pose, q.b.subtract(cam), q.argb);
                v(buf, pose, q.c.subtract(cam), q.argb);
                v(buf, pose, q.d.subtract(cam), q.argb);
            }
        });
    }

    /** Uma estrela: halos coloridos, miolo branco e espinhos finos girando (sem espinhos dados: usa um conjunto fixo). */
    private static void star(List<Quad> quads, Vec3 c, Vec3[] spikes, float[] lengths, int color, float t, float scale, float alpha, Vec3 cam) {
        if (scale <= 0.01F || alpha <= 0.01F) return;
        float twinkle = 0.85F + 0.15F * (float) Math.sin(t * 0.3D + c.x * 3.1D + c.z);
        disc(quads, c, 1.05F * scale * twinkle, argb((int) (34 * alpha), color), cam);
        disc(quads, c, 0.55F * scale, argb((int) (80 * alpha), color), cam);
        disc(quads, c, 0.2F * scale, argb((int) (245 * alpha), 0xFFFFFF), cam);
        if (spikes == null) {
            spikes = DEFAULT_SPIKES;
            lengths = DEFAULT_LENGTHS;
        }
        double spin = t * 0.02D, cs = Math.cos(spin), sn = Math.sin(spin);
        int tint = mix(color, 0xFFFFFF, 0.55F);
        for (int i = 0; i < spikes.length; i++) {
            Vec3 d = spikes[i];
            Vec3 dir = new Vec3(d.x * cs - d.z * sn, d.y, d.x * sn + d.z * cs);
            float len = lengths[i] * scale * (0.8F + 0.2F * (float) Math.sin(t * 0.4D + i * 1.7D));
            spike(quads, c, dir, len, 0.05F * scale, argb((int) (220 * alpha), tint), cam);
        }
    }

    private static final Vec3[] DEFAULT_SPIKES = new Star(1, 0, Vec3.ZERO, 0, 0, 0).spikes;
    private static final float[] DEFAULT_LENGTHS = new Star(1, 0, Vec3.ZERO, 0, 0, 0).lengths;

    /** Um espinho: triângulo fino da base (no miolo) até a ponta, virado para a câmera. */
    private static void spike(List<Quad> quads, Vec3 c, Vec3 dir, float len, float width, int argb, Vec3 cam) {
        Vec3 tip = c.add(dir.scale(len));
        Vec3 view = c.subtract(cam);
        Vec3 side = dir.cross(view);
        if (side.lengthSqr() < 1.0E-6D) return;
        side = side.normalize().scale(width);
        add(quads, c.add(side), tip, tip, c.subtract(side), argb, cam);
    }

    /** Disco (polígono de 12 lados) virado para a câmera. */
    private static void disc(List<Quad> quads, Vec3 c, float r, int argb, Vec3 cam) {
        if ((argb >>> 24) < 3) return;
        Vec3 view = c.subtract(cam).normalize();
        Vec3 right = view.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0E-6D) right = new Vec3(1, 0, 0);
        right = right.normalize();
        Vec3 up = right.cross(view).normalize();
        int n = 12;
        for (int i = 0; i < n; i += 2) {                                   // cada quad cobre duas fatias
            double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n, a2 = 2 * Math.PI * (i + 2) / n;
            add(quads, c, ring(c, right, up, r, a0), ring(c, right, up, r, a1), ring(c, right, up, r, a2), argb, cam);
        }
    }

    private static Vec3 ring(Vec3 c, Vec3 right, Vec3 up, float r, double a) {
        return c.add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
    }

    /** Faixa reta de {@code a} a {@code b}, virada para a câmera. */
    private static void ribbon(List<Quad> quads, Vec3 a, Vec3 b, float width, int argb, Vec3 cam) {
        if ((argb >>> 24) < 3) return;
        Vec3 dir = b.subtract(a);
        Vec3 side = dir.cross(a.add(b).scale(0.5D).subtract(cam));
        if (side.lengthSqr() < 1.0E-6D) return;
        side = side.normalize().scale(width * 0.5D);
        add(quads, a.add(side), b.add(side), b.subtract(side), a.subtract(side), argb, cam);
    }

    private static void add(List<Quad> quads, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, Vec3 cam) {
        double dist = a.add(b).add(c).add(d).scale(0.25D).distanceToSqr(cam);
        quads.add(new Quad(a, b, c, d, argb, dist));
        quads.add(new Quad(d, c, b, a, argb, dist));
    }

    private static int argb(int a, int rgb) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
    }

    private static int mix(int a, int b, float k) {
        int r = (int) (((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = (int) (((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int bl = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return (r << 16) | (g << 8) | bl;
    }

    private static void v(VertexConsumer buf, PoseStack.Pose pose, Vec3 p, int argb) {
        buf.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
