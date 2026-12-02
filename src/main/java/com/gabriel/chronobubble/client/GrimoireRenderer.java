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
    private static final Identifier BOOK_TEX = ChronoBubble.id("textures/entity/lightning_grimoire_book.png");
    private static final RenderType BOOK_TYPE = RenderTypes.entityCutout(BOOK_TEX);
    private static final RenderType BOOK_HALO = RenderTypes.entityTranslucentEmissive(BOOK_TEX);
    private static final Identifier FROG_BOOK_TEX = ChronoBubble.id("textures/entity/transmutation_grimoire_book.png");
    private static final RenderType FROG_BOOK_TYPE = RenderTypes.entityCutout(FROG_BOOK_TEX);
    private static final RenderType FROG_BOOK_HALO = RenderTypes.entityTranslucentEmissive(FROG_BOOK_TEX);
    private static final Identifier LIGHT_BOOK_TEX = ChronoBubble.id("textures/entity/light_grimoire_book.png");
    private static final RenderType LIGHT_BOOK_TYPE = RenderTypes.entityCutout(LIGHT_BOOK_TEX);
    private static final RenderType LIGHT_BOOK_HALO = RenderTypes.entityTranslucentEmissive(LIGHT_BOOK_TEX);
    private static final Identifier STAR_BOOK_TEX = ChronoBubble.id("textures/entity/star_grimoire_book.png");
    private static final RenderType STAR_BOOK_TYPE = RenderTypes.entityCutout(STAR_BOOK_TEX);
    private static final RenderType STAR_BOOK_HALO = RenderTypes.entityTranslucentEmissive(STAR_BOOK_TEX);
    private static final Identifier BLACK_BOOK_TEX = ChronoBubble.id("textures/entity/antimagic_grimoire_book.png");
    static final RenderType BLACK_BOOK_TYPE = RenderTypes.entityCutout(BLACK_BOOK_TEX);
    private static final RenderType BLACK_BOOK_HALO = RenderTypes.entityTranslucentEmissive(BLACK_BOOK_TEX);
    /** O modelo de livro do pr\u00f3prio jogo (o da mesa de encantamento), com a nossa textura. */
    private static net.minecraft.client.model.object.book.BookModel bookModel;
    /** Tamanho do livro do rel\u00e2mpago e qu\u00e3o r\u00e1pido as p\u00e1ginas viram. */
    // o livro do jogo tem 10 pixels (0,625 bloco) de altura: 0,83 deixa ele com os mesmos ~0,52 bloco do grim\u00f3rio do tempo
    private static final float BOOK_SCALE = 0.83F, FLIP_SPEED = 0.03F;
    /** Os livros (rel\u00e2mpago, transmuta\u00e7\u00e3o) abertos ficam este tanto (em blocos) mais longe do corpo que o cilindro. */
    private static final float BOOK_GAP = 0.35F;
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
        return com.gabriel.chronobubble.Magic.LIGHTNING.equals(shownMagic(mc, p));
    }

    /** Qual grim\u00f3rio desenhar: o que est\u00e1 na m\u00e3o ou, para o jogador local, o da magia dele. */
    private static String shownMagic(Minecraft mc, Player p) {
        for (var hand : new net.minecraft.world.item.ItemStack[] { p.getMainHandItem(), p.getOffhandItem() }) {
            if (hand.getItem() instanceof com.gabriel.chronobubble.TimeGrimoire g) return g.magic;
        }
        if (mc.level != null && ClientSwordDraw.phase(p.getId(), mc.level.getGameTime()) > 0.0F) return com.gabriel.chronobubble.Magic.ANTIMAGIC;
        return p == mc.player ? TimeMagic.magic(p) : com.gabriel.chronobubble.Magic.TIME;
    }

    static void reset() {
        awakenedAt = -1L;
        wasAwakened = false;
    }

    private static boolean shows(Minecraft mc, Player p) {
        if (p.isInvisible() || !p.isAlive()) return false;
        if (ClientSwordDraw.phase(p.getId(), mc.level.getGameTime()) > 0.0F) return true;    // a espada saindo dele (até em 1ª pessoa)
        boolean local = p == mc.player;
        if (local && mc.options.getCameraType().isFirstPerson()) return false;
        if (p.getMainHandItem().getItem() instanceof com.gabriel.chronobubble.TimeGrimoire
                || p.getOffhandItem().getItem() instanceof com.gabriel.chronobubble.TimeGrimoire) return true;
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
            // tirando uma espada da Antimagia: o grimório vem do lado para a frente do mago e depois volta
            float ph = ClientSwordDraw.phase(p.getId(), worldNow);
            stack.translate(Mth.lerp(ph, Config.GRIMOIRE_SIDE.get(), 0.0D), Config.GRIMOIRE_HEIGHT.get() + 0.05D * Math.sin(time * 0.08D) * (1.0F - ph),
                    Mth.lerp(ph, Config.GRIMOIRE_FRONT.get(), com.gabriel.chronobubble.AntimagicMagic.DRAW_FRONT));   // flutua ao lado, balançando
            float scale = Config.f(Config.GRIMOIRE_SCALE);
            stack.scale(scale, scale, scale);
            int n = pages;
            String shown = shownMagic(mc, p);
            boolean bolt = !com.gabriel.chronobubble.Magic.TIME.equals(shown);       // rel\u00e2mpago e transmuta\u00e7\u00e3o s\u00e3o livros
            boolean frogBook = com.gabriel.chronobubble.Magic.TRANSMUTATION.equals(shown);
            boolean lightBook = com.gabriel.chronobubble.Magic.LIGHT.equals(shown);
            boolean starBook = com.gabriel.chronobubble.Magic.STAR.equals(shown);
            boolean blackBook = com.gabriel.chronobubble.Magic.ANTIMAGIC.equals(shown);
            if (!bolt) {
                stack.rotate(Axis.XP.rotationDegrees(-12.0F));                             // leve inclinação
                stack.rotate(Axis.YP.rotationDegrees(time * SPIN));                        // gira devagar
            }
            if (bolt) {
                // rel\u00e2mpago: o livro de capa dura do jogo (como o da mesa de encantamento) com a nossa textura, aberto,
                // com as p\u00e1ginas viradas para o mago (e um pouco para tr\u00e1s, para a c\u00e2mera ver), virando sozinhas
                float grow = n / (float) PAGES;
                float pulse = 0.75F + 0.25F * (float) Math.abs(Math.sin(time * 0.35D));
                boolean rightSide = Config.GRIMOIRE_SIDE.get() < 0.0D;
                stack.translate((rightSide ? -BOOK_GAP : BOOK_GAP) * (1.0F - ph), 0.0F, 0.0F);   // um pouco mais longe do bra\u00e7o
                // p\u00e1ginas para o mago (na frente dele: viradas para tr\u00e1s, para ele)
                stack.rotate(Axis.YP.rotationDegrees(Mth.lerp(ph, rightSide ? 27.0F : 153.0F, 90.0F)));
                stack.rotate(Axis.ZP.rotationDegrees(18.0F + 3.0F * (float) Math.sin(time * 0.05D)));   // um pouco para cima
                stack.scale(BOOK_SCALE * grow, BOOK_SCALE * grow, BOOK_SCALE * grow);
                net.minecraft.client.model.object.book.BookModel model = book(mc);
                float f = time * FLIP_SPEED;
                var state = net.minecraft.client.model.object.book.BookModel.State.forAnimation(time, flip(f + 0.25F), flip(f + 0.75F), 1.0F);
                out.submitModel(model, state, stack, blackBook ? BLACK_BOOK_TYPE : starBook ? STAR_BOOK_TYPE : lightBook ? LIGHT_BOOK_TYPE : frogBook ? FROG_BOOK_TYPE : BOOK_TYPE, BubbleRenderer.FULL_BRIGHT,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, -1, null, 0);
                stack.scale(1.08F, 1.08F, 1.08F);                                         // brilho ciano em volta
                int glow = ((int) (90 * pulse) << 24) | (blackBook ? 0x8A1020 : starBook ? 0xB98CFF : lightBook ? 0xFFE27A : frogBook ? 0x9BE870 : 0x6EEBFF);   // dourado, verde ou ciano
                out.submitModel(model, state, stack, blackBook ? BLACK_BOOK_HALO : starBook ? STAR_BOOK_HALO : lightBook ? LIGHT_BOOK_HALO : frogBook ? FROG_BOOK_HALO : BOOK_HALO, BubbleRenderer.FULL_BRIGHT,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, glow, null, 0);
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

    /** Quanto uma p\u00e1gina j\u00e1 virou (0 a 1), como na mesa de encantamento. */
    private static float flip(float f) {
        return Mth.clamp((f - (float) Math.floor(f)) * 1.6F - 0.3F, 0.0F, 1.0F);
    }

    static net.minecraft.client.model.object.book.BookModel book(Minecraft mc) {
        if (bookModel == null) {
            bookModel = new net.minecraft.client.model.object.book.BookModel(
                    mc.getEntityModels().bakeLayer(net.minecraft.client.model.geom.ModelLayers.BOOK));
        }
        return bookModel;
    }

    /** Estrela brilhante no centro do topo do cilindro. */
    private static void drawEmblem(PoseStack.Pose pose, VertexConsumer b, float size, float y) {
        vertex(b, pose, -size, y, -size, 0.0F, 0.0F, 255, 255, 255, 255, 0, 1, 0);
        vertex(b, pose, -size, y, size, 0.0F, 1.0F, 255, 255, 255, 255, 0, 1, 0);
        vertex(b, pose, size, y, size, 1.0F, 1.0F, 255, 255, 255, 255, 0, 1, 0);
        vertex(b, pose, size, y, -size, 1.0F, 0.0F, 255, 255, 255, 255, 0, 1, 0);
    }
}
