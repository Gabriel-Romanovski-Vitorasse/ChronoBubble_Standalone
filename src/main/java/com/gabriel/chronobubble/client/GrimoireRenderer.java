package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.TimeMagic;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Grimório do Tempo em 3D: o mesmo cilindro de páginas em espiral do ChronoBubble (1.16.5), flutuando ao lado do
 * jogador. Aparece em quem segura o grimório e, no próprio jogador, também com o modo de combate ligado. Ao
 * despertar a magia, o grimório "se monta" página por página.
 */
final class GrimoireRenderer {
    private static final int PAGES = 72;        // páginas do grimório completo
    private static final int RADIAL = 6;        // segmentos de cada página (curvatura do redemoinho)
    private static final float RADIUS = 0.26F;  // raio do cilindro
    private static final float HEIGHT = 0.52F;  // altura
    private static final float TWIST = 1.1F;    // quanto as páginas se enrolam (radianos)
    private static final float SPIN = 1.2F;     // graus por tick de rotação
    private static final float HALO_ALPHA = 0.28F;
    private static final float ASSEMBLE_TICKS = 50.0F;

    private static final Identifier PAGES_TEX = ChronoBubble.id("textures/effect/grimoire_pages.png");
    private static final Identifier EMBLEM_TEX = ChronoBubble.id("textures/effect/grimoire_emblem.png");
    private static final RenderType PAGES_TYPE = RenderTypes.entityCutout(PAGES_TEX);
    private static final RenderType HALO_TYPE = RenderTypes.entityTranslucentEmissive(PAGES_TEX);
    private static final Identifier BOOK_TEX = ChronoBubble.id("textures/effect/lightning_book.png");
    private static final RenderType BOOK_TYPE = RenderTypes.entityCutout(BOOK_TEX);
    private static final RenderType BOOK_HALO = RenderTypes.entityTranslucentEmissive(BOOK_TEX);
    /** Livro do rel\u00e2mpago aberto (em blocos): largura de cada metade, altura e quanto as capas se abrem. */
    private static final float BOOK_W = 0.24F, BOOK_H = 0.34F, BOOK_OPEN = 22.0F;
    /** Uma p\u00e1gina vira a cada {@code FLIP_EVERY} ticks e leva {@code FLIP_TICKS} para passar. */
    private static final float FLIP_EVERY = 40.0F, FLIP_TICKS = 14.0F;
    private static final RenderType EMBLEM_TYPE = RenderTypes.entityTranslucentEmissive(EMBLEM_TEX);

    /** Tick do mundo em que o jogador local despertou a magia (para a montagem), ou -1. */
    private static long awakenedAt = -1L;
    private static boolean wasAwakened;

    private GrimoireRenderer() {
    }

