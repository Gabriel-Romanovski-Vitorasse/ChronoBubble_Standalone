package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.AntimagicMagic;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * A espada da Antimagia saindo do Grimório Negro: o grimório que flutua ao lado do mago vem para a frente dele
 * (GrimoireRenderer usa {@link #phase}), a espada nasce das páginas subindo com o cabo para cima e vai para a mão (o
 * servidor entrega no tick {@link AntimagicMagic#DRAW_TICKS}); depois o grimório volta para o lado.
 */
final class ClientSwordDraw {
    private static final List<Draw> DRAWS = new ArrayList<>();
    private static final ItemStackRenderState ITEM = new ItemStackRenderState();
    private static final float SCALE = 0.62F;

    private static final class Draw {
        final int entityId, sword;
        final long start;
        /** Último tick em que soltou raios negros. */
        long lastBolt = -1;

        Draw(int entityId, int sword, long start) {
            this.entityId = entityId;
            this.sword = sword;
            this.start = start;
        }
    }

    private ClientSwordDraw() {
    }

    static void add(int entityId, int sword, long now) {
        DRAWS.removeIf(d -> d.entityId == entityId);
        DRAWS.add(new Draw(entityId, sword, now));
    }

    /** Duração da animação no cliente: vem para a frente, a espada sai e o grimório volta para o lado. */
    private static final float TOTAL = AntimagicMagic.DRAW_TICKS + 6.0F, IN = 4.0F;

    /** O quanto o grimório deste jogador está na frente dele (0 = ao lado, como sempre; 1 = na frente). */
    static float phase(int entityId, float worldNow) {
        for (Draw d : DRAWS) {
            if (d.entityId != entityId) continue;
            float age = worldNow - d.start;
            if (age < 0 || age > TOTAL) return 0.0F;
            float in = Math.min(1.0F, age / IN), out = Math.min(1.0F, (TOTAL - age) / 6.0F);
            return ease(Math.min(in, out));
        }
        return 0.0F;
    }

    private static float ease(float t) {
        return t * t * (3.0F - 2.0F * t);
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (Iterator<Draw> it = DRAWS.iterator(); it.hasNext(); ) {
            Draw d = it.next();
            float age = now - d.start + partial;
            Entity e = mc.level.getEntity(d.entityId);
            if (e == null || age > TOTAL || age < -20) {
                it.remove();
                continue;
            }
            // raios negros saindo do grimório enquanto a espada sai (sem partículas: faixas em zigue-zague)
            long tick = now - d.start;
            if (tick >= 2 && tick <= AntimagicMagic.DRAW_TICKS && tick != d.lastBolt && tick % 2 == 0) {
                d.lastBolt = tick;
                float by = e instanceof net.minecraft.world.entity.LivingEntity lb ? lb.yBodyRot : e.getYRot();
                double yr = Math.toRadians(by);
                Vec3 book = e.position().add(-Math.sin(yr) * AntimagicMagic.DRAW_FRONT, com.gabriel.chronobubble.Config.GRIMOIRE_HEIGHT.get(),
                        Math.cos(yr) * AntimagicMagic.DRAW_FRONT);
                java.util.Random r = new java.util.Random(d.start * 31L + tick);
                for (int k = 0; k < 3; k++) {
                    double ang = r.nextDouble() * Math.PI * 2, out2 = 0.6D + r.nextDouble() * 0.9D;
                    Vec3 to = book.add(Math.cos(ang) * out2, 0.2D + r.nextDouble() * 1.3D, Math.sin(ang) * out2);
                    ClientBolts.addBlack(book, to, r.nextInt(), 0.05F + r.nextFloat() * 0.03F, now);
                }
            }
            // a espada nasce das páginas: cresce subindo, com o cabo para cima, e some quando chega na mão
            float rise = Math.min(1.0F, Math.max(0.0F, (age - IN) / (AntimagicMagic.DRAW_TICKS - IN - 2.0F)));
            rise = 1.0F - (1.0F - rise) * (1.0F - rise);
            float leave = Math.max(0.0F, (age - AntimagicMagic.DRAW_TICKS + 2.0F) / 2.0F);
            if (rise <= 0.0F || leave >= 1.0F) continue;
            float yaw = e instanceof net.minecraft.world.entity.LivingEntity l ? Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : e.getYRot();
            Vec3 pos = e.getPosition(partial);
            float half = 1.44F * SCALE;                                      // meio comprimento da espada (blocos)
            float s = SCALE * rise * (1.0F - leave);
            stack.pushPose();
            stack.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
            stack.rotate(Axis.YP.rotationDegrees(-yaw));
            stack.translate(0.0D, com.gabriel.chronobubble.Config.GRIMOIRE_HEIGHT.get() + 0.15D + half * rise * (1.0F - leave), AntimagicMagic.DRAW_FRONT);
            stack.rotate(Axis.ZP.rotationDegrees(180.0F));                   // cabo para cima
            stack.scale(s, s, s);
            ItemStack sword = new ItemStack(swordItem(d.sword));
            mc.getItemModelResolver().updateForTopItem(ITEM, sword, ItemDisplayContext.NONE, mc.level, null, 0);
            ITEM.submit(stack, out, BubbleRenderer.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            stack.popPose();
        }
    }

    private static net.minecraft.world.item.Item swordItem(int sword) {
        return switch (sword) {
            case AntimagicMagic.SLAYER -> com.gabriel.chronobubble.ChronoBubble.DEMON_SLAYER_SWORD.get();
            case AntimagicMagic.DWELLER -> com.gabriel.chronobubble.ChronoBubble.DEMON_DWELLER_SWORD.get();
            case AntimagicMagic.DESTROYER -> com.gabriel.chronobubble.ChronoBubble.DEMON_DESTROYER_SWORD.get();
            default -> com.gabriel.chronobubble.ChronoBubble.DEMON_SLASHER_KATANA.get();
        };
    }

    static void clear() {
        DRAWS.clear();
    }
}
