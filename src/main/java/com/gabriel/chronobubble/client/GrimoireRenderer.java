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
    private static final RenderType EMBLEM_TYPE = RenderTypes.entityTranslucentEmissive(EMBLEM_TEX);

    /** Tick do mundo em que o jogador local despertou a magia (para a montagem), ou -1. */
    private static long awakenedAt = -1L;
    private static boolean wasAwakened;

    private GrimoireRenderer() {
    }

    /** Chamado a cada tick: percebe o momento em que o jogador local despertou a magia. */
    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        boolean now = TimeMagic.awakened(mc.player);
        if (now && !wasAwakened && mc.player.tickCount > 20) awakenedAt = mc.level.getGameTime();
        wasAwakened = now;
    }

    static void reset() {
        awakenedAt = -1L;
        wasAwakened = false;
    }

    private static boolean shows(Minecraft mc, Player p) {
        if (p.isInvisible() || !p.isAlive()) return false;
        boolean local = p == mc.player;
        if (local && mc.options.getCameraType().isFirstPerson()) return false;
        if (p.getMainHandItem().is(ChronoBubble.TIME_GRIMOIRE.get()) || p.getOffhandItem().is(ChronoBubble.TIME_GRIMOIRE.get())) return true;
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
            stack.rotate(Axis.XP.rotationDegrees(-12.0F));                                 // leve inclinação
            stack.rotate(Axis.YP.rotationDegrees(time * SPIN));                            // gira devagar
            int n = pages;
            out.submitCustomGeometry(stack, PAGES_TYPE, (pose, b) -> drawPages(pose, b, 1.0F, 255, false, n));
            if (n > 8) out.submitCustomGeometry(stack, EMBLEM_TYPE, (pose, b) -> drawEmblem(pose, b, 0.11F, HEIGHT * 0.5F + 0.003F));
            out.submitCustomGeometry(stack, HALO_TYPE, (pose, b) -> drawPages(pose, b, 1.12F, (int) (HALO_ALPHA * 255.0F), true, n));
            stack.popPose();
        }
    }

    private static void vertex(VertexConsumer b, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               int r, int g, int bl, int a, float nx, float ny, float nz) {
        b.addVertex(pose, x, y, z).setColor(r, g, bl, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    /** Páginas retas na vertical, cada uma levemente curvada em espiral do centro para a borda. */
    private static void drawPages(PoseStack.Pose pose, VertexConsumer b, float scale, int alpha, boolean halo, int pages) {
        float half = HEIGHT * 0.5F * scale;
        for (int i = 0; i < pages; i++) {
            double base = 2.0D * Math.PI * i / PAGES;
            float shade = 0.78F + 0.22F * (float) (0.5D + 0.5D * Math.cos(base - 0.9D));   // lâminas empilhadas
            int cr = halo ? 190 : (int) (255 * shade);
            int cg = halo ? 225 : (int) (252 * shade);
            int cb = halo ? 255 : (int) (240 * shade);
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

    /** Estrela brilhante no centro do topo do cilindro. */
    private static void drawEmblem(PoseStack.Pose pose, VertexConsumer b, float size, float y) {
        vertex(b, pose, -size, y, -size, 0.0F, 0.0F, 255, 255, 255, 255, 0, 1, 0);
        vertex(b, pose, -size, y, size, 0.0F, 1.0F, 255, 255, 255, 255, 0, 1, 0);
        vertex(b, pose, size, y, size, 1.0F, 1.0F, 255, 255, 255, 255, 0, 1, 0);
        vertex(b, pose, size, y, -size, 1.0F, 0.0F, 255, 255, 255, 255, 0, 1, 0);
    }
}
