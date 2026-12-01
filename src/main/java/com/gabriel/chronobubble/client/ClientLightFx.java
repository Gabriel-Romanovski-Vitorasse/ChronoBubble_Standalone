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
 *   <li><b>Rastro da Katana de Luz</b>: cada golpe com ela deixa uma fita de luz curva no ar (o cliente v\u00ea o golpe
 *   sozinho, sem pacote).</li>
 * </ul>
 * As faces translúcidas são ordenadas de trás para frente a cada quadro (senão umas escondem as outras).
 */
final class ClientLightFx {
    static final int BELL = 0, PILLAR_WARN = 1, PILLAR = 2;
    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/effect/white.png"));
    private static final float[][] PROFILE = { { 0.0F, 2.75F }, { 0.15F, 2.62F }, { 0.45F, 2.42F }, { 0.9F, 2.28F }, { 1.6F, 2.18F },
            { 2.4F, 2.08F }, { 3.1F, 1.92F }, { 3.6F, 1.68F }, { 4.0F, 1.32F }, { 4.3F, 0.92F }, { 4.45F, 0.55F }, { 4.5F, 0.0F } };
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

    /** Rastro de um golpe da Katana de Luz: de onde saiu, para onde o jogador olhava e para que lado cortou. */
    private record Slash(Vec3 eye, Vec3 fwd, Vec3 right, Vec3 up, long born, boolean flip) {
    }

