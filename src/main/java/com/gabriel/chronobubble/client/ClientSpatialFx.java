package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.CutTimeline;
import com.gabriel.chronobubble.CubeTimeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lado do cliente da Magia Espacial: os Fragmentos de Espaço de cada mago (HUD e os cubinhos de vidro girando em volta
 * dele) e os efeitos dos cortes. Tudo desenhado por geometria (quads), sem partículas.
 */
final class ClientSpatialFx {
    static final int CYAN = 0x7FE8FF, WHITE = 0xF0FCFF, GLASS = 0xBEECFF, PURPLE = 0x9650E6, VOID = 0x180A28;
    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/effect/white.png"));
    private static final Map<Integer, int[]> FRAGMENTS = new HashMap<>();
    /** Raio, altura (fração da altura do corpo), tamanho e velocidade da órbita dos fragmentos. */
    private static final double ORBIT_R = 0.9D, ORBIT_H = 0.6D;
    private static final float FRAG_SIZE = 0.12F, ORBIT_SPEED = 0.06F;

    record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, double dist) {
    }

    /** Um efeito de corte, passo ou bloco voltando ({@link com.gabriel.chronobubble.Payloads.SpatialFx}). */
    private record Fx(int kind, int owner, Vec3 a, Vec3 b, float born, int ticks, long seed) {
    }

    private static final List<Fx> EFFECTS = new ArrayList<>();

    /** Uma caixa do Sacrifício do Cubo ({@link com.gabriel.chronobubble.Payloads.SpatialBox}). */
    private record BoxFx(int kind, Vec3 origin, Vec3 dir, float width, float height, float length, float born, int ticks, long seed) {
    }

    private static final List<BoxFx> BOXES = new ArrayList<>();
    /** Barreiras ligadas: dono → {raio, tick em que ligou}. Desenhadas em volta do dono até o "desligou". */
    private static final Map<Integer, float[]> BARRIERS = new HashMap<>();

    private ClientSpatialFx() {
    }

    static void setFragments(int entity, int count, int max) {
        if (count <= 0) FRAGMENTS.remove(entity);
        else FRAGMENTS.put(entity, new int[] { count, max });
    }

    static int fragmentsOf(int entity) {
        int[] f = FRAGMENTS.get(entity);
        return f == null ? 0 : f[0];
    }

    /** O máximo que o servidor avisou (0 se ainda não avisou). */
    static int maxOf(int entity) {
        int[] f = FRAGMENTS.get(entity);
        return f == null ? 0 : f[1];
    }

    /** Trocou de dimensão: as barreiras desenhadas eram da outra. */
    static void clearBarriers() {
        BARRIERS.clear();
    }

    static void clear() {
        FRAGMENTS.clear();
        EFFECTS.clear();
        BOXES.clear();
        BARRIERS.clear();
    }

    static void handle(int kind, int owner, Vec3 a, Vec3 b, int ticks, long now) {
        if (kind == com.gabriel.chronobubble.Payloads.SpatialFx.BARRIER) {
            BARRIERS.put(owner, new float[] { (float) b.x, now });
            return;
        }
        if (kind == com.gabriel.chronobubble.Payloads.SpatialFx.BARRIER_OFF) {
            BARRIERS.remove(owner);
            return;
        }
        if (kind == com.gabriel.chronobubble.Payloads.SpatialFx.PORTAL_CLOSE)                     // o portal que estava abrindo dá lugar ao zíper
            EFFECTS.removeIf(f -> f.kind() == com.gabriel.chronobubble.Payloads.SpatialFx.PORTAL && (owner >= 0 ? f.owner() == owner : f.a().distanceToSqr(a) < 0.25D));
        if (kind == com.gabriel.chronobubble.Payloads.SpatialFx.MARK) EFFECTS.removeIf(f -> f.kind() == kind && f.owner() == owner);   // a rachadura nova toma o lugar da antiga
        if (EFFECTS.size() > 200) EFFECTS.remove(0);
        EFFECTS.add(new Fx(kind, owner, a, b, now, Math.max(1, ticks), now * 31L + (long) (a.x * 7 + a.z * 13)));
    }

    static void handleBox(int kind, Vec3 origin, Vec3 dir, float width, float height, float length, int ticks, long now) {
        if (BOXES.size() > 40) BOXES.remove(0);
        BOXES.add(new BoxFx(kind, origin, dir.lengthSqr() < 1.0E-6D ? new Vec3(1, 0, 0) : dir.normalize(), width, height, length, now,
                Math.max(1, ticks), now * 17L + (long) (origin.x * 11 + origin.z * 5)));
    }

    /** Os blocos que voltaram (um pacote por lote): um brilho de vidro em cada um. */
    static void seams(List<Long> positions, long now) {
        for (long packed : positions) {
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.of(packed);
            Vec3 c = Vec3.atCenterOf(pos);
            handle(com.gabriel.chronobubble.Payloads.SpatialFx.SEAM, -1, c, c, 8, now);
        }
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        if (FRAGMENTS.isEmpty() && EFFECTS.isEmpty() && BOXES.isEmpty() && BARRIERS.isEmpty() && ClientSpatialOrbs.isEmpty() && ClientHeavenThird.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        float t = now + partial;
        List<Quad> quads = new ArrayList<>();
        for (Map.Entry<Integer, int[]> e : FRAGMENTS.entrySet()) {
            Entity owner = level.getEntity(e.getKey());
            if (owner == null) continue;
            fragments(quads, owner.getPosition(partial), owner.getBbHeight(), e.getValue()[0], t, cam);
        }
        for (Map.Entry<Integer, float[]> e : BARRIERS.entrySet()) {
            Entity owner = level.getEntity(e.getKey());
            if (owner == null) continue;
            barrierFx(quads, owner.getPosition(partial).add(0, owner.getBbHeight() * 0.5D, 0), e.getValue()[0], t - e.getValue()[1], cam);
        }
        for (java.util.Iterator<Fx> it = EFFECTS.iterator(); it.hasNext(); ) {
            Fx f = it.next();
            float k = (t - f.born()) / f.ticks();
            if (k >= 1.0F) {
                it.remove();
                continue;
            }
            if (k < 0.0F) continue;
            switch (f.kind()) {
                case com.gabriel.chronobubble.Payloads.SpatialFx.CUT -> cutFx(quads, f, t - f.born(), cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.TENSION -> tensionFx(quads, f, k, cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.MARK -> markFx(quads, f, k, partial, cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.BITE -> biteFx(quads, f, k, cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.CLASH -> clashFx(quads, f, k, cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.PRISON -> prisonFx(quads, f, k, cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.PRISON_BREAK -> prisonBreakFx(quads, f, k, cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.STEP -> stepFx(quads, f, k, cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.DISSIPATE -> dissipateFx(quads, f, k, cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.PORTAL -> portalFx(quads, f, k, t - f.born(), cam);
                case com.gabriel.chronobubble.Payloads.SpatialFx.PORTAL_CLOSE -> portalCloseFx(quads, f, k, cam);
                default -> seamFx(quads, f, k, cam);
            }
        }
        for (java.util.Iterator<BoxFx> it = BOXES.iterator(); it.hasNext(); ) {
            BoxFx b = it.next();
            float age = t - b.born();
            if (age >= b.ticks()) {
                it.remove();
                continue;
            }
            if (age < 0.0F) continue;
            if (b.kind() == com.gabriel.chronobubble.Payloads.SpatialBox.TENSION) boxTensionFx(quads, b, age / b.ticks(), cam);
            else boxFx(quads, b, age, cam);
        }
        ClientSpatialOrbs.collect(quads, cam, t);
        ClientHeavenThird.collect(quads, cam, t, partial);
        flush(stack, out, cam, quads);
    }

    /** Quanto a fenda está aberta: abre rápido (30% do tempo) e fecha devagar. */
    private static float open(float k) {
        return k < 0.3F ? k / 0.3F : 1.0F - (k - 0.3F) / 0.7F;
    }

    /**
     * A tensão (antes do estalo): um fio-guia fino se traça da mão até o fim do corte, rachaduras em zigue-zague brotam
     * dele, o ar ondula em anéis em volta da mão e um quadro de vidro gira e se fecha nela.
     */
    private static void tensionFx(List<Quad> quads, Fx f, float k, Vec3 cam) {
        float grow = CutTimeline.grow(k);
        Vec3 tip = f.a().add(f.b().subtract(f.a()).scale(grow));
        ribbon(quads, f.a(), tip, 0.10F, argb((int) (70 * k), CYAN), cam);
        ribbon(quads, f.a(), tip, 0.018F, argb((int) (130 + 120 * k), WHITE), cam);
        cracks(quads, f, grow * k, (int) (90 + 150 * k), cam);
        Vec3 dir = f.b().subtract(f.a()).normalize();
        for (int i = 0; i < 3; i++) {
            float fade = (1.0F - i / 3.0F) * (0.4F + 0.6F * k);
            ring(quads, f.a(), dir, 0.14D + i * 0.11D + k * 0.08D, 0.018F, argb((int) (170 * fade), CYAN), cam);
        }
        square(quads, f.a(), dir, 0.45D * (1.0F - k) + 0.09D, k * 2.4D, 0.022F, argb((int) (230 * k), WHITE), cam);
    }

    /**
     * O corte, em ticks desde o estalo ({@link CutTimeline}): o clarão; o espaço deslizando (dois painéis de vidro
     * desalinhados dos lados da linha); a fenda em camadas com a borda serrilhada tremendo; cacos voando; cubinhos se
     * soltando da fenda e subindo; o fechamento em zíper das pontas para o centro; e a cicatriz que some.
     */
    private static void cutFx(List<Quad> quads, Fx f, float t, Vec3 cam) {
        Vec3 a = f.a(), b = f.b(), d = b.subtract(a);
        Vec3 side = side(a, b, cam);
        // a cicatriz fica por baixo de tudo
        float scar = CutTimeline.scar(t);
        if (scar > 0.0F) ribbon(quads, a, b, 0.022F, argb((int) (150 * scar), CYAN), cam);
        // o espaço deslizando: um painel de cada lado, deslocados em sentidos opostos ao longo do corte
        float shear = CutTimeline.shear(t);
        if (shear > 0.02F && side != null) {
            for (int s = -1; s <= 1; s += 2) {
                Vec3 off = d.normalize().scale(s * 0.14D * shear), out = side.scale(s * 0.55D);
                Vec3 p0 = a.add(d.scale(0.02D)).add(off), p1 = a.add(d.scale(0.98D)).add(off);
                add(quads, p0, p1, p1.add(out), p0.add(out), argb((int) (45 * shear), GLASS), cam);
                ribbon(quads, p0.add(out), p1.add(out), 0.02F, argb((int) (120 * shear), WHITE), cam);
                ribbon(quads, p0, p0.add(out), 0.02F, argb((int) (120 * shear), WHITE), cam);
                ribbon(quads, p1, p1.add(out), 0.02F, argb((int) (120 * shear), WHITE), cam);
            }
        }
        // a fenda (fecha das pontas para o centro)
        float ext = CutTimeline.extent(t), w = 0.32F * CutTimeline.width(t);
        if (ext > 0.01F && w > 0.001F) {
            Vec3 ra = a.add(d.scale(0.5D - 0.5D * ext)), rb = a.add(d.scale(0.5D + 0.5D * ext));
            long flicker = f.seed() + (long) (t / 2.0F);
            float jag = t > CutTimeline.SNAP ? 0.35F : 0.0F;
            jagged(quads, ra, rb, w * 1.25F, argb(255, WHITE), cam, 0.0D, jag, flicker);
            jagged(quads, ra, rb, w, argb(230, CYAN), cam, 0.01D, jag, flicker + 1);
            jagged(quads, ra, rb, w * 0.7F, argb(255, PURPLE), cam, 0.02D, jag * 0.5F, flicker + 2);
            lens(quads, ra, rb, w * 0.45F, argb(255, VOID), cam, 0.03D);
            if (t < CutTimeline.OPEN_END + 4) {
                float c = t < CutTimeline.OPEN_END ? 1.0F : 1.0F - (t - CutTimeline.OPEN_END) / 4.0F;
                cracks(quads, f, 1.0F, (int) (200 * c), cam);
            }
        }
        // o clarão do estalo
        float flash = CutTimeline.flash(t);
        if (flash > 0.0F) {
            ribbon(quads, a, b, 0.40F * flash, argb((int) (110 * flash), CYAN), cam);
            ribbon(quads, a, b, 0.12F * flash + 0.02F, argb((int) (255 * flash), WHITE), cam);
        }
        java.util.Random r = new java.util.Random(f.seed());
        // cacos de vidro voando para os lados
        if (t < CutTimeline.SHEAR_END) {
            float k = t / CutTimeline.SHEAR_END, fade = 1.0F - k;
            for (int i = 0; i < 9; i++) {
                Vec3 at = a.add(d.scale(0.15D + 0.7D * r.nextDouble()));
                Vec3 vel = new Vec3(r.nextGaussian(), r.nextGaussian() * 0.6D + 0.3D, r.nextGaussian()).normalize().scale(1.1D * k);
                float spin = (float) (r.nextDouble() * 6.0D) + k * 9.0F;
                cube(quads, at.add(vel).add(0, -0.4D * k * k, 0), 0.05F + 0.03F * r.nextFloat(), spin, spin * 0.6F,
                        argb((int) (170 * fade), GLASS), argb((int) (230 * fade), WHITE), cam);
            }
        }
        // cubinhos se soltando da fenda e subindo devagar
        r = new java.util.Random(f.seed() * 7L + 3L);
        for (int i = 0; i < 5; i++) {
            Vec3 at = a.add(d.scale(0.2D + 0.6D * r.nextDouble()));
            float age = t - (3 + i * 3);
            if (age < 0.0F || age > 18.0F) continue;
            float fade = 1.0F - age / 18.0F;
            cube(quads, at.add(0, age * 0.035D, 0), 0.06F, age * 0.12F + i, age * 0.08F, argb((int) (90 * fade), CYAN),
                    argb((int) (230 * fade), WHITE), cam);
        }
    }

    /** A marca em quem levou o corte: uma rachadura atravessando o corpo e um quadrado de vidro, seguindo a criatura. */
    private static void markFx(List<Quad> quads, Fx f, float k, float partial, Vec3 cam) {
        var level = Minecraft.getInstance().level;
        Entity e = level == null ? null : level.getEntity(f.owner());
        Vec3 c = e == null ? f.a() : e.getPosition(partial).add(0, e.getBbHeight() * 0.5D, 0);
        float fade = 1.0F - k;
        Vec3 dir = f.b().lengthSqr() < 1.0E-6D ? new Vec3(1, 0, 0) : f.b().normalize();
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-6D ? new Vec3(1, 0, 0) : side.normalize();
        java.util.Random r = new java.util.Random(f.seed());
        Vec3 toCam = cam.subtract(c).normalize().scale(0.5D);
        Vec3 prev = c.add(toCam).add(side.scale(-0.45D));
        for (int i = 1; i <= 4; i++) {
            Vec3 next = c.add(toCam).add(side.scale(-0.45D + 0.9D * i / 4.0D)).add(0, (r.nextDouble() - 0.5D) * 0.25D, 0);
            ribbon(quads, prev, next, 0.05F, argb((int) (110 * fade), CYAN), cam);
            ribbon(quads, prev, next, 0.018F, argb((int) (240 * fade), WHITE), cam);
            prev = next;
        }
        square(quads, c.add(toCam), cam.subtract(c).normalize(), 0.12D + 0.1D * k, k * 1.5D, 0.02F, argb((int) (200 * fade), CYAN), cam);
    }

    /** Colisão: um disco de vazio que estoura e um anel de cacos ciano e roxo que se expande (tamanho em b.x). */
    private static void clashFx(List<Quad> quads, Fx f, float k, Vec3 cam) {
        float size = (float) Math.max(0.3D, f.b().x);
        float flash = Math.max(0.0F, 1.0F - k * 3.0F), fade = 1.0F - k;
        if (flash > 0.0F) {
            disc(quads, f.a(), size * (0.6F + k * 2.0F), argb((int) (230 * flash), WHITE), cam, 0.0D);
            disc(quads, f.a(), size * (0.5F + k * 1.6F), argb((int) (255 * flash), PURPLE), cam, 0.01D);
            disc(quads, f.a(), size * (0.3F + k * 1.2F), argb((int) (255 * flash), VOID), cam, 0.02D);
        }
        ring(quads, f.a(), cam.subtract(f.a()), size * (0.4F + k * 2.2F), 0.05F * size + 0.02F, argb((int) (200 * fade), CYAN), cam);
        java.util.Random r = new java.util.Random(f.seed());
        for (int i = 0; i < 10; i++) {
            Vec3 dir = new Vec3(r.nextGaussian(), r.nextGaussian() * 0.6D, r.nextGaussian()).normalize();
            float spin = k * 9.0F + i;
            cube(quads, f.a().add(dir.scale(size * (0.3D + 2.0D * k))).add(0, -k * k * size, 0), 0.05F * size + 0.03F, spin, spin * 0.7F,
                    argb((int) (160 * fade), i % 2 == 0 ? GLASS : PURPLE), argb((int) (230 * fade), WHITE), cam);
        }
    }

    /**
     * A mordida de um orbe: o vazio abre num disco maior (aro branco, roxo, negro) e fecha de estalo, e quatro cacos de
     * vidro saem para os lados.
     */
    private static void biteFx(List<Quad> quads, Fx f, float k, Vec3 cam) {
        float open = k < 0.3F ? k / 0.3F : Math.max(0.0F, 1.0F - (k - 0.3F) / 0.2F);
        float r = 0.5F * open * (f.ticks() <= 6 ? 0.5F : 1.0F);
        if (r > 0.01F) {
            disc(quads, f.a(), r * 1.15F, argb(255, WHITE), cam, 0.0D);
            disc(quads, f.a(), r, argb(255, PURPLE), cam, 0.01D);
            disc(quads, f.a(), r * 0.65F, argb(255, VOID), cam, 0.02D);
        }
        float fade = 1.0F - k;
        java.util.Random rnd = new java.util.Random(f.seed());
        for (int i = 0; i < 4; i++) {
            Vec3 dir = new Vec3(rnd.nextGaussian(), rnd.nextGaussian() * 0.5D + 0.3D, rnd.nextGaussian()).normalize();
            float spin = k * 8.0F + i;
            cube(quads, f.a().add(dir.scale(0.15D + 0.7D * k)), 0.045F, spin, spin * 0.7F, argb((int) (160 * fade), GLASS),
                    argb((int) (230 * fade), WHITE), cam);
        }
    }

    /** Disco de frente para a câmera; {@code lift} puxa para perto dela (para as camadas não brigarem). */
    // ---------------------------------------------------------------- Domínio do Espaço

    /** A barreira: uma casca de placas quadradas de vidro em volta do mago, girando devagar. Liga em 6 ticks. */
    private static void barrierFx(List<Quad> quads, Vec3 c, float r, float age, Vec3 cam) {
        float on = Math.min(1.0F, Math.max(0.0F, age) / 6.0F);
        double spin = age * 0.008D;
        for (int la = -3; la <= 3; la++) {
            double lat = la * Math.PI / 8.0D;
            int ring = Math.max(1, (int) Math.round(12 * Math.cos(lat)));
            for (int i = 0; i < ring; i++) {
                double lon = 2 * Math.PI * i / ring + spin * (la % 2 == 0 ? 1 : -1) + la * 0.3D;
                Vec3 n = new Vec3(Math.cos(lat) * Math.cos(lon), Math.sin(lat), Math.cos(lat) * Math.sin(lon));
                Vec3 at = c.add(n.scale(r * on));
                double half = 0.32D * on * r / 3.0D, ang = 0.4D + age * 0.01D;
                Vec3[] b = basis(n);
                Vec3[] v = new Vec3[4];
                for (int q = 0; q < 4; q++) {
                    double a = ang + q * Math.PI / 2;
                    v[q] = at.add(b[0].scale(Math.cos(a) * half * Math.sqrt(2))).add(b[1].scale(Math.sin(a) * half * Math.sqrt(2)));
                }
                float shimmer = 0.7F + 0.3F * (float) Math.sin(age * 0.12D + i * 1.7D + la);
                add(quads, v[0], v[1], v[2], v[3], argb((int) (26 * on), GLASS), cam);
                for (int q = 0; q < 4; q++) ribbon(quads, v[q], v[(q + 1) % 4], 0.025F, argb((int) (150 * on * shimmer), CYAN), cam);
            }
        }
    }

    /** O Dissipar: as arestas do cubo se desenham e depois o cubo varre de fora para dentro, com cacos. */
    private static void dissipateFx(List<Quad> quads, Fx f, float k, Vec3 cam) {
        Vec3 c = f.a();
        double half = f.b().x * 0.5D;
        if (k < 0.35F) {
            float g = k / 0.35F;
            Vec3[] v = corners(c, half);
            for (int i = 0; i < BOX_EDGES.length; i++) {
                float tt = Math.max(0.0F, Math.min(1.0F, g * 12.0F - i));
                if (tt <= 0.0F) continue;
                Vec3 a = v[BOX_EDGES[i][0]], b = a.add(v[BOX_EDGES[i][1]].subtract(a).scale(tt));
                ribbon(quads, a, b, 0.06F, argb(255, WHITE), cam);
                ribbon(quads, a, b, 0.22F, argb(60, CYAN), cam);
            }
            return;
        }
        float s = (k - 0.35F) / 0.65F;
        for (int j = 0; j < 3; j++) {
            double h = half * (1.0D - s - j * 0.18D);
            if (h <= 0.06D) continue;
            Vec3[] v = corners(c, h);
            float al = (1.0F - j * 0.3F) * (1.0F - s * 0.5F);
            for (int[] face : BOX_FACES) add(quads, v[face[0]], v[face[1]], v[face[2]], v[face[3]], argb((int) (24 * al), GLASS), cam);
            for (int[] e : BOX_EDGES) ribbon(quads, v[e[0]], v[e[1]], j == 0 ? 0.05F : 0.025F, argb((int) (255 * al), j == 0 ? WHITE : CYAN), cam);
        }
        java.util.Random r = new java.util.Random(f.seed());
        float fade = 1.0F - s;
        for (int i = 0; i < 14; i++) {
            Vec3 at = c.add(r.nextGaussian() * half * 0.4D, r.nextGaussian() * half * 0.3D + s * 0.8D, r.nextGaussian() * half * 0.4D);
            float spin = s * 7.0F + i;
            cube(quads, at, 0.05F + 0.03F * r.nextFloat(), spin, spin * 0.6F, argb((int) (150 * fade), GLASS), argb((int) (230 * fade), WHITE), cam);
        }
    }

    private static Vec3[] corners(Vec3 c, double h) {
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) v[i] = c.add((i & 1) == 0 ? -h : h, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -h : h);
        return v;
    }

    /** O Levar abrindo: a fenda do Corte em pé, crescendo até a altura do mago, com trincas em volta. */
    private static void portalFx(List<Quad> quads, Fx f, float k, float age, Vec3 cam) {
        float g = (float) Math.min(1.0D, Math.sqrt(k) * 1.1D);
        slit(quads, f.a(), 0.0D, 2.2D * g, 0.55F * g, f.seed() + (long) (age / 2.0F), 255, cam);
        if (g > 0.2F) {
            java.util.Random r = new java.util.Random(f.seed() * 5L + 1L);
            Vec3 side = side(f.a(), f.a().add(0, 1, 0), cam);
            if (side == null) return;
            for (int i = 0; i < 6; i++) {
                Vec3 p = f.a().add(0, (0.3D + 1.7D * r.nextDouble()) * g, 0).add(side.scale((i % 2 == 0 ? 1 : -1) * 0.35D * g));
                Vec3 q = p.add(side.scale((i % 2 == 0 ? 1 : -1) * (0.2D + 0.25D * r.nextDouble()))).add(0, (r.nextDouble() - 0.5D) * 0.3D, 0);
                ribbon(quads, p, q, 0.016F, argb((int) (200 * g), WHITE), cam);
            }
        }
        java.util.Random r = new java.util.Random(f.seed() * 3L);
        for (int i = 0; i < 4; i++) {                                     // cubinhos subindo da fenda
            float a = (age + i * 9) % 36.0F, fade = 1.0F - a / 36.0F;
            Vec3 at = f.a().add((r.nextDouble() - 0.5D) * 0.5D, 0.3D + 1.5D * r.nextDouble() * g + a * 0.03D, (r.nextDouble() - 0.5D) * 0.5D);
            cube(quads, at, 0.05F, a * 0.1F + i, a * 0.07F, argb((int) (90 * fade * g), CYAN), argb((int) (220 * fade * g), WHITE), cam);
        }
    }

    /** O portal fechando em zíper: de baixo para cima. */
    private static void portalCloseFx(List<Quad> quads, Fx f, float k, Vec3 cam) {
        double from = 2.2D * k;
        if (2.2D - from < 0.05D) return;
        slit(quads, f.a(), from, 2.2D, 0.55F * (1.0F - k * 0.5F), f.seed(), (int) (255 * (1.0F - k * 0.3F)), cam);
        ribbon(quads, f.a().add(0, from - 0.02D, 0), f.a().add(0, from + 0.02D, 0), 0.5F, argb((int) (200 * (1.0F - k)), WHITE), cam);
    }

    /** Uma fenda vertical de {@code base}+y0 até base+y1: branco, ciano, roxo e o vazio no meio. */
    private static void slit(List<Quad> quads, Vec3 base, double y0, double y1, float w, long seed, int alpha, Vec3 cam) {
        if (y1 - y0 < 0.05D || w < 0.01F) return;
        Vec3 a = base.add(0, y0, 0), b = base.add(0, y1, 0);
        jagged(quads, a, b, w * 1.25F, argb(alpha, WHITE), cam, 0.0D, 0.3F, seed);
        jagged(quads, a, b, w, argb((int) (alpha * 0.9F), CYAN), cam, 0.01D, 0.3F, seed + 1);
        jagged(quads, a, b, w * 0.7F, argb(alpha, PURPLE), cam, 0.02D, 0.15F, seed + 2);
        lens(quads, a, b, w * 0.45F, argb(alpha, VOID), cam, 0.03D);
    }

    static void disc(List<Quad> quads, Vec3 c, float radius, int argb, Vec3 cam, double lift) {
        if ((argb >>> 24) < 3 || radius <= 0.001F) return;
        Vec3 toCam = cam.subtract(c).normalize();
        Vec3[] b = basis(toCam);
        Vec3 center = c.add(toCam.scale(lift));
        int n = 14;
        Vec3 prev = center.add(b[0].scale(radius));
        for (int i = 1; i <= n; i++) {
            double a = i * Math.PI * 2 / n;
            Vec3 p = center.add(b[0].scale(Math.cos(a) * radius)).add(b[1].scale(Math.sin(a) * radius));
            add(quads, center, prev, p, p, argb, cam);
            prev = p;
        }
    }

    // ---------------------------------------------------------------- Sacrifício do Cubo

    /** Arestas de uma caixa pelos índices dos cantos (bit 0 = lado, bit 1 = cima, bit 2 = comprimento). */
    private static final int[][] BOX_EDGES = { { 0, 1 }, { 2, 3 }, { 4, 5 }, { 6, 7 }, { 0, 2 }, { 1, 3 }, { 4, 6 }, { 5, 7 },
            { 0, 4 }, { 1, 5 }, { 2, 6 }, { 3, 7 } };
    private static final int[][] BOX_FACES = { { 0, 1, 3, 2 }, { 4, 5, 7, 6 }, { 0, 1, 5, 4 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 3, 7, 5 } };

    /** Os 8 cantos da caixa que começa em {@code o}, vai {@code len} em {@code dir}, seção w × h centrada na linha. */
    private static Vec3[] corners(Vec3 o, Vec3 dir, double w, double h, double len) {
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-6D ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(dir).normalize();
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            v[i] = o.add(side.scale(((i & 1) == 0 ? -0.5D : 0.5D) * w)).add(up.scale(((i & 2) == 0 ? -0.5D : 0.5D) * h))
                    .add(dir.scale((i & 4) == 0 ? 0.0D : len));
        }
        return v;
    }

    /** O cubo grande chega como caixa com as três medidas iguais e fecha para o centro; o poliedro fecha da ponta para a mão. */
    private static boolean isCube(BoxFx b) {
        return Math.abs(b.width() - b.length()) < 0.01F && Math.abs(b.height() - b.length()) < 0.01F;
    }

    /**
     * A tensão da caixa: as arestas se traçam da mão até a ponta ({@link CubeTimeline#edges}), quadradinhos giram nas
     * pontas e um anel de choque branco abre na mão.
     */
    private static void boxTensionFx(List<Quad> quads, BoxFx b, float k, Vec3 cam) {
        float grow = CubeTimeline.edges(k);
        Vec3[] v = corners(b.origin(), b.dir(), b.width(), b.height(), b.length() * Math.max(0.001F, grow));
        int edge = argb((int) (140 + 110 * k), WHITE);
        for (int[] e : BOX_EDGES) {
            boolean far = (e[0] & 4) != 0 && (e[1] & 4) != 0;
            if (far && grow < 1.0F) continue;                              // a face da ponta só fecha no fim
            ribbon(quads, v[e[0]], v[e[1]], 0.035F, edge, cam);
            ribbon(quads, v[e[0]], v[e[1]], 0.14F, argb((int) (50 * k), CYAN), cam);
        }
        for (int i = 4; i < 8; i++) square(quads, v[i], b.dir(), 0.12D, k * 5.0D + i, 0.025F, argb(220, CYAN), cam);
        Vec3 hand = b.origin().subtract(b.dir().scale(0.35D));
        if (!isCube(b)) {
            ring(quads, hand, b.dir(), 0.3D + k * 0.7D, 0.05F, argb((int) (230 * (1.0F - 0.5F * k)), WHITE), cam);
            ring(quads, hand, b.dir(), 0.2D + k * 0.4D, 0.03F, argb((int) (180 * k), CYAN), cam);
        }
    }

    /**
     * O estalo e o resto do golpe: clarão nas arestas; a caixa de vidro com a moldura de dentro; depois o vazio
     * roxo-negro dentro, com a borda serrilhada; o fechamento ({@link CubeTimeline#collapse}); e os cacos.
     */
    private static void boxFx(List<Quad> quads, BoxFx b, float t, Vec3 cam) {
        float c = CubeTimeline.collapse(t);
        Vec3 o = b.origin();
        double w = b.width(), h = b.height(), len = b.length();
        if (isCube(b)) {                                                   // o cubo fecha para o centro
            Vec3 center = o.add(b.dir().scale(len / 2.0D));
            double s = 1.0D - c;
            w *= s;
            h *= s;
            len *= s;
            o = center.subtract(b.dir().scale(len / 2.0D));
        } else {
            len *= 1.0D - c;                                               // o poliedro fecha da ponta para a mão
        }
        float shards = CubeTimeline.shards(t);
        if (len > 0.02D && w > 0.02D) {
            Vec3[] v = corners(o, b.dir(), w, h, len);
            double inset = Math.min(0.4D, Math.min(w, h) * 0.15D);
            Vec3[] in = corners(o.add(b.dir().scale(Math.min(0.3D, len * 0.1D))), b.dir(), w - inset * 2, h - inset * 2,
                    Math.max(0.01D, len - Math.min(0.6D, len * 0.2D)));
            boolean glass = t < 5.0F;
            for (int[] f : BOX_FACES) {
                add(quads, v[f[0]], v[f[1]], v[f[2]], v[f[3]], glass ? argb(70, GLASS) : argb(40, CYAN), cam);
            }
            if (!glass) {                                                  // o vazio dentro, com a borda tremendo
                java.util.Random r = new java.util.Random(b.seed() + (long) (t / 2.0F));
                for (int[] f : BOX_FACES) {
                    Vec3 mid = in[f[0]].add(in[f[1]]).add(in[f[2]]).add(in[f[3]]).scale(0.25D);
                    Vec3[] q = new Vec3[4];
                    for (int i = 0; i < 4; i++) q[i] = in[f[i]].add(mid.subtract(in[f[i]]).scale(r.nextDouble() * 0.12D));
                    add(quads, q[0], q[1], q[2], q[3], argb(235, VOID), cam);
                }
            }
            int outer = argb((int) (255 * Math.max(0.35F, shards)), WHITE), inner = glass ? argb(220, CYAN) : argb(255, PURPLE);
            for (int[] e : BOX_EDGES) {
                ribbon(quads, v[e[0]], v[e[1]], 0.06F, outer, cam);
                ribbon(quads, v[e[0]], v[e[1]], 0.22F, argb(60, CYAN), cam);
                ribbon(quads, in[e[0]], in[e[1]], 0.04F, inner, cam);
            }
        }
        float flash = CubeTimeline.flash(t);
        if (flash > 0.0F) {
            Vec3[] v = corners(b.origin().subtract(b.dir().scale(0.2D)), b.dir(), b.width() + 0.4D, b.height() + 0.4D, b.length() + 0.4D);
            for (int[] e : BOX_EDGES) {
                ribbon(quads, v[e[0]], v[e[1]], 0.3F * flash, argb((int) (255 * flash), WHITE), cam);
                ribbon(quads, v[e[0]], v[e[1]], 0.8F * flash, argb((int) (90 * flash), CYAN), cam);
            }
        }
        if (t >= CubeTimeline.SNAP && shards > 0.0F) {                    // cacos de vidro voando
            java.util.Random r = new java.util.Random(b.seed());
            Vec3[] v = corners(b.origin(), b.dir(), b.width(), b.height(), b.length());
            Vec3 center = v[0].add(v[7]).scale(0.5D);
            int n = isCube(b) ? 14 : 18;
            float age = t - CubeTimeline.SNAP;
            for (int i = 0; i < n; i++) {
                Vec3 at = v[0].add(v[7].subtract(v[0]).multiply(r.nextDouble(), r.nextDouble(), r.nextDouble()));
                Vec3 out = at.subtract(center).normalize().add(r.nextGaussian() * 0.3D, r.nextDouble() * 0.4D, r.nextGaussian() * 0.3D);
                float spin = age * 0.3F + i;
                cube(quads, at.add(out.scale(age * 0.09D)).add(0, -0.004D * age * age, 0), 0.06F + 0.05F * r.nextFloat(), spin, spin * 0.6F,
                        argb((int) (160 * shards), GLASS), argb((int) (230 * shards), WHITE), cam);
            }
        }
    }

    /** A prisão: cela de vidro com grade quadriculada e arestas pulsando; nos últimos segundos, a grade treme. */
    private static void prisonFx(List<Quad> quads, Fx f, float k, Vec3 cam) {
        Vec3 lo = f.a(), hi = f.b();
        float left = (1.0F - k) * f.ticks();
        double shake = left < 20.0F ? Math.sin(left * 2.3D) * 0.03D * (1.0D - left / 20.0D) : 0.0D;
        Vec3 jitter = new Vec3(shake, 0, -shake);
        lo = lo.add(jitter);
        hi = hi.add(jitter);
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) v[i] = new Vec3((i & 1) == 0 ? lo.x : hi.x, (i & 2) == 0 ? lo.y : hi.y, (i & 4) == 0 ? lo.z : hi.z);
        float open = Math.min(1.0F, k * f.ticks() / 4.0F);                  // a cela se fecha em 4 ticks
        for (int[] face : BOX_FACES) add(quads, v[face[0]], v[face[1]], v[face[2]], v[face[3]], argb((int) (45 * open), GLASS), cam);
        float pulse = 0.75F + 0.25F * (float) Math.sin(k * f.ticks() * 0.3D);
        for (int[] e : BOX_EDGES) {
            ribbon(quads, v[e[0]], v[e[1]], 0.05F, argb((int) (255 * pulse * open), WHITE), cam);
            ribbon(quads, v[e[0]], v[e[1]], 0.18F, argb((int) (60 * open), CYAN), cam);
        }
        int grid = argb((int) (130 * open), CYAN);
        for (int i = 1; i < 4; i++) {                                     // grade nas quatro paredes e no teto
            double fx = lo.x + (hi.x - lo.x) * i / 4.0D, fy = lo.y + (hi.y - lo.y) * i / 4.0D, fz = lo.z + (hi.z - lo.z) * i / 4.0D;
            for (double z : new double[] { lo.z, hi.z }) {
                ribbon(quads, new Vec3(fx, lo.y, z), new Vec3(fx, hi.y, z), 0.02F, grid, cam);
                ribbon(quads, new Vec3(lo.x, fy, z), new Vec3(hi.x, fy, z), 0.02F, grid, cam);
            }
            for (double x : new double[] { lo.x, hi.x }) {
                ribbon(quads, new Vec3(x, lo.y, fz), new Vec3(x, hi.y, fz), 0.02F, grid, cam);
                ribbon(quads, new Vec3(x, fy, lo.z), new Vec3(x, fy, hi.z), 0.02F, grid, cam);
            }
            ribbon(quads, new Vec3(fx, hi.y, lo.z), new Vec3(fx, hi.y, hi.z), 0.02F, grid, cam);
            ribbon(quads, new Vec3(lo.x, hi.y, fz), new Vec3(hi.x, hi.y, fz), 0.02F, grid, cam);
        }
    }

    /** A prisão se partindo: placas de vidro que saem das paredes, giram, caem e somem. */
    private static void prisonBreakFx(List<Quad> quads, Fx f, float k, Vec3 cam) {
        Vec3 lo = f.a(), hi = f.b(), size = hi.subtract(lo), center = lo.add(size.scale(0.5D));
        java.util.Random r = new java.util.Random(f.seed());
        float fade = 1.0F - k;
        for (int i = 0; i < 16; i++) {
            Vec3 at = lo.add(size.multiply(r.nextDouble(), r.nextDouble(), r.nextDouble()));
            Vec3 out = at.subtract(center).multiply(1, 0, 1).normalize().scale(0.6D * k);
            Vec3 p = at.add(out).add(0, -1.2D * k * k, 0);
            float s = 0.12F + 0.1F * r.nextFloat(), spin = k * 6.0F + i;
            cube(quads, p, s, spin, spin * 0.4F, argb((int) (110 * fade), GLASS), argb((int) (230 * fade), WHITE), cam);
        }
    }

    /** Rachaduras em zigue-zague brotando da linha a→b, para os dois lados ({@code grow} de 0 a 1 é o tamanho). */
    private static void cracks(List<Quad> quads, Fx f, float grow, int alpha, Vec3 cam) {
        if (alpha < 3 || grow <= 0.01F) return;
        Vec3 side = side(f.a(), f.b(), cam);
        if (side == null) return;
        Vec3 d = f.b().subtract(f.a()), along = d.normalize();
        java.util.Random r = new java.util.Random(f.seed() * 13L + 5L);
        for (int i = 0; i < 7; i++) {
            double tt = 0.12D + i * 0.12D + (r.nextDouble() - 0.5D) * 0.06D;
            double dirSide = i % 2 == 0 ? 1.0D : -1.0D;
            double len = (0.25D + 0.25D * r.nextDouble()) * grow;
            Vec3 p = f.a().add(d.scale(tt));
            for (int s = 0; s < 3; s++) {
                double ang = (r.nextDouble() - 0.5D) * 1.4D;
                Vec3 q = p.add(side.scale(dirSide * Math.cos(ang) * len / 3)).add(along.scale(Math.sin(ang) * len / 3));
                ribbon(quads, p, q, 0.016F, argb(alpha, WHITE), cam);
                p = q;
            }
        }
    }

    /** Anel no plano perpendicular a {@code normal}. */
    static void ring(List<Quad> quads, Vec3 c, Vec3 normal, double radius, float width, int argb, Vec3 cam) {
        Vec3[] basis = basis(normal);
        int n = 18;
        Vec3 prev = null;
        for (int i = 0; i <= n; i++) {
            double a = i * Math.PI * 2 / n;
            Vec3 p = c.add(basis[0].scale(Math.cos(a) * radius)).add(basis[1].scale(Math.sin(a) * radius));
            if (prev != null) ribbon(quads, prev, p, width, argb, cam);
            prev = p;
        }
    }

    /** Quadrado (só a moldura) no plano perpendicular a {@code normal}, girado {@code angle}. */
    private static void square(List<Quad> quads, Vec3 c, Vec3 normal, double half, double angle, float width, int argb, Vec3 cam) {
        Vec3[] basis = basis(normal);
        Vec3[] v = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            double a = angle + i * Math.PI / 2;
            v[i] = c.add(basis[0].scale(Math.cos(a) * half * Math.sqrt(2))).add(basis[1].scale(Math.sin(a) * half * Math.sqrt(2)));
        }
        for (int i = 0; i < 4; i++) ribbon(quads, v[i], v[(i + 1) % 4], width, argb, cam);
    }

    /** Dois vetores unitários perpendiculares a {@code n} (e entre si). */
    static Vec3[] basis(Vec3 n) {
        Vec3 u = n.normalize();
        Vec3 ref = Math.abs(u.y) < 0.9D ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 x = u.cross(ref).normalize();
        return new Vec3[] { x, u.cross(x).normalize() };
    }

    /** O lado da linha a→b de frente para a câmera (null se a linha aponta para a câmera). */
    private static Vec3 side(Vec3 a, Vec3 b, Vec3 cam) {
        Vec3 s = b.subtract(a).cross(cam.subtract(a.add(b).scale(0.5D)));
        return s.lengthSqr() < 1.0E-9D ? null : s.normalize();
    }

    /** O passo: uma fenda em pé na saída e outra na chegada, ligadas por uma linha fina de vidro. */
    private static void stepFx(List<Quad> quads, Fx f, float k, Vec3 cam) {
        float o = open(k), fade = 1.0F - k;
        for (Vec3 c : new Vec3[] { f.a(), f.b() }) {
            Vec3 lo = c.add(0, -0.95D, 0), hi = c.add(0, 0.95D, 0);
            lens(quads, lo, hi, 0.22F * o, argb((int) (255 * fade), WHITE), cam, 0.0D);
            lens(quads, lo, hi, 0.16F * o, argb((int) (230 * fade), CYAN), cam, 0.01D);
            lens(quads, lo, hi, 0.10F * o, argb((int) (255 * fade), VOID), cam, 0.02D);
        }
        ribbon(quads, f.a(), f.b(), 0.12F, argb((int) (110 * fade), CYAN), cam);
        ribbon(quads, f.a(), f.b(), 0.04F, argb((int) (230 * fade), WHITE), cam);
    }

    /** Um bloco voltando: um cubo de vidro ciano piscando em volta dele. */
    private static void seamFx(List<Quad> quads, Fx f, float k, Vec3 cam) {
        float pulse = (float) Math.sin(k * Math.PI);
        cube(quads, f.a(), 0.505F, 0.0F, 0.0F, argb((int) (60 * pulse), CYAN), argb((int) (230 * pulse), WHITE), cam);
    }

    /** Lente de a até b (larga no meio, fina nas pontas), de frente para a câmera; {@code lift} puxa para perto dela. */
    private static void lens(List<Quad> quads, Vec3 a, Vec3 b, float width, int argb, Vec3 cam, double lift) {
        jagged(quads, a, b, width, argb, cam, lift, 0.0F, 0L);
    }

    /** Lente com a borda serrilhada ({@code jag} 0 = lisa), como espaço rachando; {@code seed} muda o serrilhado. */
    private static void jagged(List<Quad> quads, Vec3 a, Vec3 b, float width, int argb, Vec3 cam, double lift, float jag, long seed) {
        if ((argb >>> 24) < 3 || width <= 0.001F) return;
        java.util.Random r = new java.util.Random(seed);
        Vec3 mid = a.add(b).scale(0.5D);
        Vec3 toCam = cam.subtract(mid).normalize();
        Vec3 side = b.subtract(a).cross(toCam);
        if (side.lengthSqr() < 1.0E-9D) return;
        side = side.normalize();
        Vec3 shift = toCam.scale(lift);
        int n = jag > 0.0F ? 16 : 10;
        Vec3 prevUp = a.add(shift), prevDown = prevUp;
        for (int i = 1; i <= n; i++) {
            double tt = i / (double) n;
            double w = Math.sin(tt * Math.PI) * width;
            double j1 = i == n ? 1.0D : 1.0D + jag * (r.nextDouble() - 0.5D), j2 = i == n ? 1.0D : 1.0D + jag * (r.nextDouble() - 0.5D);
            Vec3 c = a.add(b.subtract(a).scale(tt)).add(shift);
            Vec3 up = c.add(side.scale(w * j1)), down = c.subtract(side.scale(w * j2));
            add(quads, prevUp, up, down, prevDown, argb, cam);
            prevUp = up;
            prevDown = down;
        }
    }

    /** Os fragmentos: cubinhos de vidro girando em volta do peito, cada um tombando no próprio eixo. */
    private static void fragments(List<Quad> quads, Vec3 feet, float height, int count, float t, Vec3 cam) {
        for (int i = 0; i < count; i++) {
            double a = t * ORBIT_SPEED + i * (Math.PI * 2 / count);
            double bob = Math.sin(t * 0.08D + i * 1.7D) * 0.08D;
            Vec3 c = feet.add(Math.cos(a) * ORBIT_R, height * ORBIT_H + bob, Math.sin(a) * ORBIT_R);
            float spin = t * 0.09F + i;
            cube(quads, c, FRAG_SIZE, spin, spin * 0.7F, argb(150, GLASS), argb(220, WHITE), cam);
        }
    }

    /**
     * Cubo girado ({@code yaw} no eixo Y, {@code pitch} no X): faces de vidro translúcidas e uma moldura mais clara
     * (as faces de cima ficam um pouco mais claras para parecer vidro).
     */
    static void cube(List<Quad> quads, Vec3 c, float half, float yaw, float pitch, int face, int edge, Vec3 cam) {
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -half : half, y = (i & 2) == 0 ? -half : half, z = (i & 4) == 0 ? -half : half;
            double cy = Math.cos(pitch), sy = Math.sin(pitch);
            double y1 = y * cy - z * sy, z1 = y * sy + z * cy;
            double cx = Math.cos(yaw), sx = Math.sin(yaw);
            v[i] = c.add(x * cx + z1 * sx, y1, -x * sx + z1 * cx);
        }
        int[][] faces = { { 0, 1, 3, 2 }, { 4, 6, 7, 5 }, { 0, 4, 5, 1 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 5, 7, 3 } };
        for (int[] f : faces) add(quads, v[f[0]], v[f[1]], v[f[2]], v[f[3]], face, cam);
        // moldura: um quad fino em cada aresta de cima e de baixo (o brilho do vidro)
        int[][] edges = { { 0, 1 }, { 1, 3 }, { 3, 2 }, { 2, 0 }, { 4, 5 }, { 5, 7 }, { 7, 6 }, { 6, 4 } };
        for (int[] e : edges) ribbon(quads, v[e[0]], v[e[1]], half * 0.25F, edge, cam);
    }

    static void ribbon(List<Quad> quads, Vec3 a, Vec3 b, float width, int argb, Vec3 cam) {
        if ((argb >>> 24) < 3) return;
        Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5D).subtract(cam));
        if (side.lengthSqr() < 1.0E-9D) return;
        side = side.normalize().scale(width * 0.5D);
        add(quads, a.add(side), b.add(side), b.subtract(side), a.subtract(side), argb, cam);
    }

    static void add(List<Quad> quads, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, Vec3 cam) {
        double dist = a.add(b).add(c).add(d).scale(0.25D).distanceToSqr(cam);
        quads.add(new Quad(a, b, c, d, argb, dist));
        quads.add(new Quad(d, c, b, a, argb, dist));
    }

    static void flush(PoseStack stack, SubmitNodeCollector out, Vec3 cam, List<Quad> quads) {
        if (quads.isEmpty()) return;
        quads.sort((a, b) -> Double.compare(b.dist, a.dist));
        AfterWater.submit(out, stack, TYPE, (pose, buf) -> {
            for (Quad q : quads) {
                v(buf, pose, q.a.subtract(cam), q.argb);
                v(buf, pose, q.b.subtract(cam), q.argb);
                v(buf, pose, q.c.subtract(cam), q.argb);
                v(buf, pose, q.d.subtract(cam), q.argb);
            }
        });
    }

    static int argb(int a, int rgb) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
    }

    private static void v(VertexConsumer buf, PoseStack.Pose pose, Vec3 p, int argb) {
        buf.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
