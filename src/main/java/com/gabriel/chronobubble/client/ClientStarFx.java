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
        final long born;
        long until;
        final Vec3[] spikes = new Vec3[SPIKES];
        final float[] lengths = new float[SPIKES];
        long dyingAt = -1;
        boolean burst;
        /** Parada na Zona do Tempo: o tempo do desenho fica congelado neste instante. */
        float frozenAt = -1;
        /** Estrela da \u00f3rbita (Shift 1): a posi\u00e7\u00e3o 0 a 3 em volta do dono (-1 = parada no mundo) e onde foi vista por \u00faltimo. */
        int slot = -1;
        Vec3 last;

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

    /** Feixe-lan\u00e7a dos Quartis (size 0 normal, 1 Hasta Maior, 2 feixe de uma estrela s\u00f3). */
    private record Lance(Vec3 a, Vec3 b, int color, long born, int ticks, int size) {
    }

    /** Chicote: origem (m\u00e3o), dire\u00e7\u00e3o vezes alcance, sentido da varrida. */
    private record Whip(Vec3 origin, Vec3 reach, int color, long born, int ticks, int sweep) {
    }

    /** Barreira: centro (embaixo, no meio), normal, meia largura e altura. */
    private static final class Shield {
        final Vec3 center, normal;
        final double half, height;
        final int color;
        final long born, until;
        long dyingAt = -1;

        Shield(Vec3 center, Vec3 normal, double half, double height, int color, long born, long until) {
            this.center = center;
            this.normal = normal;
            this.half = half;
            this.height = height;
            this.color = color;
            this.born = born;
            this.until = until;
        }
    }

    /** La\u00e7o: fio de luz do mago at\u00e9 o alvo preso. */
    private record Lasso(int target, int owner, int color, long born, long until) {
    }

    private static final List<Lance> LANCES = new ArrayList<>();
    private static final List<Beam> LINKS = new ArrayList<>();
    private static final List<Whip> WHIPS = new ArrayList<>();
    private static final Map<Integer, Shield> SHIELDS = new HashMap<>();
    private static final List<Lasso> LASSOS = new ArrayList<>();

    /** Jardim Estelar: centro (no ch\u00e3o), raio e tempo. */
    private static final class Garden {
        final Vec3 center;
        final double radius;
        final long born, until;
        long dyingAt = -1;

        Garden(Vec3 center, double radius, long born, long until) {
            this.center = center;
            this.radius = radius;
            this.born = born;
            this.until = until;
        }
    }

    private static final Map<Integer, Garden> GARDENS = new HashMap<>();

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
            case StarMagic.FX_LANCE -> LANCES.add(new Lance(a, b, color, now, ticks, id));
            case StarMagic.FX_LINK -> LINKS.add(new Beam(a, b, color, now, ticks));
            case StarMagic.FX_WHIP -> WHIPS.add(new Whip(a, b, color, now, ticks, id));
            case StarMagic.FX_SHIELD -> SHIELDS.put(id, new Shield(a, b, (owner / 1000) / 100.0D, (owner % 1000) / 100.0D, color, now, now + ticks));
            case StarMagic.FX_SHIELD_OFF -> {
                Shield sh = SHIELDS.get(id);
                if (sh != null && sh.dyingAt < 0) sh.dyingAt = now;
            }
            case StarMagic.FX_ORBIT_ADD -> {
                Star s = new Star(id, owner, b, color, now, Long.MAX_VALUE);
                s.slot = (int) Math.round(a.x);
                s.last = b;
                STARS.put(id, s);
            }
            case StarMagic.FX_FREEZE -> {
                Star s = STARS.get(id);
                if (s != null) {
                    s.frozenAt = color == 1 ? now : -1;
                    s.until = now + ticks;
                }
            }
            case StarMagic.FX_GARDEN -> GARDENS.put(id, new Garden(a, owner / 100.0D, now, now + ticks));
            case StarMagic.FX_GARDEN_OFF -> {
                Garden g = GARDENS.get(id);
                if (g != null && g.dyingAt < 0) g.dyingAt = now;
            }
            case StarMagic.FX_LASSO -> LASSOS.add(new Lasso(id, owner, color, now, now + ticks));
            default -> {
            }
        }
    }

    /** N\u00fameros do HUD como o servidor contou (estrelas no mundo, limite, \u00f3rbita; -1 = ainda n\u00e3o chegou). */
    static int hudPlaced = -1, hudMax = -1, hudOrbit = -1;

    /** Sincroniza\u00e7\u00e3o do servidor: some com toda estrela que n\u00e3o existe mais l\u00e1 e guarda os n\u00fameros do HUD. */
    static void sync(java.util.List<Integer> ids, int placed, int max, int orbit, long now) {
        java.util.Set<Integer> alive = new java.util.HashSet<>(ids);
        for (var e : STARS.entrySet()) {
            Star s = e.getValue();
            if (!alive.contains(e.getKey()) && s.dyingAt < 0 && now - s.born > 20) s.dyingAt = now;   // fantasma: apaga
        }
        hudPlaced = placed;
        hudMax = max;
        hudOrbit = orbit;
    }

    /** Quantas estrelas deste jogador estão no ar (para o HUD). */
    static int countOf(int owner) {
        int n = 0;
        for (Star s : STARS.values()) if (s.owner == owner && s.dyingAt < 0 && s.slot < 0) n++;
        return n;
    }

    /** Quantas estrelas da \u00f3rbita deste jogador est\u00e3o inteiras (-1 se ele n\u00e3o tem \u00f3rbita). */
    static int orbitOf(int owner) {
        int n = -1;
        for (Star s : STARS.values()) {
            if (s.owner == owner && s.slot >= 0) n = Math.max(n, 0) + (s.dyingAt < 0 ? 1 : 0);
        }
        return n;
    }

    static void clear() {
        STARS.clear();
        hudPlaced = hudMax = hudOrbit = -1;
        BEAMS.clear();
        FALLS.clear();
        LANCES.clear();
        LINKS.clear();
        WHIPS.clear();
        SHIELDS.clear();
        LASSOS.clear();
        GARDENS.clear();
    }

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, double dist) {
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        if (STARS.isEmpty() && BEAMS.isEmpty() && FALLS.isEmpty() && LANCES.isEmpty() && LINKS.isEmpty() && WHIPS.isEmpty()
                && SHIELDS.isEmpty() && LASSOS.isEmpty() && GARDENS.isEmpty()) return;
        float t = now + partial;
        List<Quad> quads = new ArrayList<>();
        quartiles(quads, t, cam);
        gardens(quads, t, cam);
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
            } else if (s.slot < 0 && t > s.until + 20) {                 // (as da órbita não acabam: until é "para sempre")
                it.remove();                                               // o servidor não avisou: some sozinha
                continue;
            } else if (s.slot < 0 && s.until - t < 60) {
                alpha = 0.55F + 0.45F * (float) Math.abs(Math.cos((s.until - t) * 0.35D));   // pisca no fim
            }
            Vec3 pos = s.at;
            if (s.slot >= 0) {                                             // da \u00f3rbita: gira em volta do dono
                var level = net.minecraft.client.Minecraft.getInstance().level;
                var e = level == null ? null : level.getEntity(s.owner);
                if (e != null) s.last = StarMagic.orbitPos(e.getPosition(partial), e.getBbHeight(), s.slot, t);
                if (s.last == null) continue;
                pos = s.last;
                star(quads, pos, s.spikes, s.lengths, s.color, t, scale * 0.75F, alpha, cam);
                continue;
            }
            if (s.frozenAt >= 0) {                                         // congelada: n\u00e3o gira nem pisca, fica azulada
                star(quads, s.at, s.spikes, s.lengths, mix(s.color, 0xBFE8FF, 0.6F), s.frozenAt, scale * 0.9F, alpha * 0.85F, cam);
                continue;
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

    /**
     * Jardim Estelar: uma c\u00fapula de estrelas. Tr\u00eas an\u00e9is de estrelas coloridas giram em alturas diferentes (cada um
     * para um lado), ligados por fios finos de constela\u00e7\u00e3o; meridianos de luz bem fracos desenham a c\u00fapula e um
     * c\u00edrculo brilhante marca o ch\u00e3o. Nasce subindo do ch\u00e3o e no fim se desfaz.
     */
    private static void gardens(List<Quad> quads, float t, Vec3 cam) {
        for (Iterator<Garden> it = GARDENS.values().iterator(); it.hasNext(); ) {
            Garden g = it.next();
            float fade = 1.0F;
            if (g.dyingAt >= 0) {
                float k = (t - g.dyingAt) / 20.0F;
                if (k >= 1.0F) {
                    it.remove();
                    continue;
                }
                fade = 1.0F - k;
            } else if (t > g.until + 40) {
                it.remove();
                continue;
            }
            float grow = Math.min(1.0F, (t - g.born) / 20.0F);
            double r = g.radius;
            Vec3 c = g.center;
            // c\u00edrculo no ch\u00e3o
            int n = 48;
            for (int i = 0; i < n; i++) {
                double a0 = 2 * Math.PI * i / n + t * 0.005D, a1 = 2 * Math.PI * (i + 1) / n + t * 0.005D;
                Vec3 p0 = c.add(Math.cos(a0) * r, 0.05D, Math.sin(a0) * r), p1 = c.add(Math.cos(a1) * r, 0.05D, Math.sin(a1) * r);
                ribbon(quads, p0, p1, 0.18F, argb((int) (110 * fade), 0xB98CFF), cam);
            }
            // meridianos fracos
            for (int m = 0; m < 8; m++) {
                double az = m * Math.PI / 4 + t * 0.004D;
                Vec3 prev = null;
                for (int i = 0; i <= 12; i++) {
                    double el = (Math.PI / 2) * i / 12.0D * grow;
                    Vec3 p = c.add(Math.cos(az) * Math.cos(el) * r, Math.sin(el) * r, Math.sin(az) * Math.cos(el) * r);
                    if (prev != null) ribbon(quads, prev, p, 0.05F, argb((int) (45 * fade), 0xD9C8FF), cam);
                    prev = p;
                }
            }
            // an\u00e9is de estrelas girando
            double[] heights = { 0.22D, 0.5D, 0.78D };
            int[] counts = { 12, 9, 6 };
            for (int ring = 0; ring < 3; ring++) {
                double el = (Math.PI / 2) * heights[ring];
                if (heights[ring] > grow) continue;
                double rr = Math.cos(el) * r, y = Math.sin(el) * r;
                double spin = t * 0.012D * (ring % 2 == 0 ? 1 : -1);
                Vec3 first = null, prev = null;
                for (int i = 0; i < counts[ring]; i++) {
                    double a = spin + 2 * Math.PI * i / counts[ring];
                    Vec3 p = c.add(Math.cos(a) * rr, y, Math.sin(a) * rr);
                    int color = StarMagic.COLORS[(i + ring) % StarMagic.COLORS.length];
                    star(quads, p, null, null, color, t + i * 7, 0.55F, fade, cam);
                    if (prev != null) ribbon(quads, prev, p, 0.04F, argb((int) (90 * fade), 0xFFFFFF), cam);
                    if (first == null) first = p;
                    prev = p;
                }
                if (prev != null && first != null) ribbon(quads, prev, first, 0.04F, argb((int) (90 * fade), 0xFFFFFF), cam);
            }
            star(quads, c.add(0, r * grow, 0), null, null, 0xFFFFFF, t, 1.1F, fade, cam);          // a estrela do topo
        }
    }

    /** Lan\u00e7as, fios das constela\u00e7\u00f5es, chicotes, barreiras e la\u00e7os. */
    private static void quartiles(List<Quad> quads, float t, Vec3 cam) {
        for (Iterator<Lance> it = LANCES.iterator(); it.hasNext(); ) {
            Lance l = it.next();
            float k = (t - l.born()) / l.ticks();
            if (k >= 1.0F) {
                it.remove();
                continue;
            }
            float base = l.size() == 1 ? 0.9F : l.size() == 2 ? 0.22F : 0.5F;
            float w = base * (1.0F - 0.65F * k), fade = 1.0F - k;
            ribbon(quads, l.a(), l.b(), w * 2.8F, argb((int) (60 * fade), l.color()), cam);
            ribbon(quads, l.a(), l.b(), w * 1.4F, argb((int) (120 * fade), mix(l.color(), 0xFFFFFF, 0.4F)), cam);
            ribbon(quads, l.a(), l.b(), w * 0.55F, argb((int) (250 * fade), 0xFFFFFF), cam);
            if (l.size() != 2) {                                            // an\u00e9is de luz ao longo da lan\u00e7a
                Vec3 d = l.b().subtract(l.a());
                double len = d.length();
                for (double x = 2.0D + (t * 0.6D) % 3.0D; x < len; x += 3.0D) {
                    disc(quads, l.a().add(d.scale(x / len)), w * 1.3F, argb((int) (90 * fade), l.color()), cam);
                }
                star(quads, l.a(), null, null, l.color(), t, (1.1F + base) * fade, fade, cam);
            }
        }
        for (Iterator<Beam> it = LINKS.iterator(); it.hasNext(); ) {
            Beam b = it.next();
            float k = (t - b.born()) / b.ticks();
            if (k >= 1.0F) {
                it.remove();
                continue;
            }
            float fade = 1.0F - k;
            // o fio vai da estrela at\u00e9 o ponto onde a luz se junta, e a ponta corre por ele
            Vec3 head = b.a().add(b.b().subtract(b.a()).scale(Math.min(1.0F, k * 2.0F)));
            ribbon(quads, b.a(), head, 0.16F, argb((int) (70 * fade), b.color()), cam);
            ribbon(quads, b.a(), head, 0.05F, argb((int) (230 * fade), 0xFFFFFF), cam);
            disc(quads, head, 0.18F, argb((int) (200 * fade), mix(b.color(), 0xFFFFFF, 0.5F)), cam);
        }
        for (Iterator<Whip> it = WHIPS.iterator(); it.hasNext(); ) {
            Whip w = it.next();
            float k = (t - w.born()) / w.ticks();
            if (k >= 1.0F) {
                it.remove();
                continue;
            }
            float shown = Math.min(1.0F, k / 0.6F), fade = k < 0.6F ? 1.0F : 1.0F - (k - 0.6F) / 0.4F;
            double r = w.reach().length();
            Vec3 fwd = w.reach().normalize(), side = new Vec3(-fwd.z, 0, fwd.x);
            int n = 24;
            Vec3 prev = null;
            for (int i = 0; i <= n; i++) {
                double u = i / (double) n;
                if (u > shown) break;
                double ang = Math.toRadians(w.sweep() * (65.0D - 130.0D * u));
                double rr = r * (0.35D + 0.65D * Math.sin(Math.PI * Math.min(1.0D, u * 1.2D + 0.1D)));
                Vec3 pt = w.origin().add(fwd.scale(Math.cos(ang) * rr)).add(side.scale(Math.sin(ang) * rr))
                        .add(0, 0.25D * Math.sin(u * Math.PI * 3.0D), 0);
                if (prev != null) {
                    ribbon(quads, prev, pt, 0.42F, argb((int) (70 * fade), w.color()), cam);
                    ribbon(quads, prev, pt, 0.12F, argb((int) (240 * fade), 0xFFFFFF), cam);
                }
                if (i == 5 || i == 11 || i == 17 || i == 23) star(quads, pt, null, null, w.color(), t, 0.45F, fade, cam);
                prev = pt;
            }
        }
        for (Iterator<Shield> it = SHIELDS.values().iterator(); it.hasNext(); ) {
            Shield sh = it.next();
            float fade = 1.0F;
            if (sh.dyingAt >= 0) {
                float k = (t - sh.dyingAt) / DEATH;
                if (k >= 1.0F) {
                    it.remove();
                    continue;
                }
                fade = 1.0F - k;
            } else if (t > sh.until + 20) {
                it.remove();
                continue;
            } else if (sh.until - t < 40) {
                fade = 0.5F + 0.5F * (float) Math.abs(Math.cos((sh.until - t) * 0.3D));
            }
            float grow = Math.min(1.0F, (t - sh.born) / 6.0F);
            Vec3 right = new Vec3(-sh.normal.z, 0, sh.normal.x).scale(sh.half);
            double h = sh.height * grow;
            Vec3 bl = sh.center.subtract(right), br = sh.center.add(right), tl = bl.add(0, h, 0), tr = br.add(0, h, 0);
            float pulse = 0.75F + 0.25F * (float) Math.sin(t * 0.25D);
            add(quads, bl, br, tr, tl, argb((int) (38 * fade * pulse), sh.color), cam);
            // grade de luz fina (as linhas que ligam as estrelas) e as bordas
            for (int i = 1; i < 4; i++) {
                double y = h * i / 4.0D;
                ribbon(quads, bl.add(0, y, 0), br.add(0, y, 0), 0.025F, argb((int) (90 * fade), 0xFFFFFF), cam);
            }
            Vec3[][] edges = { { bl, br }, { br, tr }, { tr, tl }, { tl, bl } };
            for (Vec3[] e : edges) {
                ribbon(quads, e[0], e[1], 0.24F, argb((int) (70 * fade), sh.color), cam);
                ribbon(quads, e[0], e[1], 0.07F, argb((int) (230 * fade), 0xFFFFFF), cam);
            }
            for (Vec3 corner : new Vec3[] { bl, br, tl, tr }) star(quads, corner, null, null, sh.color, t, 0.5F, fade, cam);
        }
        if (!LASSOS.isEmpty()) {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            for (Iterator<Lasso> it = LASSOS.iterator(); it.hasNext(); ) {
                Lasso l = it.next();
                var target = level == null ? null : level.getEntity(l.target());
                var owner = level == null ? null : level.getEntity(l.owner());
                if (t > l.until() || target == null || owner == null || !target.isAlive()) {
                    it.remove();
                    continue;
                }
                float fade = Math.min(1.0F, (l.until() - t) / 10.0F);
                Vec3 c = target.position().add(0, target.getBbHeight() * 0.5D, 0);
                Vec3 hand = owner.getEyePosition().subtract(0, 0.35D, 0);
                ribbon(quads, hand, c, 0.16F, argb((int) (60 * fade), l.color()), cam);
                ribbon(quads, hand, c, 0.05F, argb((int) (220 * fade), 0xFFFFFF), cam);
                double rad = target.getBbWidth() * 0.5D + 0.4D;
                Vec3 prev = null;
                for (int i = 0; i <= 16; i++) {                            // o anel do la\u00e7o em volta do alvo
                    double a = t * 0.15D + i * Math.PI * 2 / 16;
                    Vec3 pt = c.add(Math.cos(a) * rad, 0.1D * Math.sin(a * 3), Math.sin(a) * rad);
                    if (prev != null) ribbon(quads, prev, pt, 0.06F, argb((int) (220 * fade), mix(l.color(), 0xFFFFFF, 0.5F)), cam);
                    if (i % 4 == 0 && i < 16) star(quads, pt, null, null, l.color(), t, 0.35F, fade, cam);
                    prev = pt;
                }
            }
        }
    }

    /**
     * Uma estrela: brilho em degrad\u00ea (v\u00e1rios c\u00edrculos cada vez mais transparentes), miolo branco, espinhos que afinam
     * at\u00e9 a ponta (com um brilho colorido em volta) e um reflexo em cruz que pisca devagar. Os espinhos e a cruz s\u00e3o
     * desenhados depois do brilho da pr\u00f3pria estrela (sen\u00e3o o brilho por cima deixava os espinhos acinzentados).
     */
    private static void star(List<Quad> quads, Vec3 c, Vec3[] spikes, float[] lengths, int color, float t, float scale, float alpha, Vec3 cam) {
        if (scale <= 0.01F || alpha <= 0.01F) return;
        double base = c.distanceToSqr(cam);
        float twinkle = 0.88F + 0.12F * (float) Math.sin(t * 0.3D + c.x * 3.1D + c.z);
        // brilho em degrad\u00ea: do mais largo e fraco ao mais estreito e forte
        float[] radii = { 1.25F, 0.95F, 0.72F, 0.52F, 0.36F };
        int[] alphas = { 10, 14, 20, 30, 46 };
        for (int i = 0; i < radii.length; i++) {
            disc(quads, c, radii[i] * scale * twinkle, argb((int) (alphas[i] * alpha), color), cam, base + 0.004D * (radii.length - i));
        }
        disc(quads, c, 0.24F * scale, argb((int) (170 * alpha), mix(color, 0xFFFFFF, 0.6F)), cam, base - 0.001D);
        disc(quads, c, 0.14F * scale, argb((int) (255 * alpha), 0xFFFFFF), cam, base - 0.002D);
        if (spikes == null) {
            spikes = DEFAULT_SPIKES;
            lengths = DEFAULT_LENGTHS;
        }
        double spin = t * 0.02D, cs = Math.cos(spin), sn = Math.sin(spin);
        int bright = mix(color, 0xFFFFFF, 0.7F);
        for (int i = 0; i < spikes.length; i++) {
            Vec3 d = spikes[i];
            Vec3 dir = new Vec3(d.x * cs - d.z * sn, d.y, d.x * sn + d.z * cs);
            float len = lengths[i] * scale * (0.8F + 0.2F * (float) Math.sin(t * 0.4D + i * 1.7D));
            spike(quads, c, dir, len * 1.08F, 0.13F * scale, argb((int) (60 * alpha), color), cam, base - 0.003D);    // brilho do espinho
            spike(quads, c, dir, len, 0.06F * scale, argb((int) (255 * alpha), bright), cam, base - 0.004D);            // o espinho
        }
        // reflexo em cruz: quatro raios longos na tela (horizontal e vertical), pulsando devagar
        float pulse = 0.6F + 0.4F * (float) Math.sin(t * 0.12D + c.y * 2.0D);
        Vec3 view = c.subtract(cam).normalize();
        Vec3 right = view.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0E-6D) right = new Vec3(1, 0, 0);
        right = right.normalize();
        Vec3 up = right.cross(view).normalize();
        float flare = 1.7F * scale * pulse;
        int fc = argb((int) (130 * alpha * pulse), mix(color, 0xFFFFFF, 0.5F));
        spike(quads, c, right, flare, 0.035F * scale, fc, cam, base - 0.005D);
        spike(quads, c, right.scale(-1), flare, 0.035F * scale, fc, cam, base - 0.005D);
        spike(quads, c, up, flare * 0.8F, 0.035F * scale, fc, cam, base - 0.005D);
        spike(quads, c, up.scale(-1), flare * 0.8F, 0.035F * scale, fc, cam, base - 0.005D);
    }

    private static final Vec3[] DEFAULT_SPIKES = new Star(1, 0, Vec3.ZERO, 0, 0, 0).spikes;
    private static final float[] DEFAULT_LENGTHS = new Star(1, 0, Vec3.ZERO, 0, 0, 0).lengths;

    /** Um espinho: tri\u00e2ngulo da base (larga, no miolo) at\u00e9 a ponta fina, virado para a c\u00e2mera. */
    private static void spike(List<Quad> quads, Vec3 c, Vec3 dir, float len, float width, int argb, Vec3 cam, double dist) {
        if ((argb >>> 24) < 3) return;
        Vec3 tip = c.add(dir.scale(len));
        Vec3 view = c.subtract(cam);
        Vec3 side = dir.cross(view);
        if (side.lengthSqr() < 1.0E-6D) return;
        side = side.normalize().scale(width);
        add(quads, c.add(side), tip, tip, c.subtract(side), argb, dist);
    }

    /** Disco (pol\u00edgono de 20 lados) virado para a c\u00e2mera. */
    private static void disc(List<Quad> quads, Vec3 c, float r, int argb, Vec3 cam) {
        disc(quads, c, r, argb, cam, c.distanceToSqr(cam));
    }

    private static void disc(List<Quad> quads, Vec3 c, float r, int argb, Vec3 cam, double dist) {
        if ((argb >>> 24) < 3) return;
        Vec3 view = c.subtract(cam).normalize();
        Vec3 right = view.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0E-6D) right = new Vec3(1, 0, 0);
        right = right.normalize();
        Vec3 up = right.cross(view).normalize();
        int n = 20;
        for (int i = 0; i < n; i += 2) {                                   // cada quad cobre duas fatias
            double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n, a2 = 2 * Math.PI * (i + 2) / n;
            add(quads, c, ring(c, right, up, r, a0), ring(c, right, up, r, a1), ring(c, right, up, r, a2), argb, dist);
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

    private static void add(List<Quad> quads, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, double dist) {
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