    private static final List<Slash> SLASHES = new ArrayList<>();
    /** \u00daltimo progresso do golpe visto de cada jogador (-1 = n\u00e3o estava golpeando), para pegar o come\u00e7o de cada golpe. */
    private static final java.util.Map<Integer, Float> SWING = new java.util.HashMap<>();
    private static boolean flip;
    private static final float SLASH_TICKS = 9.0F, SLASH_DRAW = 2.5F;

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
        SLASHES.clear();
        SWING.clear();
    }

    /** A cada tick: quem come\u00e7ou um golpe com a Katana de Luz na m\u00e3o deixa um rastro de luz curvo no ar. */
    static void slashTick(net.minecraft.client.Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (var p : mc.level.players()) {
            if (p.distanceToSqr(mc.player) > 64 * 64) continue;
            seen.add(p.getId());
            boolean swinging = p.isSwinging() && p.getCurrentSwing() != null
                    && p.getCurrentSwing().hand() == net.minecraft.world.InteractionHand.MAIN_HAND;
            float now = swinging ? p.getSwingAnimation(1.0F) : -1.0F;
            Float before = SWING.put(p.getId(), now);
            boolean started = swinging && (before == null || before < 0 || now < before);
            if (!started || !p.getMainHandItem().is(ChronoBubble.LIGHT_BLADE.get())) continue;
            float yaw = (float) Math.toRadians(p.getYRot()), pitch = (float) Math.toRadians(p.getXRot());
            Vec3 fwd = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
            Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3 up = right.cross(fwd).normalize();
            flip = !flip;
            SLASHES.add(new Slash(p.getEyePosition(), fwd, right, up, mc.level.getGameTime(), flip));
        }
        SWING.keySet().retainAll(seen);
    }

    /** Uma fita de luz em arco na frente do jogador, grossa no meio e fina nas pontas; aparece r\u00e1pido e se apaga. */
    private static void slash(List<Quad> quads, Slash s, float age, Vec3 cam) {
        float shown = Math.min(1.0F, age / SLASH_DRAW);                       // quanto do arco j\u00e1 foi desenhado
        float fade = 1.0F - Math.max(0.0F, (age - SLASH_DRAW) / (SLASH_TICKS - SLASH_DRAW));
        double tilt = Math.toRadians(s.flip() ? 28 : -28);                    // golpes alternam a diagonal
        Vec3 r = s.right().scale(Math.cos(tilt)).add(s.up().scale(Math.sin(tilt)));
        Vec3 u = s.up().scale(Math.cos(tilt)).subtract(s.right().scale(Math.sin(tilt)));
        int n = 28;
        Vec3[] mid = new Vec3[n + 1], out = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double a = Math.toRadians(s.flip() ? 160 - 190 * t : 20 + 190 * t);
            Vec3 radial = r.scale(Math.cos(a)).add(u.scale(Math.sin(a) * 0.55D));
            mid[i] = s.eye().add(s.fwd().scale(0.8D + 0.6D * Math.sin(Math.PI * t))).add(radial.scale(1.7D));
            out[i] = radial.normalize();
        }
        for (int layer = 0; layer < 2; layer++) {                            // 0 = brilho largo, 1 = miolo
            double wMul = layer == 0 ? 2.6D : 1.0D;
            int rgb = layer == 0 ? 0xFFD070 : 0xFFF6D8;
            for (int i = 0; i < n; i++) {
                double t0 = i / (double) n, t1 = (i + 1) / (double) n;
                if (t0 > shown) break;
                double w0 = 0.16D * wMul * Math.sin(Math.PI * t0) * (0.45D + 0.55D * t0);
                double w1 = 0.16D * wMul * Math.sin(Math.PI * t1) * (0.45D + 0.55D * t1);
                int alpha = (int) ((layer == 0 ? 70 : 225) * fade * (0.35D + 0.65D * t0));
                add(quads, mid[i].add(out[i].scale(w0)), mid[i + 1].add(out[i + 1].scale(w1)),
                        mid[i + 1].subtract(out[i + 1].scale(w1)), mid[i].subtract(out[i].scale(w0)), argb(alpha, rgb), cam);
            }
        }
    }

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, double dist) {
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        if (FX.isEmpty() && SLASHES.isEmpty()) return;
        float t = now + partial;
        List<Quad> quads = new ArrayList<>();
        for (Iterator<Slash> it = SLASHES.iterator(); it.hasNext(); ) {
            Slash s = it.next();
            float age = t - s.born();
            if (age > SLASH_TICKS || age < -1) {
                it.remove();
                continue;
            }
            slash(quads, s, Math.max(0.0F, age), cam);
        }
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


    /**
     * O Sino de Luz como uma barreira de luz viva: superfície lisa (mais transparente de frente e mais brilhante nas
     * bordas, como uma bolha de energia), ondas de luz subindo devagar, uma camada de brilho por fora, nervuras finas,
     * duas faixas de runas (linhas e losangos lisos que pulsam numa onda em volta) e a alça. No fim, se parte em pedaços.
     */
    private static void bell(List<Quad> quads, Fx f, float age, float shatter, Vec3 cam) {
        float s = f.radius / 2.75F;
        float drop = Math.max(0.0F, 1.0F - age / DROP_TICKS);
        drop = drop * drop * 4.0F;                                            // desce do céu, freando no fim
        float fade = shatter > 0 ? 1.0F - shatter : 1.0F;
        float appear = Math.min(1.0F, age / 6.0F);                           // acende enquanto desce
        Vec3 base = f.at.add(0, drop * s, 0);
        Random rnd = new Random(f.id * 31L);
        int seg = 72;
        float step = 0.12F;
        for (int a = 0; a < seg; a++) {
            double t0 = a * Math.PI * 2 / seg, t1 = (a + 1) * Math.PI * 2 / seg, tm = (t0 + t1) * 0.5D;
            for (float h0 = 0.0F; h0 < 4.5F - 0.001F; h0 += step) {
                float h1 = Math.min(h0 + step, 4.5F), hm = (h0 + h1) * 0.5F;
                float r0 = radius(h0) * s, r1 = radius(h1) * s;
                Vec3 off = Vec3.ZERO;
                if (shatter > 0) {                                           // partindo: pedaços voam para fora
                    if (rnd.nextFloat() < 0.5F) continue;
                    float out = shatter * (1.5F + rnd.nextFloat() * 3.0F) * s;
                    off = new Vec3(Math.cos(tm) * out, shatter * rnd.nextFloat() * 2.0F, Math.sin(tm) * out);
                }
                Vec3 p00 = base.add(off).add(Math.cos(t0) * r0, h0 * s, Math.sin(t0) * r0);
                Vec3 p10 = base.add(off).add(Math.cos(t1) * r0, h0 * s, Math.sin(t1) * r0);
                Vec3 p11 = base.add(off).add(Math.cos(t1) * r1, h1 * s, Math.sin(t1) * r1);
                Vec3 p01 = base.add(off).add(Math.cos(t0) * r1, h1 * s, Math.sin(t0) * r1);
                // brilho de borda: de frente quase transparente, de lado (contra o céu) bem aceso
                Vec3 normal = new Vec3(Math.cos(tm) * (h1 - h0), (r0 - r1) / s, Math.sin(tm) * (h1 - h0)).normalize();
                Vec3 mid = p00.add(p11).scale(0.5D);
                double facing = Math.abs(normal.dot(cam.subtract(mid).normalize()));
                float edge = (float) Math.pow(1.0D - facing, 2.0D);
                // ondas de luz subindo devagar
                float w = (float) Math.sin((hm * 2.2F - age * 0.12F) * Math.PI);
                float waveLight = Math.max(0.0F, w) * Math.max(0.0F, w) * 55.0F;
                float alpha = (22.0F + 150.0F * edge + waveLight) * appear * fade;
                add(quads, p00, p10, p11, p01, argb((int) alpha, edge > 0.5F ? 0xFFE9A8 : 0xFFD070), cam);
            }
        }
        if (shatter > 0) {
            groundCircle(quads, f.at, f.radius * 1.12F, age * 0.6F, (int) (200 * fade), cam);
            return;
        }
        // camada de brilho por fora, bem fraca (o "halo" da barreira)
        for (int a = 0; a < 36; a++) {
            double t0 = a * Math.PI * 2 / 36, t1 = (a + 1) * Math.PI * 2 / 36;
            for (float h0 = 0.0F; h0 < 4.4F; h0 += 0.3F) {
                float h1 = h0 + 0.3F, g = 1.07F;
                float r0 = radius(h0) * s * g, r1 = radius(Math.min(h1, 4.5F)) * s * g;
                add(quads, base.add(Math.cos(t0) * r0, h0 * s * 1.02F, Math.sin(t0) * r0), base.add(Math.cos(t1) * r0, h0 * s * 1.02F, Math.sin(t1) * r0),
                        base.add(Math.cos(t1) * r1, h1 * s * 1.02F, Math.sin(t1) * r1), base.add(Math.cos(t0) * r1, h1 * s * 1.02F, Math.sin(t0) * r1),
                        argb((int) (16 * appear), 0xFFE9A8), cam);
            }
        }
        // nervuras finas (8), um pouco para fora da superfície
        for (int k = 0; k < 8; k++) {
            double t = k * Math.PI / 4;
            Vec3 side = new Vec3(-Math.sin(t), 0, Math.cos(t)).scale(0.035D * s);
            for (float h0 = 0.0F; h0 < 4.4F; h0 += 0.2F) {
                float h1 = Math.min(h0 + 0.2F, 4.45F);
                float r0 = radius(h0) * s + 0.015F, r1 = radius(h1) * s + 0.015F;
                Vec3 a0 = base.add(Math.cos(t) * r0, h0 * s, Math.sin(t) * r0), a1 = base.add(Math.cos(t) * r1, h1 * s, Math.sin(t) * r1);
                add(quads, a0.subtract(side), a0.add(side), a1.add(side), a1.subtract(side), argb((int) (150 * appear), 0xFFE9A8), cam);
            }
        }
        // faixas de runas: duas linhas lisas e losangos entre elas, que pulsam numa onda em volta do sino
        for (float[] bd : new float[][] { { BAND_LOW0, BAND_LOW1 }, { BAND_HIGH0, BAND_HIGH1 } }) {
            float lo = bd[0], hi = bd[1], hc = (lo + hi) * 0.5F, hh = (hi - lo) * 0.5F;
            for (float line : new float[] { lo, hi }) {
                float rl = radius(line) * s + 0.02F;
                ring(quads, base.add(0, line * s, 0), rl + 0.03F * s, rl - 0.0F, (int) (200 * appear), 0xFFE9A8, cam, true);
            }
            int n = 24;
            for (int i = 0; i < n; i++) {
                double t = i * Math.PI * 2 / n;
                float pulse = 0.55F + 0.45F * (float) Math.sin(age * 0.2D - i * 0.5D);
                float rc = radius(hc) * s + 0.025F;
                Vec3 c = base.add(Math.cos(t) * rc, hc * s, Math.sin(t) * rc);
                Vec3 side = new Vec3(-Math.sin(t), 0, Math.cos(t)).scale(0.13D * s);
                Vec3 up = new Vec3(0, hh * 0.8F * s, 0);
                // losango (4 pontas) liso
                add(quads, c.subtract(side), c.subtract(up), c.add(side), c.add(up), argb((int) (230 * pulse * appear), 0xFFF2C0), cam);
            }
        }
        // alça em arco no topo
        Vec3 top = base.add(0, 4.5F * s, 0);
        for (int i = 0; i < 20; i++) {
            double a0 = Math.PI * i / 20, a1 = Math.PI * (i + 1) / 20;
            Vec3 p0 = top.add(Math.cos(a0) * 0.45D * s, Math.sin(a0) * 0.55D * s, 0), p1 = top.add(Math.cos(a1) * 0.45D * s, Math.sin(a1) * 0.55D * s, 0);
            add(quads, p0.add(0, 0, -0.1D * s), p1.add(0, 0, -0.1D * s), p1.add(0, 0, 0.1D * s), p0.add(0, 0, 0.1D * s), argb((int) (220 * appear), 0xFFE9A8), cam);
        }
        groundCircle(quads, f.at, f.radius * 1.12F, age * 0.6F, (int) (200 * appear), cam);
    }

    /** Círculo de luz no chão: dois anéis e 12 marcas entre eles, girando devagar. */
    private static void groundCircle(List<Quad> quads, Vec3 c, float r, float spinDeg, int alpha, Vec3 cam) {
        groundCircle(quads, c, r, spinDeg, alpha, cam, 0xFFE28C);
    }

    private static void groundCircle(List<Quad> quads, Vec3 c, float r, float spinDeg, int alpha, Vec3 cam, int rgb) {
        Vec3 o = c.add(0, 0.03D, 0);
        ring(quads, o, r, r - 0.12F * r / 3, alpha, rgb, cam);
        ring(quads, o, r * 0.92F, r * 0.92F - 0.06F * r / 3, alpha, rgb, cam);
        ring(quads, o, r * 0.4F, r * 0.4F - 0.06F * r / 3, alpha, rgb, cam);
        double spin = Math.toRadians(spinDeg);
        for (int i = 0; i < 12; i++) {
            double a = spin + i * Math.PI / 6;
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a)), side = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(0.03D * r / 3 + 0.02D);
            Vec3 p0 = o.add(dir.scale(r * 0.42F)), p1 = o.add(dir.scale(r * 0.9F));
            add(quads, p0.subtract(side), p1.subtract(side), p1.add(side), p0.add(side), argb((int) (alpha * 0.8F), rgb), cam);
        }
    }

    /** Um anel vertical (em pé, colado na superfície do sino) entre os raios {@code r0} e {@code r1}: uma linha de runa. */
    private static void ring(List<Quad> quads, Vec3 c, float r0, float r1, int alpha, int rgb, Vec3 cam, boolean band) {
        int n = 72;
        float hgt = Math.max(0.02F, (r0 - r1));
        for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
            add(quads, c.add(Math.cos(a0) * r1, -hgt * 0.5F, Math.sin(a0) * r1), c.add(Math.cos(a1) * r1, -hgt * 0.5F, Math.sin(a1) * r1),
                    c.add(Math.cos(a1) * r1, hgt * 0.5F, Math.sin(a1) * r1), c.add(Math.cos(a0) * r1, hgt * 0.5F, Math.sin(a0) * r1), argb(alpha, rgb), cam);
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
    /**
     * Cores do pilar por dimens\u00e3o (o id do efeito): 0 = Mundo Normal (dourado, desce do c\u00e9u), 1 = Nether (laranja,
     * sobe do ch\u00e3o), 2 = End (roxo, desce do c\u00e9u). Miolo, camada do meio, brilho de fora e runas.
     */
    private static final int[][] PILLAR_COLORS = {
            { 0xFFFFF4, 0xFFDC6E, 0xFFC850, 0xFFE28C },
            { 0xFFF3D6, 0xFF8A3C, 0xFF5A20, 0xFFB060 },
            { 0xF8F0FF, 0xC48CFF, 0x9A5CFF, 0xD8B0FF } };

    private static int[] colors(Fx f) {
        return PILLAR_COLORS[Math.max(0, Math.min(PILLAR_COLORS.length - 1, f.id))];
    }

    /** Aviso: o c\u00edrculo de runas cresce girando e um fio de luz desce do c\u00e9u (no Nether, sobe do ch\u00e3o). */
    private static void warn(List<Quad> quads, Fx f, float age, Vec3 cam) {
        int[] c = colors(f);
        float p = Math.min(1.0F, age / f.life);
        groundCircle(quads, f.at, f.radius * (0.3F + 0.7F * p), age * 9.0F, (int) (120 + 120 * p), cam, c[3]);
        if (f.id == 1) {
            cylinder(quads, f.at, 0.15F + 0.25F * p, 3.0F * p, argb((int) (170 * p), c[1]), 12, cam);   // brasa subindo
        } else {
            float h = 40.0F * p;
            cylinder(quads, f.at.add(0, 40.0F - h, 0), 0.08F + 0.1F * p, h, argb((int) (160 * p), c[0]), 12, cam);
        }
    }

    /** O impacto: coluna em tr\u00eas camadas, an\u00e9is de runas e a onda no ch\u00e3o. No Nether a coluna sobe do ch\u00e3o. */
    private static void pillar(List<Quad> quads, Fx f, float age, Vec3 cam) {
        int[] c = colors(f);
        float grow = Math.min(1.0F, age / 3.0F);
        float fade = age < f.life * 0.5F ? 1.0F : 1.0F - (age - f.life * 0.5F) / (f.life * 0.5F);
        float r = f.radius;
        float wobble = 1.0F + 0.06F * (float) Math.sin(age * 1.3D);
        float height = f.id == 1 ? 48.0F * Math.min(1.0F, age / 5.0F) : 48.0F;   // Nether: erupção subindo
        cylinder(quads, f.at, r * 0.35F * grow * wobble, height, argb((int) (255 * fade), c[0]), 20, cam);   // miolo
        cylinder(quads, f.at, r * 0.7F * grow * wobble, height, argb((int) (70 * fade), c[1]), 24, cam);    // meio
        cylinder(quads, f.at, r * 1.05F * grow, height, argb((int) (28 * fade), c[2]), 28, cam);            // brilho de fora
        for (int i = 0; i < 3; i++) {                                         // an\u00e9is de runas (sobem no Nether)
            float y = (float) ((8.0D + i * 6.0D + (f.id == 1 ? age : -age) * 0.5D) % 18.0D);
            if (y < 0) y += 18.0F;
            if (y > height) continue;
            float rr = r * (1.25F + 0.15F * i);
            ringRunes(quads, f.at.add(0, y + 0.3D, 0), rr, age * (i % 2 == 0 ? 8.0F : -8.0F), (int) (200 * fade), cam, c[3]);
        }
        float wave = Math.min(1.0F, age / (f.life * 0.6F));                   // onda no ch\u00e3o
        ring(quads, f.at.add(0, 0.05D, 0), r * (1.0F + 2.5F * wave), r * (1.0F + 2.5F * wave) - 0.35F, (int) (220 * (1.0F - wave)), c[3], cam);
        groundCircle(quads, f.at, r * 1.15F, age * 4.0F, (int) (220 * fade), cam, c[3]);
    }

    /** Um anel de runas: segmentos acesos e apagados, girando. */
    private static void ringRunes(List<Quad> quads, Vec3 c, float r, float spinDeg, int alpha, Vec3 cam, int rgb) {
        int n = 40;
        double spin = Math.toRadians(spinDeg);
        for (int i = 0; i < n; i++) {
            if (i % 5 == 4) continue;                                        // espaços entre as runas
            double a0 = spin + i * Math.PI * 2 / n, a1 = spin + (i + 0.8D) * Math.PI * 2 / n;
            float w = i % 5 == 2 ? 0.28F : 0.16F;
            add(quads, c.add(Math.cos(a0) * r, -w * 0.5F, Math.sin(a0) * r), c.add(Math.cos(a1) * r, -w * 0.5F, Math.sin(a1) * r),
                    c.add(Math.cos(a1) * r, w * 0.5F, Math.sin(a1) * r), c.add(Math.cos(a0) * r, w * 0.5F, Math.sin(a0) * r),
                    argb(alpha, rgb), cam);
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