    /** Chamado a cada tick: percebe o momento em que o jogador local despertou a magia. */
    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        boolean now = TimeMagic.hasMagic(mc.player);
        if (now && !wasAwakened && mc.player.tickCount > 20) awakenedAt = mc.level.getGameTime();
        wasAwakened = now;
        // grim\u00f3rio do rel\u00e2mpago: fa\u00edscas ciano saltando em volta dele
        if (!Config.GRIMOIRE_3D.get()) return;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (!shows(mc, p) || !lightning(mc, p) || mc.level.getRandom().nextInt(3) != 0) continue;
            double yaw = Math.toRadians(p.yBodyRot);
            double side = Config.GRIMOIRE_SIDE.get(), front = Config.GRIMOIRE_FRONT.get();
            double gx = p.getX() + side * Math.cos(yaw) - front * Math.sin(yaw);
            double gz = p.getZ() + side * Math.sin(yaw) + front * Math.cos(yaw);
            double gy = p.getY() + Config.GRIMOIRE_HEIGHT.get();
            var r = mc.level.getRandom();
            mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, gx + (r.nextDouble() - 0.5D) * 0.6D,
                    gy + (r.nextDouble() - 0.5D) * 0.6D, gz + (r.nextDouble() - 0.5D) * 0.6D,
                    (r.nextDouble() - 0.5D) * 0.2D, (r.nextDouble() - 0.5D) * 0.2D, (r.nextDouble() - 0.5D) * 0.2D);
        }
    }

    /** Este jogador est\u00e1 com o grim\u00f3rio do rel\u00e2mpago? (na m\u00e3o, ou \u00e9 o jogador local com essa magia) */
    private static boolean lightning(Minecraft mc, Player p) {
        if (p.getMainHandItem().is(ChronoBubble.LIGHTNING_GRIMOIRE.get()) || p.getOffhandItem().is(ChronoBubble.LIGHTNING_GRIMOIRE.get())) return true;
        if (p.getMainHandItem().is(ChronoBubble.TIME_GRIMOIRE.get()) || p.getOffhandItem().is(ChronoBubble.TIME_GRIMOIRE.get())) return false;
        return p == mc.player && TimeMagic.lightning(p);
    }

    static void reset() {
        awakenedAt = -1L;
        wasAwakened = false;
    }

    private static boolean shows(Minecraft mc, Player p) {
        if (p.isInvisible() || !p.isAlive()) return false;
        boolean local = p == mc.player;
        if (local && mc.options.getCameraType().isFirstPerson()) return false;
        for (var item : new net.minecraft.world.item.Item[] { ChronoBubble.TIME_GRIMOIRE.get(), ChronoBubble.LIGHTNING_GRIMOIRE.get() }) {
            if (p.getMainHandItem().is(item) || p.getOffhandItem().is(item)) return true;
        }
        return local && CombatBar.isActive() || local && awakenedAt >= 0;
    }

    static void submit(Minecraft mc, PoseStack stack, SubmitNodeCollector out, Vec3 cam, float partial) {
        if (!Config.GRIMOIRE_3D.get() || mc.level == null) return;
        float worldNow = mc.level.getGameTime() + partial;
        if (awakenedAt >= 0 && worldNow - awakenedAt > ASSEMBLE_TICKS + 40.0F) awakenedAt = -1L;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (!shows(mc, p)) continue;
            int pages = PAGES;
            if (p == mc.player && awakenedAt >= 0) {
                float t = Math.min(1.0F, (worldNow - awakenedAt) / ASSEMBLE_TICKS);
                pages = Math.max(1, Math.round(PAGES * t * t));
            }
            Vec3 pos = p.getPosition(partial);
            float time = p.tickCount + partial;
            float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
            stack.pushPose();
            stack.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
            stack.rotate(Axis.YP.rotationDegrees(-yaw));                                  // acompanha o corpo
            stack.translate(Config.GRIMOIRE_SIDE.get(), Config.GRIMOIRE_HEIGHT.get() + 0.05D * Math.sin(time * 0.08D),
                    Config.GRIMOIRE_FRONT.get());                                            // flutua ao lado, balançando
            float scale = Config.f(Config.GRIMOIRE_SCALE);
            stack.scale(scale, scale, scale);
            int n = pages;
            boolean bolt = lightning(mc, p);
            if (!bolt) {
                stack.rotate(Axis.XP.rotationDegrees(-12.0F));                             // leve inclinação
                stack.rotate(Axis.YP.rotationDegrees(time * SPIN));                        // gira devagar
            }
            if (bolt) {
                // rel\u00e2mpago: um livro ABERTO (como na refer\u00eancia), parado de frente, virando uma p\u00e1gina de cada vez,
                // com brilho ciano pulsando
                float grow = n / (float) PAGES;
                float pulse = 0.75F + 0.25F * (float) Math.abs(Math.sin(time * 0.35D));
                int haloA = Math.min(255, (int) (100 * pulse));
                float flip = flipAngle(time);
                stack.rotate(Axis.YP.rotationDegrees(-25.0F));                              // um pouco virado para fora
                stack.rotate(Axis.XP.rotationDegrees(-28.0F));                              // p\u00e1ginas olhando um pouco para cima
                stack.rotate(Axis.ZP.rotationDegrees(4.0F * (float) Math.sin(time * 0.05D)));
                stack.scale(grow, grow, grow);
                out.submitCustomGeometry(stack, BOOK_TYPE, (pose, b) -> drawOpenBook(pose, b, 1.0F, 255, 255, 255, 255, flip));
                out.submitCustomGeometry(stack, BOOK_HALO, (pose, b) -> drawOpenBook(pose, b, 1.12F, 110, 235, 255, haloA, Float.NaN));
                stack.popPose();
                continue;
            }
            out.submitCustomGeometry(stack, PAGES_TYPE, (pose, b) -> drawPages(pose, b, 1.0F, 255, false, n, false));
            if (n > 8) out.submitCustomGeometry(stack, EMBLEM_TYPE, (pose, b) -> drawEmblem(pose, b, 0.11F, HEIGHT * 0.5F + 0.003F));
            out.submitCustomGeometry(stack, HALO_TYPE, (pose, b) -> drawPages(pose, b, 1.12F, (int) (HALO_ALPHA * 255.0F), true, n, false));
            stack.popPose();
        }
    }

    private static void vertex(VertexConsumer b, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               int r, int g, int bl, int a, float nx, float ny, float nz) {
        b.addVertex(pose, x, y, z).setColor(r, g, bl, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    /** Páginas retas na vertical, cada uma levemente curvada em espiral do centro para a borda. */
    private static void drawPages(PoseStack.Pose pose, VertexConsumer b, float scale, int alpha, boolean halo, int pages, boolean bolt) {
        float half = HEIGHT * 0.5F * scale;
        for (int i = 0; i < pages; i++) {
            double base = 2.0D * Math.PI * i / PAGES;
            float shade = 0.78F + 0.22F * (float) (0.5D + 0.5D * Math.cos(base - 0.9D));   // lâminas empilhadas
            int cr = halo ? (bolt ? 90 : 190) : (int) ((bolt ? 214 : 255) * shade);
            int cg = halo ? (bolt ? 240 : 225) : (int) ((bolt ? 238 : 252) * shade);
            int cb = halo ? 255 : (int) ((bolt ? 255 : 240) * shade);
            for (int s = 0; s < RADIAL; s++) {
                float f0 = (float) s / RADIAL, f1 = (float) (s + 1) / RADIAL;
                float r0 = RADIUS * scale * (0.03F + 0.97F * f0), r1 = RADIUS * scale * (0.03F + 0.97F * f1);
                double a0 = base + TWIST * f0, a1 = base + TWIST * f1;
                float x0 = r0 * (float) Math.cos(a0), z0 = r0 * (float) Math.sin(a0);
                float x1 = r1 * (float) Math.cos(a1), z1 = r1 * (float) Math.sin(a1);
                float nx = (float) -Math.sin(a0), nz = (float) Math.cos(a0);
                vertex(b, pose, x0, -half, z0, f0, 1.0F, cr, cg, cb, alpha, nx, 0, nz);
                vertex(b, pose, x1, -half, z1, f1, 1.0F, cr, cg, cb, alpha, nx, 0, nz);
                vertex(b, pose, x1, half, z1, f1, 0.0F, cr, cg, cb, alpha, nx, 0, nz);
                vertex(b, pose, x0, half, z0, f0, 0.0F, cr, cg, cb, alpha, nx, 0, nz);
            }
        }
    }

    /** \u00c2ngulo da p\u00e1gina que est\u00e1 virando (da direita para a esquerda), ou NaN quando nenhuma est\u00e1 virando. */
    private static float flipAngle(float time) {
        float t = (time % FLIP_EVERY) / FLIP_TICKS;
        if (t >= 1.0F) return Float.NaN;
        float e = t * t * (3.0F - 2.0F * t);                                     // suave no come\u00e7o e no fim
        // de -abertura (direita) at\u00e9 -(180 - abertura) (= esquerda), passando por -90: a p\u00e1gina passa pela frente (+z)
        return -BOOK_OPEN - e * (180.0F - 2.0F * BOOK_OPEN);
    }

    /**
     * Livro aberto, com a lombada no eixo vertical (x = 0) e as duas metades abertas para +z (quem olha de frente v\u00ea as
     * p\u00e1ginas). Cada metade: a capa por fora e a p\u00e1gina aberta por dentro. {@code flip}: \u00e2ngulo da p\u00e1gina virando
     * (NaN = nenhuma). Textura 64x64: frente (0..24, 0..32), tr\u00e1s (24..48, 0..32), p\u00e1gina (24..48, 32..64).
     */
    private static void drawOpenBook(PoseStack.Pose pose, VertexConsumer b, float scale, int r, int g, int bl, int a, float flip) {
        float px = 1.0F / 64.0F;
        float w = BOOK_W * scale, h = BOOK_H * 0.5F * scale;
        // metade direita (\u00e2ngulo -abertura) e esquerda (180 + abertura)
        half(b, pose, -BOOK_OPEN, w, h, 0.0F, 0.0F, 24 * px, 32 * px, r, g, bl, a);
        half(b, pose, 180.0F + BOOK_OPEN, w, h, 0.0F, 24 * px, 48 * px, 32 * px, r, g, bl, a);
        float lift = 0.012F * scale;                                             // as p\u00e1ginas ficam um pouco acima das capas
        page(b, pose, -BOOK_OPEN, w * 0.96F, h * 0.94F, lift, r, g, bl, a, px);
        page(b, pose, 180.0F + BOOK_OPEN, w * 0.96F, h * 0.94F, lift, r, g, bl, a, px);
        if (!Float.isNaN(flip)) page(b, pose, flip, w * 0.95F, h * 0.93F, lift * 2.0F, r, g, bl, a, px);
    }

    /** Capa de uma metade: ret\u00e2ngulo da lombada at\u00e9 a borda, na dire\u00e7\u00e3o {@code deg} (em volta do eixo vertical). */
    private static void half(VertexConsumer b, PoseStack.Pose pose, float deg, float w, float h, float lift,
                             float u0, float u1, float v1, int r, int g, int bl, int a) {
        double rad = Math.toRadians(deg);
        float dx = (float) Math.cos(rad) * w, dz = (float) -Math.sin(rad) * w;
        float nx = (float) Math.sin(rad), nz = (float) Math.cos(rad);
        boolean left = Math.cos(rad) < 0.0D;
        float ua = left ? u1 : u0, ub = left ? u0 : u1;                         // a capa de tr\u00e1s \u00e9 vista espelhada
        quad(b, pose, 0, -h, 0, dx, -h, dz, dx, h, dz, 0, h, 0, ua, v1, ub, 0, r, g, bl, a, -nx, 0, -nz);
    }

    /** P\u00e1gina aberta numa dire\u00e7\u00e3o, levantada {@code lift} na dire\u00e7\u00e3o de quem olha (+z). */
    private static void page(VertexConsumer b, PoseStack.Pose pose, float deg, float w, float h, float lift,
                             int r, int g, int bl, int a, float px) {
        double rad = Math.toRadians(deg);
        float dx = (float) Math.cos(rad) * w, dz = (float) -Math.sin(rad) * w;
        boolean left = Math.cos(rad) < 0.0D;
        float ua = left ? 48 * px : 24 * px, ub = left ? 24 * px : 48 * px;
        quad(b, pose, 0, -h, lift, dx, -h, dz + lift, dx, h, dz + lift, 0, h, lift, ua, 64 * px, ub, 32 * px, r, g, bl, a, 0, 0, 1);
    }

    /** Um quadril\u00e1tero com a textura de (u0, v0) [embaixo \u00e0 esquerda] a (u1, v1) [em cima \u00e0 direita]. */
    private static void quad(VertexConsumer b, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, float u0, float v0, float u1, float v1,
                             int r, int g, int bl, int a, float nx, float ny, float nz) {
        vertex(b, pose, x0, y0, z0, u0, v0, r, g, bl, a, nx, ny, nz);
        vertex(b, pose, x1, y1, z1, u1, v0, r, g, bl, a, nx, ny, nz);
        vertex(b, pose, x2, y2, z2, u1, v1, r, g, bl, a, nx, ny, nz);
        vertex(b, pose, x3, y3, z3, u0, v1, r, g, bl, a, nx, ny, nz);
    }

    /** Estrela brilhante no centro do topo do cilindro. */
    private static void drawEmblem(PoseStack.Pose pose, VertexConsumer b, float size, float y) {
        vertex(b, pose, -size, y, -size, 0.0F, 0.0F, 255, 255, 255, 255, 0, 1, 0);
        vertex(b, pose, -size, y, size, 0.0F, 1.0F, 255, 255, 255, 255, 0, 1, 0);
        vertex(b, pose, size, y, size, 1.0F, 1.0F, 255, 255, 255, 255, 0, 1, 0);
        vertex(b, pose, size, y, -size, 1.0F, 0.0F, 255, 255, 255, 255, 0, 1, 0);
    }
}
